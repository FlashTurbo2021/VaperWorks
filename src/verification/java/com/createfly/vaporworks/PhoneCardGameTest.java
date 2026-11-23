package com.createfly.vaporworks;
import java.util.*;
public final class PhoneCardGameTest {
 static void check(boolean b,String message){if(!b)throw new AssertionError(message);}
 static void conservation(PhoneDurakGame g){var cards=new ArrayList<Integer>(g.deck);for(var s:g.seats)cards.addAll(s.hand);cards.addAll(g.attacks);for(int c:g.covers)if(c>=0)cards.add(c);check(new HashSet<>(cards).size()==cards.size(),"Duplicate card");check(cards.size()+g.discarded==36,"Lost card");}
 public static void main(String[] args){
  var s=new PhoneSolitaire(new Random(7));check(s.stock.size()==24,"Klondike deal");var stock=new ArrayList<>(s.stock);for(int i=0;i<24;i++)s.draw();s.draw();check(s.stock.equals(stock),"Stock recycling");s.undo();check(s.waste.size()==24,"Undo recycle");
  for(var c:s.columns)c.clear();Arrays.fill(s.hidden,0);s.waste.clear();s.waste.add(0);check(!s.move(-1,0,1,true),"Wrong foundation");check(s.move(-1,0,0,true),"Ace foundation");s.undo();check(s.foundation[0]==0&&s.waste.getLast()==0,"Undo foundation");
  s.columns.get(0).addAll(List.of(4,12,24));s.hidden[0]=1;check(s.move(0,1,1,false),"King run");check(s.hidden[0]==0,"Reveal card");check(!s.move(1,0,0,false),"Illegal destination");
  check(PhoneDurakGame.beats(0,12,5),"Ace beats king");check(PhoneDurakGame.beats(18,12,18),"Trump beats nontrump");check(!PhoneDurakGame.beats(12,0,5),"King cannot beat ace");
  check(PhoneDurakGame.beats(12,5,5),"Trump king beats trump six");
  var targetGame=new PhoneDurakGame("targets","a","A");targetGame.join("b","B");targetGame.started=true;targetGame.trump=5;targetGame.attacker=0;targetGame.defender=1;targetGame.limit=6;
  targetGame.seats.get(1).hand.add(12);targetGame.attacks.add(5);targetGame.covers.add(-1);
  check(PhoneDurakGame.defenseTarget(targetGame.view("b"),5)==0,"Stale UI target normalizes to uncovered six");
  check(PhoneDurakGame.canPlay(targetGame.view("b"),"b",12,0),"Client offers legal king defense");
  check(targetGame.play("b",12,5),"Server accepts king defense even with stale target");
  check(!targetGame.take("b"),"Cannot take a fully covered table");
  check(PhoneDurakGame.defenseTarget(targetGame.view("b"),0)==-1,"Covered pair is not selected");
  for(int suit=0;suit<4;suit++)check(PhoneDurakGame.beats(suit*13+12,suit*13+5,suit*13+5),"King covers six in every trump suit");
  for(int i=0;i<1000;i++)check(PhoneBoot.bricks(i)==(i==0),"VPN brick exactly one outcome in 1000");
  var transfer=new PhoneDurakGame("transfer","a","A");transfer.join("b","B");transfer.join("c","C");transfer.started=true;transfer.attacker=0;transfer.defender=1;transfer.limit=6;transfer.trump=31;
  transfer.attacks.addAll(List.of(5,18,31));transfer.covers.addAll(List.of(-1,-1,-1));transfer.seats.get(1).hand.add(44);transfer.seats.get(2).hand.addAll(List.of(6,7,8));
  check(!PhoneDurakGame.canTransfer(transfer.view("b"),"b",44),"Next defender needs four cards");transfer.seats.get(2).hand.add(9);
  transfer.covers.set(0,12);check(!PhoneDurakGame.canTransfer(transfer.view("b"),"b",44),"Cannot transfer after covering");transfer.covers.set(0,-1);
  transfer.taking=true;check(!PhoneDurakGame.canTransfer(transfer.view("b"),"b",44),"Cannot transfer after taking");transfer.taking=false;
  check(PhoneDurakGame.canPlay(transfer.view("b"),"b",44,-1),"Client enables fourth six");check(transfer.play("b",44,-1),"Transfer screenshot sixes");
  check(transfer.attacker==1&&transfer.defender==2&&transfer.attacks.size()==4&&transfer.covers.stream().allMatch(c->c==-1),"Transfer rotates roles and preserves attacks");
  var pace=new PhoneDurakGame("pace","a","A");pace.bot();pace.seats.getFirst().bot=true;pace.start("a",new Random(3));long stamp=pace.lastActionAt;
  check(!pace.botStep(stamp+1399),"Bot waits after start");check(pace.botStep(stamp+1400),"Bot acts after delay");
  pace.taking=true;stamp=pace.lastActionAt;check(!pace.botStep(stamp+2799),"Table stays visible before end");check(pace.botStep(stamp+2800),"Bot ends after table delay");
  int games=0;for(int count=2;count<=6;count++)for(int seed=0;seed<100;seed++){
   var g=new PhoneDurakGame("room","owner","Owner");for(int i=1;i<count;i++)g.bot();g.seats.getFirst().bot=true;check(g.start("owner",new Random(seed)),"Start");conservation(g);
   check(g.view("stranger").hand().isEmpty(),"Hand privacy");check(!g.play("stranger",0,0),"Ownership");
   int steps=0;while(!g.over&&steps++<20000){check(g.botStep(),"Stalled "+count+" / "+seed+" / "+g.status);conservation(g);}check(g.over,"Nonterminating game "+count+" / "+seed);games++;
  }
  System.out.println("Card rules verified: solitaire moves, undo, stock, privacy, 500 complete bot games (2–6 players)");
 }
}
