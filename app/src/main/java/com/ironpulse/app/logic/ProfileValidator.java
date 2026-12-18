package com.ironpulse.app.logic;

import java.util.Locale;
import java.util.regex.Pattern;

public final class ProfileValidator {
    private static final Pattern EMAIL = Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

    private ProfileValidator() {
    }

    public static final class Result {
        public final String fullName;
        public final int age;
        public final String email;
        public final String nameError;
        public final String ageError;
        public final String emailError;

        Result(String fullName, int age, String email, String nameError, String ageError, String emailError) {
            this.fullName = fullName;
            this.age = age;
            this.email = email;
            this.nameError = nameError;
            this.ageError = ageError;
            this.emailError = emailError;
        }

        public boolean isValid() {
            return nameError == null && ageError == null && emailError == null;
        }
    }

    public static Result validate(String rawName, String rawAge, String rawEmail) {
        String name = rawName == null ? "" : rawName.trim().replaceAll("\\s+", " ");
        String ageText = rawAge == null ? "" : rawAge.trim();
        String email = rawEmail == null ? "" : rawEmail.trim().toLowerCase(Locale.US);

        String nameError = null;
        if (name.isEmpty()) {
            nameError = "Enter your full name.";
        } else if (name.length() < 2) {
            nameError = "Name must have at least 2 characters.";
        } else if (name.length() > 60) {
            nameError = "Name must be 60 characters or fewer.";
        } else if (!name.matches(".*[A-Za-z\\p{L}].*")) {
            nameError = "Name must include letters.";
        }

        String ageError = null;
        int age = 0;
        if (ageText.isEmpty()) {
            ageError = "Enter your age.";
        } else {
            try {
                age = Integer.parseInt(ageText);
                if (age < 8 || age > 100) {
                    ageError = "Age must be between 8 and 100.";
                }
            } catch (NumberFormatException exception) {
                ageError = "Age must be a whole number.";
            }
        }

        String emailError = null;
        if (email.isEmpty()) {
            emailError = "Enter your email.";
        } else if (!EMAIL.matcher(email).matches()) {
            emailError = "Enter a valid email, like name@example.com.";
        }

        return new Result(name, age, email, nameError, ageError, emailError);
    }
}
