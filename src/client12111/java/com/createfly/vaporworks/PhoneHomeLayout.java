package com.createfly.vaporworks;

import java.util.*;

/** Persistent sparse launcher grid: empty pages cost no per-page allocations. */
public final class PhoneHomeLayout {
    public static int migrateSlot(int old){return old>=8&&old<12?old+8:old/12*20+old%12+8;}
    public static boolean dock(int slot){return slot>=16&&slot<20;}
    public static void ensure(Map<String,Integer> slots,List<String> apps){
        slots.keySet().retainAll(apps);Set<Integer> used=new HashSet<>();
        for(String id:apps){Integer slot=slots.get(id);if(slot==null||slot<0||(slot>=20&&slot%20>=16)||!used.add(slot))slots.remove(id);}
        for(String id:apps)if(!slots.containsKey(id)){int slot=0;while(used.contains(slot)||slot%20>=16)slot++;slots.put(id,slot);used.add(slot);}
    }
    public static void move(Map<String,Integer> slots,String id,int target){
        if(!slots.containsKey(id)||target<0||(target>=20&&target%20>=16))return;int old=slots.get(id);
        for(String other:new ArrayList<>(slots.keySet()))if(!other.equals(id)&&slots.get(other)==target){slots.put(other,old);break;}
        slots.put(id,target);
    }
    public static void compactPages(Map<String,Integer> slots){
        var occupied=new TreeSet<Integer>();for(int v:slots.values())if(!dock(v))occupied.add(v/20);var pages=new HashMap<Integer,Integer>();int n=0;for(int page:occupied)pages.put(page,n++);slots.replaceAll((id,slot)->dock(slot)?slot:pages.get(slot/20)*20+slot%20);
    }
    public static int pages(Map<String,Integer> slots){return Math.max(1,1+slots.values().stream().mapToInt(i->i/20).max().orElse(0));}
    private PhoneHomeLayout(){}
}
