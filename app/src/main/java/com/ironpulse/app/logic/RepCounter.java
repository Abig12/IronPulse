package com.ironpulse.app.logic;

import com.ironpulse.app.model.Exercise;

/**
 * Counts repetitions from pose landmarks with joint-angle hysteresis, smoothing and
 * frame holds. It is deliberately conservative: it needs a clear top and bottom
 * position, so camera noise does not create reps.
 */
public final class RepCounter {
    private enum Kind { FLEXION, SIT_UP }

    private static final int WAIT = 0;
    private static final int UP = 1;
    private static final int DOWN = 2;

    private static final int HOLD_FRAMES = 3;
    private static final int RESET_AFTER_INVALID_FRAMES = 8;
    private static final float SMOOTHING = 0.65f;
    private static final long COOLDOWN_MS = 500L;
    private static final float MIN_JOINT_LIKELIHOOD = 0.45f;

    private final Exercise exercise;
    private final Kind kind;
    private final float upThreshold;
    private final float downThreshold;

    private int reps;
    private int state = WAIT;
    private int transitionFrames;
    private int invalidFrames;
    private int lastSide = -1;
    private float smoothedAngle = Float.NaN;
    private long lastCountAt = Long.MIN_VALUE / 4;

    public RepCounter(Exercise exercise) {
        this.exercise = exercise;
        switch (exercise) {
            case PUSH_UP:
                kind = Kind.FLEXION;
                upThreshold = 150f;
                downThreshold = 100f;
                break;
            case PULL_UP:
                kind = Kind.FLEXION;
                upThreshold = 150f;
                downThreshold = 100f;
                break;
            case DIPS:
                kind = Kind.FLEXION;
                upThreshold = 150f;
                downThreshold = 95f;
                break;
            case SQUAT:
                kind = Kind.FLEXION;
                upThreshold = 155f;
                downThreshold = 100f;
                break;
            case SIT_UP:
            default:
                kind = Kind.SIT_UP;
                upThreshold = 55f;
                downThreshold = 38f;
                break;
        }
    }

    public static final class Update {
        public final int reps;
        public final boolean repCounted;
        public final String feedback;
        public final boolean poseValid;
        public final float angle;

        Update(int reps, boolean repCounted, String feedback, boolean poseValid, float angle) {
            this.reps = reps;
            this.repCounted = repCounted;
            this.feedback = feedback;
            this.poseValid = poseValid;
            this.angle = angle;
        }
    }

    public int getReps() {
        return reps;
    }

    public Exercise getExercise() {
        return exercise;
    }

    /** Clears reps and all movement state. */
    public void reset() {
        reps = 0;
        state = WAIT;
        transitionFrames = 0;
        invalidFrames = 0;
        lastSide = -1;
        smoothedAngle = Float.NaN;
        lastCountAt = Long.MIN_VALUE / 4;
    }

    /** Clears movement state but keeps the rep count. */
    public void resetMovement() {
        state = WAIT;
        transitionFrames = 0;
        smoothedAngle = Float.NaN;
        lastSide = -1;
    }

    public Update update(PoseFrame frame) {
        long timestamp = frame == null ? 0L : frame.timestampMs;
        if (frame == null || !frame.hasPose) {
            return invalid(0L, "No person found. Step into the frame.");
        }

        int side = chooseSide(frame);
        int shoulder = side == 0 ? PoseFrame.LEFT_SHOULDER : PoseFrame.RIGHT_SHOULDER;
        int hip = side == 0 ? PoseFrame.LEFT_HIP : PoseFrame.RIGHT_HIP;

        if (kind == Kind.SIT_UP) {
            if (!frame.visible(shoulder, MIN_JOINT_LIKELIHOOD) || !frame.visible(hip, MIN_JOINT_LIKELIHOOD)) {
                return invalid(timestamp, "Move back — keep your shoulders and hips in frame.");
            }
        } else if (exercise == Exercise.SQUAT) {
            int knee = side == 0 ? PoseFrame.LEFT_KNEE : PoseFrame.RIGHT_KNEE;
            int ankle = side == 0 ? PoseFrame.LEFT_ANKLE : PoseFrame.RIGHT_ANKLE;
            if (!frame.visible(shoulder, MIN_JOINT_LIKELIHOOD) || !frame.visible(hip, MIN_JOINT_LIKELIHOOD)
                    || !frame.visible(knee, MIN_JOINT_LIKELIHOOD) || !frame.visible(ankle, MIN_JOINT_LIKELIHOOD)) {
                return invalid(timestamp, "Move back — keep your head, hips, knees and feet in frame.");
            }
        } else {
            int elbow = side == 0 ? PoseFrame.LEFT_ELBOW : PoseFrame.RIGHT_ELBOW;
            int wrist = side == 0 ? PoseFrame.LEFT_WRIST : PoseFrame.RIGHT_WRIST;
            boolean enough = frame.visible(shoulder, MIN_JOINT_LIKELIHOOD)
                    && frame.visible(elbow, MIN_JOINT_LIKELIHOOD)
                    && frame.visible(wrist, MIN_JOINT_LIKELIHOOD);
            if (exercise == Exercise.PUSH_UP) {
                int ankle = side == 0 ? PoseFrame.LEFT_ANKLE : PoseFrame.RIGHT_ANKLE;
                enough = enough && frame.visible(hip, MIN_JOINT_LIKELIHOOD)
                        && frame.visible(ankle, MIN_JOINT_LIKELIHOOD);
            } else {
                enough = enough && frame.visible(hip, MIN_JOINT_LIKELIHOOD);
            }
            if (!enough) {
                return invalid(timestamp, "Move back — keep your arms, shoulders and hips in frame.");
            }
        }

        float sx = frame.x[shoulder];
        float sy = frame.y[shoulder];
        float hx = frame.x[hip];
        float hy = frame.y[hip];

        float rawAngle;
        if (kind == Kind.SIT_UP) {
            rawAngle = torsoAngle(sx, sy, hx, hy);
        } else if (exercise == Exercise.SQUAT) {
            int knee = side == 0 ? PoseFrame.LEFT_KNEE : PoseFrame.RIGHT_KNEE;
            int ankle = side == 0 ? PoseFrame.LEFT_ANKLE : PoseFrame.RIGHT_ANKLE;
            rawAngle = angleDeg(frame.x[hip], frame.y[hip], frame.x[knee], frame.y[knee],
                    frame.x[ankle], frame.y[ankle]);
        } else {
            int elbow = side == 0 ? PoseFrame.LEFT_ELBOW : PoseFrame.RIGHT_ELBOW;
            int wrist = side == 0 ? PoseFrame.LEFT_WRIST : PoseFrame.RIGHT_WRIST;
            rawAngle = angleDeg(frame.x[shoulder], frame.y[shoulder], frame.x[elbow], frame.y[elbow],
                    frame.x[wrist], frame.y[wrist]);
        }
        if (Float.isNaN(rawAngle)) {
            return invalid(timestamp, "Hold still. I cannot read that joint.");
        }

        if (!orientationOkay(frame, shoulder, hip, side)) {
            return invalid(timestamp, exercise == Exercise.PUSH_UP
                    ? "Turn sideways to the camera and keep your body level."
                    : exercise == Exercise.SIT_UP
                    ? "Lie flat, then sit up toward your knees."
                    : "Turn sideways so the camera sees your full body.");
        }

        invalidFrames = 0;
        if (Float.isNaN(smoothedAngle) || side != lastSide) {
            smoothedAngle = rawAngle;
        } else {
            smoothedAngle += SMOOTHING * (rawAngle - smoothedAngle);
        }
        lastSide = side;

        boolean counted = false;
        if (kind == Kind.SIT_UP) {
            if (state == WAIT) {
                if (smoothedAngle <= downThreshold) {
                    if (++transitionFrames >= HOLD_FRAMES) {
                        state = DOWN;
                        transitionFrames = 0;
                    }
                } else {
                    transitionFrames = 0;
                }
            } else if (state == DOWN) {
                if (smoothedAngle >= upThreshold) {
                    if (++transitionFrames >= HOLD_FRAMES) {
                        if (cooldownPassed(timestamp)) {
                            reps++;
                            counted = true;
                            lastCountAt = timestamp;
                        }
                        state = UP;
                        transitionFrames = 0;
                    }
                } else {
                    transitionFrames = 0;
                }
            } else { // UP: sitting
                if (smoothedAngle <= downThreshold) {
                    if (++transitionFrames >= HOLD_FRAMES) {
                        state = DOWN;
                        transitionFrames = 0;
                    }
                } else {
                    transitionFrames = 0;
                }
            }
        } else {
            if (state == WAIT) {
                if (smoothedAngle >= upThreshold) {
                    if (++transitionFrames >= HOLD_FRAMES) {
                        state = UP;
                        transitionFrames = 0;
                    }
                } else {
                    transitionFrames = 0;
                }
            } else if (state == UP) {
                if (smoothedAngle <= downThreshold) {
                    if (++transitionFrames >= HOLD_FRAMES) {
                        state = DOWN;
                        transitionFrames = 0;
                    }
                } else {
                    transitionFrames = 0;
                }
            } else { // DOWN: bent arms or squat bottom
                if (smoothedAngle >= upThreshold) {
                    if (++transitionFrames >= HOLD_FRAMES) {
                        if (cooldownPassed(timestamp)) {
                            reps++;
                            counted = true;
                            lastCountAt = timestamp;
                        }
                        state = UP;
                        transitionFrames = 0;
                    }
                } else {
                    transitionFrames = 0;
                }
            }
        }

        return new Update(reps, counted, feedbackForState(), true, smoothedAngle);
    }

    private boolean cooldownPassed(long timestamp) {
        long elapsed = timestamp - lastCountAt;
        return elapsed < 0 || elapsed >= COOLDOWN_MS;
    }

    private Update invalid(long timestamp, String message) {
        invalidFrames++;
        transitionFrames = 0;
        if (invalidFrames >= RESET_AFTER_INVALID_FRAMES) {
            resetMovement();
        }
        return new Update(reps, false, message, false, Float.NaN);
    }

    private String feedbackForState() {
        if (kind == Kind.SIT_UP) {
            if (state == WAIT) {
                return "Lie down to start your sit-up.";
            }
            return state == DOWN ? "Sit up!" : "Lower back down.";
        }
        if (state == WAIT) {
            switch (exercise) {
                case PUSH_UP:
                    return "Get into a plank with arms straight.";
                case PULL_UP:
                    return "Hang from the bar with arms straight.";
                case DIPS:
                    return "Support yourself with arms straight.";
                case SQUAT:
                default:
                    return "Stand tall with knees straight.";
            }
        }
        if (state == UP) {
            switch (exercise) {
                case PUSH_UP:
                    return "Lower your chest.";
                case PULL_UP:
                    return "Lower with control.";
                case DIPS:
                    return "Lower down.";
                case SQUAT:
                default:
                    return "Squat down.";
            }
        }
        switch (exercise) {
            case PUSH_UP:
                return "Push up!";
            case PULL_UP:
                return "Pull up!";
            case DIPS:
                return "Press up!";
            case SQUAT:
            default:
                return "Stand up!";
        }
    }

    private int chooseSide(PoseFrame frame) {
        int[] left;
        int[] right;
        if (kind == Kind.SIT_UP) {
            left = new int[]{PoseFrame.LEFT_SHOULDER, PoseFrame.LEFT_HIP};
            right = new int[]{PoseFrame.RIGHT_SHOULDER, PoseFrame.RIGHT_HIP};
        } else if (exercise == Exercise.SQUAT) {
            left = new int[]{PoseFrame.LEFT_SHOULDER, PoseFrame.LEFT_HIP, PoseFrame.LEFT_KNEE, PoseFrame.LEFT_ANKLE};
            right = new int[]{PoseFrame.RIGHT_SHOULDER, PoseFrame.RIGHT_HIP, PoseFrame.RIGHT_KNEE, PoseFrame.RIGHT_ANKLE};
        } else if (exercise == Exercise.PUSH_UP) {
            left = new int[]{PoseFrame.LEFT_SHOULDER, PoseFrame.LEFT_ELBOW, PoseFrame.LEFT_WRIST,
                    PoseFrame.LEFT_HIP, PoseFrame.LEFT_ANKLE};
            right = new int[]{PoseFrame.RIGHT_SHOULDER, PoseFrame.RIGHT_ELBOW, PoseFrame.RIGHT_WRIST,
                    PoseFrame.RIGHT_HIP, PoseFrame.RIGHT_ANKLE};
        } else {
            left = new int[]{PoseFrame.LEFT_SHOULDER, PoseFrame.LEFT_ELBOW, PoseFrame.LEFT_WRIST, PoseFrame.LEFT_HIP};
            right = new int[]{PoseFrame.RIGHT_SHOULDER, PoseFrame.RIGHT_ELBOW, PoseFrame.RIGHT_WRIST, PoseFrame.RIGHT_HIP};
        }
        if (lastSide == 1 && score(frame, right) >= score(frame, left) * 0.8f) {
            return 1;
        }
        if (lastSide == 0 && score(frame, left) >= score(frame, right) * 0.8f) {
            return 0;
        }
        return score(frame, right) > score(frame, left) ? 1 : 0;
    }

    private static float score(PoseFrame frame, int[] indices) {
        float total = 0f;
        for (int index : indices) {
            total += frame.likelihood[index];
        }
        return total;
    }

    private boolean orientationOkay(PoseFrame frame, int shoulder, int hip, int side) {
        float dx = frame.x[hip] - frame.x[shoulder];
        float dy = frame.y[hip] - frame.y[shoulder];
        float absDx = Math.abs(dx);
        float absDy = Math.abs(dy);

        switch (exercise) {
            case PUSH_UP:
                // Body must be closer to horizontal than vertical.
                return absDx >= absDy * 0.8f;
            case PULL_UP: {
                if (absDy < absDx * 0.8f) {
                    return false;
                }
                int elbow = side == 0 ? PoseFrame.LEFT_ELBOW : PoseFrame.RIGHT_ELBOW;
                int wrist = side == 0 ? PoseFrame.LEFT_WRIST : PoseFrame.RIGHT_WRIST;
                float torso = (float) Math.hypot(dx, dy);
                // In a pull-up the hands stay above the elbows.
                return frame.y[wrist] <= frame.y[elbow] + torso * 0.10f;
            }
            case DIPS: {
                if (absDy < absDx * 0.8f) {
                    return false;
                }
                int wrist = side == 0 ? PoseFrame.LEFT_WRIST : PoseFrame.RIGHT_WRIST;
                // In a dip the shoulders stay above the hands.
                return frame.y[shoulder] < frame.y[wrist];
            }
            case SQUAT:
                return absDy >= absDx * 0.8f && frame.y[shoulder] < frame.y[hip];
            case SIT_UP:
            default:
                return true;
        }
    }

    /** Angle at B in degrees for points A-B-C. Returns NaN for a zero-length side. */
    public static float angleDeg(float ax, float ay, float bx, float by, float cx, float cy) {
        float bax = ax - bx;
        float bay = ay - by;
        float bcx = cx - bx;
        float bcy = cy - by;
        float magA = (float) Math.hypot(bax, bay);
        float magC = (float) Math.hypot(bcx, bcy);
        if (magA < 1e-5f || magC < 1e-5f) {
            return Float.NaN;
        }
        float cosine = (bax * bcx + bay * bcy) / (magA * magC);
        cosine = Math.max(-1f, Math.min(1f, cosine));
        return (float) Math.toDegrees(Math.acos(cosine));
    }

    /** Torso angle from horizontal: 0 degrees is lying flat, 90 is sitting upright. */
    public static float torsoAngle(float shoulderX, float shoulderY, float hipX, float hipY) {
        float dx = Math.abs(hipX - shoulderX);
        float dy = Math.abs(hipY - shoulderY);
        if (dx < 1e-5f && dy < 1e-5f) {
            return Float.NaN;
        }
        return (float) Math.toDegrees(Math.atan2(dy, dx));
    }
}
