package com.createfly.vaporworks.clientonly.mixin;
import net.minecraft.client.renderer.ShaderManager;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import java.util.Set;
/** Redirect only the six known CreateBB post chains to adjustable equivalents. */
@Mixin(ShaderManager.class)
public class VisualShaderMixin {
    private static final Set<String> vaporworks$effects=Set.of("visual_a","aftereffect","visual_b","aftereffect_b","visual_c","aftereffect_c");
    @ModifyVariable(method="getPostChain",at=@At("HEAD"),argsOnly=true,ordinal=0)
    private Identifier vaporworks$adjustable(Identifier id){
        return id.getNamespace().equals("vaporfx")&&vaporworks$effects.contains(id.getPath())?Identifier.fromNamespaceAndPath("vaporworks","vaporfx_"+id.getPath()):id;
    }
}
