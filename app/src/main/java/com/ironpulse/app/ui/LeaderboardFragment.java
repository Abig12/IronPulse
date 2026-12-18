package com.ironpulse.app.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.ChipGroup;
import com.ironpulse.app.R;
import com.ironpulse.app.data.AppRepository;
import com.ironpulse.app.logic.Leaderboard;
import com.ironpulse.app.model.Exercise;
import com.ironpulse.app.model.Profile;

import java.util.List;
import java.util.Locale;

public class LeaderboardFragment extends Fragment {
    private static final String ARG_EXERCISE = "exercise";

    private Exercise currentExercise = Exercise.PUSH_UP;
    private ChipGroup chipGroup;
    private LeaderboardAdapter adapter;
    private RecyclerView recyclerView;
    private TextView tvYourBestKicker;
    private TextView tvYourBest;
    private TextView tvYourRank;
    private TextView tvYourHint;
    private TextView tvBoardCaption;
    private MaterialButton btnEnterChallenge;

    public static LeaderboardFragment newInstance(Exercise exercise) {
        LeaderboardFragment fragment = new LeaderboardFragment();
        Bundle args = new Bundle();
        args.putString(ARG_EXERCISE, exercise.id);
        fragment.setArguments(args);
        return fragment;
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (getArguments() != null) {
            Exercise fromArgs = Exercise.fromId(getArguments().getString(ARG_EXERCISE));
            if (fromArgs != null) {
                currentExercise = fromArgs;
            }
        }
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_leaderboard, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        chipGroup = view.findViewById(R.id.rank_chip_group);
        recyclerView = view.findViewById(R.id.leaderboard_list);
        tvYourBestKicker = view.findViewById(R.id.tv_your_best_kicker);
        tvYourBest = view.findViewById(R.id.tv_your_best);
        tvYourRank = view.findViewById(R.id.tv_your_rank);
        tvYourHint = view.findViewById(R.id.tv_your_hint);
        tvBoardCaption = view.findViewById(R.id.tv_board_caption);
        btnEnterChallenge = view.findViewById(R.id.btn_enter_challenge);

        adapter = new LeaderboardAdapter();
        recyclerView.setLayoutManager(new LinearLayoutManager(requireContext()));
        recyclerView.setAdapter(adapter);
        recyclerView.setHasFixedSize(false);

        chipGroup.check(chipIdFor(currentExercise));
        chipGroup.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) {
                return;
            }
            Exercise selected = exerciseForChip(checkedIds.get(0));
            if (selected != null && selected != currentExercise) {
                currentExercise = selected;
                refresh();
            }
        });

        btnEnterChallenge.setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                if (currentExercise == null) {
                    currentExercise = Exercise.PUSH_UP;
                }
                ((MainActivity) getActivity()).openTraining(currentExercise, true);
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
        int best = repository.getBest(currentExercise);
        String userName = profile == null ? "You" : profile.fullName;
        List<Leaderboard.Entry> entries = Leaderboard.build(currentExercise, best, userName);

        tvYourBestKicker.setText("YOUR BEST · " + currentExercise.displayName.toUpperCase(Locale.US));
        tvBoardCaption.setText("TOP ATHLETES · " + currentExercise.displayName.toUpperCase(Locale.US));
        tvYourBest.setText(best > 0 ? UiUtils.number(best) + " reps" : "Not entered");
        btnEnterChallenge.setText(best > 0 ? "Beat your best" : "Enter Max Challenge");

        Leaderboard.Entry userEntry = null;
        for (Leaderboard.Entry entry : entries) {
            if (entry.isUser) {
                userEntry = entry;
                break;
            }
        }
        if (userEntry == null) {
            tvYourRank.setText("—");
            tvYourHint.setText("Finish a Max Challenge set to enter the board.");
        } else {
            tvYourRank.setText("#" + userEntry.rank);
            if (userEntry.rank == 1) {
                tvYourHint.setText("You lead the board. Defend your rank!");
            } else {
                Leaderboard.Entry above = entries.get(userEntry.rank - 2);
                tvYourHint.setText("Next target: " + above.name + " with "
                        + UiUtils.number(above.reps) + " reps. Beat it to climb.");
            }
        }
        adapter.submit(entries);
        recyclerView.scrollToPosition(0);
    }

    private int chipIdFor(Exercise exercise) {
        switch (exercise) {
            case PULL_UP:
                return R.id.rank_chip_pull_up;
            case DIPS:
                return R.id.rank_chip_dips;
            case SIT_UP:
                return R.id.rank_chip_sit_up;
            case SQUAT:
                return R.id.rank_chip_squat;
            case PUSH_UP:
            default:
                return R.id.rank_chip_push_up;
        }
    }

    @Nullable
    private Exercise exerciseForChip(int chipId) {
        if (chipId == R.id.rank_chip_push_up) {
            return Exercise.PUSH_UP;
        } else if (chipId == R.id.rank_chip_pull_up) {
            return Exercise.PULL_UP;
        } else if (chipId == R.id.rank_chip_dips) {
            return Exercise.DIPS;
        } else if (chipId == R.id.rank_chip_sit_up) {
            return Exercise.SIT_UP;
        } else if (chipId == R.id.rank_chip_squat) {
            return Exercise.SQUAT;
        }
        return null;
    }
}
