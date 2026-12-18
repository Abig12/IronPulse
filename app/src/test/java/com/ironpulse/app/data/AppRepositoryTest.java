package com.ironpulse.app.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import androidx.test.core.app.ApplicationProvider;

import com.ironpulse.app.logic.ProgressRules;
import com.ironpulse.app.logic.StatsCalculator;
import com.ironpulse.app.model.Exercise;
import com.ironpulse.app.model.Profile;
import com.ironpulse.app.model.WorkoutSession;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.List;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class AppRepositoryTest {
    private Context context;
    private AppRepository repository;

    @Before
    public void setUp() {
        context = ApplicationProvider.getApplicationContext();
        context.getSharedPreferences(AppRepository.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit();
        repository = new AppRepository(context);
    }

    private WorkoutSession session(Exercise exercise, int reps, WorkoutSession.Mode mode, long offsetMs) {
        long timestamp = System.currentTimeMillis() + offsetMs;
        return new WorkoutSession(timestamp, exercise, reps, 45, mode, timestamp);
    }

    @Test
    public void profileRoundTripAndPersistence() {
        assertNull(repository.getProfile());
        Profile profile = new Profile("Alex Morgan", 24, "alex@example.com", 1700000000000L);
        repository.saveProfile(profile);

        AppRepository fresh = new AppRepository(context);
        Profile loaded = fresh.getProfile();
        assertNotNull(loaded);
        assertEquals("Alex Morgan", loaded.fullName);
        assertEquals(24, loaded.age);
        assertEquals("alex@example.com", loaded.email);
        assertEquals(1700000000000L, loaded.createdAt);
        assertEquals("Alex", loaded.firstName());
        assertEquals("AM", loaded.initials());
    }

    @Test
    public void onlyHigherMaxChallengeSetsReplaceTheBest() {
        assertTrue(repository.saveSession(session(Exercise.PUSH_UP, 30, WorkoutSession.Mode.MAX, -30000)));
        assertEquals(30, repository.getBest(Exercise.PUSH_UP));

        assertFalse("lower max set must not replace best",
                repository.saveSession(session(Exercise.PUSH_UP, 20, WorkoutSession.Mode.MAX, -20000)));
        assertEquals(30, repository.getBest(Exercise.PUSH_UP));

        assertFalse("quick set must not replace best",
                repository.saveSession(session(Exercise.PUSH_UP, 100, WorkoutSession.Mode.QUICK, -10000)));
        assertEquals(30, repository.getBest(Exercise.PUSH_UP));

        assertFalse("equal max set is not a new best",
                repository.saveSession(session(Exercise.PUSH_UP, 30, WorkoutSession.Mode.MAX, -5000)));
        assertEquals(30, repository.getBest(Exercise.PUSH_UP));

        assertTrue(repository.saveSession(session(Exercise.PUSH_UP, 45, WorkoutSession.Mode.MAX, 0)));
        assertEquals(45, repository.getBest(Exercise.PUSH_UP));
        assertEquals(0, repository.getBest(Exercise.SQUAT));

        assertEquals(5, repository.getSessions().size());
        assertEquals(30 + 20 + 100 + 30 + 45, repository.getLifetimeReps(Exercise.PUSH_UP));
    }

    @Test
    public void zeroAndNullSessionsAreIgnored() {
        long now = System.currentTimeMillis();
        assertFalse(repository.saveSession(null));
        assertFalse(repository.saveSession(new WorkoutSession(now, Exercise.DIPS, 0, 10,
                WorkoutSession.Mode.MAX, now)));
        assertTrue(repository.getSessions().isEmpty());
        assertEquals(0, repository.getBest(Exercise.DIPS));
    }

    @Test
    public void newTitlesAreCalculatedFromLifetimeBeforeTheSession() {
        repository.saveSession(session(Exercise.PUSH_UP, 30, WorkoutSession.Mode.QUICK, -1000));
        List<ProgressRules.TitleTier> afterThirty = repository.newTitlesForSession(Exercise.PUSH_UP, 30);
        assertEquals(1, afterThirty.size());
        assertEquals(50, afterThirty.get(0).reps);
        assertEquals("Steel Pusher", afterThirty.get(0).title);

        repository.saveSession(session(Exercise.PUSH_UP, 30, WorkoutSession.Mode.QUICK, -500));
        assertEquals(60, repository.getLifetimeReps(Exercise.PUSH_UP));
        List<ProgressRules.TitleTier> afterSixty = repository.newTitlesForSession(Exercise.PUSH_UP, 40);
        assertEquals(1, afterSixty.size());
        assertEquals(100, afterSixty.get(0).reps);
        assertEquals("Floor Crusher", afterSixty.get(0).title);
    }

    @Test
    public void dashboardStatsAndBestsAreScopedPerExercise() {
        repository.saveSession(session(Exercise.PUSH_UP, 20, WorkoutSession.Mode.MAX, -30000));
        repository.saveSession(session(Exercise.SQUAT, 15, WorkoutSession.Mode.MAX, -20000));
        repository.saveSession(session(Exercise.SQUAT, 12, WorkoutSession.Mode.QUICK, -10000));

        StatsCalculator.DashboardStats stats = repository.getDashboardStats();
        assertEquals(47, stats.todayReps);
        assertEquals(47, stats.totalReps);
        assertEquals(3, stats.totalSessions);
        assertEquals(20, stats.repsFor(Exercise.PUSH_UP));
        assertEquals(27, stats.repsFor(Exercise.SQUAT));

        assertEquals(20, repository.getBest(Exercise.PUSH_UP));
        assertEquals(15, repository.getBest(Exercise.SQUAT));
        assertEquals(0, repository.getBest(Exercise.PULL_UP));
    }

    @Test
    public void resetProgressKeepsProfileAndSettings() {
        repository.saveProfile(new Profile("Alex Morgan", 24, "alex@example.com", 1234L));
        repository.saveSession(session(Exercise.PUSH_UP, 50, WorkoutSession.Mode.MAX, 0));
        repository.setVoiceEnabled(false);
        repository.setSoundEnabled(false);
        repository.setHapticsEnabled(false);

        repository.resetProgress();

        assertNotNull(repository.getProfile());
        assertTrue(repository.getSessions().isEmpty());
        assertEquals(0, repository.getBest(Exercise.PUSH_UP));
        assertEquals(0, repository.getLifetimeReps(Exercise.PUSH_UP));
        assertFalse(repository.isVoiceEnabled());
        assertFalse(repository.isSoundEnabled());
        assertFalse(repository.isHapticsEnabled());
    }

    @Test
    public void settingsDefaultToOnAndPersist() {
        assertTrue(repository.isVoiceEnabled());
        assertTrue(repository.isSoundEnabled());
        assertTrue(repository.isHapticsEnabled());

        repository.setVoiceEnabled(false);
        repository.setSoundEnabled(true);
        repository.setHapticsEnabled(false);

        AppRepository fresh = new AppRepository(context);
        assertFalse(fresh.isVoiceEnabled());
        assertTrue(fresh.isSoundEnabled());
        assertFalse(fresh.isHapticsEnabled());
    }

    @Test
    public void corruptStorageDegradesSafely() {
        context.getSharedPreferences(AppRepository.PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString("sessions", "{not json")
                .putString("profile", "broken")
                .putString("bests", "???")
                .commit();
        assertNull(repository.getProfile());
        assertTrue(repository.getSessions().isEmpty());
        assertEquals(0, repository.getBest(Exercise.PUSH_UP));
        assertTrue(repository.saveSession(session(Exercise.PUSH_UP, 5, WorkoutSession.Mode.MAX, 0)));
        assertEquals(1, repository.getSessions().size());
    }
}
