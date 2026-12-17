package com.jhonq.tvbuttonmapper;

/**
 * Acciones que se pueden asignar a un botón del control.
 */
public enum KeyAction {
    NONE("Sin acción", false),
    BACK("Atrás", false),
    HOME("Inicio", false),
    RECENTS("Recientes", false),
    VOLUME_UP("Subir volumen", true),
    VOLUME_DOWN("Bajar volumen", true),
    VOLUME_MUTE("Silenciar / reactivar", false);

    public final String label;
    public final boolean repeatable;

    KeyAction(String label, boolean repeatable) {
        this.label = label;
        this.repeatable = repeatable;
    }
}
