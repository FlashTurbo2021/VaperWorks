package com.createfly.vaporworks.client;

import com.createfly.vaporworks.*;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import com.mojang.blaze3d.platform.InputConstants;

public final class PhoneScreen extends Screen {
    private PhoneData.Snapshot data;
    private boolean locked=true,settingPin,autoFaceAttempted,chatTools;
    private String lockMode="lock",pinDraft="",lockHint="";
    private final PhoneFacePreview facePreview=new PhoneFacePreview();
    private long biometricAt,openedAt=System.currentTimeMillis(),appAt,closingAt,pageAt;
    private int previousHome;
    private float pageFrom;
    private boolean lockGesture;
    private double lockDownY;
    private boolean lockVisible(){return locked&&comms.phase().equals("idle");}
    private float opening(){return PhoneLock.ease((System.currentTimeMillis()-openedAt)/350.0);}
    private float pageShift(){
        if(homeGesture&&draggedHome.isEmpty()&&Math.abs(homePointerX-homeDownX)>10)return (float)Math.clamp(homePointerX-homeDownX,-pw,pw);
        return pageFrom*(1-PhoneLock.ease((System.currentTimeMillis()-pageAt)/300.0));
    }
    private void unlock(){locked=false;lockMode="lock";pinDraft="";facePreview.close();appAt=System.currentTimeMillis();rebuildWidgets();}
    private void biometric(String mode){
        if(theme.pinHash.isEmpty()||!theme.biometricOwner()){lockHint="Владелец не распознан. Введите PIN";lockMode="pin";rebuildWidgets();return;}
        pinDraft="";lockHint="";lockMode=mode;biometricAt=System.currentTimeMillis();
        if(mode.equals("face")&&!facePreview.start()){lockHint=facePreview.error;lockMode="lock";}
        rebuildWidgets();
    }
    private void pinDigit(String digit){
        if(digit.equals("⌫")){if(!pinDraft.isEmpty())pinDraft=pinDraft.substring(0,pinDraft.length()-1);return;}
        if(pinDraft.length()>=4)return;pinDraft+=digit;lockHint="";
        if(pinDraft.length()==4){if(settingPin){theme.pinHash=PhoneLock.hash(pinDraft);theme.bindOwner();theme.save();pinDraft="";settingPin=false;go("security");status("PIN установлен");}
            else if(PhoneLock.accepts(theme.pinHash,pinDraft))unlock();else{pinDraft="";lockHint="Неверный PIN. Попробуйте ещё раз";}}
    }
    private void pinPad(boolean setup){
        int yy=top+190;for(int i=0;i<10;i++){String digit=""+(i==9?0:i+1);int col=i==9?1:i%3,row=i==9?3:i/3;
            button(digit,left+35+col*60,yy+row*50,46,46,()->pinDigit(digit)).keypad(setup?theme.text():0xffffffff);}
        button("",left+155,yy+150,46,46,()->pinDigit("⌫")).backspace();
        button("Отмена",left+45,top+ph-40,pw-90,24,()->{pinDraft="";if(setup){settingPin=false;go("security");}else{lockMode="lock";rebuildWidgets();}}).transparent();
    }
    private void lockWidgets(){
        if(lockMode.equals("pin")){pinPad(false);return;}
        if(lockMode.equals("face")||lockMode.equals("finger")){
            button(theme.pinHash.isEmpty()?"Отмена":"Ввести PIN",left+48,top+ph-60,pw-96,28,()->{facePreview.close();lockMode=theme.pinHash.isEmpty()?"lock":"pin";rebuildWidgets();}).transparent();return;
        }
        button(theme.pinHash==null||theme.pinHash.isEmpty()?"Проведите вверх":"Разблокировать",left+40,top+ph-54,pw-80,28,()->{if(theme.pinHash==null||theme.pinHash.isEmpty())unlock();else{lockMode="pin";rebuildWidgets();}}).transparent();
        if(!theme.pinHash.isEmpty()&&theme.fingerprint)button("Отпечаток",left+pw/2-23,top+ph-132,46,46,()->biometric("finger")).glyph("fingerprint",0x25ffffff);
    }
    private void lockRender(GuiGraphicsExtractor g){
        int x=left+22,w=pw-44;
        if(lockMode.equals("pin")){
            center(g,"Введите PIN",top+91,0xffffffff);center(g,"Ваш телефон",top+113,0xffd5dff3);
            for(int i=0;i<4;i++)PhoneButton.rounded(g,left+pw/2-28+i*17,top+151,7,7,4,i<pinDraft.length()?0xffffffff:0x55ffffff);
            if(!lockHint.isEmpty())center(g,"Неверный PIN",top+169,0xffffb3bf);return;
        }
        if(lockMode.equals("face")){
            center(g,"Face ID",top+65,0xffffffff);int size=152;facePreview.draw(g,left+(pw-size)/2,top+110,size);
            float t=(System.currentTimeMillis()-biometricAt)/2400f;
            int scan=top+119+(int)((Math.sin(t*Math.PI*2)*.5+.5)*132);
            PhoneButton.rounded(g,left+pw/2-56,scan,112,2,1,0xff8df5d1);
            center(g,facePreview.hasFrame?"Сканирование…":"Ожидание камеры…",top+294,0xffffffff);
            return;
        }
        if(lockMode.equals("finger")){
            int cx=left+pw/2,cy=top+ph-109;
            float progress=Math.clamp((System.currentTimeMillis()-biometricAt)/280f,0,1);
            PhoneButton.circle(g,cx-25,cy-25,50,0x35ffffff);
            PhoneIcons.draw(g,"fingerprint",cx,cy,34,0xffffffff);
            PhoneButton.rounded(g,cx-18,cy+21,Math.max(1,(int)(36*progress)),2,1,0xffa9ffd9);
            center(g,"Распознавание отпечатка…",cy-43,0xffe3edff);
        }
        PhoneIcons.draw(g,"lock",left+pw/2,top+59,16,0xffe3edff);
        PhoneStyle.clock(g,font,theme.device,LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm")),left+(pw-Math.round(font.width(PhoneTheme.label(LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))))*4.3f))/2,top+86,4.3f,0xffffffff);
        center(g,LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, d MMMM",Locale.forLanguageTag("ru"))),top+141,0xffe3edff);
        if(!lockHint.isEmpty()){var lines=font.split(PhoneTheme.label(lockHint),w);int y=top+263;for(var line:lines){PhoneTypography.draw(g,font,line,x,y,0xffffc5d0);y+=12;}}
    }
    private void renderHomePage(GuiGraphicsExtractor g,int page,float offset){
        g.pose().pushMatrix();g.pose().translate(offset,0);
        for(String id:homeApps()){Integer slot=theme.appSlots.get(id);if(slot==null||PhoneHomeLayout.dock(slot)||slot/20!=page||id.equals(draggedHome))continue;
            int cell=(pw-30)/4,position=slot%20,xx=left+(pw-4*cell)/2+(position%4)*cell,yy=top+PhoneStyle.gridY(theme.device,ph)+(position/4)*PhoneStyle.rowStep(theme.device);
            PhoneButton.drawApp(g,font,appTitle(id),appIcon(id),appColor(id),xx,yy,cell,59,false);
        }g.pose().popMatrix();
    }

    private PhoneGame game;
    private boolean mergeSwipe;private double mergeDownX,mergeDownY;
    private PhoneDoom doom;
    private PhoneBrowser browser;
    private EditBox browserAddress;
    private boolean webFocus,webPressed,webMenu,webTextInput;
    private void webTextFocus(boolean active){if(webTextInput==active||minecraft==null)return;webTextInput=active;minecraft.onTextInputFocusChange(this,active);}
    private void syncWebTextFocus(){webTextFocus(webOpen()&&webFocus&&(browserAddress==null||!browserAddress.isFocused())&&closingAt==0);}
    @Override public boolean isInputCaptured(){return webOpen()&&webFocus||super.isInputCaptured();}
    private double webWheel;
    private int webPixelScale=3;
    private static boolean webApp(String id){return Set.of("browser","neftgames","youtube","tiktok").contains(id);}
    private boolean webOpen(){return browser!=null&&webApp(app)&&!lockVisible()&&comms.phase().equals("idle");}
    private int webLeft(){return 6;}
    private int webWidth(){return pw-2*webLeft();}
    private boolean webInside(double x,double y){return browser!=null&&!browser.homePage()&&x>=left+webLeft()&&x<left+webLeft()+webWidth()&&y>=top+webTop()&&y<top+webTop()+webHeight();}
    private int webButton(int button){return button==InputConstants.MOUSE_BUTTON_LEFT?0:button==InputConstants.MOUSE_BUTTON_RIGHT?1:2;}
    private int webX(double x){return (int)((x-left-webLeft())*webPixelScale);}
    private int webY(double y){return (int)((y-top-webTop())*webPixelScale);}
    private void browserNavigate(){if(browser!=null&&browserAddress!=null){browser.navigate(browserAddress.getValue());browserAddress.setFocused(false);webFocus=true;rebuildWidgets();syncWebTextFocus();}}
    private boolean doomMouse;
    public boolean doomMouseCaptured(){return doomMouse&&doom!=null&&app.equals("doom")&&!lockVisible()&&closingAt==0;}
    public void doomMouseMotion(double dx){if(doomMouseCaptured())doom.mouse(dx);}
    private void doomCapture(boolean capture){
        doomMouse=capture;
        if(doom!=null)doom.releaseKeys();
        var window=minecraft.getWindow();
        if(capture)InputConstants.grabMouse(window,window.getScreenWidth()/2.0,window.getScreenHeight()/2.0);
        else{InputConstants.releaseMouse(window,window.getScreenWidth()/2.0,window.getScreenHeight()/2.0);minecraft.mouseHandler.setIgnoreFirstMove();}
    }
    private int gameDialogState=-1;
    private int homePage,installTicks;
    private String pressedHome="",draggedHome="";
    private double homeDownX,homeDownY,homePointerX,homePointerY;
    private long homeDownAt,homeEdgeAt,homeWheelAt;
    private boolean homeGesture;
    private boolean homeMenu, wallpaperFromHome;
    private int homeMenuX, homeMenuY;
    private static final String[] CORE_TITLES={"Телефон","Макс","Галерея","Контакты","Долберис","Play Маркет","Диски","Казино","Telegram","VPN","Навигатор","Настройки"};
    private static final int[] CORE_COLORS={0xff38b983,0xff417cf1,0xffef648f,0xffe8a646,0xffe561a7,0xff37ae93,0xff409eae,0xff986be1,0xff299ed8,0xff36ae98,0xffe87935,0xff71839f};
    private String appIcon(String id){return id.startsWith("game_")?id.substring(5):id;}
    private static final List<String> CORE_IDS=List.of("phone","max","gallery","contacts","shop","market","discs","casino","telegram","vpn","navigator","settings");
    private static final List<String> DOWNLOADS=List.of("solitaire","durak","music","discs","casino","telegram","vpn","navigator","game_blockblast","game_tetris","game_snake","game_mines","game_2048","game_sudoku","game_dino","doom","browser","neftgames","youtube","tiktok");
    private final Map<String,PhoneScrollList.Position> listPositions=new HashMap<>();
    private net.minecraft.client.gui.components.AbstractWidget scrollPanel;

    private PhoneSolitaire solitaire;
    private PhoneDurak.State cardsState=new PhoneDurak.State(List.of(),null,"");
    private int selectedColumn=-2,selectedIndex,cardTarget,handPage,botCount=1;
    private long cardsPoll;
    public void acceptCards(PhoneDurak.State state){
        boolean changed=!java.util.Objects.equals(cardsState,state);cardsState=state;
        if(state.game()!=null)cardTarget=PhoneDurakGame.defenseTarget(state.game(),cardTarget);else cardTarget=-1;
        if(!state.error().isEmpty())status(state.error());
        if(changed&&app.equals("durak"))rebuildWidgets();
    }
    private void cardsAction(String op,String room,int value){cardsPoll=System.currentTimeMillis();request("durak",op,room,value);}
    private void solitairePick(int column,int index){
        if(selectedColumn!=-2&&solitaire.move(selectedColumn,selectedIndex,column,false)){selectedColumn=-2;if(solitaire.won())status("Пасьянс сошёлся!");}
        else {selectedColumn=column;selectedIndex=index;}
        rebuildWidgets();
    }
    private boolean solitaireDragging,solitaireRepeat;private double solitaireX,solitaireY,solitaireDownX,solitaireDownY;
    private void solitaireHome(){
        if(selectedColumn==-2){status("Сначала выберите карту");return;}
        var from=selectedColumn<0?solitaire.waste:solitaire.columns.get(selectedColumn);
        if(selectedIndex>=0&&selectedIndex<from.size()&&solitaire.move(selectedColumn,selectedIndex,from.get(selectedIndex)/13,true)){selectedColumn=-2;if(solitaire.won())status("Пасьянс сошёлся!");}
        else status("В дом: туз, затем карты той же масти по порядку");
        rebuildWidgets();
    }
    private boolean solitaireDown(double px,double py){
        int x=left+16,y=top+81;
        if(py>=y&&py<y+38&&px>=x+87&&px<x+203){int suit=(int)(px-x-87)/29;if(selectedColumn!=-2&&solitaire.move(selectedColumn,selectedIndex,suit,true))selectedColumn=-2;else status("В дом: начиная с туза, по масти");rebuildWidgets();return true;}
        int source=-2,index=-1;
        if(px>=x+29&&px<x+54&&py>=y&&py<y+38&&!solitaire.waste.isEmpty()){source=-1;index=solitaire.waste.size()-1;}
        if(px>=x&&px<x+203&&py>=y+55&&py<top+ph-95){
            int col=(int)(px-x)/29;if(col>=7||px-x-col*29>=25)return false;var stack=solitaire.columns.get(col);
            if(selectedColumn!=-2&&(selectedColumn!=col)&&solitaire.move(selectedColumn,selectedIndex,col,false)){selectedColumn=-2;rebuildWidgets();return true;}
            if(!stack.isEmpty()){int n=Math.min(stack.size()-1,(int)(py-y-55)/tableauStep());if(n>=solitaire.hidden[col]&&py<y+55+(stack.size()-1)*tableauStep()+38){source=col;index=n;}}
        }
        if(source==-2)return false;
        solitaireRepeat=selectedColumn==source&&selectedIndex==index;selectedColumn=source;selectedIndex=index;
        solitaireDragging=true;solitaireX=solitaireDownX=px;solitaireY=solitaireDownY=py;rebuildWidgets();return true;
    }
    private void solitaireDrop(double px,double py){
        solitaireDragging=false;int x=left+16,y=top+81;
        if(Math.hypot(px-solitaireDownX,py-solitaireDownY)<5){if(solitaireRepeat)solitaireHome();return;}
        boolean moved=false;
        if(py>=y&&py<y+38&&px>=x+87&&px<x+203)moved=solitaire.move(selectedColumn,selectedIndex,(int)(px-x-87)/29,true);
        else if(px>=x&&px<x+203&&py>=y+55&&py<top+ph-95)moved=solitaire.move(selectedColumn,selectedIndex,(int)(px-x)/29,false);
        if(moved){selectedColumn=-2;if(solitaire.won())status("Пасьянс сошёлся!");}else status("Чередуйте цвета и кладите меньшую карту на большую. Пусто — только король");rebuildWidgets();
    }
    private int tableauStep(){int max=solitaire.columns.stream().mapToInt(List::size).max().orElse(1);return Math.min(15,Math.max(5,160/Math.max(1,max-1)));}
    private PhoneButton cardHit(int x,int y,int w,int h,Runnable action){return button("",x,y,w,h,action).hitOnly();}
    private void cardsWidgets(){
        int x=left+16,y=top+81,w=pw-32;
        if(app.equals("solitaire")){
            if(solitaire==null)solitaire=new PhoneSolitaire();
            cardHit(x,y,25,38,()->{solitaire.draw();selectedColumn=-2;rebuildWidgets();});
            cardHit(x+29,y,25,38,()->{if(!solitaire.waste.isEmpty()){selectedColumn=-1;selectedIndex=solitaire.waste.size()-1;rebuildWidgets();}});
            for(int suit=0;suit<4;suit++){final int dest=suit;cardHit(x+87+suit*29,y,25,38,()->{if(selectedColumn!=-2&&solitaire.move(selectedColumn,selectedIndex,dest,true)){selectedColumn=-2;if(solitaire.won())status("Пасьянс сошёлся!");rebuildWidgets();}});}
            int step=tableauStep();for(int col=0;col<7;col++){final int c=col;var stack=solitaire.columns.get(col);if(stack.isEmpty())cardHit(x+col*29,y+55,25,38,()->solitairePick(c,0));
                for(int n=solitaire.hidden[col];n<stack.size();n++){final int index=n;cardHit(x+col*29,y+55+n*step,25,n==stack.size()-1?38:step,()->solitairePick(c,index));}}
            button("Отмена",x,top+ph-69,(w-8)/3,25,()->{solitaire.undo();selectedColumn=-2;rebuildWidgets();});
            button("В дом",x+(w+4)/3,top+ph-69,(w-8)/3,25,this::solitaireHome);
            button("Заново",x+2*(w+4)/3,top+ph-69,(w-8)/3,25,()->{solitaire=new PhoneSolitaire();selectedColumn=-2;rebuildWidgets();});return;
        }
        var game=cardsState.game();
        if(game==null){
            button("Ботов: "+botCount,x,y,w,26,()->{botCount=botCount%5+1;rebuildWidgets();});
            button("Играть с ботами",x,y+33,w,28,()->cardsAction("create","",botCount));
            button("Создать онлайн-стол",x,y+69,w,28,()->cardsAction("create","",0));
            var rows=new ArrayList<PhoneScrollList.Row>();for(var room:cardsState.rooms())rows.add(new PhoneScrollList.Row(room.name(),room.players()+" / 6 игроков","durak",0xffbd6743,"Войти",true,()->cardsAction("join",room.id(),0),"",null));
            scrollList(rows,y+133,56);return;
        }
        if(!game.started()){
            button("Добавить бота",x,y+172,w,27,()->cardsAction("bot","",0)).active=minecraft.player!=null&&game.owner().equals(minecraft.player.getUUID().toString())&&game.players().size()<6;
            button("Начать партию",x,y+207,w,29,()->cardsAction("start","",0)).active=minecraft.player!=null&&game.owner().equals(minecraft.player.getUUID().toString())&&game.players().size()>1;
        }else if(!game.over()){
            for(int i=0;i<game.attacks().size();i++){final int n=i;cardHit(x+(i%3)*67,y+94+(i/3)*48,61,46,()->{cardTarget=n;rebuildWidgets();});}
            int pages=Math.max(1,(game.hand().size()+11)/12);handPage=Math.clamp(handPage,0,pages-1);
            for(int i=handPage*12;i<Math.min(game.hand().size(),handPage*12+12);i++){final int card=game.hand().get(i);int n=i%12;cardHit(x+(n%6)*34,top+ph-166+(n/6)*43,30,40,()->cardsAction("play","",card+64*Math.max(0,cardTarget))).active=PhoneDurakGame.canPlay(game,minecraft.player.getUUID().toString(),card,cardTarget);}
            if(pages>1)button((handPage+1)+" / "+pages,x+w-48,y+66,48,14,()->{handPage=(handPage+1)%pages;rebuildWidgets();});
            button("Взять",x,top+ph-75,(w-6)/2,26,()->cardsAction("take","",0)).active=game.players().get(game.defender()).id().equals(minecraft.player.getUUID().toString())&&!game.taking()&&game.covers().contains(-1);
            button("Бито / пас",x+(w+6)/2,top+ph-75,(w-6)/2,26,()->cardsAction("end","",0)).active=game.players().get(game.attacker()).id().equals(minecraft.player.getUUID().toString())&&!game.attacks().isEmpty()&&(game.taking()||!game.covers().contains(-1));
        }
        button("Выйти из стола",x,top+ph-41,w,21,()->{handPage=0;cardsAction("leave","",0);}).transparent();
    }
    private String cardLabel(int card){String[] ranks={"A","2","3","4","5","6","7","8","9","10","J","Q","K"};return ranks[card%13]+new String[]{"♠","♥","♦","♣"}[card/13];}
    private void drawCard(net.minecraft.client.gui.GuiGraphicsExtractor g,int card,int x,int y,int w,int h,boolean selected){
        PhoneButton.rounded(g,x-1,y-1,w+2,h+2,4,selected?theme.accent():0xff47685e);
        PhoneButton.rounded(g,x,y,w,h,3,card==-2?0xff305b8c:card<0?0xff234b3c:0xfff4f0e6);
        if(card>=0)text(g,cardLabel(card),x+3,y+4,PhoneSolitaire.red(card)?0xffba354a:0xff202c37);
        else if(card==-2)text(g,"◆",x+w/2-4,y+8,0xffb6d4ee);
    }
    private void cardsRender(net.minecraft.client.gui.GuiGraphicsExtractor g){
        int x=left+16,y=top+81,w=pw-32;
        if(app.equals("solitaire")){
            if(solitaire==null)return;
            PhoneButton.rounded(g,x-5,y-6,w+10,ph-158,10,0xff163e32);
            drawCard(g,solitaire.stock.isEmpty()?-1:-2,x,y,25,38,false);
            drawCard(g,solitaire.waste.isEmpty()?-1:solitaire.waste.getLast(),x+29,y,25,38,selectedColumn==-1);
            for(int suit=0;suit<4;suit++)drawCard(g,solitaire.foundation[suit]==0?-1:suit*13+solitaire.foundation[suit]-1,x+87+suit*29,y,25,38,false);
            int step=tableauStep();for(int c=0;c<7;c++){var stack=solitaire.columns.get(c);if(stack.isEmpty())drawCard(g,-1,x+c*29,y+55,25,38,false);for(int n=0;n<stack.size();n++)drawCard(g,n<solitaire.hidden[c]?-2:stack.get(n),x+c*29,y+55+n*step,25,38,selectedColumn==c&&n>=selectedIndex);}
            text(g,navClip("Тяните карту · повторный клик — в дом",w),x,y+42,theme.muted());
            text(g,"Ходов: "+solitaire.moves,x,top+ph-91,theme.muted());return;
        }
        var game=cardsState.game();
        if(game==null){text(g,"Столы игроков на сервере",x,y+112,theme.muted());return;}
        if(!game.started()){int row=0;for(var p:game.players())text(g,p.name()+(p.bot()?" · бот":""),x,y+row++*23,theme.text());return;}
        String me=minecraft.player==null?"":minecraft.player.getUUID().toString();
        for(int i=0;i<game.players().size();i++){
            var p=game.players().get(i);int px=x+(i%2)*(w/2+2),py=y+(i/2)*16;
            String role=i==game.defender()?"Щ":i==game.attacker()?"А":"·";
            String label=(p.id().equals(me)?"Вы":p.name())+" "+role+" · "+(p.out()?"✓":p.cards()+" карт");
            PhoneButton.rounded(g,px,py,w/2-2,14,5,p.id().equals(me)?theme.selected():theme.card());
            text(g,navClip(label,w/2-8),px+3,py+1,theme.text());
        }
        boolean defending=game.players().get(game.defender()).id().equals(me),attacking=game.players().get(game.attacker()).id().equals(me);
        text(g,navClip(game.status(),w),x,y+51,theme.text());
        text(g,"Козырь "+cardLabel(game.trump())+" · Колода "+game.deck(),x,y+66,theme.muted());
        text(g,navClip(defending?(game.hand().stream().anyMatch(c->PhoneDurakGame.canTransfer(game,me,c))?"Можно перевести картой того же ранга":"Защита · выберите светлую карту"):attacking?"Ваш ход · А: атака, Щ: защита":"Подкинуть карту того же ранга",w),x,y+80,theme.accentText());
        for(int i=0;i<game.attacks().size();i++){int cx=x+(i%3)*67,cy=y+94+(i/3)*48;drawCard(g,game.attacks().get(i),cx,cy,27,38,cardTarget==i&&game.covers().get(i)<0);if(game.covers().get(i)>=0)drawCard(g,game.covers().get(i),cx+25,cy+7,27,38,false);}
        if(game.over()){center(g,"Партия завершена",top+ph-132,theme.text());return;}
        for(int i=handPage*12;i<Math.min(game.hand().size(),handPage*12+12);i++){int n=i%12;drawCard(g,game.hand().get(i),x+(n%6)*34,top+ph-166+(n/6)*43,30,40,PhoneDurakGame.canPlay(game,me,game.hand().get(i),cardTarget));}
    }

    private PhoneNavigationApp railwayApp;
    PhoneNavigationApp.Layout railwayLayout(){return new PhoneNavigationApp.Layout(font,theme,left+16,top+77,pw-32,ph-105);}
    PhoneButton railwayButton(String label,int x,int y,int w,int h,Runnable action){return button(label,x,y,w,h,action);}
    void railwayRows(List<PhoneScrollList.Row> rows,int y,int h){if(scrollPanel!=null)removeWidget(scrollPanel);scrollPanel=addRenderableWidget(new PhoneScrollList(left+16,y,pw-32,Math.max(0,top+ph-32-y),theme,listPositions.computeIfAbsent(app,k->new PhoneScrollList.Position()),rows,h).balanced());}
    void railwayEdit(String value,int x,int y,int w,java.util.function.Consumer<String> change){var edit=new PhoneEditBox(font,x,y,w,20,theme.text(),theme.muted());edit.setHint(PhoneTheme.label("Введите значение…"));edit.setMaxLength(256);edit.setValue(value);edit.setResponder(change);addRenderableWidget(edit);}
    void railwayRedraw(boolean reset){if(reset)listPositions.remove("navigator");rebuildWidgets();}
    void railwayStatus(String value){status(value);}
    void railwayClose(){go("home");}
    public void acceptNavigatorBoard(Object payload){if(railwayApp!=null)railwayApp.board(payload);}
    private PhoneNavigator.Data navigation=new PhoneNavigator.Data(0,0,0,List.of(),List.of(),"");
    private String navFrom="",navTo="",navFilter="";
    private boolean navDestination,navLoading,navSearched;
    private int navSerial,navJourney;
    private long navRequested;
    public void acceptNavigation(PhoneNavigator.Data value){
        if(value.serial()!=navSerial)return;navigation=value;navLoading=false;
        if(app.startsWith("nav"))rebuildWidgets();
    }
    private void navQuery(){navLoading=true;navRequested=System.currentTimeMillis();navSerial++;request("navigator",navFrom,navTo,navSerial);}
    private void navPick(boolean destination){navDestination=destination;navFilter="";go("navstation");}
    private String navClock(long ticks){long minutes=Math.floorMod(ticks+6000,24000)*1440/24000;return String.format(java.util.Locale.ROOT,"%02d:%02d",minutes/60,minutes%60);}
    private String navTime(long ticks){return navClock(navigation.clock()+ticks-navigation.now());}
    private String navDuration(long ticks){long seconds=Math.max(0,ticks/20);return seconds>=60?seconds/60+" мин "+seconds%60+" с":seconds+" с";}
    private String navClip(String value,int width){return font.plainSubstrByWidth(value,width);}
    private void navStations(){
        if(scrollPanel!=null)removeWidget(scrollPanel);
        var rows=new ArrayList<PhoneScrollList.Row>();
        for(String station:navigation.stations())if(station.toLowerCase(java.util.Locale.ROOT).contains(navFilter.toLowerCase(java.util.Locale.ROOT)))
            rows.add(new PhoneScrollList.Row(navClip(station,pw-62),"Железнодорожная станция","",0,"",true,()->{if(navDestination)navTo=station;else navFrom=station;navSearched=false;go("navigator");},"",null));
        scrollList(rows,top+136,57);
    }
    private void navigationWidgets(){
        int x=left+16,y=top+77,w=pw-32;
        if(app.equals("navstation")){
            var field=new PhoneEditBox(font,x+12,y+21,w-24,22,theme.text(),theme.muted());field.setHint(PhoneTheme.label("Поиск станции…"));field.setValue(navFilter);addRenderableWidget(field);
            field.setResponder(value->{navFilter=value;listPositions.remove(app);navStations();});navStations();return;
        }
        var rows=new ArrayList<PhoneScrollList.Row>();
        if(app.equals("navroute")){
            if(navJourney<navigation.journeys().size()){
                var journey=navigation.journeys().get(navJourney);
                for(var leg:journey.legs()){
                    rows.add(new PhoneScrollList.Row(navClip(leg.train(),w-24),leg.line().isBlank()?"Поезд":navClip("Линия · "+leg.line(),w-24),"",0,"",false,()->{},"",null));
                    rows.add(new PhoneScrollList.Row(navClip(leg.from(),w-24),navTime(leg.departure())+" · Посадка"+(leg.estimated()?" · ≈":""),"",0,"",false,()->{},"",null));
                    rows.add(new PhoneScrollList.Row(navClip(leg.to(),w-24),navTime(leg.arrival())+" · Прибытие","",0,"",false,()->{},"",null));
                }
            }
            scrollList(rows,y+32,56);return;
        }
        button("Откуда · "+navClip(navFrom.isEmpty()?"Выберите станцию":navFrom,w-70),x,y+22,w,38,()->navPick(false)).row(theme.text(),theme.muted());
        button("Куда · "+navClip(navTo.isEmpty()?"Выберите станцию":navTo,w-60),x,y+68,w,38,()->navPick(true)).row(theme.text(),theme.muted());
        button("Поменять местами",x,y+113,w,24,()->{String old=navFrom;navFrom=navTo;navTo=old;navSearched=false;rebuildWidgets();}).transparent();
        button(navLoading?"Поиск…":"Найти маршрут",x,y+145,w,30,()->{navSearched=true;navQuery();rebuildWidgets();}).active=!navLoading&&!navFrom.isEmpty()&&!navTo.isEmpty()&&!navFrom.equals(navTo);
        if(navSearched&&!navLoading&&navigation.error().isEmpty())for(int i=0;i<navigation.journeys().size();i++){
            final int index=i;var j=navigation.journeys().get(i);
            String trains=j.legs().stream().map(PhoneNavigator.Leg::train).distinct().collect(java.util.stream.Collectors.joining(" → "));
            rows.add(new PhoneScrollList.Row(navTime(j.departure())+" — "+navTime(j.arrival())+" · "+Math.max(0,j.legs().size()-1)+" перес.",navClip(trains,w-24),"",0,"",true,()->{navJourney=index;go("navroute");},"",null));
        }
        scrollList(rows,y+203,64);
    }
    private void navigationRender(GuiGraphicsExtractor g,int fg,int muted){
        int x=left+16,y=top+77,w=pw-32;
        if(app.equals("navstation")){text(g,navDestination?"Станция назначения":"Станция отправления",x,y-2,muted);PhoneButton.rounded(g,x,y+13,w,35,12,theme.card());if(navigation.stations().isEmpty())text(g,"Нет доступных станций",x,y+66,muted);return;}
        if(app.equals("navroute")){
            if(navJourney<navigation.journeys().size()){var j=navigation.journeys().get(navJourney);text(g,navDuration(j.arrival()-j.departure())+" в пути · "+j.legs().size()+" поезд(а)",x,y,muted);}return;
        }
        text(g,"Железнодорожные маршруты",x,y-1,muted);
        text(g,navLoading?"Получаем расписание…":!navigation.error().isEmpty()?"Расписание недоступно":navigation.stations().size()+" станций · Railways Navigator",x,y+187,muted);
        if(!navigation.error().isEmpty()){
            int yy=y+215;for(var line:font.split(PhoneTheme.label(navigation.error()),w)){PhoneTypography.draw(g,font,line,x,yy,muted);yy+=14;}
        }else if(navSearched&&!navLoading&&navigation.journeys().isEmpty())text(g,"Маршрутов не найдено",x,y+218,muted);
        else if(!navSearched&&!navLoading)text(g,"Выберите станции для поиска",x,y+218,muted);
    }
    private String lootModel="";private String lootReward="";private long lootAt;private boolean lootPending;
    private static boolean isIPhone(String d){return d.startsWith("iphone")||d.equals("aphone_18_pro_max");}
    private String deviceName(){return switch(theme.device){case "xiaomi_17_ultra"->"Xiaomi 17 Ultra";case "oneplus_15"->"OnePlus 15";case "google_pixel_10"->"Google Pixel 10";case "iphone_18_pro_max","iphone","aphone_18_pro_max"->"iPhone 18 Pro Max";default->"Самсунг 67";};}
    private String systemName(){return switch(theme.device){case "xiaomi_17_ultra"->"HyperOS";case "oneplus_15"->"OxygenOS";case "google_pixel_10"->"Pixel UI";case "iphone_18_pro_max","iphone","aphone_18_pro_max"->"iOS";default->"One UI";};}
    private String marketName(){return isIPhone(theme.device)?"App Store":"Play Маркет";}
    private String appTitle(String id){if(id.equals("solitaire"))return "Косынка";if(id.equals("durak"))return "Дурак";if(id.equals("music"))return "Музыка";if(id.equals("browser"))return switch(PhoneAppIcons.pack(theme.device)){case "ios"->"Safari";case "oneui"->"Samsung Internet";default->"Браузер";};if(id.equals("neftgames"))return "NeftGames";if(id.equals("youtube"))return "YouTube";if(id.equals("tiktok"))return "TikTok";if(id.equals("doom"))return "DOOM";if(id.equals("market"))return marketName();int game=Arrays.asList(PhoneGame.IDS).indexOf(appIcon(id));return game>=0?PhoneGame.TITLES[game]:CORE_TITLES[CORE_IDS.indexOf(id)];}
    private int appColor(String id){if(id.equals("solitaire"))return 0xff268867;if(id.equals("durak"))return 0xffbd6743;if(id.equals("music"))return 0xff409eae;if(id.equals("browser"))return 0xff4285f4;if(id.equals("neftgames"))return 0xffeab63a;if(id.equals("youtube"))return 0xffff0033;if(id.equals("tiktok"))return 0xff15151b;if(id.equals("doom"))return 0xffa8492e;int game=Arrays.asList(PhoneGame.IDS).indexOf(appIcon(id));return game>=0?GAME_COLORS[game]:CORE_COLORS[CORE_IDS.indexOf(id)];}
    private String installKey(String id){return id.startsWith("game_")?id.substring(5):id;}
    private int boomboxPrice(){return data.offers().stream().filter(o->o.id().equals("boombox")).mapToInt(PhoneData.Offer::price).findFirst().orElse(1500);}
    private int lootPrice(String kind){return data.offers().stream().filter(o->o.id().equals(kind+"_lootbox")).mapToInt(PhoneData.Offer::price).findFirst().orElse(kind.equals("phone")?2500:250);}
    private void buyLoot(String kind){if(lootPending)return;lootPending=true;request("lootbox",kind,"",0);}
    private void launchApp(String id){
        if(DOWNLOADS.contains(id)&&!theme.installed.contains(installKey(id))){go("market");status("Установите «"+appTitle(id)+"»");return;}
        if(id.equals("solitaire")){if(solitaire==null)solitaire=new PhoneSolitaire();go(id);return;}
        if(id.equals("durak")){go(id);cardsAction("list","",0);return;}
        if(webApp(id)){if(browser!=null)browser.detach();browser=PhoneBrowser.acquire(id);webFocus=true;webMenu=false;go(id);return;}
        if(id.equals("doom")){if(doom!=null)doom.close();doom=new PhoneDoom();doom.sensitivity(theme.doomSensitivity);go("doom");return;}
        if(id.startsWith("game_")){launchGame(Arrays.asList(PhoneGame.IDS).indexOf(id.substring(5)));return;}
        if(id.equals("navigator")){if(railwayApp==null)railwayApp=PhoneNavigationApp.create(this);go(id);if(railwayApp!=null)railwayApp.open();else navQuery();rebuildWidgets();}else go(id);
    }
    private int widgetStep(){return PhoneStyle.rowStep(theme.device);}
    private int widgetWidth(){return 2*((pw-30)/4)-8;}
    private int widgetHeight(){return 2*widgetStep()-6;}
    private int widgetLeft(){int cell=(pw-30)/4;return left+(pw-4*cell)/2+4;}
    private int widgetTop(){return top+PhoneStyle.gridY(theme.device,ph);}
    private int widgetRows(){return 3;}
    private int snapWidgetX(double x){return widgetLeft()+(x-widgetLeft()>=((pw-30)/4)?2*((pw-30)/4):0);}
    private int snapWidgetY(double y){return widgetTop()+Math.clamp((int)Math.round((y-widgetTop())/widgetStep()),0,widgetRows()-1)*widgetStep();}
    private int widgetX(PhoneTheme.HomeWidget v){return widgetLeft()+Math.round(v.x)*2*((pw-30)/4);}
    private int widgetY(PhoneTheme.HomeWidget v){return widgetTop()+Math.round(v.y*(widgetRows()-1))*widgetStep();}
    private PhoneTheme.HomeWidget homeWidget(String id){if(!id.startsWith("@"))return null;for(var v:theme.homeWidgets)if(id.equals("@"+v.id))return v;return null;}
    private int launcherPages(){int count=PhoneHomeLayout.pages(theme.appSlots);for(var v:theme.homeWidgets)count=Math.max(count,v.page+1);return Math.min(12,Math.max(1,count));}
    private String widgetAt(double x,double y){for(int i=theme.homeWidgets.size()-1;i>=0;i--){var v=theme.homeWidgets.get(i);if(v.page==homePage&&x>=widgetX(v)&&x<widgetX(v)+widgetWidth()&&y>=widgetY(v)&&y<widgetY(v)+widgetHeight())return "@"+v.id;}return "";}
    private boolean widgetFits(PhoneTheme.HomeWidget v,int page,int x,int y){
        if(x<widgetLeft()||x+widgetWidth()>left+pw-12||y<widgetTop()||y+widgetHeight()>widgetTop()+4*widgetStep())return false;
        for(var other:theme.homeWidgets)if(other!=v&&other.page==page&&overlap(x,y,widgetWidth(),widgetHeight(),widgetX(other),widgetY(other),widgetWidth(),widgetHeight()))return false;
        return true;
    }
    private static boolean overlap(int x,int y,int w,int h,int a,int b,int c,int d){return x<a+c&&x+w>a&&y<b+d&&y+h>b;}
    private void placeWidget(PhoneTheme.HomeWidget v,int page,int x,int y){v.page=page;v.x=(snapWidgetX(x)-widgetLeft())/(2f*((pw-30)/4));v.y=(snapWidgetY(y)-widgetTop())/(float)Math.max(1,(widgetRows()-1)*widgetStep());}
    private void migrateWidgetGrid(){if(theme.widgetGridRevision>=2)return;var placed=new ArrayList<PhoneTheme.HomeWidget>();for(var v:theme.homeWidgets){int x=widgetX(v),y=widgetY(v);boolean fit=true;for(var other:placed)if(v.page==other.page&&overlap(x,y,widgetWidth(),widgetHeight(),widgetX(other),widgetY(other),widgetWidth(),widgetHeight()))fit=false;
        if(!fit){boolean found=false;for(int page=0;page<12&&!found;page++)for(int row=0;row<widgetRows()&&!found;row++)for(int col=0;col<2&&!found;col++){int ax=widgetLeft()+col*2*((pw-30)/4),ay=widgetTop()+row*widgetStep();boolean free=true;for(var other:placed)if(other.page==page&&overlap(ax,ay,widgetWidth(),widgetHeight(),widgetX(other),widgetY(other),widgetWidth(),widgetHeight()))free=false;if(free){placeWidget(v,page,ax,ay);found=true;}}}else placeWidget(v,v.page,x,y);placed.add(v);}theme.widgetGridRevision=2;theme.save();}
    private void addHomeWidget(String kind){
        if(theme.homeWidgets.size()>=16){status="Не больше 16 виджетов";statusUntil=System.currentTimeMillis()+3000;return;}
        var v=new PhoneTheme.HomeWidget(kind,0,0,0);
        for(int page=0;page<12;page++)for(int y=widgetTop();y+widgetHeight()<=widgetTop()+4*widgetStep();y+=widgetStep())for(int x=widgetLeft();x+widgetWidth()<=left+pw-12;x+=2*((pw-30)/4))if(widgetFits(v,page,x,y)){
            placeWidget(v,page,x,y);theme.homeWidgets.add(v);theme.homePages=launcherPages();homePage=page;theme.save();go("home");return;}
        status="Нет свободного места";statusUntil=System.currentTimeMillis()+3000;
    }
    private boolean widgetBlocksSlot(int slot){if(PhoneHomeLayout.dock(slot))return false;int cell=(pw-30)/4,pos=slot%20,ax=left+(pw-4*cell)/2+(pos%4)*cell,ay=top+PhoneStyle.gridY(theme.device,ph)+(pos/4)*PhoneStyle.rowStep(theme.device);for(var v:theme.homeWidgets)if(v.page==slot/20&&overlap(ax,ay,cell,PhoneStyle.rowStep(theme.device),widgetX(v),widgetY(v),widgetWidth(),widgetHeight()))return true;return false;}
    private void makeRoomForApp(int slot){
        int cell=(pw-30)/4,pos=slot%20,ax=left+(pw-4*cell)/2+(pos%4)*cell,ay=top+PhoneStyle.gridY(theme.device,ph)+(pos/4)*widgetStep();
        for(var v:theme.homeWidgets)if(v.page==slot/20&&overlap(ax,ay,cell,widgetStep(),widgetX(v),widgetY(v),widgetWidth(),widgetHeight())){
            boolean moved=false;
            for(int page=0;page<12&&!moved;page++)for(int row=0;row<widgetRows()&&!moved;row++)for(int col=0;col<2&&!moved;col++){
                int wx=widgetLeft()+col*2*cell,wy=widgetTop()+row*widgetStep();
                if(page==slot/20&&overlap(ax,ay,cell,widgetStep(),wx,wy,widgetWidth(),widgetHeight()))continue;
                if(widgetFits(v,page,wx,wy)){placeWidget(v,page,wx,wy);moved=true;}
            }
        }
    }
    private void avoidWidgetIcons(){for(var entry:theme.appSlots.entrySet())if(widgetBlocksSlot(entry.getValue())){for(int slot=0;slot<240;slot++)if(slot%20<16&&!theme.appSlots.containsValue(slot)&&!widgetBlocksSlot(slot)){entry.setValue(slot);break;}}}
    private void renderWidgetPage(GuiGraphicsExtractor g,int page,float shift){g.pose().pushMatrix();g.pose().translate(shift,0);for(var v:theme.homeWidgets)if(v.page==page&&!draggedHome.equals("@"+v.id))PhoneStyle.widget(g,font,theme,v.kind,widgetX(v),widgetY(v),widgetWidth(),widgetHeight());g.pose().popMatrix();}
    private int homeCell(double x,double y){int cell=(pw-30)/4,inset=(pw-4*cell)/2;int col=(int)((x-left-inset)/cell);if(x<left+inset||x>=left+inset+4*cell||col<0||col>3)return -1;int dock=top+PhoneStyle.dockY(theme.device,ph);if(y>=dock-4&&y<dock+44)return 16+col;int grid=top+PhoneStyle.gridY(theme.device,ph),step=PhoneStyle.rowStep(theme.device);int row=(int)Math.floor((y-grid)/step);return y>=grid&&row>=0&&row<4?homePage*20+row*4+col:-1;}

    private void turnHome(int delta){int target=Math.clamp(homePage+delta,0,draggedHome.isEmpty()?theme.homePages-1:Math.min(11,theme.homePages));if(target==homePage){pageFrom=pageShift();pageAt=System.currentTimeMillis();previousHome=-1;return;}previousHome=homePage;pageFrom=(target>homePage?pw:-pw)+pageShift();pageAt=System.currentTimeMillis();homePage=target;theme.homePages=Math.max(theme.homePages,homePage+1);theme.save();homeEdgeAt=System.currentTimeMillis();rebuildWidgets();}

    private String installing="";
    private boolean controlHint;
    private boolean blockDragging;private double blockX,blockY;
    private static final int[] GAME_COLORS={0xff6d7cf6,0xffb16aee,0xff39b98b,0xffec9c42,0xffd5a548,0xff658fc8,0xff4caa82};
    private boolean gameOpen(){return app.startsWith("game_")&&game!=null;}
    private void launchGame(int i){game=new PhoneGame(PhoneGame.Kind.values()[i]);go("game_"+PhoneGame.IDS[i]);}
    private String subscriptionTerm(){int m=Math.max(1,data.elytraMinutes());return m%60==0?m/60+" ч":m+" мин";}
    private java.util.List<String> homeApps(){
        var result=new ArrayList<>(List.of("phone","max","contacts","gallery","settings","shop","market"));
        for(String id:DOWNLOADS)if(theme.installed.contains(installKey(id)))result.add(id);return result;
    }
    private void homeWidgets(){
        theme.ensureWidgets();migrateWidgetGrid();var apps=homeApps();if(theme.layoutRevision<3){theme.appSlots.clear();int[] slots={16,17,18,19,12,13,14};for(int i=0;i<7;i++)theme.appSlots.put(apps.get(i),slots[i]);theme.homePages=1;theme.layoutRevision=4;theme.save();}if(theme.layoutRevision<4){theme.appSlots.replaceAll((id,slot)->PhoneHomeLayout.migrateSlot(slot));theme.layoutRevision=4;theme.save();}var previous=new LinkedHashMap<>(theme.appSlots);PhoneHomeLayout.ensure(theme.appSlots,apps);avoidWidgetIcons();if(draggedHome.isEmpty()){theme.homePages=launcherPages();homePage=Math.min(homePage,theme.homePages-1);}if(!previous.equals(theme.appSlots))theme.save();
        for(String id:apps){int slot=theme.appSlots.get(id);if(PhoneHomeLayout.dock(slot)||slot/20!=homePage||id.equals(draggedHome))continue;int position=slot%20;
            icon(appTitle(id),appIcon(id),appColor(id),position%4,position/4,()->launchApp(id));
        }

    }

    private String roundPhase="";
    private boolean spyAllowed,watched,vpnConnecting;
    private int vpnStartedTick;private boolean vpnRolled;private long bootAt;
    private boolean vpnMaxBanner(){return !vpnConnecting||((ticks-vpnStartedTick)/120)%2==0;}
    private String spyOwner="",spyTarget="";
    private List<PhoneData.Contact> spyOwners=List.of(),spyChats=List.of();
    private final List<PhoneData.Message> spyMessages=new ArrayList<>();
    private boolean spyMore,spyLoading;
    private long spyRequestAt;
    public void acceptSpy(PhoneSpy.State state){
        boolean changed=spyAllowed!=state.allowed();spyAllowed=state.allowed();watched=state.watched();
        if(!spyAllowed&&app.startsWith("spy")){spyMessages.clear();spyOwners=spyChats=List.of();spyOwner=spyTarget="";go("max");return;}
        if(!state.owner().isEmpty()&&app.startsWith("spy")){
            if(!state.owner().equals(spyOwner)||!state.target().equals(spyTarget))return;
            spyOwners=state.owners();spyChats=state.chats();if(spyMessages.isEmpty()||state.messages().isEmpty()||state.messages().getFirst().time()<=spyMessages.getFirst().time())spyMore=state.more();spyLoading=false;
            int old=font==null?0:chatLayout().height();
            for(var m:state.messages())if(!spyMessages.contains(m))spyMessages.add(m);
            spyMessages.sort(Comparator.comparingLong(PhoneData.Message::time));
            if(chatTarget>1&&font!=null){int delta=chatLayout().height()-old;chatTarget+=delta;chatScroll+=delta;}
            rebuildWidgets();
        }else if(changed&&app.equals("max"))rebuildWidgets();
    }
    private void spyRefresh(){spyLoading=true;spyRequestAt=System.currentTimeMillis();request("spy",spyOwner,spyTarget,0);}
    private void spyOpen(String owner,String target,String screen){spyOwner=owner;spyTarget=target;spyMessages.clear();spyMore=false;go(screen);spyRefresh();}

    private PhoneComms.State comms=PhoneClient.comms.state;
    private final PhoneTheme theme=PhoneTheme.load();
    private String app="home",contact="",draft="",status="",picture="";
    private int left,top,pw,ph,page,ticks;
    private double chatScroll,chatTarget,contactScroll,contactTarget,scrollLimit;
    private boolean draggingScroll,speakerMuted;
    private long lastFrame,voiceUntil;private int voiceSeconds;
    private String voiceRef="";
    private final List<Hit> contentHits=new ArrayList<>();
    private record Hit(int x,int y,int w,int h,Runnable action){
        boolean contains(double px,double py){return px>=x&&px<x+w&&py>=y&&py<y+h;}
    }
    private record Bubble(PhoneData.Message message,int x,int y,int width,int height){}
    private record ChatLayout(List<Bubble> bubbles,int height){}
    private float uiScale=1;
    private boolean landscape,requestedLandscape;
    private boolean canRotate(){return Set.of("doom","browser","youtube").contains(app);}
    private void toggleOrientation(){requestedLandscape=!requestedLandscape;rebuildWidgets();}
    private float rotationFrom,rotationTo;
    private long rotationAt;
    private float phoneAngle(){float t=Math.clamp((System.currentTimeMillis()-rotationAt)/420f,0,1);t=t*t*(3-2*t);return rotationFrom+(rotationTo-rotationFrom)*t;}
    private float phoneScale(){double a=phoneAngle(),c=Math.abs(Math.cos(a)),sn=Math.abs(Math.sin(a));float fit=(float)Math.min((width-24)/(252*c+456*sn),(height-24)/(456*c+252*sn));float t=Math.clamp((float)(a/(Math.PI/2)),0,1);return Math.min(1,fit)*(1-t)+fit*t;}
    private float contentAngle(){return phoneAngle()-(landscape?(float)Math.PI/2:0);}
    private double localX(double x,double y){double a=contentAngle(),dx=(x-width/2.0)/phoneScale(),dy=(y-height/2.0)/phoneScale();return left+pw/2.0+dx*Math.cos(a)+dy*Math.sin(a);}
    private double localY(double x,double y){double a=contentAngle(),dx=(x-width/2.0)/phoneScale(),dy=(y-height/2.0)/phoneScale();return top+ph/2.0-dx*Math.sin(a)+dy*Math.cos(a);}
    private int webTop(){return 67;}
    private int webHeight(){return ph-webTop()-18;}
    private EditBox input,red,green,blue,discName,discUrl,wallpaperPath,groupName;
    private String wallpaperDraft="",groupDraft="";
    private final Set<String> selectedMembers=new LinkedHashSet<>();
    private final Map<String,List<PhoneData.Message>> history=new HashMap<>();
    private final Map<String,Boolean> historyMore=new HashMap<>();
    private final Map<String,PhoneData.Group> groups=new HashMap<>();
    private boolean historyLoading,wallpaperLoading,creatingChannel;
    private long historyRequest;
    public void acceptHistory(PhonePayload.History payload){
        int old=font==null?0:chatLayout().height();
        var merged=new ArrayList<>(history.getOrDefault(payload.target(),List.of()));for(var m:PhoneData.dialog(data.messages(),data.self(),payload.target()))if(!merged.contains(m))merged.add(m);for(var m:payload.messages())if(!merged.contains(m))merged.add(m);merged.sort(Comparator.comparingLong(PhoneData.Message::time));history.put(payload.target(),merged);
        historyMore.put(payload.target(),payload.more());var previous=groups.get(payload.target());if(payload.group()!=null)groups.put(payload.target(),payload.group());historyLoading=false;
        if(!Objects.equals(previous,payload.group())&&contact.equals(payload.target())&&font!=null)rebuildWidgets();
        if(contact.equals(payload.target())&&chatTarget>1&&font!=null){int delta=chatLayout().height()-old;chatScroll+=delta;chatTarget+=delta;}
    }
    private static boolean multiContact(PhoneData.Contact c){return c.name().startsWith("Группа · ")||c.name().startsWith("Канал · ");}
    private boolean groupContact(){return data.contacts().stream().anyMatch(c->c.id().equals(contact)&&multiContact(c));}
    private void older(){
        if(contact.isEmpty()||historyLoading||!historyMore.getOrDefault(contact,true))return;
        var messages=messages();String cursor=history.containsKey(contact)&&!messages.isEmpty()?PhoneData.cursor(messages.getFirst()):"";
        historyLoading=true;historyRequest=System.currentTimeMillis();request("history",contact,cursor,0);
    }
    private void importWallpaper(java.nio.file.Path path){
        if(wallpaperLoading)return;wallpaperLoading=true;status("Загрузка обоев…");
        Thread.ofVirtual().start(()->{try{String file=PhoneWallpapers.importFile(path);minecraft.execute(()->{wallpaperLoading=false;theme.customWallpaper=file;theme.save();status("Обои применены");if(minecraft.gui.screen()==this)rebuildWidgets();});}catch(Exception e){minecraft.execute(()->{wallpaperLoading=false;status(e instanceof java.io.IOException?e.getMessage():"Не удалось загрузить изображение");});}});
    }
    private void chooseWallpaper(){
        Thread.ofPlatform().start(()->{try{
            String os=System.getProperty("os.name").toLowerCase(Locale.ROOT);String[] command;
            if(os.contains("win"))command=new String[]{"powershell","-NoProfile","-STA","-Command","[Console]::OutputEncoding = [System.Text.UTF8Encoding]::new($false); Add-Type -AssemblyName System.Windows.Forms; $picker=New-Object System.Windows.Forms.OpenFileDialog; $picker.Filter='Images|*.png;*.jpg;*.jpeg'; if($picker.ShowDialog() -eq 'OK'){$picker.FileName}"};
            else if(os.contains("mac"))command=new String[]{"osascript","-e","POSIX path of (choose file with prompt \"Выберите обои PNG / JPG\")"};
            else command=new String[]{"zenity","--file-selection","--title=Выберите обои PNG / JPG","--file-filter=Изображения | *.png *.jpg *.jpeg"};
            Process chooser;try{chooser=new ProcessBuilder(command).redirectError(ProcessBuilder.Redirect.DISCARD).start();}catch(java.io.IOException unavailable){if(os.contains("win")||os.contains("mac"))throw unavailable;chooser=new ProcessBuilder("kdialog","--getopenfilename",System.getProperty("user.home"),"*.png *.jpg *.jpeg|Изображения").redirectError(ProcessBuilder.Redirect.DISCARD).start();}
            if(!chooser.waitFor(2,java.util.concurrent.TimeUnit.MINUTES)){chooser.destroyForcibly();return;}
            String file=chooser.exitValue()==0?new String(chooser.getInputStream().readAllBytes(),java.nio.charset.StandardCharsets.UTF_8).strip():null;
            if(file!=null)minecraft.execute(()->importWallpaper(java.nio.file.Path.of(file)));
        }catch(Throwable e){minecraft.execute(()->status("Вставьте путь к файлу или перетащите его в окно"));}});
    }
    @Override public void onFilesDrop(List<java.nio.file.Path> files){if((app.equals("accent")||app.equals("wallpapers")||app.equals("settings"))&&!files.isEmpty())importWallpaper(files.getFirst());else if(app.equals("discwrite")&&!files.isEmpty())selectAudio(files.getFirst());else super.onFilesDrop(files);}

    private java.nio.file.Path discFile;
    private String discLyricsName="";
    private String discLyricsCheck(){
        try{return (String)Class.forName("ru.worldlyrics.media.DiscLyricsBridge").getMethod("check",String.class).invoke(null,discLyricsName);}
        catch(ReflectiveOperationException e){return "Установите WorldLyrics 1.7.2+";}
    }
    private boolean telegramNotice;
    private boolean discFileMode=true;
    public void uploadChanged(){if(app.equals("discwrite"))rebuildWidgets();}
    private void selectAudio(java.nio.file.Path file){
        if(PhoneDiscUpload.busy())return;
        try{PhoneDiscUpload.extension(file);long size=java.nio.file.Files.size(file);if(size<1||size>PhoneDiscUploads.MAX_SIZE)throw new java.io.IOException("Выберите MP3/OGG до 20 МБ");discFile=file;discFileMode=true;
            if(discName!=null)discNameDraft=discName.getValue();
            if(discNameDraft.isBlank()){String name=file.getFileName().toString();discNameDraft=name.substring(0,name.lastIndexOf('.'));if(discNameDraft.length()>64)discNameDraft=discNameDraft.substring(0,64);if(discName!=null)discName.setValue(discNameDraft);}
            PhoneDiscUpload.status="";rebuildWidgets();
        }catch(Exception e){status(e.getMessage()==null?"Не удалось открыть файл":e.getMessage());}
    }
    private void chooseAudio(){
        Thread.ofPlatform().start(()->{try{
            String os=System.getProperty("os.name").toLowerCase(Locale.ROOT);String[] command;
            if(os.contains("win"))command=new String[]{"powershell","-NoProfile","-STA","-Command","[Console]::OutputEncoding = [System.Text.UTF8Encoding]::new($false); Add-Type -AssemblyName System.Windows.Forms; $picker=New-Object System.Windows.Forms.OpenFileDialog; $picker.Filter='Audio|*.mp3;*.ogg'; if($picker.ShowDialog() -eq 'OK'){$picker.FileName}"};
            else if(os.contains("mac"))command=new String[]{"osascript","-e","POSIX path of (choose file with prompt \"Выберите MP3 / OGG\")"};
            else command=new String[]{"zenity","--file-selection","--title=Выберите MP3 / OGG","--file-filter=Музыка | *.mp3 *.ogg"};
            Process chooser;try{chooser=new ProcessBuilder(command).redirectError(ProcessBuilder.Redirect.DISCARD).start();}catch(java.io.IOException unavailable){if(os.contains("win")||os.contains("mac"))throw unavailable;chooser=new ProcessBuilder("kdialog","--getopenfilename",System.getProperty("user.home"),"*.mp3 *.ogg|Музыка").redirectError(ProcessBuilder.Redirect.DISCARD).start();}
            if(!chooser.waitFor(2,java.util.concurrent.TimeUnit.MINUTES)){chooser.destroyForcibly();return;}
            String file=chooser.exitValue()==0?new String(chooser.getInputStream().readAllBytes(),java.nio.charset.StandardCharsets.UTF_8).strip():null;
            if(file!=null&&!file.isBlank())minecraft.execute(()->{if(minecraft.gui.screen()==this)selectAudio(java.nio.file.Path.of(file));});
        }catch(Throwable e){minecraft.execute(()->status("Перетащите MP3/OGG в окно игры"));}});
    }
    private int discSlot=-1;
    private PhoneButton purchase;
    private String discNameDraft="",discUrlDraft="";
    private long statusUntil,spinStart,lastSpin;private boolean statusGesture;private double statusDownX,statusDownY,statusDx,statusDy;
    private String spinResult="";private int spinBalance,spinSettled;private boolean spinWon,spinPending;private long spinRequested;private boolean colorDragging;
    private final int[] reels={0,0,0};
    private static final String[] SYMBOLS={"7","★","◆","♥","♣","$"};
    public PhoneScreen(PhoneData.Snapshot data){super(PhoneTheme.label("Samsung"));this.data=data;}
    public void accept(PhoneData.Snapshot next){
        int previousCoins=data.coins();
        boolean changed=!data.contacts().equals(next.contacts())||!data.messages().equals(next.messages());
        boolean soundChanged=data.soundMode()!=next.soundMode()||data.ringtone()!=next.ringtone()||data.notification()!=next.notification();
        int oldHeight=font==null?0:chatLayout().height();if(app.equals("max")&&!contact.isEmpty())history.put(contact,messages());data=next;
        if(chatTarget>1&&font!=null){int delta=chatLayout().height()-oldHeight;chatTarget+=delta;chatScroll+=delta;}
        if(next.status().equals("vpn:brick")){if(!theme.bricked){theme.bricked=true;bootAt=System.currentTimeMillis();locked=false;vpnConnecting=false;solitaireDragging=false;goNow("vpn");}return;}
        if(next.status().equals("vpn:retry")){vpnConnecting=false;status("Нет свободных серверов. Попробуйте позже");rebuildWidgets();return;}
        if(!next.status().isEmpty()){
            lootPending=false;
            if(next.status().startsWith("loot:")){String[] parts=next.status().substring(5).split(":",2);lootReward=parts[0];lootModel=parts.length>1?parts[1]:"";lootAt=System.currentTimeMillis();go("loot");}else if(next.spin()==0)status(next.status());
        }
        if(purchase!=null){purchase.active=data.elytraAvailable()&&data.buyerBalance()>=data.elytraPrice();purchase.setMessage(PhoneTheme.label((data.elytraUntil()>System.currentTimeMillis()?"Продлить":"Подключить")+" · "+data.elytraPrice()+" модсов"));}
        if(next.spin()==0&&next.status().equals("Недостаточно монет"))spinPending=false;
        if(next.spin()!=0&&next.spin()!=lastSpin){spinPending=false;spinSettled=next.coins();spinWon=next.status().startsWith("Выигрыш:");spinResult=next.status();spinBalance=previousCoins;status="";lastSpin=next.spin();spinStart=System.currentTimeMillis();reels[0]=next.a();reels[1]=next.b();reels[2]=next.c();}
        if(soundChanged&&app.equals("sounds"))rebuildWidgets();
        if(changed&&(app.equals("max")||app.equals("phone")||app.equals("contacts")))rebuildWidgets();
    }
    public void acceptComms(PhoneComms.State next){
        boolean changed=!comms.phase().equals(next.phase())||comms.recording()!=next.recording();
        if(next.status().equals("Воспроизведение")&&voiceUntil==Long.MAX_VALUE)voiceUntil=System.currentTimeMillis()+voiceSeconds*1000L;
        if(voiceUntil==Long.MAX_VALUE&&(next.transfer()==null||!next.transfer().equals("Загрузка голосового")))voiceUntil=0;
        if(next.status().contains("отменена")||next.status().contains("остановлено"))voiceUntil=0;
        comms=next;if(next.phase().equals("idle")){speakerMuted=false;PhoneClient.callMicrophoneMuted=false;}if(!next.status().isEmpty())status(next.status());
        if(changed)rebuildWidgets();
    }
    private void controlsHint(String s){status(s);controlHint=true;statusUntil=System.currentTimeMillis()+12000;}
    private void status(String s){controlHint=false;statusDx=statusDy=0;statusGesture=false;status=s;statusUntil=System.currentTimeMillis()+2400;}
    private void request(String a,String target,String text,int value){if(a.equals("boomboxcontrol")){var box=BoomboxClient.own();if(box!=null)text=box.id();}if(a.equals("recordstop")||a.equals("recordcancel")||a.equals("hangup"))PhoneClient.capture=false;if(!PhoneNetwork.send(new PhonePayload.Action(a,target,text,value)))status("На сервере нет поддержки этой функции Vaporworks");}
    private String pendingApp="";private long appClosingAt;
    private void go(String next){if(!app.equals("home")&&next.equals("home")&&appClosingAt==0){pendingApp=next;appClosingAt=System.currentTimeMillis();return;}goNow(next);}
    private void doomSensitivity(int delta){
        theme.doomSensitivity=Math.clamp(theme.doomSensitivity+delta,25,400);
        theme.save();if(doom!=null)doom.sensitivity(theme.doomSensitivity);
    }
    private void goNow(String next){webTextFocus(false);if(browser!=null&&!webApp(next)){browser.detach();browser=null;webMenu=false;}if(doomMouse&&!next.equals("doom"))doomCapture(false);if(app.equals("doom")&&!next.equals("doom")&&doom!=null){doom.close();doom=null;}appAt=System.currentTimeMillis();telegramNotice=false;homeMenu=false;homeGesture=false;draggedHome="";if(app.equals("round")&&!next.equals("round"))PhoneRoundClient.reset();if(app.equals("spychat")&&!next.equals("spychat"))request("spystop","","",0);if(input!=null)draft=input.getValue();input=null;app=next;if(!canRotate())requestedLandscape=false;if(next.equals("max")&&!contact.isEmpty()){history.remove(contact);historyMore.put(contact,true);historyLoading=false;}page=0;chatScroll=chatTarget=contactScroll=contactTarget=0;contentHits.clear();rebuildWidgets();if(next.equals("max")&&!contact.isEmpty())older();}
    private PhoneButton button(String s,int x,int y,int w,int h,Runnable action){return addRenderableWidget(new PhoneButton(s,x,y,w,h,action));}
    private PhoneButton row(String s,int y,Runnable action){return button(s,left+16,y,pw-32,36,action).row(theme.text(),theme.muted());}
    private void icon(String title,String name,int color,int col,int row,Runnable action){
        int cell=(pw-30)/4;
        addRenderableWidget(new PhoneButton(title,left+(pw-4*cell)/2+col*cell,top+PhoneStyle.gridY(theme.device,ph)+row*PhoneStyle.rowStep(theme.device),cell,PhoneStyle.pixel(theme.device)?46:59,action).icon(name,color));
    }
    @Override protected void init(){
        if(discName!=null)discNameDraft=discName.getValue();if(discUrl!=null)discUrlDraft=discUrl.getValue();discName=null;discUrl=null;
        if(wallpaperPath!=null)wallpaperDraft=wallpaperPath.getValue();wallpaperPath=null;if(groupName!=null)groupDraft=groupName.getValue();groupName=null;
        browserAddress=null;
        if(input!=null)draft=input.getValue();input=null;red=null;green=null;blue=null;purchase=null;scrollPanel=null;
        boolean nextLandscape=!lockVisible()&&comms.phase().equals("idle")&&canRotate()&&requestedLandscape;
        if(nextLandscape!=landscape){rotationFrom=phoneAngle();rotationTo=nextLandscape?(float)Math.PI/2:0;rotationAt=System.currentTimeMillis();landscape=nextLandscape;}
        ph=landscape?236:440;pw=landscape?440:236;
        // Reserve enough space for the rotating corners, in either orientation.
        uiScale=Math.min(1f,Math.min((height-12)/440f,(width-12)/236f));
        if(minecraft.player!=null){var stack=minecraft.player.getMainHandItem();if(!(stack.getItem() instanceof PhoneItem))stack=minecraft.player.getOffhandItem();theme.device=net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();}
        PhoneButton.iconContainerColor=theme.iconContainer();PhoneButton.iconInkColor=theme.iconInk();PhoneButton.device=theme.device;theme.ensureWidgets();PhoneButton.monochromeIcons=theme.monochrome();PhoneButton.accentColor=theme.accent();PhoneButton.accentTextColor=theme.accentText();PhoneButton.onAccentColor=theme.onAccent();PhoneButton.surfaceColor=theme.surface();
        left=Math.round((width/uiScale-pw)/2);top=Math.round((height/uiScale-ph)/2);
        if(browser!=null&&webApp(app)){
            float targetScale=landscape?Math.min((width-24)/456f,(height-24)/252f):uiScale;
            webPixelScale=Math.clamp((int)Math.ceil(targetScale*minecraft.getWindow().getWidth()/minecraft.getWindow().getGuiScaledWidth()),3,8);
            browser.resize(webWidth()*webPixelScale,webHeight()*webPixelScale,webPixelScale);
        }
        if(theme.bricked)return;
        if(lockVisible()){lockWidgets();return;}
        if(app.equals("doom"))button("↔",left+pw-43,top+36,24,20,this::toggleOrientation).transparent();
        button("",left+pw/2-32,top+ph-19,64,18,()->{contact="";go("home");}).hitOnly();
        if(!app.equals("home")&&!webApp(app))button("",left+12,top+40,22,24,this::back).backIcon();
        int x=left+16,y=top+77,w=pw-32;
        if(!comms.phase().equals("idle")){
            if(comms.phase().equals("incoming")){
                button("Принять вызов",left+pw/2-70,top+ph-105,52,52,()->request("accept","","",0)).glyph("call",0xff35b96e);
                button("Отклонить вызов",left+pw/2+18,top+ph-105,52,52,()->request("hangup","","",0)).glyph("hangup",0xffea5067);
            }else{
                if(comms.phase().equals("active")){
                    button("Микрофон",left+pw/2-76,top+ph-166,48,48,()->{
                        PhoneClient.callMicrophoneMuted=!PhoneClient.callMicrophoneMuted;
                        PhoneClient.capture=!PhoneClient.callMicrophoneMuted;
                        callAudio();rebuildWidgets();
                    }).glyph(PhoneClient.callMicrophoneMuted?"mic_off":"mic",PhoneClient.callMicrophoneMuted?0xffea5067:theme.surface());
                    button("Звук собеседника",left+pw/2+28,top+ph-166,48,48,()->{
                        speakerMuted=!speakerMuted;callAudio();rebuildWidgets();
                    }).glyph(speakerMuted?"speaker_off":"speaker",speakerMuted?0xffea5067:theme.surface());
                }
                button("Завершить вызов",left+pw/2-26,top+ph-86,52,52,()->request("hangup","","",0)).glyph("hangup",0xffea5067);
            }
            return;
        }
        switch(app){
            case "round" -> {
                boolean record=PhoneRoundClient.recording;
                if(record)button("Остановить запись",x,top+ph-111,w,30,PhoneRoundClient::finish);
                else if(PhoneRoundClient.phase.equals("preview")){
                    button("Просмотр",x,top+ph-146,(w-6)/2,28,PhoneRoundClient::play);
                    button("Переснять",x+(w+6)/2,top+ph-146,(w-6)/2,28,()->{if(!PhoneRoundClient.start(contact))status(PhoneRoundClient.status);rebuildWidgets();});
                    button("Отправить кружок",x,top+ph-111,w,30,PhoneRoundClient::send);
                }else if(PhoneRoundClient.phase.equals("view"))button("Повторить",x,top+ph-111,w,30,PhoneRoundClient::play);
                button("Назад в чат",x,top+ph-73,w,28,()->go("max"));
            }
            case "home" -> homeWidgets();
            case "solitaire","durak" -> cardsWidgets();
            case "navigator","navstation","navroute" -> {if(app.equals("navigator")&&railwayApp!=null)railwayApp.widgets();else navigationWidgets();}
            case "market" -> {
                var rows=new ArrayList<PhoneScrollList.Row>();
                for(String id:DOWNLOADS){
                    String key=installKey(id);boolean installed=theme.installed.contains(key);
                    rows.add(new PhoneScrollList.Row(appTitle(id),installed?"Установлено":"Приложение",appIcon(id),appColor(id),installing.equals(key)?"Загрузка…":installed?"Открыть":"Установить",installing.isEmpty(),()->{
                        if(installed)launchApp(id);else{installing=key;installTicks=0;rebuildWidgets();}
                    },installed?"Удалить":"",installed?()->{theme.installed.remove(key);theme.save();rebuildWidgets();}:null));
                }
                scrollList(rows,y+20,92);
            }
            case "browser" -> {
                button("",left+13,top+34,24,26,()->browser.back()).toolbar("chevron");
                browserAddress=discField(left+42,top+41,pw-84,4000,browser.homePage()?"":browser.url(),"Поиск или адрес");
                button("",left+pw-36,top+34,24,26,()->{webMenu=!webMenu;rebuildWidgets();}).toolbar("more");
                if(browser.homePage()){
                    setFocused(browserAddress);browserAddress.setFocused(true);webFocus=false;
                    button("Найти",x,top+157,w,28,this::browserNavigate);
                    String[] labels={"Google","YouTube","NeftGames"},urls={"https://www.google.com","https://m.youtube.com","https://neft.games"};
                    for(int i=0;i<labels.length;i++){final String url=urls[i];button(labels[i],x,top+205+i*35,w,29,()->{browser.navigate(url);rebuildWidgets();}).secondary(theme.card(),theme.text());}
                }
            }
            case "neftgames","youtube","tiktok" -> {
                button("",left+13,top+34,24,26,this::back).toolbar("chevron");
                button("",left+pw-36,top+34,24,26,()->{webMenu=!webMenu;rebuildWidgets();}).toolbar("more");
            }
            case "doom" -> {
                int controlsY=landscape?top+77:top+ph-70;
                button("Пауза",x,controlsY,landscape?76:96,26,()->{if(doom!=null)doom.tap(119);});
                button("Управление",landscape?x:x+102,landscape?controlsY+34:controlsY,landscape?76:102,26,()->controlsHint("WASD: ход · стрелки: поворот · ЛКМ/пробел: огонь · E: дверь · Enter: выбор · Esc: меню · Alt+Ё: мышь"));
            }
            case "loot" -> button("В магазин",x,top+ph-62,w,30,()->go("shop"));
            case "game_blockblast","game_tetris","game_snake","game_mines","game_2048","game_sudoku","game_dino" -> {
                if(game==null){go("home");return;}
                gameDialogState=game.over?2:game.paused?1:0;
                if(gameDialogState!=0){
                    int dialogY=top+165;
                    button(game.over?"Играть снова":"Продолжить",left+42,dialogY+62,152,28,()->{
                        if(game.over)launchGame(java.util.Arrays.asList(PhoneGame.IDS).indexOf(app.substring(5)));
                        else {game.paused=false;rebuildWidgets();}
                    });
                    button("На главный экран",left+42,dialogY+96,152,26,()->go("home"));
                    break;
                }
                if(game.kind==PhoneGame.Kind.SUDOKU)for(int n=1;n<=9;n++){final int digit=n;button(""+n,left+18+(n-1)*22,top+342,20,27,()->game.key(48+digit)).secondary(theme.card(),theme.text());}
                if(game.kind==PhoneGame.Kind.TETRIS||game.kind==PhoneGame.Kind.SNAKE||game.kind==PhoneGame.Kind.DINO){
                button("Управление",x,top+ph-45,96,23,()->controlsHint(switch(game.kind){
                    case TETRIS -> "← → / A D: движение · ↑ / W: поворот · ↓ / S: вниз · пробел: сброс · P: пауза";
                    case SNAKE -> "Стрелки или WASD: направление · P: пауза";
                    case MERGE -> "Стрелки / WASD или свайп: сдвиг плиток · P: пауза";
                    case MINES -> "ЛКМ: открыть клетку · ПКМ: поставить или убрать флаг · P: пауза";
                    case SUDOKU -> "ЛКМ: клетка · цифры 1–9: ввод · 0/Backspace/ПКМ: стереть · стрелки: выбор · P: пауза";
                    case DINO -> "Пробел / ↑ / W / ЛКМ: прыжок · отпусти раньше: короткий прыжок · ↓ / S: присесть · P: пауза";
                    case BLOCK -> "Перетащи фигуру снизу на поле мышью · P: пауза";
                }));
                button("Пауза",x+102,top+ph-45,102,23,()->{game.paused=true;rebuildWidgets();});
                }
            }
            case "telegram" -> {button("Попробовать VPN",x,top+ph-78,w,30,()->{if(telegramNotice)launchApp("vpn");}).active=telegramNotice;}
            case "vpn" -> {
                if(vpnConnecting)button("",x,y+140,w,132,()->launchApp(vpnMaxBanner()?"max":"casino")).transparent();
                button(vpnConnecting?"Остановить":"Подключить бесплатно",x,top+ph-78,w,30,()->{
                    vpnConnecting=!vpnConnecting;vpnStartedTick=ticks;vpnRolled=false;rebuildWidgets();
                });
            }
            case "spyowners","spychats","spychat" -> {}
            case "discs" -> {
                var rows=new ArrayList<PhoneScrollList.Row>();
                for(int slot:discSlots())rows.add(new PhoneScrollList.Row("Ячейка "+(slot+1),font.plainSubstrByWidth(minecraft.player.getInventory().getItem(slot).getHoverName().getString(),136),"discs",0xff429caf,"",true,()->{discSlot=slot;go("discwrite");},"",null));
                scrollList(rows,y+32,64);
            }
            case "discwrite" -> {
                discFileMode=true;
                discName=discField(x,y+54,w,64,discNameDraft,"Исполнитель - Название");
                button("Проверить текст песни",x,y+226,w,24,()->{discLyricsName=discName.getValue();discLyricsCheck();});
                button(discFile==null?"Выбрать MP3 / OGG…":"Выбрать другой файл…",x,y+108,w,28,this::chooseAudio).active=!PhoneDiscUpload.busy();
                button(PhoneDiscUpload.busy()?"Отменить":"Записать · "+data.discPrice()+" модсов",x,top+ph-65,w,28,()->{
                    if(PhoneDiscUpload.busy()){PhoneDiscUpload.cancel();PhoneDiscUpload.status="Запись отменена";rebuildWidgets();return;}
                    {if(discFile==null){status("Выберите MP3 или OGG");return;}PhoneDiscUpload.start(discFile,discSlot,discName.getValue());rebuildWidgets();}
                }).active=data.discsAvailable();
            }
            case "settings" -> {
                y=top+PhoneStyle.settingsY(theme.device);
                row("Экран · "+(theme.dark?"Тёмный":"Светлый"),y,()->{theme.dark=!theme.dark;theme.save();rebuildWidgets();});
                row("Главный экран и иконки",y+40,()->go("appearance"));
                row("Цвет интерфейса",y+80,()->go("accent"));
                row("Звуки и вибрация",y+120,()->go("sounds"));
                row("Цвет корпуса",y+160,()->go("style"));
                row("Экран блокировки",y+200,()->go("security"));
                row("Об устройстве",y+240,()->go("about"));
            }
            case "appearance" -> {
                var rows=new ArrayList<PhoneScrollList.Row>();
                rows.add(new PhoneScrollList.Row("Монохромные иконки",theme.monochrome()?"Включены · цвет темы":"Выключены · цветные","",0,"",true,()->{theme.monochromeIcons=!theme.monochrome();theme.save();rebuildWidgets();},"",null));
                rows.add(new PhoneScrollList.Row("Обои","Выбрать изображение","",0,"",true,()->{wallpaperFromHome=false;go("wallpapers");},"",null));
                scrollList(rows,y,55);
            }
            case "widgets" -> {
                var rows=new ArrayList<PhoneScrollList.Row>();
                rows.add(new PhoneScrollList.Row("Добавить часы","Удерживай виджет для переноса","",0,"",true,()->addHomeWidget("clock"),"",null));
                rows.add(new PhoneScrollList.Row("Добавить погоду","Можно разместить несколько","",0,"",true,()->addHomeWidget("weather"),"",null));
                rows.add(new PhoneScrollList.Row("Добавить календарь","Перенос на страницу: удерживай у края","",0,"",true,()->addHomeWidget("calendar"),"",null));
                for(var v:List.copyOf(theme.homeWidgets)){String title=switch(v.kind){case "clock"->"Часы";case "weather"->"Погода";default->"Календарь";};rows.add(new PhoneScrollList.Row(title+" · стр. "+(v.page+1),"Нажми, чтобы удалить виджет","",0,"",true,()->{theme.homeWidgets.remove(v);theme.homePages=launcherPages();theme.save();rebuildWidgets();},"",null));}
                scrollList(rows,y,55);
            }
            case "accent" -> {
                button("Подбирать под обои",x,y,w,40,()->{theme.wallpaperAccent=!theme.wallpaperAccent;theme.save();rebuildWidgets();}).row(theme.text(),theme.muted()).toggle(theme.wallpaperAccent);
                int color=theme.accentColor;
                red=rgb(x,y+224,color>>16&255,"R");green=rgb(x+w/3,y+224,color>>8&255,"G");blue=rgb(x+2*w/3,y+224,color&255,"B");
                button("Применить свой цвет",x,y+283,w,32,()->{int c=selectedColor();if(c<0){status("Значения RGB: от 0 до 255");return;}theme.accentColor=c;theme.wallpaperAccent=false;theme.save();rebuildWidgets();});
            }
            case "strapcolor" -> {
                var box=BoomboxClient.own();int color=box==null?0x30363b:box.strapColor();
                red=rgb(x,y+224,color>>16&255,"R");green=rgb(x+w/3,y+224,color>>8&255,"G");blue=rgb(x+2*w/3,y+224,color&255,"B");
                button("Применить цвет ремня",x,y+283,w,32,()->{int c=selectedColor();if(c<0){status("Значения RGB: от 0 до 255");return;}request("boomboxcontrol","strapcolor","",c);});
            }
            case "security" -> {
                button(theme.pinHash.isEmpty()?"Установить PIN":"Изменить PIN",x,y,w,42,()->{settingPin=true;pinDraft="";go("pinsetup");}).row(theme.text(),theme.muted());
                button("Отпечаток",x,y+54,w,44,()->{if(theme.pinHash.isEmpty()){status("Сначала установите PIN");return;}theme.bindOwner();theme.fingerprint=!theme.fingerprint;theme.save();rebuildWidgets();}).row(theme.text(),theme.muted()).toggle(theme.fingerprint);
                button("Face ID",x,y+98,w,44,()->{if(theme.pinHash.isEmpty()){status("Сначала установите PIN");return;}theme.bindOwner();theme.faceId=!theme.faceId;theme.save();rebuildWidgets();}).row(theme.text(),theme.muted()).toggle(theme.faceId);
                if(!theme.pinHash.isEmpty())button("Убрать PIN",x,y+154,w,36,()->{theme.pinHash="";theme.save();rebuildWidgets();}).row(theme.text(),theme.muted());
                button("Заблокировать сейчас",x,y+246,w,32,()->{facePreview.close();locked=true;autoFaceAttempted=false;lockMode="lock";rebuildWidgets();});
            }
            case "pinsetup" -> pinPad(true);
            case "wallpapers" -> {
                button("‹",x,y,30,28,()->{theme.customWallpaper="";theme.wallpaper=Math.floorMod(theme.wallpaper-1,PhoneWallpapers.COUNT);theme.save();rebuildWidgets();}).transparent();
                button("›",x+w-30,y,30,28,()->{theme.customWallpaper="";theme.wallpaper=(theme.wallpaper+1)%PhoneWallpapers.COUNT;theme.save();rebuildWidgets();}).transparent();
                button("Выбрать файл…",x,y+154,w,28,this::chooseWallpaper);
                wallpaperPath=discField(x,y+219,w,1024,wallpaperDraft,"Путь к PNG / JPG");
                button("Загрузить по пути",x,y+250,w,28,()->{try{importWallpaper(java.nio.file.Path.of(wallpaperPath.getValue().strip()));}catch(Exception e){status("Некорректный путь");}});
                var custom=PhoneWallpapers.files();if(!custom.isEmpty())button("Мои обои · "+custom.size(),x,y+288,w,28,()->{int i=custom.indexOf(theme.customWallpaper);theme.customWallpaper=custom.get((i+1)%custom.size());theme.save();rebuildWidgets();}).transparent();
            }
            case "groupcreate" -> {
                groupName=discField(x,y,w,40,groupDraft,creatingChannel?"Название канала":"Название группы");
                button("Создать · "+selectedMembers.size(),x,top+ph-65,w,28,()->{if(groupName.getValue().isBlank()||(!creatingChannel&&selectedMembers.isEmpty())){status("Введите название и выберите участников");return;}request(creatingChannel?"channelcreate":"groupcreate",String.join(",",selectedMembers),groupName.getValue(),0);groupDraft="";selectedMembers.clear();go("max");});
            }
            case "groupinfo" -> {
                var group=groups.get(contact);
                button(group!=null&&group.channel()?"Покинуть канал":"Выйти из группы",x,top+ph-65,w,28,()->{request("groupleave",contact,"",0);contact="";go("max");}).active=group==null||!group.channel()||!group.owner().equals(data.self())||group.members().size()==1;}
            case "sounds" -> {
                row("Режим · "+PhoneAlerts.MODES[data.soundMode()],y,()->request("soundmode","","",(data.soundMode()+1)%3));
                row("Рингтон · "+PhoneAlerts.RINGTONES[data.ringtone()],y+40,()->request("ringtone","","",(data.ringtone()+1)%3));
                row("Уведомления · "+PhoneAlerts.NOTIFICATIONS[data.notification()],y+80,()->request("notification","","",(data.notification()+1)%3));
                button("Прослушать звонок",x,y+122,w,28,()->request("previewring","","",0));
                button("Прослушать уведомление",x,y+158,w,28,()->request("previewnotify","","",0));
            }
            case "shop" -> {
                button("Бумбокс · "+boomboxPrice()+" модсов",x,y+294,w,28,()->go("boombox"));
                row("Элитры · "+subscriptionTerm(),y,()->go("elytra"));
                button(lootPending?"Покупка…":"Открыть · "+lootPrice("phone")+" модсов",x+12,y+126,w-24,28,()->buyLoot("phone")).active=!lootPending&&data.buyerBalance()>=lootPrice("phone");
                button(lootPending?"Покупка…":"Открыть · "+lootPrice("case")+" модсов",x+12,y+247,w-24,28,()->buyLoot("case")).active=!lootPending&&data.buyerBalance()>=lootPrice("case");
            }
            case "music" -> {
                int gap=6,col=(w-2*gap)/3,half=(w-gap)/2;
                button("Назад",x,y+72,col,26,()->request("boomboxcontrol","previous","",0));
                button("Пауза",x+col+gap,y+72,col,26,()->request("boomboxcontrol","pause","",0));
                button("Далее",x+2*(col+gap),y+72,w-2*(col+gap),26,()->request("boomboxcontrol","next","",0));
                button("−10 с",x,y+104,col,24,()->request("boomboxcontrol","seek","",-10));
                button("+10 с",x+2*(col+gap),y+104,w-2*(col+gap),24,()->request("boomboxcontrol","seek","",10));
                var box=BoomboxClient.own();
                for(int i=0;i<5;i++){final int slot=i;String label=box==null||box.playlist()==null||i>=box.playlist().size()?"Пусто":box.playlist().get(i);
                    button((box!=null&&box.track()==i?"▶ ":"")+(i+1)+". "+font.plainSubstrByWidth(label,w-38),x,y+138+i*26,w,22,()->request("boomboxcontrol","track","",slot));}
                button("−",x,y+274,30,24,()->request("boomboxcontrol","volumedown","",0));
                button("+",x+w-30,y+274,30,24,()->request("boomboxcontrol","volumeup","",0));
                button("Пластинки",x,y+306,half,26,()->request("boomboxcontrol","inventory","",0));
                button("Питание",x+half+gap,y+306,w-half-gap,26,()->request("boomboxcontrol","power","",0));
                button("Цвет",x+col+gap,y+104,col,24,()->go("strapcolor"));
            }
            case "boomboxskins" -> {for(int i=0;i<4;i++){final int skin=i;int price=data.offers().stream().filter(o->o.id().equals("boombox_skin")).mapToInt(PhoneData.Offer::price).findFirst().orElse(150);row(com.createfly.vaporworks.BoomboxItem.SKIN_NAMES.get(i)+" · "+price,y+32+i*52,()->request("boomboxcontrol","skin","",skin));}}
            case "boombox" -> {button("Оформления бумбокса",x,top+ph-103,w,28,()->go("boomboxskins"));button("Купить · "+boomboxPrice()+" модсов",x,top+ph-65,w,28,()->request("boombox","","",0)).active=data.buyerBalance()>=boomboxPrice();}
            case "elytra" -> {purchase=button((data.elytraUntil()>System.currentTimeMillis()?"Продлить":"Подключить")+" · "+data.elytraPrice()+" модсов",x,top+ph-65,w,28,()->request("elytra","","",0));purchase.active=data.elytraAvailable()&&data.buyerBalance()>=data.elytraPrice();}
            case "style" -> {
                red=rgb(x,y+224,(data.phoneColor()>>16)&255,"R");green=rgb(x+w/3,y+224,(data.phoneColor()>>8)&255,"G");blue=rgb(x+2*w/3,y+224,data.phoneColor()&255,"B");
                button("Покрасить · "+data.paintPrice()+" монет",x,top+ph-65,w,28,()->{int color=selectedColor();if(color<0)status("RGB: от 0 до 255");else request("paint","","",color);}).active=data.coins()>=data.paintPrice();
            }
            case "casino" -> {
                for(int i=0;i<3;i++){int bet=new int[]{10,50,100}[i];button(""+bet,x+i*(w/3+1),top+ph-107,w/3-3,27,()->{if(!spinPending&&System.currentTimeMillis()-spinStart>=2800){spinPending=true;spinRequested=System.currentTimeMillis();request("spin","","",bet);}});}
                button(data.dailyInSeconds()==0?"Бонус +200":"Бонус завтра",x,top+ph-71,w,26,()->request("daily","","",0)).active=data.dailyInSeconds()==0;
            }
            case "max","contacts","phone" -> {
                if(!app.equals("max")||contact.isEmpty()){
                    contactList(y,w);if(app.equals("max")&&spyAllowed)button("Просмотр переписок",x,top+ph-63,w,28,()->spyOpen("list","","spyowners"));if(app.equals("max")){
                        button("+ Группа",left+pw-150,top+37,67,28,()->{creatingChannel=false;selectedMembers.clear();groupDraft="";go("groupcreate");}).transparent();
                        button("+ Канал",left+pw-80,top+37,66,28,()->{creatingChannel=true;selectedMembers.clear();groupDraft="";go("groupcreate");}).transparent();
                    }
                }
                else {
                    if(contact.startsWith("support:")){if(!contact.equals("support:"+data.self()))button(name().endsWith("Закрыто")?"Открыть":"Закрыть",left+pw-80,top+34,66,28,()->request("supportclose",contact,"",name().endsWith("Закрыто")?0:1)).transparent();}
                    else if(groupContact())button("Участники",left+pw-87,top+34,73,28,()->go("groupinfo")).transparent();
                    else button("Позвонить",left+pw-45,top+34,30,30,()->request("dial",contact,"",0)).glyph("call",theme.accent());
                    chatControls(x,w);
                }
            }
            case "gallery","attach" -> {
                var rows=new ArrayList<PhoneGallery.Entry>();
                for(int slot:photos()){
                    String id=Objects.requireNonNull(PhonePhotos.picture(minecraft.player.getInventory().getItem(slot))).toString();
                    rows.add(new PhoneGallery.Entry(id,()->{
                        if(app.equals("attach")){request("photo",contact,"",slot);go("max");}else{picture=id;go("photo");}
                    }));
                }
                scrollPanel=addRenderableWidget(new PhoneGallery(left+16,y,pw-32,top+ph-28-y,theme,listPositions.computeIfAbsent(app,k->new PhoneScrollList.Position()),rows));
            }

            case "photo" -> {}
        }
    }
    private EditBox discField(int x,int y,int w,int max,String value,String hint){
        var field=new PhoneEditBox(font,x+12,y,w-24,20,theme.text(),theme.muted());field.setBordered(false);field.setTextColor(theme.text());field.setMaxLength(max);field.setHint(PhoneTheme.label(hint));field.setValue(value);addRenderableWidget(field);return field;
    }
    private List<Integer> discSlots(){
        var slots=new ArrayList<Integer>();if(minecraft.player!=null)for(int i=0;i<36;i++)if(minecraft.player.getInventory().getItem(i).has(net.minecraft.core.component.DataComponents.JUKEBOX_PLAYABLE))slots.add(i);return slots;
    }
    private void back(){
        if(controlHint){statusUntil=0;controlHint=false;statusGesture=false;}
        if(app.equals("wallpapers")&&wallpaperFromHome){wallpaperFromHome=false;go("home");return;}
        if(app.equals("navigator")&&railwayApp!=null&&railwayApp.back())return;
        if(app.equals("navstation")||app.equals("navroute")){go("navigator");return;}
        if(app.equals("pinsetup")){settingPin=false;pinDraft="";go("security");return;}
        if(gameOpen()||app.equals("doom")||webApp(app)){go("home");return;}
        if(app.equals("round")){go("max");return;}
        if(app.equals("spychat")){spyOpen(spyOwner,"","spychats");return;}
        if(app.equals("spychats")){spyOpen("list","","spyowners");return;}
        if(app.equals("spyowners")){go("max");return;}
        if(app.equals("discwrite")){go("discs");return;}

        if(app.equals("max")&&!contact.isEmpty()){contact="";go("max");}
        else if(app.equals("attach")||app.equals("photo"))go(contact.isEmpty()?"gallery":"max");
        else if(app.equals("groupcreate")||app.equals("groupinfo"))go("max");
        else if(app.equals("accent")||app.equals("wallpapers")||app.equals("style")||app.equals("about")||app.equals("sounds")||app.equals("security"))go("settings");
        else if(app.equals("strapcolor"))go("music");
        else if(app.equals("boomboxskins"))go("boombox");else if(app.equals("elytra")||app.equals("boombox"))go("shop");else go("home");
    }
    private void contactList(int y,int w){} // Rows are clipped, scrolled and hit-tested as one list.
    private void callAudio(){request("callaudio","","",(PhoneClient.callMicrophoneMuted?1:0)|(speakerMuted?2:0));}
    private void scrollList(List<PhoneScrollList.Row> rows,int y,int rowHeight){
        scrollPanel=addRenderableWidget(new PhoneScrollList(left+16,y,pw-32,top+ph-28-y,theme,listPositions.computeIfAbsent(app,k->new PhoneScrollList.Position()),rows,rowHeight));
    }
    private List<Integer> photos(){
        var list=new ArrayList<Integer>();if(minecraft.player==null)return list;
        for(int i=0;i<36;i++)if(PhonePhotos.picture(minecraft.player.getInventory().getItem(i))!=null)list.add(i);return list;
    }
    private List<PhoneData.Message> messages(){
        if(app.equals("spychat"))return List.copyOf(spyMessages);
        var result=new ArrayList<>(history.getOrDefault(contact,List.of()));
        for(var m:PhoneData.dialog(data.messages(),data.self(),contact))if(!result.contains(m))result.add(m);
        result.sort(Comparator.comparingLong(PhoneData.Message::time));return result;
    }
    private void chatControls(int x,int w){
        var group=groups.get(contact);
        if(groupContact()&&(group==null||!group.canPost(data.self())))return;
        int yy=top+ph-61;
        if(comms.recording()){
            button("Отменить запись",x,yy,32,32,()->request("recordcancel","","",0)).glyph("delete",0xff4a3546);
            button("Отправить запись",x+w-32,yy,32,32,()->request("recordstop","","",0)).glyph("send",theme.accent());
        }else{
            button(chatTools?"Закрыть вложения":"Вложения",x,yy,32,32,()->{draft=input.getValue();chatTools=!chatTools;rebuildWidgets();}).glyph(chatTools?"close":"attach",theme.surface());
            input=new PhoneEditBox(font,x+48,yy+9,w-98,20,theme.text(),theme.muted());
            input.setBordered(false);input.setTextColor(theme.text());input.setTextShadow(false);input.setMaxLength(256);
            input.setHint(PhoneTheme.label("Сообщение…"));input.setValue(draft);addRenderableWidget(input);
            button("Отправить",x+w-32,yy,32,32,this::sendMessage).glyph("send",theme.accent());
            if(chatTools){
                button("Фото",x+16,yy-70,36,36,()->{chatTools=false;go("attach");}).glyph("attach",theme.surface());
                button("Кружок",x+w/2-18,yy-70,36,36,()->{draft=input.getValue();chatTools=false;if(PhoneRoundClient.start(contact))go("round");else status(PhoneRoundClient.status);}).glyph("video",theme.surface());
                button("Голосовое",x+w-52,yy-70,36,36,()->{draft=input.getValue();chatTools=false;request("record",contact,"",0);rebuildWidgets();}).glyph("mic",theme.surface());
            }
        }
    }
    private ChatLayout chatLayout(){
        var bubbles=new ArrayList<Bubble>();int yy=8,maxWidth=Math.max(80,pw-58);
        for(var m:messages()){
            boolean mine=m.from().equals(app.equals("spychat")?spyOwner:data.self()),plain=m.mediaKind().equals("text");
            var lines=font.split(PhoneTheme.label(m.body()),maxWidth-20);
            int contentWidth=0;for(var line:lines)contentWidth=Math.max(contentWidth,font.width(line));
            int bw=plain?Math.clamp(contentWidth+20,60,maxWidth):maxWidth;
            if(!mine)bw=Math.max(bw,Math.min(maxWidth,font.width(PhoneTheme.label(m.fromName()))+20));
            int bh=plain?Math.max(1,lines.size())*11+27:m.mediaKind().equals("round")?164:82;
            if(!mine)bh+=12;
            bubbles.add(new Bubble(m,left+16+(mine?pw-32-bw:0),yy,bw,bh));yy+=bh+8;
        }
        return new ChatLayout(bubbles,yy);
    }
    private boolean conversation(){return app.equals("spychat")||(app.equals("max")&&!contact.isEmpty());}
    private boolean contactListOpen(){return app.equals("groupinfo")||app.equals("spyowners")||app.equals("spychats")||app.equals("groupcreate")|| app.equals("contacts")||app.equals("phone")||(app.equals("max")&&contact.isEmpty());}
    private int viewportTop(){return top+(app.equals("groupcreate")?115:watched&&app.equals("max")?101:72);}
    private int viewportBottom(){return top+ph-(conversation()||app.equals("groupinfo")||app.equals("groupcreate")||(spyAllowed&&app.equals("max"))?77:27);}
    private void animateScroll(){
        long now=System.nanoTime();double dt=lastFrame==0?.016:Math.min(.1,(now-lastFrame)/1e9);lastFrame=now;
        double f=1-Math.exp(-18*dt);
        chatScroll+=(chatTarget-chatScroll)*f;contactScroll+=(contactTarget-contactScroll)*f;
    }
    private void scrollbar(GuiGraphicsExtractor g,int contentHeight,boolean chat){
        int a=viewportTop(),height=viewportBottom()-a;scrollLimit=Math.max(0,contentHeight-height);
        if(scrollLimit<=0)return;
        int thumb=Math.max(22,(int)(height*(double)height/contentHeight));
        double position=chat?1-chatScroll/scrollLimit:contactScroll/scrollLimit;
        PhoneButton.rounded(g,left+pw-8,a+(int)((height-thumb)*Math.clamp(position,0,1)),3,thumb,1,(theme.accentText()&0xffffff)|0x88000000);
    }
    private void renderContacts(GuiGraphicsExtractor g,int fg,int muted){
        var contacts=app.equals("spyowners")?spyOwners:app.equals("spychats")?spyChats:app.equals("groupcreate")?data.contacts().stream().filter(c->!c.id().startsWith("support:")&&!c.id().equals(data.self())&&!multiContact(c)).toList():(app.equals("phone")||app.equals("contacts"))?data.contacts().stream().filter(c->!multiContact(c)&&!c.id().startsWith("support:")).toList():data.contacts();
        if(app.equals("max"))contacts=contacts.stream().sorted(Comparator.comparingInt(c->c.id().startsWith("support:")?0:1)).toList();
        int a=viewportTop(),b=viewportBottom(),height=contacts.size()*48;
        scrollLimit=Math.max(0,height-(b-a));contactTarget=Math.clamp(contactTarget,0,scrollLimit);contactScroll=Math.clamp(contactScroll,0,scrollLimit);
        g.enableScissor(left+10,a,left+pw-10,b);
        for(int i=0;i<contacts.size();i++){
            var c=contacts.get(i);int yy=a+i*48-(int)contactScroll;if(yy+46<a||yy>=b)continue;
            int[] palette={0xff5679b8,0xff7d69b7,0xff4e9082,0xffb47758,0xffa76587};
            int avatarIndex=Math.floorMod(c.id().hashCode(),palette.length);
            PhoneIcons.draw(g,"avatar_gradient_"+avatarIndex,left+33,yy+21,36,0xffffffff);
            String symbol=c.id().startsWith("support:")?"avatar_support":c.name().startsWith("Канал · ")?"avatar_channel":multiContact(c)?"avatar_group":"";
            if(!symbol.isEmpty())PhoneIcons.draw(g,symbol.replace("avatar_","avatar_centered_"),left+33,yy+21,36,0xffffffff);
            else {String initial=c.name().isBlank()?"?":new String(Character.toChars(c.name().strip().codePointAt(0))).toUpperCase(Locale.ROOT);PhoneTypography.centered(g,font,initial,left+33,yy+14,14,22,0xffffffff);}
            text(g,font.plainSubstrByWidth(c.name(),pw-84),left+60,yy+9,fg);
            text(g,app.equals("groupcreate")?(selectedMembers.contains(c.id())?"✓ Выбран":"Выбрать"):c.id().startsWith("support:")?(c.name().endsWith("Закрыто")?"Закрыто · Напишите, чтобы открыть":"Открыто · Администрация"):c.name().startsWith("Канал · ")?"Канал":multiContact(c)?"Групповой чат":c.online()?"В сети":"Не в сети",left+60,yy+25,c.online()?0xff63c99a:muted);
            contentHits.add(new Hit(left+14,Math.max(a,yy),pw-30,Math.min(b,yy+46)-Math.max(a,yy),()->{
                if(app.equals("spyowners")){spyOpen(c.id(),"","spychats");return;}
                if(app.equals("spychats")){spyOpen(spyOwner,c.id(),"spychat");return;}
                if(app.equals("groupcreate")){if(!selectedMembers.remove(c.id()))selectedMembers.add(c.id());rebuildWidgets();return;}
                contact=c.id();chatScroll=chatTarget=0;
                if(app.equals("phone"))request("dial",contact,"",0);else go("max");
            }));
        }
        if(contacts.isEmpty())text(g,"Пока нет контактов",left+18,a+12,muted);
        g.disableScissor();scrollbar(g,height,false);
    }
    private void renderChat(GuiGraphicsExtractor g,int fg,int muted){
        var layout=chatLayout();int a=viewportTop(),b=viewportBottom(),height=b-a;
        scrollLimit=Math.max(0,layout.height()-height);chatTarget=Math.clamp(chatTarget,0,scrollLimit);chatScroll=Math.clamp(chatScroll,0,scrollLimit);
        int origin=b-layout.height()+(int)chatScroll;
        if(layout.height()<height)origin=a;
        g.enableScissor(left+10,a,left+pw-10,b);
        for(var bubble:layout.bubbles()){
            var m=bubble.message();boolean mine=m.from().equals(app.equals("spychat")?spyOwner:data.self());int xx=bubble.x(),yy=origin+bubble.y(),bw=bubble.width(),bh=bubble.height();
            if(yy+bh<a||yy>=b)continue;
            PhoneButton.rounded(g,xx,yy,bw,bh,12,mine?theme.selected():theme.card());
            int contentY=yy+9;
            if(!mine){text(g,font.plainSubstrByWidth(m.fromName(),bw-20),xx+10,contentY,theme.accentText());contentY+=12;}
            if(m.mediaKind().equals("text")){
                for(var line:font.split(PhoneTheme.label(m.body()),bw-20)){PhoneTypography.draw(g,font,line,xx+10,contentY,fg);contentY+=11;}
            }else if(m.mediaKind().equals("voice")){
                PhoneIcons.draw(g,voiceRef.equals(m.ref())&&System.currentTimeMillis()<voiceUntil?"stop":"play",xx+23,contentY+17,0xffffffff);
                for(int k=0;k<18;k++){int hh=3+(int)(Math.abs(Math.sin(k*1.73))*18);PhoneButton.rounded(g,xx+44+k*6,contentY+18-hh/2,2,hh,1,theme.accentText());}
                text(g,"Голосовое · "+m.duration()+" с",xx+10,contentY+42,muted);
            }else if(m.mediaKind().equals("round")){
                PhoneButton.rounded(g,xx+(bw-120)/2,contentY,120,120,60,theme.selected());
                PhoneIcons.draw(g,"play",xx+bw/2,contentY+60,40,0xffffffff);
                text(g,"Кружок · "+m.duration()+" с",xx+10,contentY+126,muted);
            }else{
                PhoneIcons.draw(g,"photo",xx+25,contentY+18,theme.accentText());
                text(g,"Фотография",xx+48,contentY+11,fg);text(g,"Нажмите, чтобы открыть",xx+10,contentY+42,muted);
            }
            String time=Instant.ofEpochMilli(m.time()).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("HH:mm"));
            text(g,time,xx+bw-10-font.width(PhoneTheme.label(time)),yy+bh-13,muted);
            if(!app.equals("spychat")&&!m.mediaKind().equals("text"))contentHits.add(new Hit(xx,Math.max(a,yy),bw,Math.min(b,yy+bh)-Math.max(a,yy),()->{
                if(m.mediaKind().equals("voice")){
                    if(voiceRef.equals(m.ref())&&System.currentTimeMillis()<voiceUntil){request("stopvoice","","",0);voiceUntil=0;}
                    else{voiceRef=m.ref();voiceSeconds=m.duration();voiceUntil=Long.MAX_VALUE;request("playvoice","",m.ref(),0);}
                }
                else if(m.mediaKind().equals("round")){PhoneRoundClient.open(m.ref());go("round");}
                else{picture=m.ref();go("photo");}
            }));
        }
        if(layout.bubbles().isEmpty())text(g,"Начните переписку",left+25,a+20,muted);
        g.disableScissor();scrollbar(g,layout.height(),true);
        if(app.equals("spychat")){text(g,"Только чтение",left+18,top+ph-47,muted);return;}
        var group=groups.get(contact);if(groupContact()&&(group==null||!group.canPost(data.self()))){text(g,"Публикуют только администраторы",left+18,top+ph-47,muted);return;}
        int x=left+16,w=pw-32,yy=top+ph-61;
        if(comms.recording()){
            PhoneButton.rounded(g,x+38,yy,w-76,32,theme.card());
            text(g,"● "+comms.seconds()+" / 30 с",x+53,yy+11,0xffff7289);
        }else {
            PhoneButton.rounded(g,x+40,yy,w-80,32,16,theme.card());
            if(chatTools){PhoneButton.rounded(g,x,yy-80,w,74,18,theme.card());
                text(g,"Фото",x+21,yy-25,fg);text(g,"Кружок",x+w/2-18,yy-25,fg);text(g,"Голосовое",x+w-60,yy-25,fg);}
        }
    }
    private boolean pickColor(double x,double y){
        double dx=x-(left+pw/2.0),dy=y-(top+77+119);double r=Math.hypot(dx,dy);
        if(r>68)return false;
        int color=java.awt.Color.HSBtoRGB((float)((Math.atan2(dy,dx)/(2*Math.PI)+1)%1),(float)Math.min(1,r/64),1)&0xffffff;
        if(selectedColor()!=color){red.setValue(""+(color>>16&255));green.setValue(""+(color>>8&255));blue.setValue(""+(color&255));}return true;
    }
    private EditBox rgb(int x,int y,int value,String label){
        var field=new PhoneEditBox(font,x+8,y,(pw-32)/3-16,20,theme.text(),theme.muted());field.setBordered(false);field.setTextColor(theme.text());field.setMaxLength(3);field.setValue(""+value);addRenderableWidget(field);return field;
    }
    private int selectedColor(){try{int r=Integer.parseInt(red.getValue()),g=Integer.parseInt(green.getValue()),b=Integer.parseInt(blue.getValue());return r<0||g<0||b<0||r>255||g>255||b>255?-1:(r<<16)|(g<<8)|b;}catch(Exception e){return -1;}}
    private void sendMessage(){if(input==null||input.getValue().isBlank())return;request("message",contact,input.getValue(),0);input.setValue("");draft="";chatScroll=chatTarget=0;}
    static int logicalKey(int code){
        if(code>=InputConstants.KEY_1&&code<=InputConstants.KEY_9)return 49+code-InputConstants.KEY_1;
        if(code==InputConstants.KEY_0)return 48;
        if(code>=InputConstants.KEY_NUMPAD1&&code<=InputConstants.KEY_NUMPAD9)return 321+code-InputConstants.KEY_NUMPAD1;
        return switch(code){case InputConstants.KEY_NUMPAD0->320;case InputConstants.KEY_ESCAPE->256;case InputConstants.KEY_RETURN->257;case InputConstants.KEY_NUMPADENTER->335;case InputConstants.KEY_BACKSPACE->259;case InputConstants.KEY_LEFT->263;case InputConstants.KEY_RIGHT->262;case InputConstants.KEY_UP->265;case InputConstants.KEY_DOWN->264;case InputConstants.KEY_SPACE->32;case InputConstants.KEY_A->65;case InputConstants.KEY_D->68;case InputConstants.KEY_W->87;case InputConstants.KEY_S->83;case InputConstants.KEY_P->80;default->-1;};
    }
    private static int webMods(int mods){return ((mods&InputConstants.MOD_CONTROL)!=0?128:0)|((mods&InputConstants.MOD_SHIFT)!=0?64:0)|((mods&InputConstants.MOD_ALT)!=0?512:0);}
    private static int webKey(int key){if(key>=InputConstants.KEY_NUMPAD1&&key<=InputConstants.KEY_NUMPAD9)return 49+key-InputConstants.KEY_NUMPAD1;if(key==InputConstants.KEY_NUMPAD0)return 48;if(key>=4&&key<=29)return 65+key-4;if(key>=30&&key<=38)return 49+key-30;if(key==39)return 48;return switch(key){case InputConstants.KEY_RETURN,InputConstants.KEY_NUMPADENTER->10;case InputConstants.KEY_BACKSPACE->8;case InputConstants.KEY_TAB->9;case InputConstants.KEY_LEFT->37;case InputConstants.KEY_UP->38;case InputConstants.KEY_RIGHT->39;case InputConstants.KEY_DOWN->40;case InputConstants.KEY_DELETE->127;case InputConstants.KEY_HOME->36;case InputConstants.KEY_END->35;case InputConstants.KEY_SPACE->32;default->0;};}
    @Override public boolean charTyped(net.minecraft.client.input.CharacterEvent event){if(theme.bricked)return true;if(webOpen()&&webFocus&&(browserAddress==null||!browserAddress.isFocused())){browser.text(new String(Character.toChars(event.codepoint())));return true;}return super.charTyped(event);}
    @Override public boolean keyPressed(KeyEvent event){
        int key=logicalKey(event.key());
        if(closingAt>0)return true;
        if(theme.bricked){if(key==256)onClose();return true;}
        if(app.equals("doom")&&doom!=null&&(event.key()==InputConstants.KEY_GRAVE||event.keycode()==53)&&(event.modifiers()&InputConstants.MOD_ALT)!=0){doomCapture(!doomMouse);return true;}
        if(app.equals("doom")&&doom!=null&&!lockVisible()&&comms.phase().equals("idle")){doom.key(PhoneDoom.scan(event.key()),true);return true;}
        if(key==256&&homeMenu){homeMenu=false;return true;}
        if(key==256){onClose();return true;}
        if(theme.bricked)return true;
        if(webOpen()){if(browserAddress!=null&&browserAddress.isFocused()){if(key==257||key==335){browserNavigate();return true;}}else if(webFocus){if(event.key()==InputConstants.KEY_V&&(event.modifiers()&InputConstants.MOD_CONTROL)!=0){browser.text(minecraft.keyboardHandler.getClipboard());return true;}browser.key(webKey(event.key()),webMods(event.modifiers()),true);return true;}}
        if(lockVisible()||app.equals("pinsetup")){
            if(lockMode.equals("pin")||app.equals("pinsetup")){
                if(key>=48&&key<=57){pinDigit(""+(key-48));return true;}
                if(key>=320&&key<=329){pinDigit(""+(key-320));return true;}
                if(key==259){pinDigit("⌫");return true;}
            }
            if(lockVisible()&&lockMode.equals("lock")&&(key==265||key==257||key==32)){if(theme.pinHash==null||theme.pinHash.isEmpty())unlock();else{lockMode="pin";rebuildWidgets();}return true;}
            return true;
        }
        if(!theme.bricked&&app.equals("home")&&comms.phase().equals("idle")&&(key==263||key==262)){turnHome(key==262?1:-1);return true;}
        if(gameOpen()&&comms.phase().equals("idle")){game.key(key);return true;}
        if((key==257||key==335)&&input!=null&&input.isFocused()){sendMessage();return true;}return super.keyPressed(event);
    }
    @Override public boolean keyReleased(KeyEvent event){if(theme.bricked)return true;if(gameOpen()&&game.kind==PhoneGame.Kind.DINO){if(event.key()==32||event.key()==265||event.key()==87)game.dino.releaseJump();if(event.key()==264||event.key()==83)game.dino.duck(false);}if(webOpen()&&webFocus){browser.key(webKey(event.key()),webMods(event.modifiers()),false);return true;}if(app.equals("doom")&&doom!=null){doom.key(PhoneDoom.scan(event.key()),false);return true;}return super.keyReleased(event);}
    @Override public void onClose(){webTextFocus(false);if(browser!=null){browser.detach();browser=null;}if(closingAt==0){if(doomMouse)doomCapture(false);if(doom!=null){doom.close();doom=null;}closingAt=System.currentTimeMillis();facePreview.close();}}

    @Override public void tick(){
        syncWebTextFocus();
        PhoneRoundClient.tick();
        if(vpnConnecting&&vpnRolled&&ticks-vpnStartedTick>360){vpnConnecting=false;status("VPN не ответил. Попробуйте позже");rebuildWidgets();}
        if(vpnConnecting&&!vpnRolled&&ticks-vpnStartedTick>=120){vpnRolled=true;request("vpnconnect","","",0);}
        if(railwayApp!=null&&app.equals("navigator"))railwayApp.tick();
        long now=System.currentTimeMillis();
        if(spinPending&&now-spinRequested>8000){spinPending=false;status("Нет ответа на ставку. Баланс обновляется сервером");request("sync","","",0);}
        if(app.equals("durak")&&now-cardsPoll>5000)cardsAction("list","",0);
        if(app.equals("telegram")&&!telegramNotice&&now-appAt>=1400){telegramNotice=true;status("Telegram: подключение заблокировано");rebuildWidgets();}
        if(!spinResult.isEmpty()&&now-spinStart>=2400){status(spinResult);spinResult="";}
        if(navLoading&&now-navRequested>15000){navLoading=false;navigation=new PhoneNavigator.Data(navSerial,0,0,List.of(),List.of(),"Нет ответа от сервера. Обновите мод на сервере и попробуйте снова");if(app.startsWith("nav"))rebuildWidgets();}
        if(appClosingAt>0&&now-appClosingAt>=260){String next=pendingApp;appClosingAt=0;pendingApp="";goNow(next);}
        if(closingAt>0&&now-closingAt>230){minecraft.gui.setScreen(null);return;}
        if(closingAt==0&&lockVisible()&&lockMode.equals("lock")&&!theme.pinHash.isEmpty()&&theme.faceId&&theme.biometricOwner()&&!autoFaceAttempted&&now-openedAt>650){autoFaceAttempted=true;biometric("face");}
        if(lockVisible()&&lockMode.equals("finger")&&now-biometricAt>280)unlock();
        if(lockVisible()&&lockMode.equals("face")){
            if(facePreview.hasFrame&&now-biometricAt>2800)unlock();
            else if(now-biometricAt>7000||!facePreview.error.isEmpty()){facePreview.close();lockMode="lock";lockHint=facePreview.error.isEmpty()?"Нет кадров. Проверьте камеру в Webcam":facePreview.error;rebuildWidgets();}
        }
        if(homeGesture&&!minecraft.getWindow().isFocused()){homeGesture=false;pressedHome=draggedHome="";pageFrom=0;rebuildWidgets();}
        if(!homeGesture&&pageAt>0&&now-pageAt>=300){pageFrom=0;previousHome=-1;}
        if(homeGesture&&draggedHome.isEmpty()&&!pressedHome.isEmpty()&&System.currentTimeMillis()-homeDownAt>=280&&Math.hypot(homePointerX-homeDownX,homePointerY-homeDownY)<10){draggedHome=pressedHome;rebuildWidgets();}
        if(app.equals("home")&&!draggedHome.isEmpty()&&homePointerY>=top+74&&System.currentTimeMillis()-homeEdgeAt>650){
            if(homePointerX<left+18&&homePage>0)turnHome(-1);
            else if(homePointerX>left+pw-18)turnHome(1);
        }
        if(!installing.isEmpty()&&++installTicks>=40){theme.installed.add(installing);theme.save();installing="";if(app.equals("market")||app.equals("home"))rebuildWidgets();}
        if(doomMouse&&(!minecraft.getWindow().isFocused()||!comms.phase().equals("idle")))doomCapture(false);
        if(doom!=null&&!comms.phase().equals("idle"))doom.releaseKeys();
        if(webOpen()&&browser.takeHomeChanged())rebuildWidgets();
        if(webOpen()&&browserAddress!=null&&!browserAddress.isFocused()&&!browserAddress.getValue().equals(browser.url())){browserAddress.setValue(browser.url());browserAddress.moveCursorToStart(false);}
        if(gameOpen()&&comms.phase().equals("idle")){if(game.kind==PhoneGame.Kind.DINO&&!minecraft.getWindow().isFocused()){game.dino.releaseJump();game.dino.duck(false);game.paused=true;}game.tick();if(gameDialogState!=(game.over?2:game.paused?1:0)){blockDragging=false;rebuildWidgets();}String id=app.equals("game_dino")?"dino_obstacles":app.substring(5);if(game.score>theme.records.getOrDefault(id,0)){theme.records.put(id,game.score);theme.save();}}
        if(app.equals("round")&&!PhoneRoundClient.phase.equals(roundPhase)){roundPhase=PhoneRoundClient.phase;rebuildWidgets();}
        if(app.equals("round")&&PhoneRoundClient.phase.equals("sent")){go("max");}
        if(PhoneRoundClient.recording&&!comms.phase().equals("idle")){PhoneRoundClient.finish();}

        if(minecraft.player==null||!minecraft.player.isAlive()||!(minecraft.player.getMainHandItem().getItem() instanceof PhoneItem||minecraft.player.getOffhandItem().getItem() instanceof PhoneItem)){onClose();return;}
        if(PhoneItem.charge(minecraft.player.getMainHandItem())<5&&PhoneItem.charge(minecraft.player.getOffhandItem())<5){onClose();return;}
        if(historyLoading&&System.currentTimeMillis()-historyRequest>5000)historyLoading=false;
        if(app.equals("max")&&conversation()&&chatTarget>=scrollLimit-8&&historyMore.getOrDefault(contact,true))older();
        if((app.equals("spyowners")||app.equals("spychats"))&&spyLoading&&System.currentTimeMillis()-spyRequestAt>1500)spyRefresh();
        if(app.equals("spychat")){
            if(spyLoading&&System.currentTimeMillis()-spyRequestAt>5000)spyLoading=false;
            if(!spyLoading&&spyMore&&chatTarget>0&&chatTarget>=scrollLimit-8){spyLoading=true;spyRequestAt=System.currentTimeMillis();request("spyolder","",PhoneData.cursor(spyMessages.getFirst()),0);}
            else if(ticks%40==20)spyRefresh();
        }
        if(++ticks%40==0)request("sync","","",0);
    }
    private void text(GuiGraphicsExtractor g,String s,int x,int y,int color){PhoneTypography.draw(g,font,PhoneTheme.label(s),x,y,color);}
    private void center(GuiGraphicsExtractor g,String s,int y,int color){var label=PhoneTheme.label(s);PhoneTypography.draw(g,font,label,left+(pw-font.width(label))/2,y,color);}
    private void large(GuiGraphicsExtractor g,String s,int x,int y,float scale,int color){g.pose().pushMatrix();g.pose().translate(x,y);g.pose().scale(scale,scale);text(g,s,0,0,color);g.pose().popMatrix();}
    private String name(){return data.contacts().stream().filter(c->c.id().equals(contact)).map(PhoneData.Contact::name).findFirst().orElse("Диалог");}
    private void wallpaper(GuiGraphicsExtractor g){
        PhoneWallpapers.draw(g,theme,left,top,pw,ph);

    }
    @Override public void extractBackground(GuiGraphicsExtractor g,int mx,int my,float partial){}
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float partial){
        g.fill(0,0,width,height,0x77000000);
        g.pose().pushMatrix();g.pose().translate(width/2f,height/2f);g.pose().scale(phoneScale(),phoneScale());g.pose().rotate(contentAngle());g.pose().translate(-left-pw/2f,-top-ph/2f);
        float enter=opening(),exit=closingAt==0?0:PhoneLock.ease((System.currentTimeMillis()-closingAt)/230.0);
        float shellScale=1-.075f*(1-enter);
        g.pose().translate(left+pw/2f,top+ph/2f+(1-enter)*52+exit*(ph+top+30));
        g.pose().scale(shellScale,shellScale);g.pose().translate(-left-pw/2f,-top-ph/2f);
        if(System.currentTimeMillis()<PhoneAlertAudio.vibrationUntil)g.pose().translate((float)Math.sin(System.currentTimeMillis()/22.0)*0.7f,0);

        if(minecraft.player!=null){var phone=minecraft.player.getMainHandItem();if(!(phone.getItem() instanceof PhoneItem))phone=minecraft.player.getOffhandItem();var cover=PhoneItem.phoneCase(phone);if(cover.getItem() instanceof com.createfly.vaporworks.PhoneCaseItem c)PhoneButton.rounded(g,left-9,top-9,pw+18,ph+18,32,0xff000000|c.color());}
        PhoneButton.rounded(g,left,top,pw,ph,PhoneStyle.screenRadius(theme.device),theme.bg());
        if(theme.bricked){PhoneBootScreen.draw(g,font,theme,left,top,pw,ph,bootAt);shell(g);g.pose().popMatrix();return;}
        boolean home=app.equals("home")&&comms.phase().equals("idle"),lock=lockVisible();
        if(home||lock)wallpaper(g);
        if(lock)PhoneButton.rounded(g,left,top,pw,ph,PhoneStyle.screenRadius(theme.device),0x22060b20);
        int fg=home&&PhoneStyle.pixel(theme.device)?PhoneWallpapers.foreground(theme):home||lock?0xffffffff:theme.text(),muted=theme.muted();contentHits.clear();animateScroll();
        PhoneStyle.clock(g,font,theme.device,LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm")),left+17,top+12,1f,fg);
        PhoneIcons.battery(g,left+pw-49,top+10,Math.clamp(100*data.phoneEnergy()/PhoneItem.CAPACITY,0,100),fg);
        g.pose().pushMatrix();g.pose().translate(left+pw/2f,top+ph/2f);if(landscape)g.pose().rotate((float)Math.PI/2);
        if(isIPhone(theme.device))PhoneButton.rounded(g,-19,-211,38,12,6,0xff040509);
        else{
            PhoneButton.rounded(g,-5,-210,10,10,5,0xff08101c);
            PhoneButton.rounded(g,-3,-208,6,6,3,0xff15243a);
            PhoneButton.rounded(g,-2,-207,4,4,2,0xff07101a);
        }
        g.pose().popMatrix();
        if(comms.transfer()!=null&&!comms.transfer().isEmpty()){
            PhoneButton.rounded(g,left+12,top+ph-45,pw-24,24,8,theme.surface());
            PhoneTypography.centered(g,font,comms.transfer()+" · "+(comms.signal()==0?"нет сети":comms.progress()+"%"),left+pw/2,top+ph-39,10,pw-32,fg);
            int barX=left+20,barY=top+ph-24;g.fill(barX,barY,barX+(pw-40)*comms.progress()/100,barY+2,theme.accent());
        }
        if(watched)PhoneIcons.draw(g,"eye",left+pw/2-19,top+15,14,0xffff4d5f);
        PhoneButton.rounded(g,left+pw/2-23,top+ph-9,46,3,home||lock?0xddffffff:theme.muted());
        if(lock){lockRender(g);super.extractRenderState(g,(int)(localX(mx,my)),(int)(localY(mx,my)),partial);signalIndicator(g,fg);shell(g);g.pose().popMatrix();return;}
        g.enableScissor(left+4,top+(webOpen()?24:30),left+pw-4,top+ph-16);
        g.pose().pushMatrix();
        float reveal=PhoneLock.ease((System.currentTimeMillis()-appAt)/240.0);
        g.pose().translate(0,appClosingAt>0?(float)Math.pow(Math.clamp((System.currentTimeMillis()-appClosingAt)/260.0,0,1),2)*ph:(1-reveal)*24);
        int x=left+16,y=top+77,w=pw-32;
        String title=switch(app){case "solitaire"->"Косынка";case "durak"->"Дурак";case "navigator"->railwayApp==null?"Навигатор":railwayApp.title();case "navstation"->"Станции";case "navroute"->"Маршрут";case "music"->"Музыка";case "browser"->appTitle("browser");case "neftgames"->"NeftGames";case "youtube"->"YouTube";case "tiktok"->"TikTok";case "doom"->"DOOM";case "market"->marketName();case "loot"->"Лутбокс";case "game_blockblast"->"Block Blast";case "game_tetris"->"Тетрис";case "game_snake"->"Змейка";case "game_mines"->"Сапёр";case "game_2048"->"2048";case "game_sudoku"->"Судоку";case "game_dino"->"Динозаврик";case "round"->"Видеосообщение";case "home"->"";case "telegram"->"Telegram";case "vpn"->"Free VPN";case "spyowners"->"Просмотр переписок";case "spychats"->"Чаты пользователя";case "spychat"->"Просмотр чата";case "discs","discwrite"->"Запись дисков";case "shop"->"Долберис";case "boombox"->"Бумбокс";case "boomboxskins"->"Оформления";case "elytra"->"Элитры";case "max"->contact.isEmpty()?"Макс":contact.startsWith("support:")?"Поддержка":name();case "phone"->"Телефон";case "contacts"->"Контакты";case "security"->"Экран блокировки";case "pinsetup"->"Новый PIN";case "strapcolor"->"Цвет ремня";case "accent"->"Цвет интерфейса";case "settings"->"Настройки";case "appearance"->"Главный экран";case "widgets"->"Виджеты";case "sounds"->"Звуки и вибрация";case "wallpapers"->"Обои";case "groupcreate"->creatingChannel?"Новый канал":"Новая группа";case "groupinfo"->"Участники";case "style"->"Цвет корпуса";case "gallery","attach","photo"->"Галерея";case "about"->"Об устройстве";default->"Казино";};
        if(app.equals("max")&&contact.startsWith("support:"))text(g,font.plainSubstrByWidth(name().replace("Поддержка · ",""),pw-35),left+18,top+63,muted);
        if(app.equals("settings")){if(PhoneStyle.ios(theme.device))center(g,title,top+45,fg);else large(g,title,left+39,top+(PhoneStyle.pixel(theme.device)?49:PhoneStyle.settingsY(theme.device)-42),PhoneStyle.pixel(theme.device)?1.8f:2f,fg);}
        else if(!home&&!webApp(app))large(g,title,left+39,top+44,Math.min(landscape&&app.equals("doom")?1f:1.15f,(pw-55f)/Math.max(1,font.width(PhoneTheme.label(title)))),fg);
        if(!comms.phase().equals("idle")){
            PhoneButton.rounded(g,left+pw/2-36,top+ph/3-89,72,72,36,theme.accent());
            large(g,comms.name().isEmpty()?"?":comms.name().substring(0,1).toUpperCase(Locale.ROOT),left+pw/2-9,top+ph/3-69,2.4f,0xffffffff);
            center(g,comms.name(),top+ph/3,fg);
            center(g,switch(comms.phase()){case "incoming"->"Входящий вызов";case "active"->"Разговор · Simple Voice Chat";default->"Вызов…";},top+ph/3+26,muted);
            if(comms.phase().equals("incoming")){
                text(g,"Принять",left+pw/2-63,top+ph-45,fg);text(g,"Отклонить",left+pw/2+21,top+ph-45,fg);
            }else if(comms.phase().equals("active")){
                text(g,PhoneClient.callMicrophoneMuted?"Микрофон выкл.":"Микрофон",left+17,top+ph-109,fg);
                text(g,speakerMuted?"Звук выкл.":"Звук",left+pw-81,top+ph-109,fg);
            }


        }else switch(app){
            case "telegram" -> {
                PhoneButton.rounded(g,left+pw/2-30,y+30,60,60,18,0xff299ed8);PhoneIcons.draw(g,"telegram",left+pw/2,y+60,40,0xffffffff);
                center(g,telegramNotice?"Заблокировано РКН":"Подключение…",y+119,fg);
                if(telegramNotice){center(g,"Подключение недоступно",y+143,muted);center(g,"Может, поможет VPN?",y+175,muted);}
            }
            case "vpn" -> {
                PhoneButton.rounded(g,left+pw/2-30,y+12,60,60,18,0xff36ae98);PhoneIcons.draw(g,"vpn",left+pw/2,y+42,38,0xffffffff);
                center(g,vpnConnecting?"Подключение"+".".repeat(ticks/10%4):"Бесплатный VPN",y+96,fg);
                center(g,vpnConnecting?"Ищем свободный сервер…":"Безлимитно. Почти.",y+119,muted);
                if(vpnConnecting){
                    boolean max=vpnMaxBanner();int by=y+140;
                    int banner=max?0xff315bdd:0xff7838bd;
                    PhoneButton.rounded(g,x,by,w,132,16,banner);
                    text(g,"РЕКЛАМА · "+(max?"1 / 2":"2 / 2"),x+12,by+10,0xffe3ddff);
                    PhoneButton.rounded(g,x+w/2-25,by+27,50,50,15,max?0xff5578ec:0xffa26be6);
                    PhoneIcons.draw(g,max?"max":"casino",x+w/2,by+52,36,0xffffffff);
                    center(g,max?"МАКС":"КАЗИНО В ТЕЛЕФОНЕ",by+85,0xffffffff);
                    center(g,max?"Общайся. Звони. Будь рядом.":"Крути барабаны. Лови удачу!",by+101,0xffeee8ff);
                    center(g,max?"Открыть Макс  →":"Играть  →",by+117,0xffffffff);
                }
            }
            case "solitaire","durak" -> cardsRender(g);
            case "navigator","navstation","navroute" -> {if(app.equals("navigator")&&railwayApp!=null)railwayApp.render(g);else navigationRender(g,fg,muted);}
            case "spyowners","spychats" -> renderContacts(g,fg,muted);
            case "spychat" -> renderChat(g,fg,muted);
            case "round" -> {
                int size=Math.min(w,ph-260);PhoneRoundView.draw(g,left+(pw-size)/2,y+8,size);
                center(g,PhoneRoundClient.recording?"● "+PhoneRoundClient.elapsed()/1000+" / 30 с":PhoneRoundClient.media==null?"":PhoneRoundClient.media.duration()/1000+" с",y+size+20,PhoneRoundClient.recording?0xffff7289:fg);
                int lineY=top+ph-38;for(var line:font.split(PhoneTheme.label(PhoneRoundClient.status),w)){PhoneTypography.draw(g,font,line,x,lineY,muted);lineY+=11;}
            }
            case "wallpapers" -> {
                center(g,theme.customWallpaper.isEmpty()?(theme.wallpaper+1)+" / "+PhoneWallpapers.COUNT:"Свои обои",y+9,fg);
                PhoneWallpapers.draw(g,theme,left+pw/2-31,y+35,62,115);
                text(g,"Или перетащите PNG / JPG",x,y+191,muted);
                PhoneButton.rounded(g,x,y+211,w,32,theme.card());
            }
            case "groupcreate" -> {PhoneButton.rounded(g,x,y-4,w,29,theme.card());renderContacts(g,fg,muted);}
            case "groupinfo" -> {
                var group=groups.get(contact);if(group!=null){
                    int a=viewportTop(),b=viewportBottom(),height=group.members().size()*44;
                    scrollLimit=Math.max(0,height-(b-a));contactTarget=Math.clamp(contactTarget,0,scrollLimit);contactScroll=Math.clamp(contactScroll,0,scrollLimit);
                    g.enableScissor(x,a,x+w,b);
                    for(int i=0;i<group.members().size();i++){
                        String id=group.members().get(i);int yy=a+i*44-(int)contactScroll;if(yy+44<a||yy>=b)continue;
                        String member=id.equals(data.self())?"Вы":data.contacts().stream().filter(c->c.id().equals(id)).map(PhoneData.Contact::name).findFirst().orElse("Участник");
                        text(g,font.plainSubstrByWidth(member,w),x,yy+4,fg);
                        String role=id.equals(group.owner())?"Владелец":group.admins().contains(id)?"Администратор":group.channel()?"Подписчик":"Участник";
                        boolean editable=group.channel()&&group.owner().equals(data.self())&&!id.equals(data.self());
                        text(g,role,x,yy+20,muted);
                        if(editable){boolean admin=group.admins().contains(id);text(g,admin?"Снять":"Назначить",x+w-78,yy+20,theme.accentText());
                            contentHits.add(new Hit(x,Math.max(a,yy),w,Math.min(b,yy+44)-Math.max(a,yy),()->request("channeladmin",contact,id,admin?0:1)));}
                    }
                    g.disableScissor();scrollbar(g,height,false);
                }
            }
            case "discs" -> {text(g,"Выберите пластинку",x,y,muted);if(discSlots().isEmpty())text(g,"Нет пластинок в инвентаре",x,y+35,fg);}
            case "discwrite" -> {
                text(g,"Название записи",x,y+32,muted);PhoneButton.rounded(g,x,y+48,w,30,theme.card());
                if(discFileMode){
                    text(g,"MP3 / OGG · до 20 МБ",x,y+87,muted);
                    if(discFile!=null)text(g,font.plainSubstrByWidth(discFile.getFileName().toString(),w),x,y+143,fg);
                    else text(g,"Можно перетащить файл в окно",x,y+143,muted);
                }
                text(g,"Для текста: Исполнитель - Название",x,y+164,muted);
                text(g,"Цена: "+data.discPrice()+" модсов",x,y+185,fg);
                text(g,"Баланс: "+(data.buyerBalance()<0?"недоступен":String.format(Locale.ROOT,"%.2f",data.buyerBalance())),x,y+205,muted);
                String check=PhoneDiscUpload.status.isBlank()?(discName!=null&&discName.getValue().equals(discLyricsName)&&!discLyricsName.isBlank()?discLyricsCheck():"Подойдут минус -, тире – и —"):PhoneDiscUpload.status;
                var lines=font.split(PhoneTheme.label(check),w);for(int n=0;n<Math.min(2,lines.size());n++)PhoneTypography.draw(g,font,lines.get(n),x,y+258+n*13,fg);
            }
            case "home" -> {
                PhoneStyle.homeChrome(g,font,theme,left,top,pw,ph);
                float ws=pageShift();int neighbor=homeGesture?(ws<0?homePage+1:homePage-1):previousHome;
                g.enableScissor(left+4,top+32,left+pw-4,top+PhoneStyle.dockY(theme.device,ph)-24);
                renderWidgetPage(g,homePage,ws);
                if(Math.abs(ws)>.1f&&neighbor>=0&&neighbor<theme.homePages)renderWidgetPage(g,neighbor,ws+(ws<0?pw:-pw));
                g.disableScissor();
                int pages=theme.homePages,visible=Math.min(7,pages),first=Math.max(0,Math.min(homePage-3,pages-visible));
                for(int i=0;i<visible;i++){boolean current=first+i==homePage;PhoneButton.circle(g,left+pw/2-visible*5+i*10,top+PhoneStyle.dotsY(theme.device,ph),current?5:4,current?0xffffffff:0x70ffffff);}
            }
            case "security" -> {
                PhoneButton.rounded(g,x,y,w,42,16,theme.card());
                PhoneButton.rounded(g,x,y+54,w,88,16,theme.card());
                if(!theme.pinHash.isEmpty())PhoneButton.rounded(g,x,y+154,w,36,14,theme.card());
            }
            case "pinsetup" -> {
                center(g,"Придумайте PIN из 4 цифр",top+102,fg);
                for(int i=0;i<4;i++)PhoneButton.rounded(g,left+pw/2-28+i*17,top+151,7,7,4,i<pinDraft.length()?theme.accentText():theme.card());
            }
            case "market" -> text(g,"Приложения для вашего телефона",x,y-3,muted);
            case "shop" -> {
                PhoneButton.rounded(g,x,y+56,w,108,18,theme.card());
                text(g,"Лутбокс · Телефоны",x+12,y+70,fg);text(g,"4 модели · шанс каждой 25%",x+12,y+91,muted);
                PhoneButton.rounded(g,x,y+177,w,108,18,theme.card());
                text(g,"Лутбокс · Чехлы",x+12,y+191,fg);text(g,"Легендарный чехол · шанс 1%",x+12,y+212,muted);

            }
            case "loot" -> {
                long elapsed=System.currentTimeMillis()-lootAt;boolean ready=elapsed>=3500;
                var reward=net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.fromNamespaceAndPath("vaporworks",lootReward));
                var pool=lootReward.startsWith("phone_case_")?PhoneLootboxes.cases():PhoneLootboxes.phones();
                double progress=Math.clamp(elapsed/3500.0,0,1),travel=(pool.size()*4+Math.max(0,pool.indexOf(reward)))*(1-Math.pow(1-progress,3));
                g.enableScissor(x,y+82,x+w,y+194);
                for(int i=-2;i<=2;i++){if(ready&&i!=0)continue;int xx=left+pw/2-38+i*86-(ready?0:(int)((travel%1)*86));
                    var item=ready?reward:pool.get(Math.floorMod((int)travel+i,pool.size()));
                    PhoneButton.rounded(g,xx,y+90,76,96,16,item==com.createfly.vaporworks.Vaporworks.CASE_LEGENDARY?0xff75551c:theme.card());g.pose().pushMatrix();g.pose().translate(xx+14,y+106);g.pose().scale(3,3);var tile=new net.minecraft.world.item.ItemStack(item);if(item instanceof com.createfly.vaporworks.PhoneCaseItem&&!lootModel.isEmpty())tile.set(net.minecraft.core.component.DataComponents.CUSTOM_MODEL_DATA,new net.minecraft.world.item.component.CustomModelData(java.util.List.of(),java.util.List.of(),java.util.List.of(lootModel),java.util.List.of()));g.item(tile,0,0);g.pose().popMatrix();
                }
                g.disableScissor();PhoneButton.rounded(g,left+pw/2-1,y+82,2,112,1,theme.accentText());
                boolean legendary=reward==com.createfly.vaporworks.Vaporworks.CASE_LEGENDARY;
                center(g,ready?(legendary?"ЛЕГЕНДАРНЫЙ!":"Ваша награда"):"Открываем…",y+43,ready&&legendary?0xffffd24a:fg);
                if(ready){int yy=y+206;var preview=new net.minecraft.world.item.ItemStack(reward);if(!lootModel.isEmpty())net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA,preview,t->t.putString("case_model",lootModel));for(var line:font.split(preview.getHoverName(),w-12)){PhoneTypography.draw(g,font,line,x+6,yy,fg);yy+=14;}center(g,"Награда поступает в инвентарь",y+258,muted);}
            }
            case "browser","neftgames","youtube","tiktok" -> {
                if(app.equals("browser"))PhoneButton.rounded(g,left+42,top+34,pw-84,26,13,theme.surface());
                else PhoneTypography.centered(g,font,appTitle(app),left+pw/2,top+42,10,pw-96,theme.text());
                if(browser!=null&&!browser.homePage())browser.draw(g,left+webLeft(),top+webTop(),webWidth(),webHeight());
                else{PhoneTypography.centered(g,font,"Vapor",left+pw/2,top+100,24,pw-32,theme.text());center(g,"Поиск и любимые сайты",top+130,theme.muted());}
                if(webMenu){
                    PhoneButton.rounded(g,left+pw-166,top+66,150,116,12,theme.surface());
                    text(g,"Обновить",left+pw-154,top+78,theme.text());text(g,"Копировать ссылку",left+pw-154,top+105,theme.text());text(g,"Главная",left+pw-154,top+132,theme.text());if(canRotate())text(g,"Повернуть экран",left+pw-154,top+159,theme.text());
                }
            }
            case "doom" -> {
                if(doom!=null)doom.draw(g,landscape?left+96:x,landscape?top+40:y+8,landscape?224:w);
            }
            case "game_blockblast","game_tetris","game_snake","game_mines","game_2048","game_sudoku","game_dino" -> {if(game!=null)PhoneGamesView.draw(g,game,left,top,theme.records.getOrDefault(app.equals("game_dino")?"dino_obstacles":app.substring(5),0),theme);}
            case "sounds" -> {
                PhoneButton.rounded(g,x,y,w,116,16,theme.card());
                text(g,"Рядом слышно: звонок — 12 м",x,y+208,muted);
                text(g,"Уведомление — 8 м · вибрация — 3 м",x,y+225,muted);
                if(data.soundMode()==2)text(g,"Без звука: все сигналы отключены",x,y+252,muted);
            }
            case "settings" -> {
                y=top+PhoneStyle.settingsY(theme.device);
                if(PhoneStyle.pixel(theme.device)){for(int i=0;i<7;i++)PhoneButton.rounded(g,x,y+i*40,w,36,12,theme.card());}
                else if(theme.device.equals("oneplus_15")){for(int i=0;i<7;i++)PhoneButton.rounded(g,x,y+i*40,w,36,9,theme.card());}
                else{PhoneButton.rounded(g,x,y,w,276,PhoneStyle.radius(theme.device),theme.card());for(int i=0;i<6;i++)g.fill(x+13,y+38+i*40,x+w-13,y+39+i*40,theme.surface());}

            }
            case "about" -> {
                center(g,deviceName(),y+12,fg);
                center(g,theme.device.equals("big_samsung_phone")?"Ультра Про Макс":systemName(),y+34,fg);
                if(theme.device.equals("big_samsung_phone"))center(g,"Супер Дупер",y+56,fg);
                PhoneButton.rounded(g,x,y+90,w,188,18,theme.card());
                text(g,"Память: 8 ТБ",x+13,y+106,fg);
                text(g,"Оперативная память: 128 ГБ",x+13,y+134,fg);
                text(g,"Камера: 1000 мегапикселей",x+13,y+162,fg);
                text(g,"Экран: 16K · 1000 Гц",x+13,y+190,fg);
                text(g,"Аккумулятор: 100 000 мА·ч",x+13,y+218,fg);
                text(g,"Процессор: 128 ядер",x+13,y+246,fg);
            }

            case "accent", "strapcolor", "style" -> {
                int fallback=app.equals("style")?data.phoneColor():app.equals("strapcolor")?(BoomboxClient.own()==null?0x30363b:BoomboxClient.own().strapColor()):theme.accentColor;
                int chosen=selectedColor();
                PhoneColorWheel.draw(g,x+w/2,y+119,64,chosen<0?fallback:chosen);
                text(g,"Красный       Зелёный       Синий",x,y+205,muted);
                for(int i=0;i<3;i++)PhoneButton.rounded(g,x+i*w/3,y+219,w/3-5,29,7,theme.surface());
                PhoneButton.rounded(g,x,y+258,w,15,7,0xff000000|(chosen<0?fallback:chosen));
            }
            case "music" -> {
                var v=BoomboxClient.own();
                PhoneButton.rounded(g,x,y,w,64,theme.card());
                text(g,v==null?"Возьмите свой бумбокс":font.plainSubstrByWidth(v.title(),w-24),x+12,y+13,fg);
                text(g,v==null?"Или поставьте его рядом":v.on()?(v.paused()?"Пауза":"Воспроизведение"):"Выключен",x+12,y+30,muted);
                text(g,v==null?"":String.format(java.util.Locale.ROOT,"%d:%02d · Заряд %d%%",v.seconds()/60,v.seconds()%60,v.battery()),x+12,y+46,fg);
                center(g,"Громкость · "+(v==null?"—":v.volume()+"%"),y+280,fg);
            }
            case "boomboxskins" -> {text(g,"Оформление вашего бумбокса",x,y,muted);}
            case "boombox" -> {
                PhoneButton.rounded(g,x,y,w,115,theme.card());
                large(g,"Бумбокс",x+14,y+18,1.8f,fg);
                text(g,"Музыка всегда с вами",x+14,y+51,muted);
                text(g,""+boomboxPrice()+" модсов",x+14,y+81,fg);
                text(g,"ПКМ — вставить диск / вкл.",x,y+130,fg);
                text(g,"Пластинка — во второй руке",x,y+148,muted);
                text(g,"Shift + ПКМ — извлечь диск",x,y+173,fg);
                text(g,"Уберите из рук — на плечо",x,y+195,fg);
                text(g,"Shift + ПКМ по блоку — поставить",x,y+217,muted);
                text(g,"Управление: приложение «Музыка»",x,y+239,muted);
            }
            case "elytra" -> {
                long seconds=Math.max(0,(data.elytraUntil()-System.currentTimeMillis())/1000);
                PhoneButton.rounded(g,x,y,w,122,theme.card());
                PhoneButton.rounded(g,x+12,y+12,36,36,theme.accent());PhoneIcons.draw(g,"elytra",x+30,y+30,0xffffffff);
                text(g,"Свобода полёта",x+58,y+17,fg);text(g,"Доступ на "+subscriptionTerm(),x+58,y+33,muted);
                large(g,subscriptionTerm(),x+14,y+66,2.1f,fg);
                text(g,data.elytraPrice()+" модсов",x+112,y+83,fg);
                PhoneButton.rounded(g,x,y+134,w,60,theme.card());
                text(g,seconds>0?"Подписка активна":"Подписка не подключена",x+13,y+147,seconds>0?0xff65ce9b:fg);
                text(g,seconds>0?"Осталось "+seconds/3600+" ч "+seconds%3600/60+" мин":"Начните летать после покупки",x+13,y+165,muted);
                text(g,"Баланс KPKH Buyer",x+2,y+214,muted);
                text(g,(data.buyerBalance()<0?"Недоступен":String.format(Locale.ROOT,"%.2f модсов",data.buyerBalance())),x+2,y+231,fg);
                if(!data.elytraAvailable())text(g,data.buyerBalance()<0?"Оплата временно недоступна":"Elytra Control не загружен",x+2,y+257,muted);
                else if(data.buyerBalance()<data.elytraPrice())text(g,"Недостаточно модсов для продления",x+2,y+257,muted);
            }
            case "casino" -> {
                PhoneCasinoView.draw(g,x,y,w,spinStart,reels,SYMBOLS,spinStart==0?data.coins():spinBalance,spinStart==0||System.currentTimeMillis()-spinStart>=4300?data.coins():spinSettled,spinWon);
            }
            case "phone","contacts" -> renderContacts(g,fg,muted);
            case "max" -> {if(contact.isEmpty())renderContacts(g,fg,muted);else renderChat(g,fg,muted);}
            case "gallery","attach" -> {if(photos().isEmpty())text(g,"Нет фото Camerapture в инвентаре",x,y,muted);}
            case "photo" -> PhonePictureView.draw(g,font,picture,x,y,w,Math.max(30,ph-133));
        }
        if(watched&&app.equals("max")&&comms.phase().equals("idle")){
            PhoneButton.rounded(g,x,top+69,w,25,8,0xff452631);PhoneIcons.draw(g,"eye",x+12,top+81,16,0xffff4d5f);
            var label=PhoneTheme.label("Вашу переписку читает майор");float scale=Math.min(1f,(w-30f)/font.width(label));
            g.pose().pushMatrix();g.pose().translate(x+25,top+78);g.pose().scale(scale,scale);PhoneTypography.draw(g,font,label,0,0,0xffffc3c9);g.pose().popMatrix();
        }
        if(home){
            float shift=pageShift();g.enableScissor(left+4,top+PhoneStyle.gridY(theme.device,ph)-4,left+pw-4,top+PhoneStyle.dotsY(theme.device,ph)-6);
            if(Math.abs(shift)>.1f){
                int neighbor=homeGesture?(shift<0?homePage+1:homePage-1):previousHome;
                if(neighbor>=0&&neighbor<theme.homePages&&neighbor!=homePage)renderHomePage(g,neighbor,shift+(shift<0?pw:-pw));
            }
            g.pose().pushMatrix();g.pose().translate(shift,0);super.extractRenderState(g,(int)(localX(mx,my)),(int)(localY(mx,my)),partial);g.pose().popMatrix();g.disableScissor();
            for(String id:homeApps()){
                Integer slot=theme.appSlots.get(id);if(slot==null||!PhoneHomeLayout.dock(slot)||id.equals(draggedHome))continue;
                int cell=(pw-30)/4;
                PhoneButton.appTile(g,appIcon(id),appColor(id),left+(pw-4*cell)/2+(slot-16)*cell+(cell-(PhoneStyle.pixel(theme.device)?32:38))/2,top+PhoneStyle.dockY(theme.device,ph),PhoneStyle.pixel(theme.device)?32:38,false);
            }
        }else {if(webOpen()||app.equals("doom")){g.disableScissor();g.enableScissor(left+4,top+4,left+pw-4,top+ph-4);}super.extractRenderState(g,(int)(localX(mx,my)),(int)(localY(mx,my)),partial);}
        if(app.equals("home")&&!draggedHome.isEmpty()){
            int hx=(int)homePointerX,hy=(int)homePointerY;
            var widget=homeWidget(draggedHome);if(widget!=null){int wx=snapWidgetX(hx-widgetWidth()/2),wy=snapWidgetY(hy-widgetHeight()/2);PhoneButton.rounded(g,wx,wy,widgetWidth(),widgetHeight(),12,widgetFits(widget,homePage,wx,wy)?0x6050ba89:0x60d75465);PhoneStyle.widget(g,font,theme,widget.kind,hx-widgetWidth()/2,hy-widgetHeight()/2,widgetWidth(),widgetHeight());}else PhoneButton.appTile(g,appIcon(draggedHome),appColor(draggedHome),hx-23,hy-23,46,false);
        }
        if(home&&!draggedHome.isEmpty()&&removableHome()){
            boolean over=homeRemoveTarget(homePointerX,homePointerY);
            PhoneButton.rounded(g,left+44,top+35,pw-88,34,12,over?0xffb6404d:0xee363b40);
            PhoneTypography.centered(g,font,"Удалить",left+pw/2,top+45,14,pw-100,0xffffffff);
        }
        if(home&&homeMenu){
            PhoneButton.rounded(g,homeMenuX,homeMenuY+2,164,76,12,0x55000000);
            PhoneButton.rounded(g,homeMenuX,homeMenuY,164,76,12,theme.surface());
            double px=localX(mx,my),py=localY(mx,my);
            for(int i=0;i<2;i++){
                if(px>=homeMenuX+4&&px<homeMenuX+160&&py>=homeMenuY+4+i*34&&py<homeMenuY+38+i*34)
                    PhoneButton.rounded(g,homeMenuX+4,homeMenuY+4+i*34,156,34,8,0x224f8f88);
                text(g,i==0?"Добавить виджет":"Изменить обои",homeMenuX+13,homeMenuY+17+i*34,theme.text());
            }
        }
        if(solitaireDragging&&selectedColumn!=-2&&Math.hypot(solitaireX-solitaireDownX,solitaireY-solitaireDownY)>5){var from=selectedColumn<0?solitaire.waste:solitaire.columns.get(selectedColumn);if(selectedIndex<from.size())drawCard(g,from.get(selectedIndex),(int)solitaireX-12,(int)solitaireY-8,25,38,true);}
        if(blockDragging&&gameOpen()){
            var shape=game.tray[game.selected];if(shape!=null){int c=PhoneGamesView.cell(game);int ox=(int)blockX-shape[0].length*c/2,oy=(int)blockY-shape.length*c/2;for(int j=0;j<shape.length;j++)for(int i=0;i<shape[j].length;i++)if(shape[j][i]!=0)PhoneButton.rounded(g,ox+i*c+1,oy+j*c+1,c-2,c-2,3,(PhoneGamesView.blockColor(game.selected+1)&0xffffff)|0xdd000000);}
        }
        if(System.currentTimeMillis()<statusUntil){
            var lines=font.split(PhoneTheme.label(status),w-(controlHint?40:24));int count=Math.min(controlHint?9:4,lines.size()),h=18+count*12,yy=top+(controlHint?74:35);
            g.pose().pushMatrix();g.pose().translate((float)statusDx,(float)Math.min(0,statusDy));
            PhoneButton.rounded(g,x,yy+2,w,h,0x33000000);PhoneButton.rounded(g,x,yy,w,h,theme.surface());
            for(int i=0;i<count;i++)PhoneTypography.draw(g,font,lines.get(i),x+12,yy+10+i*12,0xffffffff);
            if(controlHint)text(g,"×",x+w-17,yy+10,0xffffffff);g.pose().popMatrix();
        }
        g.disableScissor();g.pose().popMatrix();signalIndicator(g,fg);shell(g);g.pose().popMatrix();
    }
    private String shellDevice(){return switch(theme.device){
        case "xiaomi_17_ultra","oneplus_15","google_pixel_10" -> theme.device;
        case "iphone_18_pro_max","iphone","aphone_18_pro_max" -> "aphone_18_pro_max";
        default -> "big_samsung_phone";
    };}
    private void signalIndicator(GuiGraphicsExtractor g,int color){
        g.nextStratum();
        // Use the same textured surface pipeline as the battery, after app content.
        // Raw GUI fills can sort behind the wallpaper in the extracted GUI renderer.
        for(int bar=0;bar<4;bar++){
            int height=4+bar*2;
            PhoneButton.rounded(g,left+pw-76+bar*5,top+22-height,3,height,1,
                bar<comms.signal()?color:((color&0xffffff)|0x77000000));
        }
    }
    private void shell(GuiGraphicsExtractor g){
        g.pose().pushMatrix();g.pose().translate(left+pw/2f,top+ph/2f);
        if(landscape)g.pose().rotate((float)Math.PI/2);
        g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED,net.minecraft.resources.Identifier.fromNamespaceAndPath("vaporworks","textures/gui/phone/shell_"+shellDevice()+".png"),-124,-226,0,0,248,452,1488,2712,1488,2712);
        g.pose().popMatrix();
    }
    private net.minecraft.client.input.MouseButtonEvent pointer(net.minecraft.client.input.MouseButtonEvent e){return new net.minecraft.client.input.MouseButtonEvent(localX(e.x(),e.y()),localY(e.x(),e.y()),e.buttonInfo());}
    @Override public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent e,boolean doubleClick){
        if(theme.bricked)return true;
        if(doomMouseCaptured()){if(e.button()==InputConstants.MOUSE_BUTTON_LEFT)doom.key(29,true);return true;}
        if(closingAt>0||opening()<.99f)return true;
        double xx=localX(e.x(),e.y()),yy=localY(e.x(),e.y());
        if(homeMenu){
            homeMenu=false;
            if(e.button()==InputConstants.MOUSE_BUTTON_LEFT&&xx>=homeMenuX+4&&xx<homeMenuX+160&&yy>=homeMenuY+4&&yy<homeMenuY+72){
                if(yy<homeMenuY+38)go("widgets");else{wallpaperFromHome=true;go("wallpapers");}
            }
            return true;
        }
        if(app.equals("home")&&!lockVisible()&&comms.phase().equals("idle")&&e.button()==InputConstants.MOUSE_BUTTON_RIGHT&&xx>=left+8&&xx<left+pw-8&&yy>=top+38&&yy<top+PhoneStyle.dockY(theme.device,ph)){
            int slot=homeCell(xx,yy);boolean occupied=false;
            for(String id:homeApps())if(theme.appSlots.getOrDefault(id,-2)==slot)occupied=true;
            if(!occupied&&widgetAt(xx,yy).isEmpty()){
                homeGesture=false;pressedHome="";draggedHome="";pageFrom=0;previousHome=-1;
                homeMenuX=(int)Math.clamp(xx,left+12,left+pw-176);
                homeMenuY=(int)Math.clamp(yy,top+38,top+ph-100);homeMenu=true;
            }
            return true;
        }
        int statusTop=top+(controlHint?74:35);
        if(System.currentTimeMillis()<statusUntil&&xx>=left+16&&xx<=left+pw-16&&yy>=statusTop&&yy<=statusTop+18+Math.min(controlHint?9:4,font.split(PhoneTheme.label(status),pw-(controlHint?72:56)).size())*12){
            if(controlHint){statusUntil=0;controlHint=false;statusGesture=false;statusDx=statusDy=0;return true;}
            statusGesture=true;statusDownX=xx;statusDownY=yy;return true;
        }
        if((app.equals("accent")||app.equals("strapcolor")||app.equals("style"))&&pickColor(xx,yy)){colorDragging=true;return true;}
        if(webOpen()){
            if(webMenu){webMenu=false;rebuildWidgets();if(xx>=left+pw-166&&xx<=left+pw-16&&yy>=top+66&&yy<top+182){int row=(int)((yy-top-66)/27);if(row==0){if(!browser.homePage())browser.reload();}else if(row==1)minecraft.keyboardHandler.setClipboard(browser.url());else if(row==2){if(app.equals("browser"))browser.home();else browser.navigate(app.equals("youtube")?"https://m.youtube.com":app.equals("neftgames")?"https://neft.games":"https://www.tiktok.com");}else if(canRotate())toggleOrientation();rebuildWidgets();}return true;}
            webFocus=webInside(xx,yy);webTextFocus(false);if(webFocus){setFocused(null);if(browserAddress!=null)browserAddress.setFocused(false);syncWebTextFocus();if(e.button()==InputConstants.MOUSE_BUTTON_RIGHT&&app.equals("browser")){webMenu=true;rebuildWidgets();return true;}webPressed=true;browser.mouse(501,webX(xx),webY(yy),webButton(e.button()));return true;}}
        if(app.equals("solitaire")&&!lockVisible()&&comms.phase().equals("idle")&&e.button()==InputConstants.MOUSE_BUTTON_LEFT&&solitaireDown(xx,yy))return true;
        if(theme.bricked)return true;
        if(lockVisible()){
            if(lockMode.equals("lock")&&e.button()==com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT&&xx>=left&&xx<left+pw&&yy>top+30&&yy<top+ph-145){lockGesture=true;lockDownY=yy;return true;}
            return super.mouseClicked(pointer(e),doubleClick);
        }
        if(e.button()==InputConstants.MOUSE_BUTTON_LEFT&&app.equals("home")&&PhoneStyle.pixel(theme.device)&&comms.phase().equals("idle")&&xx>=left+13&&xx<left+pw-13&&yy>=top+ph-42&&yy<top+ph-17){launchApp("browser");if(browser!=null){browser.home();rebuildWidgets();}webFocus=false;webTextFocus(false);if(browserAddress!=null){setFocused(browserAddress);browserAddress.setFocused(true);browserAddress.setHighlightPos(0);}return true;}
        if(!theme.bricked&&app.equals("home")&&comms.phase().equals("idle")&&e.button()==com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT&&xx>=left&&xx<left+pw&&yy>=top+38&&yy<top+ph-17){
            homeGesture=true;homeDownX=homePointerX=xx;homeDownY=homePointerY=yy;homeDownAt=homeEdgeAt=System.currentTimeMillis();pressedHome="";
            int slot=homeCell(xx,yy);for(var entry:theme.appSlots.entrySet())if(entry.getValue()==slot)pressedHome=entry.getKey();String widget=widgetAt(xx,yy);if(!widget.isEmpty())pressedHome=widget;return true;
        }
        if(gameOpen()&&comms.phase().equals("idle")&&!game.over&&!game.paused){
            if(game.kind==PhoneGame.Kind.DINO&&e.button()==InputConstants.MOUSE_BUTTON_LEFT&&xx>=left+16&&xx<=left+220&&yy>=top+110&&yy<top+370){game.key(32);return true;}
            if(game.kind==PhoneGame.Kind.BLOCK&&!game.over&&!game.paused){for(int i=0;i<3;i++)if(xx>=left+17+i*68&&xx<left+75+i*68&&yy>=top+337&&yy<top+382&&game.tray[i]!=null){game.selected=i;blockDragging=true;blockX=xx;blockY=yy;return true;}}
            int c=PhoneGamesView.cell(game),bx=PhoneGamesView.bx(game,left),by=PhoneGamesView.by(top);
            if(xx>=bx&&xx<bx+c*game.width&&yy>=by&&yy<by+c*game.height){if(game.kind==PhoneGame.Kind.MERGE){mergeSwipe=true;mergeDownX=xx;mergeDownY=yy;return true;}game.click((int)(xx-bx)/c,(int)(yy-by)/c,e.button()==com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_RIGHT);return true;}
        }
        if(comms.phase().equals("idle")&&(conversation()||contactListOpen())&&yy>=viewportTop()&&yy<viewportBottom()){
            if(xx>=left+pw-12&&xx<left+pw&&scrollLimit>0){draggingScroll=true;dragScroll(yy);return true;}
            for(var hit:List.copyOf(contentHits))if(hit.contains(xx,yy)){hit.action().run();return true;}
        }
        if(scrollPanel!=null&&scrollPanel.mouseClicked(pointer(e),doubleClick)){setFocused(scrollPanel);return true;}
        return super.mouseClicked(pointer(e),doubleClick);
    }
    @Override public boolean mouseReleased(net.minecraft.client.input.MouseButtonEvent e){if(theme.bricked)return true;if(gameOpen()&&game.kind==PhoneGame.Kind.DINO&&e.button()==InputConstants.MOUSE_BUTTON_LEFT)game.dino.releaseJump();if(solitaireDragging){solitaireDrop(localX(e.x(),e.y()),localY(e.x(),e.y()));return true;}if(statusGesture){statusGesture=false;if(Math.abs(statusDx)>24||statusDy< -12)statusUntil=0;statusDx=statusDy=0;return true;}if(colorDragging){colorDragging=false;return true;}if(mergeSwipe){mergeSwipe=false;double dx=localX(e.x(),e.y())-mergeDownX,dy=localY(e.x(),e.y())-mergeDownY;if(gameOpen()&&Math.hypot(dx,dy)>12)game.key(Math.abs(dx)>Math.abs(dy)?dx>0?262:263:dy>0?264:265);return true;}if(webOpen()&&webPressed){webPressed=false;browser.mouse(502,webX(localX(e.x(),e.y())),webY(localY(e.x(),e.y())),webButton(e.button()));return true;}if(doomMouseCaptured()){if(e.button()==InputConstants.MOUSE_BUTTON_LEFT)doom.key(29,false);return true;}if(blockDragging){blockDragging=false;var shape=game.tray[game.selected];if(shape!=null){int c=PhoneGamesView.cell(game);int x=(int)Math.floor((localX(e.x(),e.y())-PhoneGamesView.bx(game,left))/c-shape[0].length/2.0+.5);int y=(int)Math.floor((localY(e.x(),e.y())-PhoneGamesView.by(top))/c-shape.length/2.0+.5);game.click(x,y,false);}return true;}if(lockGesture){lockGesture=false;if(lockDownY-localY(e.x(),e.y())>35){if(theme.pinHash==null||theme.pinHash.isEmpty())unlock();else{lockMode="pin";rebuildWidgets();}}return true;}if(homeGesture){finishHomeGesture(localX(e.x(),e.y()),localY(e.x(),e.y()));return true;
        }if(draggingScroll){draggingScroll=false;return true;}if(scrollPanel!=null&&scrollPanel.mouseReleased(pointer(e)))return true;return super.mouseReleased(pointer(e));}
    private boolean removableHome(){return draggedHome.startsWith("@")||DOWNLOADS.contains(draggedHome);}
    private boolean homeRemoveTarget(double x,double y){return removableHome()&&x>=left+44&&x<left+pw-44&&y>=top+35&&y<top+69;}
    private void finishHomeGesture(double x,double y){
        homePointerX=x;homePointerY=y;
        float releasedShift=pageShift();String pressed=pressedHome;
        homeGesture=false;pressedHome="";
        pageFrom=releasedShift;pageAt=System.currentTimeMillis();previousHome=-1;
        if(!draggedHome.isEmpty()){
            var widget=homeWidget(draggedHome);
            if(homeRemoveTarget(x,y)){
                if(widget!=null)theme.homeWidgets.remove(widget);
                else {theme.installed.remove(installKey(draggedHome));theme.appSlots.remove(draggedHome);}
                theme.save();
            }
            else if(widget!=null){int wx=snapWidgetX(x-widgetWidth()/2),wy=snapWidgetY(y-widgetHeight()/2);if(widgetFits(widget,homePage,wx,wy)){placeWidget(widget,homePage,wx,wy);avoidWidgetIcons();theme.save();}}
            else {int slot=homeCell(Math.clamp(x,left+15,left+pw-16),y);
                if(slot>=0){
                    if(!PhoneHomeLayout.dock(slot))makeRoomForApp(slot);
                    if(!widgetBlocksSlot(slot)){PhoneHomeLayout.move(theme.appSlots,draggedHome,slot);avoidWidgetIcons();theme.save();}
                }}
            theme.homePages=launcherPages();homePage=Math.min(homePage,theme.homePages-1);
            draggedHome="";pageFrom=0;rebuildWidgets();
        }else if(Math.abs(x-homeDownX)>40&&Math.abs(x-homeDownX)>Math.abs(y-homeDownY))turnHome(x<homeDownX?1:-1);
        else if(Math.hypot(x-homeDownX,y-homeDownY)<10&&!pressed.isEmpty()){pageFrom=0;if(pressed.startsWith("@"))go("widgets");else launchApp(pressed);}
    }
    @Override public boolean mouseDragged(net.minecraft.client.input.MouseButtonEvent e,double dx,double dy){if(theme.bricked)return true;if(solitaireDragging){solitaireX=localX(e.x(),e.y());solitaireY=localY(e.x(),e.y());return true;}if(statusGesture){statusDx=localX(e.x(),e.y())-statusDownX;statusDy=localY(e.x(),e.y())-statusDownY;return true;}if(colorDragging){pickColor(localX(e.x(),e.y()),localY(e.x(),e.y()));return true;}if(mergeSwipe)return true;if(webOpen()&&webPressed){browser.mouse(506,webX(localX(e.x(),e.y())),webY(localY(e.x(),e.y())),webButton(e.button()));return true;}if(doomMouseCaptured())return true;if(blockDragging){blockX=localX(e.x(),e.y());blockY=localY(e.x(),e.y());return true;}if(lockGesture)return true;if(homeGesture){
            if(draggedHome.isEmpty()&&!pressedHome.isEmpty()&&Math.hypot(homePointerX-homeDownX,homePointerY-homeDownY)<10&&System.currentTimeMillis()-homeDownAt>=280){draggedHome=pressedHome;rebuildWidgets();}
            homePointerX=localX(e.x(),e.y());homePointerY=localY(e.x(),e.y());return true;}
        if(draggingScroll){dragScroll(localY(e.x(),e.y()));return true;}if(scrollPanel!=null&&scrollPanel.mouseDragged(pointer(e),(dx*Math.cos(contentAngle())+dy*Math.sin(contentAngle()))/phoneScale(),(-dx*Math.sin(contentAngle())+dy*Math.cos(contentAngle()))/phoneScale()))return true;return super.mouseDragged(pointer(e),(dx*Math.cos(contentAngle())+dy*Math.sin(contentAngle()))/phoneScale(),(-dx*Math.sin(contentAngle())+dy*Math.cos(contentAngle()))/phoneScale());}
    private void dragScroll(double yy){
        int h=viewportBottom()-viewportTop();int thumb=Math.max(22,(int)(h*(double)h/(h+scrollLimit)));
        double fraction=Math.clamp((yy-viewportTop()-thumb/2.0)/Math.max(1,h-thumb),0,1);
        if(conversation())chatScroll=chatTarget=(1-fraction)*scrollLimit;else contactScroll=contactTarget=fraction*scrollLimit;
    }
    @Override public void mouseMoved(double x,double y){if(webOpen()&&webInside(localX(x,y),localY(x,y)))browser.mouse(503,webX(localX(x,y)),webY(localY(x,y)),0);if(doomMouseCaptured())return;super.mouseMoved(localX(x,y),localY(x,y));}
    @Override public boolean mouseScrolled(double x,double y,double horizontal,double vertical){
        if(theme.bricked||lockVisible()||closingAt>0)return true;
        if(webOpen()&&webInside(localX(x,y),localY(x,y))){webWheel-=vertical*80;int amount=(int)webWheel;webWheel-=amount;if(amount!=0)browser.scroll(webX(localX(x,y)),webY(localY(x,y)),amount);return true;}
        if(!theme.bricked&&app.equals("home")&&comms.phase().equals("idle")&&Math.abs(horizontal)+Math.abs(vertical)>.1){
            if(System.currentTimeMillis()-homeWheelAt>220){homeWheelAt=System.currentTimeMillis();turnHome(Math.abs(horizontal)>.1?(horizontal<0?1:-1):(vertical<0?1:-1));}return true;
        }
        if(comms.phase().equals("idle")&&(conversation()||contactListOpen())&&localX(x,y)>=left&&localX(x,y)<left+pw&&localY(x,y)>=viewportTop()&&localY(x,y)<viewportBottom()){
            if(conversation())chatTarget=Math.clamp(chatTarget+vertical*32,0,scrollLimit);
            else contactTarget=Math.clamp(contactTarget-vertical*32,0,scrollLimit);
            return true;
        }
        return super.mouseScrolled(localX(x,y),localY(x,y),horizontal,vertical);
    }
    @Override public void removed(){webTextFocus(false);if(railwayApp!=null)railwayApp.close();if(browser!=null){browser.detach();browser=null;}if(doomMouse)doomCapture(false);if(doom!=null){doom.close();doom=null;}facePreview.close();PhoneTypography.clear();PhoneRoundClient.reset();PhoneDiscUpload.cancel();PhoneClient.capture=false;if(minecraft.getConnection()!=null)request("close","","",0);super.removed();}
    @Override public boolean isPauseScreen(){return false;}
}
