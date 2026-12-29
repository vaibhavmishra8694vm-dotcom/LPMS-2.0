//! Zero-dependency raw C-ABI JNI bridge for `com.lpms.app.rust.LpmsRustCore`.
//! Uses UTF-16 JNI functions (`NewString`, `GetStringLength`, `GetStringChars`, `ReleaseStringChars`)
//! verified against OpenJDK 21 `jni.h` so emojis (⚖️, 🏠, 🚔) and Devanagari pass losslessly.

use std::ffi::c_void;
use std::slice;

use crate::{
    diary_date, emoji_matcher, json_escape, key_facts, legal_query, model_catalog,
    normalize_digits, sanitizer, search, section_finder, split_parties_text, text_quality,
    timeline, vcard, VERSION,
};

type JNIEnv = *mut *const *const c_void;
type JObject = *mut c_void;
type JString = *mut c_void;
type JByteArray = *mut c_void;
type JSize = i32;
type JBoolean = u8;

// Exact JNINativeInterface vtable slot indices verified from OpenJDK 21 jni.h
const SLOT_NEW_STRING: usize = 163;
const SLOT_GET_STRING_LENGTH: usize = 164;
const SLOT_GET_STRING_CHARS: usize = 165;
const SLOT_RELEASE_STRING_CHARS: usize = 166;
const SLOT_GET_ARRAY_LENGTH: usize = 171;
const SLOT_GET_BYTE_ARRAY_ELEMENTS: usize = 184;
const SLOT_RELEASE_BYTE_ARRAY_ELEMENTS: usize = 192;

unsafe fn read_jstring(env: JNIEnv, s: JString) -> String {
    if env.is_null() || s.is_null() {
        return String::new();
    }
    let table = *env;
    let get_len: extern "system" fn(JNIEnv, JString) -> JSize =
        std::mem::transmute(*table.add(SLOT_GET_STRING_LENGTH));
    let get_chars: extern "system" fn(JNIEnv, JString, *mut JBoolean) -> *const u16 =
        std::mem::transmute(*table.add(SLOT_GET_STRING_CHARS));
    let rel_chars: extern "system" fn(JNIEnv, JString, *const u16) =
        std::mem::transmute(*table.add(SLOT_RELEASE_STRING_CHARS));

    let len = get_len(env, s);
    if len <= 0 {
        return String::new();
    }
    let ptr = get_chars(env, s, std::ptr::null_mut());
    if ptr.is_null() {
        return String::new();
    }
    let utf16 = slice::from_raw_parts(ptr, len as usize);
    let out = String::from_utf16_lossy(utf16);
    rel_chars(env, s, ptr);
    out
}

unsafe fn new_jstring(env: JNIEnv, value: &str) -> JString {
    if env.is_null() {
        return std::ptr::null_mut();
    }
    let table = *env;
    let new_str: extern "system" fn(JNIEnv, *const u16, JSize) -> JString =
        std::mem::transmute(*table.add(SLOT_NEW_STRING));
    let utf16: Vec<u16> = value.encode_utf16().collect();
    new_str(env, utf16.as_ptr(), utf16.len() as JSize)
}

unsafe fn read_jbytes(env: JNIEnv, arr: JByteArray) -> Vec<u8> {
    if env.is_null() || arr.is_null() {
        return Vec::new();
    }
    let table = *env;
    let get_len: extern "system" fn(JNIEnv, JByteArray) -> JSize =
        std::mem::transmute(*table.add(SLOT_GET_ARRAY_LENGTH));
    let get_elems: extern "system" fn(JNIEnv, JByteArray, *mut JBoolean) -> *mut i8 =
        std::mem::transmute(*table.add(SLOT_GET_BYTE_ARRAY_ELEMENTS));
    let rel_elems: extern "system" fn(JNIEnv, JByteArray, *mut i8, i32) =
        std::mem::transmute(*table.add(SLOT_RELEASE_BYTE_ARRAY_ELEMENTS));

    let len = get_len(env, arr);
    if len <= 0 {
        return Vec::new();
    }
    let ptr = get_elems(env, arr, std::ptr::null_mut());
    if ptr.is_null() {
        return Vec::new();
    }
    let out = slice::from_raw_parts(ptr as *const u8, len as usize).to_vec();
    rel_elems(env, arr, ptr, 2); // JNI_ABORT (read-only)
    out
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_lpms_app_rust_LpmsRustCore_nativeVersion(
    env: JNIEnv,
    _cls: JObject,
) -> JString {
    new_jstring(env, VERSION)
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_lpms_app_rust_LpmsRustCore_nativeNormalizeDigits(
    env: JNIEnv,
    _cls: JObject,
    input: JString,
) -> JString {
    let s = read_jstring(env, input);
    new_jstring(env, &normalize_digits(&s))
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_lpms_app_rust_LpmsRustCore_nativeSanitizeQuestion(
    env: JNIEnv,
    _cls: JObject,
    text: JString,
    enabled: JBoolean,
) -> JString {
    let s = read_jstring(env, text);
    new_jstring(env, &sanitizer::sanitize(&s, enabled != 0))
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_lpms_app_rust_LpmsRustCore_nativeMatchNotebookEmoji(
    env: JNIEnv,
    _cls: JObject,
    title: JString,
) -> JString {
    let s = read_jstring(env, title);
    new_jstring(env, emoji_matcher::match_emoji(&s))
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_lpms_app_rust_LpmsRustCore_nativeIsTextGarbled(
    env: JNIEnv,
    _cls: JObject,
    text: JString,
) -> JBoolean {
    let s = read_jstring(env, text);
    if text_quality::is_text_garbled(&s) { 1 } else { 0 }
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_lpms_app_rust_LpmsRustCore_nativeBuildFtsQuery(
    env: JNIEnv,
    _cls: JObject,
    raw_query: JString,
    use_or: JBoolean,
) -> JString {
    let s = read_jstring(env, raw_query);
    let parsed = search::parse_query(&s);
    new_jstring(env, &search::build_fts_query(&parsed, use_or != 0))
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_lpms_app_rust_LpmsRustCore_nativeComputeBm25(
    env: JNIEnv,
    _cls: JObject,
    match_info: JByteArray,
) -> f64 {
    let bytes = read_jbytes(env, match_info);
    search::compute_bm25_from_matchinfo(&bytes)
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_lpms_app_rust_LpmsRustCore_nativeExpandLegalQueryJson(
    env: JNIEnv,
    _cls: JObject,
    raw_query: JString,
) -> JString {
    let s = read_jstring(env, raw_query);
    let res = legal_query::expand(&s);
    let p_json = res.search_phrases.iter().map(|p| json_escape(p)).collect::<Vec<_>>().join(",");
    let l_json = res.display_labels.iter().map(|l| json_escape(l)).collect::<Vec<_>>().join(",");
    let json = format!("{{\"phrases\":[{}],\"labels\":[{}]}}", p_json, l_json);
    new_jstring(env, &json)
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_lpms_app_rust_LpmsRustCore_nativeFindSectionsJson(
    env: JNIEnv,
    _cls: JObject,
    text: JString,
) -> JString {
    let s = read_jstring(env, text);
    let hits = section_finder::find_sections(&s);
    let body = hits
        .iter()
        .map(|h| format!("{{\"label\":{},\"snippet\":{}}}", json_escape(&h.label), json_escape(&h.snippet)))
        .collect::<Vec<_>>()
        .join(",");
    new_jstring(env, &format!("[{}]", body))
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_lpms_app_rust_LpmsRustCore_nativeExtractKeyFactsJson(
    env: JNIEnv,
    _cls: JObject,
    text: JString,
) -> JString {
    let s = read_jstring(env, text);
    let hits = key_facts::extract_facts(&s);
    let body = hits
        .iter()
        .map(|h| {
            let cat = match h.category {
                key_facts::KeyFactCategory::Amount => "AMOUNTS",
                key_facts::KeyFactCategory::CaseNumber => "CASE_NUMBERS",
                key_facts::KeyFactCategory::Court => "COURTS",
            };
            format!(
                "{{\"category\":{},\"label\":{},\"snippet\":{}}}",
                json_escape(cat),
                json_escape(&h.label),
                json_escape(&h.snippet)
            )
        })
        .collect::<Vec<_>>()
        .join(",");
    new_jstring(env, &format!("[{}]", body))
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_lpms_app_rust_LpmsRustCore_nativeExtractTimelineJson(
    env: JNIEnv,
    _cls: JObject,
    text: JString,
) -> JString {
    let s = read_jstring(env, text);
    let hits = timeline::extract_dates(&s);
    let body = hits
        .iter()
        .map(|h| {
            format!(
                "{{\"label\":{},\"isoDate\":{},\"year\":{},\"snippet\":{}}}",
                json_escape(&h.label),
                json_escape(&h.iso_date),
                h.year,
                json_escape(&h.snippet)
            )
        })
        .collect::<Vec<_>>()
        .join(",");
    new_jstring(env, &format!("[{}]", body))
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_lpms_app_rust_LpmsRustCore_nativeEscapeVCard(
    env: JNIEnv,
    _cls: JObject,
    value: JString,
) -> JString {
    let s = read_jstring(env, value);
    new_jstring(env, &vcard::escape_vcard(&s))
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_lpms_app_rust_LpmsRustCore_nativeSplitPartiesJson(
    env: JNIEnv,
    _cls: JObject,
    parties: JString,
) -> JString {
    let s = read_jstring(env, parties);
    let (left, right) = split_parties_text(&s);
    new_jstring(
        env,
        &format!("{{\"petitioner\":{},\"respondent\":{}}}", json_escape(&left), json_escape(&right)),
    )
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_lpms_app_rust_LpmsRustCore_nativeDiaryAddDays(
    env: JNIEnv,
    _cls: JObject,
    iso_date: JString,
    delta_days: i64,
    fallback_year: i32,
) -> JString {
    let s = read_jstring(env, iso_date);
    new_jstring(env, &diary_date::add_days(&s, delta_days, fallback_year))
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_lpms_app_rust_LpmsRustCore_nativeFormatTokenLimit(
    env: JNIEnv,
    _cls: JObject,
    limit: i64,
) -> JString {
    let out = model_catalog::format_token_limit(if limit > 0 { Some(limit) } else { None }).unwrap_or_default();
    new_jstring(env, &out)
}
