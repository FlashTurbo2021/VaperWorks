package com.createfly.vaporworks;

import java.util.ArrayDeque;
import java.util.Random;

/** Rules for the three standalone phone arcade games. */
final class PhoneArcade {
    private static final int COLORS = 5;
    private static final int BUBBLE_ROWS = 8;
    private static final int BUBBLE_COLUMNS = 9;
    private static final int[][] NEIGHBORS = {{1,0},{-1,0},{0,1},{0,-1}};

    private PhoneArcade() {}

    static void startMatch(PhoneGame game, Random random) {
        do {
            for (int y = 0; y < game.height; y++) {
                for (int x = 0; x < game.width; x++) {
                    int color;
                    do {
                        color = color(random);
                    } while (x >= 2 && game.board[y][x-1] == color && game.board[y][x-2] == color
                            || y >= 2 && game.board[y-1][x] == color && game.board[y-2][x] == color);
                    game.board[y][x] = color;
                }
            }
        } while (!hasMove(game));
    }

    static void selectMatch(PhoneGame game, Random random) {
        int x = game.arcadeX, y = game.arcadeY;
        int cell = y * game.width + x, first = game.arcadeSelected;
        game.arcadeSelected = first == cell ? -1 : cell;
        if (first < 0 || first == cell) return;
        int oldX = first % game.width, oldY = first / game.width;
        if (Math.abs(oldX-x) + Math.abs(oldY-y) != 1) return;
        swap(game.board, oldX, oldY, x, y);
        boolean[][] marked = matches(game);
        if (marked == null) {
            swap(game.board, oldX, oldY, x, y);
            return;
        }
        game.arcadeSelected = -1;
        int multiplier = 1;
        do {
            for (int col = 0; col < game.width; col++) {
                int dest = game.height - 1;
                for (int row = game.height - 1; row >= 0; row--) {
                    if (marked[row][col]) game.score += 10 * multiplier;
                    else game.board[dest--][col] = game.board[row][col];
                }
                while (dest >= 0) game.board[dest--][col] = color(random);
            }
            multiplier++;
            marked = matches(game);
        } while (marked != null);
        game.over = --game.lines == 0;
        if (!game.over && !hasMove(game)) startMatch(game, random);
    }

    private static boolean[][] matches(PhoneGame game) {
        boolean[][] marked = null;
        for (int y = 0; y < game.height; y++) {
            for (int x = 0; x < game.width; x++) {
                int value = game.board[y][x];
                if (y + 2 < game.height && game.board[y+1][x] == value && game.board[y+2][x] == value) {
                    if (marked == null) marked = new boolean[game.height][game.width];
                    marked[y][x] = marked[y+1][x] = marked[y+2][x] = true;
                }
                if (x + 2 < game.width && game.board[y][x+1] == value && game.board[y][x+2] == value) {
                    if (marked == null) marked = new boolean[game.height][game.width];
                    marked[y][x] = marked[y][x+1] = marked[y][x+2] = true;
                }
            }
        }
        return marked;
    }

    private static boolean hasMove(PhoneGame game) {
        for (int y = 0; y < game.height; y++) for (int x = 0; x < game.width; x++) {
            if (x + 1 < game.width && makesMatch(game,x,y,x+1,y)) return true;
            if (y + 1 < game.height && makesMatch(game,x,y,x,y+1)) return true;
        }
        return false;
    }

    private static boolean makesMatch(PhoneGame game, int x, int y, int toX, int toY) {
        if (game.board[y][x] == game.board[toY][toX]) return false;
        swap(game.board,x,y,toX,toY);
        boolean match = matches(game) != null;
        swap(game.board,x,y,toX,toY);
        return match;
    }

    private static void swap(int[][] field, int x, int y, int toX, int toY) {
        int color = field[y][x];
        field[y][x] = field[toY][toX];
        field[toY][toX] = color;
    }

    static void startBubbles(PhoneGame game, Random random) {
        for (int y = 0; y < 4; y++) {
            for (int x = 0; x < BUBBLE_COLUMNS; x++) {
                game.board[y][x] = x > 0 && random.nextBoolean() ? game.board[y][x-1] : color(random);
            }
        }
        nextBubble(game, random);
    }

    static void shoot(PhoneGame game, Random random) {
        int column = game.arcadeX, landed = BUBBLE_ROWS - 1;
        while (landed >= 0 && game.board[landed][column] == 0) landed--;
        if (landed == BUBBLE_ROWS - 1) return;
        game.board[++landed][column] = game.arcadeSelected;
        var group = new ArrayDeque<Integer>();
        boolean[][] matched = new boolean[BUBBLE_ROWS][BUBBLE_COLUMNS];
        visit(game, matched, group, column, landed);
        int size = grow(game, matched, group, game.arcadeSelected);
        if (size >= 3) {
            clear(game, matched, true);
            boolean[][] attached = new boolean[BUBBLE_ROWS][BUBBLE_COLUMNS];
            for (int x = 0; x < BUBBLE_COLUMNS; x++) visit(game, attached, group, x, 0);
            grow(game, attached, group, 0);
            clear(game, attached, false);
        }
        game.over = --game.lines == 0 || landed == BUBBLE_ROWS - 1 && game.board[landed][column] != 0;
        nextBubble(game, random);
    }

    private static void visit(PhoneGame game, boolean[][] seen, ArrayDeque<Integer> queue, int x, int y) {
        if (game.board[y][x] == 0 || seen[y][x]) return;
        seen[y][x] = true;
        queue.add(y * BUBBLE_COLUMNS + x);
    }

    private static int grow(PhoneGame game, boolean[][] seen, ArrayDeque<Integer> queue, int color) {
        int count = 0;
        while (!queue.isEmpty()) {
            int cell = queue.removeFirst();
            count++;
            for (var delta : NEIGHBORS) {
                int x = cell % BUBBLE_COLUMNS + delta[0], y = cell / BUBBLE_COLUMNS + delta[1];
                if (x >= 0 && x < BUBBLE_COLUMNS && y >= 0 && y < BUBBLE_ROWS
                        && (color == 0 || game.board[y][x] == color)) visit(game, seen, queue, x, y);
            }
        }
        return count;
    }

    private static void clear(PhoneGame game, boolean[][] marked, boolean removeMarked) {
        for (int y = 0; y < BUBBLE_ROWS; y++) for (int x = 0; x < BUBBLE_COLUMNS; x++) {
            if (game.board[y][x] != 0 && marked[y][x] == removeMarked) {
                game.board[y][x] = 0;
                game.score += 10;
            }
        }
    }

    private static void nextBubble(PhoneGame game, Random random) {
        int mask = 0;
        for (int[] row : game.board) for (int color : row) if (color > 0) mask |= 1 << color;
        if (mask == 0) {
            game.won = game.over = true;
            return;
        }
        do {
            game.arcadeSelected = color(random);
        } while ((mask & (1 << game.arcadeSelected)) == 0);
    }

    private static int color(Random random) { return 1 + random.nextInt(COLORS); }

    static void flap(PhoneGame game) {
        game.birdStarted = true;
        game.birdVelocity = -.046;
    }

    static void birdTick(PhoneGame game, Random random) {
        if (!game.birdStarted) return;
        game.birdPreviousY = game.birdY;
        game.gatePreviousX = game.gateX;
        game.birdFrameAt = System.nanoTime();
        game.birdVelocity += .0055;
        game.birdY += game.birdVelocity;
        double speed = .022 + Math.min(.013, game.score * .00065);
        game.gateX -= speed;
        if (game.birdY < .055 || game.birdY > .945
                || game.gateX < .285 && game.gateX + .16 > .185
                && Math.abs(game.birdY-game.gateY) > .155) {
            game.over = true;
            return;
        }
        if (game.gatePreviousX + .16 >= .185 && game.gateX + .16 < .185) game.score++;
        if (game.gateX < -.16) {
            game.gatePreviousX = game.gateX = 1;
            game.gateY = .28 + random.nextDouble() * .44;
        }
    }
}
