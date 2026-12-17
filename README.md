# Mapeador de Control TV

App para Android TV (pensada para la Xiaomi TV 4S de 43") que reasigna los botones del control usando un **servicio de accesibilidad**. Nació para recuperar las funciones de **Atrás** y **Volumen** usando los botones de color (rojo, amarillo, azul y verde) cuando los originales están averiados.

## Qué hace

- **Rojo → Atrás** (por defecto)
- **Amarillo → Subir volumen** (por defecto)
- **Azul → Bajar volumen** (por defecto)
- **Verde → Silenciar / reactivar** (por defecto)
- Cada acción se puede cambiar pulsando OK sobre ella (Atrás, Inicio, Recientes, Subir/Bajar volumen, Silenciar o Sin acción).
- **Detector de botones**: muestra el código que envía cada botón del control, para comprobar si el control envía o no los botones de color a Android TV.
- **Teclas personalizadas**: si un botón de color no llega a la TV, puedes pulsar otro botón que sí funcione (TTX, MI, CH LIST, Ajustes...) y añadirlo a la lista para asignarle una acción.

## Compatibilidad

- **Android TV 6.0 o superior** (probado a compilar con `minSdk 23`, `targetSdk 36`).
- **ABI `armeabi-v7a`**: la app está escrita en Java puro y no incluye librerías nativas (`.so`), así que el APK es universal y funciona en TVs ARM de 32 bits (`armeabi-v7a`) y de 64 bits. En `app/build.gradle` se dejó `abiFilters 'armeabi-v7a'` por si en el futuro se añade código nativo.
- APK listo para instalar: `dist/MapeadorControlTV-v1.1-armeabi-v7a.apk` (equivale al debug generado por Gradle).
- Descarga directa: [Releases del repositorio](https://github.com/JhonQuenta/Mapeador-Control-TV/releases/latest).

## Instalación

### Opción 1: ADB (recomendada)

1. En la TV, activa las **Opciones de desarrollador**: Ajustes → Sistema → Acerca de → pulsa 7 veces en "Compilación" (o "Build").
2. Activa **Depuración USB** (y **Depuración de red** si tu modelo lo permite).
3. Desde una PC con ADB, con la TV en la misma red:

   ```bash
   adb connect IP_DE_LA_TV:5555
   adb install -r app/build/outputs/apk/debug/app-debug.apk
   ```

   Acepta el aviso de depuración que aparezca en la TV.

### Opción 2: USB o app de envío de archivos

Copia el APK a un USB, conéctalo a la TV e instálalo con un explorador de archivos (o usa una app tipo "Send Files to TV").

## Uso

1. Abre **Mapeador de Control TV** en la TV.
2. Pulsa **Activar servicio de Accesibilidad**.
3. En la lista de servicios accesibles, entra en **Mapeador de Control TV** y actívalo. Confirma el aviso.
4. Vuelve a la app: el estado debe aparecer en verde.
5. En **Botones mapeados**, pulsa OK sobre la acción de cada color para cambiarla.
6. En **Detector de botones**, pulsa los botones de color del control: debería aparecer "Último botón: Rojo / Amarillo / Azul / Verde" con su código.

## Solución de problemas

- **Los botones de color no aparecen en el detector**: en algunos controles Xiaomi esos botones los gestiona el firmware de la TV (sobre todo si son teclas IR o atajos de PatchWall) y no llegan a Android como teclas normales. En ese caso la app no puede interceptarlos. Prueba con otro botón que sí aparezca en el detector (TTX, MI, CH LIST, INPUT, Ajustes, Netflix, Prime Video...) y añádelo con **Añadir la última tecla detectada a la lista**.
- **El volumen no cambia**: la app ajusta el volumen multimedia de Android (`STREAM_MUSIC`). Si tu TV saca el sonido por HDMI-CEC, barra de sonido, óptico o Bluetooth, es posible que el volumen real lo controle el equipo externo y no Android. En ese caso el botón cambiará el volumen interno de la TV, no el del equipo externo.
- **El botón central (OK) abre el menú de pulsación larga con un toque corto**: era un efecto secundario de `feedbackGeneric` en la configuración del servicio de accesibilidad en algunas versiones de Android TV (bug conocido de KeyMapper #2210). Desde la v1.1 se usa `feedbackHaptic` (en el XML y en `onServiceConnected`), lo que restaura el comportamiento normal de OK/DPAD_CENTER. Si actualizas desde la v1.0, instala el APK nuevo y desactiva y vuelve a activar el servicio de accesibilidad.
- **El botón Atrás mapeado no hace nada en el menú principal**: es el comportamiento normal de Atrás; solo funciona cuando hay algo a lo que volver.
- **El servicio se desactiva solo / estado en amarillo**: vuelve a abrir la app; si sigue igual, desactiva y reactiva el servicio de accesibilidad o reinicia la TV.
- **Android 13 o superior**: si el APK se instaló fuera de Play Store, Android puede bloquear el servicio de accesibilidad. Ve a Ajustes → Aplicaciones → Mapeador de Control TV → menú de tres puntos → **Permitir ajustes restringidos**.
- **Al desinstalar o desactivar el servicio**, los botones vuelven a comportarse como antes (los que funcionen).

## Compilar desde cero

Requisitos: JDK 17+ y Android SDK (platform 36 y build-tools compatibles). El proyecto usa Gradle 9.8.2 y AGP 9.5.0.

```bash
./gradlew assembleDebug
```

El APK queda en `app/build/outputs/apk/debug/app-debug.apk`.

## Estructura

- `MainActivity.java`: interfaz TV (estado, mapeos, detector).
- `ButtonMapperService.java`: servicio de accesibilidad que filtra las teclas y ejecuta las acciones.
- `Mappings.java`: persistencia de mapeos y valores por defecto.
- `KeyAction.java`: acciones disponibles.
- `res/xml/accessibility_service_config.xml`: configuración del servicio (`flagRequestFilterKeyEvents`).

## Privacidad

La app no usa Internet ni recopila datos. El servicio de accesibilidad solo se declara para filtrar pulsaciones de teclas; no lee el contenido de la pantalla.
