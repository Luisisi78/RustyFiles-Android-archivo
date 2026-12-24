# RustyFiles Android — arquitectura Rust + Kotlin

## Objetivo de arquitectura

- **Rust (objetivo ~80% de la lógica compartida):** reutilizar crates portables del proyecto original, comenzando por `rf-core` y `rf-archive`.
- **Kotlin (objetivo ~15%):** interfaz Compose, ciclo de vida Android, permisos, Storage Access Framework (SAF), intents y puente JNI.
- **Otros (~5%):** Gradle, manifiesto, workflow y configuración indispensable de Android.

Estos porcentajes son objetivos de arquitectura, no porcentajes medidos del código actual ni una afirmación de que ya se haya portado el 80% de las funciones de Windows.

## Qué se integró en esta iteración

1. Se añadió `upstream/crates/rf-android-bridge`, una biblioteca Rust `cdylib` con JNI.
2. El bridge depende directamente de los crates originales `rf-core` y `rf-archive`.
3. Se exponen a Android operaciones Rust para consultar configuración portable, listar archivos de archivo comprimido y extraer archivos.
4. Kotlin carga `librustyfiles_android.so` y ofrece acciones para listar y extraer archivos comprimidos con el motor Rust.
5. Gradle construye bibliotecas nativas para `arm64-v8a`, `armeabi-v7a` y `x86_64` usando `cargo-ndk`.
6. GitHub Actions instala Rust, los targets Android, NDK y cargo-ndk antes de compilar el APK.

## Formatos del motor de archivos comprimidos

El bridge llama al `rf-archive` original. El soporte real depende de las capacidades y limitaciones documentadas en `upstream/crates/rf-archive/src/lib.rs`; no todos los formatos admiten escritura, cifrado o extracción idénticos. El extractor aplica validaciones de rutas para evitar zip-slip y evita sobrescribir archivos existentes por defecto.

## Compilar en GitHub

1. Sube todo el contenido del repositorio a GitHub.
2. Entra a Actions y ejecuta **Build RustyFiles Android APK**.
3. Espera a que compile tanto la biblioteca Rust como el APK.
4. Descarga `RustyFiles-Android-APK`.

El workflow debe descargar dependencias Rust de crates.io y los repositorios Git que requiera el árbol de dependencias. El primer build puede tardar.

## Compilación local

Requisitos: JDK 17, Android SDK/NDK, Rust stable, targets `aarch64-linux-android`, `armv7-linux-androideabi`, `x86_64-linux-android`, cargo-ndk y Gradle 8.9.

Desde `android/`:

```bash
gradle assembleDebug
```

La tarea `preBuild` compila el bridge Rust y deposita los `.so` en `app/src/main/jniLibs/`.

## Límites que siguen existiendo

- La interfaz GPUI de Windows no se ejecuta en Android. Android conserva una interfaz nativa Compose.
- La integración SAF requiere copiar temporalmente archivos seleccionados a la caché privada para operaciones del motor Rust basadas en rutas; la extracción vuelve a copiar los resultados al destino SAF.
- El bridge actual integra el motor de archivos comprimidos y la lectura de configuración de `rf-core`; todavía no conecta todos los módulos de `rf-core` a la UI.
- FTP/SFTP, Ferry/Nearby, DirectLook completo, reproductor multimedia, indexación global, Shelf, etiquetas, doble panel y sincronización necesitan puertos Android específicos.
- Las funciones de Windows que dependen de Win32, DirectX, Shell/COM o GPUI no se pueden reutilizar directamente; requieren equivalentes Android o deben quedar fuera.
- El porcentaje 80/15/5 es una meta, no una medición alcanzada.

## Verificación

No se pudo ejecutar Cargo/Gradle ni probar el APK en un dispositivo en este entorno. La primera verificación de compilación real debe hacerse en GitHub Actions. Si el workflow falla, el log de Cargo/Gradle indicará las incompatibilidades exactas que deben corregirse.


## Auditoría archivo por archivo

Consulta `porting/source-file-inventory.csv` o `.json` para los 1,144 archivos Rust bajo `upstream/crates/`. La clasificación automática marca dependencias GPUI, Win32 y otros adaptadores; cada archivo necesita validación semántica antes de declararse portado.

- `porting/PORTING-PLAN.md`: inventario por crate y orden de migración.
- `porting/WINDOWS-UI-MAP.md`: mapa de los componentes visuales originales que deben reproducirse.


## Acceso a todos los archivos del dispositivo

La app declara `MANAGE_EXTERNAL_STORAGE` y ofrece una acción para abrir el panel especial de Android. El usuario debe activar manualmente **Permitir administrar todos los archivos**. Al volver, RustyFiles monta el almacenamiento compartido principal (`/storage/emulated/0`) y opera mediante `File`/`DocumentFile.fromFile`, en lugar de exigir que se elija una sola carpeta SAF.

- En Android 11 (API 30) o posterior, el permiso se concede desde Ajustes > Acceso a todos los archivos.
- En Android 10 y anteriores se conserva el selector SAF como alternativa; los permisos heredados no equivalen al permiso especial moderno.
- Se mantiene el selector SAF para tarjetas SD, unidades y carpetas adicionales.
- Android mantiene restricciones sobre ciertos directorios protegidos, especialmente `Android/data` y `Android/obb`; el permiso no elimina todas las restricciones del sistema.
- `MANAGE_EXTERNAL_STORAGE` está sujeto a políticas de Google Play. Para distribución fuera de Play se puede conceder desde Ajustes; para publicar en Play se debe justificar que el núcleo de la app necesita administración general de archivos.
- Este permiso es amplio y sensible. RustyFiles no lo concede silenciosamente: el usuario debe habilitarlo en el sistema.

Las operaciones sobre rutas `file://` usan streams de archivos, mientras que ubicaciones SAF siguen usando `ContentResolver`. El almacenamiento externo extraíble puede requerir selección explícita mediante SAF.

## Créditos y licencia

**RustyFiles** original creado por **Özer Güzel (gelenmedya)**:
https://github.com/gelenmedya/rustyfiles — licencia MIT.

Este repositorio es un port a Android que conserva el código upstream en
`upstream/` y reutiliza sus crates Rust `rf-core` y `rf-archive`. Ver
[LICENSE](LICENSE) y [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).
