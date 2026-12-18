package com.ironpulse.app.data;

import android.content.Context;
import android.content.SharedPreferences;

import com.ironpulse.app.logic.ProgressRules;
import com.ironpulse.app.logic.StatsCalculator;
import com.ironpulse.app.model.Exercise;
import com.ironpulse.app.model.Profile;
import com.ironpulse.app.model.WorkoutSession;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Offline data store. Everything is kept in private SharedPreferences on this device.
 */
public final class AppRepository {
    public static final String PREFS_NAME = "ironpulse_store";
    private static final String KEY_PROFILE = "profile";
    private static final String KEY_SESSIONS = "sessions";
    private static final String KEY_BESTS = "bests";
    private static final String KEY_VOICE = "voice_enabled";
    private static final String KEY_SOUND = "sound_enabled";
    private static final String KEY_HAPTICS = "haptics_enabled";

    private static AppRepository instance;

    private final Context appContext;
    private final SharedPreferences prefs;

    public static synchronized AppRepository getInstance(Context context) {
        Context app = applicationContext(context);
        if (instance == null || instance.appContext != app) {
            instance = new AppRepository(app);
        }
        return instance;
    }

    public AppRepository(Context context) {
        this.appContext = applicationContext(context);
        this.prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    private static Context applicationContext(Context context) {
        Context app = context.getApplicationContext();
        return app != null ? app : context;
    }

    public synchronized Profile getProfile() {
        String raw = prefs.getString(KEY_PROFILE, null);
        if (raw == null) {
            return null;
        }
        try {
            return Profile.fromJson(new JSONObject(raw));
        } catch (JSONException exception) {
            return null;
        }
    }

    public synchronized void saveProfile(Profile profile) {
        prefs.edit().putString(KEY_PROFILE, profile.toJson().toString()).commit();
    }

    public synchronized List<WorkoutSession> getSessions() {
        List<WorkoutSession> sessions = new ArrayList<>();
        JSONArray array = readArray(prefs.getString(KEY_SESSIONS, "[]"));
        for (int i = 0; i < array.length(); i++) {
            JSONObject object = array.optJSONObject(i);
            WorkoutSession session = WorkoutSession.fromJson(object);
            if (session != null) {
                sessions.add(session);
            }
        }
        return sessions;
    }

    /**
     * Saves a set. A Max Challenge set replaces the personal best only when it is higher.
     *
     * @return true when this set is a new Max Challenge personal best.
     */
    public synchronized boolean saveSession(WorkoutSession session) {
        if (session == null || session.reps <= 0) {
            return false;
        }
        EnumMap<Exercise, Integer> bests = getBestsInternal();
        boolean newBest = session.mode == WorkoutSession.Mode.MAX
                && session.reps > bests.getOrDefault(session.exercise, 0);
        if (newBest) {
            bests.put(session.exercise, session.reps);
        }

        JSONArray array = readArray(prefs.getString(KEY_SESSIONS, "[]"));
        array.put(session.toJson());
        JSONObject bestsJson = new JSONObject();
        try {
            for (Map.Entry<Exercise, Integer> entry : bests.entrySet()) {
                bestsJson.put(entry.getKey().id, entry.getValue());
            }
        } catch (JSONException ignored) {
            // String keys and integer values only.
        }
        prefs.edit()
                .putString(KEY_SESSIONS, array.toString())
                .putString(KEY_BESTS, bestsJson.toString())
                .commit();
        return newBest;
    }

    public synchronized EnumMap<Exercise, Integer> getBests() {
        return getBestsInternal();
    }

    private EnumMap<Exercise, Integer> getBestsInternal() {
        EnumMap<Exercise, Integer> bests = new EnumMap<>(Exercise.class);
        for (Exercise exercise : Exercise.values()) {
            bests.put(exercise, 0);
        }
        String raw = prefs.getString(KEY_BESTS, null);
        if (raw == null) {
            return bests;
        }
        try {
            JSONObject object = new JSONObject(raw);
            for (Exercise exercise : Exercise.values()) {
                bests.put(exercise, Math.max(0, object.optInt(exercise.id, 0)));
            }
        } catch (JSONException ignored) {
            // Return zeroed bests for corrupt data.
        }
        return bests;
    }

    public synchronized int getBest(Exercise exercise) {
        return getBestsInternal().getOrDefault(exercise, 0);
    }

    public synchronized int getLifetimeReps(Exercise exercise) {
        int total = 0;
        for (WorkoutSession session : getSessions()) {
            if (session.exercise == exercise) {
                total += session.reps;
            }
        }
        return total;
    }

    public synchronized StatsCalculator.DashboardStats getDashboardStats() {
        return StatsCalculator.compute(getSessions(), LocalDate.now(), ZoneId.systemDefault());
    }

    /** Titles crossed by adding sessionReps to the exercise lifetime total. */
    public synchronized List<ProgressRules.TitleTier> newTitlesForSession(Exercise exercise, int sessionReps) {
        int before = getLifetimeReps(exercise);
        return ProgressRules.unlockedBetween(exercise, before, before + Math.max(0, sessionReps));
    }

    public synchronized boolean isVoiceEnabled() {
        return prefs.getBoolean(KEY_VOICE, true);
    }

    public synchronized boolean isSoundEnabled() {
        return prefs.getBoolean(KEY_SOUND, true);
    }

    public synchronized boolean isHapticsEnabled() {
        return prefs.getBoolean(KEY_HAPTICS, true);
    }

    public synchronized void setVoiceEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_VOICE, enabled).commit();
    }

    public synchronized void setSoundEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_SOUND, enabled).commit();
    }

    public synchronized void setHapticsEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_HAPTICS, enabled).commit();
    }

    /** Clears workout history and bests, but keeps the profile and settings. */
    public synchronized void resetProgress() {
        prefs.edit().remove(KEY_SESSIONS).remove(KEY_BESTS).commit();
    }

    public static List<WorkoutSession> emptySessions() {
        return Collections.emptyList();
    }

    private static JSONArray readArray(String raw) {
        if (raw == null) {
            return new JSONArray();
        }
        try {
            return new JSONArray(raw);
        } catch (JSONException exception) {
            return new JSONArray();
        }
    }
}
