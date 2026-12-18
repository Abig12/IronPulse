package com.ironpulse.app.model;

import org.json.JSONException;
import org.json.JSONObject;

public final class WorkoutSession {
    public enum Mode {
        QUICK("quick", "Quick Set"),
        MAX("max", "Max Challenge");

        public final String id;
        public final String label;

        Mode(String id, String label) {
            this.id = id;
            this.label = label;
        }

        public static Mode fromId(String id) {
            for (Mode mode : values()) {
                if (mode.id.equals(id)) {
                    return mode;
                }
            }
            return QUICK;
        }
    }

    public final long id;
    public final Exercise exercise;
    public final int reps;
    public final int durationSeconds;
    public final Mode mode;
    public final long timestamp;

    public WorkoutSession(long id, Exercise exercise, int reps, int durationSeconds,
                          Mode mode, long timestamp) {
        this.id = id;
        this.exercise = exercise;
        this.reps = reps;
        this.durationSeconds = durationSeconds;
        this.mode = mode;
        this.timestamp = timestamp;
    }

    public JSONObject toJson() {
        JSONObject object = new JSONObject();
        try {
            object.put("id", id);
            object.put("exercise", exercise.id);
            object.put("reps", reps);
            object.put("durationSeconds", durationSeconds);
            object.put("mode", mode.id);
            object.put("timestamp", timestamp);
        } catch (JSONException ignored) {
            // Primitives only.
        }
        return object;
    }

    public static WorkoutSession fromJson(JSONObject object) {
        if (object == null) {
            return null;
        }
        Exercise exercise = Exercise.fromId(object.optString("exercise", ""));
        int reps = object.optInt("reps", 0);
        if (exercise == null || reps <= 0) {
            return null;
        }
        long fallbackTime = object.optLong("timestamp", System.currentTimeMillis());
        return new WorkoutSession(
                object.optLong("id", fallbackTime),
                exercise,
                reps,
                Math.max(0, object.optInt("durationSeconds", 0)),
                Mode.fromId(object.optString("mode", "quick")),
                fallbackTime
        );
    }
}
