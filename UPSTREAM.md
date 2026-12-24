# Upstream RustyFiles

La app Android de este repositorio es un port nativo (Kotlin/Jetpack Compose) inspirado en RustyFiles; no compila el código Rust de escritorio.

- Proyecto original: https://github.com/gelenmedya/rustyfiles
- El zip suministrado por Lis (`RustyFiles-Android-Expanded`) incluía el árbol upstream completo en `upstream/`: 7.800 archivos, ~87 MB, con 122 binarios (fuentes, iconos, datos de prueba, emoji zlib). No se subió a este repositorio porque la ruta de subida admite solo texto UTF-8, máximo 2.000 archivos / 16 MiB por push, y el workflow de Android no lo necesita: compila solo `android/`.
- El árbol upstream queda conservado localmente en el zip original. Si se quiere vendorizar, la vía es clonarlo del repositorio original o añadirlo como submódulo.
