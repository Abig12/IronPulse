package com.ironpulse.app.logic;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.ironpulse.app.model.Exercise;
import com.ironpulse.app.model.WorkoutSession;

import org.junit.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class StatsCalculatorTest {
    private static final ZoneOffset UTC = ZoneOffset.UTC;
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 17);

    private static WorkoutSession session(Exercise exercise, int reps, WorkoutSession.Mode mode,
                                          LocalDateTime when) {
        long timestamp = when.toInstant(UTC).toEpochMilli();
        return new WorkoutSession(timestamp, exercise, reps, 60, mode, timestamp);
    }

    private static List<WorkoutSession> sampleSessions() {
        List<WorkoutSession> sessions = new ArrayList<>();
        sessions.add(session(Exercise.PUSH_UP, 100, WorkoutSession.Mode.QUICK, TODAY.minusDays(8).atTime(9, 0)));
        sessions.add(session(Exercise.DIPS, 30, WorkoutSession.Mode.QUICK, TODAY.minusDays(4).atTime(9, 0)));
        sessions.add(session(Exercise.PUSH_UP, 8, WorkoutSession.Mode.QUICK, TODAY.minusDays(2).atTime(9, 0)));
        sessions.add(session(Exercise.PULL_UP, 12, WorkoutSession.Mode.MAX, TODAY.minusDays(2).atTime(10, 0)));
        sessions.add(session(Exercise.SIT_UP, 15, WorkoutSession.Mode.QUICK, TODAY.minusDays(1).atTime(9, 0)));
        sessions.add(session(Exercise.PUSH_UP, 20, WorkoutSession.Mode.QUICK, TODAY.atTime(10, 0)));
        sessions.add(session(Exercise.SQUAT, 10, WorkoutSession.Mode.MAX, TODAY.atTime(11, 0)));
        return sessions;
    }

    @Test
    public void dashboardStatsAreCorrectForMixedHistory() {
        StatsCalculator.DashboardStats stats = StatsCalculator.compute(sampleSessions(), TODAY, UTC);

        assertEquals(30, stats.todayReps);
        assertEquals(95, stats.weekReps);
        assertEquals(195, stats.totalReps);
        assertEquals(7, stats.totalSessions);
        assertEquals(5, stats.activeDays);
        assertEquals(3, stats.currentStreak);
        assertEquals(3, stats.longestStreak);
        assertEquals(100, stats.bestDayReps);
        assertEquals(60, stats.dailyGoalPercent());

        assertEquals(128, stats.repsFor(Exercise.PUSH_UP));
        assertEquals(12, stats.repsFor(Exercise.PULL_UP));
        assertEquals(30, stats.repsFor(Exercise.DIPS));
        assertEquals(15, stats.repsFor(Exercise.SIT_UP));
        assertEquals(10, stats.repsFor(Exercise.SQUAT));

        int[] expectedWeek = {0, 0, 30, 0, 20, 15, 30};
        assertEquals(7, stats.lastSevenDays.size());
        for (int i = 0; i < expectedWeek.length; i++) {
            assertEquals("day offset " + i, expectedWeek[i], stats.lastSevenDays.get(i).reps);
            assertEquals(TODAY.minusDays(6 - i), stats.lastSevenDays.get(i).date);
        }
        assertEquals("Th", stats.lastSevenDays.get(6).shortDay());

        assertEquals(6, stats.recentSessions.size());
        assertEquals(10, stats.recentSessions.get(0).reps);
        assertEquals(Exercise.SQUAT, stats.recentSessions.get(0).exercise);
        assertEquals(20, stats.recentSessions.get(1).reps);
    }

    @Test
    public void emptyHistoryIsSafe() {
        StatsCalculator.DashboardStats stats = StatsCalculator.compute(Collections.emptyList(), TODAY, UTC);
        assertEquals(0, stats.todayReps);
        assertEquals(0, stats.weekReps);
        assertEquals(0, stats.totalReps);
        assertEquals(0, stats.totalSessions);
        assertEquals(0, stats.currentStreak);
        assertEquals(0, stats.longestStreak);
        assertEquals(0, stats.activeDays);
        assertEquals(0, stats.bestDayReps);
        assertEquals(0, stats.dailyGoalPercent());
        assertEquals(7, stats.lastSevenDays.size());
        for (StatsCalculator.DayTotal day : stats.lastSevenDays) {
            assertEquals(0, day.reps);
        }
        for (Exercise exercise : Exercise.values()) {
            assertEquals(0, stats.repsFor(exercise));
        }
        assertTrue(stats.recentSessions.isEmpty());
    }

    @Test
    public void streakStillCountsWhenTodayIsNotFinishedYet() {
        List<WorkoutSession> sessions = Arrays.asList(
                session(Exercise.PUSH_UP, 10, WorkoutSession.Mode.QUICK, TODAY.minusDays(1).atTime(18, 0)),
                session(Exercise.PUSH_UP, 10, WorkoutSession.Mode.QUICK, TODAY.minusDays(2).atTime(18, 0))
        );
        StatsCalculator.DashboardStats stats = StatsCalculator.compute(sessions, TODAY, UTC);
        assertEquals(2, stats.currentStreak);
        assertEquals(2, stats.longestStreak);
        assertEquals(0, stats.todayReps);
        assertEquals(20, stats.weekReps);
    }

    @Test
    public void brokenStreakStartsAgainFromToday() {
        List<WorkoutSession> sessions = Arrays.asList(
                session(Exercise.PUSH_UP, 10, WorkoutSession.Mode.QUICK, TODAY.minusDays(4).atTime(18, 0)),
                session(Exercise.PUSH_UP, 10, WorkoutSession.Mode.QUICK, TODAY.minusDays(3).atTime(18, 0)),
                session(Exercise.PUSH_UP, 10, WorkoutSession.Mode.QUICK, TODAY.minusDays(2).atTime(18, 0)),
                session(Exercise.PUSH_UP, 10, WorkoutSession.Mode.QUICK, TODAY.atTime(8, 0))
        );
        StatsCalculator.DashboardStats stats = StatsCalculator.compute(sessions, TODAY, UTC);
        assertEquals(1, stats.currentStreak);
        assertEquals(3, stats.longestStreak);
    }

    @Test
    public void dailyGoalPercentIsCappedAtOneHundred() {
        List<WorkoutSession> sessions = Collections.singletonList(
                session(Exercise.SQUAT, 300, WorkoutSession.Mode.QUICK, TODAY.atTime(8, 0)));
        StatsCalculator.DashboardStats stats = StatsCalculator.compute(sessions, TODAY, UTC);
        assertEquals(100, stats.dailyGoalPercent());
        assertEquals(300, stats.todayReps);
    }

    @Test
    public void timezoneControlsWhichDayGetsTheReps() {
        // 2026-12-17 23:30 UTC is already 2026-12-18 in UTC+2.
        long timestamp = LocalDateTime.of(2026, 12, 17, 23, 30).toInstant(UTC).toEpochMilli();
        WorkoutSession session = new WorkoutSession(timestamp, Exercise.PUSH_UP, 25, 60,
                WorkoutSession.Mode.QUICK, timestamp);
        ZoneId plusTwo = ZoneId.of("UTC+2");
        StatsCalculator.DashboardStats stats = StatsCalculator.compute(
                Collections.singletonList(session), LocalDate.of(2026, 12, 18), plusTwo);
        assertEquals(25, stats.todayReps);
        assertEquals(0, StatsCalculator.compute(
                Collections.singletonList(session), LocalDate.of(2026, 12, 17), plusTwo).todayReps);
    }
}
