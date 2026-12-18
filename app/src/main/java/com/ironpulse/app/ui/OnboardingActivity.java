package com.ironpulse.app.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputLayout;
import com.ironpulse.app.R;
import com.ironpulse.app.data.AppRepository;
import com.ironpulse.app.logic.ProfileValidator;
import com.ironpulse.app.model.Profile;

/**
 * First-run profile form. Also used in edit mode from the Profile tab.
 */
public class OnboardingActivity extends AppCompatActivity {
    public static final String EXTRA_EDIT = "edit_profile";

    private TextInputLayout nameLayout;
    private TextInputLayout ageLayout;
    private TextInputLayout emailLayout;
    private EditText nameInput;
    private EditText ageInput;
    private EditText emailInput;
    private AppRepository repository;
    @Nullable
    private Profile existingProfile;
    private boolean editMode;
    private boolean navigating;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        repository = AppRepository.getInstance(this);
        existingProfile = repository.getProfile();
        editMode = getIntent().getBooleanExtra(EXTRA_EDIT, false);

        if (existingProfile != null && !editMode) {
            openMain();
            return;
        }

        setContentView(R.layout.activity_onboarding);
        UiUtils.applySystemBars(this);
        applyInsets(findViewById(R.id.onboarding_root));

        nameLayout = findViewById(R.id.til_name);
        ageLayout = findViewById(R.id.til_age);
        emailLayout = findViewById(R.id.til_email);
        nameInput = findViewById(R.id.et_name);
        ageInput = findViewById(R.id.et_age);
        emailInput = findViewById(R.id.et_email);
        MaterialButton continueButton = findViewById(R.id.btn_continue);

        if (editMode && existingProfile != null) {
            ((android.widget.TextView) findViewById(R.id.tv_onboarding_title))
                    .setText(R.string.edit_title);
            continueButton.setText(R.string.action_save_profile);
            nameInput.setText(existingProfile.fullName);
            ageInput.setText(String.valueOf(existingProfile.age));
            emailInput.setText(existingProfile.email);
        }

        continueButton.setOnClickListener(view -> submit());
        emailInput.setOnEditorActionListener((view, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                submit();
                return true;
            }
            return false;
        });
    }

    private void applyInsets(View root) {
        ViewCompat.setOnApplyWindowInsetsListener(root, (view, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });
    }

    private void submit() {
        if (navigating) {
            return;
        }
        ProfileValidator.Result result = ProfileValidator.validate(
                textOf(nameInput), textOf(ageInput), textOf(emailInput));
        nameLayout.setError(result.nameError);
        ageLayout.setError(result.ageError);
        emailLayout.setError(result.emailError);
        if (!result.isValid()) {
            if (result.nameError != null) {
                nameInput.requestFocus();
            } else if (result.ageError != null) {
                ageInput.requestFocus();
            } else {
                emailInput.requestFocus();
            }
            return;
        }

        long createdAt = existingProfile != null ? existingProfile.createdAt : System.currentTimeMillis();
        repository.saveProfile(new Profile(result.fullName, result.age, result.email, createdAt));

        if (editMode) {
            navigating = true;
            finish();
        } else {
            openMain();
        }
    }

    private static String textOf(EditText editText) {
        return editText.getText() == null ? "" : editText.getText().toString().trim();
    }

    private void openMain() {
        navigating = true;
        startActivity(new Intent(this, MainActivity.class));
        finish();
    }

}
