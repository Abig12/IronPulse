package com.ironpulse.app.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.ironpulse.app.R;
import com.ironpulse.app.data.AppRepository;
import com.ironpulse.app.logic.ProgressRules;
import com.ironpulse.app.model.Exercise;

import java.util.List;

public class TitlesFragment extends Fragment {
    private LinearLayout titlesContainer;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_titles, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        titlesContainer = view.findViewById(R.id.titles_container);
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
        titlesContainer.removeAllViews();
        AppRepository repository = AppRepository.getInstance(requireContext());
        LayoutInflater inflater = LayoutInflater.from(requireContext());
        for (Exercise exercise : Exercise.values()) {
            int lifetime = repository.getLifetimeReps(exercise);
            List<ProgressRules.TitleTier> tiers = ProgressRules.tiers(exercise);
            ProgressRules.TitleTier current = ProgressRules.currentTier(exercise, lifetime);
            ProgressRules.TitleTier next = ProgressRules.nextTier(exercise, lifetime);

            View card = inflater.inflate(R.layout.item_title_card, titlesContainer, false);
            TextView exerciseName = card.findViewById(R.id.tv_title_exercise);
            TextView lifetimeView = card.findViewById(R.id.tv_title_lifetime);
            TextView currentView = card.findViewById(R.id.tv_title_current);
            TextView nextView = card.findViewById(R.id.tv_title_next);
            ProgressBar progress = card.findViewById(R.id.progress_tier);
            LinearLayout tierContainer = card.findViewById(R.id.container_tiers);

            exerciseName.setText(exercise.displayName);
            lifetimeView.setText(UiUtils.number(lifetime) + " lifetime reps");
            currentView.setText(current == null ? ProgressRules.DEFAULT_TITLE : current.title);

            if (next == null) {
                nextView.setText("Ladder complete. You are a Legend.");
                progress.setProgress(100);
            } else {
                int previousReps = current == null ? 0 : current.reps;
                int earned = Math.max(0, lifetime - previousReps);
                int span = Math.max(1, next.reps - previousReps);
                int percent = Math.min(100, Math.round(earned * 100f / span));
                progress.setProgress(percent);
                nextView.setText("Reach " + UiUtils.number(next.reps) + " reps to unlock " + next.title + ".");
            }

            for (int index = 0; index < tiers.size(); index++) {
                ProgressRules.TitleTier tier = tiers.get(index);
                boolean unlocked = lifetime >= tier.reps;
                boolean isNext = !unlocked && (index == 0 || lifetime >= tiers.get(index - 1).reps);

                View row = inflater.inflate(R.layout.item_tier_row, tierContainer, false);
                TextView marker = row.findViewById(R.id.tv_tier_marker);
                TextView name = row.findViewById(R.id.tv_tier_name);
                TextView requirement = row.findViewById(R.id.tv_tier_req);
                TextView status = row.findViewById(R.id.tv_tier_status);

                name.setText(tier.title);
                requirement.setText(UiUtils.number(tier.reps) + " reps");
                if (unlocked) {
                    row.setBackgroundResource(R.drawable.bg_tier_row_unlocked);
                    marker.setBackgroundResource(R.drawable.bg_rank_gold);
                    marker.setText("✓");
                    marker.setTextColor(requireContext().getColor(R.color.accent_ink));
                    name.setTextColor(requireContext().getColor(R.color.accent));
                    status.setText("UNLOCKED");
                    status.setTextColor(requireContext().getColor(R.color.accent));
                } else if (isNext) {
                    row.setBackgroundResource(R.drawable.bg_tier_row_next);
                    marker.setBackgroundResource(R.drawable.bg_rank_default);
                    marker.setText(String.valueOf(index + 1));
                    marker.setTextColor(requireContext().getColor(R.color.teal));
                    name.setTextColor(requireContext().getColor(R.color.teal));
                    status.setText("NEXT");
                    status.setTextColor(requireContext().getColor(R.color.teal));
                } else {
                    row.setBackgroundResource(R.drawable.bg_tier_row);
                    marker.setBackgroundResource(R.drawable.bg_rank_default);
                    marker.setText(String.valueOf(index + 1));
                    marker.setTextColor(requireContext().getColor(R.color.text_faint));
                    name.setTextColor(requireContext().getColor(R.color.text_muted));
                    status.setText("LOCKED");
                    status.setTextColor(requireContext().getColor(R.color.text_faint));
                }
                tierContainer.addView(row);
            }
            titlesContainer.addView(card);
        }
    }
}
