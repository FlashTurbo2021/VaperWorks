package com.createfly.vaporworks;

import com.google.gson.Gson;
import com.mojang.serialization.Codec;
import java.util.*;

/** Immutable account values; the world owns them, never an item stack. */
public final class PhoneData {
    public static final Gson JSON = new Gson();
    public static final int START_COINS = 500, DAILY_COINS = 200, MAX_COINS = 1_000_000;
    public record Message(String from, String fromName, String to, String toName, String body, long time, String kind, String ref, int duration) {
        public Message(String from,String fromName,String to,String toName,String body,long time) {
            this(from,fromName,to,toName,body,time,"text","",0);
        }
        public String mediaKind() { return kind==null?"text":kind; }
    }
    public record Account(String name, int coins, long daily, List<Message> messages) {
        public Account { coins = Math.clamp(coins, 0, MAX_COINS); messages = List.copyOf(messages); }
        public Account balance(int value) { return new Account(name, value, daily, messages); }
        public Account append(Message message) {
            var list = new ArrayList<>(messages); list.add(message);
            return new Account(name, coins, daily, list);
        }
    }
    public record Group(String id,String name,String owner,List<String> members,boolean channel,List<String> admins) {
        public Group { members=List.copyOf(members); admins=admins==null?List.of():admins.stream().filter(members::contains).filter(id0->!id0.equals(owner)).distinct().toList(); }
        public Group(String id,String name,String owner,List<String> members){this(id,name,owner,members,false,List.of());}
        public boolean canPost(String id){return members.contains(id)&&(!channel||owner.equals(id)||admins.contains(id));}
    }
    public record Contact(String id, String name, boolean online) {}
    public record Offer(String id, String item, int count, int price) {}
    public record Snapshot(boolean open, String self, int coins, long dailyInSeconds,
                           List<Contact> contacts, List<Message> messages, List<Offer> offers,
                           String status, int a, int b, int c, long spin, double buyerBalance, int elytraPrice, long elytraUntil, boolean elytraAvailable, long phoneEnergy, int phoneColor, int paintPrice, int discPrice, boolean discsAvailable, int soundMode, int ringtone, int notification, int elytraMinutes) {}
    public static final Codec<Account> ACCOUNT_CODEC = Codec.STRING.xmap(
        json -> JSON.fromJson(json, Account.class), account -> JSON.toJson(account));
    public static int payout(int a, int b, int c, int bet) {
        if (a == b && b == c) return bet * (a == 5 ? 20 : 8);
        if (a == b || a == c || b == c) return bet;
        return 0;
    }
    public static String cursor(Message m){return m.time()+":"+m.from();}
    public static List<Message> dialog(List<Message> source,String self,String target){return source.stream().filter(m->m.to().equals(target)||(m.to().equals(self)&&m.from().equals(target))).toList();}
    private PhoneData() {}
}
