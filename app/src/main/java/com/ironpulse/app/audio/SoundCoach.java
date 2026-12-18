package com.ironpulse.app.audio;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.SoundPool;
import android.os.Handler;
import android.os.Looper;
import android.speech.tts.TextToSpeech;

import com.ironpulse.app.R;

import java.util.Locale;

/**
 * Original synthesized effects plus the phone's built-in English text-to-speech voice.
 * No game audio files are used.
 */
public final class SoundCoach {
    private final SoundPool soundPool;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final int tickId;
    private final int cheerId;
    private final int finishId;

    private TextToSpeech tts;
    private boolean ttsReady;
    private boolean voiceEnabled = true;
    private boolean soundEnabled = true;
    private String pendingSpeech;
    private int utteranceCounter;

    public SoundCoach(Context context) {
        Context appContext = context.getApplicationContext();
        AudioAttributes attributes = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();
        soundPool = new SoundPool.Builder()
                .setMaxStreams(4)
                .setAudioAttributes(attributes)
                .build();
        tickId = soundPool.load(appContext, R.raw.tick, 1);
        cheerId = soundPool.load(appContext, R.raw.cheer, 1);
        finishId = soundPool.load(appContext, R.raw.finish, 1);

        try {
            tts = new TextToSpeech(appContext, status -> mainHandler.post(() -> {
                if (status == TextToSpeech.SUCCESS && tts != null) {
                    ttsReady = true;
                    tts.setLanguage(Locale.US);
                    tts.setSpeechRate(1.08f);
                    tts.setPitch(1.0f);
                    if (pendingSpeech != null && voiceEnabled) {
                        String queued = pendingSpeech;
                        pendingSpeech = null;
                        speakNow(queued);
                    }
                }
            }));
        } catch (RuntimeException exception) {
            tts = null;
        }
    }

    public void setVoiceEnabled(boolean enabled) {
        voiceEnabled = enabled;
        if (!enabled) {
            pendingSpeech = null;
            if (tts != null) {
                try {
                    tts.stop();
                } catch (RuntimeException ignored) {
                    // TTS is optional.
                }
            }
        }
    }

    public void setSoundEnabled(boolean enabled) {
        soundEnabled = enabled;
    }

    public void playTick() {
        if (soundEnabled) {
            soundPool.play(tickId, 0.55f, 0.55f, 1, 0, 1.0f);
        }
    }

    public void playCheer() {
        if (soundEnabled) {
            soundPool.play(cheerId, 0.95f, 0.95f, 2, 0, 1.0f);
        }
    }

    public void playFinish() {
        if (soundEnabled) {
            soundPool.play(finishId, 0.95f, 0.95f, 2, 0, 1.0f);
        }
    }

    /** Speaks with the system English voice. Safe to call before TTS is ready. */
    public void announce(String text) {
        if (!voiceEnabled || text == null || text.trim().isEmpty()) {
            return;
        }
        if (ttsReady && tts != null) {
            speakNow(text);
        } else {
            pendingSpeech = text;
        }
    }

    private void speakNow(String text) {
        try {
            tts.speak(text, TextToSpeech.QUEUE_ADD, null, "ironpulse_" + (utteranceCounter++));
        } catch (RuntimeException ignored) {
            // TTS is optional; the visual celebration still shows.
        }
    }

    public void release() {
        mainHandler.removeCallbacksAndMessages(null);
        if (tts != null) {
            try {
                tts.stop();
                tts.shutdown();
            } catch (RuntimeException ignored) {
                // Nothing to release.
            }
        }
        soundPool.release();
    }
}
