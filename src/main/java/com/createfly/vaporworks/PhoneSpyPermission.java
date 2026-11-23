package com.createfly.vaporworks;
import net.luckperms.api.LuckPermsProvider;
import net.minecraft.server.level.ServerPlayer;
/** Isolated optional integration: no LuckPerms means no surveillance access. */
final class PhoneSpyPermission {
    static boolean allowed(ServerPlayer player) {
        return allowed(player,"vaporworks.phone.spy");
    }
    static boolean allowed(ServerPlayer player,String permission) {
        try {
            var api=LuckPermsProvider.get();var user=api.getUserManager().getUser(player.getUUID());
            if(user==null)return false;
            var options=api.getContextManager().getQueryOptions(user).orElse(api.getContextManager().getStaticQueryOptions());
            return user.getCachedData().getPermissionData(options).checkPermission(permission).asBoolean();
        } catch(IllegalStateException | LinkageError e){return false;}
    }
}
