package com.createfly.vaporworks;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import java.util.*;

/** One bounded media transfer per player, paced by the authoritative cellular signal. */
public final class PhoneTransfers {
    private static final class Job {
        final String label;final ItemStack phone;final long total;final Runnable done;
        long left,lastProgress;int progress;
        Job(ServerPlayer p,String label,long bytes,Runnable done){this.label=label;phone=PhoneService.heldPhone(p);total=Math.max(1,bytes);left=total;this.done=done;lastProgress=p.level().getGameTime();}
    }
    private static final Map<UUID,Job> jobs=new HashMap<>();
    public static boolean queue(ServerPlayer p,String label,long bytes,Runnable done){
        if(jobs.containsKey(p.getUUID()))return false;
        jobs.put(p.getUUID(),new Job(p,label,bytes,done));PhoneComms.push(p,label);return true;
    }
    public static String label(UUID id){var j=jobs.get(id);return j==null?"":j.label;}
    public static int progress(UUID id){var j=jobs.get(id);return j==null?0:j.progress;}
    public static void cancel(UUID id){jobs.remove(id);}
    public static void tick(MinecraftServer server){
        for(var entry:new ArrayList<>(jobs.entrySet())){
            UUID id=entry.getKey();var j=entry.getValue();var p=server.getPlayerList().getPlayer(id);
            if(p==null||!PhoneService.activeSession(p)||PhoneService.heldPhone(p)!=j.phone){jobs.remove(id,j);continue;}
            long tick=p.level().getGameTime();int speed=CellularNetwork.bytesPerTick(CellularNetwork.bars(p));
            if(speed>0){j.left=Math.max(0,j.left-speed);j.lastProgress=tick;}else if(tick-j.lastProgress>2400){jobs.remove(id,j);PhoneComms.push(p,"Передача отменена: слишком долго нет сети");continue;}
            j.progress=(int)(100*(j.total-j.left)/j.total);
            if(j.left==0){jobs.remove(id,j);j.done.run();}
            else if(tick%20==0)PhoneComms.push(p,"");
        }
    }
    public static void clear(){jobs.clear();}
    private PhoneTransfers(){}
}
