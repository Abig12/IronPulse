package com.ironpulse.app.camera;

import com.google.mlkit.vision.pose.Pose;
import com.google.mlkit.vision.pose.PoseLandmark;
import com.ironpulse.app.logic.PoseFrame;

/**
 * Converts ML Kit pose landmarks into the pure-Java PoseFrame format.
 * ML Kit returns positions in the rotated image buffer, so width and height are
 * swapped for 90/270 degree rotations.
 */
public final class PoseFrameMapper {
    private PoseFrameMapper() {
    }

    public static PoseFrame fromMlKit(Pose pose, int rawWidth, int rawHeight, int rotationDegrees,
                                      long timestampMs) {
        if (pose == null) {
            return PoseFrame.empty(timestampMs);
        }
        boolean swap = rotationDegrees == 90 || rotationDegrees == 270;
        int displayWidth = swap ? rawHeight : rawWidth;
        int displayHeight = swap ? rawWidth : rawHeight;

        float[] x = new float[PoseFrame.LANDMARK_COUNT];
        float[] y = new float[PoseFrame.LANDMARK_COUNT];
        float[] likelihood = new float[PoseFrame.LANDMARK_COUNT];
        for (int i = 0; i < PoseFrame.LANDMARK_COUNT; i++) {
            PoseLandmark landmark = pose.getPoseLandmark(i);
            if (landmark != null) {
                x[i] = landmark.getPosition().x;
                y[i] = landmark.getPosition().y;
                likelihood[i] = landmark.getInFrameLikelihood();
            }
        }
        return PoseFrame.of(x, y, likelihood, timestampMs, displayWidth, displayHeight);
    }
}
