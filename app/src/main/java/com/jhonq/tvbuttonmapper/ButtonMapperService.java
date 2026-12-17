package com.jhonq.tvbuttonmapper;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.media.AudioManager;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.accessibility.AccessibilityEvent;
import android.widget.Toast;

/**
 * Servicio de accesibilidad que escucha las teclas del control de forma global
 * y ejecuta la acción configurada para cada una.
 */
public class ButtonMapperService extends AccessibilityService {

    private AudioManager audioManager;
    private SharedPreferences prefs;
    private long lastVolumeToastAt = 0L;

    @Override
    public void onServiceConnected() {
        super.onServiceConnected();
        prefs = getSharedPreferences(Mappings.PREFS, MODE_PRIVATE);
        prefs.edit().putBoolean(Mappings.KEY_SERVICE_CONNECTED, true).apply();
        audioManager = (AudioManager) getSystemService(Context.AUDIO_SERVICE);

        // En Android TV, FEEDBACK_GENERIC hace que una pulsación corta de OK/DPAD_CENTER
        // se comporte como pulsación larga (abre menús contextuales). Con FEEDBACK_HAPTIC
        // la navegación y el botón central vuelven a funcionar con normalidad.
        // Ver: https://github.com/keymapperorg/KeyMapper/issues/2210
        AccessibilityServiceInfo info = getServiceInfo();
        if (info != null) {
            info.feedbackType = AccessibilityServiceInfo.FEEDBACK_HAPTIC;
            setServiceInfo(info);
        }
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        // No se necesita leer eventos de la interfaz; solo teclas.
    }

    @Override
    public void onInterrupt() {
        // Nada que interrumpir.
    }

    @Override
    public boolean onKeyEvent(KeyEvent event) {
        if (prefs == null) {
            prefs = getSharedPreferences(Mappings.PREFS, MODE_PRIVATE);
        }
        final int keyCode = event.getKeyCode();
        final int action = event.getAction();
        if (action != KeyEvent.ACTION_DOWN && action != KeyEvent.ACTION_UP) {
            return false;
        }

        if (action == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
            recordDetectorKey(keyCode);
        }

        KeyAction mapped = Mappings.getAction(this, keyCode);
        if (mapped == null) {
            return false; // Tecla no mapeada: la TV la recibe como siempre.
        }

        if (action == KeyEvent.ACTION_DOWN) {
            boolean repeated = event.getRepeatCount() > 0;
            if (!repeated || mapped.repeatable) {
                perform(mapped, !repeated);
            }
        }
        // Se consume también el ACTION_UP para que la tecla no llegue a la TV.
        return true;
    }

    private void recordDetectorKey(int keyCode) {
        if (!Mappings.isDetectorEnabled(this) || isNoiseKey(keyCode)) {
            return;
        }
        boolean consumed = Mappings.isMapped(this, keyCode);
        prefs.edit()
                .putInt(Mappings.KEY_LAST_CODE, keyCode)
                .putString(Mappings.KEY_LAST_NAME, KeyEvent.keyCodeToString(keyCode))
                .putBoolean(Mappings.KEY_LAST_CONSUMED, consumed)
                .putLong(Mappings.KEY_LAST_TIME, System.currentTimeMillis())
                .apply();
    }

    /** Teclas de navegación y volumen que no interesan al detector. */
    private static boolean isNoiseKey(int keyCode) {
        switch (keyCode) {
            case KeyEvent.KEYCODE_DPAD_UP:
            case KeyEvent.KEYCODE_DPAD_DOWN:
            case KeyEvent.KEYCODE_DPAD_LEFT:
            case KeyEvent.KEYCODE_DPAD_RIGHT:
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_BACK:
            case KeyEvent.KEYCODE_HOME:
            case KeyEvent.KEYCODE_VOLUME_UP:
            case KeyEvent.KEYCODE_VOLUME_DOWN:
            case KeyEvent.KEYCODE_VOLUME_MUTE:
            case KeyEvent.KEYCODE_UNKNOWN:
                return true;
            default:
                return false;
        }
    }

    private void perform(KeyAction action, boolean showToast) {
        switch (action) {
            case BACK:
                performGlobalAction(GLOBAL_ACTION_BACK);
                break;
            case HOME:
                performGlobalAction(GLOBAL_ACTION_HOME);
                break;
            case RECENTS:
                performGlobalAction(GLOBAL_ACTION_RECENTS);
                break;
            case VOLUME_UP:
                adjustVolume(AudioManager.ADJUST_RAISE, showToast);
                break;
            case VOLUME_DOWN:
                adjustVolume(AudioManager.ADJUST_LOWER, showToast);
                break;
            case VOLUME_MUTE:
                toggleMute(showToast);
                break;
            case NONE:
            default:
                // Se consume la tecla y no se hace nada.
                break;
        }
    }

    private void adjustVolume(int direction, boolean showToast) {
        if (audioManager == null) {
            return;
        }
        audioManager.adjustStreamVolume(AudioManager.STREAM_MUSIC, direction, 0);
        if (!showToast) {
            return;
        }
        int current = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC);
        int max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
        int percent = max > 0 ? Math.round(current * 100f / max) : 0;
        long now = SystemClock.elapsedRealtime();
        if (now - lastVolumeToastAt > 200) {
            lastVolumeToastAt = now;
            Toast.makeText(getApplicationContext(), "Volumen " + percent + "%", Toast.LENGTH_SHORT).show();
        }
    }

    private void toggleMute(boolean showToast) {
        if (audioManager == null) {
            return;
        }
        boolean muted = audioManager.isStreamMute(AudioManager.STREAM_MUSIC);
        audioManager.adjustStreamVolume(
                AudioManager.STREAM_MUSIC,
                muted ? AudioManager.ADJUST_UNMUTE : AudioManager.ADJUST_MUTE,
                0);
        if (showToast) {
            Toast.makeText(getApplicationContext(), muted ? "Sonido activado" : "Silenciado", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public boolean onUnbind(Intent intent) {
        if (prefs != null) {
            prefs.edit().putBoolean(Mappings.KEY_SERVICE_CONNECTED, false).apply();
        }
        return super.onUnbind(intent);
    }

    @Override
    public void onDestroy() {
        if (prefs == null) {
            prefs = getSharedPreferences(Mappings.PREFS, MODE_PRIVATE);
        }
        prefs.edit().putBoolean(Mappings.KEY_SERVICE_CONNECTED, false).apply();
        super.onDestroy();
    }
}
