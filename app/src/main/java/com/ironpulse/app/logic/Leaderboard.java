package com.ironpulse.app.logic;

import com.ironpulse.app.model.Exercise;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Device leaderboard. Rivals are built-in benchmark scores; the user entry is the
 * best single Max Challenge set stored on this device.
 */
public final class Leaderboard {
    private Leaderboard() {
    }

    public static final class Entry {
        public final int rank;
        public final String name;
        public final int reps;
        public final String title;
        public final boolean isUser;

        Entry(int rank, String name, int reps, String title, boolean isUser) {
            this.rank = rank;
            this.name = name;
            this.reps = reps;
            this.title = title;
            this.isUser = isUser;
        }
    }

    private static final class Rival {
        final String name;
        final int reps;

        Rival(String name, int reps) {
            this.name = name;
            this.reps = reps;
        }
    }

    private static final Map<Exercise, List<Rival>> RIVALS = buildRivals();

    private static Map<Exercise, List<Rival>> buildRivals() {
        EnumMap<Exercise, List<Rival>> map = new EnumMap<>(Exercise.class);
        map.put(Exercise.PUSH_UP, List.of(
                new Rival("Aarav Storm", 62), new Rival("Maya Iron", 48),
                new Rival("Leo Atlas", 35), new Rival("Zara Flux", 24),
                new Rival("Noah Titan", 15), new Rival("Kai Ember", 9),
                new Rival("Ravi Spark", 5)));
        map.put(Exercise.PULL_UP, List.of(
                new Rival("Maya Iron", 30), new Rival("Aarav Storm", 24),
                new Rival("Zara Flux", 18), new Rival("Noah Titan", 12),
                new Rival("Leo Atlas", 8), new Rival("Kai Ember", 5),
                new Rival("Ravi Spark", 2)));
        map.put(Exercise.DIPS, List.of(
                new Rival("Leo Atlas", 45), new Rival("Aarav Storm", 36),
                new Rival("Maya Iron", 28), new Rival("Noah Titan", 20),
                new Rival("Kai Ember", 13), new Rival("Zara Flux", 8),
                new Rival("Ravi Spark", 4)));
        map.put(Exercise.SIT_UP, List.of(
                new Rival("Zara Flux", 70), new Rival("Maya Iron", 55),
                new Rival("Aarav Storm", 42), new Rival("Leo Atlas", 31),
                new Rival("Ravi Spark", 21), new Rival("Noah Titan", 13),
                new Rival("Kai Ember", 7)));
        map.put(Exercise.SQUAT, List.of(
                new Rival("Noah Titan", 80), new Rival("Aarav Storm", 66),
                new Rival("Maya Iron", 52), new Rival("Leo Atlas", 40),
                new Rival("Zara Flux", 29), new Rival("Ravi Spark", 17),
                new Rival("Kai Ember", 9)));
        return Collections.unmodifiableMap(map);
    }

    /**
     * Builds the sorted board for one exercise. A user entry is added only when
     * userBest is at least 1. Ties put the user first.
     */
    public static List<Entry> build(Exercise exercise, int userBest, String userName) {
        List<RawEntry> raw = new ArrayList<>();
        for (Rival rival : RIVALS.get(exercise)) {
            raw.add(new RawEntry(rival.name, rival.reps, false));
        }
        if (userBest > 0) {
            String name = userName == null || userName.trim().isEmpty() ? "You" : userName.trim();
            raw.add(new RawEntry(name, userBest, true));
        }
        raw.sort((a, b) -> {
            int byReps = Integer.compare(b.reps, a.reps);
            if (byReps != 0) {
                return byReps;
            }
            if (a.isUser != b.isUser) {
                return a.isUser ? -1 : 1;
            }
            return a.name.compareToIgnoreCase(b.name);
        });
        List<Entry> result = new ArrayList<>();
        for (int i = 0; i < raw.size(); i++) {
            RawEntry item = raw.get(i);
            result.add(new Entry(i + 1, item.name, item.reps,
                    ProgressRules.currentTitle(exercise, item.reps), item.isUser));
        }
        return Collections.unmodifiableList(result);
    }

    private static final class RawEntry {
        final String name;
        final int reps;
        final boolean isUser;

        RawEntry(String name, int reps, boolean isUser) {
            this.name = name;
            this.reps = reps;
            this.isUser = isUser;
        }
    }
}
