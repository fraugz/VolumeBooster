# Volume Booster - Proyecto Android

## Descripción
Aplicación Android que amplifica el volumen del sistema por encima del máximo
predeterminado usando la API `LoudnessEnhancer` con sesión de audio global (ID=0).

## Requisitos
- Android Studio Hedgehog (2023.1.1) o superior
- JDK 8 o superior
- Android SDK 34

## Cómo compilar

### Opción A: Android Studio (recomendado)
1. Abre Android Studio
2. Selecciona **File > Open** y elige la carpeta `VolumeBooster`
3. Espera a que Gradle sincronice el proyecto
4. Conecta tu dispositivo Android con **depuración USB** activada
5. Pulsa el botón ▶ **Run** (o Shift+F10)

### Opción B: Línea de comandos
```bash
cd VolumeBooster
./gradlew assembleDebug
```
La APK se genera en: `app/build/outputs/apk/debug/app-debug.apk`

## Cómo instalar la APK en el teléfono
1. Activa **Fuentes desconocidas** en Ajustes > Seguridad
2. Copia la APK al teléfono y ábrela
3. Sigue las instrucciones de instalación

## Uso de la aplicación
1. Abre la app
2. Ajusta el slider al nivel de amplificación deseado (0 a +20 dB)
3. Pulsa **ACTIVAR** — el servicio se ejecuta en segundo plano
4. El volumen de TODO el sistema quedará amplificado
5. Pulsa **DESACTIVAR** para detenerlo

## Notas importantes
- ⚠️ Niveles superiores a +10 dB pueden causar distorsión
- En Android 10+ puede que la sesión global (ID=0) tenga restricciones según el fabricante
- La amplificación es por SOFTWARE, no modifica el hardware del dispositivo
- El servicio se mantiene activo con una notificación persistente (requerido por Android)

## Estructura del proyecto
```
VolumeBooster/
├── app/
│   ├── src/main/
│   │   ├── java/com/volumebooster/
│   │   │   ├── MainActivity.java       ← UI principal
│   │   │   └── VolumeBoostService.java ← Servicio de amplificación
│   │   ├── res/
│   │   │   ├── layout/activity_main.xml
│   │   │   ├── drawable/               ← Iconos vectoriales
│   │   │   ├── mipmap-*/               ← Iconos launcher
│   │   │   └── values/                 ← Colores, strings, temas
│   │   └── AndroidManifest.xml
│   └── build.gradle
└── build.gradle
```
