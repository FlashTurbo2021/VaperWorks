package com.createfly.vaporworks;

import java.util.*;

/** Pure local game rules. No network, economy, or world state. */
public final class PhoneGame {
    public enum Kind { BLOCK, TETRIS, SNAKE, MINES, MERGE, SUDOKU, DINO, BIRD, MATCH, BUBBLES }
    public static final String[] IDS={"blockblast","tetris","snake","mines","2048","sudoku","dino","bird","match3","bubbles"};
    public static final String[] TITLES={"Block Blast","Тетрис","Змейка","Сапёр","2048","Судоку","Динозаврик","Птичка","Три в ряд","Шарики"};
    public final Kind kind;
    public final PhoneDino dino;
    public final int width,height;
    public final int[][] board;
    public final boolean[][] opened,flags;
    public boolean over,won,paused;
    public int score,selected,lines;
    public final int[][][] tray=new int[3][][];
    public int[][] piece;
    public int px,py,food;
    public int arcadeX, arcadeY, arcadeSelected = -1;
    public boolean birdStarted;
    public double birdY = .5, birdPreviousY = .5, gateX = 1, gatePreviousX = 1, gateY = .5;
    public long birdFrameAt;
    double birdVelocity;
    private final Random random;
    private int clock,dx=1,dy;
    private boolean seeded;
    private final Deque<int[]> turns=new ArrayDeque<>();
    public record TileMove(int value,int fromX,int fromY,int toX,int toY){}
    public final List<TileMove> mergeTiles=new ArrayList<>();
    public long mergeAt;public int mergeSpawnX=-1,mergeSpawnY=-1;
    public final boolean[][] sudokuFixed=new boolean[9][9];
    public int sudokuX=4,sudokuY=4;
    private int[][] sudokuSolution;
    public boolean sudokuConflict(int x,int y){int v=board[y][x];if(v==0)return false;for(int i=0;i<9;i++)if((i!=x&&board[y][i]==v)||(i!=y&&board[i][x]==v))return true;for(int j=y/3*3;j<y/3*3+3;j++)for(int i=x/3*3;i<x/3*3+3;i++)if((i!=x||j!=y)&&board[j][i]==v)return true;return false;}
    private void sudokuStart(){
        sudokuSolution=new int[9][9];var digits=new ArrayList<Integer>();var bands=new ArrayList<Integer>(List.of(0,1,2));var stacks=new ArrayList<Integer>(List.of(0,1,2));for(int i=1;i<=9;i++)digits.add(i);Collections.shuffle(digits,random);Collections.shuffle(bands,random);Collections.shuffle(stacks,random);
        var rows=new ArrayList<Integer>();var cols=new ArrayList<Integer>();for(int b:bands){var inner=new ArrayList<Integer>(List.of(0,1,2));Collections.shuffle(inner,random);for(int i:inner)rows.add(3*b+i);}for(int b:stacks){var inner=new ArrayList<Integer>(List.of(0,1,2));Collections.shuffle(inner,random);for(int i:inner)cols.add(3*b+i);}
        for(int y=0;y<9;y++)for(int x=0;x<9;x++)board[y][x]=sudokuSolution[y][x]=digits.get((rows.get(y)*3+rows.get(y)/3+cols.get(x))%9);
        var cells=new ArrayList<Integer>();for(int i=0;i<81;i++)cells.add(i);Collections.shuffle(cells,random);int removed=0;
        for(int at:cells){int v=board[at/9][at%9];board[at/9][at%9]=0;if(sudokuSolutions(board,2)!=1)board[at/9][at%9]=v;else if(++removed==43)break;}
        for(int y=0;y<9;y++)for(int x=0;x<9;x++)sudokuFixed[y][x]=board[y][x]!=0;
        score=(int)Arrays.stream(board).flatMapToInt(Arrays::stream).filter(v->v!=0).count();
    }
    private static int sudokuSolutions(int[][] b,int limit){int bx=-1,by=-1,best=10,mask=0;for(int y=0;y<9;y++)for(int x=0;x<9;x++)if(b[y][x]==0){int m=0;for(int v=1;v<=9;v++){boolean ok=true;for(int i=0;i<9;i++)if(b[y][i]==v||b[i][x]==v||b[y/3*3+i/3][x/3*3+i%3]==v){ok=false;break;}if(ok)m|=1<<v;}int n=Integer.bitCount(m);if(n<best){best=n;bx=x;by=y;mask=m;}if(n==0)return 0;}if(bx<0)return 1;int total=0;for(int v=1;v<=9;v++)if((mask&(1<<v))!=0){b[by][bx]=v;total+=sudokuSolutions(b,limit-total);b[by][bx]=0;if(total>=limit)return total;}return total;}
    private void sudokuEnter(int value){if(sudokuFixed[sudokuY][sudokuX])return;board[sudokuY][sudokuX]=value;score=0;boolean complete=true;for(int y=0;y<9;y++)for(int x=0;x<9;x++){if(board[y][x]!=0)score++;if(board[y][x]!=sudokuSolution[y][x])complete=false;}won=over=complete;}
    public long blockAt;public int[][] blockPlaced,blockCleared;
    private final Deque<Integer> snake=new ArrayDeque<>();
    private static final int[][][] SHAPES={{{1}},{{1,1}},{{1,1,1}},{{1,1},{1,1}},{{1,0},{1,1}},{{1},{1},{1}},{{1,1,1},{0,1,0}}};
    private static final int[][][] TETROMINO={{{1,1,1,1}},{{1,1},{1,1}},{{0,1,0},{1,1,1}},{{1,0,0},{1,1,1}},{{0,0,1},{1,1,1}},{{0,1,1},{1,1,0}},{{1,1,0},{0,1,1}}};
    public PhoneGame(Kind kind){this(kind,new Random());}
    public PhoneGame(Kind kind,Random random){
        this.kind=kind;this.random=random;dino=kind==Kind.DINO?new PhoneDino(random):null;
        width=switch(kind){case BLOCK->8;case TETRIS->10;case SNAKE->12;case MINES->9;case MERGE->4;case SUDOKU->9;case DINO,BIRD->10;case MATCH->7;case BUBBLES->9;};
        height=switch(kind){case BLOCK->8;case TETRIS,SNAKE->18;case MINES->12;case MERGE->4;case SUDOKU->9;case DINO,BIRD->9;case MATCH->7;case BUBBLES->8;};
        board=new int[height][width];opened=new boolean[height][width];flags=new boolean[height][width];
        if(kind==Kind.MERGE){mergeSpawn();mergeSpawn();}
        if(kind==Kind.SUDOKU)sudokuStart();
        if(kind==Kind.MATCH){lines=25;PhoneArcade.startMatch(this,random);}
        if(kind==Kind.BUBBLES){lines=30;arcadeX=width/2;PhoneArcade.startBubbles(this,random);}
        if(kind==Kind.BLOCK)refill();
        if(kind==Kind.TETRIS)spawn();
        if(kind==Kind.SNAKE){for(int x=4;x>=2;x--)snake.add(8*width+x);food();snakeBoard();}
    }
    public void tick(){
        if(paused||over)return;clock++;
        if(kind==Kind.DINO){dino.tick();score=dino.score;over=dino.over;}
        if(kind==Kind.BIRD)PhoneArcade.birdTick(this,random);
        if(kind==Kind.SNAKE&&clock%4==0)stepSnake();
        if(kind==Kind.TETRIS&&clock%Math.max(3,15-lines/4)==0)drop();
    }
    public void key(int key){
        if(over)return;if(key==80){paused=!paused;return;}if(paused)return;
        if(kind==Kind.DINO){if(key==32||key==265||key==87)dino.jump();if(key==264||key==83)dino.duck(true);}
        if(kind==Kind.BIRD && (key==32||key==265||key==87||key==257||key==335))PhoneArcade.flap(this);
        if(kind==Kind.MATCH||kind==Kind.BUBBLES){
            if(key==263||key==65)arcadeX=Math.max(0,arcadeX-1);
            if(key==262||key==68)arcadeX=Math.min(width-1,arcadeX+1);
            if(kind==Kind.MATCH){
                if(key==265||key==87)arcadeY=Math.max(0,arcadeY-1);
                if(key==264||key==83)arcadeY=Math.min(height-1,arcadeY+1);
                if(key==32||key==257||key==335)PhoneArcade.selectMatch(this,random);
            }else if(key==32||key==257||key==335||key==265)PhoneArcade.shoot(this,random);
        }
        if(kind==Kind.SUDOKU){if(key>=321&&key<=329)key-=272;if(key==320)key=48;if(key>=49&&key<=57)sudokuEnter(key-48);if(key==48||key==259||key==261)sudokuEnter(0);if(key==263||key==65)sudokuX=Math.max(0,sudokuX-1);if(key==262||key==68)sudokuX=Math.min(8,sudokuX+1);if(key==265||key==87)sudokuY=Math.max(0,sudokuY-1);if(key==264||key==83)sudokuY=Math.min(8,sudokuY+1);}
        if(kind==Kind.MERGE){if(key==263||key==65)mergeMove(0);if(key==262||key==68)mergeMove(1);if(key==265||key==87)mergeMove(2);if(key==264||key==83)mergeMove(3);}
        if(kind==Kind.SNAKE){int a=0,b=0;if(key==263||key==65)a=-1;if(key==262||key==68)a=1;if(key==265||key==87)b=-1;if(key==264||key==83)b=1;int[] last=turns.peekLast();int lx=last==null?dx:last[0],ly=last==null?dy:last[1];if((a!=0||b!=0)&&(a!=-lx||b!=-ly)&&(a!=lx||b!=ly)&&turns.size()<3)turns.addLast(new int[]{a,b});}
        if(kind==Kind.TETRIS){
            if(key==263||key==65)move(-1);if(key==262||key==68)move(1);
            if(key==265||key==87)rotate();if(key==264||key==83)drop();
            if(key==32){while(fits(piece,px,py+1)){py++;score++;}drop();}
        }
    }
    private void mergeSpawn(){List<Integer> empty=new ArrayList<>();for(int y=0;y<4;y++)for(int x=0;x<4;x++)if(board[y][x]==0)empty.add(y*4+x);if(empty.isEmpty())return;int at=empty.get(random.nextInt(empty.size()));board[at/4][at%4]=random.nextInt(10)==0?4:2;mergeSpawnX=at%4;mergeSpawnY=at/4;}
    private void mergeMove(int direction){
        boolean changed=false;var nextTiles=new ArrayList<TileMove>();
        for(int line=0;line<4;line++){
            int[] values=new int[4],positions=new int[4];int n=0;
            for(int i=0;i<4;i++){int y=direction<2?line:direction==2?i:3-i,x=direction<2?(direction==0?i:3-i):line;if(board[y][x]!=0){values[n]=board[y][x];positions[n++]=i;}}
            int[] result=new int[4];int at=0;
            for(int i=0;i<n;i++){
                int first=i,value=values[i];boolean merged=i+1<n&&value==values[i+1];if(merged){value*=2;score+=value;i++;if(value>=2048)won=true;}
                int ty=direction<2?line:direction==2?at:3-at,tx=direction<2?(direction==0?at:3-at):line;
                for(int j=first;j<=i;j++){int pos=positions[j],fy=direction<2?line:direction==2?pos:3-pos,fx=direction<2?(direction==0?pos:3-pos):line;nextTiles.add(new TileMove(values[j],fx,fy,tx,ty));}
                result[at++]=value;
            }
            for(int i=0;i<4;i++){int y=direction<2?line:direction==2?i:3-i,x=direction<2?(direction==0?i:3-i):line;changed|=board[y][x]!=result[i];board[y][x]=result[i];}
        }
        if(changed){mergeTiles.clear();mergeTiles.addAll(nextTiles);mergeSpawn();mergeAt=System.currentTimeMillis();}
        boolean possible=false;for(int y=0;y<4;y++)for(int x=0;x<4;x++)if(board[y][x]==0||(x<3&&board[y][x]==board[y][x+1])||(y<3&&board[y][x]==board[y+1][x]))possible=true;
        over=won||!possible;
    }
    public void click(int x,int y,boolean secondary){
        if(over||paused||x<0||x>=width||y<0||y>=height)return;
        if(!secondary&&kind==Kind.MATCH){arcadeX=x;arcadeY=y;PhoneArcade.selectMatch(this,random);}
        if(!secondary&&kind==Kind.BUBBLES){arcadeX=x;PhoneArcade.shoot(this,random);}
        if(kind==Kind.SUDOKU){sudokuX=x;sudokuY=y;if(secondary)sudokuEnter(0);}
        if(kind==Kind.BLOCK)place(x,y);
        if(kind==Kind.MINES){if(secondary){if(!opened[y][x])flags[y][x]=!flags[y][x];return;}reveal(x,y);}
    }
    public boolean fits(int[][] shape,int x,int y){
        if(shape==null)return false;
        for(int j=0;j<shape.length;j++)for(int i=0;i<shape[j].length;i++)if(shape[j][i]!=0){int xx=x+i,yy=y+j;if(xx<0||xx>=width||yy<0||yy>=height||board[yy][xx]!=0)return false;}
        return true;
    }
    private void refill(){for(int i=0;i<3;i++)tray[i]=SHAPES[random.nextInt(SHAPES.length)];selected=0;}
    private void place(int x,int y){
        var shape=tray[selected];if(!fits(shape,x,y))return;blockAt=System.currentTimeMillis();blockPlaced=new int[height][width];blockCleared=new int[height][width];
        for(int j=0;j<shape.length;j++)for(int i=0;i<shape[j].length;i++)if(shape[j][i]!=0){board[y+j][x+i]=selected+1;blockPlaced[y+j][x+i]=selected+1;score++;}
        tray[selected]=null;
        boolean[] rows=new boolean[height],cols=new boolean[width];int cleared=0;
        for(int j=0;j<height;j++){rows[j]=true;for(int v:board[j])if(v==0)rows[j]=false;if(rows[j])cleared++;}
        for(int i=0;i<width;i++){cols[i]=true;for(int j=0;j<height;j++)if(board[j][i]==0)cols[i]=false;if(cols[i])cleared++;}
        for(int j=0;j<height;j++)for(int i=0;i<width;i++)if(rows[j]||cols[i]){blockCleared[j][i]=board[j][i];board[j][i]=0;}
        score+=cleared*80;lines+=cleared;
        if(Arrays.stream(tray).allMatch(Objects::isNull))refill();
        for(int i=0;i<3;i++)if(tray[i]!=null){selected=i;break;}
        boolean possible=false;for(var s:tray)if(s!=null)for(int j=0;j<height;j++)for(int i=0;i<width;i++)if(fits(s,i,j))possible=true;
        over=!possible;
    }
    private void spawn(){piece=TETROMINO[random.nextInt(7)];px=width/2-piece[0].length/2;py=0;if(!fits(piece,px,py))over=true;}
    private void move(int step){if(fits(piece,px+step,py))px+=step;}
    private void rotate(){int h=piece.length,w=piece[0].length;int[][] r=new int[w][h];for(int y=0;y<h;y++)for(int x=0;x<w;x++)r[x][h-1-y]=piece[y][x];for(int shift:new int[]{0,-1,1,-2,2})if(fits(r,px+shift,py)){piece=r;px+=shift;return;}}
    private void drop(){
        if(fits(piece,px,py+1)){py++;return;}
        for(int y=0;y<piece.length;y++)for(int x=0;x<piece[y].length;x++)if(piece[y][x]!=0)board[py+y][px+x]=2;
        for(int y=height-1;y>=0;y--){boolean full=true;for(int v:board[y])if(v==0)full=false;if(full){for(int j=y;j>0;j--)board[j]=board[j-1].clone();board[0]=new int[width];score+=100;lines++;y++;}}
        spawn();
    }
    private void food(){List<Integer> free=new ArrayList<>();for(int i=0;i<width*height;i++)if(!snake.contains(i))free.add(i);if(free.isEmpty()){won=over=true;return;}food=free.get(random.nextInt(free.size()));}
    private void snakeBoard(){for(var row:board)Arrays.fill(row,0);for(int cell:snake)board[cell/width][cell%width]=1;if(!won)board[food/width][food%width]=3;}
    private void stepSnake(){
        if(!turns.isEmpty()){var turn=turns.removeFirst();dx=turn[0];dy=turn[1];}int head=snake.getFirst(),x=head%width+dx,y=head/width+dy,next=y*width+x;boolean eat=next==food;
        if(x<0||x>=width||y<0||y>=height||(snake.contains(next)&&(eat||next!=snake.getLast()))){over=true;return;}
        if(!eat)snake.removeLast();snake.addFirst(next);if(eat){score+=10;food();}snakeBoard();
    }
    private void seed(int safeX,int safeY){
        List<Integer> cells=new ArrayList<>();for(int y=0;y<height;y++)for(int x=0;x<width;x++)if(Math.abs(x-safeX)>1||Math.abs(y-safeY)>1)cells.add(y*width+x);
        Collections.shuffle(cells,random);for(int i=0;i<15;i++){int p=cells.get(i);board[p/width][p%width]=-1;}
        for(int y=0;y<height;y++)for(int x=0;x<width;x++)if(board[y][x]!=-1){int n=0;for(int j=Math.max(0,y-1);j<=Math.min(height-1,y+1);j++)for(int i=Math.max(0,x-1);i<=Math.min(width-1,x+1);i++)if(board[j][i]==-1)n++;board[y][x]=n;}
        seeded=true;
    }
    private void reveal(int x,int y){
        if(flags[y][x]||opened[y][x])return;if(!seeded)seed(x,y);
        if(board[y][x]==-1){over=true;return;}
        var queue=new ArrayDeque<Integer>();queue.add(y*width+x);
        while(!queue.isEmpty()){int cell=queue.removeFirst(),cx=cell%width,cy=cell/width;if(opened[cy][cx]||flags[cy][cx]||board[cy][cx]==-1)continue;opened[cy][cx]=true;score++;
            if(board[cy][cx]==0)for(int j=Math.max(0,cy-1);j<=Math.min(height-1,cy+1);j++)for(int i=Math.max(0,cx-1);i<=Math.min(width-1,cx+1);i++)if(!opened[j][i])queue.add(j*width+i);
        }
        if(score==width*height-15)won=over=true;
    }
}
