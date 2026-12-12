package com.createfly.vaporworks.client;

import com.createfly.vaporworks.PhoneLock;

enum PhoneFold {
    DUO(248, 444, 23, 0xb7b6c9),
    FLIP(236, 236, 16, 0x9683bb),
    FOLD(236, 394, 15, 0x8594a7);

    static final int DISPLAY_HEIGHT = 440;
    static final int HINGE_DURATION_MS = 420;
    static final int RETRACT_MS = 180;
    final int closedWidth, openWidth, radius, trim;

    PhoneFold(int closedWidth, int openWidth, int radius, int trim) {
        this.closedWidth = closedWidth;
        this.openWidth = openWidth;
        this.radius = radius;
        this.trim = trim;
    }

    static PhoneFold of(String device) {
        return switch (device) {
            case "handset_008" -> DUO;
            case "handset_009" -> FLIP;
            case "handset_010" -> FOLD;
            default -> null;
        };
    }

    float displayWidth(float openness) {
        return closedWidth+(openWidth-closedWidth)*openness;
    }

    float duoVisibleWidth(float openness) {
        float projection = leafProjection(openness);
        float half = openWidth / 2f;
        return projection > 0 ? half * (1 + projection) : half + (closedWidth - half) * -projection;
    }

    // Positive until the moving leaf is edge-on, then its outer face comes into view.
    static float leafProjection(float openness) {
        return -(float) Math.cos(Math.PI * openness);
    }

    static float hingeEase(double fraction) {
        float t = (float) Math.clamp(fraction, 0, 1);
        return t * t * (3 - 2 * t);
    }

    static float progress(long elapsed) {
        return PhoneLock.ease(elapsed / (double) HINGE_DURATION_MS);
    }
}
