# RustyFiles Android — inventario de portabilidad

Este inventario se generó recorriendo los archivos Rust de `upstream/crates/`. La clasificación es heurística por referencias directas; no demuestra por sí sola que un archivo compile en Android. Hay que revisar dependencias transitivas, `cfg`, APIs del sistema y comportamiento de rutas.

## Criterios
- **Potencialmente portable:** no se detectó una dependencia directa de GPUI ni API de escritorio; validar dependencias y rutas.
- **UI/GPUI:** requiere una capa Android nativa o una adaptación real del backend GPUI.
- **Windows/platform:** requiere sustituir APIs Win32 por Android/SAF/MediaStore/WorkManager/ConnectivityManager según función.
- **Other desktop:** revisar adaptadores Linux/Unix/Apple y separar la lógica común.

Archivos Rust inventariados: **1144**.

| Crate | Archivos | Potencialmente portable | GPUI/UI | Windows | Otros desktop |
|---|---:|---:|---:|---:|---:|
| `rf-android-bridge` | 1 | 1 | 0 | 0 | 0 |
| `rf-app` | 338 | 91 | 223 | 24 | 0 |
| `rf-archive` | 16 | 9 | 0 | 7 | 0 |
| `rf-convert` | 13 | 13 | 0 | 0 | 0 |
| `rf-core` | 66 | 62 | 0 | 3 | 1 |
| `rf-dialog` | 6 | 1 | 0 | 5 | 0 |
| `rf-elevate` | 6 | 2 | 0 | 4 | 0 |
| `rf-glass` | 21 | 9 | 0 | 12 | 0 |
| `rf-i18n` | 2 | 1 | 0 | 1 | 0 |
| `rf-jxl` | 8 | 8 | 0 | 0 | 0 |
| `rf-launcher` | 4 | 0 | 0 | 4 | 0 |
| `rf-linux` | 17 | 4 | 1 | 0 | 12 |
| `rf-mac` | 10 | 7 | 0 | 0 | 3 |
| `rf-nearby` | 8 | 5 | 0 | 1 | 2 |
| `rf-player` | 17 | 11 | 0 | 6 | 0 |
| `rf-settings` | 7 | 4 | 1 | 2 | 0 |
| `rf-shellguard` | 42 | 27 | 0 | 15 | 0 |
| `rf-startup` | 8 | 8 | 0 | 0 | 0 |
| `rf-ui` | 32 | 2 | 30 | 0 | 0 |
| `rf-win` | 434 | 172 | 2 | 260 | 0 |
| `rustdecoder` | 88 | 42 | 0 | 46 | 0 |

## Orden de port recomendado

1. `rf-core`: conservar modelos, filtros, ordenación, navegación, historial, comparación, tags y reglas portables; reemplazar o aislar papelera/atributos/rutas que dependan del SO.
2. `rf-archive`: conectar el motor original a SAF mediante una capa de staging segura, operaciones cancelables y progreso; añadir pruebas de ZIP-slip, colisiones, cifrado y archivos grandes.
3. `rf-convert`, `rustdecoder`, `rf-jxl`: revisar codecs y dependencias C/FFI; compilar solo los formatos con soporte Android viable.
4. `rf-nearby`: adaptar permisos de red, descubrimiento mDNS, QUIC y ciclo de vida Android.
5. `rf-settings`, `rf-i18n`: mover persistencia a almacenamiento privado Android y conservar recursos/traducciones.
6. `rf-app`/`rf-ui`: portar pantalla por pantalla desde los componentes GPUI, replicando estructura visual, medidas, iconos, colores, menús, estados y gestos en Android; no reemplazarlo con una plantilla genérica.
7. `rf-win`, `rf-startup`, `rf-glass`, `rf-shellguard`, `rf-elevate`, `rf-dialog`, `rf-launcher`: descomponer cada módulo en lógica reutilizable y adaptador de plataforma. No copiar APIs Win32 a Android.

## Advertencia sobre equivalencia visual

El inventario permite planificar el port archivo por archivo. No existe una conversión automática que conserve GPUI/Win32 en Android. La fidelidad visual exige identificar los componentes y tokens originales de `rf-app`/`rf-ui` y recrearlos en una capa Android, comprobando capturas de referencia. La funcionalidad exige pruebas por módulo.

## Estado actual

- `rf-android-bridge` existe como biblioteca JNI.
- El bridge expone funciones de configuración y archivos comprimidos.
- El workflow intenta construir librerías nativas para Android.
- La interfaz Compose existente sigue siendo un prototipo, no una reproducción de la interfaz Windows.
- No se declara un port completo ni compilación verificada hasta que CI compile y se ejecuten pruebas en dispositivos.