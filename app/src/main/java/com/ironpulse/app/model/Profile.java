package com.ironpulse.app.model;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.Locale;

public final class Profile {
    public final String fullName;
    public final int age;
    public final String email;
    public final long createdAt;

    public Profile(String fullName, int age, String email, long createdAt) {
        this.fullName = fullName;
        this.age = age;
        this.email = email;
        this.createdAt = createdAt;
    }

    public String firstName() {
        String trimmed = fullName.trim();
        int space = trimmed.indexOf(' ');
        return space > 0 ? trimmed.substring(0, space) : trimmed;
    }

    public String initials() {
        String[] parts = fullName.trim().split("\\s+");
        StringBuilder builder = new StringBuilder();
        for (String part : parts) {
            if (!part.isEmpty() && builder.length() < 2) {
                builder.append(part.substring(0, 1).toUpperCase(Locale.US));
            }
        }
        return builder.length() == 0 ? "IP" : builder.toString();
    }

    public JSONObject toJson() {
        JSONObject object = new JSONObject();
        try {
            object.put("fullName", fullName);
            object.put("age", age);
            object.put("email", email);
            object.put("createdAt", createdAt);
        } catch (JSONException ignored) {
            // All values are primitives, so this cannot fail in normal use.
        }
        return object;
    }

    public static Profile fromJson(JSONObject object) {
        if (object == null) {
            return null;
        }
        String name = object.optString("fullName", "").trim();
        String email = object.optString("email", "").trim();
        int age = object.optInt("age", 0);
        if (name.isEmpty() || email.isEmpty() || age <= 0) {
            return null;
        }
        return new Profile(name, age, email, object.optLong("createdAt", System.currentTimeMillis()));
    }
}
