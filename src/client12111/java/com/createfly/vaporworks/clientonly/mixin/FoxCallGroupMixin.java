package com.createfly.vaporworks.clientonly.mixin;

import com.createfly.vaporworks.clientonly.CallCompatibility;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Optional Fox adapter: preserves its signalling and password handling. */
@Pseudo
@Mixin(targets="dev.yukiinotenshi.simplephonepromax.VoicechatPluginImpl",remap=false)
public abstract class FoxCallGroupMixin {
    @ModifyArg(method={"createGroup(Ljava/lang/String;Ljava/lang/String;)Z","createPrivateGroup(Ljava/lang/String;Ljava/lang/String;)Z"},at=@At(value="INVOKE",target="Lde/maxhenkel/voicechat/net/CreateGroupPacket;<init>(Ljava/lang/String;Ljava/lang/String;Lde/maxhenkel/voicechat/api/Group$Type;)V"),index=2,require=0,remap=false)
    private static de.maxhenkel.voicechat.api.Group.Type vaperworks$groupType(de.maxhenkel.voicechat.api.Group.Type original){
        if(!CallCompatibility.customGroup("fox"))return original;
        return (switch(CallCompatibility.groupMode("fox")){case "OPEN"->de.maxhenkel.voicechat.api.Group.Type.OPEN;case "ISOLATED"->de.maxhenkel.voicechat.api.Group.Type.ISOLATED;default->de.maxhenkel.voicechat.api.Group.Type.NORMAL;});
    }
}
