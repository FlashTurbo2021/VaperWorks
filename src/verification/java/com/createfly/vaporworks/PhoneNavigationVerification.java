package com.createfly.vaporworks;
import java.util.*;
import com.createfly.vaporworks.client.PhoneRailwayBoard;
import de.mrjulsen.crn.api.core.CallDirection;
import de.mrjulsen.crn.api.core.snapshot.BoardEntry;
import de.mrjulsen.crn.api.core.ref.TrainCategoryRef;
import de.mrjulsen.crn.core.timing.StopTimes;
import de.mrjulsen.crn.port.NavigatorNetwork;
/** Contract and board behaviour checks against the real optional addon, without a game world. */
public final class PhoneNavigationVerification {
 private static int checks;
 private static void check(boolean ok,String message){checks++;if(!ok)throw new AssertionError(message);}
 private static BoardEntry call(String name,long time,boolean origin,boolean terminus,TrainCategoryRef arrival,TrainCategoryRef departure){return new BoardEntry(UUID.randomUUID(),null,name,1,null,departure,null,arrival,null,null,null,"",null,new StopTimes(time,time+20,time),new StopTimes(time+5,time+25,time),null,null,0,0,terminus,origin,false,List.of(),List.of());}
 public static void main(String[] args)throws Exception{
  check(PhoneNavigationTime.parse("1h 30m",false)==1500,"Game time units");
  check(PhoneNavigationTime.parse("1ч 30м",false)==1500,"Russian units");
  check(PhoneNavigationTime.parse("1m 30s",true)==1800,"Realtime units");
  check(PhoneNavigationTime.parse("30",false)==500,"Bare minutes");
  check(PhoneNavigationTime.parse("0",false)==0,"Zero offset");
  try{PhoneNavigationTime.parse("-1m",false);throw new AssertionError("Accepted negative time");}catch(IllegalArgumentException expected){checks++;}
  try{PhoneNavigationTime.parse("junk 1h",false);throw new AssertionError("Accepted malformed time");}catch(IllegalArgumentException expected){checks++;}
  var local=new TrainCategoryRef(UUID.randomUUID(),"Local",null);var express=new TrainCategoryRef(UUID.randomUUID(),"Express",null);
  var through=call("Through",100,false,false,local,express);var origin=call("Origin",200,true,false,local,local);var terminus=call("Terminus",300,false,true,local,local);
  var all=List.of(terminus,origin,through);
  var rows=PhoneRailwayBoard.rows(all,0,0,999,Set.of());check(rows.size()==4,"Both directions; omit origin arrivals and terminus departures");
  check(rows.getFirst().entry()==through&&rows.getLast().entry()==terminus,"Chronological scheduled ordering");
  check(PhoneRailwayBoard.rows(all,1,0,0,Set.of()).stream().allMatch(r->r.direction()==CallDirection.ARRIVAL),"Arrival mode");
  check(PhoneRailwayBoard.rows(all,2,0,0,Set.of()).stream().allMatch(r->r.direction()==CallDirection.DEPARTURE),"Departure mode");
  check(PhoneRailwayBoard.rows(List.of(through),0,0,999,Set.of()).size()==2,"Zero departure offset keeps current calls, like original");
  check(PhoneRailwayBoard.rows(all,0,110,100,Set.of()).size()==2,"Departure-in cutoff uses projected times");
  var filtered=PhoneRailwayBoard.rows(List.of(through),0,0,0,Set.of(local.id().toString()));check(filtered.size()==1&&filtered.getFirst().direction()==CallDirection.DEPARTURE,"Arrival and departure categories differ");
  filtered=PhoneRailwayBoard.rows(List.of(through),0,0,0,Set.of("Express"));check(filtered.size()==1&&filtered.getFirst().direction()==CallDirection.ARRIVAL,"Category names accepted");
  check(PhoneRailwayBoard.rows(all,0,0,0,Set.of(local.id().toString(),express.id().toString())).isEmpty(),"All excluded categories");
  var target=Class.forName("de.mrjulsen.crn.client.gui.overlay.RouteDetailsOverlay",false,PhoneNavigationVerification.class.getClassLoader());
  check(java.lang.reflect.Modifier.isStatic(target.getDeclaredMethod("receiveBoard",NavigatorNetwork.StationBoard.class).getModifiers()),"Optional board receiver mixin target contract");
  check(NavigatorNetwork.Request.class.getConstructor(int.class,String.class,String.class,int.class,int.class,boolean.class,List.class,Set.class,boolean.class)!=null,"Original query supports all search controls");
  check(NavigatorNetwork.RegistryEdit.class.getConstructor(String.class,String.class,String.class,String.class,String.class)!=null,"Registry editor uses original authorization path");
  System.out.println("Phone navigator: "+checks+" board and addon contract checks passed");
 }
}
