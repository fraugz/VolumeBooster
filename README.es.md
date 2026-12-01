# Volume Booster 🔊

> Una herramienta ligera de amplificación de audio para Android con control de volumen del sistema en tiempo real e interfaz bilingüe.

[![Release](https://img.shields.io/github/v/release/fraugz/VolumeBooster)](https://github.com/fraugz/VolumeBooster/releases/latest)
[![Android](https://img.shields.io/badge/Android-6.0%2B-green)](https://github.com/fraugz/VolumeBooster/releases/latest)
[![License](https://img.shields.io/github/license/fraugz/VolumeBooster)](LICENSE)
[![Lenguaje](https://img.shields.io/badge/lenguaje-Java-orange)](https://github.com/fraugz/VolumeBooster/search?l=java)

---

| Idioma | Documento |
|--------|-----------|
| English  | [README.md](README.md) |
| Español  | [README.es.md](README.es.md) |

---

## Características

- 🎚️ **Amplificación Ajustable**: Control de ganancia de 0-20 dB con visualización en tiempo real
- 🔊 **Control de Volumen del Sistema**: Ajuste integrado del volumen del dispositivo
- 🌐 **Interfaz Bilingüe**: Inglés y Español — detección automática del idioma del dispositivo
- 🎯 **Servicio en Primer Plano**: Se ejecuta en segundo plano con notificación de bajo perfil
- ⚡ **Ligera**: Impacto mínimo en batería, procesamiento de audio eficiente
- 💾 **Configuración Persistente**: Recuerda tu preferencia de ganancia
- 📱 **Mínimo Android 6.0 (API 23)**

---

## Descargar

**[⬇️ Descargar última APK](https://github.com/fraugz/VolumeBooster/releases/latest)**

---

## Localización

La app detecta el idioma de tu dispositivo automáticamente:
- **English** - Idioma predeterminado
- **Español** - Cuando el idioma del dispositivo es Español

Todas las cadenas de la interfaz están completamente traducidas y almacenadas en archivos de recursos (`values/` y `values-es/`).

---

## Compilar desde el código fuente

### Android Studio (recomendado)

1. Clona el repositorio.
2. Abre el proyecto en Android Studio.
3. Espera a que Gradle sincronice.
4. Ejecuta en un dispositivo o emulador (API 23+).

### Línea de comandos

```bash
./gradlew assembleDebug
```

Salida: `app/build/outputs/apk/debug/app-debug.apk`

**Requisitos:** JDK 17+, Android SDK 34.

---

## Cómo funciona

1. **Activa la amplificación** — Activa el interruptor para comenzar
2. **Ajusta el nivel** — Usa el control deslizante para establecer la ganancia (0-20 dB)
3. **Monitorea el volumen** — Ve y ajusta el volumen del dispositivo independientemente
4. **Reinicia cuando quieras** — Botón para restaurar la configuración predeterminada

### Detalles Técnicos

- Utiliza el efecto de audio `LoudnessEnhancer` del framework de procesamiento de audio de Android
- Se ejecuta como servicio en primer plano para garantizar operación continua
- Maneja reinicios de dispositivo automáticamente con `START_STICKY`
- Gestión elegante de errores con retroalimentación al usuario para dispositivos incompatibles

---

## Comentarios y Soporte

¿Encontraste un error o tienes sugerencias?

- 🐛 **Reportar error** → [Abrir un Issue](https://github.com/fraugz/VolumeBooster/issues)
- 💡 **Solicitar característica** → [Discussions](https://github.com/fraugz/VolumeBooster/discussions)

---

## Roadmap

- Perfiles preestablecidos (Música, Podcasts, Películas)
- Normalización de volumen para contenido dinámico
- Enrutamiento de salida de audio (altavoz, auriculares, Bluetooth)
- Temas Material You (Android 12+)
- Baldosa de configuración rápida en notificación (Android 7+)

---

## Arquitectura

- **MainActivity** — Interfaz, configuración y control del servicio
- **VolumeBoostService** — Servicio en primer plano que gestiona la amplificación de audio

---

## Versiones & changelog
- **v1.0.1** — La amplificación ya arranca en Android 14 y posteriores: el servicio en primer plano declara el permiso de reproducción multimedia que necesita. Nuevo botón Detener en la notificación. Mover la barra de amplificación cambia el nivel sin reiniciar el efecto de audio. Si la amplificación no puede arrancar, la app muestra el motivo en lugar de desactivarse en silencio, y "Amplificación activada" solo aparece cuando está activa de verdad. Girar la pantalla o reabrir la app ya no reinicia la amplificación, tocar la notificación ya no abre una segunda copia de la pantalla y un error inesperado ya no deja la app congelada. Requiere Android 6.0 o posterior (antes 5.0). Firmada con una clave de release: hay que desinstalar la v1.0.0 antes de instalarla.
- **v1.0.0** — Primera versión: amplificación ajustable (0-20 dB), control del volumen del sistema, interfaz en inglés y español, servicio en primer plano con notificación, ajustes persistentes.

---

## Licencia

Distribuido bajo la Licencia MIT. Ver [LICENSE](LICENSE) para detalles.
