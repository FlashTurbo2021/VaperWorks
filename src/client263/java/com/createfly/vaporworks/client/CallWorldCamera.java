package com.createfly.vaporworks.client;

import com.createfly.vaporworks.clientonly.ClientMod;
import com.mojang.blaze3d.ProjectionType;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.Projection;
import net.minecraft.client.renderer.ProjectionMatrixBuffer;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.WeatherEffectRenderer;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.state.level.ParticlesRenderState;
import net.minecraft.client.renderer.state.level.WeatherRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.attribute.EnvironmentAttributes;
import org.joml.Matrix4f;
import org.joml.Vector4f;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Draws an independent low-resolution view without moving the gameplay camera. */
final class CallWorldCamera {
    static final int RANGE = 14;
    static final float FOV = 72;
    private static final long FRAME_INTERVAL = 33_000_000L;
    private static final long BLOCK_INTERVAL = 110_000_000L;
    private static final long RETRY_INTERVAL = 1_000_000_000L;
    private record FigureModel(Entity model, CallSceneFrame.Figure figure) {}
    private final Map<Integer, FigureModel> remoteModels = new HashMap<>();
    private final Map<Integer, CallSceneFrame.Figure> earlierFigures = new HashMap<>();
    private final Map<Integer, Vec3> remoteMotions = new HashMap<>();
    private ClientLevel previousLevel;
    private UUID previousPeer;
    private CallSceneFrame nextRemoteFrame;
    private CallScene.Lens initialLens;
    private Vec3 relativeShift = Vec3.ZERO;
    private long interpolateFrom, interpolateFor, nextBlocks, nextModelTick;
    private float lastRemoteAlpha;
    private CallScene.Lens nearbyLens;
    private ClientLevel nearbyLevel;
    private long nearbyTime;
    private Vec3 nearbySubjectPosition;
    private net.minecraft.world.entity.Pose nearbyPose;
    private long remoteSwingStarted;
    private CallScenePlayerAction remoteAction;
    private int nextSyntheticId = 1_500_000;
    private List<CallScene.Block> localBlocks = List.of();
    private ClientLevel blockLevel;
    private CallScene.Lens blockLens;
    private TextureTarget target;
    private final Projection perspective = new Projection();
    private ProjectionMatrixBuffer projection;
    private Player source;
    private boolean sourceRear;
    private final int resolutionScale;
    private int frameWidth = CallScene.WIDTH, frameHeight = CallScene.HEIGHT;
    private CallSceneFrame remoteSource;
    private WeatherEffectRenderer weather;
    private final WeatherRenderState weatherState = new WeatherRenderState();
    private final ParticlesRenderState particles = new ParticlesRenderState();

    private static final class ParticleLens extends Camera {
        ParticleLens(CallScene.Lens lens) {
            setPosition(lens.position());
            rotation().set(lens.orientation());
        }
    }
    private long nextFrame;
    private boolean failed;

    CallWorldCamera() { this(1); }

    CallWorldCamera(int resolutionScale) { this.resolutionScale = resolutionScale; }

    void callAspect(float aspect) {
        int width = Math.round(288 * aspect);
        if (width == frameWidth && frameHeight == 288) return;
        frameWidth = width;
        frameHeight = 288;
        close();
    }

    float aspect() { return (float) frameWidth / frameHeight; }

    static boolean gliding(Entity entity) {
        return entity.getPose() == net.minecraft.world.entity.Pose.FALL_FLYING
                || entity instanceof net.minecraft.world.entity.LivingEntity living && living.isFallFlying();
    }

    boolean ready(Player subject, boolean rear) {
        return source == subject && sourceRear == rear && target != null && !failed;
    }

    boolean hasPicture() { return target != null && (source != null || remoteSource != null); }

    void capture(Minecraft mc, CallSceneFrame frame, UUID peer) {
        long now = System.nanoTime();
        if (now < nextFrame || (!failed && frame == remoteSource && now - interpolateFrom >= interpolateFor + 350_000_000L
                && frame.weather().intensity == 0 && frame.figures().stream().allMatch(f -> f.emote().isEmpty()))) return;
        nextFrame = now + FRAME_INTERVAL;
        try {
            if (target == null) createTarget();
            if (frame != nextRemoteFrame || previousLevel != mc.level || !peer.equals(previousPeer)) {
                startRemoteFrame(mc, frame, peer, now);
            }
            float alpha = Math.min(1, (float) (now - interpolateFrom) / interpolateFor);
            boolean tickModels = now >= nextModelTick;
            if (tickModels) {
                // Keep 20 Hz on average even though camera frames refresh at up to 30 Hz.
                if (now - nextModelTick > 100_000_000L) nextModelTick = now;
                nextModelTick += 50_000_000L;
            }
            float modelDelta = 1 - Math.clamp((float) (nextModelTick - now) / 50_000_000L, 0, 1);
            drawRemote(mc, frame, alpha, tickModels, modelDelta, now);
            lastRemoteAlpha = alpha;
            remoteSource = frame;
            source = null;
            failed = false;
        } catch (RuntimeException error) {
            retry(now, error);
        }
    }

    private void startRemoteFrame(Minecraft mc, CallSceneFrame frame, UUID peer, long now) {
        var before = nextRemoteFrame;
        boolean continuous = before != null && previousLevel == mc.level && peer.equals(previousPeer)
                && frame.streamId() != 0 && frame.streamId() == before.streamId();
        var oldShift = relativeShift;
        relativeShift = continuous ? Vec3.atLowerCornerOf(before.offset()).subtract(Vec3.atLowerCornerOf(frame.offset())) : Vec3.ZERO;
        var shown = continuous ? interpolateLens(before, lastRemoteAlpha) : frame.lens();
        initialLens = CallSceneFrame.lens(shown.position().add(relativeShift), shown.orientation());
        long sampleInterval = continuous ? Math.clamp(now - interpolateFrom, 150_000_000L, 900_000_000L) : 1;
        double travel = frame.figures().getFirst().pose() == net.minecraft.world.entity.Pose.FALL_FLYING
                ? Math.max(5, sampleInterval * 37e-9) : 5;
        if (initialLens.position().distanceToSqr(frame.lens().position()) > travel * travel) initialLens = frame.lens();
        interpolateFor = continuous ? Math.min(950_000_000L, sampleInterval + 55_000_000L) : 1;
        interpolateFrom = now;
        var previousFigures = new HashMap<>(earlierFigures);
        earlierFigures.clear();
        remoteMotions.clear();
        if (continuous) {
            for (var figure : before.figures()) {
                earlierFigures.put(figure.id(), CallSceneFrame.interpolateFigure(
                        figure, previousFigures.get(figure.id()), oldShift, lastRemoteAlpha));
                remoteMotions.put(figure.id(), figure.pos().add(relativeShift));
            }
        } else {
            remoteModels.clear();
        }
        for (var figure : frame.figures()) {
            Vec3 from = remoteMotions.get(figure.id());
            var motion = from == null ? Vec3.ZERO : figure.pos().subtract(from);
            double maxTravel = figure.pose() == net.minecraft.world.entity.Pose.FALL_FLYING ? travel : 5;
            remoteMotions.put(figure.id(), motion.lengthSqr() > maxTravel * maxTravel
                    ? Vec3.ZERO : motion.scale(50_000_000.0 / sampleInterval));
        }
        remoteModels.keySet().retainAll(frame.figures().stream().map(CallSceneFrame.Figure::id).toList());
        for (int i = 0; i < frame.figures().size(); i++) {
            var figure = frame.figures().get(i);
            var prior = remoteModels.get(figure.id());
            Entity model = prior == null || prior.figure().type() != figure.type()
                    ? CallSceneFrame.createEntity(mc, peer, figure, i == 0) : prior.model();
            if (model == null) continue;
            boolean newModel = prior == null || model != prior.model();
            if (newModel) model.setId(nextSyntheticId++);
            if (newModel || !figure.items().equals(prior.figure().items())
                    || !figure.visual().equipment().equals(prior.figure().visual().equipment())
                    || figure.visual().invisible() != prior.figure().visual().invisible()
                    || figure.visual().cushion() != prior.figure().visual().cushion()
                    || model instanceof net.minecraft.world.entity.decoration.ItemFrame
                       && !java.util.Objects.equals(figure.visual().decoration(), prior.figure().visual().decoration())) {
                CallSceneFrame.equip(model, figure);
            }
            if (prior == null ? !figure.emote().isEmpty() : !figure.emote().equals(prior.figure().emote())) {
                CallSceneFrame.playEmote(model, figure.emote());
            }
            remoteModels.put(figure.id(), new FigureModel(model, figure));
        }
        var action = frame.figures().getFirst().visual().action();
        if (action == null || action.swing() == null) {
            remoteSwingStarted = 0;
        } else if (!continuous || remoteAction == null || action.swingSequence() != remoteAction.swingSequence()) {
            remoteSwingStarted = now;
        }
        remoteAction = action;
        nextRemoteFrame = frame;
        previousLevel = mc.level;
        previousPeer = peer;
    }

    boolean failed() { return failed; }

    private void retry(long now, RuntimeException error) {
        ClientMod.LOG.warn("Phone camera could not render a frame", error);
        failed = true;
        nextFrame = now + RETRY_INTERVAL;
    }

    void capture(Minecraft mc, Player subject) { captureLocal(mc, subject, false); }

    void captureLocal(Minecraft mc, Player subject, boolean rear) {
        long now = System.nanoTime();
        if (now < nextFrame && (failed || source == subject && rear == sourceRear)) return;
        nextFrame = now + FRAME_INTERVAL;
        try {
            if (target == null) createTarget();
            float delta = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
            CallScene.Lens lens = rear ? rearLens(subject, delta) : selfieLens(mc.level, subject, delta);
            if (subject != mc.player && !rear) lens = smoothNearbyLens(mc.level, subject, lens, delta, now);
            CameraRenderState camera = cameraState(lens);
            drawWorld(mc, subject, lens, camera, delta, rear);
            source = subject;
            sourceRear = rear;
            remoteSource = null;
            failed = false;
        } catch (RuntimeException error) {
            retry(now, error);
        }
    }

    private CallScene.Lens smoothNearbyLens(ClientLevel level, Player subject, CallScene.Lens desired,
                                             float delta, long now) {
        long elapsed = now - nearbyTime;
        Vec3 body = subject.getPosition(delta);
        if (nearbyLens != null && source == subject && nearbyLevel == level && elapsed < 250_000_000L
                && nearbyPose == subject.getPose()
                && body.distanceToSqr(nearbySubjectPosition) < 9) {
            float alpha = (float) -Math.expm1(-elapsed / 55_000_000.0);
            Vec3 anchored = nearbyLens.position().add(body.subtract(nearbySubjectPosition));
            Vec3 position = anchored.distanceToSqr(desired.position()) < 2.25
                    ? anchored.lerp(desired.position(), alpha) : desired.position();
            if (level.clip(new ClipContext(subject.getEyePosition(delta), position, ClipContext.Block.VISUAL,
                    ClipContext.Fluid.NONE, subject)).getType() == HitResult.Type.MISS) {
                desired = CallSceneFrame.lens(position, new org.joml.Quaternionf(nearbyLens.orientation())
                        .slerp(desired.orientation(), alpha));
            }
        }
        nearbyLevel = level;
        nearbySubjectPosition = body;
        nearbyPose = subject.getPose();
        nearbyTime = now;
        return nearbyLens = desired;
    }

    private static CallScene.Lens rearLens(Player subject, float delta) {
        float pitch = Math.clamp(subject.getViewXRot(delta), -89.9f, 89.9f);
        Vec3 direction = Vec3.directionFromRotation(pitch, subject.getViewYRot(delta));
        Matrix4f view = new Matrix4f().lookAlong((float) direction.x, (float) direction.y, (float) direction.z, 0, 1, 0);
        return CallSceneFrame.lens(subject.getEyePosition(delta), view.getNormalizedRotation(new org.joml.Quaternionf()).conjugate());
    }

    static CallScene.Lens selfieLens(ClientLevel level, Player subject, float delta) {
        Vec3 body = subject.getPosition(delta);
        Vec3 eye = body.add(0, subject.getEyeHeight(), 0);
        Vec3 forward = Vec3.directionFromRotation(0, subject.getViewYRot(delta));
        Vec3 left = new Vec3(forward.z, 0, -forward.x);
        Vec3 focus = body.add(0, subject.getBbHeight() * .76, 0);
        Vec3 desired = eye.add(forward.scale(1.85)).add(left.scale(.25)).add(0, -.10, 0);
        if (subject.getPose() == net.minecraft.world.entity.Pose.SLEEPING && subject.getBedOrientation() != null) {
            Vec3 alongBed = Vec3.atLowerCornerOf(subject.getBedOrientation().getStep());
            Vec3 acrossBed = new Vec3(-alongBed.z, 0, alongBed.x);
            focus = body.subtract(alongBed.scale(.55)).add(0, .38, 0);
            desired = focus.add(acrossBed.scale(1.7)).add(alongBed.scale(.35)).add(0, 1.1, 0);
            eye = body.add(0, .48, 0);
        } else if (gliding(subject)) {
            // The gliding model extends well beyond the player's collision box.
            focus = body.add(0, .45, 0);
            desired = focus.add(forward.scale(2.85)).add(left.scale(.85)).add(0, 1.15, 0);
        } else if (subject.getVehicle() instanceof net.minecraft.world.entity.decoration.Cushion) {
            focus = body.add(0, .70, 0);
            desired = focus.add(forward.scale(2.05)).add(left.scale(.32)).add(0, .55, 0);
        }
        var hit = level.clip(new ClipContext(eye, desired, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, subject));
        if (hit.getType() != HitResult.Type.MISS) {
            if (gliding(subject)) {
                Vec3 otherSide = desired.subtract(left.scale(1.7));
                var otherHit = level.clip(new ClipContext(eye, otherSide, ClipContext.Block.VISUAL,
                        ClipContext.Fluid.NONE, subject));
                if (otherHit.getType() == HitResult.Type.MISS) return lensLookingAt(otherSide, focus);
                if (otherHit.getLocation().distanceToSqr(eye) > hit.getLocation().distanceToSqr(eye)) hit = otherHit;
            }
            Vec3 fromEye = hit.getLocation().subtract(eye);
            desired = eye.add(fromEye.normalize().scale(Math.max(.12, fromEye.length() - .14)));
        }
        return lensLookingAt(desired, focus);
    }

    private static CallScene.Lens lensLookingAt(Vec3 desired, Vec3 focus) {
        Vec3 direction = focus.subtract(desired).normalize();
        Matrix4f view = new Matrix4f().lookAlong((float) direction.x, (float) direction.y, (float) direction.z, 0, 1, 0);
        return new CallScene.Lens(desired, view, view.getNormalizedRotation(new org.joml.Quaternionf()).conjugate(),
                RANGE, (float) Math.tan(Math.toRadians(FOV / 2)));
    }

    static List<CallScene.Block> visibleBlocks(ClientLevel level, CallScene.Lens lens) {
        BlockPos origin = BlockPos.containing(lens.position());
        int radius = lens.range() + 1;
        int bottom = Math.max(level.getMinY(), origin.getY() - radius);
        int top = Math.min(level.getMaxY(), origin.getY() + radius);
        var blocks = new ArrayList<CallScene.Block>();
        var cursor = new BlockPos.MutableBlockPos();
        var sides = net.minecraft.core.Direction.values();
        for (int x = origin.getX() - radius; x <= origin.getX() + radius; x++) {
            for (int z = origin.getZ() - radius; z <= origin.getZ() + radius; z++) {
                if (!level.getChunkSource().hasChunk(x >> 4, z >> 4)) continue;
                for (int y = bottom; y <= top; y++) {
                    if (!lens.includes(x + .5, y + .5, z + .5, 1)) continue;
                    cursor.set(x, y, z);
                    var state = level.getBlockState(cursor);
                    if (state.isAir()) continue;
                    if (state.isSolidRender()) {
                        boolean enclosed = true;
                        for (var side : sides) {
                            if (!level.getBlockState(cursor.relative(side)).isSolidRender()) {
                                enclosed = false;
                                break;
                            }
                        }
                        if (enclosed) continue;
                    }
                    blocks.add(new CallScene.Block(cursor.immutable(), state));
                }
            }
        }
        if (blocks.size() <= 600) return blocks;
        blocks.sort(Comparator.comparingDouble(block -> block.pos().distToCenterSqr(lens.position())));
        return blocks.subList(0, 600);
    }

    private static CameraRenderState cameraState(CallScene.Lens lens) {
        CameraRenderState camera = new CameraRenderState();
        camera.pos = lens.position();
        camera.blockPos = BlockPos.containing(camera.pos);
        camera.initialized = true;
        camera.orientation = lens.orientation();
        return camera;
    }

    private static void submitEntities(Minecraft mc, Player subject, CameraRenderState camera,
                                       CallScene.Lens lens, float delta, PoseStack pose, SubmitNodeStorage nodes,
                                       boolean rear) {
        Vec3 origin = lens.position();
        AABB bounds = new AABB(origin.x, origin.y, origin.z, origin.x, origin.y, origin.z).inflate(RANGE);
        if (!rear) submitEntity(mc, subject, camera, delta, pose, nodes);
        mc.level.getEntities(subject, bounds, entity -> CallSceneFigureVisual.visible(entity, mc.player)
                        && lens.includes(entity.getX(), entity.getY() + entity.getBbHeight() * .5, entity.getZ(), 1))
                .stream()
                .sorted(Comparator.comparingDouble(entity -> entity.distanceToSqr(origin)))
                .limit(CallScene.MAX_ENTITIES - 1)
                .forEach(entity -> submitEntity(mc, entity, camera, delta, pose, nodes));
    }

    private static void submitEntity(Minecraft mc, Entity entity, CameraRenderState camera, float delta,
                                     PoseStack pose, SubmitNodeStorage nodes) {
        submitEntity(mc, entity, camera, delta, pose, nodes, null, 0, 1);
    }

    private static void submitEntity(Minecraft mc, Entity entity, CameraRenderState camera, float delta,
                                     PoseStack pose, SubmitNodeStorage nodes, CallSceneFrame.Figure figure,
                                     float actionAge, float swingProgress) {
        var action = figure == null ? null : figure.visual().action();
        if (action != null && entity instanceof Player player) action.prepare(player, actionAge);
        var dispatcher = mc.getEntityRenderDispatcher();
        var state = dispatcher.extractEntity(entity, delta);
        state.nameTag = null;
        state.outlineColor = 0;
        if (state instanceof net.minecraft.client.renderer.entity.state.AvatarRenderState avatar && gliding(entity)) {
            avatar.isFallFlying = true;
            avatar.pose = net.minecraft.world.entity.Pose.FALL_FLYING;
            avatar.fallFlyingTimeInTicks = Math.max(6, avatar.fallFlyingTimeInTicks);
        }
        if (figure != null) {
            if (figure.light() >= 0) state.lightCoords = figure.light();
            figure.visual().apply(mc, entity, state, camera.orientation);
            if (action != null && state instanceof net.minecraft.client.renderer.entity.state.AvatarRenderState avatar)
                action.apply(avatar, actionAge, swingProgress);
        }
        dispatcher.submit(state, camera, state.x - camera.pos.x, state.y - camera.pos.y,
                state.z - camera.pos.z, pose, nodes);
    }

    void close() {
        if (target != null) target.destroyBuffers();
        if (projection != null) projection.close();
        if (weather != null) weather.close();
        weather = null;
        target = null;
        projection = null;
        source = null;
        remoteSource = null;
        failed = false;
        nextFrame = 0;
        nextRemoteFrame = null;
        previousLevel = blockLevel = null;
        previousPeer = null;
        blockLens = nearbyLens = null;
        nearbyLevel = null;
        localBlocks = List.of();
        remoteModels.clear();
        earlierFigures.clear();
        remoteMotions.clear();
        remoteAction = null;
        remoteSwingStarted = 0;
        nextModelTick = 0;
        lastRemoteAlpha = 0;
    }

    private void createTarget() {
        target = new TextureTarget("Phone call camera", frameWidth * resolutionScale, frameHeight * resolutionScale,
                com.mojang.renderpearl.api.GpuFormat.RGBA8_UNORM, com.mojang.renderpearl.api.GpuFormat.D32_FLOAT);
        projection = new ProjectionMatrixBuffer("Phone call camera projection");
    }

    private void block(Minecraft mc, SubmitNodeStorage nodes, PoseStack pose, BlockPos pos,
                       net.minecraft.world.level.block.state.BlockState state, int light, int[] tints) {
        var model = mc.getModelManager().getBlockStateModelSet().get(state);
        var parts = new java.util.ArrayList<net.minecraft.client.renderer.block.dispatch.BlockStateModelPart>(1);
        model.collectParts(net.minecraft.util.RandomSource.create(state.getSeed(pos)), parts);
        var type = model.hasMaterialFlag(net.minecraft.client.resources.model.geometry.BakedQuad.FLAG_TRANSLUCENT)
                ? net.minecraft.client.renderer.rendertype.RenderTypes.translucentMovingBlock()
                : net.minecraft.client.renderer.rendertype.RenderTypes.cutoutMovingBlock();
        nodes.submitBlockModel(pose, type, parts, tints, light, OverlayTexture.NO_OVERLAY, 0);
    }

    private void drawWorld(Minecraft mc, Player subject, CallScene.Lens lens,
                           CameraRenderState camera, float delta, boolean rear) {
        var nodes = new SubmitNodeStorage();
        var pose = new PoseStack();
        long now = System.nanoTime();
        if (blockLens == null || blockLevel != mc.level || now >= nextBlocks
                || blockLens.position().distanceToSqr(lens.position()) > .64
                || Math.abs(blockLens.orientation().dot(lens.orientation())) < .996) {
            localBlocks = visibleBlocks(mc.level, lens);
            blockLevel = mc.level;
            blockLens = lens;
            nextBlocks = now + BLOCK_INTERVAL;
        }
        for (var block : localBlocks) {
            var pos = block.pos();
            var state = block.state();
            pose.pushPose();
            pose.translate(pos.getX() - camera.pos.x, pos.getY() - camera.pos.y, pos.getZ() - camera.pos.z);
            if (state.getRenderShape() == RenderShape.MODEL) {
                var colors = mc.getBlockColors().getTintSources(state);
                int[] tints = new int[colors.size()];
                for (int i = 0; i < tints.length; i++) tints[i] = colors.get(i).colorInWorld(state, mc.level, pos);
                int light = net.minecraft.util.LightCoordsUtil.pack(
                        CallScene.light(mc.level, pos, LightLayer.BLOCK), CallScene.light(mc.level, pos, LightLayer.SKY));
                block(mc,nodes,pose,pos,state,light,tints);
            }
            if (state.hasBlockEntity()) {
                var blockEntity = mc.level.getBlockEntity(pos);
                if (blockEntity != null) {
                    var dispatcher = mc.getBlockEntityRenderDispatcher();
                    var render = dispatcher.tryExtractRenderState(blockEntity, delta, null, false);
                    if (render != null) dispatcher.submit(render, pose, nodes, camera);
                }
            }
            pose.popPose();
        }
        submitEntities(mc, subject, camera, lens, delta, pose, nodes, rear);
        perspective.setupPerspective(.06f, RANGE + 1, FOV, frameWidth, frameHeight);
        var frustum = new Frustum(lens.view(), perspective.getMatrix(new Matrix4f()));
        frustum.prepare(camera.pos.x, camera.pos.y, camera.pos.z);
        weatherState.reset();
        if (mc.level.getRainLevel(delta) > 0) {
            if (weather == null) weather = new WeatherEffectRenderer();
            weather.extractRenderState(mc.level, delta, camera.pos, weatherState);
        }
        try {
            mc.particleEngine.extract(particles, frustum, new ParticleLens(lens), delta);
            particles.submit(nodes, camera);
            var color = mc.level.environmentAttributes().getValue(EnvironmentAttributes.SKY_COLOR, camera.pos);
            render(mc, lens, new Vector4f(color.x(),color.y(),color.z(),1), nodes, weatherState);
        } finally {
            particles.reset();
        }
    }

    private CallScene.Lens interpolateLens(CallSceneFrame frame, float alpha) {
        var q = new org.joml.Quaternionf(initialLens.orientation()).slerp(frame.lens().orientation(), alpha);
        return CallSceneFrame.lens(initialLens.position().lerp(frame.lens().position(), alpha), q);
    }

    private void drawRemote(Minecraft mc, CallSceneFrame frame, float alpha, boolean tickModels, float modelDelta, long now) {
        var lens = interpolateLens(frame, alpha);
        var q = lens.orientation();
        var camera=cameraState(lens);
        var nodes=new SubmitNodeStorage();
        var pose=new PoseStack();
        for(var cell:frame.blocks()){
            var state=net.minecraft.world.level.block.Block.stateById(cell.model());
            if(state.getRenderShape()!=RenderShape.MODEL)continue;
            var pos=cell.pos();
            pose.pushPose();
            pose.translate(pos.getX()-camera.pos.x,pos.getY()-camera.pos.y,pos.getZ()-camera.pos.z);
            block(mc,nodes,pose,pos,state,cell.light(),cell.tints());
            pose.popPose();
        }
        for (var figure : frame.figures()) {
            var present = remoteModels.get(figure.id());
            if (present == null || present.figure() != figure) continue;
            var model = present.model();
            var prior = earlierFigures.get(figure.id());
            CallSceneFrame.poseEntity(model, figure, prior, relativeShift, alpha);
            if (tickModels) {
                model.tickCount++;
                var motion = now - interpolateFrom < interpolateFor + 90_000_000L
                        ? remoteMotions.getOrDefault(figure.id(), Vec3.ZERO) : Vec3.ZERO;
                model.setDeltaMovement(motion);
                if (model instanceof net.minecraft.world.entity.LivingEntity living) {
                    float speed = Math.min(1, (float) motion.horizontalDistance() * 5);
                    living.walkAnimation.update(speed, .4f, 1);
                }
            }
            if (!figure.emote().isEmpty()) CallSceneFrame.updateEmote(model, modelDelta, tickModels);
            float actionAge = Math.clamp((now - interpolateFrom) / 50_000_000f, 0, 20);
            var action = figure.visual().action();
            float swingProgress = remoteSwingStarted != 0 && action != null && action.swing() != null
                    ? (now - remoteSwingStarted) / (50_000_000f * action.swing().durationTicks()) : 1;
            submitEntity(mc, model, camera, modelDelta, pose, nodes, figure, actionAge, swingProgress);
        }
        if(!frame.vapor().isEmpty()){
            var cloud=new net.minecraft.client.renderer.state.level.QuadParticleRenderState();
            var sprite=mc.getAtlasManager().getAtlasOrThrow(net.minecraft.data.AtlasIds.PARTICLES).getSprite(
                    net.minecraft.resources.Identifier.fromNamespaceAndPath("vaporworks","particle/vapor_cloud"));
            for(var puff:frame.vapor()){
                var pos=puff.pos().subtract(camera.pos);
                cloud.add(net.minecraft.client.particle.SingleQuadParticle.Layer.TRANSLUCENT,
                        (float)pos.x,(float)pos.y,(float)pos.z,q.x,q.y,q.z,q.w,puff.size(),
                        sprite.getU0(),sprite.getU1(),sprite.getV0(),sprite.getV1(),puff.color(),puff.light());
            }
            cloud.submit(nodes,camera);
        }
        perspective.setupPerspective(.06f,RANGE+1,FOV,frameWidth,frameHeight);
        render(mc,lens,frame.sky(),nodes,frame.weather());
    }

    private void render(Minecraft mc, CallScene.Lens lens, Vector4f sky, SubmitNodeStorage nodes,
                        WeatherRenderState precipitation) {
        boolean wet=!precipitation.rainColumns.isEmpty()||!precipitation.snowColumns.isEmpty();
        if(wet){
            if(weather==null)weather=new WeatherEffectRenderer();
            weather.prepare(lens.position(),precipitation);
        }
        var originalProjection = RenderSystem.getProjectionMatrixBuffer();
        var originalType = RenderSystem.getProjectionType();
        var modelView = RenderSystem.getModelViewStack();
        modelView.pushMatrix().set(lens.view());
        try {
            RenderSystem.setProjectionMatrix(projection.getBuffer(perspective), ProjectionType.PERSPECTIVE);
            var features = mc.gameRenderer.featureRenderDispatcher();
            var encoder = RenderSystem.getDevice().createCommandEncoder();
            try (var frame = features.prepareFrame(nodes);
                 var pass = encoder.createRenderPass(() -> "Phone call view",
                         target.getColorTextureView(), java.util.Optional.of(sky),
                         target.getDepthTextureView(), java.util.OptionalDouble.of(0))) {
                RenderSystem.bindDefaultUniforms(pass);
                net.minecraft.client.renderer.feature.FeatureRenderDispatcher.renderAllFeatures(pass, frame);
                if (wet) weather.render(precipitation, pass);
            }
        } finally {
            modelView.popMatrix();
            RenderSystem.setProjectionMatrix(originalProjection, originalType);
        }
    }

    com.mojang.blaze3d.pipeline.RenderTarget renderTarget() {
        return target;
    }

    /** The live call frame as a sampled texture, for the 3D handset display. */
    com.mojang.renderpearl.api.textures.GpuTextureView displayView() {
        return target == null ? null : target.getColorTextureView();
    }

    com.mojang.renderpearl.api.textures.GpuSampler displaySampler() {
        return RenderSystem.getSamplerCache().getClampToEdge(com.mojang.renderpearl.api.textures.FilterMode.LINEAR);
    }

    void blit(GuiGraphicsExtractor graphics, int x, int y, int w, int h, float u, float v) {
        graphics.blit(target.getColorTextureView(), RenderSystem.getSamplerCache()
                        .getClampToEdge(com.mojang.renderpearl.api.textures.FilterMode.LINEAR),
                x, y, x + w, y + h, u, 1 - u, 1 - v, v);
    }
}
