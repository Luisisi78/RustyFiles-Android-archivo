use jni::objects::{JClass, JString};
use jni::sys::{jboolean, jstring};
use jni::JNIEnv;
use std::path::Path;

fn java_string<'local>(env: &mut JNIEnv<'local>, value: String) -> jstring {
    match env.new_string(value) {
        Ok(s) => s.into_raw(),
        Err(_) => std::ptr::null_mut(),
    }
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_rustyfiles_android_RustBackend_nativeVersion(
    mut env: JNIEnv, _class: JClass,
) -> jstring {
    java_string(&mut env, format!("Rust engine · rf-core {} · rf-archive {}", env!("CARGO_PKG_VERSION"), env!("CARGO_PKG_VERSION")))
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_rustyfiles_android_RustBackend_nativeReadConfig(
    mut env: JNIEnv, _class: JClass, path: JString,
) -> jstring {
    let path: String = match env.get_string(&path) { Ok(s) => s.into(), Err(_) => return java_string(&mut env, r#"{"ok":false,"error":"invalid path"}"#.into()) };
    let result = rf_core::read_config(Path::new(&path));
    let payload = match result {
        Ok(contents) => serde_json::json!({"ok":true,"contents":contents}),
        Err(error) => serde_json::json!({"ok":false,"error":error.to_string()}),
    };
    java_string(&mut env, payload.to_string())
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_rustyfiles_android_RustBackend_nativeListArchive(
    mut env: JNIEnv, _class: JClass, path: JString,
) -> jstring {
    let path: String = match env.get_string(&path) { Ok(s) => s.into(), Err(_) => return java_string(&mut env, r#"{"ok":false,"error":"invalid path"}"#.into()) };
    let payload = match rf_archive::list(Path::new(&path)) {
        Ok(entries) => {
            let items: Vec<_> = entries.into_iter().map(|e| serde_json::json!({
                "path": e.path, "size": e.size, "packed": e.packed,
                "directory": e.is_dir, "modifiedMs": e.modified_ms, "encrypted": e.encrypted
            })).collect();
            serde_json::json!({"ok":true,"entries":items})
        }
        Err(error) => serde_json::json!({"ok":false,"error":error.to_string()}),
    };
    java_string(&mut env, payload.to_string())
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_rustyfiles_android_RustBackend_nativeExtractArchive(
    mut env: JNIEnv, _class: JClass, archive: JString, destination: JString,
) -> jstring {
    let archive: String = match env.get_string(&archive) { Ok(s) => s.into(), Err(_) => return java_string(&mut env, r#"{"ok":false,"error":"invalid archive path"}"#.into()) };
    let destination: String = match env.get_string(&destination) { Ok(s) => s.into(), Err(_) => return java_string(&mut env, r#"{"ok":false,"error":"invalid destination path"}"#.into()) };
    let mut progress = |_p: rf_archive::Progress| {};
    let cancelled = || false;
    let payload = match rf_archive::extract(Path::new(&archive), Path::new(&destination), &mut progress, &cancelled) {
        Ok(stats) => serde_json::json!({"ok":true,"files":stats.files,"dirs":stats.dirs,"bytes":stats.bytes,"skipped":stats.skipped}),
        Err(error) => serde_json::json!({"ok":false,"error":error.to_string()}),
    };
    java_string(&mut env, payload.to_string())
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_rustyfiles_android_RustBackend_nativeCoreAvailable(
    _env: JNIEnv, _class: JClass,
) -> jboolean { 1 }
