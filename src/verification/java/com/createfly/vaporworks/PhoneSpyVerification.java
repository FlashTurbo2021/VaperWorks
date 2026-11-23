package com.createfly.vaporworks;
import java.util.*;
import java.lang.reflect.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import io.netty.buffer.Unpooled;

final class PhoneSpyVerification {
    static int checks;
    static void check(boolean value,String message){if(!value)throw new AssertionError(message);checks++;}
    interface Answer {Object answer(Method method,Object[] args);}
    @SuppressWarnings("unchecked") static <T>T stub(Class<T> type,Answer answer){return (T)Proxy.newProxyInstance(type.getClassLoader(),new Class<?>[]{type},(p,m,a)->answer.answer(m,a));}
    static int run(MinecraftServer server) throws Exception {
        var alice=PhoneChatVerification.player(server,"SpyAlice");var bob=PhoneChatVerification.player(server,"SpyBob");var admin=PhoneChatVerification.player(server,"SpyAdmin");
        String ai=alice.getUUID().toString(),bi=bob.getUUID().toString();long now=System.currentTimeMillis();
        check(!PhoneSpy.allowed(admin),"No LuckPerms provider grants no surveillance, including operators");
        PhoneChat.deliver(alice,bi,"text","",0,"Private text",now);
        var accounts=PhoneService.accounts(alice);
        check(PhoneSpy.chats(accounts,ai).getFirst().id().equals(bi),"Outgoing private dialog listed");
        check(PhoneSpy.chats(accounts,bi).getFirst().id().equals(ai),"Incoming private dialog listed");
        check(PhoneSpy.read(accounts,ai,bi).size()==1,"Read resolves owner's dialog");
        check(PhoneSpy.read(accounts,bi,ai).size()==1,"Incoming history readable");
        check(PhoneSpy.read(accounts,UUID.randomUUID().toString(),bi).isEmpty(),"Unknown owner yields no history");
        PhoneSpy.request(admin,ai,bi,"",now);check(!PhoneSpy.watched(alice.getUUID()),"Unauthorized request cannot create a viewing lease");
        if(Boolean.getBoolean("vaporworks.spyTestApi"))throw new AssertionError("Unused test flag");
        try {Class.forName("net.luckperms.api.LuckPermsProvider");}catch(ClassNotFoundException absent){return checks;}
        return granted(server,alice,bob,admin,now);
    }
    static int granted(MinecraftServer server,net.minecraft.server.level.ServerPlayer alice,net.minecraft.server.level.ServerPlayer bob,net.minecraft.server.level.ServerPlayer admin,long now) throws Exception {
        final boolean[] grant={true};
        var permission=stub(net.luckperms.api.cacheddata.CachedPermissionData.class,(m,a)->m.getName().equals("checkPermission")&&a[0].equals("vaporworks.phone.spy")?(grant[0]?net.luckperms.api.util.Tristate.TRUE:net.luckperms.api.util.Tristate.FALSE):null);
        var cache=stub(net.luckperms.api.cacheddata.CachedDataManager.class,(m,a)->permission);
        var user=stub(net.luckperms.api.model.user.User.class,(m,a)->m.getName().equals("getCachedData")?cache:null);
        var users=stub(net.luckperms.api.model.user.UserManager.class,(m,a)->m.getName().equals("getUser")&&a[0].equals(admin.getUUID())?user:null);
        var options=stub(net.luckperms.api.query.QueryOptions.class,(m,a)->null);
        var contexts=stub(net.luckperms.api.context.ContextManager.class,(m,a)->m.getName().equals("getQueryOptions")?Optional.of(options):options);
        var api=stub(net.luckperms.api.LuckPerms.class,(m,a)->m.getName().equals("getUserManager")?users:m.getName().equals("getContextManager")?contexts:null);
        var register=net.luckperms.api.LuckPermsProvider.class.getDeclaredMethod("register",net.luckperms.api.LuckPerms.class);register.setAccessible(true);register.invoke(null,api);
        try {
            check(PhoneSpy.allowed(admin),"Explicit permission grants inspection");check(!PhoneSpy.allowed(alice),"Other users remain denied");
            String ai=alice.getUUID().toString(),bi=bob.getUUID().toString();
            PhoneSpy.request(admin,ai,bi,"",now);check(PhoneSpy.watched(alice.getUUID())&&PhoneSpy.watched(bob.getUUID()),"Both private chat participants see active inspection");
            var outsider=PhoneChatVerification.player(server,"SpyOutside");check(!PhoneSpy.watched(outsider.getUUID()),"Unrelated users have no warning");
            PhoneSpy.stop(admin.getUUID());check(!PhoneSpy.watched(alice.getUUID()),"Stopping removes warning");
            PhoneSpy.request(admin,ai,bi,"",now);grant[0]=false;PhoneSpy.request(admin,ai,bi,"",now+200);check(!PhoneSpy.watched(alice.getUUID()),"Revoked permission removes access on next request");
            grant[0]=true;PhoneSpy.request(admin,ai,bi,"",now-4000);PhoneSpy.tick(server);check(!PhoneSpy.watched(alice.getUUID()),"Expired/disconnected viewing lease removed");
            PhoneChat.create(alice,"Surveillance group",bi);String group=PhoneChat.contacts(alice).getFirst().id();PhoneChat.deliver(alice,group,"text","",0,"Group message",now);
            PhoneSpy.request(admin,ai,group,"",now);check(PhoneSpy.watched(bob.getUUID()),"Silent group participant also sees inspection");
            var before=PhoneService.accounts(alice);PhoneSpy.request(admin,ai,group,"",now+100);check(before.equals(PhoneService.accounts(alice)),"Inspection changes neither account nor messages");
            var state=new PhoneSpy.State(true,true,ai,bi,PhoneSpy.owners(before),PhoneSpy.chats(before,ai),PhoneSpy.read(before,ai,bi),false);
            var buf=new RegistryFriendlyByteBuf(Unpooled.buffer(),server.registryAccess());try{PhonePayload.Spy.CODEC.encode(buf,new PhonePayload.Spy(state));check(PhonePayload.Spy.CODEC.decode(buf).state().equals(state),"Inspection payload network roundtrip");}finally{buf.release();}
        } finally {var unregister=net.luckperms.api.LuckPermsProvider.class.getDeclaredMethod("unregister");unregister.setAccessible(true);unregister.invoke(null);PhoneSpy.clear();}
        return checks;
    }
}
