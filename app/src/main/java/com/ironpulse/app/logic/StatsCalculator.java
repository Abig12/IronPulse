package com.ironpulse.app.logic;

import com.ironpulse.app.model.Exercise;
import com.ironpulse.app.model.WorkoutSession;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Pure dashboard calculations: last seven days, streaks, lifetime reps and totals.
 */
public final class StatsCalculator {
    private StatsCalculator() {
    }

    public static final class DayTotal {
        public final LocalDate date;
        public final int reps;

        public DayTotal(LocalDate date, int reps) {
            this.date = date;
            this.reps = reps;
        }

        public String shortDay() {
            return date.getDayOfWeek().getDisplayName(TextStyle.SHORT, Locale.US).substring(0, 2);
        }
    }

    public static final class DashboardStats {
        public final int todayReps;
        public final int weekReps;
        public final int totalReps;
        public final int totalSessions;
        public final int currentStreak;
        public final int longestStreak;
        public final int activeDays;
        public final int bestDayReps;
        public final List<DayTotal> lastSevenDays;
        public final EnumMap<Exercise, Integer> lifetimeByExercise;
        public final List<WorkoutSession> recentSessions;

        DashboardStats(int todayReps, int weekReps, int totalReps, int totalSessions,
                       int currentStreak, int longestStreak, int activeDays, int bestDayReps,
                       List<DayTotal> lastSevenDays, EnumMap<Exercise, Integer> lifetimeByExercise,
                       List<WorkoutSession> recentSessions) {
            this.todayReps = todayReps;
            this.weekReps = weekReps;
            this.totalReps = totalReps;
            this.totalSessions = totalSessions;
            this.currentStreak = currentStreak;
            this.longestStreak = longestStreak;
            this.activeDays = activeDays;
            this.bestDayReps = bestDayReps;
            this.lastSevenDays = lastSevenDays;
            this.lifetimeByExercise = lifetimeByExercise;
            this.recentSessions = recentSessions;
        }

        public int dailyGoalPercent() {
            return Math.min(100, (int) Math.round(todayReps * 100.0 / ProgressRules.DAILY_GOAL));
        }

        public int repsFor(Exercise exercise) {
            Integer value = lifetimeByExercise.get(exercise);
            return value == null ? 0 : value;
        }
    }

    public static DashboardStats compute(List<WorkoutSession> sessions, LocalDate today, ZoneId zone) {
        EnumMap<Exercise, Integer> lifetime = new EnumMap<>(Exercise.class);
        for (Exercise exercise : Exercise.values()) {
            lifetime.put(exercise, 0);
        }

        TreeMap<LocalDate, Integer> byDay = new TreeMap<>();
        int totalReps = 0;
        int totalSessions = 0;
        for (WorkoutSession session : sessions) {
            if (session == null || session.reps <= 0 || session.exercise == null) {
                continue;
            }
            LocalDate date = Instant.ofEpochMilli(session.timestamp).atZone(zone).toLocalDate();
            byDay.merge(date, session.reps, Integer::sum);
            lifetime.merge(session.exercise, session.reps, Integer::sum);
            totalReps += session.reps;
            totalSessions++;
        }

        List<DayTotal> lastSeven = new ArrayList<>();
        int todayReps = byDay.getOrDefault(today, 0);
        int weekReps = 0;
        for (int offset = 6; offset >= 0; offset--) {
            LocalDate date = today.minusDays(offset);
            int reps = byDay.getOrDefault(date, 0);
            lastSeven.add(new DayTotal(date, reps));
            weekReps += reps;
        }

        int longest = 0;
        int running = 0;
        LocalDate previous = null;
        for (LocalDate date : byDay.keySet()) {
            if (previous != null && date.equals(previous.plusDays(1))) {
                running++;
            } else {
                running = 1;
            }
            longest = Math.max(longest, running);
            previous = date;
        }

        int currentStreak = 0;
        LocalDate cursor = today;
        if (!byDay.containsKey(today) && byDay.containsKey(today.minusDays(1))) {
            cursor = today.minusDays(1);
        }
        while (byDay.containsKey(cursor)) {
            currentStreak++;
            cursor = cursor.minusDays(1);
        }

        int bestDay = 0;
        for (int reps : byDay.values()) {
            bestDay = Math.max(bestDay, reps);
        }

        List<WorkoutSession> recent = new ArrayList<>(sessions);
        recent.sort((a, b) -> Long.compare(b.timestamp, a.timestamp));
        if (recent.size() > 6) {
            recent = new ArrayList<>(recent.subList(0, 6));
        }

        return new DashboardStats(
                todayReps,
                weekReps,
                totalReps,
                totalSessions,
                currentStreak,
                longest,
                byDay.size(),
                bestDay,
                Collections.unmodifiableList(lastSeven),
                lifetime,
                Collections.unmodifiableList(recent)
        );
    }
}
