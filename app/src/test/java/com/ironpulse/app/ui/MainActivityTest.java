package com.ironpulse.app.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Looper;
import android.os.SystemClock;
import android.view.View;
import android.widget.TextView;

import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.RecyclerView;
import androidx.test.core.app.ApplicationProvider;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.ironpulse.app.R;
import com.ironpulse.app.data.AppRepository;
import com.ironpulse.app.model.Exercise;
import com.ironpulse.app.model.Profile;
import com.ironpulse.app.model.WorkoutSession;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class MainActivityTest {
    private Context context;
    private AppRepository repository;
    private ActivityController<MainActivity> controller;

    @Before
    public void setUp() {
        context = ApplicationProvider.getApplicationContext();
        context.getSharedPreferences(AppRepository.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit();
        repository = new AppRepository(context);
        repository.saveProfile(new Profile("Alex Morgan", 24, "alex@example.com", 1700000000000L));
        long now = System.currentTimeMillis();
        repository.saveSession(new WorkoutSession(now - 60000, Exercise.PUSH_UP, 60, 70,
                WorkoutSession.Mode.QUICK, now - 60000));
        repository.saveSession(new WorkoutSession(now - 30000, Exercise.PUSH_UP, 80, 90,
                WorkoutSession.Mode.MAX, now - 30000));
        repository.saveSession(new WorkoutSession(now - 10000, Exercise.SQUAT, 30, 55,
                WorkoutSession.Mode.QUICK, now - 10000));
    }

    @After
    public void tearDown() {
        if (controller != null) {
            try {
                controller.pause().stop().destroy();
            } catch (RuntimeException ignored) {
                // Already destroyed by the scenario.
            }
        }
    }

    private MainActivity launch() {
        controller = Robolectric.buildActivity(MainActivity.class).setup();
        idle();
        return controller.get();
    }

    private void idle() {
        shadowOf(Looper.getMainLooper()).idle();
        if (controller != null) {
            controller.get().getSupportFragmentManager().executePendingTransactions();
        }
        shadowOf(Looper.getMainLooper()).idle();
    }

    private void selectTab(MainActivity activity, int itemId) {
        ((BottomNavigationView) activity.findViewById(R.id.bottom_nav)).setSelectedItemId(itemId);
        idle();
    }

    private Fragment currentFragment(MainActivity activity) {
        return activity.getSupportFragmentManager().findFragmentById(R.id.fragment_container);
    }

    private static void setField(Object target, String name, Object value) throws Exception {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }

    @Test
    public void missingProfileRedirectsToOnboarding() {
        context.getSharedPreferences(AppRepository.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit();
        controller = Robolectric.buildActivity(MainActivity.class).setup();
        MainActivity activity = controller.get();
        Intent next = shadowOf(activity).getNextStartedActivity();
        assertNotNull(next);
        assertEquals(new ComponentName(activity, OnboardingActivity.class), next.getComponent());
        assertTrue(activity.isFinishing());
    }

    @Test
    public void dashboardShowsGreetingStatsTitlesAndRecentSets() {
        MainActivity activity = launch();
        assertEquals("home", activity.getCurrentTag());

        TextView greeting = activity.findViewById(R.id.tv_greeting);
        assertEquals("Welcome back, Alex", greeting.getText().toString());
        assertEquals("170", ((TextView) activity.findViewById(R.id.tv_today_reps)).getText().toString());
        assertEquals("100% OF DAILY GOAL", ((TextView) activity.findViewById(R.id.tv_goal_percent)).getText().toString());
        assertEquals("1", ((TextView) activity.findViewById(R.id.tv_streak_value)).getText().toString());
        assertEquals("170", ((TextView) activity.findViewById(R.id.tv_week_value)).getText().toString());
        assertEquals("170", ((TextView) activity.findViewById(R.id.tv_lifetime_value)).getText().toString());
        assertEquals("170 reps", ((TextView) activity.findViewById(R.id.tv_week_total)).getText().toString());

        View titlesContainer = activity.findViewById(R.id.titles_preview_container);
        assertEquals(5, ((android.view.ViewGroup) titlesContainer).getChildCount());
        View recentContainer = activity.findViewById(R.id.recent_container);
        assertEquals(3, ((android.view.ViewGroup) recentContainer).getChildCount());

        ((MaterialButton) activity.findViewById(R.id.btn_dashboard_train)).performClick();
        idle();
        assertEquals("train", activity.getCurrentTag());
        assertTrue(((com.google.android.material.chip.Chip) activity.findViewById(R.id.chip_push_up)).isChecked());
        assertTrue(((MaterialButton) activity.findViewById(R.id.btn_mode_quick)).isChecked());
        assertEquals(View.VISIBLE, activity.findViewById(R.id.camera_placeholder).getVisibility());
        assertFalse("start needs a working camera", activity.findViewById(R.id.btn_start_set).isEnabled());
    }

    @Test
    public void ranksSortsUserAndMaxChallengeButtonOpensRankedTraining() {
        MainActivity activity = launch();
        selectTab(activity, R.id.nav_ranks);
        assertEquals("ranks", activity.getCurrentTag());

        assertEquals("80 reps", ((TextView) activity.findViewById(R.id.tv_your_best)).getText().toString());
        assertEquals("#1", ((TextView) activity.findViewById(R.id.tv_your_rank)).getText().toString());
        assertEquals("TOP ATHLETES · PUSH-UP", ((TextView) activity.findViewById(R.id.tv_board_caption)).getText().toString());
        RecyclerView list = activity.findViewById(R.id.leaderboard_list);
        assertNotNull(list.getAdapter());
        assertEquals("7 rivals plus the user", 8, list.getAdapter().getItemCount());

        ChipGroup rankChips = activity.findViewById(R.id.rank_chip_group);
        rankChips.check(R.id.rank_chip_pull_up);
        idle();
        assertEquals("YOUR BEST · PULL-UP", ((TextView) activity.findViewById(R.id.tv_your_best_kicker)).getText().toString());
        assertEquals("Not entered", ((TextView) activity.findViewById(R.id.tv_your_best)).getText().toString());
        assertEquals("—", ((TextView) activity.findViewById(R.id.tv_your_rank)).getText().toString());
        assertEquals(7, list.getAdapter().getItemCount());

        ((MaterialButton) activity.findViewById(R.id.btn_enter_challenge)).performClick();
        idle();
        assertEquals("train", activity.getCurrentTag());
        assertTrue(((com.google.android.material.chip.Chip) activity.findViewById(R.id.chip_pull_up)).isChecked());
        assertTrue(((MaterialButton) activity.findViewById(R.id.btn_mode_max)).isChecked());
        assertEquals("MAX CHALLENGE", ((TextView) activity.findViewById(R.id.tv_mode_badge)).getText().toString());
    }

    @Test
    public void titlesTabShowsLaddersAndCurrentTitles() {
        MainActivity activity = launch();
        selectTab(activity, R.id.nav_titles);
        assertEquals("titles", activity.getCurrentTag());

        android.view.ViewGroup container = activity.findViewById(R.id.titles_container);
        assertEquals(5, container.getChildCount());
        View firstCard = container.getChildAt(0);
        assertEquals("Push-Up", ((TextView) firstCard.findViewById(R.id.tv_title_exercise)).getText().toString());
        assertEquals("Floor Crusher", ((TextView) firstCard.findViewById(R.id.tv_title_current)).getText().toString());
        String lifetime = ((TextView) firstCard.findViewById(R.id.tv_title_lifetime)).getText().toString();
        assertTrue(lifetime.startsWith("140"));
        android.view.ViewGroup tiers = firstCard.findViewById(R.id.container_tiers);
        assertEquals(8, tiers.getChildCount());
        assertEquals("UNLOCKED", ((TextView) tiers.getChildAt(0).findViewById(R.id.tv_tier_status)).getText().toString());
        assertEquals("UNLOCKED", ((TextView) tiers.getChildAt(3).findViewById(R.id.tv_tier_status)).getText().toString());
        assertEquals("NEXT", ((TextView) tiers.getChildAt(4).findViewById(R.id.tv_tier_status)).getText().toString());
        assertEquals("LOCKED", ((TextView) tiers.getChildAt(7).findViewById(R.id.tv_tier_status)).getText().toString());

        View secondCard = container.getChildAt(1);
        assertEquals("Pull-Up", ((TextView) secondCard.findViewById(R.id.tv_title_exercise)).getText().toString());
        assertEquals("Rookie", ((TextView) secondCard.findViewById(R.id.tv_title_current)).getText().toString());
    }

    @Test
    public void profileTabShowsAthleteStatsSettingsAndEdit() {
        MainActivity activity = launch();
        selectTab(activity, R.id.nav_profile);
        assertEquals("profile", activity.getCurrentTag());

        assertEquals("Alex Morgan", ((TextView) activity.findViewById(R.id.tv_profile_name)).getText().toString());
        assertEquals("AM", ((TextView) activity.findViewById(R.id.tv_avatar)).getText().toString());
        assertTrue(((TextView) activity.findViewById(R.id.tv_profile_details)).getText().toString().contains("24 years"));
        assertEquals("170", ((TextView) activity.findViewById(R.id.tv_profile_lifetime)).getText().toString());
        assertEquals("3", ((TextView) activity.findViewById(R.id.tv_profile_sessions)).getText().toString());
        assertEquals("1", ((TextView) activity.findViewById(R.id.tv_profile_active_days)).getText().toString());

        MaterialSwitch voice = activity.findViewById(R.id.switch_voice);
        MaterialSwitch sound = activity.findViewById(R.id.switch_sound);
        MaterialSwitch haptics = activity.findViewById(R.id.switch_haptics);
        assertTrue(voice.isChecked());
        assertTrue(sound.isChecked());
        assertTrue(haptics.isChecked());
        voice.performClick();
        sound.performClick();
        haptics.performClick();
        assertFalse(repository.isVoiceEnabled());
        assertFalse(repository.isSoundEnabled());
        assertFalse(repository.isHapticsEnabled());

        ((MaterialButton) activity.findViewById(R.id.btn_edit_profile)).performClick();
        Intent edit = shadowOf(activity).getNextStartedActivity();
        assertNotNull(edit);
        assertEquals(OnboardingActivity.class.getName(), edit.getComponent().getClassName());
        assertTrue(edit.getBooleanExtra(OnboardingActivity.EXTRA_EDIT, false));
    }

    @Test
    public void trainTabWithoutPermissionShowsEnableCameraAndNoCrash() {
        MainActivity activity = launch();
        selectTab(activity, R.id.nav_train);
        assertEquals("train", activity.getCurrentTag());

        assertEquals(View.VISIBLE, activity.findViewById(R.id.camera_placeholder).getVisibility());
        assertEquals("Camera is off", ((TextView) activity.findViewById(R.id.tv_camera_placeholder_title)).getText().toString());
        assertEquals(View.VISIBLE, activity.findViewById(R.id.btn_enable_camera).getVisibility());
        assertFalse(activity.findViewById(R.id.btn_start_set).isEnabled());
        assertFalse(activity.findViewById(R.id.btn_finish_set).isEnabled());
        assertEquals("0", ((TextView) activity.findViewById(R.id.tv_reps)).getText().toString());
        assertEquals("5", ((TextView) activity.findViewById(R.id.tv_next_value)).getText().toString());
        assertTrue(((TextView) activity.findViewById(R.id.tv_camera_tip)).getText().toString().contains("Side view"));

        // Exercise selection while idle must update the camera tip and reset counters safely.
        ((com.google.android.material.chip.Chip) activity.findViewById(R.id.chip_squat)).performClick();
        idle();
        assertEquals("QUICK SET", ((TextView) activity.findViewById(R.id.tv_mode_badge)).getText().toString());
        assertTrue(((TextView) activity.findViewById(R.id.tv_camera_tip)).getText().toString().contains("head, hips, knees and feet"));
        assertTrue(((TextView) activity.findViewById(R.id.tv_feedback)).getText().toString().contains("Squat"));
    }

    @Test
    public void cameraLossDuringSetSavesRepsAndStopsTheSet() throws Exception {
        MainActivity activity = launch();
        selectTab(activity, R.id.nav_train);
        Fragment fragment = currentFragment(activity);
        assertTrue(fragment instanceof TrainFragment);
        assertEquals(3, repository.getSessions().size());

        setField(fragment, "running", true);
        setField(fragment, "reps", 12);
        setField(fragment, "cameraReady", true);
        setField(fragment, "setStartedAt", SystemClock.elapsedRealtime() - 5000L);

        Method lost = TrainFragment.class.getDeclaredMethod("handleCameraLost", String.class, String.class);
        lost.setAccessible(true);
        lost.invoke(fragment, "Camera is busy",
                "Close other apps that use the camera, then tap Try again. Tap Try again. If it still fails, try Flip camera.");
        idle();

        assertEquals(4, repository.getSessions().size());
        WorkoutSession saved = repository.getSessions().get(3);
        assertEquals(Exercise.PUSH_UP, saved.exercise);
        assertEquals(12, saved.reps);
        assertEquals(WorkoutSession.Mode.QUICK, saved.mode);

        assertEquals(View.VISIBLE, activity.findViewById(R.id.camera_placeholder).getVisibility());
        assertEquals("Camera is busy",
                ((TextView) activity.findViewById(R.id.tv_camera_placeholder_title)).getText().toString());
        String body = ((TextView) activity.findViewById(R.id.tv_camera_placeholder_body)).getText().toString();
        assertTrue(body.contains("Set saved with 12 reps."));
        assertTrue(body.contains("Try again"));
        assertEquals(View.VISIBLE, activity.findViewById(R.id.btn_enable_camera).getVisibility());
        assertEquals("Try again", ((MaterialButton) activity.findViewById(R.id.btn_enable_camera)).getText().toString());
        assertFalse(activity.findViewById(R.id.btn_start_set).isEnabled());
        assertFalse(activity.findViewById(R.id.btn_finish_set).isEnabled());
        assertEquals("0", ((TextView) activity.findViewById(R.id.tv_reps)).getText().toString());
    }
}
