package com.createfly.vaporworks;
import java.util.*;

public final class PhoneGameTest {
    private static int checks;
    private static void check(boolean ok,String why){checks++;if(!ok)throw new AssertionError(why);}
    private static void checkArcade() {
        var match = new PhoneGame(PhoneGame.Kind.MATCH, new Random(12));
        for (int y = 0; y < match.height; y++) {
            for (int x = 0; x < match.width; x++) match.board[y][x] = (x + y) % 5 + 1;
        }
        match.board[0][2] = 1;
        match.board[1][1] = 1;
        int original = Arrays.deepHashCode(match.board);
        match.click(5, 5, false);
        match.click(6, 5, false);
        check(Arrays.deepHashCode(match.board) == original && match.lines == 25, "Invalid swap is undone");
        match.click(1, 1, false);
        match.click(1, 0, false);
        check(match.score >= 30 && match.lines == 24, "Three matching gems clear and consume one move");

        var bubbles = new PhoneGame(PhoneGame.Kind.BUBBLES, new Random(13));
        for (var row : bubbles.board) Arrays.fill(row, 0);
        bubbles.board[0][0] = bubbles.board[0][1] = 2;
        bubbles.board[1][1] = 3;
        bubbles.arcadeSelected = 2;
        bubbles.arcadeX = 0;
        bubbles.key(32);
        check(bubbles.over && bubbles.won && bubbles.score == 40, "Matching bubbles clear and detached bubbles fall");

        var bird = new PhoneGame(PhoneGame.Kind.BIRD, new Random(14));
        double altitude = bird.birdY;
        bird.tick();
        check(bird.birdY == altitude, "Bird waits for the first input");
        bird.key(32);
        bird.tick();
        check(bird.birdY < altitude, "Bird rises when the player flaps");
        for (int i = 0; i < 80; i++) bird.tick();
        check(bird.over && bird.score == 0, "Falling ends the run without adding points");
    }

    public static void main(String[] args){
        checkArcade();
        var dino=new PhoneGame(PhoneGame.Kind.DINO,new Random(1));
        for(int i=0;i<30;i++)dino.tick();check(dino.dino.frames==0&&dino.score==0,"Dino waits for input");
        dino.key(32);dino.tick();check(dino.dino.y>0,"Dino jumps");
        double velocity=dino.dino.velocity;dino.key(32);check(dino.dino.velocity==velocity,"No double jump");
        dino.key(80);int frames=dino.dino.frames;dino.tick();check(dino.dino.frames==frames,"Pause freezes time");
        dino.key(80);for(int i=0;i<16;i++)dino.tick();check(dino.dino.y==0,"Runner lands on ground");
        check(dino.score==0&&dino.dino.seconds()>0,"Time does not award points");
        dino.dino.hazards.clear();dino.dino.hazards.add(new PhoneDino.Hazard(47,0,1,105,200));dino.tick();check(dino.over&&dino.score==0,"Collision does not award point");
        var avoid=new PhoneGame(PhoneGame.Kind.DINO,new Random(2));avoid.key(32);avoid.dino.y=65;
        avoid.dino.hazards.add(new PhoneDino.Hazard(38,0,1,105,200));avoid.tick();check(avoid.score==1&&!avoid.over,"One passed obstacle gives one point");
        avoid.tick();check(avoid.score==1,"Passed obstacle scores once");
        var shortJump=new PhoneGame(PhoneGame.Kind.DINO,new Random(3));shortJump.key(32);shortJump.tick();shortJump.dino.releaseJump();shortJump.tick();check(shortJump.dino.velocity<=5,"Early release shortens jump");
        shortJump.dino.duck(true);shortJump.tick();check(shortJump.dino.velocity<0,"Down accelerates landing");
        var crouch=new PhoneGame(PhoneGame.Kind.DINO,new Random(4));crouch.dino.started=true;crouch.key(264);check(crouch.dino.ducking,"Down crouches");crouch.dino.duck(false);check(!crouch.dino.ducking,"Release stands up");


        var block=new PhoneGame(PhoneGame.Kind.BLOCK,new Random(1));
        block.tray[0]=new int[][]{{1}};for(int i=0;i<8;i++){block.board[0][i]=1;block.board[i][0]=1;}block.board[0][0]=0;
        block.click(0,0,false);check(block.lines==2,"A move clears intersecting full row and column together");
        check(Arrays.stream(block.board[0]).sum()==0&&block.board[7][0]==0,"Both cleared lines leave no cells");
        check(Arrays.stream(block.blockCleared).flatMapToInt(Arrays::stream).filter(v->v!=0).count()==15&&Arrays.stream(block.blockPlaced).flatMapToInt(Arrays::stream).filter(v->v!=0).count()==1,"Animation captures intersecting cells once");
        int score=block.score;block.click(-1,0,false);check(block.score==score,"Invalid placement cannot score");
        var tetris=new PhoneGame(PhoneGame.Kind.TETRIS,new Random(1));
        tetris.piece=new int[][]{{1,1,1,1}};tetris.px=3;tetris.py=tetris.height-1;
        Arrays.fill(tetris.board[tetris.height-1],1);for(int i=3;i<7;i++)tetris.board[tetris.height-1][i]=0;
        tetris.key(32);check(tetris.lines==1&&tetris.score==100,"Hard drop locks and clears a complete row");
        check(Arrays.stream(tetris.board[tetris.height-1]).sum()==0,"Tetris shifts the empty row down");
        tetris.paused=true;int y=tetris.py;tetris.key(264);for(int i=0;i<30;i++)tetris.tick();check(tetris.py==y,"Pause stops keyboard and gravity");
        var snake=new PhoneGame(PhoneGame.Kind.SNAKE,new Random(2));snake.key(263);for(int i=0;i<4;i++)snake.tick();
        check(!snake.over&&snake.board[8][5]==1,"Snake cannot reverse directly into itself");
        snake.key(265);for(int i=0;i<4;i++)snake.tick();check(snake.board[7][5]==1,"Snake accepts a perpendicular turn");
        snake.key(262);snake.key(265);for(int i=0;i<8;i++)snake.tick();check(snake.board[6][6]==1,"Two rapid turns execute on successive ticks");
        for(int i=0;i<100;i++)snake.tick();check(snake.over,"Snake wall collision ends the game");
        for(int seed=0;seed<30;seed++){
            var mines=new PhoneGame(PhoneGame.Kind.MINES,new Random(seed));mines.click(4,5,false);
            check(mines.board[5][4]==0&&mines.opened[5][4]&&!mines.over,"First mine move always opens a safe clearing");
            long count=Arrays.stream(mines.board).flatMapToInt(Arrays::stream).filter(v->v==-1).count();check(count==15,"Mine count remains exact");
            for(int j=0;j<mines.height;j++)for(int i=0;i<mines.width;i++)if(mines.board[j][i]!=-1)mines.click(i,j,false);
            check(mines.over&&mines.won,"Revealing every safe cell wins");
        }
        var mine=new PhoneGame(PhoneGame.Kind.MINES,new Random(2));mine.click(4,5,false);
        outer:for(int j=0;j<mine.height;j++)for(int i=0;i<mine.width;i++)if(mine.board[j][i]==-1){mine.click(i,j,true);mine.click(i,j,false);check(!mine.over,"Flag blocks accidental reveal");mine.click(i,j,true);mine.click(i,j,false);break outer;}
        check(mine.over&&!mine.won,"Opening a mine loses");
        mine.key(80);check(!mine.paused,"Pause cannot replace the game over screen");
        check(PhoneLock.accepts(PhoneLock.hash("0481"),"0481"),"PIN accepts the configured four digits including leading zero");
        check(!PhoneLock.accepts(PhoneLock.hash("0481"),"481"),"PIN rejects fewer digits");
        check(!PhoneLock.accepts(PhoneLock.hash("0481"),"0482"),"PIN rejects a different code");
        check(!PhoneLock.accepts("",""),"Empty PIN does not authenticate");
        check(PhoneLock.hash("12345").isEmpty()&&PhoneLock.hash("a234").isEmpty(),"Only four digit PINs can be stored");
        check(PhoneLock.ease(-1)==0&&PhoneLock.ease(2)==1,"Animation clamps at both ends");
        check(PhoneLock.ease(.5)>.5&&PhoneLock.ease(.3)<PhoneLock.ease(.6),"Animation decelerates monotonically");
        check(PhoneHomeLayout.migrateSlot(8)==16&&PhoneHomeLayout.migrateSlot(4)==12&&PhoneHomeLayout.migrateSlot(12)==28,"Old launcher positions migrate without losing page or dock");
        var slots=new LinkedHashMap<String,Integer>();PhoneHomeLayout.ensure(slots,List.of("max","market","snake"));
        PhoneHomeLayout.move(slots,"snake",2000);check(PhoneHomeLayout.pages(slots)==101,"Launcher supports sparse pages beyond a fixed limit");
        int old=slots.get("max");PhoneHomeLayout.move(slots,"max",slots.get("market"));check(slots.get("market")==old,"Dropping on an occupied slot swaps icons");
        int beforeDock=slots.get("max");PhoneHomeLayout.move(slots,"max",16);
        check(slots.get("max")==16,"Launcher icon can move into dock");
        PhoneHomeLayout.move(slots,"max",beforeDock);
        check(slots.get("max")==beforeDock,"Dock icon can move back to grid");
        slots.put("duplicate",slots.get("max"));PhoneHomeLayout.ensure(slots,List.of("max","market","snake","duplicate"));check(new HashSet<>(slots.values()).size()==4,"Layout repairs duplicate slots");
        PhoneHomeLayout.ensure(slots,List.of("max","market"));check(!slots.containsKey("snake"),"Uninstall removes the launcher icon");
        var merge=new PhoneGame(PhoneGame.Kind.MERGE,new Random(3));
        check(Arrays.stream(merge.board).flatMapToInt(Arrays::stream).filter(v->v!=0).count()==2,"2048 starts with two tiles");
        for(var row:merge.board)Arrays.fill(row,0);merge.board[0]=new int[]{2,2,2,2};merge.key(263);
        check(merge.board[0][0]==4&&merge.board[0][1]==4&&merge.score==8,"2048 merges each tile only once per move");
        for(var row:merge.board)Arrays.fill(row,0);merge.board[0][0]=2;int before=Arrays.deepHashCode(merge.board);merge.key(263);
        check(Arrays.deepHashCode(merge.board)==before,"2048 invalid move does not spawn a tile");
        merge.board[0][0]=1024;merge.board[0][1]=1024;merge.key(263);check(merge.won&&merge.over,"2048 reports a winning merge");
        merge=new PhoneGame(PhoneGame.Kind.MERGE,new Random(4));for(int j=0;j<4;j++)for(int i=0;i<4;i++)merge.board[j][i]=(i+j)%2==0?2:4;merge.key(263);check(merge.over&&!merge.won,"2048 ends when no legal move remains");
        for(int direction:new int[]{263,262,265,264}){
            var animated=new PhoneGame(PhoneGame.Kind.MERGE,new Random(8));for(var row:animated.board)Arrays.fill(row,0);
            boolean horizontal=direction==263||direction==262;for(int i=0;i<4;i++)animated.board[horizontal?0:i][horizontal?i:0]=2;
            animated.key(direction);check(animated.mergeTiles.size()==4&&animated.mergeAt>0,"2048 animation keeps all four sources");
            var sums=new HashMap<Integer,Integer>();for(var move:animated.mergeTiles)sums.merge(move.toY()*4+move.toX(),move.value(),Integer::sum);
            check(sums.size()==2&&sums.values().stream().allMatch(v->v==4),"2048 animation has two independently merged destinations");
            for(var entry:sums.entrySet())check(animated.board[entry.getKey()/4][entry.getKey()%4]==entry.getValue(),"Animation destinations match settled tiles");
            check(!sums.containsKey(animated.mergeSpawnY*4+animated.mergeSpawnX),"Spawn animation uses a newly empty cell");
        }
        for(int seed=0;seed<12;seed++){
            var sudoku=new PhoneGame(PhoneGame.Kind.SUDOKU,new Random(seed));int[][] puzzle=Arrays.stream(sudoku.board).map(int[]::clone).toArray(int[][]::new);
            var solutions=new ArrayList<int[][]>();solveSudoku(puzzle,solutions);
            check(solutions.size()==1,"Generated Sudoku has exactly one solution");
            int givens=0;for(int j=0;j<9;j++)for(int i=0;i<9;i++)if(sudoku.sudokuFixed[j][i]){givens++;int v=sudoku.board[j][i];sudoku.click(i,j,false);sudoku.key(49+v%9);check(sudoku.board[j][i]==v,"Sudoku clues cannot be edited");}
            check(givens>=38&&givens<50,"Sudoku has a playable number of clues");
            outer:for(int j=0;j<9;j++)for(int i=0;i<9;i++)if(!sudoku.sudokuFixed[j][i]){
                sudoku.click(i,j,false);int conflict=sudoku.board[j][(i+1)%9];if(conflict==0)conflict=solutions.getFirst()[j][(i+1)%9];sudoku.key(48+conflict);sudoku.key(259);check(sudoku.board[j][i]==0,"Sudoku supports erasing a move");
                sudoku.key(329);check(sudoku.board[j][i]==9,"Sudoku accepts NumPad digits");sudoku.key(320);check(sudoku.board[j][i]==0,"Sudoku accepts NumPad erase");
                sudoku.key(80);sudoku.key(49);check(sudoku.board[j][i]==0,"Sudoku pause blocks entry");sudoku.key(80);break outer;
            }
            int[][] solved=solutions.getFirst();for(int j=0;j<9;j++)for(int i=0;i<9;i++)if(!sudoku.sudokuFixed[j][i]){sudoku.click(i,j,false);sudoku.key(48+solved[j][i]);}
            check(sudoku.over&&sudoku.won&&sudoku.score==81,"Solving all Sudoku cells wins");
        }
        System.out.println("Phone games and launcher: "+checks+" checks passed");
    }
    private static void solveSudoku(int[][] board,List<int[][]> solutions){
        if(solutions.size()>1)return;
        for(int y=0;y<9;y++)for(int x=0;x<9;x++)if(board[y][x]==0){
            Set<Integer> used=new HashSet<>();for(int k=0;k<9;k++){used.add(board[y][k]);used.add(board[k][x]);}for(int j=y/3*3;j<y/3*3+3;j++)for(int i=x/3*3;i<x/3*3+3;i++)used.add(board[j][i]);
            for(int value=1;value<=9;value++)if(!used.contains(value)){board[y][x]=value;solveSudoku(board,solutions);board[y][x]=0;if(solutions.size()>1)return;}return;
        }
        solutions.add(Arrays.stream(board).map(int[]::clone).toArray(int[][]::new));
    }

}
