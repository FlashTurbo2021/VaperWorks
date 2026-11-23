package com.createfly.vaporworks.client;
import java.util.*;
import de.mrjulsen.crn.api.core.CallDirection;
import de.mrjulsen.crn.api.core.snapshot.BoardEntry;
/** Same direction, category and departure-time semantics as ScheduleBoardWindow. */
public final class PhoneRailwayBoard {
 public record Row(BoardEntry entry,CallDirection direction){}
 public static List<Row> rows(List<BoardEntry> entries,int mode,int departureTicks,long now,Set<String> excluded){
  var result=new ArrayList<Row>();
  for(var entry:entries)for(var direction:CallDirection.values()){
   if(direction.isArrival()&&(entry.originating()||mode==2)||direction.isDeparture()&&(entry.terminus()||mode==1))continue;
   if(departureTicks>0&&entry.realtimeTime(direction)<now+departureTicks)continue;
   var category=direction.isArrival()?entry.arrivalCategory():entry.category();
   if(excluded.contains(category.name())||category.id()!=null&&excluded.contains(category.id().toString()))continue;
   result.add(new Row(entry,direction));
  }
  result.sort(Comparator.comparingLong(r->r.entry().scheduledTime(r.direction())));
  return List.copyOf(result);
 }
 private PhoneRailwayBoard(){}
}
