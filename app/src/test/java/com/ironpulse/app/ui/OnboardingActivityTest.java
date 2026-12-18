package com.ironpulse.app.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.widget.EditText;

import androidx.test.core.app.ApplicationProvider;

import com.google.android.material.textfield.TextInputLayout;
import com.ironpulse.app.R;
import com.ironpulse.app.data.AppRepository;
import com.ironpulse.app.model.Profile;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class OnboardingActivityTest {
    private Context context;
    private AppRepository repository;
    private ActivityController<OnboardingActivity> controller;

    @Before
    public void setUp() {
        context = ApplicationProvider.getApplicationContext();
        context.getSharedPreferences(AppRepository.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit();
        repository = new AppRepository(context);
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

    private void fill(String name, String age, String email) {
        ((EditText) controller.get().findViewById(R.id.et_name)).setText(name);
        ((EditText) controller.get().findViewById(R.id.et_age)).setText(age);
        ((EditText) controller.get().findViewById(R.id.et_email)).setText(email);
    }

    @Test
    public void firstRunFormSavesProfileAndOpensMain() {
        controller = Robolectric.buildActivity(OnboardingActivity.class).setup();
        OnboardingActivity activity = controller.get();
        fill("  Alex   Morgan ", " 24 ", "Alex@Example.com");
        activity.findViewById(R.id.btn_continue).performClick();

        Intent next = shadowOf(activity).getNextStartedActivity();
        assertNotNull("MainActivity should open", next);
        assertEquals(new ComponentName(activity, MainActivity.class), next.getComponent());
        assertTrue(activity.isFinishing());

        Profile saved = repository.getProfile();
        assertNotNull(saved);
        assertEquals("Alex Morgan", saved.fullName);
        assertEquals(24, saved.age);
        assertEquals("alex@example.com", saved.email);
        assertTrue(saved.createdAt > 0);
    }

    @Test
    public void invalidFieldsShowErrorsAndDoNotSave() {
        controller = Robolectric.buildActivity(OnboardingActivity.class).setup();
        OnboardingActivity activity = controller.get();

        activity.findViewById(R.id.btn_continue).performClick();
        assertNull(shadowOf(activity).getNextStartedActivity());
        assertNull(repository.getProfile());
        assertNotNull(((TextInputLayout) activity.findViewById(R.id.til_name)).getError());
        assertNotNull(((TextInputLayout) activity.findViewById(R.id.til_age)).getError());
        assertNotNull(((TextInputLayout) activity.findViewById(R.id.til_email)).getError());

        fill("Alex Morgan", "7", "bad-email");
        activity.findViewById(R.id.btn_continue).performClick();
        assertNull(repository.getProfile());
        assertNull(((TextInputLayout) activity.findViewById(R.id.til_name)).getError());
        assertNotNull(((TextInputLayout) activity.findViewById(R.id.til_age)).getError());
        assertNotNull(((TextInputLayout) activity.findViewById(R.id.til_email)).getError());
        assertNull(shadowOf(activity).getNextStartedActivity());

        fill("Alex Morgan", "24", "alex@example.com");
        activity.findViewById(R.id.btn_continue).performClick();
        assertNotNull(repository.getProfile());
        assertNotNull(shadowOf(activity).getNextStartedActivity());
    }

    @Test
    public void existingProfileSkipsOnboardingAutomatically() {
        repository.saveProfile(new Profile("Alex Morgan", 24, "alex@example.com", 1000L));
        controller = Robolectric.buildActivity(OnboardingActivity.class).setup();
        OnboardingActivity activity = controller.get();

        Intent next = shadowOf(activity).getNextStartedActivity();
        assertNotNull(next);
        assertEquals(new ComponentName(activity, MainActivity.class), next.getComponent());
        assertTrue(activity.isFinishing());
    }

    @Test
    public void editModePrefillsAndKeepsCreatedDate() {
        repository.saveProfile(new Profile("Alex Morgan", 24, "alex@example.com", 123456789L));
        Intent edit = new Intent(context, OnboardingActivity.class);
        edit.putExtra(OnboardingActivity.EXTRA_EDIT, true);
        controller = Robolectric.buildActivity(OnboardingActivity.class, edit).setup();
        OnboardingActivity activity = controller.get();

        assertEquals("Alex Morgan", ((EditText) activity.findViewById(R.id.et_name)).getText().toString());
        assertEquals("24", ((EditText) activity.findViewById(R.id.et_age)).getText().toString());
        assertEquals("alex@example.com", ((EditText) activity.findViewById(R.id.et_email)).getText().toString());

        fill("Alex Stone", "25", "alex.stone@example.com");
        activity.findViewById(R.id.btn_continue).performClick();

        assertNull("edit mode returns to Main instead of opening a new Main", shadowOf(activity).getNextStartedActivity());
        assertTrue(activity.isFinishing());
        Profile updated = repository.getProfile();
        assertEquals("Alex Stone", updated.fullName);
        assertEquals(25, updated.age);
        assertEquals("alex.stone@example.com", updated.email);
        assertEquals(123456789L, updated.createdAt);
    }
}
