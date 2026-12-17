package com.jhonq.tvbuttonmapper;

import android.accessibilityservice.AccessibilityServiceInfo;
import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.accessibility.AccessibilityManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Pantalla principal: estado del servicio, mapeo de botones y detector de teclas.
 * Toda la interfaz se construye por código para no depender de AndroidX.
 */
public class MainActivity extends Activity {

    private static final int COLOR_BG = Color.rgb(14, 17, 23);
    private static final int COLOR_CARD = Color.rgb(22, 27, 34);
    private static final int COLOR_TEXT = Color.rgb(230, 237, 243);
    private static final int COLOR_MUTED = Color.rgb(154, 164, 178);
    private static final int COLOR_DIM = Color.rgb(125, 133, 144);
    private static final int COLOR_ACCENT = Color.rgb(79, 195, 247);
    private static final int COLOR_GREEN = Color.rgb(86, 211, 100);
    private static final int COLOR_YELLOW = Color.rgb(255, 213, 79);
    private static final int COLOR_RED = Color.rgb(255, 107, 107);

    private SharedPreferences prefs;
    private TextView statusView;
    private TextView openSettingsButton;
    private TextView detectorToggle;
    private TextView detectorView;
    private LinearLayout mappingsContainer;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable pollRunnable = new Runnable() {
        @Override
        public void run() {
            refreshDetector();
            handler.postDelayed(this, 400);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences(Mappings.PREFS, MODE_PRIVATE);
        setContentView(buildContent());
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshStatus();
        refreshMappings();
        refreshDetector();
        handler.removeCallbacks(pollRunnable);
        handler.post(pollRunnable);
        if (getCurrentFocus() == null && openSettingsButton != null) {
            openSettingsButton.requestFocus();
        }
    }

    @Override
    protected void onPause() {
        handler.removeCallbacks(pollRunnable);
        super.onPause();
    }

    // ---------------------------------------------------------------------
    // Construcción de la interfaz
    // ---------------------------------------------------------------------

    private View buildContent() {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(COLOR_BG);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int hPad = dp(44);
        root.setPadding(hPad, dp(30), hPad, dp(44));
        scroll.addView(root, new FrameLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        root.addView(textView("Mapeador de Control TV", 30, COLOR_TEXT, true));
        root.addView(textView("Dale una nueva función a los botones que sí funcionan en tu control.", 15, COLOR_MUTED, false),
                topParams(6));

        // Tarjeta de estado del servicio
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(22), dp(20), dp(22), dp(20));
        card.setBackground(rounded(COLOR_CARD, 14));
        root.addView(card, topParams(20));

        statusView = textView("", 17, COLOR_TEXT, true);
        card.addView(statusView);

        openSettingsButton = makeButton("Activar servicio de Accesibilidad");
        openSettingsButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openAccessibilitySettings();
            }
        });
        card.addView(openSettingsButton, topParams(14));

        card.addView(textView(
                "1. Pulsa el botón de arriba.\n" +
                        "2. En Accesibilidad, selecciona «Mapeador de Control TV» y actívalo.\n" +
                        "3. Vuelve a esta app: el estado debe aparecer en verde.",
                13, COLOR_MUTED, false), topParams(12));

        // Mapeos
        root.addView(sectionTitle("BOTONES MAPEADOS"), topParams(28));
        root.addView(textView("Pulsa OK sobre la acción para cambiarla. Los cambios se guardan al instante.",
                13, COLOR_MUTED, false), topParams(4));

        mappingsContainer = new LinearLayout(this);
        mappingsContainer.setOrientation(LinearLayout.VERTICAL);
        root.addView(mappingsContainer, topParams(8));

        TextView addKeyButton = makeButton("Añadir la última tecla detectada a la lista");
        addKeyButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                addLastDetectedKey();
            }
        });
        root.addView(addKeyButton, topParams(10));

        // Detector
        root.addView(sectionTitle("DETECTOR DE BOTONES"), topParams(26));

        detectorToggle = makeButton("");
        detectorToggle.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                boolean enabled = !Mappings.isDetectorEnabled(MainActivity.this);
                Mappings.setDetectorEnabled(MainActivity.this, enabled);
                refreshDetector();
            }
        });
        root.addView(detectorToggle, topParams(10));

        detectorView = textView("", 15, COLOR_TEXT, false);
        detectorView.setPadding(dp(20), dp(16), dp(20), dp(16));
        detectorView.setBackground(rounded(COLOR_CARD, 14));
        root.addView(detectorView, topParams(10));

        // Restablecer
        TextView resetButton = makeButton("Restablecer valores predeterminados");
        resetButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Mappings.reset(MainActivity.this);
                refreshMappings();
                toast("Valores restablecidos");
            }
        });
        root.addView(resetButton, topParams(24));

        root.addView(textView(
                "Consejo: si al pulsar un botón de color el detector no cambia, ese botón no está llegando a Android TV. " +
                        "Prueba con otro botón que sí funcione (TTX, MI, CH LIST, Ajustes...) y añádelo a la lista.",
                12, COLOR_DIM, false), topParams(22));

        return scroll;
    }

    private void refreshMappings() {
        mappingsContainer.removeAllViews();
        List<Integer> keys = Mappings.getMappedKeys(this);
        for (int keyCode : keys) {
            mappingsContainer.addView(buildMappingRow(keyCode));
        }
    }

    private View buildMappingRow(final int keyCode) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(5), 0, dp(5));

        View dot = new View(this);
        dot.setBackground(oval(colorForKey(keyCode)));
        LinearLayout.LayoutParams dotParams = new LinearLayout.LayoutParams(dp(16), dp(16));
        dotParams.setMarginEnd(dp(14));
        row.addView(dot, dotParams);

        LinearLayout labels = new LinearLayout(this);
        labels.setOrientation(LinearLayout.VERTICAL);
        labels.addView(textView(Mappings.displayName(keyCode), 17, COLOR_TEXT, true));
        labels.addView(textView(KeyEvent.keyCodeToString(keyCode) + " · " + keyCode, 12, COLOR_MUTED, false));
        row.addView(labels, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        KeyAction current = Mappings.getAction(this, keyCode);
        final TextView actionButton = makeButton(current != null ? current.label : KeyAction.NONE.label);
        actionButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                KeyAction next = Mappings.cycleAction(MainActivity.this, keyCode);
                actionButton.setText(next.label);
            }
        });
        LinearLayout.LayoutParams actionParams = new LinearLayout.LayoutParams(dp(250), LinearLayout.LayoutParams.WRAP_CONTENT);
        actionParams.setMarginStart(dp(12));
        row.addView(actionButton, actionParams);

        if (!Mappings.isColorKey(keyCode)) {
            TextView removeButton = makeButton("Quitar");
            removeButton.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Mappings.removeCustomKey(MainActivity.this, keyCode);
                    toast("Botón quitado de la lista");
                    refreshMappings();
                }
            });
            LinearLayout.LayoutParams removeParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            removeParams.setMarginStart(dp(8));
            row.addView(removeButton, removeParams);
        }

        return row;
    }

    // ---------------------------------------------------------------------
    // Lógica de la pantalla
    // ---------------------------------------------------------------------

    private void refreshStatus() {
        boolean enabled = isServiceEnabled();
        boolean connected = prefs.getBoolean(Mappings.KEY_SERVICE_CONNECTED, false);
        if (enabled && connected) {
            statusView.setText("● Servicio activo: tus botones mapeados ya funcionan.");
            statusView.setTextColor(COLOR_GREEN);
            openSettingsButton.setText("Abrir ajustes de Accesibilidad");
        } else if (enabled) {
            statusView.setText("● Servicio activado. Si acabas de activarlo, vuelve a esta app o reinicia la TV.");
            statusView.setTextColor(COLOR_YELLOW);
            openSettingsButton.setText("Abrir ajustes de Accesibilidad");
        } else {
            statusView.setText("● Servicio desactivado: activa el servicio de accesibilidad para empezar.");
            statusView.setTextColor(COLOR_RED);
            openSettingsButton.setText("Activar servicio de Accesibilidad");
        }
    }

    private void refreshDetector() {
        if (detectorToggle == null || detectorView == null) {
            return;
        }
        boolean enabled = Mappings.isDetectorEnabled(this);
        detectorToggle.setText(enabled
                ? "Detector: ACTIVADO (pulsa OK para desactivar)"
                : "Detector: DESACTIVADO (pulsa OK para activar)");
        if (!enabled) {
            detectorView.setText("El detector está desactivado. Actívalo para ver el código que envía cada botón del control.");
            return;
        }

        int code = prefs.getInt(Mappings.KEY_LAST_CODE, Integer.MIN_VALUE);
        if (code == Integer.MIN_VALUE) {
            detectorView.setText("Aún no se ha detectado ningún botón.\n" +
                    "Con el servicio activo, pulsa un botón de color (u otro que no sea de navegación) y aparecerá aquí.");
            return;
        }

        String raw = prefs.getString(Mappings.KEY_LAST_NAME, KeyEvent.keyCodeToString(code));
        KeyAction action = Mappings.getAction(this, code);
        String actionLine;
        if (action == null) {
            actionLine = "Estado: la TV lo recibe sin cambios (no está mapeado).";
        } else if (action == KeyAction.NONE) {
            actionLine = "Estado: interceptado, sin acción.";
        } else {
            actionLine = "Acción: " + action.label + " (interceptado).";
        }
        long time = prefs.getLong(Mappings.KEY_LAST_TIME, 0);
        String timeLine = time > 0
                ? "\nHora: " + new SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(new Date(time))
                : "";

        detectorView.setText("Último botón: " + Mappings.displayName(code) +
                "\nCódigo: " + raw + " (" + code + ")" +
                "\n" + actionLine + timeLine);
    }

    private void addLastDetectedKey() {
        int code = prefs.getInt(Mappings.KEY_LAST_CODE, Integer.MIN_VALUE);
        if (code == Integer.MIN_VALUE) {
            toast("Todavía no se ha detectado ninguna tecla. Pulsa un botón con el detector activo.");
            return;
        }
        if (Mappings.isColorKey(code)) {
            toast(Mappings.displayName(code) + " ya está en la lista de arriba.");
            return;
        }
        if (Mappings.addCustomKey(this, code)) {
            toast("Añadido: " + Mappings.displayName(code) + ". Elige su acción en la lista.");
            refreshMappings();
        } else {
            toast("Esa tecla ya está en la lista.");
        }
    }

    private void openAccessibilitySettings() {
        try {
            startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
        } catch (ActivityNotFoundException e) {
            try {
                startActivity(new Intent(Settings.ACTION_SETTINGS));
            } catch (ActivityNotFoundException ignored) {
                toast("No se han podido abrir los ajustes de Accesibilidad.");
            }
        }
    }

    private boolean isServiceEnabled() {
        AccessibilityManager am = (AccessibilityManager) getSystemService(Context.ACCESSIBILITY_SERVICE);
        if (am == null) {
            return false;
        }
        List<AccessibilityServiceInfo> enabled = am.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK);
        if (enabled == null) {
            return false;
        }
        String expectedClass = ButtonMapperService.class.getName();
        for (AccessibilityServiceInfo info : enabled) {
            ResolveInfo resolveInfo = info.getResolveInfo();
            if (resolveInfo != null && resolveInfo.serviceInfo != null
                    && getPackageName().equals(resolveInfo.serviceInfo.packageName)
                    && expectedClass.equals(resolveInfo.serviceInfo.name)) {
                return true;
            }
        }
        return false;
    }

    // ---------------------------------------------------------------------
    // Utilidades de interfaz
    // ---------------------------------------------------------------------

    private TextView textView(String text, float sizeSp, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp);
        view.setTextColor(color);
        if (bold) {
            view.setTypeface(Typeface.DEFAULT_BOLD);
        }
        view.setLineSpacing(0f, 1.15f);
        return view;
    }

    private TextView sectionTitle(String text) {
        TextView view = textView(text, 14, COLOR_ACCENT, true);
        view.setLetterSpacing(0.08f);
        return view;
    }

    private TextView makeButton(String label) {
        TextView button = new TextView(this);
        button.setText(label);
        button.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        button.setTypeface(Typeface.DEFAULT_BOLD);
        button.setTextColor(getResources().getColorStateList(R.color.button_text, getTheme()));
        button.setBackgroundResource(R.drawable.bg_button);
        button.setGravity(Gravity.CENTER);
        button.setPadding(dp(20), dp(12), dp(20), dp(12));
        button.setMinHeight(dp(56));
        button.setClickable(true);
        button.setFocusable(true);
        return button;
    }

    private LinearLayout.LayoutParams topParams(int topDp) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        params.topMargin = dp(topDp);
        return params;
    }

    private GradientDrawable rounded(int color, int radiusDp) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setShape(GradientDrawable.RECTANGLE);
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radiusDp));
        return drawable;
    }

    private GradientDrawable oval(int color) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setShape(GradientDrawable.OVAL);
        drawable.setColor(color);
        return drawable;
    }

    private int colorForKey(int keyCode) {
        switch (keyCode) {
            case Mappings.KEY_RED:
                return Color.rgb(229, 57, 53);
            case Mappings.KEY_GREEN:
                return Color.rgb(67, 160, 71);
            case Mappings.KEY_YELLOW:
                return Color.rgb(253, 216, 53);
            case Mappings.KEY_BLUE:
                return Color.rgb(30, 136, 229);
            default:
                return Color.rgb(144, 164, 174);
        }
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }
}
