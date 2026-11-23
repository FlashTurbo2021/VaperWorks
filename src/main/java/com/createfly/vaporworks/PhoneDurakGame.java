package com.createfly.vaporworks;
import java.util.*;
/** Server-owned 36-card throw-in Durak. Only sanitized View leaves the server. */
public final class PhoneDurakGame {
    public static final class Seat {public final String id,name;public boolean bot;public final List<Integer> hand=new ArrayList<>();public Seat(String id,String name,boolean bot){this.id=id;this.name=name;this.bot=bot;}}
    public record Player(String id,String name,int cards,boolean bot,boolean out){}
    public record View(String room,String owner,boolean started,boolean over,String status,List<Player> players,List<Integer> hand,List<Integer> attacks,List<Integer> covers,int trump,int deck,int discarded,int attacker,int defender,int limit,boolean taking,long revision){}
    public final String id,owner;public final List<Seat> seats=new ArrayList<>();
    public final List<Integer> deck=new ArrayList<>(),attacks=new ArrayList<>(),covers=new ArrayList<>();
    public boolean started,over,taking;public int trump,attacker,defender,limit,discarded;public long revision;public String status="Ожидаем игроков";
    long lastActionAt;
    private void changed(){revision++;lastActionAt=System.currentTimeMillis();}
    public PhoneDurakGame(String id,String owner,String name){this.id=id;this.owner=owner;seats.add(new Seat(owner,name,false));}
    public int seat(String id){for(int i=0;i<seats.size();i++)if(seats.get(i).id.equals(id))return i;return -1;}
    public boolean join(String id,String name){if(started||seats.size()>=6||seat(id)>=0)return false;seats.add(new Seat(id,name,false));changed();return true;}
    public boolean bot(){if(started||seats.size()>=6)return false;seats.add(new Seat("bot:"+UUID.randomUUID(),"Бот "+(seats.stream().filter(s->s.bot).count()+1),true));changed();return true;}
    public boolean start(String actor,Random random){if(started||!owner.equals(actor)||seats.size()<2)return false;for(int s=0;s<4;s++)for(int r=6;r<=14;r++)deck.add(s*13+(r==14?0:r-1));Collections.shuffle(deck,random);trump=deck.getFirst();for(int n=0;n<6;n++)for(var s:seats)s.hand.add(deck.removeLast());attacker=0;int lowest=99;for(int i=0;i<seats.size();i++)for(int c:seats.get(i).hand)if(c/13==trump/13&&rank(c)<lowest){lowest=rank(c);attacker=i;}started=true;defender=next(attacker);newRound();changed();return true;}
    private boolean active(int i){return !started||!deck.isEmpty()||!seats.get(i).hand.isEmpty();}
    private int next(int i){for(int n=1;n<=seats.size();n++){int j=(i+n)%seats.size();if(active(j))return j;}return i;}
    private void newRound(){limit=Math.min(6,seats.get(defender).hand.size());taking=false;status=seats.get(attacker).name+" атакует";}
    public static int rank(int c){return c%13==0?14:c%13+1;}
    public static boolean beats(int defense,int attack,int trump){return defense/13==attack/13?rank(defense)>rank(attack):defense/13==trump/13&&attack/13!=trump/13;}
    public static int defenseTarget(View v,int selected){
        if(selected>=0&&selected<v.attacks().size()&&v.covers().get(selected)<0)return selected;
        return v.covers().indexOf(-1);
    }
    public static boolean canTransfer(View v,String actor,int card){
        if(!v.started()||v.over()||v.taking()||!v.hand().contains(card)||v.attacks().isEmpty()||v.attacks().size()>=6)return false;
        if(!v.players().get(v.defender()).id().equals(actor)||v.covers().stream().anyMatch(c->c>=0)||v.attacks().stream().anyMatch(c->rank(c)!=rank(card)))return false;
        for(int n=1;n<v.players().size();n++){var next=v.players().get((v.defender()+n)%v.players().size());if(!next.out())return next.cards()>=v.attacks().size()+1;}
        return false;
    }
    public static boolean canPlay(View v,String actor,int card,int target){
        if(!v.started()||v.over()||!v.hand().contains(card))return false;
        int who=-1;for(int i=0;i<v.players().size();i++)if(v.players().get(i).id().equals(actor))who=i;
        if(who<0)return false;
        if(who==v.defender())return canTransfer(v,actor,card)||!v.taking()&&target>=0&&target<v.attacks().size()&&v.covers().get(target)<0&&beats(card,v.attacks().get(target),v.trump());
        if(v.players().get(who).out()||v.attacks().size()>=v.limit())return false;
        if(v.attacks().isEmpty())return who==v.attacker();
        return java.util.stream.Stream.concat(v.attacks().stream(),v.covers().stream()).anyMatch(c->c>=0&&c%13==card%13);
    }
    public boolean play(String actor,int card,int target){int who=seat(actor);if(who<0||!started||over||!seats.get(who).hand.contains(card))return false;
        if(who==defender&&canTransfer(view(actor),actor,card)){
            attacks.add(card);covers.add(-1);seats.get(who).hand.remove((Integer)card);attacker=who;defender=next(who);limit=Math.min(6,seats.get(defender).hand.size());status=seats.get(who).name+" переводит · "+seats.get(defender).name+" отбивается";changed();return true;
        }
        if(who==defender){
            if(target<0||target>=attacks.size()||covers.get(target)>=0){target=-1;for(int i=0;i<attacks.size();i++)if(covers.get(i)<0&&beats(card,attacks.get(i),trump)){target=i;break;}}
            if(taking||target<0||target>=attacks.size()||covers.get(target)!=-1||!beats(card,attacks.get(target),trump))return false;covers.set(target,card);}
        else{if(!active(who)||attacks.size()>=limit||(attacks.isEmpty()&&who!=attacker))return false;if(!attacks.isEmpty()&&java.util.stream.Stream.concat(attacks.stream(),covers.stream()).filter(c->c>=0).noneMatch(c->c%13==card%13))return false;attacks.add(card);covers.add(-1);}
        seats.get(who).hand.remove((Integer)card);changed();status=taking?"Подкидывайте или завершите ход":covers.contains(-1)?seats.get(defender).name+" отбивается":"Все карты отбиты";return true;
    }
    public boolean take(String actor){if(!started||over||seat(actor)!=defender||attacks.isEmpty()||taking||!covers.contains(-1))return false;taking=true;status="Защитник берёт · можно подкинуть";changed();return true;}
    public boolean end(String actor){if(!started||over||seat(actor)!=attacker||attacks.isEmpty()||(!taking&&covers.contains(-1)))return false;resolve();return true;}
    private void resolve(){int oldAttacker=attacker,oldDefender=defender;boolean took=taking;
        if(took){seats.get(defender).hand.addAll(attacks);for(int c:covers)if(c>=0)seats.get(defender).hand.add(c);}else discarded+=attacks.size()*2;
        attacks.clear();covers.clear();for(int n=0;n<seats.size();n++){int i=(oldAttacker+n)%seats.size();if(i!=oldDefender)refill(i);}refill(oldDefender);
        long remaining=seats.stream().filter(s->!s.hand.isEmpty()).count();if(deck.isEmpty()&&remaining<=1){over=true;status=remaining==0?"Ничья":seats.stream().filter(s->!s.hand.isEmpty()).findFirst().get().name+" — дурак";changed();return;}
        attacker=took?next(oldDefender):active(oldDefender)?oldDefender:next(oldDefender);defender=next(attacker);newRound();changed();
    }
    private void refill(int i){while(seats.get(i).hand.size()<6&&!deck.isEmpty())seats.get(i).hand.add(deck.removeLast());}
    /** One delayed bot action per server timer; humans never get automatic moves. */
    public boolean botStep(long now){
        long delay=!attacks.isEmpty()&&(taking||!covers.contains(-1))?2800:1400;
        if(now-lastActionAt<delay)return false;
        return botStep();
    }
    public boolean botStep(){if(!started||over)return false;var defense=seats.get(defender);
        if(!taking&&covers.contains(-1)&&defense.bot){int target=covers.indexOf(-1);var best=defense.hand.stream().filter(c->beats(c,attacks.get(target),trump)).min(Comparator.comparingInt(this::cost));if(best.isPresent())return play(defense.id,best.get(),target);return take(defense.id);}
        var lead=seats.get(attacker);if(lead.bot){var sorted=new ArrayList<>(lead.hand);sorted.sort(Comparator.comparingInt(this::cost));for(int c:sorted)if(play(lead.id,c,0))return true;if(!attacks.isEmpty()&&(taking||!covers.contains(-1)))return end(lead.id);}
        return false;
    }
    private int cost(int c){return rank(c)+(c/13==trump/13?20:0);}
    public View view(String viewer){int me=seat(viewer);return new View(id,owner,started,over,status,seats.stream().map(s->new Player(s.id,s.name,s.hand.size(),s.bot,started&&deck.isEmpty()&&s.hand.isEmpty())).toList(),me<0?List.of():seats.get(me).hand.stream().sorted(Comparator.comparingInt((Integer c)->c/13).thenComparingInt(PhoneDurakGame::rank)).toList(),List.copyOf(attacks),List.copyOf(covers),trump,deck.size(),discarded,attacker,defender,limit,taking,revision);}
}
