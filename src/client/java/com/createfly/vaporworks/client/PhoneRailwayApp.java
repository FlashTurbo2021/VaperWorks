package com.createfly.vaporworks.client;

import java.util.*;
import java.util.function.*;
import com.createfly.vaporworks.PhoneData;
import com.mojang.serialization.JsonOps;
import de.mrjulsen.crn.port.*;
import de.mrjulsen.crn.port.client.NavigatorClient;
import de.mrjulsen.crn.client.gui.windows.NavigatorPreferences;
import de.mrjulsen.crn.client.ClientUserSettings;
import de.mrjulsen.crn.data.settings.SavedRoutesManager;
import de.mrjulsen.crn.data.settings.RecentSearchQueries;
import de.mrjulsen.crn.core.navigator.Waypoint;
import de.mrjulsen.crn.core.navigator.route.*;
import de.mrjulsen.crn.client.journey.JourneyTracker;
import de.mrjulsen.crn.client.RealtimeTrains;
import de.mrjulsen.crn.api.core.CallDirection;
import de.mrjulsen.crn.api.core.snapshot.BoardEntry;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.nbt.CompoundTag;

/** Native phone presentation of the addon's own requests, preferences and live journeys. */
final class PhoneRailwayApp implements PhoneNavigationApp {
 private final PhoneScreen host;
 private NavigatorNetwork.Data data=NavigatorClient.latest;
 private final NavigatorPreferences options=NavigatorPreferences.load(),boardOptions=NavigatorPreferences.loadBoard();
 private String page="main",from="",to="",filter="",pickKind="from",station="",kind="station_tag",entryId="",draft="",detail="",editOperation="rename";
 private final Deque<String> parents=new ArrayDeque<>();
 private final List<BoardEntry> boardEntries=new ArrayList<>();
 private List<RoutePlanner.Journey> routes=List.of();
 private RouteJourney route;
 private JourneyTracker tracker;
 private RouteLeg trainLeg;
 private UUID trainId,boardRequest;
 private RealtimeTrains.Watch trainWatch;
 private int serial,waypointIndex;
 private long requested,polled,renderedSecond;
 private boolean loading,searched,boardContext,pendingSearch;
 private String error="";
 PhoneRailwayApp(PhoneScreen host){this.host=host;}
 private Layout l(){return host.railwayLayout();}
 private void redraw(){host.railwayRedraw(false);}
 private void go(String next){parents.push(page);page=next;filter="";host.railwayRedraw(true);}
 @Override public boolean back(){if(parents.isEmpty())return false;String previous=parents.pop();if(page.equals("train"))releaseTrain();page=previous;filter="";host.railwayRedraw(true);return true;}
 @Override public String title(){return switch(page){case "main"->"Навигатор";case "stations"->"Выбор станции";case "options"->"Поиск маршрута";case "waypoints"->"Через станции";case "waypoint"->"Остановка";case "categories"->"Категории поездов";case "board"->"Табло станции";case "boardoptions"->"Настройки табло";case "route"->"Маршрут";case "train"->"Движение поезда";case "saved"->"Сохранённые";case "history"->"История поиска";case "global"->"Железная дорога";case "registry"->registryTitle();case "entry"->"Редактирование";case "permissions"->"Права доступа";case "edit"->"Изменить значение";case "confirm"->"Подтверждение";case "overlay"->"Сопровождение";default->"Навигатор";};}
 @Override public void open(){if(route!=null&&page.equals("route")&&tracker==null){tracker=new JourneyTracker(route);tracker.start();}query(false);}
 private void query(boolean search){
  if(!ClientPlayNetworking.canSend(NavigatorNetwork.Request.TYPE)){error="Навигатор отсутствует на сервере";return;}
  loading=true;pendingSearch=search;requested=polled=System.currentTimeMillis();serial++;
  ClientPlayNetworking.send(new NavigatorNetwork.Request(serial,search?from:"",search?to:"",options.departureTicks,options.transferTicks,options.directOnly,options.waypoints,options.excludedCategories,options.fewestTransfers));
 }
 private void search(){if(loading){host.railwayStatus("Дождитесь ответа навигатора");return;}if(from.isBlank()||to.isBlank()||from.equals(to)){host.railwayStatus("Выберите разные станции");return;}options.remember(from,to);options.save();searched=true;query(true);page="main";parents.clear();host.railwayRedraw(true);}
 private void invalidateSearch(){searched=false;pendingSearch=false;routes=List.of();}
 private void pick(String type){pickKind=type;go("stations");}
 private void nearest(){String value=data.nearestStation();if(value==null||value.isBlank()){host.railwayStatus("Нет станций в этом измерении");return;}if(page.equals("board")){station=value;requestBoard();}else {from=value;invalidateSearch();}redraw();}
 private String clip(String s,int w){return l().font().plainSubstrByWidth(s==null?"":s,Math.max(1,w));}
 private String time(long ticks){return de.mrjulsen.crn.config.ModClientConfig.TIME_FORMAT.get().format(ticks);}
 private long now(){return (long)de.mrjulsen.crn.port.client.ClockDisplayUtils.ticks(0);}
 private String duration(long ticks){return de.mrjulsen.crn.util.DurationFormat.format(Math.max(0,ticks),de.mrjulsen.crn.config.ModClientConfig.REALTIME_DURATIONS.get());}
 private String portTime(long ticks){return time(data.snapshot().clock()+ticks-data.snapshot().now());}
 private PhoneButton button(String text,int dy,int height,Runnable action){var a=l();return host.railwayButton(clip(text,a.w()-12),a.x(),a.y()+dy,a.w(),height,action);}
 private void pair(String a,String b,int dy,Runnable first,Runnable second){var v=l();int w=(v.w()-6)/2;host.railwayButton(clip(a,w-12),v.x(),v.y()+dy,w,26,first).secondary(v.theme().card(),v.theme().text());var secondButton=host.railwayButton(clip(b,w-12),v.x()+w+6,v.y()+dy,w,26,second);if(!b.equals("Найти"))secondButton.secondary(v.theme().card(),v.theme().text());}
 private PhoneScrollList.Row row(String title,String detail,Runnable action){return new PhoneScrollList.Row(clip(title,l().w()-24),clip(detail,l().w()-24),"",0,"",true,action,"",null);}
 private PhoneScrollList.Row info(String title,String detail){return new PhoneScrollList.Row(clip(title,l().w()-24),clip(detail,l().w()-24),"",0,"",false,()->{},"",null);}
 private void rows(List<PhoneScrollList.Row> rows,int dy){host.railwayRows(rows,l().y()+dy,56);}
 private void edit(String label,String value,int dy,Consumer<String> change){var a=l();host.railwayEdit(value,a.x()+8,a.y()+dy+25,a.w()-16,change);fieldLabels.add(new Field(label,dy));}
 private record Field(String label,int y){}
 private final List<Field> fieldLabels=new ArrayList<>();
 private final List<PhoneScrollList.Row> list=new ArrayList<>();
 @Override public void widgets(){fieldLabels.clear();list.clear();switch(page){
  case "main"->main();case "stations"->stations();case "options","boardoptions"->options();case "waypoints"->waypoints();case "waypoint"->waypoint();case "categories"->categories();case "history"->history();case "saved"->saved();case "board"->boardWidgets();case "route"->routeWidgets();case "train"->trainWidgets();case "global"->global();case "registry"->registry();case "entry"->entry();case "permissions"->permissions();case "edit"->editWidgets();case "confirm"->confirm();case "overlay"->overlay();
 }}
 private void main(){
  button("Откуда · "+(from.isBlank()?"Выбрать":from),0,32,()->pick("from")).secondary(l().theme().card(),l().theme().text());
  button("Куда · "+(to.isBlank()?"Выбрать":to),38,32,()->pick("to")).secondary(l().theme().card(),l().theme().text());
  pair("Ближайшая","Поменять",77,this::nearest,()->{String old=from;from=to;to=old;invalidateSearch();redraw();});
  pair("Параметры","Найти",109,()->{boardContext=false;go("options");},this::search);
  pair("Табло","Сохранённые",141,()->{station=from;go("board");if(!station.isBlank())requestBoard();},()->go("saved"));
  pair("История","Настройки ЖД",173,()->go("history"),()->go("global"));
  if(searched&&!loading){for(var j:routes)list.add(row(portTime(j.departure())+" — "+portTime(j.arrival()),duration(j.arrival()-j.departure())+" · "+Math.max(0,j.legs().size()-1)+" перес.",()->openRoute(j)));}
  rows(list,224);
 }
 private void stations(){
  edit("Поиск",filter,0,value->{filter=value;stationRows();});stationRows();
 }
 private void stationRows(){
  var result=new ArrayList<PhoneScrollList.Row>();
  for(String name:NavigatorClient.stationSuggestions(data))if(name.toLowerCase(Locale.ROOT).contains(filter.toLowerCase(Locale.ROOT)))result.add(row(name,"Выбрать станцию",()->{
   switch(pickKind){case "from"->from=name;case "to"->to=name;case "board"->station=name;case "waypoint"->{var old=options.waypoints.get(waypointIndex);options.waypoints.set(waypointIndex,new Waypoint(name,old.minStay()));options.save();}}
   if(pickKind.equals("from")||pickKind.equals("to"))invalidateSearch();back();if(pickKind.equals("board"))requestBoard();
  }));rows(result,53);
 }
 private NavigatorPreferences activeOptions(){return boardContext?boardOptions:options;}
 private void options(){
  var o=activeOptions();
  list.add(row("Отправление через",duration(o.departureTicks),()->durationEdit("Отправление через",o.departureTicks,v->{o.departureTicks=v;o.save();})));
  list.add(row("Категории поездов",o.excludedCategories.size()+" исключено",()->go("categories")));
  if(boardContext){list.add(row("Показывать",switch(o.boardFilter){case 1->"Прибытия";case 2->"Отправления";default->"Прибытия и отправления";},()->{o.boardFilter=(o.boardFilter+1)%3;o.save();requestBoard();redraw();}));}
  else{
   list.add(row("Через станции",options.waypoints.size()+" / 5 остановок",()->go("waypoints")));
   list.add(row("Время пересадки",duration(options.transferTicks),()->durationEdit("Минимум на пересадку",options.transferTicks,v->{options.transferTicks=v;options.save();})));
   list.add(row("Только прямые",options.directOnly?"Включено":"Выключено",()->{options.directOnly=!options.directOnly;options.save();redraw();}));
   list.add(row("Выбор маршрута",options.fewestTransfers?"Меньше пересадок":"Самый быстрый",()->{options.fewestTransfers=!options.fewestTransfers;options.save();redraw();}));
   var settings=ClientUserSettings.get();list.add(row("Количество результатов",String.valueOf(settings.navigationMaxResults.getValue()),()->number("Результаты · 1–50",settings.navigationMaxResults.getValue(),v->{settings.navigationMaxResults.setValue(Math.clamp(v,1,50));settings.clientSave(()->{});}))); 
  }rows(list,0);
 }
 private void waypoints(){button("Добавить остановку",0,28,()->{if(options.waypoints.size()<5){options.waypoints.add(Waypoint.of(""));waypointIndex=options.waypoints.size()-1;go("waypoint");}}).active=options.waypoints.size()<5;
  for(int i=0;i<options.waypoints.size();i++){final int n=i;var p=options.waypoints.get(i);list.add(row(p.station().isBlank()?"Выберите станцию":p.station(),"Стоянка · "+duration(p.minStay()),()->{waypointIndex=n;go("waypoint");}));}rows(list,39);
 }
 private void waypoint(){if(waypointIndex>=options.waypoints.size())return;var p=options.waypoints.get(waypointIndex);
  list.add(row("Станция",p.station(),()->pick("waypoint")));
  list.add(row("Минимальная стоянка",duration(p.minStay()),()->durationEdit("Минимальная стоянка",(int)p.minStay(),v->{options.waypoints.set(waypointIndex,new Waypoint(p.station(),Math.min(24000,v)));options.save();})));
  list.add(row("Переместить выше","Порядок промежуточных остановок",()->{if(waypointIndex>0){Collections.swap(options.waypoints,waypointIndex,waypointIndex-1);waypointIndex--;options.save();redraw();}}));
  list.add(row("Удалить остановку","Убрать из маршрута",()->{options.waypoints.remove(waypointIndex);options.save();back();}));rows(list,0);
 }
 private void categories(){var o=activeOptions();for(var c:data.settings().original().categories())list.add(row((o.excludes(c.id(),c.name())?"○ ":"✓ ")+c.name(),o.excludes(c.id(),c.name())?"Не использовать":"Использовать",()->{if(o.excludes(c.id(),c.name())){o.excludedCategories.remove(c.id());o.excludedCategories.remove(c.name());}else o.excludedCategories.add(c.id());o.save();redraw();}));rows(list,0);}
 private RecentSearchQueries historyData(){return ClientUserSettings.get().recentSearchQueries.getValue();}
 private void history(){
  button("Очистить историю",0,26,()->{historyData().clearQueries();options.recent.clear();options.save();redraw();});
  var h=historyData();var queries=new ArrayList<RecentSearchQueries.RecentSearchQuery>();queries.addAll(Arrays.asList(h.getAllPins()));for(var q:h.getAll())if(!queries.contains(q))queries.add(q);
  for(var q:queries)list.add(row((h.isPinned(q)?"★ ":"")+q.getStartStation()+" → "+q.getDestinationStation(),"Открыть действия",()->historyEntry(q)));
  rows(list,39);
 }
 private Runnable confirmAction=()->{};
 private Consumer<String> commit=value->{};
 private String editLabel="";
 private void historyEntry(RecentSearchQueries.RecentSearchQuery q){go("edit");editLabel=q.getStartStation()+" → "+q.getDestinationStation();draft="";
  commit=value->{from=q.getStartStation();to=q.getDestinationStation();search();};editOperation="history";historyQuery=q;redraw();}
 private RecentSearchQueries.RecentSearchQuery historyQuery;
 private void saved(){for(var j:SavedRoutesManager.getAllSavedRoutes().stream().sorted(Comparator.comparingLong(RouteJourney::departure)).toList())list.add(row(j.firstLeg().from().displayName()+" → "+j.lastLeg().to().displayName(),time(j.departure())+" · "+time(j.arrival()),()->selectRoute(j)));
  for(var q:options.saved)list.add(row(q.from()+" → "+q.to(),"Сохранённый поиск",()->{from=q.from();to=q.to();search();}));
  rows(list,0);
 }
 private void openRoute(RoutePlanner.Journey j){try{if(j.originalData()==null)throw new IllegalArgumentException();var nbt=CompoundTag.CODEC.parse(JsonOps.INSTANCE,com.google.gson.JsonParser.parseString(j.originalData())).getOrThrow();selectRoute(RouteJourney.fromNbt(nbt));}catch(RuntimeException e){host.railwayStatus("Сервер не передал данные поездки");}}
 private void selectRoute(RouteJourney j){releaseTracker();route=j;tracker=new JourneyTracker(route);tracker.start();go("route");}
 private void routeWidgets(){if(route==null)return;
  pair(SavedRoutesManager.isSaved(route)?"Удалить":"Сохранить","Вести по пути",0,()->{if(SavedRoutesManager.isSaved(route))SavedRoutesManager.removeRoute(route);else SavedRoutesManager.saveRoute(route);SavedRoutesManager.push(true,null);redraw();},()->{de.mrjulsen.crn.client.gui.overlay.RouteDetailsOverlay.open(route);host.railwayClose();});
  for(int i=0;i<route.legs().size();i++){var leg=route.legs().get(i);list.add(row(leg.trainName(),leg.line().name()+" · Все остановки",()->openTrain(leg.trainId(),leg)));
   for(var c:leg.calls())list.add(row(c.station().displayName(),time(c.realtime().arrival())+" — "+time(c.realtime().departure())+(c.passed()?" · пройдена":""),()->{station=c.station().displayName();go("board");requestBoard();}));
   if(i<route.transfers().size()){var transfer=route.transfers().get(i);list.add(info(transfer.isMissed()?"Пересадка пропущена":transfer.isEndangered()?"Пересадка под угрозой":"Пересадка",duration(transfer.duration())));}
  }rows(list,62);
 }
 private void requestBoard(){
  if(station.isBlank()||!ClientPlayNetworking.canSend(NavigatorNetwork.StationBoardRequest.TYPE))return;
  UUID tag=new UUID(0,0);for(var t:data.settings().original().tags())if(t.name().equals(station)||t.stations().containsKey(station)){tag=UUID.fromString(t.id());break;}
  boardRequest=UUID.randomUUID();polled=System.currentTimeMillis();ClientPlayNetworking.send(new NavigatorNetwork.StationBoardRequest(boardRequest,tag,new UUID(0,0),256,tag.equals(new UUID(0,0))?station:""));
 }
 @Override public void board(Object value){if(!(value instanceof NavigatorNetwork.StationBoard response)||!response.requestId().equals(boardRequest))return;boardEntries.clear();for(var item:response.data().getListOrEmpty("Entries"))if(item instanceof CompoundTag tag)boardEntries.add(BoardEntry.fromNbt(tag));boardRequest=null;if(page.equals("board"))redraw();}
 private void boardWidgets(){
  button(station.isBlank()?"Выберите станцию":station,0,29,()->pick("board"));pair("Ближайшая","Параметры",36,this::nearest,()->{boardContext=true;go("boardoptions");});
  for(var row:PhoneRailwayBoard.rows(boardEntries,boardOptions.boardFilter,boardOptions.departureTicks,now(),boardOptions.excludedCategories)){
   var e=row.entry();var d=row.direction();
   String times=time(e.scheduledTime(d))+(e.isDelayed(d)?" → "+time(e.realtimeTime(d)):"");
   list.add(row(times+" · "+e.trainName(),(e.isCancelled()?"Отменён · ":d.isArrival()?"Приб. ":"Отпр. ")+(d.isArrival()?e.origin().displayName():e.destinationText())+" · пл. "+e.station().platform(),()->openTrain(e.trainId(),null)));
  }rows(list,77);
 }
 private void openTrain(UUID id,RouteLeg leg){releaseTrain();trainId=id;trainLeg=leg;trainWatch=RealtimeTrains.watch(id,()->{if(page.equals("train"))redraw();});NavigatorRuntime.requestTrainVariables.accept(id);go("train");}
 private void trainWidgets(){if(trainId==null)return;
  RealtimeTrains.train(trainId).ifPresent(train->RealtimeTrains.journey(trainId).ifPresent(j->{var leg=trainLeg==null?RouteLeg.ofCurrentSection(train,j):RouteLeg.ofSection(train,j,trainLeg.sectionIndex(),trainLeg.boarding());list.add(info(train.trainName(),leg.destinationText()));for(var c:leg.calls())list.add(row(c.station().displayName(),time(c.realtime().arrival())+" — "+time(c.realtime().departure())+(c.passed()?" · пройдена":""),()->{station=c.station().displayName();go("board");requestBoard();}));}));rows(list,0);
 }
 private String registryTitle(){return switch(kind){case "station_tag"->"Группы станций";case "station_blacklist"->"Исключённые станции";case "train_blacklist"->"Исключённые поезда";case "category"->"Категории поездов";default->"Линии поездов";};}
 private void global(){
  list.add(row("Сопровождение поездки","Положение, масштаб и уведомления",()->go("overlay")));
  String[] kinds={"station_tag","station_blacklist","train_blacklist","category","line"};for(String k:kinds){kind=k;String title=registryTitle();list.add(row(title,"Открыть список",()->{kind=k;go("registry");}));}rows(list,0);
 }
 private record Entry(String id,String name,int color,String owner,String ownerId,Set<String> trusted,boolean locked,boolean editable,Map<String,String> stations){}
 private List<Entry> entries(){var registry=data.settings().original();var result=new ArrayList<Entry>();
  if(kind.equals("station_tag"))for(var v:registry.tags())result.add(new Entry(v.id(),v.name(),0,v.owner(),v.ownerId(),v.trusted(),v.locked(),v.editable(),v.stations()));
  else if(kind.equals("station_blacklist")||kind.equals("train_blacklist"))for(String v:kind.equals("station_blacklist")?registry.stationsBlacklist():registry.trainsBlacklist())result.add(new Entry("",v,0,"","",Set.of(),false,data.settings().canModify(),Map.of()));
  else for(var v:kind.equals("category")?registry.categories():registry.lines())result.add(new Entry(v.id(),v.name(),v.color(),v.owner(),v.ownerId(),v.trusted(),v.locked(),v.editable(),Map.of()));
  return result.stream().sorted(Comparator.comparing(Entry::name,String.CASE_INSENSITIVE_ORDER)).toList();
 }
 private Entry selected(){return entries().stream().filter(e->e.id().equals(entryId)).findFirst().orElse(null);}
 private void overlay(){
  var active=de.mrjulsen.crn.client.gui.overlay.RouteDetailsOverlay.active();
  list.add(row("Уведомления",de.mrjulsen.crn.config.ModClientConfig.ROUTE_NOTIFICATIONS.get()?"Включены":"Выключены",()->{var c=de.mrjulsen.crn.config.ModClientConfig.ROUTE_NOTIFICATIONS;c.set(!c.get());if(active!=null)active.setShowNotifications(c.get());de.mrjulsen.crn.config.ModClientConfig.SPEC.save();redraw();}));
  list.add(row("Положение",de.mrjulsen.crn.config.ModClientConfig.ROUTE_OVERLAY_POSITION.get().name(),()->{var c=de.mrjulsen.crn.config.ModClientConfig.ROUTE_OVERLAY_POSITION;var all=de.mrjulsen.crn.config.ModClientConfig.OverlayPosition.values();c.set(all[(c.get().ordinal()+1)%all.length]);de.mrjulsen.crn.config.ModClientConfig.SPEC.save();redraw();}));
  list.add(row("Масштаб",String.format(Locale.ROOT,"%.2f",de.mrjulsen.crn.config.ModClientConfig.OVERLAY_SCALE.get()),()->{editLabel="Масштаб сопровождения";draft=String.valueOf(de.mrjulsen.crn.config.ModClientConfig.OVERLAY_SCALE.get());editOperation="scale";commit=value->{double n=Double.parseDouble(value);if(!Double.isFinite(n))throw new IllegalArgumentException("Введите число");de.mrjulsen.crn.config.ModClientConfig.OVERLAY_SCALE.set(Math.clamp(n,de.mrjulsen.crn.config.ModClientConfig.MIN_SCALE,de.mrjulsen.crn.config.ModClientConfig.MAX_SCALE));de.mrjulsen.crn.config.ModClientConfig.SPEC.save();};go("edit");}));
  if(active!=null){list.add(row("Текущая поездка","Открыть маршрут",()->selectRoute(active.tracker().journey())));list.add(row("Завершить сопровождение","Скрыть маршрут с экрана",()->{de.mrjulsen.crn.client.gui.overlay.RouteDetailsOverlay.clear();redraw();}));}rows(list,0);
 }
 private void registry(){
  edit("Поиск",filter,0,value->{filter=value;registryRows();});button("Добавить",49,26,()->{
   editLabel=registryTitle();draft="";detail="";editOperation="create";commit=value->registryEdit(kind.endsWith("blacklist")?"add":"create","",value,"");go("edit");
  }).active=data.settings().canModify();registryRows();
 }
 private void registryRows(){var result=new ArrayList<PhoneScrollList.Row>();for(var e:entries())if(e.name().toLowerCase(Locale.ROOT).contains(filter.toLowerCase(Locale.ROOT)))result.add(row(e.name(),kind.equals("station_tag")?e.stations().size()+" станций":e.locked()?"Защищено · "+e.owner():e.owner().isBlank()?"Без владельца":e.owner(),()->{
  if(kind.endsWith("blacklist")){ask("Убрать «"+e.name()+"» из списка?",()->registryEdit("remove","",e.name(),""));}else{entryId=e.id();go("entry");}
 }));rows(result,88);}
 private void registryEdit(String operation,String id,String name,String detail){
  if(!ClientPlayNetworking.canSend(NavigatorNetwork.RegistryEdit.TYPE)){host.railwayStatus("Сервер не поддерживает редактор");return;}
  ClientPlayNetworking.send(new NavigatorNetwork.RegistryEdit(kind,operation,id,name,detail));polled=0;host.railwayStatus("Запрос отправлен");
 }
 private void rename(Entry e){editLabel="Название · до 32 символов";draft=e.name();detail="";editOperation="rename";commit=value->{if(value.length()>32||value.isBlank())throw new IllegalArgumentException("Название: 1–32 символа");registryEdit("rename",e.id(),value,"");};go("edit");}
 private boolean mayAdmin(Entry e){var player=Minecraft.getInstance().player;return data.settings().canModify()&&(data.settings().original().adminMode()||player!=null&&player.getUUID().toString().equals(e.ownerId()));}
 private void entry(){var e=selected();if(e==null){list.add(info("Запись удалена","Вернитесь в список"));rows(list,0);return;}
  list.add(info(e.name(),e.locked()?"Защищено · "+e.owner():"Владелец · "+(e.owner().isBlank()?"не задан":e.owner())));
  if(e.editable()){
   list.add(row("Переименовать",e.name(),()->rename(e)));
   if(kind.equals("station_tag")){
    list.add(row("Добавить станцию","Физическое имя и номер платформы",()->{editLabel="Станция и платформа";draft="";detail="";editOperation="tagstation";commit=value->registryEdit("add_station",e.id(),value,detail);go("edit");}));
    for(var st:e.stations().entrySet())list.add(row(st.getKey(),"Платформа · "+st.getValue(),()->{editLabel=st.getKey();draft=st.getValue();detail=st.getKey();editOperation="platform";commit=value->registryEdit("update_station",e.id(),st.getKey(),value);go("edit");}));
   }else list.add(row("Цвет",String.format("#%06X",e.color()&0xffffff),()->{editLabel="Цвет · RRGGBB";draft=String.format("%06X",e.color()&0xffffff);editOperation="color";commit=value->{String v=value.replace("#","");if(!v.matches("[0-9a-fA-F]{6,8}"))throw new IllegalArgumentException("Введите RRGGBB");registryEdit("color",e.id(),v.length()==6?"ff"+v:v,"");};go("edit");}));
   if(mayAdmin(e))list.add(row("Права доступа",e.trusted().size()+" доверенных игроков",()->go("permissions")));
   list.add(row("Удалить",e.name(),()->ask("Удалить «"+e.name()+"»?",()->registryEdit("delete",e.id(),e.name(),""))));
  }else list.add(info("Только просмотр","Изменение запрещено правами оригинала"));rows(list,0);
 }
 private void permissions(){var e=selected();if(e==null)return;boolean admin=mayAdmin(e);
  list.add(info("Владелец",e.owner().isBlank()?"Не задан":e.owner()));
  if(admin){
   list.add(row("Блокировка",e.locked()?"Включена":"Выключена",()->registryEdit("lock",e.id(),Boolean.toString(!e.locked()),"")));
   list.add(row("Передать владение","UUID игрока; пусто — убрать владельца",()->{editLabel="UUID нового владельца";draft=e.ownerId();editOperation="owner";commit=value->{if(!value.isBlank())UUID.fromString(value);registryEdit("owner",e.id(),value,"");};go("edit");}));
   list.add(row("Добавить доверенного","Выдать доступ игроку",()->{editLabel="UUID доверенного игрока";draft="";editOperation="trust";commit=value->{UUID.fromString(value);registryEdit("trust_add",e.id(),value,"");};go("edit");}));
  }
  for(String id:e.trusted())list.add(row(data.settings().original().trustedNames().getOrDefault(id,id),admin?"Нажмите, чтобы отозвать доступ":"Доверенный игрок",()->{if(admin)ask("Отозвать доступ?",()->registryEdit("trust_remove",e.id(),id,""));}));rows(list,0);
 }
 private void ask(String message,Runnable action){editLabel=message;confirmAction=action;go("confirm");}
 private void confirm(){button("Подтвердить",70,30,()->{confirmAction.run();back();});button("Отмена",109,28,this::back);}
 private void durationEdit(String label,int value,IntConsumer save){editLabel=label+" · d h m s";draft=duration(value);editOperation="duration";commit=text->save.accept(com.createfly.vaporworks.PhoneNavigationTime.parse(text,de.mrjulsen.crn.config.ModClientConfig.REALTIME_DURATIONS.get()));go("edit");}
 private void number(String label,int value,IntConsumer save){editLabel=label;draft=String.valueOf(value);editOperation="number";commit=text->{int n=Integer.parseInt(text);if(n<0||n>72000)throw new IllegalArgumentException("Проверьте число");save.accept(n);};go("edit");}
 private void editWidgets(){
  if(editOperation.equals("history")){
   button("Найти маршрут",42,30,()->commit.accept(""));button(historyData().isPinned(historyQuery)?"Открепить":"Закрепить",81,28,()->{if(historyData().isPinned(historyQuery))historyData().unpin(historyQuery);else historyData().pin(historyQuery);options.save();back();});button("Удалить из истории",118,28,()->{historyData().remove(historyQuery);options.save();back();});return;
  }
  edit(editLabel,draft,0,value->draft=value);
  if(editOperation.equals("tagstation")){
   edit("Платформа",detail,58,value->detail=value);
   // Station names remain searchable; a tap fills the draft without dropping the platform.
   for(String s:NavigatorClient.physicalStations())if(s.toLowerCase(Locale.ROOT).contains(draft.toLowerCase(Locale.ROOT)))list.add(row(s,"Подставить физическое имя",()->{draft=s;redraw();}));
   button("Применить",114,29,this::applyEdit);rows(list,154);return;
  }
  button("Применить",58,30,this::applyEdit);
  if(editOperation.equals("platform"))button("Убрать станцию из группы",98,28,()->{var e=selected();if(e!=null)ask("Убрать станцию из группы?",()->{registryEdit("remove_station",e.id(),detail,"");back();});});
  if(editOperation.equals("number")){pair("−1","+1",99,()->{draft=String.valueOf(Math.max(1,parseInt(draft)-1));redraw();},()->{draft=String.valueOf(Math.min(50,parseInt(draft)+1));redraw();});}
 }
 private int parseInt(String text){try{return Integer.parseInt(text);}catch(NumberFormatException e){return 0;}}
 private void applyEdit(){try{commit.accept(draft.trim());back();}catch(IllegalArgumentException e){host.railwayStatus(e.getMessage()==null?"Проверьте значение":e.getMessage());}}
 private void text(GuiGraphicsExtractor g,String text,int x,int y,int color){PhoneTypography.draw(g,l().font(),PhoneTheme.label(text),x,y,color);}
 @Override public void render(GuiGraphicsExtractor g){var a=l();for(var field:fieldLabels){text(g,clip(field.label(),a.w()),a.x(),a.y()+field.y(),a.theme().muted());PhoneButton.rounded(g,a.x(),a.y()+field.y()+17,a.w(),30,9,a.theme().card());}
  if(page.equals("main")){String message=!error.isEmpty()?error:loading?"Получаем расписание…":searched&&routes.isEmpty()?"Маршрутов не найдено":searched?routes.size()+" маршрутов":data.snapshot().stations().size()+" станций";text(g,clip(message,a.w()),a.x(),a.y()+208,a.theme().muted());}
  if(page.equals("route")&&route!=null){String phase=tracker==null?"":switch(tracker.phase().name()){case "RIDING"->"В пути";case "TRANSFERRING"->"Пересадка";case "COMPLETED"->"Поездка завершена";default->"Ожидание отправления";};text(g,phase,a.x(),a.y()+35,a.theme().accentText());text(g,time(route.departure())+" — "+time(route.arrival())+" · "+duration(route.arrival()-route.departure()),a.x(),a.y()+48,a.theme().muted());}
  if(page.equals("confirm")||page.equals("edit")&&editOperation.equals("history")){int y=a.y();for(var line:a.font().split(PhoneTheme.label(editLabel),a.w())){PhoneTypography.draw(g,a.font(),line,a.x(),y,a.theme().text());y+=13;}}
  if(page.equals("board")&&boardEntries.isEmpty())text(g,boardRequest!=null?"Получаем табло…":"Нет рейсов для выбранных фильтров",a.x(),a.y()+86,a.theme().muted());
  if(page.equals("train")&&list.isEmpty())text(g,"Получаем движение поезда…",a.x(),a.y()+10,a.theme().muted());
 }
 @Override public void tick(){long clock=System.currentTimeMillis();
  if(NavigatorClient.latest!=data){data=NavigatorClient.latest;loading=false;error="";if(pendingSearch){routes=List.copyOf(data.journeys());pendingSearch=false;}if(!Set.of("edit","registry","stations").contains(page))redraw();}
  if(loading&&clock-requested>15000){loading=false;error="Нет ответа от сервера";redraw();}
  if(!loading&&clock-polled>5000&&!Set.of("edit","stations","registry").contains(page)){if(page.equals("board"))requestBoard();else query(page.equals("main")&&searched);}
  if(tracker!=null&&clock/1000!=renderedSecond){renderedSecond=clock/1000;tracker.refresh();if(page.equals("route"))redraw();}
 }
 private void releaseTracker(){if(tracker!=null){tracker.close();tracker=null;}}
 private void releaseTrain(){if(trainWatch!=null){trainWatch.release();trainWatch=null;}trainId=null;trainLeg=null;}
 @Override public void close(){releaseTracker();releaseTrain();boardRequest=null;}
}
