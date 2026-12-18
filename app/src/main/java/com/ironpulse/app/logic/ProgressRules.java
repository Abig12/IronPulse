package com.ironpulse.app.logic;

import com.ironpulse.app.model.Exercise;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Milestones, motivational lines and the nickname ladders for each exercise.
 */
public final class ProgressRules {
    public static final int DAILY_GOAL = 50;
    public static final String DEFAULT_TITLE = "Rookie";

    private static final int[] EARLY_MILESTONES = {
            5, 10, 15, 20, 25, 30, 40, 50, 60, 75, 100, 125, 150, 175, 200
    };

    private static final String[] LATE_PHRASES = {
            "You crushed it!",
            "Unstoppable!",
            "Beast mode!",
            "You're on fire!",
            "Keep climbing, champion!",
            "Pure grit!",
            "Built different!",
            "That's how legends train!"
    };

    private static final Map<Exercise, List<TitleTier>> TITLES = buildTitles();

    private ProgressRules() {
    }

    public static final class TitleTier {
        public final int reps;
        public final String title;

        public TitleTier(int reps, String title) {
            this.reps = reps;
            this.title = title;
        }
    }

    private static Map<Exercise, List<TitleTier>> buildTitles() {
        EnumMap<Exercise, List<TitleTier>> map = new EnumMap<>(Exercise.class);
        map.put(Exercise.PUSH_UP, List.of(
                new TitleTier(10, "Floor Rookie"),
                new TitleTier(25, "Iron Apprentice"),
                new TitleTier(50, "Steel Pusher"),
                new TitleTier(100, "Floor Crusher"),
                new TitleTier(250, "Gorilla Press"),
                new TitleTier(500, "Titan of the Floor"),
                new TitleTier(1000, "Atlas Unchained"),
                new TitleTier(2500, "Legend of the Iron Floor")
        ));
        map.put(Exercise.PULL_UP, List.of(
                new TitleTier(5, "Bar Gripper"),
                new TitleTier(15, "Sky Climber"),
                new TitleTier(30, "Bar Bandit"),
                new TitleTier(60, "Eagle Pull"),
                new TitleTier(120, "Gravity Defier"),
                new TitleTier(250, "Valkyrie of the Bar"),
                new TitleTier(500, "Sky Sovereign"),
                new TitleTier(1000, "Legend of the Heights")
        ));
        map.put(Exercise.DIPS, List.of(
                new TitleTier(10, "Dip Initiate"),
                new TitleTier(25, "Parallel Pro"),
                new TitleTier(50, "Triceps Smith"),
                new TitleTier(100, "Bench Breaker"),
                new TitleTier(200, "Iron Arch"),
                new TitleTier(400, "Titan's Arms"),
                new TitleTier(800, "Sovereign of Steel"),
                new TitleTier(1600, "Legend of the Dip")
        ));
        map.put(Exercise.SIT_UP, List.of(
                new TitleTier(15, "Core Cadet"),
                new TitleTier(30, "Crunch Captain"),
                new TitleTier(60, "Abdominal Storm"),
                new TitleTier(100, "Core Crusher"),
                new TitleTier(200, "Six-Pack Sage"),
                new TitleTier(400, "Core Colossus"),
                new TitleTier(800, "Anvil Abs"),
                new TitleTier(1600, "Legend of the Core")
        ));
        map.put(Exercise.SQUAT, List.of(
                new TitleTier(15, "Squat Scout"),
                new TitleTier(30, "Quad Squire"),
                new TitleTier(60, "Thunder Thighs"),
                new TitleTier(100, "Iron Foundation"),
                new TitleTier(200, "Knee Driver"),
                new TitleTier(400, "Squat Titan"),
                new TitleTier(800, "Colossus of Legs"),
                new TitleTier(1600, "Legend of the Squat")
        ));
        for (Map.Entry<Exercise, List<TitleTier>> entry : map.entrySet()) {
            map.put(entry.getKey(), Collections.unmodifiableList(new ArrayList<>(entry.getValue())));
        }
        return Collections.unmodifiableMap(map);
    }

    public static List<TitleTier> tiers(Exercise exercise) {
        return TITLES.get(exercise);
    }

    public static boolean isRepMilestone(int reps) {
        if (reps <= 0) {
            return false;
        }
        if (reps <= 200) {
            for (int milestone : EARLY_MILESTONES) {
                if (milestone == reps) {
                    return true;
                }
            }
            return false;
        }
        return reps % 50 == 0;
    }

    /**
     * Next cheer number after the current rep count.
     * 0 -> 5, 5 -> 10, ..., 200 -> 250, 250 -> 300.
     */
    public static int nextRepMilestone(int reps) {
        for (int milestone : EARLY_MILESTONES) {
            if (milestone > reps) {
                return milestone;
            }
        }
        int base = Math.max(200, reps);
        return (base / 50 + 1) * 50;
    }

    public static String phraseFor(int reps) {
        switch (reps) {
            case 5:
                return "Great start!";
            case 10:
                return "You crushed it!";
            case 15:
                return "Keep the fire burning!";
            case 20:
                return "You're on fire!";
            case 25:
                return "Quarter century! Unstoppable!";
            case 30:
                return "Beast mode!";
            case 40:
                return "Power overload!";
            case 50:
                return "Fifty! That's legendary!";
            case 60:
                return "You're built different!";
            case 75:
                return "Pure grit!";
            case 100:
                return "One hundred! Absolute machine!";
            case 125:
                return "Still going strong!";
            case 150:
                return "Unstoppable force!";
            case 175:
                return "Champion energy!";
            case 200:
                return "Two hundred! Beyond limits!";
            default:
                return LATE_PHRASES[Math.floorMod(reps, LATE_PHRASES.length)];
        }
    }

    /** Highest unlocked nickname for the lifetime rep count, or "Rookie". */
    public static TitleTier currentTier(Exercise exercise, int lifetimeReps) {
        TitleTier current = null;
        for (TitleTier tier : tiers(exercise)) {
            if (lifetimeReps >= tier.reps) {
                current = tier;
            } else {
                break;
            }
        }
        return current;
    }

    public static String currentTitle(Exercise exercise, int lifetimeReps) {
        TitleTier tier = currentTier(exercise, lifetimeReps);
        return tier == null ? DEFAULT_TITLE : tier.title;
    }

    /** The next locked nickname, or null after the last tier. */
    public static TitleTier nextTier(Exercise exercise, int lifetimeReps) {
        for (TitleTier tier : tiers(exercise)) {
            if (lifetimeReps < tier.reps) {
                return tier;
            }
        }
        return null;
    }

    /** Tiers crossed when lifetime reps move from before to after. */
    public static List<TitleTier> unlockedBetween(Exercise exercise, int lifetimeBefore, int lifetimeAfter) {
        List<TitleTier> unlocked = new ArrayList<>();
        if (lifetimeAfter <= lifetimeBefore) {
            return unlocked;
        }
        for (TitleTier tier : tiers(exercise)) {
            if (tier.reps > lifetimeBefore && tier.reps <= lifetimeAfter) {
                unlocked.add(tier);
            }
        }
        return unlocked;
    }
}
