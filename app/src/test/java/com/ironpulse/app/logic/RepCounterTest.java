package com.ironpulse.app.logic;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.ironpulse.app.model.Exercise;

import org.junit.Test;

public class RepCounterTest {
    private static final float VISIBLE = 0.95f;
    private static final float HIDDEN = 0.05f;
    private static final int IMAGE_W = 640;
    private static final int IMAGE_H = 480;

    // ----- pose builders -------------------------------------------------

    /** Simple mutable builder that keeps tests short and readable. */
    private static final class FrameMaker {
        final float[] x = new float[PoseFrame.LANDMARK_COUNT];
        final float[] y = new float[PoseFrame.LANDMARK_COUNT];
        final float[] likelihood = new float[PoseFrame.LANDMARK_COUNT];

        FrameMaker() {
            for (int i = 0; i < PoseFrame.LANDMARK_COUNT; i++) {
                likelihood[i] = HIDDEN;
            }
        }

        FrameMaker joint(int index, float px, float py) {
            return joint(index, px, py, VISIBLE);
        }

        FrameMaker joint(int index, float px, float py, float confidence) {
            x[index] = px;
            y[index] = py;
            likelihood[index] = confidence;
            return this;
        }

        PoseFrame at(long time) {
            return PoseFrame.of(x, y, likelihood, time, IMAGE_W, IMAGE_H);
        }
    }

    /** Push-up in side view: shoulder-hip-ankle horizontal, elbow angle varies. */
    private static FrameMaker pushUp(float elbowAngle) {
        double radians = Math.toRadians(elbowAngle);
        float wristX = 100f + (float) (60.0 * Math.sin(radians));
        float wristY = 150f - (float) (60.0 * Math.cos(radians));
        return new FrameMaker()
                .joint(PoseFrame.LEFT_SHOULDER, 100, 100)
                .joint(PoseFrame.LEFT_ELBOW, 100, 150)
                .joint(PoseFrame.LEFT_WRIST, wristX, wristY)
                .joint(PoseFrame.LEFT_HIP, 220, 100)
                .joint(PoseFrame.LEFT_KNEE, 270, 100)
                .joint(PoseFrame.LEFT_ANKLE, 320, 100);
    }

    /**
     * Push-up where the left side has a hidden elbow but a higher total confidence,
     * while the right side is complete with lower confidence.
     */
    private static FrameMaker pushUpWithHiddenLeftElbow(float elbowAngle) {
        double radians = Math.toRadians(elbowAngle);
        float leftWristX = 100f + (float) (60.0 * Math.sin(radians));
        float wristY = 150f - (float) (60.0 * Math.cos(radians));
        return new FrameMaker()
                .joint(PoseFrame.LEFT_SHOULDER, 100, 100, 0.95f)
                .joint(PoseFrame.LEFT_ELBOW, 100, 150, 0.05f)
                .joint(PoseFrame.LEFT_WRIST, leftWristX, wristY, 0.95f)
                .joint(PoseFrame.LEFT_HIP, 220, 100, 0.95f)
                .joint(PoseFrame.LEFT_ANKLE, 320, 100, 0.95f)
                .joint(PoseFrame.RIGHT_SHOULDER, 120, 100, 0.70f)
                .joint(PoseFrame.RIGHT_ELBOW, 120, 150, 0.70f)
                .joint(PoseFrame.RIGHT_WRIST, 120f + (leftWristX - 100f), wristY, 0.70f)
                .joint(PoseFrame.RIGHT_HIP, 240, 100, 0.70f)
                .joint(PoseFrame.RIGHT_ANKLE, 340, 100, 0.70f);
    }

    /** Pull-up side view: hands above the elbows for both hang and chin-over-bar. */
    private static FrameMaker pullUp(boolean hanging) {
        float elbowX = hanging ? 100f : 130f;
        float elbowY = hanging ? 70f : 115f;
        return new FrameMaker()
                .joint(PoseFrame.LEFT_SHOULDER, 100, 100)
                .joint(PoseFrame.LEFT_ELBOW, elbowX, elbowY)
                .joint(PoseFrame.LEFT_WRIST, 100, 40)
                .joint(PoseFrame.LEFT_HIP, 100, 220)
                .joint(PoseFrame.LEFT_KNEE, 100, 270)
                .joint(PoseFrame.LEFT_ANKLE, 100, 320);
    }

    /** Dips side view: shoulders stay above the hands. */
    private static FrameMaker dip(boolean support) {
        float elbowX = support ? 100f : 130f;
        float elbowY = support ? 132f : 125f;
        return new FrameMaker()
                .joint(PoseFrame.LEFT_SHOULDER, 100, 100)
                .joint(PoseFrame.LEFT_ELBOW, elbowX, elbowY)
                .joint(PoseFrame.LEFT_WRIST, 100, 160)
                .joint(PoseFrame.LEFT_HIP, 100, 220)
                .joint(PoseFrame.LEFT_KNEE, 100, 270)
                .joint(PoseFrame.LEFT_ANKLE, 100, 320);
    }

    /** Squat side view: standing tall or deep bottom with a vertical torso. */
    private static FrameMaker squat(boolean standing) {
        FrameMaker maker = new FrameMaker()
                .joint(PoseFrame.LEFT_SHOULDER, 100, 60)
                .joint(PoseFrame.LEFT_HIP, 100, 160);
        if (standing) {
            maker.joint(PoseFrame.LEFT_KNEE, 100, 250)
                    .joint(PoseFrame.LEFT_ANKLE, 100, 340);
        } else {
            maker.joint(PoseFrame.LEFT_KNEE, 170, 230)
                    .joint(PoseFrame.LEFT_ANKLE, 100, 270);
        }
        return maker;
    }

    /** Sit-up side view: lying flat or sitting up. */
    private static FrameMaker sitUp(boolean sitting) {
        FrameMaker maker = new FrameMaker();
        if (sitting) {
            maker.joint(PoseFrame.LEFT_SHOULDER, 100, 50)
                    .joint(PoseFrame.LEFT_HIP, 160, 150)
                    .joint(PoseFrame.LEFT_KNEE, 220, 110);
        } else {
            maker.joint(PoseFrame.LEFT_SHOULDER, 100, 100)
                    .joint(PoseFrame.LEFT_HIP, 220, 100)
                    .joint(PoseFrame.LEFT_KNEE, 280, 70);
        }
        return maker;
    }

    private static long feed(RepCounter counter, FrameMaker maker, long time, int frames, long stepMs) {
        long t = time;
        for (int i = 0; i < frames; i++) {
            counter.update(maker.at(t));
            t += stepMs;
        }
        return t;
    }

    // ----- tests ---------------------------------------------------------

    @Test
    public void angleMathIsCorrect() {
        assertEquals(90f, RepCounter.angleDeg(0, 0, 0, 10, 10, 10), 0.01f);
        assertEquals(180f, RepCounter.angleDeg(0, 0, 0, 10, 0, 20), 0.01f);
        assertEquals(0f, RepCounter.angleDeg(0, 30, 0, 10, 0, 20), 0.01f);
        assertEquals(45f, RepCounter.angleDeg(0, 0, 0, 10, 10, 0), 0.01f);
        assertTrue(Float.isNaN(RepCounter.angleDeg(0, 0, 0, 0, 10, 10)));
        assertEquals(0f, RepCounter.torsoAngle(100, 100, 200, 100), 0.01f);
        assertEquals(63.43f, RepCounter.torsoAngle(100, 50, 150, 150), 0.05f);
    }

    @Test
    public void pushUpCountsFullCyclesOnly() {
        RepCounter counter = new RepCounter(Exercise.PUSH_UP);
        long t = 0;
        t = feed(counter, pushUp(172f), t, 8, 80);
        assertEquals(0, counter.getReps());

        t = feed(counter, pushUp(68f), t, 8, 80);
        assertEquals("bent arms alone must not count", 0, counter.getReps());

        t = feed(counter, pushUp(172f), t, 8, 80);
        assertEquals(1, counter.getReps());

        t = feed(counter, pushUp(68f), t, 8, 80);
        t = feed(counter, pushUp(172f), t, 8, 80);
        assertEquals(2, counter.getReps());
    }

    @Test
    public void continuousTopPositionDoesNotDoubleCount() {
        RepCounter counter = new RepCounter(Exercise.PUSH_UP);
        long t = 0;
        t = feed(counter, pushUp(172f), t, 8, 80);
        t = feed(counter, pushUp(68f), t, 8, 80);
        t = feed(counter, pushUp(172f), t, 10, 80);
        assertEquals(1, counter.getReps());
        t = feed(counter, pushUp(172f), t, 40, 80);
        assertEquals(1, counter.getReps());
    }

    @Test
    public void standingArmCurlsDoNotCountAsPushUps() {
        RepCounter counter = new RepCounter(Exercise.PUSH_UP);
        long t = 0;
        for (int cycle = 0; cycle < 3; cycle++) {
            // Horizontal arm motion while the torso is upright.
            FrameMaker up = new FrameMaker()
                    .joint(PoseFrame.LEFT_SHOULDER, 100, 100)
                    .joint(PoseFrame.LEFT_ELBOW, 100, 150)
                    .joint(PoseFrame.LEFT_WRIST, 110, 90)
                    .joint(PoseFrame.LEFT_HIP, 100, 230)
                    .joint(PoseFrame.LEFT_ANKLE, 100, 330);
            FrameMaker down = new FrameMaker()
                    .joint(PoseFrame.LEFT_SHOULDER, 100, 100)
                    .joint(PoseFrame.LEFT_ELBOW, 100, 150)
                    .joint(PoseFrame.LEFT_WRIST, 152, 180)
                    .joint(PoseFrame.LEFT_HIP, 100, 230)
                    .joint(PoseFrame.LEFT_ANKLE, 100, 330);
            t = feed(counter, up, t, 8, 80);
            t = feed(counter, down, t, 8, 80);
        }
        assertEquals(0, counter.getReps());
        FrameMaker standing = new FrameMaker()
                .joint(PoseFrame.LEFT_SHOULDER, 100, 100)
                .joint(PoseFrame.LEFT_ELBOW, 100, 150)
                .joint(PoseFrame.LEFT_WRIST, 110, 90)
                .joint(PoseFrame.LEFT_HIP, 100, 230)
                .joint(PoseFrame.LEFT_ANKLE, 100, 330);
        RepCounter.Update update = counter.update(standing.at(t));
        assertFalse(update.poseValid);
        assertTrue(update.feedback.toLowerCase().contains("sideways") || update.feedback.toLowerCase().contains("level"));
    }

    @Test
    public void missingLandmarksAreRejected() {
        RepCounter counter = new RepCounter(Exercise.PUSH_UP);
        long t = 0;
        FrameMaker hiddenArm = new FrameMaker()
                .joint(PoseFrame.LEFT_SHOULDER, 100, 100)
                .joint(PoseFrame.LEFT_HIP, 220, 100)
                .joint(PoseFrame.LEFT_ANKLE, 320, 100);
        // Elbow and wrist stay at hidden likelihood.
        for (int i = 0; i < 12; i++) {
            RepCounter.Update update = counter.update(hiddenArm.at(t));
            assertFalse(update.poseValid);
            assertTrue(update.feedback.toLowerCase().contains("frame"));
            t += 80;
        }
        RepCounter.Update empty = counter.update(PoseFrame.empty(t));
        assertFalse(empty.poseValid);
        assertTrue(empty.feedback.toLowerCase().contains("no person"));
        assertEquals(0, counter.getReps());
    }

    @Test
    public void shortJitterAtTheBottomDoesNotCount() {
        RepCounter counter = new RepCounter(Exercise.PUSH_UP);
        long t = 0;
        t = feed(counter, pushUp(172f), t, 8, 80);
        for (int i = 0; i < 5; i++) {
            t = feed(counter, pushUp(68f), t, 2, 60);
            t = feed(counter, pushUp(172f), t, 2, 60);
        }
        assertEquals(0, counter.getReps());
    }

    @Test
    public void pullUpCountsHangToChinAndBack() {
        RepCounter counter = new RepCounter(Exercise.PULL_UP);
        long t = 0;
        t = feed(counter, pullUp(true), t, 8, 80);
        assertEquals(0, counter.getReps());
        t = feed(counter, pullUp(false), t, 8, 80);
        assertEquals("hanging to chin alone is not a rep", 0, counter.getReps());
        t = feed(counter, pullUp(true), t, 8, 80);
        assertEquals(1, counter.getReps());
        t = feed(counter, pullUp(false), t, 8, 80);
        t = feed(counter, pullUp(true), t, 8, 80);
        assertEquals(2, counter.getReps());
    }

    @Test
    public void pullUpWithHorizontalBodyIsRejected() {
        RepCounter counter = new RepCounter(Exercise.PULL_UP);
        long t = 0;
        for (int i = 0; i < 10; i++) {
            FrameMaker horizontal = new FrameMaker()
                    .joint(PoseFrame.LEFT_SHOULDER, 100, 100)
                    .joint(PoseFrame.LEFT_ELBOW, 150, 100)
                    .joint(PoseFrame.LEFT_WRIST, 190, 60)
                    .joint(PoseFrame.LEFT_HIP, 220, 100);
            RepCounter.Update update = counter.update(horizontal.at(t));
            assertFalse(update.poseValid);
            t += 80;
        }
        assertEquals(0, counter.getReps());
    }

    @Test
    public void dipsCountLowerAndPressBackUp() {
        RepCounter counter = new RepCounter(Exercise.DIPS);
        long t = 0;
        t = feed(counter, dip(true), t, 8, 80);
        t = feed(counter, dip(false), t, 8, 80);
        assertEquals(0, counter.getReps());
        t = feed(counter, dip(true), t, 8, 80);
        assertEquals(1, counter.getReps());
        t = feed(counter, dip(false), t, 8, 80);
        t = feed(counter, dip(true), t, 8, 80);
        assertEquals(2, counter.getReps());
    }

    @Test
    public void squatCountsStandToBottomAndBack() {
        RepCounter counter = new RepCounter(Exercise.SQUAT);
        long t = 0;
        t = feed(counter, squat(true), t, 8, 80);
        t = feed(counter, squat(false), t, 8, 80);
        assertEquals(0, counter.getReps());
        t = feed(counter, squat(true), t, 8, 80);
        assertEquals(1, counter.getReps());
        t = feed(counter, squat(false), t, 8, 80);
        t = feed(counter, squat(true), t, 8, 80);
        assertEquals(2, counter.getReps());
    }

    @Test
    public void sitUpCountsRiseAndIgnoresStayingUpright() {
        RepCounter counter = new RepCounter(Exercise.SIT_UP);
        long t = 0;
        // Starting upright must not count: the athlete must lie down first.
        t = feed(counter, sitUp(true), t, 10, 80);
        assertEquals(0, counter.getReps());

        t = feed(counter, sitUp(false), t, 8, 80);
        t = feed(counter, sitUp(true), t, 12, 80);
        assertEquals(1, counter.getReps());

        t = feed(counter, sitUp(true), t, 12, 80);
        assertEquals("staying upright must not add reps", 1, counter.getReps());

        t = feed(counter, sitUp(false), t, 8, 80);
        t = feed(counter, sitUp(true), t, 8, 80);
        assertEquals(2, counter.getReps());
    }

    @Test
    public void usesTheCompleteSideWhenTheOtherSideHasAHiddenJoint() {
        RepCounter counter = new RepCounter(Exercise.PUSH_UP);
        RepCounter.Update ready = counter.update(pushUpWithHiddenLeftElbow(172f).at(0));
        assertTrue("the complete right side must be used", ready.poseValid);

        long t = 80;
        t = feed(counter, pushUpWithHiddenLeftElbow(172f), t, 8, 80);
        t = feed(counter, pushUpWithHiddenLeftElbow(68f), t, 8, 80);
        assertEquals(0, counter.getReps());
        t = feed(counter, pushUpWithHiddenLeftElbow(172f), t, 8, 80);
        assertEquals(1, counter.getReps());
    }

    @Test
    public void resetClearsRepsAndMovementState() {
        RepCounter counter = new RepCounter(Exercise.PUSH_UP);
        long t = 0;
        t = feed(counter, pushUp(172f), t, 8, 80);
        t = feed(counter, pushUp(68f), t, 8, 80);
        t = feed(counter, pushUp(172f), t, 8, 80);
        assertEquals(1, counter.getReps());

        counter.reset();
        assertEquals(0, counter.getReps());
        // Bent arms right after reset cannot count until the top is shown first.
        t = feed(counter, pushUp(68f), t, 8, 80);
        t = feed(counter, pushUp(172f), t, 8, 80);
        assertEquals(0, counter.getReps());
    }

    @Test
    public void similarLookingExercisesStayIsolated() {
        RepCounter counter = new RepCounter(Exercise.PUSH_UP);
        long t = 0;
        // A perfect pull-up pose has a horizontal arm pattern but a vertical torso.
        // It must never increment the push-up counter.
        for (int cycle = 0; cycle < 2; cycle++) {
            t = feed(counter, pullUp(true), t, 8, 80);
            t = feed(counter, pullUp(false), t, 8, 80);
        }
        assertEquals(0, counter.getReps());
    }
}
