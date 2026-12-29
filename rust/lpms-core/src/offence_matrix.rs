//! Offline quick-reference Criminal Offence Matrix (BNS 2023 / IPC 1860 + Special Acts).
//! Provides Cognizable, Bailable, Compoundable, Court Triable, and Punishment metadata.

use crate::json_escape;

pub struct OffenceEntry {
    pub bns: &'static str,
    pub ipc: &'static str,
    pub title_en: &'static str,
    pub title_hi: &'static str,
    pub cognizable: bool,
    pub bailable: bool,
    pub compoundable: &'static str,
    pub court: &'static str,
    pub max_punishment: &'static str,
}

pub const OFFENCES: &[OffenceEntry] = &[
    OffenceEntry { bns: "103(1)", ipc: "302", title_en: "Murder", title_hi: "हत्या", cognizable: true, bailable: false, compoundable: "Non-compoundable", court: "Court of Session", max_punishment: "Death or Life Imprisonment + fine" },
    OffenceEntry { bns: "105", ipc: "304", title_en: "Culpable homicide not amounting to murder", title_hi: "गैर-इरादतन हत्या", cognizable: true, bailable: false, compoundable: "Non-compoundable", court: "Court of Session", max_punishment: "Life or 10 yrs + fine" },
    OffenceEntry { bns: "106(1)", ipc: "304A", title_en: "Causing death by negligence", title_hi: "उपेक्षा से मृत्यु कारित करना", cognizable: true, bailable: true, compoundable: "Non-compoundable", court: "JMFC", max_punishment: "5 yrs + fine" },
    OffenceEntry { bns: "108", ipc: "306", title_en: "Abetment of suicide", title_hi: "आत्महत्या का दुष्प्रेरण", cognizable: true, bailable: false, compoundable: "Non-compoundable", court: "Court of Session", max_punishment: "10 yrs + fine" },
    OffenceEntry { bns: "109", ipc: "307", title_en: "Attempt to murder", title_hi: "हत्या का प्रयास", cognizable: true, bailable: false, compoundable: "Non-compoundable", court: "Court of Session", max_punishment: "10 yrs / Life + fine" },
    OffenceEntry { bns: "115(2)", ipc: "323", title_en: "Voluntarily causing hurt", title_hi: "स्वेच्छया उपहति कारित करना", cognizable: false, bailable: true, compoundable: "By person hurt", court: "Any Magistrate", max_punishment: "1 yr or Rs. 10,000 fine" },
    OffenceEntry { bns: "117(2)", ipc: "325", title_en: "Voluntarily causing grievous hurt", title_hi: "घोर उपहति कारित करना", cognizable: true, bailable: true, compoundable: "With court permission", court: "Any Magistrate", max_punishment: "7 yrs + fine" },
    OffenceEntry { bns: "118(1)", ipc: "324", title_en: "Hurt by dangerous weapons/means", title_hi: "खतरनाक आयुध से उपहति", cognizable: true, bailable: true, compoundable: "Non-compoundable", court: "Any Magistrate", max_punishment: "3 yrs or fine or both" },
    OffenceEntry { bns: "118(2)", ipc: "326", title_en: "Grievous hurt by dangerous weapons", title_hi: "खतरनाक आयुध से घोर उपहति", cognizable: true, bailable: false, compoundable: "Non-compoundable", court: "JMFC", max_punishment: "Life or 10 yrs + fine" },
    OffenceEntry { bns: "124(1)", ipc: "326A", title_en: "Acid attack", title_hi: "तेजाब हमला", cognizable: true, bailable: false, compoundable: "Non-compoundable", court: "Court of Session", max_punishment: "10 yrs to Life + fine" },
    OffenceEntry { bns: "126(2)", ipc: "341", title_en: "Wrongful restraint", title_hi: "सदोष अवरोध", cognizable: true, bailable: true, compoundable: "By person restrained", court: "Any Magistrate", max_punishment: "1 month or Rs. 5,000 fine" },
    OffenceEntry { bns: "127(2)", ipc: "342", title_en: "Wrongful confinement", title_hi: "सदोष परिरोध", cognizable: true, bailable: true, compoundable: "By person confined", court: "Any Magistrate", max_punishment: "1 yr or Rs. 5,000 fine" },
    OffenceEntry { bns: "131", ipc: "352", title_en: "Assault or criminal force otherwise than on grave provocation", title_hi: "हमला या आपराधिक बल", cognizable: false, bailable: true, compoundable: "By person assaulted", court: "Any Magistrate", max_punishment: "3 months or Rs. 1,000 fine" },
    OffenceEntry { bns: "132", ipc: "353", title_en: "Assault on public servant in execution of duty", title_hi: "लोक सेवक पर हमला", cognizable: true, bailable: false, compoundable: "Non-compoundable", court: "Any Magistrate", max_punishment: "2 yrs or fine or both" },
    OffenceEntry { bns: "137(2)", ipc: "363", title_en: "Kidnapping", title_hi: "व्यपहरण", cognizable: true, bailable: true, compoundable: "Non-compoundable", court: "JMFC", max_punishment: "7 yrs + fine" },
    OffenceEntry { bns: "140(2)", ipc: "364A", title_en: "Kidnapping for ransom", title_hi: "फिरौती हेतु अपहरण", cognizable: true, bailable: false, compoundable: "Non-compoundable", court: "Court of Session", max_punishment: "Death or Life + fine" },
    OffenceEntry { bns: "64", ipc: "376", title_en: "Rape", title_hi: "बलात्संग", cognizable: true, bailable: false, compoundable: "Non-compoundable", court: "Court of Session", max_punishment: "Min 10 yrs to Life + fine" },
    OffenceEntry { bns: "74", ipc: "354", title_en: "Outraging modesty of woman", title_hi: "स्त्री की लज्जा भंग", cognizable: true, bailable: false, compoundable: "Non-compoundable", court: "Any Magistrate", max_punishment: "1 to 5 yrs + fine" },
    OffenceEntry { bns: "78", ipc: "354D", title_en: "Stalking", title_hi: "पीछा करना", cognizable: true, bailable: true, compoundable: "Non-compoundable", court: "Any Magistrate", max_punishment: "3 yrs (1st) / 5 yrs (2nd) + fine" },
    OffenceEntry { bns: "79", ipc: "509", title_en: "Word/gesture/act insulting modesty", title_hi: "स्त्री की गरिमा को अपमानित करना", cognizable: true, bailable: true, compoundable: "With court permission", court: "Any Magistrate", max_punishment: "3 yrs + fine" },
    OffenceEntry { bns: "80", ipc: "304B", title_en: "Dowry death", title_hi: "दहेज मृत्यु", cognizable: true, bailable: false, compoundable: "Non-compoundable", court: "Court of Session", max_punishment: "Min 7 yrs to Life" },
    OffenceEntry { bns: "85", ipc: "498A", title_en: "Cruelty by husband or relatives", title_hi: "पति या रिश्तेदारों द्वारा क्रूरता", cognizable: true, bailable: false, compoundable: "Non-compoundable", court: "JMFC", max_punishment: "3 yrs + fine" },
    OffenceEntry { bns: "191(2)", ipc: "147", title_en: "Rioting", title_hi: "बलवा", cognizable: true, bailable: true, compoundable: "Non-compoundable", court: "Any Magistrate", max_punishment: "2 yrs or fine or both" },
    OffenceEntry { bns: "191(3)", ipc: "148", title_en: "Rioting armed with deadly weapon", title_hi: "घातक आयुध से सज्जित बलवा", cognizable: true, bailable: false, compoundable: "Non-compoundable", court: "JMFC", max_punishment: "3 yrs or fine or both" },
    OffenceEntry { bns: "229", ipc: "193", title_en: "False evidence / perjury", title_hi: "मिथ्या साक्ष्य", cognizable: false, bailable: true, compoundable: "Non-compoundable", court: "JMFC", max_punishment: "7 yrs + fine" },
    OffenceEntry { bns: "249", ipc: "212", title_en: "Harbouring offender", title_hi: "अपराधी को संश्रय देना", cognizable: true, bailable: true, compoundable: "Non-compoundable", court: "JMFC", max_punishment: "3-5 yrs + fine" },
    OffenceEntry { bns: "303(2)", ipc: "379", title_en: "Theft", title_hi: "चोरी", cognizable: true, bailable: false, compoundable: "By owner of property", court: "Any Magistrate", max_punishment: "3 yrs or fine or both" },
    OffenceEntry { bns: "304", ipc: "379/356", title_en: "Snatching", title_hi: "झपटमारी", cognizable: true, bailable: false, compoundable: "Non-compoundable", court: "Any Magistrate", max_punishment: "3 yrs + fine" },
    OffenceEntry { bns: "305", ipc: "380", title_en: "Theft in dwelling house", title_hi: "निवास-गृह में चोरी", cognizable: true, bailable: false, compoundable: "Non-compoundable", court: "Any Magistrate", max_punishment: "7 yrs + fine" },
    OffenceEntry { bns: "308(2)", ipc: "384", title_en: "Extortion", title_hi: "उद्यापन", cognizable: true, bailable: false, compoundable: "Non-compoundable", court: "Any Magistrate", max_punishment: "3 yrs or fine or both" },
    OffenceEntry { bns: "309(4)", ipc: "392", title_en: "Robbery", title_hi: "लूट", cognizable: true, bailable: false, compoundable: "Non-compoundable", court: "JMFC", max_punishment: "10 yrs (14 yrs highway) + fine" },
    OffenceEntry { bns: "310(2)", ipc: "395", title_en: "Dacoity", title_hi: "डकैती", cognizable: true, bailable: false, compoundable: "Non-compoundable", court: "Court of Session", max_punishment: "Life or 10 yrs + fine" },
    OffenceEntry { bns: "316(2)", ipc: "406", title_en: "Criminal breach of trust", title_hi: "आपराधिक न्यासभंग", cognizable: true, bailable: false, compoundable: "By owner", court: "JMFC", max_punishment: "5 yrs or fine or both" },
    OffenceEntry { bns: "317(2)", ipc: "411", title_en: "Dishonestly receiving stolen property", title_hi: "चुराई संपत्ति प्राप्त करना", cognizable: true, bailable: false, compoundable: "By owner", court: "Any Magistrate", max_punishment: "3 yrs or fine or both" },
    OffenceEntry { bns: "318(4)", ipc: "420", title_en: "Cheating and dishonestly inducing delivery of property", title_hi: "छल और संपत्ति परिदान के लिए उत्प्रेरित करना", cognizable: true, bailable: false, compoundable: "With court permission", court: "JMFC", max_punishment: "7 yrs + fine" },
    OffenceEntry { bns: "324(2)", ipc: "426", title_en: "Mischief", title_hi: "रिष्टि / नुकसान", cognizable: false, bailable: true, compoundable: "By person suffering loss", court: "Any Magistrate", max_punishment: "6 months or fine or both" },
    OffenceEntry { bns: "329(3)", ipc: "447", title_en: "Criminal trespass", title_hi: "आपराधिक अतिचार", cognizable: true, bailable: true, compoundable: "By possessor", court: "Any Magistrate", max_punishment: "3 months or Rs. 5,000 fine" },
    OffenceEntry { bns: "331(4)", ipc: "457", title_en: "Lurking house-trespass / house-breaking by night", title_hi: "रात्रि गृह-भेदन", cognizable: true, bailable: false, compoundable: "Non-compoundable", court: "JMFC", max_punishment: "5 to 14 yrs + fine" },
    OffenceEntry { bns: "336(2)", ipc: "465", title_en: "Forgery", title_hi: "कूट-रचना", cognizable: false, bailable: true, compoundable: "Non-compoundable", court: "JMFC", max_punishment: "2 yrs or fine or both" },
    OffenceEntry { bns: "338", ipc: "467", title_en: "Forgery of valuable security / will", title_hi: "मूल्यवान प्रतिभूति/वसीयत की कूट-रचना", cognizable: true, bailable: false, compoundable: "Non-compoundable", court: "JMFC", max_punishment: "Life or 10 yrs + fine" },
    OffenceEntry { bns: "340(2)", ipc: "471", title_en: "Using forged document as genuine", title_hi: "कूट-रचित दस्तावेज़ का उपयोग", cognizable: true, bailable: true, compoundable: "Non-compoundable", court: "JMFC", max_punishment: "Same as forgery" },
    OffenceEntry { bns: "351(2)", ipc: "506", title_en: "Criminal intimidation", title_hi: "आपराधिक अभित्रास / धमकी", cognizable: false, bailable: true, compoundable: "By person intimidated", court: "Any Magistrate", max_punishment: "2 yrs (7 yrs death threat)" },
    OffenceEntry { bns: "356(2)", ipc: "500", title_en: "Defamation", title_hi: "मानहानि", cognizable: false, bailable: true, compoundable: "By defamed person", court: "JMFC", max_punishment: "2 yrs or fine or community service" },
    OffenceEntry { bns: "NI 138", ipc: "NI 138", title_en: "Dishonour of cheque for insufficiency of funds", title_hi: "चेक अनादरण", cognizable: false, bailable: true, compoundable: "Compoundable (s.147)", court: "JMFC / MM", max_punishment: "2 yrs or twice cheque amount" },
];

pub fn search_offences_json(query: &str, filter: &str) -> String {
    let q = query.trim().to_lowercase();
    let f = filter.trim().to_lowercase();
    let mut out = String::from("[");
    let mut first = true;
    for o in OFFENCES {
        match f.as_str() {
            "bailable" if !o.bailable => continue,
            "non_bailable" if o.bailable => continue,
            "cognizable" if !o.cognizable => continue,
            _ => {}
        }
        if !q.is_empty() {
            let hit = o.bns.to_lowercase().contains(&q)
                || o.ipc.to_lowercase().contains(&q)
                || o.title_en.to_lowercase().contains(&q)
                || o.title_hi.to_lowercase().contains(&q)
                || o.court.to_lowercase().contains(&q);
            if !hit {
                continue;
            }
        }
        if !first {
            out.push(',');
        }
        first = false;
        out.push_str(&format!(
            "{{\"bns\":{},\"ipc\":{},\"titleEn\":{},\"titleHi\":{},\"cognizable\":{},\"bailable\":{},\"compoundable\":{},\"court\":{},\"maxPunishment\":{}}}",
            json_escape(o.bns),
            json_escape(o.ipc),
            json_escape(o.title_en),
            json_escape(o.title_hi),
            o.cognizable,
            o.bailable,
            json_escape(o.compoundable),
            json_escape(o.court),
            json_escape(o.max_punishment),
        ));
    }
    out.push(']');
    out
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn finds_cheating_and_filters_bailable() {
        let j = search_offences_json("420", "all");
        assert!(j.contains("318(4)"));
        assert!(j.contains("\"bailable\":false"));
        let b = search_offences_json("323", "bailable");
        assert!(b.contains("115(2)"));
    }
}
