package com.ironpulse.app.ui;

import android.content.Intent;
import android.os.Bundle;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.ironpulse.app.R;
import com.ironpulse.app.data.AppRepository;
import com.ironpulse.app.model.Exercise;

/**
 * Hosts the five main tabs. Each tab is replaced when selected so it reloads fresh
 * data from the repository in onResume.
 */
public class MainActivity extends AppCompatActivity {
    private BottomNavigationView bottomNav;
    @Nullable
    private Exercise pendingTrainingExercise;
    private boolean pendingMaxChallenge;
    @Nullable
    private Exercise pendingRankExercise;
    @Nullable
    private String currentTag;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (AppRepository.getInstance(this).getProfile() == null) {
            startActivity(new Intent(this, OnboardingActivity.class));
            finish();
            return;
        }
        setContentView(R.layout.activity_main);
        UiUtils.applySystemBars(this);
        applyInsets(findViewById(R.id.main_root));

        bottomNav = findViewById(R.id.bottom_nav);
        bottomNav.setOnItemSelectedListener(item -> {
            showTab(item.getItemId());
            return true;
        });
        if (savedInstanceState == null) {
            bottomNav.setSelectedItemId(R.id.nav_home);
        }
    }

    private void applyInsets(android.view.View root) {
        ViewCompat.setOnApplyWindowInsetsListener(root, (view, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });
    }

    public void showTab(int itemId) {
        Fragment fragment;
        String tag;
        if (itemId == R.id.nav_train) {
            Exercise exercise = pendingTrainingExercise == null ? Exercise.PUSH_UP : pendingTrainingExercise;
            fragment = TrainFragment.newInstance(exercise, pendingMaxChallenge);
            tag = "train";
            pendingTrainingExercise = null;
            pendingMaxChallenge = false;
        } else if (itemId == R.id.nav_ranks) {
            Exercise exercise = pendingRankExercise == null ? Exercise.PUSH_UP : pendingRankExercise;
            fragment = LeaderboardFragment.newInstance(exercise);
            tag = "ranks";
            pendingRankExercise = null;
        } else if (itemId == R.id.nav_titles) {
            fragment = new TitlesFragment();
            tag = "titles";
        } else if (itemId == R.id.nav_profile) {
            fragment = new ProfileFragment();
            tag = "profile";
        } else {
            fragment = new DashboardFragment();
            tag = "home";
        }
        currentTag = tag;
        getSupportFragmentManager()
                .beginTransaction()
                .replace(R.id.fragment_container, fragment, tag)
                .commit();
    }

    /** Opens the trainer with an exercise preset. maxMode means a ranked Max Challenge set. */
    public void openTraining(Exercise exercise, boolean maxMode) {
        pendingTrainingExercise = exercise;
        pendingMaxChallenge = maxMode;
        if (bottomNav.getSelectedItemId() == R.id.nav_train) {
            showTab(R.id.nav_train);
        } else {
            bottomNav.setSelectedItemId(R.id.nav_train);
        }
    }

    public void openRanks(Exercise exercise) {
        pendingRankExercise = exercise;
        if (bottomNav.getSelectedItemId() == R.id.nav_ranks) {
            showTab(R.id.nav_ranks);
        } else {
            bottomNav.setSelectedItemId(R.id.nav_ranks);
        }
    }

    public void openTitles() {
        if (bottomNav.getSelectedItemId() == R.id.nav_titles) {
            showTab(R.id.nav_titles);
        } else {
            bottomNav.setSelectedItemId(R.id.nav_titles);
        }
    }

    @Nullable
    public String getCurrentTag() {
        return currentTag;
    }
}
