package com.createfly.vaporworks;
import java.util.*;
import com.mojang.serialization.JsonOps;
import net.minecraft.server.MinecraftServer;
final class PhoneSupportVerification {
    static int checks;
    static void check(boolean value,String text){if(!value)throw new AssertionError(text);checks++;}
    static int run(MinecraftServer server)throws Exception{
        var alice=PhoneChatVerification.player(server,"SupportAlice");var bob=PhoneChatVerification.player(server,"SupportBob");var admin=PhoneChatVerification.player(server,"SupportAdmin");
        String target=PhoneSupport.PREFIX+alice.getUUID();
        check(PhoneSupport.contacts(alice).size()==1,"Own support shortcut exists before first message");
        check(PhoneChat.deliver(alice,target,"text","",0,"Help please",1),"Owner opens ticket");
        check(!PhoneChat.deliver(bob,target,"text","",0,"forged",2),"Outsider cannot inject reply");
        check(PhoneSupport.read(bob,target).isEmpty(),"Guessed target cannot expose history");
        check(!PhoneSupport.canRead(alice,"support:broken"),"Malformed target rejected");
        PhoneSupport.close(alice,target,true);check(!PhoneSupport.contacts(alice).getFirst().name().endsWith("Закрыто"),"Player cannot close ticket by forged request");
        try{Class.forName("net.luckperms.api.LuckPermsProvider");}catch(ClassNotFoundException e){return checks;}
        final boolean[] grant={true};
        var permission=PhoneSpyVerification.stub(net.luckperms.api.cacheddata.CachedPermissionData.class,(m,a)->m.getName().equals("checkPermission")&&a[0].equals("vaporworks.phone.support")?(grant[0]?net.luckperms.api.util.Tristate.TRUE:net.luckperms.api.util.Tristate.FALSE):net.luckperms.api.util.Tristate.FALSE);
        var cache=PhoneSpyVerification.stub(net.luckperms.api.cacheddata.CachedDataManager.class,(m,a)->permission);
        var user=PhoneSpyVerification.stub(net.luckperms.api.model.user.User.class,(m,a)->m.getName().equals("getCachedData")?cache:null);
        var users=PhoneSpyVerification.stub(net.luckperms.api.model.user.UserManager.class,(m,a)->m.getName().equals("getUser")&&a[0].equals(admin.getUUID())?user:null);
        var options=PhoneSpyVerification.stub(net.luckperms.api.query.QueryOptions.class,(m,a)->null);
        var contexts=PhoneSpyVerification.stub(net.luckperms.api.context.ContextManager.class,(m,a)->m.getName().equals("getQueryOptions")?Optional.of(options):options);
        var api=PhoneSpyVerification.stub(net.luckperms.api.LuckPerms.class,(m,a)->m.getName().equals("getUserManager")?users:m.getName().equals("getContextManager")?contexts:null);
        var register=net.luckperms.api.LuckPermsProvider.class.getDeclaredMethod("register",net.luckperms.api.LuckPerms.class);register.setAccessible(true);register.invoke(null,api);
        try{
            check(PhoneSupport.canRead(admin,target),"Support permission grants ticket access");
            check(!PhoneSpy.allowed(admin),"Support permission does not grant surveillance");
            check(PhoneSupport.read(admin,target).size()==1,"Staff reads existing ticket history");
            check(PhoneChat.deliver(admin,target,"text","",0,"Staff reply",3),"Staff can reply");
            check(PhoneSupport.read(alice,target).size()==2,"Offline owner receives persisted reply");
            PhoneSupport.close(admin,target,true);check(PhoneSupport.contacts(alice).getFirst().name().endsWith("Закрыто"),"Staff closes ticket");
            PhoneChat.deliver(alice,target,"voice","test-ref",5,"Voice",4);check(PhoneSupport.contacts(alice).getFirst().name().endsWith("Открыто"),"New player message reopens ticket");
            check(PhoneSupport.ownsMedia(admin,"voice","test-ref")&&!PhoneSupport.ownsMedia(bob,"voice","test-ref"),"Support media restricted to participants and staff");
            var ticket=new PhoneSupport.Ticket(alice.getUUID().toString(),"Alice",false,PhoneSupport.read(alice,target));var encoded=PhoneSupport.CODEC.encodeStart(JsonOps.INSTANCE,ticket).getOrThrow();check(PhoneSupport.CODEC.parse(JsonOps.INSTANCE,encoded).getOrThrow().equals(ticket),"Ticket history and status survive persistence codec");
            grant[0]=false;check(PhoneSupport.read(admin,target).isEmpty(),"Revoked permission immediately denies history");check(!PhoneChat.deliver(admin,target,"text","",0,"forged",5),"Revoked staff cannot reply");check(!PhoneSupport.ownsMedia(admin,"voice","test-ref"),"Revoked staff cannot load media");
        }finally{var unregister=net.luckperms.api.LuckPermsProvider.class.getDeclaredMethod("unregister");unregister.setAccessible(true);unregister.invoke(null);}
        System.out.println("PHONE_SUPPORT_CHECKS="+checks);return checks;
    }
}
