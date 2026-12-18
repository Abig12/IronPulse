package com.ironpulse.app.logic;

/**
 * A pose result in rotated image pixel coordinates. The rep counter and its tests
 * depend only on this class, not on Android or ML Kit.
 */
public final class PoseFrame {
    public static final int LANDMARK_COUNT = 33;
    public static final int LEFT_SHOULDER = 11;
    public static final int RIGHT_SHOULDER = 12;
    public static final int LEFT_ELBOW = 13;
    public static final int RIGHT_ELBOW = 14;
    public static final int LEFT_WRIST = 15;
    public static final int RIGHT_WRIST = 16;
    public static final int LEFT_HIP = 23;
    public static final int RIGHT_HIP = 24;
    public static final int LEFT_KNEE = 25;
    public static final int RIGHT_KNEE = 26;
    public static final int LEFT_ANKLE = 27;
    public static final int RIGHT_ANKLE = 28;

    public final float[] x;
    public final float[] y;
    public final float[] likelihood;
    public final long timestampMs;
    public final int imageWidth;
    public final int imageHeight;
    public final boolean hasPose;

    private PoseFrame(float[] x, float[] y, float[] likelihood, long timestampMs,
                      int imageWidth, int imageHeight, boolean hasPose) {
        this.x = x;
        this.y = y;
        this.likelihood = likelihood;
        this.timestampMs = timestampMs;
        this.imageWidth = imageWidth;
        this.imageHeight = imageHeight;
        this.hasPose = hasPose;
    }

    public static PoseFrame empty(long timestampMs) {
        return new PoseFrame(new float[LANDMARK_COUNT], new float[LANDMARK_COUNT],
                new float[LANDMARK_COUNT], timestampMs, 0, 0, false);
    }

    public static PoseFrame of(float[] x, float[] y, float[] likelihood, long timestampMs,
                               int imageWidth, int imageHeight) {
        if (x == null || y == null || likelihood == null
                || x.length != LANDMARK_COUNT || y.length != LANDMARK_COUNT
                || likelihood.length != LANDMARK_COUNT) {
            throw new IllegalArgumentException("A pose frame needs 33 landmarks.");
        }
        return new PoseFrame(x.clone(), y.clone(), likelihood.clone(), timestampMs,
                imageWidth, imageHeight, true);
    }

    public boolean visible(int index, float minLikelihood) {
        return hasPose && index >= 0 && index < LANDMARK_COUNT && likelihood[index] >= minLikelihood;
    }
}
