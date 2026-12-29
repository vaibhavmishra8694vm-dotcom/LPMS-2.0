//! Cause list grouping/formatting and Court Slip / Adjournment / Memo of Appearance generator.

use crate::json_escape;
use std::collections::BTreeMap;

/// Group daily cause list TSV lines (`caseNumber\tcourt\tparties\tstage\tnextDate`) by court name.
/// Returns JSON suitable for PDF rendering and WhatsApp summary text.
pub fn group_cause_list_json(date_display: &str, entries_tsv: &str) -> String {
    let mut grouped: BTreeMap<String, Vec<(&str, &str, &str, &str)>> = BTreeMap::new();
    let mut total = 0usize;

    for line in entries_tsv.lines() {
        let trimmed = line.trim();
        if trimmed.is_empty() {
            continue;
        }
        let cols: Vec<&str> = line.split('\t').collect();
        if cols.len() < 4 {
            continue;
        }
        let case_no = cols[0].trim();
        let court = cols[1].trim();
        let parties = cols[2].trim();
        let stage = cols[3].trim();
        let next_date = cols.get(4).map(|s| s.trim()).unwrap_or("");
        let court_key = if court.is_empty() { "Other / Unspecified Court" } else { court };
        grouped
            .entry(court_key.to_string())
            .or_default()
            .push((case_no, parties, stage, next_date));
        total += 1;
    }

    let mut groups_json = String::from("[");
    let mut share_text = format!("CAUSE LIST — {date_display} ({total} cases)\n");
    for (gi, (court, items)) in grouped.iter().enumerate() {
        if gi > 0 {
            groups_json.push(',');
        }
        share_text.push_str(&format!("\n[{}] ({})\n", court, items.len()));
        let mut items_json = String::from("[");
        for (ii, (case_no, parties, stage, next_date)) in items.iter().enumerate() {
            if ii > 0 {
                items_json.push(',');
            }
            let num_label = if case_no.is_empty() { "Untitled" } else { case_no };
            let st_label = if stage.is_empty() { "Scheduled" } else { stage };
            share_text.push_str(&format!(
                "{}. {} — {} ({}){}\n",
                ii + 1,
                num_label,
                parties,
                st_label,
                if next_date.is_empty() { String::new() } else { format!(" -> {next_date}") }
            ));
            items_json.push_str(&format!(
                "{{\"caseNumber\":{},\"parties\":{},\"stage\":{},\"nextDate\":{}}}",
                json_escape(num_label),
                json_escape(parties),
                json_escape(st_label),
                json_escape(next_date),
            ));
        }
        items_json.push(']');
        groups_json.push_str(&format!(
            "{{\"court\":{},\"items\":{}}}",
            json_escape(court),
            items_json
        ));
    }
    groups_json.push(']');

    format!(
        "{{\"date\":{},\"totalCases\":{},\"totalCourts\":{},\"shareText\":{},\"groups\":{}}}",
        json_escape(date_display),
        total,
        grouped.len(),
        json_escape(share_text.trim()),
        groups_json
    )
}

/// Build printable bilingual Court Slip text (`appearance_memo`, `adjournment`, or `inspection_slip`).
#[allow(clippy::too_many_arguments)]
pub fn build_court_slip_text(
    slip_type: &str,
    lang: &str,
    court: &str,
    case_number: &str,
    petitioner: &str,
    respondent: &str,
    our_side: &str,
    hearing_date: &str,
    reason: &str,
    advocate_name: &str,
    bar_no: &str,
    office_address: &str,
    mobile: &str,
) -> String {
    let hi = lang.trim().eq_ignore_ascii_case("hi");
    let c_name = if court.trim().is_empty() { "Hon'ble Court" } else { court.trim() };
    let c_no = if case_number.trim().is_empty() { "____________" } else { case_number.trim() };
    let pet = if petitioner.trim().is_empty() { "____________" } else { petitioner.trim() };
    let res = if respondent.trim().is_empty() { "____________" } else { respondent.trim() };
    let side = if our_side.trim().is_empty() { "Petitioner" } else { our_side.trim() };
    let date = if hearing_date.trim().is_empty() { "____________" } else { hearing_date.trim() };
    let adv = if advocate_name.trim().is_empty() { "Advocate" } else { advocate_name.trim() };
    let rsn = if reason.trim().is_empty() {
        if hi { "अपरिहार्य व्यक्तिगत कारणों से" } else { "unavoidable personal/professional difficulty" }
    } else {
        reason.trim()
    };

    let sig_block = {
        let mut lines = vec![adv.to_string()];
        if !bar_no.trim().is_empty() {
            lines.push(if hi {
                format!("बार काउंसिल नं.: {}", bar_no.trim())
            } else {
                format!("Bar Council No.: {}", bar_no.trim())
            });
        }
        if !mobile.trim().is_empty() {
            lines.push(format!("Mob.: {}", mobile.trim()));
        }
        if !office_address.trim().is_empty() {
            lines.push(office_address.trim().to_string());
        }
        lines.join("\n")
    };

    match (slip_type.trim().to_ascii_lowercase().as_str(), hi) {
        ("adjournment", true) => format!(
            "समक्ष माननीय न्यायालय: {c_name}\n\nप्रकरण संख्या: {c_no}\n{pet}  बनाम  {res}\n\nविषय: स्थगन प्रार्थना-पत्र (Adjournment Application)\n\nमहोदय/महोदया,\nउपरोक्त प्रकरण आज दिनांक {date} को सुनवाई हेतु नियत है। {rsn}, आज पक्षकार/अधिवक्ता की ओर से बहस/कार्यवाही में उपस्थित होना संभव नहीं है।\n\nयह प्रार्थना-पत्र सद्भावनापूर्वक दिया जा रहा है, न कि कार्यवाही को विलंबित करने के उद्देश्य से।\n\nप्रार्थना:\nअतः माननीय न्यायालय से विनम्र प्रार्थना है कि न्यायहित में आज की कार्यवाही स्थगित कर अगली निकटतम तिथि नियत करने की कृपा करें।\n\nदिनांक: {date}\n\nसादर,\n{sig_block}\n(पक्ष: {side})"
        ),
        ("adjournment", false) => format!(
            "BEFORE THE HON'BLE COURT: {c_name}\n\nCase No.: {c_no}\n{pet}  Versus  {res}\n\nAPPLICATION FOR ADJOURNMENT\n\nMost Respectfully Showeth:\n1. That the above-noted matter is fixed today ({date}) before this Hon'ble Court.\n2. That due to {rsn}, the undersigned counsel / party is unable to proceed with the hearing today.\n3. That the present request is bona fide and in the interest of justice.\n\nPRAYER:\nIt is therefore prayed that this Hon'ble Court may kindly adjourn the matter for today and fix a short convenient date.\n\nDate: {date}\n\nSubmitted by,\n{sig_block}\n(Counsel for {side})"
        ),
        ("inspection_slip", true) => format!(
            "समक्ष माननीय न्यायालय: {c_name}\n\nपत्रावली निरीक्षण प्रार्थना-पत्र (File Inspection Slip)\n\nप्रकरण संख्या: {c_no}\n{pet}  बनाम  {res}\nनियत तिथि: {date}\n\nमहोदय,\nप्रार्थना है कि उपरोक्त प्रकरण की पत्रावली का निरीक्षण करने की अनुमति प्रदान की जाए ताकि अगली सुनवाई हेतु आवश्यक तैयारी की जा सके।\nकारण: {rsn}\n\nदिनांक: {date}\n\nप्रार्थी अधिवक्ता:\n{sig_block}\n(पक्ष: {side})"
        ),
        ("inspection_slip", false) => format!(
            "BEFORE THE HON'BLE COURT: {c_name}\n\nFILE INSPECTION APPLICATION\n\nCase No.: {c_no}\n{pet}  Versus  {res}\nNext Date: {date}\n\nSir/Madam,\nIt is respectfully prayed that permission may kindly be granted to inspect the judicial record of the above-captioned case.\nPurpose: {rsn}\n\nDate: {date}\n\nAdvocate:\n{sig_block}\n(Counsel for {side})"
        ),
        (_, true) => format!(
            "समक्ष माननीय न्यायालय: {c_name}\n\nउपस्थिति ज्ञापन (Memo of Appearance)\n\nप्रकरण संख्या: {c_no}\n{pet}  बनाम  {res}\nतिथि: {date}\n\nमहोदय,\nकृपया सूचित हों कि मैं, अधोहस्ताक्षरी अधिवक्ता, इस माननीय न्यायालय में {side} की ओर से उपस्थित होने के लिए अधिकृत हूँ। औपचारिक वकालतनामा दाखिल किया जा चुका है / शीघ्र दाखिल किया जाएगा।\n\nदिनांक: {date}\n\nहस्ताक्षर अधिवक्ता:\n{sig_block}"
        ),
        (_, false) => format!(
            "BEFORE THE HON'BLE COURT: {c_name}\n\nMEMO OF APPEARANCE\n\nCase No.: {c_no}\n{pet}  Versus  {res}\nDate: {date}\n\nSir/Madam,\nPlease take notice that the undersigned Advocate is appearing on behalf of the {side} in the above-captioned matter listed on {date}. The formal Vakalatnama has been filed / shall be filed on record shortly.\n\nDate: {date}\n\nFiled by:\n{sig_block}"
        ),
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn groups_cause_list_by_court() {
        let tsv = "CS 1/26\tCourt B\tRam vs Shyam\tEvidence\t\nCR 2/26\tCourt A\tState vs X\tBail\t2026-12-31\n";
        let j = group_cause_list_json("29 Dec 2026", tsv);
        assert!(j.contains("\"totalCases\":2"));
        assert!(j.contains("\"totalCourts\":2"));
        assert!(j.contains("CAUSE LIST"));
    }

    #[test]
    fn builds_hindi_adjournment_slip() {
        let s = build_court_slip_text(
            "adjournment", "hi", "जिला न्यायालय", "CS 42/25", "राम", "श्याम",
            "Petitioner", "29/12/2026", "", "Adv. Mishra", "UP1234", "Lucknow", "9876543210",
        );
        assert!(s.contains("स्थगन प्रार्थना-पत्र"));
        assert!(s.contains("Adv. Mishra"));
    }
}
