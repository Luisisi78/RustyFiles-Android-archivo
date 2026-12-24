package com.rustyfiles.android

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.os.Build
import android.provider.Settings
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import android.provider.DocumentsContract
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { RustyFilesTheme { RustyFilesScreen() } }
    }
}

private enum class SortMode { NAME, SIZE, DATE, TYPE }
private enum class LayoutMode { LIST, GRID }
private data class TabState(val id: Int, val uri: Uri, val title: String)

@Composable
private fun RustyFilesTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val scheme = if (dark) darkColorScheme(primary = androidx.compose.ui.graphics.Color(0xFF9BC7FF), surface = androidx.compose.ui.graphics.Color(0xFF15191F), background = androidx.compose.ui.graphics.Color(0xFF101318)) else lightColorScheme(primary = androidx.compose.ui.graphics.Color(0xFF315F91))
    MaterialTheme(colorScheme = scheme, content = content)
}

@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun RustyFilesScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var root by remember {
        mutableStateOf(if (hasAllFilesAccess()) Uri.fromFile(Environment.getExternalStorageDirectory()) else null)
    }
    var tabs by remember {
        mutableStateOf(root?.let { listOf(TabState(1, it, "Almacenamiento interno")) } ?: emptyList())
    }
    var activeTab by remember { mutableIntStateOf(0) }
    var files by remember { mutableStateOf<List<DocumentFile>>(emptyList()) }
    var query by remember { mutableStateOf("") }
    var searching by remember { mutableStateOf(false) }
    var sort by remember { mutableStateOf(SortMode.NAME) }
    var layout by remember { mutableStateOf(LayoutMode.LIST) }
    var ascending by remember { mutableStateOf(true) }
    var selected by remember { mutableStateOf(setOf<Uri>()) }
    var dialog by remember { mutableStateOf("") }
    var input by remember { mutableStateOf("") }
    var target by remember { mutableStateOf<DocumentFile?>(null) }
    var clipboard by remember { mutableStateOf<List<DocumentFile>>(emptyList()) }
    var cutMode by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }

    val currentUri = tabs.getOrNull(activeTab)?.uri
    fun refresh() {
        val r = root
        val u = currentUri
        files = if (r != null && u != null) resolve(context, r, u)?.listFiles()?.toList() ?: emptyList() else emptyList()
        selected = emptySet()
    }
    fun go(uri: Uri, title: String? = null) {
        if (tabs.isEmpty()) tabs = listOf(TabState(1, uri, title ?: "Inicio"))
        else tabs = tabs.toMutableList().also { it[activeTab] = TabState(it[activeTab].id, uri, title ?: resolve(context, root, uri)?.name ?: "Carpeta") }
        refresh()
    }
    LaunchedEffect(root, currentUri) { refresh() }
    fun showMessage(s: String) { status = s }

    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION) }
            root = uri; tabs = listOf(TabState(1, uri, "Almacenamiento")); activeTab = 0; refresh()
        }
    }

    val allFilesAccessLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (hasAllFilesAccess()) {
            val storage = Uri.fromFile(Environment.getExternalStorageDirectory())
            root = storage
            tabs = listOf(TabState(1, storage, "Almacenamiento interno"))
            activeTab = 0
            refresh()
            showMessage("Acceso al almacenamiento concedido")
        } else {
            showMessage("No se concedió el acceso a todos los archivos")
        }
    }

    fun requestAllFilesAccess() {
        if (hasAllFilesAccess()) {
            val storage = Uri.fromFile(Environment.getExternalStorageDirectory())
            root = storage
            tabs = listOf(TabState(1, storage, "Almacenamiento interno"))
            activeTab = 0
            refresh()
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val intent = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                Uri.parse("package:${context.packageName}"))
            allFilesAccessLauncher.launch(intent)
        } else {
            folderPicker.launch(null)
        }
    }

    val shown = remember(files, query, sort, ascending, searching) {
        val filtered = if (query.isBlank()) files else files.filter { it.name.orEmpty().contains(query, true) }
        val sorted = when (sort) {
            SortMode.NAME -> filtered.sortedBy { it.name?.lowercase().orEmpty() }
            SortMode.SIZE -> filtered.sortedBy { it.length() }
            SortMode.DATE -> filtered.sortedBy { it.lastModified() }
            SortMode.TYPE -> filtered.sortedBy { it.type ?: "" }
        }
        if (ascending) sorted else sorted.reversed()
    }

    fun runOperation(label: String, operation: suspend () -> String) {
        scope.launch {
            busy = true
            val result = withContext(Dispatchers.IO) { runCatching { operation() }.getOrElse { "Error: ${it.message ?: "operación fallida"}" } }
            busy = false; status = result; refresh()
        }
    }
    fun openFile(file: DocumentFile) {
        val mime = file.type ?: "*/*"
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW).setDataAndType(file.uri, mime).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            context.startActivity(intent)
        }.onFailure { showMessage("No hay una aplicación compatible para abrir este archivo") }
    }
    fun createTab(uri: Uri, name: String) {
        val nextId = (tabs.maxOfOrNull { it.id } ?: 0) + 1
        tabs = tabs + TabState(nextId, uri, name); activeTab = tabs.lastIndex; refresh()
    }

    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    title = { Column { Text("RustyFiles", fontWeight = FontWeight.Bold); Text("Administrador de archivos", style = MaterialTheme.typography.labelSmall) } },
                    navigationIcon = {
                        IconButton(onClick = {
                            val cur = currentUri
                            if (root != null && cur != null && cur != root) {
                                go(parentDocumentUri(root!!, cur) ?: root!!)
                            }
                        }, enabled = root != null && currentUri != root) { Icon(Icons.Default.ArrowBack, "Atrás") }
                    },
                    actions = {
                        IconButton(onClick = { requestAllFilesAccess() }) {
                            Icon(if (hasAllFilesAccess()) Icons.Default.FolderSpecial else Icons.Default.FolderOpen,
                                if (hasAllFilesAccess()) "Acceso completo activado" else "Conceder acceso a todos los archivos")
                        }
                        IconButton(onClick = { folderPicker.launch(null) }) {
                            Icon(Icons.Default.FolderOpen, "Elegir tarjeta SD u otra carpeta")
                        }
                        IconButton(onClick = { searching = !searching; query = "" }) { Icon(Icons.Default.Search, "Buscar") }
                        IconButton(onClick = { layout = if (layout == LayoutMode.LIST) LayoutMode.GRID else LayoutMode.LIST }) { Icon(if (layout == LayoutMode.LIST) Icons.Default.GridView else Icons.Default.ViewList, "Cambiar vista") }
                        IconButton(onClick = { showMessage(RustBackend.status()) }) { Icon(Icons.Default.Memory, "Estado del motor Rust") }
                        IconButton(onClick = { sort = SortMode.entries[(sort.ordinal + 1) % SortMode.entries.size] }) { Icon(Icons.Default.Sort, "Ordenar") }
                    }
                )
                if (searching) OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), placeholder = { Text("Buscar en esta carpeta…") }, singleLine = true, leadingIcon = { Icon(Icons.Default.Search, null) }, trailingIcon = { IconButton(onClick = { query = "" }) { Icon(Icons.Default.Close, "Limpiar") } })
                if (tabs.isNotEmpty()) {
                    ScrollableTabRow(selectedTabIndex = activeTab, edgePadding = 8.dp) {
                        tabs.forEachIndexed { index, tab ->
                            Tab(selected = index == activeTab, onClick = { activeTab = index; refresh() }, text = { Text(tab.title, maxLines = 1) }, icon = { Icon(Icons.Default.Folder, null) })
                        }
                        TextButton(onClick = { currentUri?.let { createTab(it, "Nueva pestaña") } }) { Icon(Icons.Default.Add, null) }
                    }
                }
            }
        },
        floatingActionButton = {
            if (root != null) FloatingActionButton(onClick = { dialog = "new"; input = "" }) { Icon(Icons.Default.CreateNewFolder, "Nueva carpeta") }
        }
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            if (root == null) {
                Box(Modifier.fillMaxSize().padding(28.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Icon(Icons.Default.FolderSpecial, null, Modifier.size(72.dp), tint = MaterialTheme.colorScheme.primary)
                        Text("Tus archivos, a tu manera", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text("Concede acceso al almacenamiento compartido para explorar tus archivos y carpetas desde RustyFiles.", style = MaterialTheme.typography.bodyMedium)
                        Button(onClick = { requestAllFilesAccess() }) {
                            Icon(Icons.Default.FolderSpecial, null); Spacer(Modifier.width(8.dp)); Text("Conceder acceso a todos los archivos")
                        }
                        TextButton(onClick = { folderPicker.launch(null) }) { Text("O seleccionar solamente una carpeta") }
                        Text("Android abrirá un ajuste especial del sistema. Activa «Permitir administrar todos los archivos» y vuelve a RustyFiles.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            } else {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(tabs.getOrNull(activeTab)?.title ?: "Archivos", fontWeight = FontWeight.SemiBold)
                        Text("${shown.size} elementos · ${sort.name.lowercase()}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (selected.isNotEmpty()) {
                        Text("${selected.size} seleccionados", style = MaterialTheme.typography.labelMedium)
                        IconButton(onClick = { clipboard = files.filter { selected.contains(it.uri) }; cutMode = false; showMessage("Copiado al portapapeles de RustyFiles") }) { Icon(Icons.Default.ContentCopy, "Copiar") }
                        IconButton(onClick = { clipboard = files.filter { selected.contains(it.uri) }; cutMode = true; showMessage("Listo para mover") }) { Icon(Icons.Default.DriveFileMove, "Cortar") }
                        IconButton(onClick = { dialog = "delete" }) { Icon(Icons.Default.Delete, "Eliminar") }
                    } else {
                        IconButton(onClick = { ascending = !ascending }) { Icon(if (ascending) Icons.Default.ArrowUpward else Icons.Default.ArrowDownward, "Invertir orden") }
                    }
                }
                if (clipboard.isNotEmpty()) {
                    Surface(color = MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("${clipboard.size} elemento(s) ${if (cutMode) "para mover" else "copiados"}", Modifier.weight(1f), style = MaterialTheme.typography.labelMedium)
                            TextButton(onClick = {
                                val dest = currentUri
                                if (dest != null) runOperation("paste") { pasteItems(context, clipboard, root!!, dest, cutMode).also { clipboard = emptyList() } }
                            }) { Text("Pegar aquí") }
                            IconButton(onClick = { clipboard = emptyList() }) { Icon(Icons.Default.Close, "Cancelar") }
                        }
                    }
                }
                if (shown.isEmpty()) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text(if (query.isBlank()) "Esta carpeta está vacía" else "No se encontraron resultados") }
                else if (layout == LayoutMode.LIST) {
                    LazyColumn {
                        items(shown, key = { it.uri.toString() }) { file ->
                            FileRow(file, selected.contains(file.uri), onClick = { if (file.isDirectory) go(file.uri) else openFile(file) }, onLongClick = { selected = if (selected.contains(file.uri)) selected - file.uri else selected + file.uri }, onMenu = { target = file; dialog = "menu" })
                        }
                    }
                } else {
                    LazyVerticalGrid(columns = GridCells.Adaptive(112.dp), contentPadding = PaddingValues(8.dp)) {
                        items(shown, key = { it.uri.toString() }) { file ->
                            Card(Modifier.padding(5.dp).fillMaxWidth().clickable { if (file.isDirectory) go(file.uri) else openFile(file) }, shape = RoundedCornerShape(14.dp)) {
                                Column(Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(if (file.isDirectory) Icons.Default.Folder else Icons.Default.InsertDriveFile, null, Modifier.size(42.dp), tint = MaterialTheme.colorScheme.primary)
                                    Spacer(Modifier.height(8.dp)); Text(file.name ?: "Sin nombre", maxLines = 2, style = MaterialTheme.typography.bodySmall)
                                    Checkbox(selected.contains(file.uri), { selected = if (it) selected + file.uri else selected - file.uri })
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (dialog == "new") AlertDialog(onDismissRequest = { dialog = "" }, title = { Text("Nueva carpeta") },
        text = { OutlinedTextField(input, { input = it }, label = { Text("Nombre") }, singleLine = true) },
        confirmButton = { TextButton(enabled = input.isNotBlank(), onClick = { val parent = currentUri; dialog = ""; if (parent != null) runOperation("create") { val dir = resolve(context, root, parent)?.createDirectory(input.trim()); if (dir != null) "Carpeta creada" else "No se pudo crear" } }) { Text("Crear") } },
        dismissButton = { TextButton(onClick = { dialog = "" }) { Text("Cancelar") } })
    if (dialog == "menu" && target != null) {
        val f = target!!
        AlertDialog(onDismissRequest = { dialog = "" }, title = { Text(f.name ?: "Archivo") },
            text = { Column {
                TextButton(onClick = { input = f.name ?: ""; dialog = "rename" }) { Icon(Icons.Default.Edit, null); Text(" Renombrar") }
                TextButton(onClick = { clipboard = listOf(f); cutMode = false; dialog = "" }) { Icon(Icons.Default.ContentCopy, null); Text(" Copiar") }
                TextButton(onClick = { clipboard = listOf(f); cutMode = true; dialog = "" }) { Icon(Icons.Default.DriveFileMove, null); Text(" Mover") }
                TextButton(onClick = { dialog = "details" }) { Icon(Icons.Default.Info, null); Text(" Propiedades") }
                TextButton(onClick = { dialog = "delete" }) { Icon(Icons.Default.Delete, null); Text(" Eliminar") }
                if (f.isDirectory || f.name?.endsWith(".zip", true) != true) TextButton(onClick = {
                    val dest = currentUri
                    dialog = ""
                    if (dest != null) runOperation("zip") { zipDocuments(context, listOf(f), resolve(context, root, dest)!!); "Archivo ZIP creado" }
                }) { Icon(Icons.Default.FolderZip, null); Text(" Comprimir en ZIP") }
                if (!f.isDirectory && isArchiveName(f.name)) TextButton(onClick = {
                    val archiveName = f.name ?: "archive"
                    val destUri = currentUri
                    dialog = ""
                    if (destUri != null) runOperation("Rust archive list") {
                        val cached = copyToCache(context, f, archiveName)
                        try {
                            val result = org.json.JSONObject(RustBackend.listArchive(cached.absolutePath))
                            if (!result.optBoolean("ok")) "Rust: ${result.optString("error")}"
                            else {
                                val entries = result.optJSONArray("entries")
                                val preview = (0 until minOf(entries?.length() ?: 0, 4)).mapNotNull { i -> entries?.optJSONObject(i)?.optString("path") }
                                "Motor Rust: ${entries?.length() ?: 0} entradas · ${preview.joinToString(", ")}"
                            }
                        } finally { cached.delete() }
                    }
                }) { Icon(Icons.Default.Code, null); Text(" Contenido con motor Rust") }
                if (!f.isDirectory && isArchiveName(f.name)) TextButton(onClick = {
                    val archiveName = f.name ?: "archive"
                    val destUri = currentUri
                    dialog = ""
                    if (destUri != null) runOperation("Rust archive extract") {
                        val cached = copyToCache(context, f, archiveName)
                        val output = java.io.File(context.cacheDir, "rf-extract-${System.currentTimeMillis()}").apply { mkdirs() }
                        try {
                            val result = org.json.JSONObject(RustBackend.extractArchive(cached.absolutePath, output.absolutePath))
                            if (!result.optBoolean("ok")) "Rust: ${result.optString("error")}"
                            else {
                                val targetFolder = resolve(context, root, destUri) ?: error("Destino no disponible")
                                val extracted = copyNativeOutput(context, output, targetFolder)
                                "${result.optLong("files")} archivos extraídos con Rust ($extracted copiados)"
                            }
                        } finally { cached.delete(); output.deleteRecursively() }
                    }
                }) { Icon(Icons.Default.Unarchive, null); Text(" Extraer con motor Rust") }
                if (!f.isDirectory && f.name?.endsWith(".zip", true) == true) TextButton(onClick = {
                    val dest = currentUri
                    dialog = ""
                    if (dest != null) runOperation("unzip") { extractZip(context, f, resolve(context, root, dest)!!); "ZIP extraído" }
                }) { Icon(Icons.Default.Unarchive, null); Text(" Extraer aquí") }
                if (!f.isDirectory) TextButton(onClick = { openFile(f); dialog = "" }) { Icon(Icons.Default.OpenInNew, null); Text(" Abrir") }
            } },
            confirmButton = { TextButton(onClick = { dialog = ""; target = null }) { Text("Cerrar") } })
    }
    if (dialog == "rename" && target != null) AlertDialog(onDismissRequest = { dialog = "" }, title = { Text("Renombrar") },
        text = { OutlinedTextField(input, { input = it }, singleLine = true) },
        confirmButton = { TextButton(onClick = { val f = target!!; dialog = ""; runOperation("rename") { if (f.renameTo(input.trim())) "Nombre actualizado" else "No se pudo renombrar" } }) { Text("Guardar") } },
        dismissButton = { TextButton(onClick = { dialog = "" }) { Text("Cancelar") } })
    if (dialog == "delete") AlertDialog(onDismissRequest = { dialog = "" }, title = { Text("Eliminar elementos") }, text = { Text("¿Quieres eliminar ${if (selected.isNotEmpty()) selected.size else 1} elemento(s)? Esta acción no se puede deshacer.") },
        confirmButton = { TextButton(onClick = { val list = if (selected.isNotEmpty()) files.filter { it.uri in selected } else listOfNotNull(target); dialog = ""; runOperation("delete") { var n = 0; list.forEach { if (it.delete()) n++ }; "$n elemento(s) eliminado(s)" } }) { Text("Eliminar") } },
        dismissButton = { TextButton(onClick = { dialog = "" }) { Text("Cancelar") } })
    if (dialog == "details" && target != null) AlertDialog(onDismissRequest = { dialog = "" }, title = { Text("Propiedades") },
        text = { Column { Text("Nombre: ${target!!.name}"); Text("Tipo: ${if (target!!.isDirectory) "Carpeta" else target!!.type ?: "Archivo"}"); Text("Tamaño: ${target!!.length()} bytes"); Text("Modificado: ${target!!.lastModified()}") } },
        confirmButton = { TextButton(onClick = { dialog = "" }) { Text("Cerrar") } })

    LaunchedEffect(status) { if (status != null) { kotlinx.coroutines.delay(2600); status = null } }
    if (status != null || busy) {
        SnackbarHost(hostState = remember { SnackbarHostState() }, modifier = Modifier)
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        status?.let { Text(it, Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.inverseSurface).padding(10.dp), color = MaterialTheme.colorScheme.inverseOnSurface) }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun FileRow(file: DocumentFile, selected: Boolean, onClick: () -> Unit, onLongClick: () -> Unit, onMenu: () -> Unit) {
    Row(Modifier.fillMaxWidth().combinedClickable(onClick = onClick, onLongClick = onLongClick).background(if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface).padding(start = 14.dp, end = 4.dp, top = 9.dp, bottom = 9.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(if (file.isDirectory) Icons.Default.Folder else fileIcon(file.name), null, Modifier.size(30.dp), tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(13.dp))
        Column(Modifier.weight(1f)) {
            Text(file.name ?: "Sin nombre", maxLines = 1, fontWeight = FontWeight.Medium)
            Text(if (file.isDirectory) "Carpeta" else "${formatBytes(file.length())} · ${file.type ?: "Archivo"}", maxLines = 1, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (selected) Icon(Icons.Default.CheckCircle, null, tint = MaterialTheme.colorScheme.primary)
        IconButton(onClick = onMenu) { Icon(Icons.Default.MoreVert, "Más opciones") }
    }
    HorizontalDivider()
}
private fun fileIcon(name: String?): androidx.compose.ui.graphics.vector.ImageVector {
    val ext = name?.substringAfterLast('.', "")?.lowercase()
    return when (ext) {
        "jpg","jpeg","png","webp","gif","heic" -> Icons.Default.Image
        "mp4","mkv","mov","webm" -> Icons.Default.Movie
        "mp3","wav","flac","m4a" -> Icons.Default.AudioFile
        "zip","7z","rar","tar","gz" -> Icons.Default.FolderZip
        "pdf" -> Icons.Default.PictureAsPdf
        else -> Icons.Default.InsertDriveFile
    }
}
private fun zipDocuments(context: android.content.Context, sources: List<DocumentFile>, destination: DocumentFile) {
    val zipName = (sources.firstOrNull()?.name ?: "archivos").substringBeforeLast('.') + if (sources.size > 1) "-seleccion.zip" else ".zip"
    val output = destination.createFile("application/zip", zipName) ?: error("No se pudo crear el ZIP")
    try {
        openDocumentOutput(context, output).use { raw ->
            ZipOutputStream(BufferedOutputStream(raw)).use { zip ->
                fun add(doc: DocumentFile, path: String) {
                    val name = path + (doc.name ?: "archivo")
                    if (doc.isDirectory) {
                        zip.putNextEntry(ZipEntry("$name/")); zip.closeEntry()
                        doc.listFiles().forEach { add(it, "$name/") }
                    } else {
                        zip.putNextEntry(ZipEntry(name))
                        openDocumentInput(context, doc).use { it.copyTo(zip) }
                        zip.closeEntry()
                    }
                }
                sources.forEach { add(it, "") }
            }
        }
    } catch (e: Exception) { output.delete(); throw e }
}
private fun extractZip(context: android.content.Context, archive: DocumentFile, destination: DocumentFile) {
    openDocumentInput(context, archive).use { raw ->
        ZipInputStream(BufferedInputStream(raw)).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                val safe = entry.name.replace('\\', '/').split('/').filter { it.isNotBlank() && it != "." && it != ".." }
                if (safe.isEmpty()) { zip.closeEntry(); continue }
                var parent = destination
                for (part in safe.dropLast(1)) parent = parent.findFile(part) ?: parent.createDirectory(part) ?: error("No se pudo crear carpeta")
                if (entry.isDirectory) parent.findFile(safe.last()) ?: parent.createDirectory(safe.last())
                else {
                    val out = parent.createFile("application/octet-stream", safe.last()) ?: error("No se pudo crear ${safe.last()}")
                    openDocumentOutput(context, out).use { zip.copyTo(it) }
                }
                zip.closeEntry()
            }
        }
    } ?: error("No se pudo leer el ZIP")
}
private fun isArchiveName(name: String?): Boolean {
    val n = name?.lowercase() ?: return false
    return listOf(".zip", ".7z", ".rar", ".tar", ".tar.gz", ".tgz", ".tar.zst", ".tzst", ".gz", ".xz", ".zst", ".bz2", ".iso").any { n.endsWith(it) }
}
private fun copyToCache(context: android.content.Context, doc: DocumentFile, name: String): java.io.File {
    val safe = name.replace(Regex("[^A-Za-z0-9._-]"), "_")
    val out = java.io.File(context.cacheDir, "rf-in-${System.currentTimeMillis()}-$safe")
    openDocumentInput(context, doc).use { input -> out.outputStream().use { output -> input.copyTo(output) } }
        ?: error("No se pudo leer el archivo")
    return out
}
private fun copyNativeOutput(context: android.content.Context, source: java.io.File, destination: DocumentFile): Int {
    var count = 0
    source.listFiles()?.forEach { file ->
        if (file.isDirectory) {
            val dir = destination.createDirectory(file.name) ?: error("No se pudo crear ${file.name}")
            count += copyNativeOutput(context, file, dir)
        } else {
            val out = destination.createFile("application/octet-stream", file.name) ?: error("No se pudo crear ${file.name}")
            file.inputStream().use { input ->
                openDocumentOutput(context, out).use { output -> input.copyTo(output) }
            }
            count++
        }
    }
    return count
}
private fun formatBytes(n: Long): String = when { n < 1024 -> "$n B"; n < 1024*1024 -> "${n/1024} KB"; n < 1024L*1024*1024 -> "${n/(1024*1024)} MB"; else -> "%.2f GB".format(n.toDouble()/(1024*1024*1024)) }

private fun hasAllFilesAccess(): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.R || Environment.isExternalStorageManager()

private fun parentDocumentUri(root: Uri, current: Uri): Uri? = runCatching {
    if (root.scheme == "file" && current.scheme == "file") {
        val rootPath = File(root.path ?: return null).canonicalFile
        val parent = File(current.path ?: return null).canonicalFile.parentFile ?: return null
        if (parent.path != rootPath.path && !parent.path.startsWith(rootPath.path + File.separator)) null
        else Uri.fromFile(parent)
    } else {
        val id = DocumentsContract.getDocumentId(current)
        val parentId = id.substringBeforeLast('/', "")
        if (parentId.isBlank()) null else DocumentsContract.buildDocumentUriUsingTree(root, parentId)
    }
}.getOrNull()

private fun resolve(context: android.content.Context, root: Uri?, target: Uri?): DocumentFile? {
    if (root == null || target == null) return null
    if (root.scheme == "file" && target.scheme == "file") {
        if (!hasAllFilesAccess()) return null
        val rootFile = File(root.path ?: return null).canonicalFile
        val targetFile = File(target.path ?: return null).canonicalFile
        if (targetFile.path != rootFile.path && !targetFile.path.startsWith(rootFile.path + File.separator)) return null
        return DocumentFile.fromFile(targetFile)
    }
    val tree = DocumentFile.fromTreeUri(context, root) ?: return null
    return findDoc(tree, target)
}
private fun findDoc(node: DocumentFile, uri: Uri): DocumentFile? {
    if (node.uri == uri) return node
    if (!node.isDirectory) return null
    for (child in node.listFiles()) findDoc(child, uri)?.let { return it }
    return null
}
private fun openDocumentInput(context: android.content.Context, document: DocumentFile): java.io.InputStream {
    return if (document.uri.scheme == "file") FileInputStream(File(document.uri.path!!))
    else context.contentResolver.openInputStream(document.uri) ?: error("No se pudo leer ${document.name}")
}
private fun openDocumentOutput(context: android.content.Context, document: DocumentFile): java.io.OutputStream {
    return if (document.uri.scheme == "file") FileOutputStream(File(document.uri.path!!))
    else context.contentResolver.openOutputStream(document.uri, "w") ?: error("No se pudo escribir ${document.name}")
}
private fun pasteItems(context: android.content.Context, sources: List<DocumentFile>, root: Uri, destUri: Uri, cut: Boolean): String {
    val dest = resolve(context, root, destUri) ?: return "Destino no disponible"
    var count = 0
    for (src in sources) {
        if (src.uri == dest.uri) continue
        val copied = copyDocument(context, src, dest)
        if (copied && (!cut || src.delete())) count++
    }
    return "$count elemento(s) ${if (cut) "movido(s)" else "copiado(s)"}"
}
private fun copyDocument(context: android.content.Context, source: DocumentFile, destination: DocumentFile): Boolean {
    val name = source.name ?: "archivo"
    if (source.isDirectory) {
        val folder = destination.createDirectory(name) ?: return false
        return source.listFiles().all { copyDocument(context, it, folder) }
    }
    val out = destination.createFile(source.type ?: "application/octet-stream", name) ?: return false
    return runCatching {
        openDocumentInput(context, source).use { input ->
            openDocumentOutput(context, out).use { output -> input.copyTo(output) }
        }; true
    }.getOrElse { out.delete(); false }
}
