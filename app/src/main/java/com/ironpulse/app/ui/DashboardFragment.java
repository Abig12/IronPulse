package com.ironpulse.app.ui;

import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.google.android.material.button.MaterialButton;
import com.ironpulse.app.R;
import com.ironpulse.app.data.AppRepository;
import com.ironpulse.app.logic.ProgressRules;
import com.ironpulse.app.logic.StatsCalculator;
import com.ironpulse.app.model.Exercise;
import com.ironpulse.app.model.Profile;
import com.ironpulse.app.model.WorkoutSession;
import com.ironpulse.app.ui.views.BarChartView;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Locale;

public class DashboardFragment extends Fragment {
    private TextView tvGreeting;
    private TextView tvDate;
    private TextView tvTodayReps;
    private TextView tvGoalPercent;
    private TextView tvTodayMessage;
    private TextView tvStreakValue;
    private TextView tvWeekValue;
    private TextView tvLifetimeValue;
    private TextView tvWeekTotal;
    private ProgressBar progressToday;
    private BarChartView weeklyChart;
    private LinearLayout titlesPreviewContainer;
    private LinearLayout recentContainer;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_dashboard, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        tvGreeting = view.findViewById(R.id.tv_greeting);
        tvDate = view.findViewById(R.id.tv_dashboard_date);
        tvTodayReps = view.findViewById(R.id.tv_today_reps);
        tvGoalPercent = view.findViewById(R.id.tv_goal_percent);
        tvTodayMessage = view.findViewById(R.id.tv_today_message);
        tvStreakValue = view.findViewById(R.id.tv_streak_value);
        tvWeekValue = view.findViewById(R.id.tv_week_value);
        tvLifetimeValue = view.findViewById(R.id.tv_lifetime_value);
        tvWeekTotal = view.findViewById(R.id.tv_week_total);
        progressToday = view.findViewById(R.id.progress_today);
        weeklyChart = view.findViewById(R.id.weekly_chart);
        titlesPreviewContainer = view.findViewById(R.id.titles_preview_container);
        recentContainer = view.findViewById(R.id.recent_container);

        MaterialButton trainButton = view.findViewById(R.id.btn_dashboard_train);
        trainButton.setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).openTraining(Exercise.PUSH_UP, false);
            }
        });
        MaterialButton allTitles = view.findViewById(R.id.btn_all_titles);
        allTitles.setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).openTitles();
            }
        });
    }

    @Override
    public void onResume() {
        super.onResume();
        refresh();
    }

    private void refresh() {
        if (getView() == null) {
            return;
        }
        AppRepository repository = AppRepository.getInstance(requireContext());
        Profile profile = repository.getProfile();
        if (profile == null) {
            return;
        }
        LocalDate today = LocalDate.now();
        StatsCalculator.DashboardStats stats = StatsCalculator.compute(
                repository.getSessions(), today, ZoneId.systemDefault());

        tvGreeting.setText(getString(R.string.greeting_format, profile.firstName()));
        tvDate.setText(UiUtils.fullDate(today) + " · " + getString(R.string.tagline));

        tvTodayReps.setText(UiUtils.number(stats.todayReps));
        tvGoalPercent.setText(String.format(Locale.US, "%d%% OF DAILY GOAL", stats.dailyGoalPercent()));
        progressToday.setProgress(stats.dailyGoalPercent());
        if (stats.todayReps <= 0) {
            tvTodayMessage.setText("One set starts the fire.");
        } else if (stats.todayReps < 25) {
            tvTodayMessage.setText("Strong start. Keep the rhythm.");
        } else if (stats.todayReps < ProgressRules.DAILY_GOAL) {
            tvTodayMessage.setText("Halfway there. Stay strong.");
        } else if (stats.todayReps < ProgressRules.DAILY_GOAL * 2) {
            tvTodayMessage.setText("Daily goal smashed. Keep going!");
        } else {
            tvTodayMessage.setText("Double goal. You are on fire!");
        }

        tvStreakValue.setText(UiUtils.number(stats.currentStreak));
        tvWeekValue.setText(UiUtils.number(stats.weekReps));
        tvLifetimeValue.setText(UiUtils.number(stats.totalReps));
        tvWeekTotal.setText(UiUtils.number(stats.weekReps) + " reps");
        weeklyChart.setData(stats.lastSevenDays, today);

        populateTitlePreview(stats);
        populateRecent(stats);
    }

    private void populateTitlePreview(StatsCalculator.DashboardStats stats) {
        titlesPreviewContainer.removeAllViews();
        for (Exercise exercise : Exercise.values()) {
            int lifetime = stats.repsFor(exercise);
            LinearLayout row = new LinearLayout(requireContext());
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setBackgroundResource(R.drawable.bg_card_soft);
            int pad = UiUtils.dp(requireContext(), 13);
            row.setPadding(pad, pad, pad, pad);
            LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rowParams.bottomMargin = UiUtils.dp(requireContext(), 8);
            row.setLayoutParams(rowParams);

            LinearLayout left = new LinearLayout(requireContext());
            left.setOrientation(LinearLayout.VERTICAL);
            left.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView name = new TextView(requireContext());
            name.setText(exercise.displayName);
            name.setTextColor(requireContext().getColor(R.color.text_muted));
            name.setTextSize(12f);
            left.addView(name);

            TextView title = new TextView(requireContext());
            title.setText(ProgressRules.currentTitle(exercise, lifetime));
            title.setTextColor(requireContext().getColor(R.color.accent));
            title.setTextSize(18f);
            title.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
            left.addView(title);
            row.addView(left);

            LinearLayout right = new LinearLayout(requireContext());
            right.setOrientation(LinearLayout.VERTICAL);
            right.setGravity(Gravity.END);

            TextView reps = new TextView(requireContext());
            reps.setText(UiUtils.number(lifetime));
            reps.setTextColor(requireContext().getColor(R.color.teal));
            reps.setTextSize(19f);
            reps.setGravity(Gravity.END);
            reps.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
            right.addView(reps);

            TextView repsLabel = new TextView(requireContext());
            repsLabel.setText("LIFETIME REPS");
            repsLabel.setTextColor(requireContext().getColor(R.color.text_faint));
            repsLabel.setTextSize(9f);
            repsLabel.setGravity(Gravity.END);
            right.addView(repsLabel);

            row.addView(right);
            titlesPreviewContainer.addView(row);
        }
    }

    private void populateRecent(StatsCalculator.DashboardStats stats) {
        recentContainer.removeAllViews();
        if (stats.recentSessions.isEmpty()) {
            TextView empty = new TextView(requireContext());
            empty.setText("No sets yet. Finish your first camera set and it will show here.");
            empty.setTextColor(requireContext().getColor(R.color.text_muted));
            empty.setTextSize(13f);
            int pad = UiUtils.dp(requireContext(), 14);
            empty.setPadding(pad, pad, pad, pad);
            empty.setBackgroundResource(R.drawable.bg_card_soft);
            recentContainer.addView(empty);
            return;
        }
        for (WorkoutSession session : stats.recentSessions) {
            LinearLayout row = new LinearLayout(requireContext());
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setBackgroundResource(R.drawable.bg_card_soft);
            int pad = UiUtils.dp(requireContext(), 13);
            row.setPadding(pad, pad, pad, pad);
            LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rowParams.bottomMargin = UiUtils.dp(requireContext(), 8);
            row.setLayoutParams(rowParams);

            LinearLayout left = new LinearLayout(requireContext());
            left.setOrientation(LinearLayout.VERTICAL);
            left.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView name = new TextView(requireContext());
            name.setText(session.exercise.displayName + " · " + session.mode.label);
            name.setTextColor(requireContext().getColor(R.color.text));
            name.setTextSize(14f);
            name.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            left.addView(name);

            TextView when = new TextView(requireContext());
            when.setText(UiUtils.sessionWhen(session.timestamp));
            when.setTextColor(requireContext().getColor(R.color.text_faint));
            when.setTextSize(11f);
            left.addView(when);
            row.addView(left);

            LinearLayout right = new LinearLayout(requireContext());
            right.setOrientation(LinearLayout.VERTICAL);
            right.setGravity(Gravity.END);

            TextView reps = new TextView(requireContext());
            reps.setText("+" + UiUtils.number(session.reps) + " reps");
            reps.setTextColor(session.mode == WorkoutSession.Mode.MAX
                    ? requireContext().getColor(R.color.accent) : requireContext().getColor(R.color.teal));
            reps.setTextSize(17f);
            reps.setGravity(Gravity.END);
            reps.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
            right.addView(reps);

            TextView duration = new TextView(requireContext());
            duration.setText("Time " + UiUtils.duration(session.durationSeconds));
            duration.setTextColor(requireContext().getColor(R.color.text_faint));
            duration.setTextSize(11f);
            duration.setGravity(Gravity.END);
            right.addView(duration);

            row.addView(right);
            recentContainer.addView(row);
        }
    }
}
