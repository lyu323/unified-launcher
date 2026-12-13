//! 统一隧道启动器 · Rust 核心层 JNI 导出
//!
//! 导出给 `net.lyu323.unified.RustCore` 调用。除字符串转换外不依赖 JNI 函数表的
//! 复杂能力，所有入参/返回值都是标量或 NewStringUTF，避免跨 NDK 版本的表偏移风险。

pub mod logic;

use logic::*;
use std::ffi::{c_char, c_float, c_int, c_longlong, c_void, CString};
use std::ptr;

type JNIEnv = *mut c_void;
type JClass = *mut c_void;
type JString = *mut c_void;

// JNI 函数表槽位（jni.h 标准顺序）
const NEW_STRING_UTF: usize = 167;
const GET_STRING_UTF_CHARS: usize = 169;
const RELEASE_STRING_UTF_CHARS: usize = 170;

type NewStringUtfFn = unsafe extern "C" fn(JNIEnv, *const c_char) -> JString;
type GetStringUtfCharsFn =
    unsafe extern "C" fn(JNIEnv, JString, *const u8) -> *const c_char;
type ReleaseStringUtfCharsFn = unsafe extern "C" fn(JNIEnv, JString, *const c_char);

#[inline]
unsafe fn jni_fn<T: Copy>(env: JNIEnv, idx: usize) -> T {
    let table = *(env as *const *const *mut c_void);
    let p = *table.add(idx);
    std::mem::transmute_copy(&p)
}

unsafe fn to_string(env: JNIEnv, s: &str) -> JString {
    let f: NewStringUtfFn = jni_fn(env, NEW_STRING_UTF);
    match CString::new(s) {
        Ok(c) => f(env, c.as_ptr()),
        Err(_) => ptr::null_mut(),
    }
}

unsafe fn from_string(env: JNIEnv, s: JString) -> String {
    if s.is_null() {
        return String::new();
    }
    let get: GetStringUtfCharsFn = jni_fn(env, GET_STRING_UTF_CHARS);
    let release: ReleaseStringUtfCharsFn = jni_fn(env, RELEASE_STRING_UTF_CHARS);
    let p = get(env, s, ptr::null());
    if p.is_null() {
        return String::new();
    }
    let out = std::ffi::CStr::from_ptr(p).to_string_lossy().into_owned();
    release(env, s, p);
    out
}

fn abi() -> &'static str {
    if cfg!(target_arch = "aarch64") {
        "arm64-v8a"
    } else if cfg!(target_arch = "arm") {
        "armeabi-v7a"
    } else if cfg!(target_arch = "x86_64") {
        "x86_64"
    } else {
        "unknown"
    }
}

/// 色板槽位：0bg 1card 2text 3muted 4line 5accent 6pink 7pinkBg 8soft 9tint
/// 10accentDeep 11dark 12dock 13fade 14chip 15onAccent 16navIdle
/// 17ok 18err 19info 20warn 21chm 22mef 23panel 24darkSkin(0/1)
#[no_mangle]
pub unsafe extern "C" fn Java_net_lyu323_unified_RustCore_slot(
    _env: JNIEnv, _cls: JClass, id: c_int, slot: c_int,
) -> c_int {
    if !(0..25).contains(&slot) { return 0; }
    palette(id)[slot as usize]
}

#[no_mangle]
pub unsafe extern "C" fn Java_net_lyu323_unified_RustCore_mix(
    _env: JNIEnv, _cls: JClass, a: c_int, b: c_int, t: c_float,
) -> c_int {
    mix(a, b, t)
}

#[no_mangle]
pub unsafe extern "C" fn Java_net_lyu323_unified_RustCore_dist(
    _env: JNIEnv, _cls: JClass, a: c_int, b: c_int,
) -> c_int {
    dist(a, b)
}

#[no_mangle]
pub unsafe extern "C" fn Java_net_lyu323_unified_RustCore_signature(
    env: JNIEnv, _cls: JClass, text: JString,
) -> c_longlong {
    fnv1a64(&from_string(env, text))
}

#[no_mangle]
pub unsafe extern "C" fn Java_net_lyu323_unified_RustCore_diagnose(
    env: JNIEnv, _cls: JClass, line: JString,
) -> c_int {
    diagnose(&from_string(env, line))
}

#[no_mangle]
pub unsafe extern "C" fn Java_net_lyu323_unified_RustCore_reason(
    env: JNIEnv, _cls: JClass, code: c_int,
) -> JString {
    to_string(env, reason(code))
}

#[no_mangle]
pub unsafe extern "C" fn Java_net_lyu323_unified_RustCore_advice(
    env: JNIEnv, _cls: JClass, code: c_int,
) -> JString {
    to_string(env, advice(code))
}

#[no_mangle]
pub unsafe extern "C" fn Java_net_lyu323_unified_RustCore_mergeCount(
    env: JNIEnv, _cls: JClass, a: JString, b: JString,
) -> c_int {
    let sa = from_string(env, a);
    let sb = from_string(env, b);
    node_union_count(&[sa.as_str(), sb.as_str()]) as c_int
}

#[no_mangle]
pub unsafe extern "C" fn Java_net_lyu323_unified_RustCore_portCheck(
    _env: JNIEnv, _cls: JClass, port: c_int,
) -> c_int {
    port_check(port)
}

#[no_mangle]
pub unsafe extern "C" fn Java_net_lyu323_unified_RustCore_boot(
    env: JNIEnv, _cls: JClass,
) -> JString {
    to_string(env, &format!("unified_core 6.0.0 · Rust 核心 · {}", abi()))
}

#[no_mangle]
pub unsafe extern "C" fn Java_net_lyu323_unified_RustCore_selftest(
    env: JNIEnv, _cls: JClass,
) -> JString {
    let (ok, total) = selftest();
    to_string(env, &format!("Rust 核心自检 {}/{} 通过 · {}", ok, total, abi()))
}

// Android 没有独立的 libunwind.so；本 crate panic=abort，unwind 路径不会被调用。
// 用空实现填满这些未定义符号，避免 BIND_NOW 在 loadLibrary 阶段解析失败。
macro_rules! unwind_stub {
    ($($n:ident),* $(,)?) => { $(
        #[no_mangle]
        pub extern "C" fn $n() {}
    )* };
}
unwind_stub!(
    _Unwind_Resume, _Unwind_GetIP, _Unwind_GetTextRelBase, _Unwind_GetDataRelBase,
    _Unwind_Backtrace, _Unwind_GetLanguageSpecificData, _Unwind_GetIPInfo,
    _Unwind_GetRegionStart, _Unwind_SetGR, _Unwind_SetIP,
);
