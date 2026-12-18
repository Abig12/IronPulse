package com.ironpulse.app.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.ironpulse.app.R;
import com.ironpulse.app.data.AppRepository;
import com.ironpulse.app.logic.StatsCalculator;
import com.ironpulse.app.model.Profile;

public class ProfileFragment extends Fragment {
    private TextView tvAvatar;
    private TextView tvProfileName;
    private TextView tvProfileDetails;
    private TextView tvProfileMember;
    private TextView tvProfileLifetime;
    private TextView tvProfileSessions;
    private TextView tvProfileActiveDays;
    private TextView tvProfileExtra;
    private MaterialSwitch switchVoice;
    private MaterialSwitch switchSound;
    private MaterialSwitch switchHaptics;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_profile, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        tvAvatar = view.findViewById(R.id.tv_avatar);
        tvProfileName = view.findViewById(R.id.tv_profile_name);
        tvProfileDetails = view.findViewById(R.id.tv_profile_details);
        tvProfileMember = view.findViewById(R.id.tv_profile_member);
        tvProfileLifetime = view.findViewById(R.id.tv_profile_lifetime);
        tvProfileSessions = view.findViewById(R.id.tv_profile_sessions);
        tvProfileActiveDays = view.findViewById(R.id.tv_profile_active_days);
        tvProfileExtra = view.findViewById(R.id.tv_profile_extra);
        switchVoice = view.findViewById(R.id.switch_voice);
        switchSound = view.findViewById(R.id.switch_sound);
        switchHaptics = view.findViewById(R.id.switch_haptics);

        MaterialButton editButton = view.findViewById(R.id.btn_edit_profile);
        editButton.setOnClickListener(v -> {
            Intent intent = new Intent(requireContext(), OnboardingActivity.class);
            intent.putExtra(OnboardingActivity.EXTRA_EDIT, true);
            startActivity(intent);
        });

        MaterialButton resetButton = view.findViewById(R.id.btn_reset_progress);
        resetButton.setOnClickListener(v -> confirmReset());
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
        tvAvatar.setText(profile.initials());
        tvProfileName.setText(profile.fullName);
        tvProfileDetails.setText(profile.age + " years · " + profile.email);
        tvProfileMember.setText(UiUtils.memberSince(profile.createdAt));

        StatsCalculator.DashboardStats stats = repository.getDashboardStats();
        tvProfileLifetime.setText(UiUtils.number(stats.totalReps));
        tvProfileSessions.setText(UiUtils.number(stats.totalSessions));
        tvProfileActiveDays.setText(UiUtils.number(stats.activeDays));
        tvProfileExtra.setText("Best day: " + UiUtils.number(stats.bestDayReps)
                + " reps · Longest streak: " + UiUtils.number(stats.longestStreak) + " days");

        switchVoice.setOnCheckedChangeListener(null);
        switchVoice.setChecked(repository.isVoiceEnabled());
        switchVoice.setOnCheckedChangeListener((button, checked) -> repository.setVoiceEnabled(checked));

        switchSound.setOnCheckedChangeListener(null);
        switchSound.setChecked(repository.isSoundEnabled());
        switchSound.setOnCheckedChangeListener((button, checked) -> repository.setSoundEnabled(checked));

        switchHaptics.setOnCheckedChangeListener(null);
        switchHaptics.setChecked(repository.isHapticsEnabled());
        switchHaptics.setOnCheckedChangeListener((button, checked) -> repository.setHapticsEnabled(checked));
    }

    private void confirmReset() {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Reset progress?")
                .setMessage("This removes all sets, personal bests and unlocked titles on this phone. "
                        + "Your profile and settings stay.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Reset", (dialog, which) -> {
                    AppRepository.getInstance(requireContext()).resetProgress();
                    refresh();
                    Toast.makeText(requireContext(), "Progress reset.", Toast.LENGTH_SHORT).show();
                })
                .show();
    }
}
