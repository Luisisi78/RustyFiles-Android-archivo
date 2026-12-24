# RustyFiles Android — port ampliado

Este repositorio contiene la aplicación Android nativa en `android/`. El código upstream completo venía en el zip (`upstream/`, ~7.800 archivos / 87 MB con binarios) pero no se vendorizó aquí: supera los límites de la ruta de subida y no hace falta para compilar el APK. Ver [UPSTREAM.md](UPSTREAM.md).

## Compilar APK en GitHub

1. El contenido Android ya está en GitHub.
2. Entra a Actions y ejecuta **Build RustyFiles Android APK**.
3. Descarga el artefacto `RustyFiles-Android-APK`.
4. Instala `app-debug.apk` en tu dispositivo Android.

## Funciones Android implementadas

- Interfaz Material 3 con tema claro/oscuro del sistema.
- Selector de almacenamiento seguro (Storage Access Framework).
- Navegación de carpetas.
- Pestañas independientes para carpetas.
- Vista de lista y cuadrícula.
- Búsqueda por nombre en la carpeta abierta.
- Orden por nombre, tamaño, fecha y tipo; ascendente/descendente.
- Selección múltiple mediante pulsación prolongada.
- Copiar, cortar y pegar archivos/carpetas (recursivo).
- Crear carpetas, renombrar, eliminar, ver propiedades.
- Apertura de archivos mediante aplicaciones Android compatibles.
- Indicadores de formato por tipo de archivo.

## Relación con el RustyFiles original

El código fuente original se conserva sin modificar en el zip suministrado y en su repositorio de origen (ver UPSTREAM.md). El programa de escritorio depende de GPUI y de subsistemas específicos de Windows/macOS/Linux; no es posible convertirlo en una app Android cambiando únicamente el target de Rust. La app Android incluida es una interfaz nativa separada que implementa un subconjunto amplio de las funciones de gestión de archivos. No se debe confundir con un port completo de DirectLook, Ferry, HyperDownload, convertidores, indexador o motor de archivos comprimidos de escritorio.

## Limitaciones pendientes

- Integrar crates Rust portables (`rf-core`, `rf-archive`, `rf-settings`, etc.) a través de JNI/UniFFI o una capa Rust Android.
- Vista previa multimedia y de código (DirectLook).
- ZIP/7z/RAR/tar/ISO como carpetas y extracción/edición de archivos.
- FTP/SFTP, recursos compartidos de red, Nearby/Ferry.
- Transferencias avanzadas con pausa/reanudación, verificación, conflictos y límites.
- Búsqueda indexada global, etiquetas, Shelf, doble panel y sesiones.
- Firma de release y publicación automatizada en GitHub Releases.

## Verificación

El proyecto no se presenta como compilado ni probado en dispositivo. GitHub Actions ejecutará la primera compilación real. Si falla, consulta el log del job para identificar incompatibilidades de dependencias o código.
