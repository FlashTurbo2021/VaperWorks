package com.createfly.vaporworks.client;

import com.createfly.vaporworks.PhoneGame;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

final class PhoneGamesView {
    private static final net.minecraft.resources.Identifier DINO_SPRITE=net.minecraft.resources.Identifier.fromNamespaceAndPath("vaporworks","textures/gui/phone/chromium_dino.png");
    private static final net.minecraft.resources.Identifier DINO_MASK=net.minecraft.resources.Identifier.fromNamespaceAndPath("vaporworks","dynamic/dino_mask");
    private static boolean maskReady;
    private static int dinoInk;
    private static void prepareDino(){
        if(maskReady)return;
        try(var in=Minecraft.getInstance().getResourceManager().open(DINO_SPRITE)){
            var image=com.mojang.blaze3d.platform.NativeImage.read(in);
            for(int yy=0;yy<image.getHeight();yy++)for(int xx=0;xx<image.getWidth();xx++){int pixel=image.getPixel(xx,yy);image.setPixel(xx,yy,(pixel&0xff000000)|0xffffff);}
            Minecraft.getInstance().getTextureManager().register(DINO_MASK,new PhoneSmoothTexture("Themed dinosaur",image));maskReady=true;
        }catch(java.io.IOException ignored){}
    }
    private static void sprite(GuiGraphicsExtractor g,int x,int y,int u,int v,int w,int h){g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED,maskReady?DINO_MASK:DINO_SPRITE,x,y,u,v,w,h,w,h,1233,100,maskReady?dinoInk:-1);}
    private static void dino(GuiGraphicsExtractor g,PhoneGame game,int left,int top,int record,PhoneTheme theme){
        var d=game.dino;int x=left+18,y=top+106,ink=theme.text();
        prepareDino();dinoInk=ink;
        int field=d.night()?PhoneTheme.blend(theme.card(),0xff080d18,.22):theme.card();
        PhoneButton.rounded(g,x-4,y,x+204-(x-4),252,PhoneStyle.radius(theme.device),field);
        String[] labels={"Время","Счёт","Рекорд"};
        String[] values={String.format(java.util.Locale.ROOT,"%02d:%02d",d.frames/3600,d.frames/60%60),""+d.score,""+Math.max(record,d.score)};
        for(int i=0;i<3;i++){
            int sx=x+3+i*66;
            PhoneButton.rounded(g,sx,y+8,62,45,9,theme.surface());
            centered(g,labels[i],sx+31,y+15,theme.muted());
            centered(g,values[i],sx+31,y+33,theme.accentText());
        }
        double t=game.paused||game.over?1:Math.clamp((System.nanoTime()-d.updated)/50_000_000.0,0,1);
        double jump=d.previousY+(d.y-d.previousY)*t;
        g.enableScissor(x,y+62,x+200,y+210);
        g.pose().pushMatrix();g.pose().translate(x,y+76);g.pose().scale(.5f,.5f);
        if(d.night())sprite(g,310,12,484+(d.frames/3600%7)*20,2,20,40);
        for(int i=0;i<3;i++)sprite(g,Math.floorMod(80+i*170-d.frames/5,450)-40,15+i%2*26,86,2,46,14);
        int offset=(int)d.distance%400;sprite(g,-offset,127,2,54,600,12);sprite(g,600-offset,127,2,54,600,12);
        int frame=game.over?220:d.y>0?0:d.ducking?264+(d.frames/8%2)*59:d.started?88+(d.frames/5%2)*44:(d.frames/20%2)*44;
        sprite(g,50,93-(int)Math.round(jump)+(d.ducking&&d.y==0?22:0),848+frame,2,d.ducking&&d.y==0?59:44,d.ducking&&d.y==0?25:47);
        for(var h:d.hazards){int ox=(int)Math.round(h.previousX+(h.x-h.previousX)*t);
            sprite(g,ox,h.top,h.type==2?134+(d.frames/10%2)*46:(h.type==0?228:332)+(h.size==1?0:h.size==2?(h.type==0?17:25):(h.type==0?51:75)),2,h.width,h.height);
        }
        g.pose().popMatrix();g.disableScissor();
        centered(g,d.started?"Пробел / ↑: прыжок · ↓: присесть":"Нажми, чтобы начать",left+118,y+222,theme.muted());
    }
    private static final int[] ARCADE_COLORS={0,0xffee7d8f,0xfff2bf67,0xff66d3ae,0xff82b6fc,0xffc19bfa};

    private static void arcade(GuiGraphicsExtractor g,PhoneGame game,int left,int top,PhoneTheme theme){
        int c=cell(game),x=bx(game,left),y=by(top);
        int w=c*game.width,h=c*game.height;
        PhoneButton.rounded(g,x-4,y-4,w+8,h+8,12,theme.card());
        if(game.kind==PhoneGame.Kind.BUBBLES){
            int aim=x+game.arcadeX*c+c/2;
            for(int i=y+6;i<y+h;i+=9)g.fill(aim-1,i,aim+1,i+4,0x806cd8ed);
        }
        for(int row=0;row<game.height;row++)for(int col=0;col<game.width;col++){
            int px=x+col*c,py=y+row*c,value=game.board[row][col];
            if(game.kind==PhoneGame.Kind.MATCH){
                PhoneButton.rounded(g,px+2,py+2,c-4,c-4,5,theme.surface());
                PhoneButton.rounded(g,px+5,py+5,c-10,c-10,5,ARCADE_COLORS[value]);
                g.fill(px+8,py+7,px+c-8,py+9,0x60ffffff);
                if(game.arcadeSelected==row*game.width+col)PhoneButton.focusRing(g,px+3,py+3,c-6,c-6,theme.accentText());
                if(game.arcadeX==col&&game.arcadeY==row)PhoneButton.focusRing(g,px,py,c,c,0xffffffff);
            }else if(value!=0){
                PhoneButton.circle(g,px+2,py+2,c-4,ARCADE_COLORS[value]);
                PhoneButton.circle(g,px+6,py+5,4,0xc0ffffff);
            }
        }
        if(game.kind==PhoneGame.Kind.BUBBLES)
            PhoneButton.circle(g,x+game.arcadeX*c+2,y+h+5,c-4,ARCADE_COLORS[game.arcadeSelected]);
        centered(g,(game.kind==PhoneGame.Kind.MATCH?"Ходы · ":"Выстрелы · ")+game.lines,
                left+118,y+h+32,theme.muted());
    }

    private static void bird(GuiGraphicsExtractor g,PhoneGame game,int left,int top,PhoneTheme theme){
        int x=left+18,y=by(top),w=200,h=216;
        g.fill(x,y,x+w,y+h,0xff182c52);
        g.enableScissor(x,y,x+w,y+h);
        PhoneButton.circle(g,x+142,y+19,39,0xfff1d98c);
        for(int i=0;i<5;i++){
            int hillX=x+i*55-14;
            PhoneButton.circle(g,hillX,y+142+i%2*17,82,0xff2a596f);
        }
        double fraction=game.paused||game.over?1:Math.clamp((System.nanoTime()-game.birdFrameAt)/50_000_000.0,0,1);
        int gate=x+(int)(w*(game.gatePreviousX+(game.gateX-game.gatePreviousX)*fraction));
        int gap=y+(int)(game.gateY*h);
        g.fill(gate,y,gate+32,gap-40,0xff414477);
        g.fill(gate,gap+40,gate+32,y+h,0xff414477);
        g.fill(gate,gap-44,gate+32,gap-40,0xffa49df0);
        g.fill(gate,gap+40,gate+32,gap+44,0xffa49df0);
        int by=y+(int)(h*(game.birdPreviousY+(game.birdY-game.birdPreviousY)*fraction));
        PhoneButton.circle(g,x+36,by-9,18,0xff76d9fa);
        PhoneButton.rounded(g,x+37,by,12,8,4,0xff429fcb);
        g.fill(x+49,by-4,x+56,by+1,0xffffc775);
        g.fill(x+47,by-5,x+50,by-2,0xff15294d);
        g.disableScissor();
        centered(g,game.birdStarted?"Пробел · взмах":"Пробел · начать",left+118,y+h+12,theme.muted());
    }

    static int blockColor(int value){return switch(value){case 1->0xff5bd39c;case 2->0xff6e9dff;default->0xffffb35d;};}
    private static int highlight(int color,double amount){int r=(color>>16)&255,g=(color>>8)&255,b=color&255;return 0xff000000|((int)(r+(255-r)*amount)<<16)|((int)(g+(255-g)*amount)<<8)|(int)(b+(255-b)*amount);}
    static int cell(PhoneGame game){return Math.min(200/game.width,216/game.height);}
    static int bx(PhoneGame game,int left){return left+(236-game.width*cell(game))/2;}
    static int by(int top){return top+110;}
    private static void text(GuiGraphicsExtractor g,String text,int x,int y,int color){PhoneTypography.draw(g,Minecraft.getInstance().font,PhoneTheme.label(text),x,y,color);}
    static void draw(GuiGraphicsExtractor g,PhoneGame game,int left,int top,int record,PhoneTheme theme){
        int c=cell(game),x=bx(game,left),y=by(top);
        if(game.kind==PhoneGame.Kind.DINO){dino(g,game,left,top,record,theme);dialog(g,game,left,top);return;}
        if(game.kind==PhoneGame.Kind.SUDOKU){text(g,"Судоку",left+18,top+77,0xff45b9f5);text(g,game.score+" / 81 клеток",left+128,top+77,0xff8998ad);}else{text(g,"Счёт "+game.score,left+18,top+77,0xff45b9f5);text(g,"Рекорд "+record,left+128,top+77,0xff8998ad);}
        if(game.kind==PhoneGame.Kind.BIRD||game.kind==PhoneGame.Kind.MATCH||game.kind==PhoneGame.Kind.BUBBLES){
            if(game.kind==PhoneGame.Kind.BIRD)bird(g,game,left,top,theme);
            else arcade(g,game,left,top,theme);
            dialog(g,game,left,top);
            return;
        }
        PhoneButton.rounded(g,x-5,y-5,game.width*c+10,game.height*c+10,10,0xff111e32);
        for(int j=0;j<game.height;j++)for(int i=0;i<game.width;i++){
            int value=game.board[j][i],color=0xff1d2c43;
            if(game.kind==PhoneGame.Kind.MINES){
                boolean show=game.opened[j][i]||game.over;
                color=show?0xff2e4058:0xff3a73d6;
                PhoneButton.rounded(g,x+i*c+1,y+j*c+1,c-2,c-2,3,color);
                if(game.flags[j][i]&&!show)text(g,"⚑",x+i*c+4,y+j*c+3,0xffffd46b);
                else if(show&&value!=0)text(g,value==-1?"●":""+value,x+i*c+4,y+j*c+3,value==-1?0xffff6982:0xffd1ebff);
            }else if(game.kind==PhoneGame.Kind.SUDOKU){
                int colorCell=(i==game.sudokuX&&j==game.sudokuY)?0xff406591:(i==game.sudokuX||j==game.sudokuY||i/3==game.sudokuX/3&&j/3==game.sudokuY/3)?0xff263950:0xff1b283b;
                g.fill(x+i*c,y+j*c,x+(i+1)*c,y+(j+1)*c,colorCell);
                if(value!=0)centered(g,""+value,x+i*c+c/2,y+j*c+(c-9)/2,game.sudokuConflict(i,j)?0xffff7b85:game.sudokuFixed[j][i]?0xffe5edf8:0xff80baff);
            }else if(game.kind==PhoneGame.Kind.MERGE){
                PhoneButton.rounded(g,x+i*c+2,y+j*c+2,c-4,c-4,8,0xff343a42);
                double elapsed=(System.currentTimeMillis()-game.mergeAt)/1000.0;
                if(elapsed>=.16){double scale=1;
                    if(i==game.mergeSpawnX&&j==game.mergeSpawnY&&elapsed<.30)scale=Math.clamp((elapsed-.16)/.14,0,1);
                    else if(elapsed<.29){int arrivals=0;for(var move:game.mergeTiles)if(move.toX()==i&&move.toY()==j)arrivals++;if(arrivals>1)scale=1+.12*Math.sin(Math.PI*(elapsed-.16)/.13);}
                    if(value!=0)tile(g,value,x+i*c,y+j*c,c,scale);
                }
            }else{
                if(value!=0)color=blockColor(value);
                PhoneButton.rounded(g,x+i*c+1,y+j*c+1,c-2,c-2,Math.min(4,c/4),color);
            }
        }
        if(game.kind==PhoneGame.Kind.MERGE){double elapsed=(System.currentTimeMillis()-game.mergeAt)/1000.0;if(elapsed<.16){double progress=1-Math.pow(1-Math.clamp(elapsed/.16,0,1),3);for(var move:game.mergeTiles)tile(g,move.value(),x+(move.fromX()+(move.toX()-move.fromX())*progress)*c,y+(move.fromY()+(move.toY()-move.fromY())*progress)*c,c,1);}}
        if(game.kind==PhoneGame.Kind.SUDOKU){for(int i=0;i<=9;i++){int line=i%3==0?0xff92a6c0:0xff35465d;g.fill(x+i*c,y,x+i*c+(i%3==0?2:1),y+9*c,line);g.fill(x,y+i*c,x+9*c,y+i*c+(i%3==0?2:1),line);}text(g,"Выбери клетку и цифру",left+53,top+320,0xff93a5bd);}
        if(game.kind==PhoneGame.Kind.BLOCK&&game.blockAt>0){
            double elapsed=(System.currentTimeMillis()-game.blockAt)/1000.0;
            if(elapsed<.5)for(int j=0;j<game.height;j++)for(int i=0;i<game.width;i++){
                if(game.blockPlaced!=null&&game.blockPlaced[j][i]!=0&&game.board[j][i]!=0&&elapsed<.28){double glow=.18*Math.pow(1-Math.clamp(elapsed/.28,0,1),2);PhoneButton.rounded(g,x+i*c+1,y+j*c+1,c-2,c-2,Math.min(4,c/4),highlight(blockColor(game.blockPlaced[j][i]),glow));}
                if(game.blockCleared!=null&&game.blockCleared[j][i]!=0){double progress=Math.clamp(elapsed/.5,0,1);int size=Math.max(1,(int)((c-2)*(1-progress*progress)));PhoneButton.rounded(g,x+i*c+(c-size)/2,y+j*c+(c-size)/2,size,size,Math.min(4,size/4),highlight(blockColor(game.blockCleared[j][i]),.3*(1-progress)));}
            }
        }
        if(game.kind==PhoneGame.Kind.TETRIS&&!game.over)for(int j=0;j<game.piece.length;j++)for(int i=0;i<game.piece[j].length;i++)if(game.piece[j][i]!=0)PhoneButton.rounded(g,x+(game.px+i)*c+1,y+(game.py+j)*c+1,c-2,c-2,3,0xffc18aff);
        if(game.kind==PhoneGame.Kind.BLOCK)for(int k=0;k<3;k++){
            int tx=left+22+k*68,ty=top+342;

            var shape=game.tray[k];if(shape!=null)for(int j=0;j<shape.length;j++)for(int i=0;i<shape[j].length;i++)if(shape[j][i]!=0)PhoneButton.rounded(g,tx+i*10,ty+j*10,9,9,2,blockColor(k+1));
        }
        if(game.kind==PhoneGame.Kind.MERGE)text(g,"Соберите плитку 2048",left+57,top+326,0xffd9b65e);
        dialog(g,game,left,top);
    }
    private static void dialog(GuiGraphicsExtractor g,PhoneGame game,int left,int top){
        if(game.over||game.paused){
            PhoneButton.rounded(g,left+7,top+65,222,354,18,0xb30a1020);
            PhoneButton.rounded(g,left+24,top+165,188,136,18,0xff1c2940);
            centered(g,game.over?(game.won?"Победа!":"Игра окончена"):"Пауза",left+118,top+181,0xffffffff);
            centered(g,"Счёт: "+game.score,left+118,top+204,0xff9ec6ff);
        }
    }
    private static void tile(GuiGraphicsExtractor g,int value,double x,double y,int cell,double scale){
        if(scale<=0)return;
        int color=switch(value){case 2->0xffeee4da;case 4->0xffede0c8;case 8->0xfff2b179;case 16->0xfff59563;case 32->0xfff67c5f;case 64->0xfff65e3b;default->0xffedc53f;};
        g.pose().pushMatrix();g.pose().translate((float)(x+cell/2.0),(float)(y+cell/2.0));g.pose().scale((float)scale,(float)scale);
        PhoneButton.rounded(g,-cell/2+2,-cell/2+2,cell-4,cell-4,8,color);
        PhoneTypography.centered(g,Minecraft.getInstance().font,""+value,0,-7,14,cell-12,value<=4?0xff776e65:0xffffffff);g.pose().popMatrix();
    }
    private static void centered(GuiGraphicsExtractor g,String value,int center,int y,int color){
        text(g,value,center-Minecraft.getInstance().font.width(PhoneTheme.label(value))/2,y,color);
    }
    private PhoneGamesView(){}
}
