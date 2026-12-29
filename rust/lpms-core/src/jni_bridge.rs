//! Zero-dependency raw C-ABI JNI bridge for `com.lpms.app.rust.LpmsRustCore`.
//! Uses UTF-16 JNI functions (`NewString`, `GetStringLength`, `GetStringChars`, `ReleaseStringChars`)
//! verified against OpenJDK 21 `jni.h` so emojis (⚖️, 🏠, 🚔) and Devanagari pass losslessly.

use std::ffi::c_void;
use std::slice;

use crate::{
    advocate_card, backup_codec, bnss_procedures, bsa_evidence, case_analytics, case_filter,
    case_summary, clash_detector, cnr_parser, conflict_check, constitution, court_fee,
    court_slips, cpc_orders, csv_export, diary_calendar, diary_date, document_parser,
    draft_templates, draft_utils, emoji_matcher, encrypted_backup, exhibit_index,
    family_property_acts, fee_analytics, gemini_codec, json_escape, key_facts,
    landmark_judgments, law_converter, legal_glossary, legal_query, limitation,
    limitation_schedule, markdown_formatter, model_catalog, normalize_digits, offence_matrix,
    pdf_writer, phone_vcard, qr_engine, sanitizer, search, search_ranker, section_finder,
    split_parties_text, summarizer, text_quality, timeline, vcard, whatsapp_templates,
    zip_archive, VERSION,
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
const SLOT_NEW_BYTE_ARRAY: usize = 176;
const SLOT_GET_BYTE_ARRAY_ELEMENTS: usize = 184;
const SLOT_RELEASE_BYTE_ARRAY_ELEMENTS: usize = 192;
const SLOT_SET_BYTE_ARRAY_REGION: usize = 208;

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

unsafe fn new_jbytes(env: JNIEnv, data: &[u8]) -> JByteArray {
    if env.is_null() {
        return std::ptr::null_mut();
    }
    let table = *env;
    let new_arr: extern "system" fn(JNIEnv, JSize) -> JByteArray =
        std::mem::transmute(*table.add(SLOT_NEW_BYTE_ARRAY));
    let set_region: extern "system" fn(JNIEnv, JByteArray, JSize, JSize, *const i8) =
        std::mem::transmute(*table.add(SLOT_SET_BYTE_ARRAY_REGION));
    let arr = new_arr(env, data.len() as JSize);
    if !arr.is_null() && !data.is_empty() {
        set_region(env, arr, 0, data.len() as JSize, data.as_ptr() as *const i8);
    }
    arr
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_lpms_app_rust_LpmsRustCore_nativeLimitationPresetsJson(
    env: JNIEnv,
    _cls: JObject,
) -> JString {
    let body = limitation::PRESETS
        .iter()
        .map(|p| {
            format!(
                "{{\"id\":{},\"title\":{},\"statute\":{},\"notes\":{}}}",
                json_escape(p.id),
                json_escape(p.title),
                json_escape(p.statute),
                json_escape(p.notes)
            )
        })
        .collect::<Vec<_>>()
        .join(",");
    new_jstring(env, &format!("[{}]", body))
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_lpms_app_rust_LpmsRustCore_nativeCalculateLimitationJson(
    env: JNIEnv,
    _cls: JObject,
    preset_id: JString,
    start_iso: JString,
    today_iso: JString,
    excluded_days: i64,
    fallback_year: i32,
) -> JString {
    let pid = read_jstring(env, preset_id);
    let start = read_jstring(env, start_iso);
    let today = read_jstring(env, today_iso);
    match limitation::calculate(&pid, &start, &today, excluded_days, fallback_year) {
        Some(r) => {
            let json = format!(
                "{{\"presetId\":{},\"title\":{},\"statute\":{},\"deadlineIso\":{},\"deadlineDisplay\":{},\"daysRemaining\":{},\"isOverdue\":{},\"excludedDays\":{},\"notes\":{}}}",
                json_escape(&r.preset_id),
                json_escape(&r.title),
                json_escape(&r.statute),
                json_escape(&r.deadline_iso),
                json_escape(&r.deadline_display),
                r.days_remaining,
                r.is_overdue,
                r.excluded_days,
                json_escape(&r.notes)
            );
            new_jstring(env, &json)
        }
        None => new_jstring(env, "{}"),
    }
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_lpms_app_rust_LpmsRustCore_nativeSearchLawMappingsJson(
    env: JNIEnv,
    _cls: JObject,
    query: JString,
    family_filter: JString,
) -> JString {
    let q = read_jstring(env, query);
    let fam = read_jstring(env, family_filter);
    let body = law_converter::search(&q, &fam)
        .iter()
        .map(|m| {
            format!(
                "{{\"family\":{},\"oldCode\":{},\"oldSection\":{},\"newCode\":{},\"newSection\":{},\"titleEn\":{},\"titleHi\":{},\"note\":{}}}",
                json_escape(m.family),
                json_escape(m.old_code),
                json_escape(m.old_section),
                json_escape(m.new_code),
                json_escape(m.new_section),
                json_escape(m.title_en),
                json_escape(m.title_hi),
                json_escape(m.category_note)
            )
        })
        .collect::<Vec<_>>()
        .join(",");
    new_jstring(env, &format!("[{}]", body))
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_lpms_app_rust_LpmsRustCore_nativeParseCourtOrderJson(
    env: JNIEnv,
    _cls: JObject,
    raw_text: JString,
) -> JString {
    let s = read_jstring(env, raw_text);
    let p = cnr_parser::parse_order_text(&s);
    let json = format!(
        "{{\"cnr\":{},\"caseNumber\":{},\"court\":{},\"petitioner\":{},\"respondent\":{},\"nextHearingIso\":{},\"stage\":{}}}",
        json_escape(&p.cnr),
        json_escape(&p.case_number),
        json_escape(&p.court),
        json_escape(&p.petitioner),
        json_escape(&p.respondent),
        json_escape(&p.next_hearing_iso),
        json_escape(&p.stage)
    );
    new_jstring(env, &json)
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_lpms_app_rust_LpmsRustCore_nativeCheckConflictsJson(
    env: JNIEnv,
    _cls: JObject,
    query_name: JString,
    query_phone: JString,
    candidates_tsv: JString,
) -> JString {
    let qn = read_jstring(env, query_name);
    let qp = read_jstring(env, query_phone);
    let tsv = read_jstring(env, candidates_tsv);
    // Format per line: entityType\tid\tdisplayName\tphone\tcontextLabel
    let mut rows: Vec<(&str, i64, &str, &str, &str)> = Vec::new();
    for line in tsv.lines() {
        let mut parts = line.split('\t');
        let Some(et) = parts.next() else { continue };
        let Some(id_s) = parts.next() else { continue };
        let Ok(id) = id_s.parse::<i64>() else { continue };
        let name = parts.next().unwrap_or("");
        let phone = parts.next().unwrap_or("");
        let ctx = parts.next().unwrap_or("");
        rows.push((et, id, name, phone, ctx));
    }
    let candidates: Vec<conflict_check::ConflictCandidate<'_>> = rows
        .iter()
        .map(|&(et, id, name, phone, ctx)| conflict_check::ConflictCandidate {
            entity_type: et,
            id,
            display_name: name,
            phone,
            context_label: ctx,
        })
        .collect();
    let hits = conflict_check::check_conflicts(&qn, &qp, &candidates);
    let body = hits
        .iter()
        .map(|h| {
            format!(
                "{{\"entityType\":{},\"id\":{},\"displayName\":{},\"contextLabel\":{},\"severity\":{},\"reason\":{},\"score\":{:.3}}}",
                json_escape(&h.entity_type),
                h.id,
                json_escape(&h.display_name),
                json_escape(&h.context_label),
                json_escape(&h.severity),
                json_escape(&h.reason),
                h.score
            )
        })
        .collect::<Vec<_>>()
        .join(",");
    new_jstring(env, &format!("[{}]", body))
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_lpms_app_rust_LpmsRustCore_nativeBuildWhatsAppMessage(
    env: JNIEnv,
    _cls: JObject,
    template_id: JString,
    lang: JString,
    client_name: JString,
    case_number: JString,
    court: JString,
    hearing_date: JString,
    stage: JString,
    amount_due: JString,
    advocate_name: JString,
) -> JString {
    let msg = whatsapp_templates::build_message(
        &read_jstring(env, template_id),
        &read_jstring(env, lang),
        &read_jstring(env, client_name),
        &read_jstring(env, case_number),
        &read_jstring(env, court),
        &read_jstring(env, hearing_date),
        &read_jstring(env, stage),
        &read_jstring(env, amount_due),
        &read_jstring(env, advocate_name),
    );
    new_jstring(env, &msg)
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_lpms_app_rust_LpmsRustCore_nativeEncryptBackup(
    env: JNIEnv,
    _cls: JObject,
    plaintext: JByteArray,
    passphrase: JString,
    salt: JByteArray,
    nonce: JByteArray,
) -> JByteArray {
    let data = read_jbytes(env, plaintext);
    let pass = read_jstring(env, passphrase);
    let salt_v = read_jbytes(env, salt);
    let nonce_v = read_jbytes(env, nonce);
    if salt_v.len() != encrypted_backup::SALT_LEN || nonce_v.len() != encrypted_backup::NONCE_LEN {
        return std::ptr::null_mut();
    }
    let mut salt_arr = [0u8; encrypted_backup::SALT_LEN];
    salt_arr.copy_from_slice(&salt_v);
    let mut nonce_arr = [0u8; encrypted_backup::NONCE_LEN];
    nonce_arr.copy_from_slice(&nonce_v);
    let encrypted = encrypted_backup::encrypt(&data, &pass, &salt_arr, &nonce_arr);
    new_jbytes(env, &encrypted)
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_lpms_app_rust_LpmsRustCore_nativeDecryptBackup(
    env: JNIEnv,
    _cls: JObject,
    blob: JByteArray,
    passphrase: JString,
) -> JByteArray {
    let data = read_jbytes(env, blob);
    let pass = read_jstring(env, passphrase);
    match encrypted_backup::decrypt(&data, &pass) {
        Ok(plain) => new_jbytes(env, &plain),
        Err(_) => std::ptr::null_mut(),
    }
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_lpms_app_rust_LpmsRustCore_nativeIsEncryptedBackup(
    env: JNIEnv,
    _cls: JObject,
    blob: JByteArray,
) -> JBoolean {
    let data = read_jbytes(env, blob);
    if encrypted_backup::is_encrypted_backup(&data) { 1 } else { 0 }
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_lpms_app_rust_LpmsRustCore_nativeCourtFeeStatesJson(
    env: JNIEnv,
    _cls: JObject,
) -> JString {
    new_jstring(env, &court_fee::state_options_json())
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_lpms_app_rust_LpmsRustCore_nativeCalculateCourtFeeJson(
    env: JNIEnv,
    _cls: JObject,
    state_code: JString,
    suit_value: f64,
) -> JString {
    let code = read_jstring(env, state_code);
    new_jstring(env, &court_fee::calculate_court_fee_json(&code, suit_value))
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_lpms_app_rust_LpmsRustCore_nativeCalculateInterestJson(
    env: JNIEnv,
    _cls: JObject,
    principal: f64,
    annual_rate_pct: f64,
    start_iso: JString,
    end_iso: JString,
    compound: JBoolean,
) -> JString {
    let s = read_jstring(env, start_iso);
    let e = read_jstring(env, end_iso);
    new_jstring(
        env,
        &court_fee::calculate_interest_json(principal, annual_rate_pct, &s, &e, compound != 0),
    )
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_lpms_app_rust_LpmsRustCore_nativeCalculateArrearsJson(
    env: JNIEnv,
    _cls: JObject,
    monthly_amount: f64,
    months: i64,
    paid: f64,
) -> JString {
    new_jstring(env, &court_fee::calculate_arrears_json(monthly_amount, months, paid))
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_lpms_app_rust_LpmsRustCore_nativeDetectClashesJson(
    env: JNIEnv,
    _cls: JObject,
    hearings_tsv: JString,
) -> JString {
    let tsv = read_jstring(env, hearings_tsv);
    new_jstring(env, &clash_detector::detect_clashes_json(&tsv))
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_lpms_app_rust_LpmsRustCore_nativeSearchGlossaryJson(
    env: JNIEnv,
    _cls: JObject,
    query: JString,
    category_filter: JString,
) -> JString {
    let q = read_jstring(env, query);
    let cat = read_jstring(env, category_filter);
    new_jstring(env, &legal_glossary::search_glossary_json(&q, &cat))
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_lpms_app_rust_LpmsRustCore_nativeDraftSnippetsJson(
    env: JNIEnv,
    _cls: JObject,
) -> JString {
    new_jstring(env, &legal_glossary::draft_snippets_json())
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_lpms_app_rust_LpmsRustCore_nativeGroupCauseListJson(
    env: JNIEnv,
    _cls: JObject,
    date_display: JString,
    entries_tsv: JString,
) -> JString {
    let d = read_jstring(env, date_display);
    let tsv = read_jstring(env, entries_tsv);
    new_jstring(env, &court_slips::group_cause_list_json(&d, &tsv))
}

#[no_mangle]
#[allow(clippy::too_many_arguments)]
pub unsafe extern "system" fn Java_com_lpms_app_rust_LpmsRustCore_nativeBuildCourtSlipText(
    env: JNIEnv,
    _cls: JObject,
    slip_type: JString,
    lang: JString,
    court: JString,
    case_number: JString,
    petitioner: JString,
    respondent: JString,
    our_side: JString,
    hearing_date: JString,
    reason: JString,
    advocate_name: JString,
    bar_no: JString,
    office_address: JString,
    mobile: JString,
) -> JString {
    let out = court_slips::build_court_slip_text(
        &read_jstring(env, slip_type),
        &read_jstring(env, lang),
        &read_jstring(env, court),
        &read_jstring(env, case_number),
        &read_jstring(env, petitioner),
        &read_jstring(env, respondent),
        &read_jstring(env, our_side),
        &read_jstring(env, hearing_date),
        &read_jstring(env, reason),
        &read_jstring(env, advocate_name),
        &read_jstring(env, bar_no),
        &read_jstring(env, office_address),
        &read_jstring(env, mobile),
    );
    new_jstring(env, &out)
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_lpms_app_rust_LpmsRustCore_nativeAnalyzeFeesJson(
    env: JNIEnv,
    _cls: JObject,
    entries_tsv: JString,
) -> JString {
    let tsv = read_jstring(env, entries_tsv);
    new_jstring(env, &fee_analytics::analyze_fees_json(&tsv))
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_lpms_app_rust_LpmsRustCore_nativeSuggestNextExhibit(
    env: JNIEnv,
    _cls: JObject,
    existing_marks: JString,
    kind: JString,
) -> JString {
    let em = read_jstring(env, existing_marks);
    let k = read_jstring(env, kind);
    new_jstring(env, &exhibit_index::suggest_next_exhibit(&em, &k))
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_lpms_app_rust_LpmsRustCore_nativeBuildWhatsAppNumber(
    env: JNIEnv,
    _cls: JObject,
    phone: JString,
    country_code: JString,
) -> JString {
    let p = read_jstring(env, phone);
    let cc = read_jstring(env, country_code);
    new_jstring(env, &phone_vcard::build_whatsapp_number(&p, &cc))
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_lpms_app_rust_LpmsRustCore_nativeFormatPhoneWithCode(
    env: JNIEnv,
    _cls: JObject,
    country_code: JString,
    phone: JString,
) -> JString {
    let cc = read_jstring(env, country_code);
    let p = read_jstring(env, phone);
    new_jstring(env, &phone_vcard::format_phone_with_code(&cc, &p))
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_lpms_app_rust_LpmsRustCore_nativeTruncateUtf8Bytes(
    env: JNIEnv,
    _cls: JObject,
    input: JString,
    max_bytes: i32,
) -> JString {
    let s = read_jstring(env, input);
    new_jstring(env, &phone_vcard::truncate_utf8_bytes(&s, max_bytes.max(0) as usize))
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_lpms_app_rust_LpmsRustCore_nativeComputeNextParagraphNumber(
    env: JNIEnv,
    _cls: JObject,
    body: JString,
) -> i32 {
    let s = read_jstring(env, body);
    draft_utils::compute_next_paragraph_number(&s)
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_lpms_app_rust_LpmsRustCore_nativeBuildSafePdfFileName(
    env: JNIEnv,
    _cls: JObject,
    case_number: JString,
    case_id: i64,
) -> JString {
    let cn = read_jstring(env, case_number);
    new_jstring(env, &draft_utils::build_safe_pdf_file_name(&cn, case_id))
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_lpms_app_rust_LpmsRustCore_nativeDaysBetweenIso(
    env: JNIEnv,
    _cls: JObject,
    start_iso: JString,
    end_iso: JString,
) -> i64 {
    let s = read_jstring(env, start_iso);
    let e = read_jstring(env, end_iso);
    draft_utils::days_between_iso(&s, &e)
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_lpms_app_rust_LpmsRustCore_nativeFormatTableDate(
    env: JNIEnv,
    _cls: JObject,
    iso_date: JString,
) -> JString {
    let s = read_jstring(env, iso_date);
    new_jstring(env, &draft_utils::format_table_date(&s))
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_lpms_app_rust_LpmsRustCore_nativeIsSafeZipEntryName(
    env: JNIEnv,
    _cls: JObject,
    name: JString,
) -> JBoolean {
    let s = read_jstring(env, name);
    if zip_archive::is_safe_entry_name(&s) { 1 } else { 0 }
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_lpms_app_rust_LpmsRustCore_nativeCrc32(
    env: JNIEnv,
    _cls: JObject,
    data: JByteArray,
) -> i64 {
    let bytes = read_jbytes(env, data);
    zip_archive::crc32(&bytes) as i64
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_lpms_app_rust_LpmsRustCore_nativeBuildCaseReportPdf(
    env: JNIEnv,
    _cls: JObject,
    title: JString,
    subtitle: JString,
    body_text: JString,
    footer: JString,
) -> JByteArray {
    let pdf = pdf_writer::build_case_report_pdf(
        &read_jstring(env, title),
        &read_jstring(env, subtitle),
        &read_jstring(env, body_text),
        &read_jstring(env, footer),
    );
    new_jbytes(env, &pdf)
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_lpms_app_rust_LpmsRustCore_nativeEncodeQrSvg(
    env: JNIEnv,
    _cls: JObject,
    payload: JString,
) -> JString {
    let s = read_jstring(env, payload);
    new_jstring(env, &qr_engine::encode_qr_svg(&s).unwrap_or_default())
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_lpms_app_rust_LpmsRustCore_nativeBuildGeminiRequestJson(
    env: JNIEnv,
    _cls: JObject,
    system_instruction: JString,
    user_prompt: JString,
    max_output_tokens: i32,
    temperature: f32,
) -> JString {
    let req = gemini_codec::build_generate_request_json(
        &read_jstring(env, system_instruction),
        &read_jstring(env, user_prompt),
        max_output_tokens,
        temperature,
    );
    new_jstring(env, &req)
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_lpms_app_rust_LpmsRustCore_nativeClassifyGeminiErrorJson(
    env: JNIEnv,
    _cls: JObject,
    status_code: i32,
    body: JString,
) -> JString {
    let b = read_jstring(env, body);
    new_jstring(env, &gemini_codec::classify_http_error_json(status_code, &b))
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_lpms_app_rust_LpmsRustCore_nativeValidateBackupJson(
    env: JNIEnv,
    _cls: JObject,
    json: JString,
) -> JString {
    let s = read_jstring(env, json);
    new_jstring(env, &backup_codec::validate_backup_json(&s))
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_lpms_app_rust_LpmsRustCore_nativeSummarizeTextJson(
    env: JNIEnv,
    _cls: JObject,
    text: JString,
    max_sentences: i32,
) -> JString {
    let s = read_jstring(env, text);
    new_jstring(env, &summarizer::summarize_json(&s, max_sentences.max(1) as usize))
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_lpms_app_rust_LpmsRustCore_nativeListDraftTemplatesJson(
    env: JNIEnv,
    _cls: JObject,
) -> JString {
    new_jstring(env, &draft_templates::list_templates_json())
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_lpms_app_rust_LpmsRustCore_nativeGetDraftTemplateSkeleton(
    env: JNIEnv,
    _cls: JObject,
    template_type: JString,
) -> JString {
    let t = read_jstring(env, template_type);
    new_jstring(env, draft_templates::get_template_skeleton(&t))
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_lpms_app_rust_LpmsRustCore_nativeBuildNotebookTitle(
    env: JNIEnv,
    _cls: JObject,
    case_number: JString,
    parties: JString,
) -> JString {
    let out = case_summary::build_notebook_title(&read_jstring(env, case_number), &read_jstring(env, parties));
    new_jstring(env, &out)
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_lpms_app_rust_LpmsRustCore_nativeBuildDocumentSourceTitle(
    env: JNIEnv,
    _cls: JObject,
    title: JString,
    doc_type: JString,
) -> JString {
    let out = case_summary::build_document_source_title(&read_jstring(env, title), &read_jstring(env, doc_type));
    new_jstring(env, &out)
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_lpms_app_rust_LpmsRustCore_nativeBuildPinnedNoteSourceTitle(
    env: JNIEnv,
    _cls: JObject,
    note_text: JString,
) -> JString {
    let out = case_summary::build_pinned_note_source_title(&read_jstring(env, note_text));
    new_jstring(env, &out)
}

#[no_mangle]
#[allow(clippy::too_many_arguments)]
pub unsafe extern "system" fn Java_com_lpms_app_rust_LpmsRustCore_nativeBuildCaseSummaryText(
    env: JNIEnv,
    _cls: JObject,
    case_number: JString,
    court: JString,
    case_type: JString,
    parties: JString,
    our_side: JString,
    client_name: JString,
    filing_date: JString,
    stage: JString,
    status: JString,
    disposal_date: JString,
    notes: JString,
    hearings_tsv: JString,
) -> JString {
    let out = case_summary::build_case_summary_text(
        &read_jstring(env, case_number),
        &read_jstring(env, court),
        &read_jstring(env, case_type),
        &read_jstring(env, parties),
        &read_jstring(env, our_side),
        &read_jstring(env, client_name),
        &read_jstring(env, filing_date),
        &read_jstring(env, stage),
        &read_jstring(env, status),
        &read_jstring(env, disposal_date),
        &read_jstring(env, notes),
        &read_jstring(env, hearings_tsv),
    );
    new_jstring(env, &out)
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_lpms_app_rust_LpmsRustCore_nativeSearchOffencesJson(
    env: JNIEnv,
    _cls: JObject,
    query: JString,
    filter: JString,
) -> JString {
    new_jstring(
        env,
        &offence_matrix::search_offences_json(&read_jstring(env, query), &read_jstring(env, filter)),
    )
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_lpms_app_rust_LpmsRustCore_nativeSearchCpcOrdersJson(
    env: JNIEnv,
    _cls: JObject,
    query: JString,
) -> JString {
    new_jstring(env, &cpc_orders::search_cpc_orders_json(&read_jstring(env, query)))
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_lpms_app_rust_LpmsRustCore_nativeSearchConstitutionJson(
    env: JNIEnv,
    _cls: JObject,
    query: JString,
) -> JString {
    new_jstring(env, &constitution::search_constitution_json(&read_jstring(env, query)))
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_lpms_app_rust_LpmsRustCore_nativeSearchLimitationScheduleJson(
    env: JNIEnv,
    _cls: JObject,
    query: JString,
    category: JString,
) -> JString {
    new_jstring(
        env,
        &limitation_schedule::search_schedule_json(&read_jstring(env, query), &read_jstring(env, category)),
    )
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_lpms_app_rust_LpmsRustCore_nativeAnalyzePortfolioJson(
    env: JNIEnv,
    _cls: JObject,
    cases_tsv: JString,
    today_iso: JString,
) -> JString {
    new_jstring(
        env,
        &case_analytics::analyze_portfolio_json(&read_jstring(env, cases_tsv), &read_jstring(env, today_iso)),
    )
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_lpms_app_rust_LpmsRustCore_nativeParseCaseNumberJson(
    env: JNIEnv,
    _cls: JObject,
    raw: JString,
) -> JString {
    new_jstring(env, &document_parser::parse_case_number_json(&read_jstring(env, raw)))
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_lpms_app_rust_LpmsRustCore_nativeExpandCourtAbbrJson(
    env: JNIEnv,
    _cls: JObject,
    input: JString,
) -> JString {
    new_jstring(env, &document_parser::expand_court_abbr_json(&read_jstring(env, input)))
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_lpms_app_rust_LpmsRustCore_nativeBuildHighlightedSnippetJson(
    env: JNIEnv,
    _cls: JObject,
    text: JString,
    query: JString,
    window_chars: i32,
) -> JString {
    new_jstring(
        env,
        &search_ranker::build_highlighted_snippet_json(
            &read_jstring(env, text),
            &read_jstring(env, query),
            window_chars.max(60) as usize,
        ),
    )
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_lpms_app_rust_LpmsRustCore_nativeRankCandidatesJson(
    env: JNIEnv,
    _cls: JObject,
    query: JString,
    candidates_tsv: JString,
    limit: i32,
) -> JString {
    new_jstring(
        env,
        &search_ranker::rank_candidates_json(
            &read_jstring(env, query),
            &read_jstring(env, candidates_tsv),
            limit.max(1) as usize,
        ),
    )
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_lpms_app_rust_LpmsRustCore_nativeTsvToSafeCsv(
    env: JNIEnv,
    _cls: JObject,
    tsv: JString,
) -> JString {
    new_jstring(env, &csv_export::tsv_to_safe_csv(&read_jstring(env, tsv)))
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_lpms_app_rust_LpmsRustCore_nativeCountWorkingDaysJson(
    env: JNIEnv,
    _cls: JObject,
    start_iso: JString,
    end_iso: JString,
    holidays_csv: JString,
) -> JString {
    new_jstring(
        env,
        &diary_calendar::count_working_days_json(
            &read_jstring(env, start_iso),
            &read_jstring(env, end_iso),
            &read_jstring(env, holidays_csv),
        ),
    )
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_lpms_app_rust_LpmsRustCore_nativeAddWorkingDaysIso(
    env: JNIEnv,
    _cls: JObject,
    start_iso: JString,
    working_days: i64,
    holidays_csv: JString,
) -> JString {
    new_jstring(
        env,
        &diary_calendar::add_working_days_iso(
            &read_jstring(env, start_iso),
            working_days,
            &read_jstring(env, holidays_csv),
        ),
    )
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_lpms_app_rust_LpmsRustCore_nativeMonthGridJson(
    env: JNIEnv,
    _cls: JObject,
    year: i32,
    month_zero_based: i32,
) -> JString {
    new_jstring(env, &diary_calendar::month_grid_json(year, month_zero_based.max(0) as u32))
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_lpms_app_rust_LpmsRustCore_nativeMarkdownToWhatsApp(
    env: JNIEnv,
    _cls: JObject,
    markdown: JString,
) -> JString {
    new_jstring(env, &markdown_formatter::to_whatsapp_text(&read_jstring(env, markdown)))
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_lpms_app_rust_LpmsRustCore_nativeMarkdownToSafeHtml(
    env: JNIEnv,
    _cls: JObject,
    markdown: JString,
) -> JString {
    new_jstring(env, &markdown_formatter::to_safe_html(&read_jstring(env, markdown)))
}

#[no_mangle]
#[allow(clippy::too_many_arguments)]
pub unsafe extern "system" fn Java_com_lpms_app_rust_LpmsRustCore_nativeBuildAdvocateVCard(
    env: JNIEnv,
    _cls: JObject,
    full_name: JString,
    designation: JString,
    mobile: JString,
    alt_mobile: JString,
    email: JString,
    website: JString,
    office_address: JString,
    bar_no: JString,
    max_bytes: i32,
) -> JString {
    new_jstring(
        env,
        &advocate_card::build_advocate_vcard(
            &read_jstring(env, full_name),
            &read_jstring(env, designation),
            &read_jstring(env, mobile),
            &read_jstring(env, alt_mobile),
            &read_jstring(env, email),
            &read_jstring(env, website),
            &read_jstring(env, office_address),
            &read_jstring(env, bar_no),
            max_bytes.max(0) as usize,
        ),
    )
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_lpms_app_rust_LpmsRustCore_nativeFilterAndSortCasesJson(
    env: JNIEnv,
    _cls: JObject,
    cases_tsv: JString,
    query: JString,
    status_filter: JString,
    type_filter: JString,
    sort_by: JString,
) -> JString {
    new_jstring(
        env,
        &case_filter::filter_and_sort_cases_json(
            &read_jstring(env, cases_tsv),
            &read_jstring(env, query),
            &read_jstring(env, status_filter),
            &read_jstring(env, type_filter),
            &read_jstring(env, sort_by),
        ),
    )
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_lpms_app_rust_LpmsRustCore_nativeSearchBnssProceduresJson(
    env: JNIEnv,
    _cls: JObject,
    query: JString,
) -> JString {
    new_jstring(env, &bnss_procedures::search_procedures_json(&read_jstring(env, query)))
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_lpms_app_rust_LpmsRustCore_nativeSearchBsaEvidenceJson(
    env: JNIEnv,
    _cls: JObject,
    query: JString,
) -> JString {
    new_jstring(env, &bsa_evidence::search_evidence_json(&read_jstring(env, query)))
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_lpms_app_rust_LpmsRustCore_nativeGetS63Checklist(
    env: JNIEnv,
    _cls: JObject,
) -> JString {
    new_jstring(env, bsa_evidence::S63_CHECKLIST)
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_lpms_app_rust_LpmsRustCore_nativeSearchLandmarksJson(
    env: JNIEnv,
    _cls: JObject,
    query: JString,
    topic_filter: JString,
) -> JString {
    new_jstring(
        env,
        &landmark_judgments::search_landmarks_json(&read_jstring(env, query), &read_jstring(env, topic_filter)),
    )
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_lpms_app_rust_LpmsRustCore_nativeSearchFamilyPropertyActsJson(
    env: JNIEnv,
    _cls: JObject,
    query: JString,
) -> JString {
    new_jstring(env, &family_property_acts::search_acts_json(&read_jstring(env, query)))
}
