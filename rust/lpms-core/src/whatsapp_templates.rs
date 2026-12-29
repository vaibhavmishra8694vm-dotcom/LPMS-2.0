//! Pre-filled Hindi & English WhatsApp client update message templates.

pub fn build_message(
    template_id: &str,
    lang: &str, // "en" | "hi"
    client_name: &str,
    case_number: &str,
    court: &str,
    hearing_date: &str,
    stage: &str,
    amount_due: &str,
    advocate_name: &str,
) -> String {
    let hi = lang.eq_ignore_ascii_case("hi");
    let client = if client_name.trim().is_empty() {
        if hi { "महोदय/महोदया" } else { "Sir/Madam" }
    } else {
        client_name.trim()
    };
    let case_no = if case_number.trim().is_empty() {
        if hi { "आपका प्रकरण" } else { "your matter" }
    } else {
        case_number.trim()
    };
    let court_txt = court.trim();
    let date_txt = hearing_date.trim();
    let stage_txt = stage.trim();
    let adv_txt = advocate_name.trim();

    let sign_off = if adv_txt.is_empty() {
        String::new()
    } else if hi {
        format!("\n\nसादर,\n{}", adv_txt)
    } else {
        format!("\n\nRegards,\n{}", adv_txt)
    };

    match template_id {
        "hearing_reminder" => {
            if hi {
                format!(
                    "नमस्ते {},\n\nआपको सूचित किया जाता है कि प्रकरण {} की अगली सुनवाई {}{}{} निर्धारित है। कृपया समय से न्यायालय में उपस्थित रहें या संपर्क करें।{}",
                    client,
                    case_no,
                    if date_txt.is_empty() { "शीघ्र" } else { date_txt },
                    if court_txt.is_empty() { String::new() } else { format!(" को {}", court_txt) },
                    if stage_txt.is_empty() { String::new() } else { format!(" (चरण: {})", stage_txt) },
                    sign_off
                )
            } else {
                format!(
                    "Hello {},\n\nThis is a reminder that Case {} is listed for hearing on {}{}{}. Please stay in touch for any documents or presence required.{}",
                    client,
                    case_no,
                    if date_txt.is_empty() { "the upcoming date" } else { date_txt },
                    if court_txt.is_empty() { String::new() } else { format!(" before {}", court_txt) },
                    if stage_txt.is_empty() { String::new() } else { format!(" (Stage: {})", stage_txt) },
                    sign_off
                )
            }
        }
        "stage_update" => {
            if hi {
                format!(
                    "नमस्ते {},\n\nप्रकरण {}{} में आज की कार्यवाही पूरी हुई। वर्तमान स्थिति: {}{}। किसी भी प्रश्न हेतु कृपया संपर्क करें।{}",
                    client,
                    case_no,
                    if court_txt.is_empty() { String::new() } else { format!(" ({})", court_txt) },
                    if stage_txt.is_empty() { "अग्रिम तिथि नियत" } else { stage_txt },
                    if date_txt.is_empty() { String::new() } else { format!("। अगली तारीख: {}", date_txt) },
                    sign_off
                )
            } else {
                format!(
                    "Hello {},\n\nUpdate for Case {}{}: Current stage is {}{}. Please feel free to call if you need clarification.{}",
                    client,
                    case_no,
                    if court_txt.is_empty() { String::new() } else { format!(" ({})", court_txt) },
                    if stage_txt.is_empty() { "adjourned" } else { stage_txt },
                    if date_txt.is_empty() { String::new() } else { format!(". Next hearing date: {}", date_txt) },
                    sign_off
                )
            }
        }
        "fee_reminder" => {
            let amt = if amount_due.trim().is_empty() {
                if hi { "बकाया शुल्क" } else { "the pending professional fee" }
            } else {
                amount_due.trim()
            };
            if hi {
                format!(
                    "नमस्ते {},\n\nप्रकरण {} हेतु {} का भुगतान लंबित है। कृपया सुविधाजनक माध्यम (UPI/बैंक) से भुगतान कर रसीद साझा करें।{}",
                    client, case_no, amt, sign_off
                )
            } else {
                format!(
                    "Hello {},\n\nA gentle reminder regarding pending balance of {} for Case {}. Please complete payment via UPI/bank transfer and share confirmation.{}",
                    client, amt, case_no, sign_off
                )
            }
        }
        "doc_request" => {
            if hi {
                format!(
                    "नमस्ते {},\n\nप्रकरण {} की आगामी कार्यवाही हेतु कृपया आवश्यक मूल/स्कैन दस्तावेज़ शीघ्र कार्यालय में उपलब्ध करा दें।{}",
                    client, case_no, sign_off
                )
            } else {
                format!(
                    "Hello {},\n\nPlease share the required original/scanned documents for Case {} at the earliest so we can prepare before the next date.{}",
                    client, case_no, sign_off
                )
            }
        }
        _ => {
            if hi {
                format!("नमस्ते {}, प्रकरण {} के संबंध में कृपया संपर्क करें।{}", client, case_no, sign_off)
            } else {
                format!("Hello {}, please contact us regarding Case {}.{}", client, case_no, sign_off)
            }
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn builds_hindi_and_english_hearing_messages() {
        let hi = build_message("hearing_reminder", "hi", "राहुल", "CS 12/2026", "जिला न्यायालय", "2027-01-10", "साक्ष्य", "", "अधिवक्ता वर्मा");
        assert!(hi.contains("राहुल") && hi.contains("CS 12/2026") && hi.contains("अधिवक्ता वर्मा"));

        let en = build_message("fee_reminder", "en", "Rahul", "CS 12/2026", "", "", "", "₹15,000", "Adv. Verma");
        assert!(en.contains("₹15,000") && en.contains("Adv. Verma"));
    }
}
