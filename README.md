# RustyFiles Android — Rust-first port

El proyecto conserva el código upstream en `upstream/` y añade un port Android en `android/`.

La arquitectura busca reutilizar Rust para la lógica compartida (~80%), Kotlin para UI/Android (~15%) y configuración imprescindible (~5%). Estos porcentajes son objetivos, no una medición del estado actual.

Consulta [README-ANDROID.md](README-ANDROID.md) para el puente JNI, el motor de archivos comprimidos, los límites y la compilación APK.

Inventario por archivo: `porting/source-file-inventory.csv`; plan: `porting/PORTING-PLAN.md`; mapa de UI: `porting/WINDOWS-UI-MAP.md`.

La versión 1.1 añade solicitud del permiso especial Android `MANAGE_EXTERNAL_STORAGE`, acceso directo al almacenamiento compartido principal y conserva SAF para tarjetas SD y ubicaciones adicionales.
