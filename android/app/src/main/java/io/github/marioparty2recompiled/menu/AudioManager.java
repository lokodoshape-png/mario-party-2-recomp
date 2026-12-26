package io.github.marioparty2recompiled.menu;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;
import android.media.MediaPlayer;

import java.util.EnumMap;

import io.github.marioparty2recompiled.R;

/**
 * The menu's sounds, made here from sine waves, and its music (res/raw/menu_music.ogg, by tools/menu_music.py): nothing in
 * them is the game's.
 */
final class AudioManager {
    enum Sound { MOVE, SELECT, BACK, STAR, COIN }

    private static final int RATE = 44100;
    private final EnumMap<Sound, AudioTrack> tracks = new EnumMap<>(Sound.class);
    boolean enabled = true;

    private static final float LOUDNESS = 0.55f;
    private MediaPlayer music = null;
    private boolean musicOn = true, musicDue = false, inFront = true;

    /** Takes a while: off the UI thread. */
    void load() {
        make(Sound.MOVE, 0.07f, new float[][] { { 0, 740, 0.35f } });
        make(Sound.SELECT, 0.28f, new float[][] { { 0, 659, 0.4f }, { 0.06f, 880, 0.4f }, { 0.12f, 1319, 0.45f } });
        make(Sound.BACK, 0.2f, new float[][] { { 0, 587, 0.35f }, { 0.07f, 392, 0.35f } });
        make(Sound.COIN, 0.35f, new float[][] { { 0, 1175, 0.3f }, { 0.08f, 1760, 0.35f } });
        make(Sound.STAR, 1.1f, new float[][] { { 0, 523, 0.3f }, { 0.09f, 659, 0.3f }, { 0.18f, 784, 0.3f }, { 0.27f, 1047, 0.3f }, { 0.4f, 1568, 0.25f }, { 0.4f, 1319, 0.2f } });
    }

    // notes: when each starts (seconds), its pitch and its loudness. Each fades out by the sound's end.
    private void make(Sound sound, float seconds, float[][] notes) {
        short[] samples = new short[(int) (seconds * RATE)];
        for (int i = 0; i < samples.length; i++) {
            float t = i / (float) RATE, value = 0;
            for (float[] note : notes) {
                float at = t - note[0];
                if (at >= 0) {
                    double angle = 2 * Math.PI * note[1] * at;
                    float fade = (float) Math.exp(-at * 9) * Math.min(1, at * 400);
                    value += note[2] * fade * (float) (Math.sin(angle) + 0.25 * Math.sin(2 * angle) + 0.12 * Math.sin(3 * angle));
                }
            }
            float end = Math.min(1, (samples.length - i) / (0.01f * RATE));
            samples[i] = (short) (Math.max(-1, Math.min(1, value * end * 0.6f)) * 32767);
        }
        try {
            AudioTrack track = new AudioTrack.Builder()
                .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                .setAudioFormat(new AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setTransferMode(AudioTrack.MODE_STATIC).setBufferSizeInBytes(samples.length * 2).build();
            track.write(samples, 0, samples.length);
            synchronized (tracks) {
                tracks.put(sound, track);
            }
        } catch (RuntimeException e) {
            android.util.Log.w("MarioParty2", "No menu sound", e);
        }
    }

    void play(Sound sound) {
        synchronized (tracks) {
            AudioTrack track = tracks.get(sound);
            if (!enabled || track == null || track.getState() != AudioTrack.STATE_INITIALIZED) {
                return;
            }
            track.stop();
            track.setPlaybackHeadPosition(0);
            track.play();
        }
    }

    // The music. It plays while it's on, due (from the intro's end to the game's start) and the app is in front.

    void musicOn(boolean on) {
        musicOn = on;
        updateMusic();
    }

    boolean musicOn() {
        return musicOn;
    }

    void inFront(boolean value) {
        inFront = value;
        updateMusic();
    }

    void startMusic(Context context) {
        if (music == null) {
            // Null where the phone can't open it: the menu is silent then.
            music = MediaPlayer.create(context, R.raw.menu_music, new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build(), android.media.AudioManager.AUDIO_SESSION_ID_GENERATE);
            if (music != null) {
                music.setLooping(true);
            }
        }
        musicDue = true;
        fadeMusic(1);
        updateMusic();
    }

    /** level: 0 to 1. */
    void fadeMusic(float level) {
        if (music != null) {
            music.setVolume(level * LOUDNESS, level * LOUDNESS);
        }
    }

    private void updateMusic() {
        if (music == null) {
            return;
        }
        boolean play = musicOn && musicDue && inFront;
        if (play && !music.isPlaying()) {
            music.start();
        } else if (!play && music.isPlaying()) {
            music.pause();
        }
    }

    void release() {
        if (music != null) {
            music.release();
            music = null;
        }
        synchronized (tracks) {
            for (AudioTrack track : tracks.values()) {
                track.release();
            }
            tracks.clear();
        }
    }
}
