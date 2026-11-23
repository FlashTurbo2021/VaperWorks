package com.createfly.vaporworks.clientonly;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.InactivityFpsLimit;
import net.minecraft.client.gui.screens.*;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Locale;

/** Opt-in isolated localhost benchmark; independent of VaperWorks classes for A/B. */
public final class PerfVerification implements ClientModInitializer {
    private static final ArrayList<Double> frames = new ArrayList<>();
    private static long last, sampleStart;
    private static boolean measuring;
    private int ticks, phase;
    private long start, joined;
    @Override public void onInitializeClient() { ClientTickEvents.END_CLIENT_TICK.register(this::tick); }
    public static void frame() {
        long now = System.nanoTime();
        if (measuring && last != 0) frames.add((now-last)/1e6);
        last=now;
    }
    private void tick(Minecraft mc) {
        if (start==0) start=System.nanoTime();
        ticks++;
        mc.options.pauseOnLostFocus=false;
        mc.options.enableVsync().set(false);
        mc.options.framerateLimit().set(260);
        mc.options.inactivityFpsLimit().set(InactivityFpsLimit.MINIMIZED);
        if (ticks==1) {
            org.lwjgl.glfw.GLFW.glfwSwapInterval(0);
            org.lwjgl.glfw.GLFW.glfwHideWindow(mc.getWindow().handle());
            org.lwjgl.glfw.GLFW.glfwSetWindowSize(mc.getWindow().handle(),1280,800);
            mc.options.renderDistance().set(10);
        }
        try {
            if (System.nanoTime()-start>180_000_000_000L) throw new AssertionError("Benchmark timed out: "+mc.screen);
            if (phase==0 && (mc.screen instanceof TitleScreen || mc.screen instanceof AccessibilityOnboardingScreen)) {
                mc.setScreen(new net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen(new TitleScreen()));
            } else if (phase==0 && mc.screen instanceof net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen) {
                var data=new ServerData("Isolated benchmark","127.0.0.1:25590",ServerData.Type.OTHER);
                ConnectScreen.startConnecting(new TitleScreen(),mc,ServerAddress.parseString(data.ip),data,false,null);
                phase=1;
            }
            if (phase==1 && mc.player!=null && mc.level!=null && mc.screen==null) {
                mc.player.connection.sendCommand("gamemode spectator");
                mc.player.connection.sendCommand("tp @s 0.5 100 0.5 0 20");
                mc.player.connection.sendCommand("time set noon");
                mc.player.connection.sendCommand("gamerule minecraft:advance_time false");
                mc.player.connection.sendCommand("weather clear");
                mc.player.connection.sendCommand("clear @s");
                joined=System.nanoTime(); phase=2;
            }
            if (phase==2 && System.nanoTime()-joined>40_000_000_000L) {
                if (!mc.player.getMainHandItem().isEmpty() || !mc.player.getOffhandItem().isEmpty()) throw new AssertionError("Hands not empty");
                frames.clear();last=0;sampleStart=System.nanoTime();measuring=true;phase=3;
            }
            if (phase==3 && System.nanoTime()-sampleStart>30_000_000_000L) {
                measuring=false;
                var sorted=new ArrayList<>(frames); sorted.sort(Double::compare);
                double sum=frames.stream().mapToDouble(Double::doubleValue).sum();
                String result=String.format(Locale.ROOT,"PASS: sodium=%s vaporworks=%s frames=%d meanFps=%.2f medianMs=%.3f p95Ms=%.3f p99Ms=%.3f over50ms=%d window=%dx%d renderDistance=%d\n",
                    FabricLoader.getInstance().isModLoaded("sodium"),FabricLoader.getInstance().isModLoaded("vaporworks"),frames.size(),frames.size()*1000/sum,sorted.get(sorted.size()/2),sorted.get((int)(sorted.size()*.95)),sorted.get((int)(sorted.size()*.99)),frames.stream().filter(v->v>50).count(),mc.getWindow().getWidth(),mc.getWindow().getHeight(),mc.options.renderDistance().get());
                Files.writeString(mc.gameDirectory.toPath().resolve("verification.txt"),result);
                Files.writeString(mc.gameDirectory.toPath().resolve("frame-times-ms.csv"),"frame_ms\n"+frames.stream().map(Object::toString).collect(java.util.stream.Collectors.joining("\n")));
                phase=4;mc.stop();
            }
        } catch(Throwable e) { throw new RuntimeException("Isolated performance check",e); }
    }
}
