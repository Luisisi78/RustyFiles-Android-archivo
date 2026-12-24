# Mapa de la interfaz original de Windows para Android

La interfaz original no es una pantalla aislada: está compuesta por componentes que se coordinan desde `rf-app`.

| Archivo original | Responsabilidad que debe reproducirse en Android | Estrategia |
|---|---|---|
| `crates/rf-app/src/workspace.rs` | Ventana principal, barra superior, pestañas, navegación, barra de direcciones, sidebar y composición general | Fuente maestra de estructura visual y estados |
| `crates/rf-app/src/folder_view.rs` | Lista/cuadrícula, selección, columnas, agrupación, ordenación y operaciones de vista | Portar reglas a Rust y renderizado a UI Android |
| `crates/rf-app/src/theme.rs` | Paleta, fondos, acentos, superficies, radios y estados | Extraer tokens a un esquema neutral compartido |
| `crates/rf-app/src/icons.rs` | Iconos por categoría y miniaturas | Reutilizar clasificación; adaptar carga/renderizado Android |
| `crates/rf-app/src/sidebar_tree.rs` | Árbol de carpetas y navegación lateral | Portar modelo y gestos |
| `crates/rf-app/src/bookmarks_bar.rs` | Favoritos/marcadores | Portar modelo y UI |
| `crates/rf-app/src/preview.rs` | Panel de vista previa y reproductor | Adaptar decodificadores y superficies Android |
| `crates/rf-app/src/look/**` | DirectLook y visores de formatos | Portar visor por tipo de archivo; no asumir que todos los codecs funcionan |
| `crates/rf-app/src/properties_view.rs` | Propiedades y metadatos | SAF/MediaStore y metadatos disponibles |
| `crates/rf-app/src/shelf_view.rs` | Shelf | Modelo Rust + UI Android |
| `crates/rf-app/src/ferry.rs` | Transferencia entre dispositivos | `rf-nearby` + permisos/ciclo de vida Android |
| `crates/rf-app/src/settings_view.rs` | Preferencias | Reutilizar modelos; UI Compose y persistencia privada |
| `crates/rf-app/src/archive_dialog.rs` | Flujos de compresión/extracción | Motor `rf-archive` + SAF + UI Android |

## Regla visual

No usar componentes Material 3 por defecto como sustituto de la interfaz original. Los componentes Android deben replicar los tokens y la composición originales: altura de barras, densidad, iconos, espaciado, jerarquía tipográfica, estados hover/pressed/selected adaptados a touch, menús, separadores y superficies. Las diferencias de tamaño deben responder al viewport móvil, no a un rediseño arbitrario.

## Problema visible en la captura enviada

El título se parte en dos líneas y se superpone con el resto de acciones de la barra superior. Eso es un fallo de composición del prototipo actual. La cabecera Android debe ser una adaptación compacta del chrome original y no permitir que el título invada el área de acciones.
