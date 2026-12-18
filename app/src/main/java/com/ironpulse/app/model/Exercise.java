package com.ironpulse.app.model;

import java.util.Locale;

/**
 * The five exercises supported by the pose counter and the competition.
 */
public enum Exercise {
    PUSH_UP("push_up", "Push-Up", "Chest, shoulders and arms",
            "Side view. Put the phone on the floor or a low stand. Keep your whole body in frame."),
    PULL_UP("pull_up", "Pull-Up", "Back and arms",
            "Side view. Place the phone so the bar, your head and your hips are in frame."),
    DIPS("dips", "Dips", "Triceps and chest",
            "Side view. Keep your shoulders, elbows, wrists and hips in frame."),
    SIT_UP("sit_up", "Sit-Up", "Core and hip flexors",
            "Side view. Keep your shoulders and hips in frame from lying down to sitting up."),
    SQUAT("squat", "Squat", "Legs and glutes",
            "Side view. Move back until your head, hips, knees and feet are in frame.");

    public final String id;
    public final String displayName;
    public final String muscles;
    public final String cameraTip;

    Exercise(String id, String displayName, String muscles, String cameraTip) {
        this.id = id;
        this.displayName = displayName;
        this.muscles = muscles;
        this.cameraTip = cameraTip;
    }

    public String pluralLower() {
        return displayName.toLowerCase(Locale.US) + "s";
    }

    public String pluralLowerSpaced() {
        return displayName.toLowerCase(Locale.US).replace("-", " ") + "s";
    }

    public String pluralUpper() {
        return this == DIPS ? "DIPS" : displayName.toUpperCase(Locale.US) + "S";
    }

    public static Exercise fromId(String id) {
        if (id == null) {
            return null;
        }
        for (Exercise exercise : values()) {
            if (exercise.id.equals(id)) {
                return exercise;
            }
        }
        return null;
    }
}
