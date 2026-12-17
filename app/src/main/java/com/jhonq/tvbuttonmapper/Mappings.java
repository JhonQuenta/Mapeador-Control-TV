package com.jhonq.tvbuttonmapper;

import android.content.Context;
import android.content.SharedPreferences;
import android.view.KeyEvent;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Almacena y consulta los mapeos de teclas en SharedPreferences.
 */
public final class Mappings {

    public static final String PREFS = "tv_button_mapper";

    public static final String KEY_CUSTOM_KEYS = "custom_keys";
    public static final String KEY_DETECTOR_ENABLED = "detector_enabled";
    public static final String KEY_LAST_CODE = "last_key_code";
    public static final String KEY_LAST_NAME = "last_key_name";
    public static final String KEY_LAST_CONSUMED = "last_key_consumed";
    public static final String KEY_LAST_TIME = "last_key_time";
    public static final String KEY_SERVICE_CONNECTED = "service_connected";

    public static final int KEY_RED = KeyEvent.KEYCODE_PROG_RED;       // 183
    public static final int KEY_GREEN = KeyEvent.KEYCODE_PROG_GREEN;   // 184
    public static final int KEY_YELLOW = KeyEvent.KEYCODE_PROG_YELLOW; // 185
    public static final int KEY_BLUE = KeyEvent.KEYCODE_PROG_BLUE;     // 186

    /** Orden en el que se muestran los botones de color en la interfaz. */
    public static final int[] COLOR_KEYS = {KEY_RED, KEY_YELLOW, KEY_BLUE, KEY_GREEN};

    private Mappings() {
    }

    private static SharedPreferences prefs(Context context) {
        return context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    private static String mappingKey(int keyCode) {
        return "mapping_" + keyCode;
    }

    public static boolean isColorKey(int keyCode) {
        return keyCode == KEY_RED || keyCode == KEY_GREEN
                || keyCode == KEY_YELLOW || keyCode == KEY_BLUE;
    }

    /** Mapeo por defecto de los botones de color. */
    public static KeyAction defaultAction(int keyCode) {
        if (keyCode == KEY_RED) {
            return KeyAction.BACK;
        }
        if (keyCode == KEY_YELLOW) {
            return KeyAction.VOLUME_UP;
        }
        if (keyCode == KEY_BLUE) {
            return KeyAction.VOLUME_DOWN;
        }
        if (keyCode == KEY_GREEN) {
            return KeyAction.VOLUME_MUTE;
        }
        return null;
    }

    /**
     * Indica si el servicio debe interceptar esta tecla.
     * Los botones de color siempre se interceptan (aunque su acción sea NONE);
     * las teclas personalizadas solo si el usuario las añadió.
     */
    public static boolean isMapped(Context context, int keyCode) {
        SharedPreferences p = prefs(context);
        return p.contains(mappingKey(keyCode)) || isColorKey(keyCode);
    }

    /** Devuelve la acción asignada, o null si la tecla no está mapeada. */
    public static KeyAction getAction(Context context, int keyCode) {
        SharedPreferences p = prefs(context);
        String raw = p.getString(mappingKey(keyCode), null);
        if (raw != null) {
            try {
                return KeyAction.valueOf(raw);
            } catch (IllegalArgumentException ignored) {
                // Valor antiguo o corrupto: se usa el valor por defecto.
            }
        }
        return defaultAction(keyCode);
    }

    public static void setAction(Context context, int keyCode, KeyAction action) {
        prefs(context).edit().putString(mappingKey(keyCode), action.name()).apply();
    }

    public static KeyAction cycleAction(Context context, int keyCode) {
        KeyAction current = getAction(context, keyCode);
        KeyAction[] values = KeyAction.values();
        int nextIndex = current == null ? 0 : (current.ordinal() + 1) % values.length;
        KeyAction next = values[nextIndex];
        setAction(context, keyCode, next);
        return next;
    }

    /** Botones de color (siempre presentes) seguidos de las teclas personalizadas. */
    public static List<Integer> getMappedKeys(Context context) {
        List<Integer> keys = new ArrayList<>();
        for (int keyCode : COLOR_KEYS) {
            keys.add(keyCode);
        }
        List<Integer> custom = new ArrayList<>();
        for (String raw : prefs(context).getStringSet(KEY_CUSTOM_KEYS, Collections.<String>emptySet())) {
            try {
                int keyCode = Integer.parseInt(raw);
                if (!isColorKey(keyCode) && !custom.contains(keyCode)) {
                    custom.add(keyCode);
                }
            } catch (NumberFormatException ignored) {
                // Entrada corrupta: se ignora.
            }
        }
        Collections.sort(custom);
        keys.addAll(custom);
        return keys;
    }

    public static boolean addCustomKey(Context context, int keyCode) {
        if (isColorKey(keyCode)) {
            return false;
        }
        SharedPreferences p = prefs(context);
        Set<String> updated = new HashSet<>(p.getStringSet(KEY_CUSTOM_KEYS, Collections.<String>emptySet()));
        if (!updated.add(String.valueOf(keyCode))) {
            return false;
        }
        p.edit()
                .putStringSet(KEY_CUSTOM_KEYS, updated)
                .putString(mappingKey(keyCode), KeyAction.NONE.name())
                .apply();
        return true;
    }

    public static boolean removeCustomKey(Context context, int keyCode) {
        if (isColorKey(keyCode)) {
            return false;
        }
        SharedPreferences p = prefs(context);
        Set<String> updated = new HashSet<>(p.getStringSet(KEY_CUSTOM_KEYS, Collections.<String>emptySet()));
        if (!updated.remove(String.valueOf(keyCode))) {
            return false;
        }
        p.edit()
                .putStringSet(KEY_CUSTOM_KEYS, updated)
                .remove(mappingKey(keyCode))
                .apply();
        return true;
    }

    /** Vuelve a los mapeos por defecto (Rojo=Atrás, Amarillo=Subir, Azul=Bajar, Verde=Silenciar). */
    public static void reset(Context context) {
        SharedPreferences p = prefs(context);
        SharedPreferences.Editor editor = p.edit();
        for (int keyCode : COLOR_KEYS) {
            editor.remove(mappingKey(keyCode));
        }
        for (String raw : p.getStringSet(KEY_CUSTOM_KEYS, Collections.<String>emptySet())) {
            try {
                editor.remove(mappingKey(Integer.parseInt(raw)));
            } catch (NumberFormatException ignored) {
                // Entrada corrupta: se ignora.
            }
        }
        editor.remove(KEY_CUSTOM_KEYS);
        editor.apply();
    }

    public static boolean isDetectorEnabled(Context context) {
        return prefs(context).getBoolean(KEY_DETECTOR_ENABLED, true);
    }

    public static void setDetectorEnabled(Context context, boolean enabled) {
        prefs(context).edit().putBoolean(KEY_DETECTOR_ENABLED, enabled).apply();
    }

    /** Nombre legible para un código de tecla. */
    public static String displayName(int keyCode) {
        switch (keyCode) {
            case KEY_RED:
                return "Rojo";
            case KEY_GREEN:
                return "Verde";
            case KEY_YELLOW:
                return "Amarillo";
            case KEY_BLUE:
                return "Azul";
            case KeyEvent.KEYCODE_MENU:
                return "Menú";
            case KeyEvent.KEYCODE_SETTINGS:
                return "Ajustes";
            case KeyEvent.KEYCODE_INFO:
                return "Info";
            default:
                String raw = KeyEvent.keyCodeToString(keyCode);
                if (raw != null && raw.startsWith("KEYCODE_")) {
                    return raw.substring("KEYCODE_".length());
                }
                return raw != null ? raw : ("Tecla " + keyCode);
        }
    }
}
