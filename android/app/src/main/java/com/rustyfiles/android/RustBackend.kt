package com.rustyfiles.android

/**
 * JNI facade for the shared Rust engine. The archive engine and portable rf-core
 * functions execute in Rust; Kotlin owns Android UI, SAF permissions and URI handling.
 */
object RustBackend {
    @Volatile private var loaded = false
    @Volatile private var loadError: String? = null

    fun available(): Boolean {
        if (!loaded && loadError == null) {
            synchronized(this) {
                if (!loaded && loadError == null) {
                    try { System.loadLibrary("rustyfiles_android"); loaded = true }
                    catch (e: UnsatisfiedLinkError) { loadError = e.message ?: "Native library unavailable" }
                }
            }
        }
        return loaded
    }

    fun status(): String = if (available()) nativeVersion() else "Rust engine unavailable: ${loadError ?: "not loaded"}"
    fun listArchive(path: String): String {
        check(available()) { loadError ?: "Rust engine unavailable" }
        return nativeListArchive(path)
    }
    fun extractArchive(archive: String, destination: String): String {
        check(available()) { loadError ?: "Rust engine unavailable" }
        return nativeExtractArchive(archive, destination)
    }

    private external fun nativeVersion(): String
    private external fun nativeReadConfig(path: String): String
    private external fun nativeListArchive(path: String): String
    private external fun nativeExtractArchive(archive: String, destination: String): String
    private external fun nativeCoreAvailable(): Boolean
}
