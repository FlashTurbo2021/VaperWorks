package com.createfly.vaporworks.client;

/** A clockwise dial against a fixed stop, with a spring-driven return. */
final class RotaryDial {
    static final int X = 111, Y = 105, RADIUS = 35;
    static final double STOP = 0.68;
    private static final double HOLE_RADIUS = 7;

    private int index = -1;
    private double startX, startY, lastAngle, rotation, returnFrom;
    private boolean moved, registerDigit;
    private long releasedAt, forwardTime, returnTime;

    static char digit(int index) {
        return (char) ('0' + (index + 1) % 10);
    }

    private static double travel(int index) {
        return 0.95 + index * 0.48;
    }

    static int holeX(int index, double angle) {
        return X + (int) Math.round(RADIUS * Math.cos(STOP - travel(index) + angle));
    }

    static int holeY(int index, double angle) {
        return Y + (int) Math.round(RADIUS * Math.sin(STOP - travel(index) + angle));
    }

    boolean busy() {
        return index >= 0;
    }

    boolean dragging() {
        return busy() && releasedAt == 0;
    }

    boolean press(double x, double y) {
        if (busy()) return false;
        for (int i = 0; i < 10; i++) {
            if (Math.hypot(x - holeX(i, 0), y - holeY(i, 0)) > HOLE_RADIUS) continue;
            index = i;
            startX = x;
            startY = y;
            lastAngle = Math.atan2(y - Y, x - X);
            return true;
        }
        return false;
    }

    void drag(double x, double y) {
        moved |= Math.hypot(x - startX, y - startY) > 3;
        if (Math.hypot(x - X, y - Y) < 12) return;
        double angle = Math.atan2(y - Y, x - X);
        double step = Math.IEEEremainder(angle - lastAngle, 2 * Math.PI);
        rotation = Math.clamp(rotation + step, 0, travel(index));
        lastAngle = angle;
    }

    void release(double x, double y, long now) {
        drag(x, y);
        double target = travel(index);
        registerDigit = !moved || rotation >= target - 0.32;
        returnFrom = moved ? rotation : target;
        forwardTime = moved ? 0 : 145;
        returnTime = 75 + Math.round(returnFrom * 64);
        releasedAt = now;
    }

    double angle(long now) {
        if (releasedAt == 0) return rotation;
        long elapsed = now - releasedAt;
        if (elapsed < forwardTime) return returnFrom * elapsed / forwardTime;
        double fraction = Math.clamp((double) (elapsed - forwardTime) / returnTime, 0, 1);
        return returnFrom * (1 - fraction);
    }

    char finish(long now) {
        if (releasedAt == 0 || now - releasedAt < forwardTime + returnTime) return 0;
        char result = registerDigit ? digit(index) : 0;
        cancel();
        return result;
    }

    void cancel() {
        index = -1;
        releasedAt = 0;
        rotation = 0;
        moved = false;
    }
}
