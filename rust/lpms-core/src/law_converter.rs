//! Offline IPC ↔ BNS, CrPC ↔ BNSS, and IEA ↔ BSA side-by-side reference converter.

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct LawMapping {
    pub family: &'static str, // "IPC→BNS" | "CrPC→BNSS" | "IEA→BSA"
    pub old_code: &'static str,
    pub old_section: &'static str,
    pub new_code: &'static str,
    pub new_section: &'static str,
    pub title_en: &'static str,
    pub title_hi: &'static str,
    pub category_note: &'static str,
}

pub const MAPPINGS: &[LawMapping] = &[
    // IPC -> BNS
    LawMapping { family: "IPC→BNS", old_code: "IPC", old_section: "34", new_code: "BNS", new_section: "3(5)", title_en: "Common intention", title_hi: "सामान्य आशय", category_note: "Joint liability" },
    LawMapping { family: "IPC→BNS", old_code: "IPC", old_section: "120B", new_code: "BNS", new_section: "61", title_en: "Criminal conspiracy", title_hi: "आपराधिक षड्यंत्र", category_note: "Conspiracy" },
    LawMapping { family: "IPC→BNS", old_code: "IPC", old_section: "149", new_code: "BNS", new_section: "190", title_en: "Unlawful assembly common object", title_hi: "विधिविरुद्ध जमाव", category_note: "Joint liability" },
    LawMapping { family: "IPC→BNS", old_code: "IPC", old_section: "279", new_code: "BNS", new_section: "281", title_en: "Rash driving on public way", title_hi: "उतावलेपन से वाहन चलाना", category_note: "Bailable, Cognizable" },
    LawMapping { family: "IPC→BNS", old_code: "IPC", old_section: "294", new_code: "BNS", new_section: "296", title_en: "Obscene acts and songs", title_hi: "अश्लील कार्य एवं गाने", category_note: "Bailable" },
    LawMapping { family: "IPC→BNS", old_code: "IPC", old_section: "302", new_code: "BNS", new_section: "103(1)", title_en: "Punishment for murder", title_hi: "हत्या के लिए दंड", category_note: "Non-bailable, Cognizable" },
    LawMapping { family: "IPC→BNS", old_code: "IPC", old_section: "304", new_code: "BNS", new_section: "105", title_en: "Culpable homicide not amounting to murder", title_hi: "गैर इरादतन हत्या", category_note: "Non-bailable, Cognizable" },
    LawMapping { family: "IPC→BNS", old_code: "IPC", old_section: "304A", new_code: "BNS", new_section: "106", title_en: "Causing death by negligence", title_hi: "उपेक्षा द्वारा मृत्यु", category_note: "Negligence / Hit-and-run" },
    LawMapping { family: "IPC→BNS", old_code: "IPC", old_section: "304B", new_code: "BNS", new_section: "80", title_en: "Dowry death", title_hi: "दहेज मृत्यु", category_note: "Non-bailable, Cognizable" },
    LawMapping { family: "IPC→BNS", old_code: "IPC", old_section: "306", new_code: "BNS", new_section: "108", title_en: "Abetment of suicide", title_hi: "आत्महत्या का दुष्प्रेरण", category_note: "Non-bailable, Cognizable" },
    LawMapping { family: "IPC→BNS", old_code: "IPC", old_section: "307", new_code: "BNS", new_section: "109", title_en: "Attempt to murder", title_hi: "हत्या का प्रयास", category_note: "Non-bailable, Cognizable" },
    LawMapping { family: "IPC→BNS", old_code: "IPC", old_section: "323", new_code: "BNS", new_section: "115(2)", title_en: "Voluntarily causing hurt", title_hi: "स्वेच्छया उपहति कारित करना", category_note: "Bailable, Non-cognizable" },
    LawMapping { family: "IPC→BNS", old_code: "IPC", old_section: "325", new_code: "BNS", new_section: "117(2)", title_en: "Voluntarily causing grievous hurt", title_hi: "घोर उपहति", category_note: "Bailable, Cognizable" },
    LawMapping { family: "IPC→BNS", old_code: "IPC", old_section: "354", new_code: "BNS", new_section: "74", title_en: "Assault to outrage modesty of woman", title_hi: "महिला की लज्जा भंग", category_note: "Non-bailable, Cognizable" },
    LawMapping { family: "IPC→BNS", old_code: "IPC", old_section: "363", new_code: "BNS", new_section: "137(2)", title_en: "Kidnapping", title_hi: "व्यपहरण", category_note: "Cognizable" },
    LawMapping { family: "IPC→BNS", old_code: "IPC", old_section: "376", new_code: "BNS", new_section: "64", title_en: "Punishment for rape", title_hi: "बलात्संग के लिए दंड", category_note: "Non-bailable, Cognizable" },
    LawMapping { family: "IPC→BNS", old_code: "IPC", old_section: "379", new_code: "BNS", new_section: "303(2)", title_en: "Theft", title_hi: "चोरी", category_note: "Cognizable" },
    LawMapping { family: "IPC→BNS", old_code: "IPC", old_section: "392", new_code: "BNS", new_section: "309(4)", title_en: "Robbery", title_hi: "लूट", category_note: "Non-bailable, Cognizable" },
    LawMapping { family: "IPC→BNS", old_code: "IPC", old_section: "406", new_code: "BNS", new_section: "316(2)", title_en: "Criminal breach of trust", title_hi: "आपराधिक न्यासभंग", category_note: "Non-bailable, Cognizable" },
    LawMapping { family: "IPC→BNS", old_code: "IPC", old_section: "420", new_code: "BNS", new_section: "318(4)", title_en: "Cheating and dishonestly inducing delivery of property", title_hi: "छल (धोखाधड़ी)", category_note: "Non-bailable, Cognizable" },
    LawMapping { family: "IPC→BNS", old_code: "IPC", old_section: "467", new_code: "BNS", new_section: "338", title_en: "Forgery of valuable security / will", title_hi: "मूल्यवान प्रतिभूति की कूटरचना", category_note: "Non-bailable" },
    LawMapping { family: "IPC→BNS", old_code: "IPC", old_section: "468", new_code: "BNS", new_section: "336(3)", title_en: "Forgery for purpose of cheating", title_hi: "छल के प्रयोजन से कूटरचना", category_note: "Non-bailable, Cognizable" },
    LawMapping { family: "IPC→BNS", old_code: "IPC", old_section: "498A", new_code: "BNS", new_section: "85", title_en: "Cruelty by husband or relatives", title_hi: "पति या नातेदारों द्वारा क्रूरता", category_note: "Non-bailable, Cognizable" },
    LawMapping { family: "IPC→BNS", old_code: "IPC", old_section: "499/500", new_code: "BNS", new_section: "356", title_en: "Defamation", title_hi: "मानहानि", category_note: "Bailable, Non-cognizable" },
    LawMapping { family: "IPC→BNS", old_code: "IPC", old_section: "504", new_code: "BNS", new_section: "352", title_en: "Intentional insult to provoke breach of peace", title_hi: "शांति भंग करने को प्रकोपित करने वाला अपमान", category_note: "Bailable" },
    LawMapping { family: "IPC→BNS", old_code: "IPC", old_section: "506", new_code: "BNS", new_section: "351(2)/(3)", title_en: "Criminal intimidation", title_hi: "आपराधिक अभित्रास (धमकी)", category_note: "Intimidation" },
    // CrPC -> BNSS
    LawMapping { family: "CrPC→BNSS", old_code: "CrPC", old_section: "41A", new_code: "BNSS", new_section: "35(3)", title_en: "Notice of appearance before police", title_hi: "पुलिस के समक्ष उपसंजात होने की सूचना", category_note: "Arrest safeguard" },
    LawMapping { family: "CrPC→BNSS", old_code: "CrPC", old_section: "125", new_code: "BNSS", new_section: "144", title_en: "Order for maintenance of wives, children and parents", title_hi: "भरण-पोषण का आदेश", category_note: "Maintenance" },
    LawMapping { family: "CrPC→BNSS", old_code: "CrPC", old_section: "144", new_code: "BNSS", new_section: "163", title_en: "Urgent cases of nuisance or apprehended danger", title_hi: "न्यूसेंस या आशंका के अत्यावश्यक मामले", category_note: "Executive order" },
    LawMapping { family: "CrPC→BNSS", old_code: "CrPC", old_section: "154", new_code: "BNSS", new_section: "173", title_en: "First Information Report (Zero FIR & e-FIR)", title_hi: "प्रथम सूचना रिपोर्ट (एफआईआर)", category_note: "Investigation" },
    LawMapping { family: "CrPC→BNSS", old_code: "CrPC", old_section: "156(3)", new_code: "BNSS", new_section: "175(3)", title_en: "Magistrate order for police investigation", title_hi: "मजिस्ट्रेट द्वारा जांच का आदेश", category_note: "Investigation" },
    LawMapping { family: "CrPC→BNSS", old_code: "CrPC", old_section: "161", new_code: "BNSS", new_section: "180", title_en: "Examination of witnesses by police", title_hi: "पुलिस द्वारा साक्षियों की परीक्षा", category_note: "Investigation" },
    LawMapping { family: "CrPC→BNSS", old_code: "CrPC", old_section: "164", new_code: "BNSS", new_section: "183", title_en: "Recording of confessions and statements", title_hi: "संस्वीकृतियों और कथनों का लेखबद्ध किया जाना", category_note: "Magistrate statement" },
    LawMapping { family: "CrPC→BNSS", old_code: "CrPC", old_section: "167", new_code: "BNSS", new_section: "187", title_en: "Remand / Default bail procedure", title_hi: "रिमांड एवं डिफ़ॉल्ट जमानत", category_note: "Custody" },
    LawMapping { family: "CrPC→BNSS", old_code: "CrPC", old_section: "173", new_code: "BNSS", new_section: "193", title_en: "Police report / Chargesheet on completion", title_hi: "अंतिम पुलिस रिपोर्ट (चार्जशीट)", category_note: "Investigation" },
    LawMapping { family: "CrPC→BNSS", old_code: "CrPC", old_section: "200", new_code: "BNSS", new_section: "223", title_en: "Examination of complainant", title_hi: "परिवादी की परीक्षा", category_note: "Complaint case" },
    LawMapping { family: "CrPC→BNSS", old_code: "CrPC", old_section: "313", new_code: "BNSS", new_section: "351", title_en: "Power to examine the accused", title_hi: "अभियुक्त की परीक्षा की शक्ति", category_note: "Trial" },
    LawMapping { family: "CrPC→BNSS", old_code: "CrPC", old_section: "320", new_code: "BNSS", new_section: "359", title_en: "Compounding of offences", title_hi: "अपराधों का शमन (समझौता)", category_note: "Compromise" },
    LawMapping { family: "CrPC→BNSS", old_code: "CrPC", old_section: "437", new_code: "BNSS", new_section: "480", title_en: "Bail in non-bailable offence (Magistrate)", title_hi: "गैर-जमानती अपराध में जमानत", category_note: "Bail" },
    LawMapping { family: "CrPC→BNSS", old_code: "CrPC", old_section: "438", new_code: "BNSS", new_section: "482", title_en: "Anticipatory bail", title_hi: "अग्रिम जमानत", category_note: "Bail" },
    LawMapping { family: "CrPC→BNSS", old_code: "CrPC", old_section: "439", new_code: "BNSS", new_section: "483", title_en: "Special powers of HC / Sessions regarding bail", title_hi: "उच्च न्यायालय / सत्र न्यायालय की जमानत शक्तियां", category_note: "Bail" },
    LawMapping { family: "CrPC→BNSS", old_code: "CrPC", old_section: "482", new_code: "BNSS", new_section: "528", title_en: "Inherent powers of High Court (quashing)", title_hi: "उच्च न्यायालय की अंतर्निहित शक्तियां", category_note: "Quashing / Relief" },
    // IEA -> BSA
    LawMapping { family: "IEA→BSA", old_code: "IEA", old_section: "27", new_code: "BSA", new_section: "23(2)", title_en: "Discovery from information by accused", title_hi: "अभियुक्त की सूचना से तथ्य की बरामदगी", category_note: "Confession proviso" },
    LawMapping { family: "IEA→BSA", old_code: "IEA", old_section: "32", new_code: "BSA", new_section: "26", title_en: "Dying declaration / statements of deceased", title_hi: "मृत्युकालिक कथन", category_note: "Relevance" },
    LawMapping { family: "IEA→BSA", old_code: "IEA", old_section: "45", new_code: "BSA", new_section: "39", title_en: "Opinions of experts", title_hi: "विशेषज्ञों की राय", category_note: "Expert evidence" },
    LawMapping { family: "IEA→BSA", old_code: "IEA", old_section: "65B", new_code: "BSA", new_section: "63", title_en: "Admissibility of electronic records", title_hi: "इलेक्ट्रॉनिक अभिलेखों की ग्राह्यता", category_note: "Digital evidence certificate" },
    LawMapping { family: "IEA→BSA", old_code: "IEA", old_section: "101", new_code: "BSA", new_section: "104", title_en: "Burden of proof", title_hi: "सबूत का भार", category_note: "Burden" },
    LawMapping { family: "IEA→BSA", old_code: "IEA", old_section: "113B", new_code: "BSA", new_section: "118", title_en: "Presumption as to dowry death", title_hi: "दहेज मृत्यु की उपधारणा", category_note: "Presumption" },
    LawMapping { family: "IEA→BSA", old_code: "IEA", old_section: "115", new_code: "BSA", new_section: "121", title_en: "Estoppel", title_hi: "विबंध", category_note: "Civil evidence" },
    LawMapping { family: "IEA→BSA", old_code: "IEA", old_section: "138", new_code: "BSA", new_section: "143", title_en: "Order of examinations (chief/cross)", title_hi: "परीक्षाओं का क्रम (जिरह)", category_note: "Witness examination" },
];

pub fn search(query: &str, family_filter: &str) -> Vec<&'static LawMapping> {
    let q = crate::normalize_digits(query).trim().to_lowercase();
    let fam = family_filter.trim();
    MAPPINGS
        .iter()
        .filter(|m| fam.is_empty() || fam.eq_ignore_ascii_case("ALL") || m.family.eq_ignore_ascii_case(fam))
        .filter(|m| {
            if q.is_empty() {
                return true;
            }
            m.old_section.to_lowercase().contains(&q)
                || m.new_section.to_lowercase().contains(&q)
                || m.old_code.to_lowercase().contains(&q)
                || m.new_code.to_lowercase().contains(&q)
                || m.title_en.to_lowercase().contains(&q)
                || m.title_hi.to_lowercase().contains(&q)
                || m.category_note.to_lowercase().contains(&q)
                || format!("{} {}", m.old_code, m.old_section).to_lowercase().contains(&q)
                || format!("{} {}", m.new_code, m.new_section).to_lowercase().contains(&q)
        })
        .collect()
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn finds_both_old_and_new_sections_and_hindi() {
        let r1 = search("420", "ALL");
        assert!(r1.iter().any(|m| m.new_section == "318(4)"));

        let r2 = search("63", "IEA→BSA");
        assert!(r2.iter().any(|m| m.old_section == "65B"));

        let r3 = search("जमानत", "CrPC→BNSS");
        assert!(r3.len() >= 3);
    }
}
