//! Offline bilingual Hindi ↔ English Indian legal glossary and reusable drafting snippets.

use crate::json_escape;

struct GlossaryTerm {
    en: &'static str,
    hi: &'static str,
    category: &'static str,
    meaning: &'static str,
}

const TERMS: &[GlossaryTerm] = &[
    GlossaryTerm { en: "Plaint", hi: "वाद-पत्र / दावा", category: "Civil", meaning: "Written statement initiating a civil suit." },
    GlossaryTerm { en: "Written Statement (WS)", hi: "प्रतिवाद-पत्र / जवाबदावा", category: "Civil", meaning: "Defendant's formal reply to the plaint." },
    GlossaryTerm { en: "Replication / Rejoinder", hi: "प्रत्युत्तर", category: "Civil", meaning: "Plaintiff's reply to new facts raised in the WS." },
    GlossaryTerm { en: "Injunction / Stay Order", hi: "निषेधाज्ञा / स्थगन आदेश", category: "Civil", meaning: "Court order restraining a party or halting action." },
    GlossaryTerm { en: "Decree", hi: "डिक्री / आज्ञप्ति", category: "Civil", meaning: "Formal expression of civil adjudication determining rights." },
    GlossaryTerm { en: "Execution Petition", hi: "निष्पादन आवेदन", category: "Civil", meaning: "Proceeding to enforce a decree or order." },
    GlossaryTerm { en: "Caveat", hi: "कैविएट / पूर्व सूचना", category: "Civil", meaning: "Notice asking court to hear party before ex-parte order (CPC s.148A)." },
    GlossaryTerm { en: "Mesne Profits", hi: "अंतःकालीन लाभ", category: "Civil", meaning: "Profits earned by wrongful possessor of property." },
    GlossaryTerm { en: "Res Judicata", hi: "प्राड्न्याय", category: "Civil", meaning: "Bar on re-litigating an already finally decided issue (CPC s.11)." },
    GlossaryTerm { en: "Sub Judice", hi: "विचाराधीन", category: "Civil", meaning: "Matter currently pending before a competent court (CPC s.10)." },
    GlossaryTerm { en: "Ex-Parte", hi: "एकपक्षीय", category: "Procedure", meaning: "Order passed in the absence of the opposite party." },
    GlossaryTerm { en: "Vakalatnama", hi: "वकालतनामा", category: "Procedure", meaning: "Written authority authorizing an advocate to appear." },
    GlossaryTerm { en: "Adjournment", hi: "स्थगन / तारीख बढ़ाना", category: "Procedure", meaning: "Postponing a scheduled court hearing to a later date." },
    GlossaryTerm { en: "Affidavit", hi: "शपथ-पत्र", category: "Evidence", meaning: "Written statement confirmed by oath or affirmation." },
    GlossaryTerm { en: "Verification", hi: "सत्यापन", category: "Procedure", meaning: "Declaration confirming contents are true to knowledge/belief." },
    GlossaryTerm { en: "Summons", hi: "समन / बुलावा पत्र", category: "Procedure", meaning: "Formal notice commanding appearance before court." },
    GlossaryTerm { en: "Warrant", hi: "वारंट / अधिपत्र", category: "Criminal", meaning: "Judicial order directing arrest or search." },
    GlossaryTerm { en: "Charge Sheet / Final Report", hi: "आरोप-पत्र / अंतिम प्रतिवेदन", category: "Criminal", meaning: "Police investigation report filed u/s 193 BNSS (173 CrPC)." },
    GlossaryTerm { en: "Anticipatory Bail", hi: "अग्रिम जमानत", category: "Criminal", meaning: "Pre-arrest bail u/s 482 BNSS (438 CrPC)." },
    GlossaryTerm { en: "Regular Bail", hi: "नियमित जमानत", category: "Criminal", meaning: "Bail sought while in custody u/s 480/483 BNSS." },
    GlossaryTerm { en: "Cognizable Offence", hi: "संज्ञेय अपराध", category: "Criminal", meaning: "Offence where police may arrest without warrant." },
    GlossaryTerm { en: "Non-Cognizable Offence", hi: "असंज्ञेय अपराध", category: "Criminal", meaning: "Offence requiring magistrate order/warrant for investigation/arrest." },
    GlossaryTerm { en: "Acquittal", hi: "दोषमुक्ति / बरी", category: "Criminal", meaning: "Judicial determination that the accused is not guilty." },
    GlossaryTerm { en: "Conviction", hi: "दोषसिद्धि / सजा", category: "Criminal", meaning: "Finding that the accused is guilty of an offence." },
    GlossaryTerm { en: "Quashing Petition", hi: "निरस्तीकरण याचिका", category: "High Court", meaning: "Petition u/s 528 BNSS (482 CrPC) to quash FIR/proceedings." },
    GlossaryTerm { en: "Revision", hi: "पुनरीक्षण", category: "Procedure", meaning: "Supervisory review of legality/propriety of subordinate order." },
    GlossaryTerm { en: "Appeal", hi: "अपील", category: "Procedure", meaning: "Challenge to a judgment/decree before a higher court." },
    GlossaryTerm { en: "Review", hi: "पुनर्विलोकन", category: "Procedure", meaning: "Re-examination by the same court for error apparent." },
    GlossaryTerm { en: "Writ of Mandamus", hi: "परमादेश रिट", category: "Constitutional", meaning: "Order directing a public authority to perform statutory duty." },
    GlossaryTerm { en: "Writ of Certiorari", hi: "उत्प्रेषण रिट", category: "Constitutional", meaning: "Order quashing an order passed without/excess jurisdiction." },
    GlossaryTerm { en: "Habeas Corpus", hi: "बंदी प्रत्यक्षीकरण", category: "Constitutional", meaning: "Order to produce a detained person before the court." },
    GlossaryTerm { en: "Cross-Examination", hi: "जिरह / प्रतिपरीक्षण", category: "Evidence", meaning: "Questioning of opposite party's witness to test veracity." },
    GlossaryTerm { en: "Examination-in-Chief", hi: "मुख्य परीक्षा", category: "Evidence", meaning: "Initial examination of a witness by the calling party." },
    GlossaryTerm { en: "Exhibit", hi: "प्रदर्श (Ex.)", category: "Evidence", meaning: "Document formally proved and marked in court evidence." },
    GlossaryTerm { en: "Primary Evidence", hi: "प्राथमिक साक्ष्य", category: "Evidence", meaning: "Original document itself produced for court inspection." },
    GlossaryTerm { en: "Secondary Evidence", hi: "द्वितीयक साक्ष्य", category: "Evidence", meaning: "Certified copy or permitted copy of an original document." },
    GlossaryTerm { en: "Burden of Proof", hi: "सबूत का भार", category: "Evidence", meaning: "Legal obligation to prove an asserted fact." },
    GlossaryTerm { en: "Limitation Period", hi: "परिसीमा काल", category: "Limitation", meaning: "Statutory deadline within which a suit/appeal must be filed." },
    GlossaryTerm { en: "Condonation of Delay", hi: "विलंब माफी (धारा 5)", category: "Limitation", meaning: "Application u/s 5 Limitation Act explaining sufficient cause." },
    GlossaryTerm { en: "Interim Maintenance", hi: "अंतरिम भरण-पोषण", category: "Family", meaning: "Temporary support ordered during pendency of case." },
    GlossaryTerm { en: "Mutation / Khatauni", hi: "दाखिल-खारिज / खतौनी", category: "Revenue", meaning: "Updating revenue/land title record after transfer or succession." },
    GlossaryTerm { en: "Partition Suit", hi: "बंटवारा दावा", category: "Civil", meaning: "Suit seeking division of joint/ancestral property." },
    GlossaryTerm { en: "Specific Performance", hi: "विशिष्ट अनुपालन", category: "Civil", meaning: "Decree directing execution of a contract (e.g. sale deed)." },
    GlossaryTerm { en: "Possession", hi: "कब्जा", category: "Civil", meaning: "Actual or constructive physical control over property." },
    GlossaryTerm { en: "Jurisdiction", hi: "अधिकारिता / क्षेत्राधिकार", category: "Procedure", meaning: "Legal authority of a court to try a matter." },
    GlossaryTerm { en: "Cause of Action", hi: "वाद-हेतुक", category: "Civil", meaning: "Bundle of facts entitling plaintiff to seek court relief." },
    GlossaryTerm { en: "Locus Standi", hi: "वाद दायर करने का अधिकार", category: "Procedure", meaning: "Legal standing to bring a case before the court." },
    GlossaryTerm { en: "Certified Copy", hi: "प्रमाणित प्रतिलिपि", category: "Procedure", meaning: "Official stamped copy issued by the court copying agency." },
    GlossaryTerm { en: "Process Fee (PF)", hi: "तलवाना / प्रक्रिया शुल्क", category: "Procedure", meaning: "Fee deposited for issuance and service of summons/notice." },
    GlossaryTerm { en: "Proclamation / Attachment", hi: "उद्घोषणा / कुर्की", category: "Criminal", meaning: "Orders u/s 84/85 BNSS (82/83 CrPC) for absconding accused." },
    GlossaryTerm { en: "Notice of Motion", hi: "प्रस्ताव सूचना", category: "Procedure", meaning: "Formal intimation to opposite side regarding interim application." },
    GlossaryTerm { en: "Prima Facie Case", hi: "प्रथम दृष्टया मामला", category: "Civil", meaning: "Apparent merit on the face of record before detailed trial." },
    GlossaryTerm { en: "Balance of Convenience", hi: "सुविधा का संतुलन", category: "Civil", meaning: "Key equitable test for granting temporary injunction." },
    GlossaryTerm { en: "Irreparable Injury", hi: "अपूरणीय क्षति", category: "Civil", meaning: "Harm that cannot be adequately compensated by money damages." },
    GlossaryTerm { en: "Compromise / Settlement", hi: "समझौता / सुलहनामा", category: "ADR", meaning: "Mutual settlement recorded under Order XXIII Rule 3 CPC." },
    GlossaryTerm { en: "Lok Adalat", hi: "लोक अदालत", category: "ADR", meaning: "Statutory forum for amicable settlement with court fee refund." },
    GlossaryTerm { en: "Arbitration Award", hi: "माध्यस्थम पंचाट", category: "ADR", meaning: "Binding decision passed by an arbitral tribunal." },
    GlossaryTerm { en: "Surety / Bail Bond", hi: "प्रतिभू / जमानत मुचलका", category: "Criminal", meaning: "Guarantee bond ensuring accused's appearance in court." },
    GlossaryTerm { en: "Discharge", hi: "उन्मोचन", category: "Criminal", meaning: "Release of accused before framing of charge for lack of material." },
    GlossaryTerm { en: "Framing of Charge", hi: "आरोप विरचना", category: "Criminal", meaning: "Formal reading of accusation to accused after cognizance." },
    GlossaryTerm { en: "Statement u/s 351 BNSS (313 CrPC)", hi: "धारा 313 / 351 बयान", category: "Criminal", meaning: "Examination of accused explaining incriminating evidence." },
    GlossaryTerm { en: "Arguments", hi: "बहस / तर्क", category: "Procedure", meaning: "Oral/written submissions on facts and law before judgment." },
    GlossaryTerm { en: "Judgment", hi: "निर्णय", category: "Procedure", meaning: "Statement of reasons given by the judge for decree or order." },
    GlossaryTerm { en: "Remand", hi: "रिमांड / न्यायिक हिरासत", category: "Criminal", meaning: "Sending accused to judicial or police custody, or case back to trial court." },
    GlossaryTerm { en: "Estoppel", hi: "विबंधन", category: "Evidence", meaning: "Rule barring a party from denying a representation relied upon." },
    GlossaryTerm { en: "Alibi", hi: "अन्यत्र उपस्थिति (धारा 9 BSA)", category: "Criminal", meaning: "Defence claiming accused was elsewhere at time of offence." },
    GlossaryTerm { en: "Dying Declaration", hi: "मृत्युकालिक कथन", category: "Evidence", meaning: "Statement regarding cause of death admissible u/s 26 BSA (32 IEA)." },
    GlossaryTerm { en: "Notice u/s 138 NI Act", hi: "धारा 138 चेक अनादरण नोटिस", category: "Criminal", meaning: "Statutory 15-day demand notice issued within 30 days of return memo." },
    GlossaryTerm { en: "Status Quo", hi: "यथास्थिति", category: "Civil", meaning: "Order directing parties to maintain existing state of property/matter." },
    GlossaryTerm { en: "Perjury", hi: "मिथ्या साक्ष्य", category: "Criminal", meaning: "Intentionally giving false evidence on oath before court." },
];

struct DraftSnippet {
    id: &'static str,
    title: &'static str,
    lang: &'static str,
    body: &'static str,
}

const SNIPPETS: &[DraftSnippet] = &[
    DraftSnippet {
        id: "verification_en",
        title: "Verification Clause (EN)",
        lang: "en",
        body: "VERIFICATION:\nVerified at [CITY] on this [DATE] that the contents of paragraphs 1 to [N] of the above application/plaint are true and correct to my personal knowledge and belief, and legal submissions are based on advice believed to be true. Nothing material has been concealed therefrom.\n\nDeponent / Plaintiff",
    },
    DraftSnippet {
        id: "verification_hi",
        title: "सत्यापन खंड (HI)",
        lang: "hi",
        body: "सत्यापन:\nमैं सत्यापित करता/करती हूँ कि उपरोक्त प्रार्थना-पत्र/वाद-पत्र के पैरा 1 से [N] तक की समस्त बातें मेरे निजी ज्ञान एवं विश्वास से सत्य एवं सही हैं तथा कोई महत्वपूर्ण तथ्य छिपाया नहीं गया है। आज दिनांक [DATE] को स्थान [CITY] में सत्यापित किया गया।\n\nशपथकर्ता / वादी",
    },
    DraftSnippet {
        id: "prayer_en",
        title: "Standard Prayer Clause (EN)",
        lang: "en",
        body: "PRAYER:\nIt is therefore most respectfully prayed that this Hon'ble Court may graciously be pleased to:\n(a) Allow the present application in the interest of justice;\n(b) Pass such other or further order(s) as this Hon'ble Court may deem fit and proper in the facts and circumstances of the case.",
    },
    DraftSnippet {
        id: "prayer_hi",
        title: "प्रार्थना खंड (HI)",
        lang: "hi",
        body: "प्रार्थना:\nअतः माननीय न्यायालय से विनम्र प्रार्थना है कि न्यायहित में प्रस्तुत प्रार्थना-पत्र स्वीकार करते हुए [RELIEF] प्रदान करने की कृपा करें तथा अन्य कोई उचित आदेश जो माननीय न्यायालय उचित समझें, पारित करें।",
    },
    DraftSnippet {
        id: "adjournment_en",
        title: "Adjournment Ground (EN)",
        lang: "en",
        body: "That the matter is fixed today for [STAGE]. Due to unavoidable personal/professional difficulty, the counsel/party is unable to proceed with the hearing today. The adjournment is sought bona fide and not to delay the proceedings. It is prayed that a short date may kindly be granted.",
    },
    DraftSnippet {
        id: "exemption_en",
        title: "Personal Appearance Exemption (EN)",
        lang: "en",
        body: "That the applicant/accused is a law-abiding citizen and is regularly appearing before this Hon'ble Court. Today, owing to [REASON], the applicant is unable to appear personally. The applicant undertakes not to dispute identity and to remain present on the next date. It is prayed that personal appearance may be exempted for today.",
    },
    DraftSnippet {
        id: "affidavit_oath_hi",
        title: "शपथ-पत्र प्रारंभ (HI)",
        lang: "hi",
        body: "मैं, [NAME], पुत्र/पुत्री/पत्नी श्री [PARENT_NAME], आयु लगभग [AGE] वर्ष, निवासी [ADDRESS], शपथपूर्वक बयान करता/करती हूँ कि:\n1. यह कि मैं उपरोक्त प्रकरण में वादी/प्रतिवादी/आवेदक हूँ और प्रकरण के तथ्यों से भली-भाँति परिचित हूँ।",
    },
    DraftSnippet {
        id: "interim_stay_en",
        title: "Temporary Injunction Ground (EN)",
        lang: "en",
        body: "That the plaintiff has a strong prima facie case, the balance of convenience lies wholly in favour of the plaintiff, and if interim injunction/status quo is not granted, the plaintiff shall suffer irreparable loss and injury which cannot be compensated in terms of money.",
    },
];

pub fn search_glossary_json(query: &str, category_filter: &str) -> String {
    let q = query.trim().to_lowercase();
    let cat = category_filter.trim().to_lowercase();
    let mut out = String::from("[");
    let mut first = true;
    for t in TERMS {
        if !cat.is_empty() && cat != "all" && t.category.to_lowercase() != cat {
            continue;
        }
        if !q.is_empty() {
            let hit = t.en.to_lowercase().contains(&q)
                || t.hi.to_lowercase().contains(&q)
                || t.meaning.to_lowercase().contains(&q)
                || t.category.to_lowercase().contains(&q);
            if !hit {
                continue;
            }
        }
        if !first {
            out.push(',');
        }
        first = false;
        out.push_str(&format!(
            "{{\"en\":{},\"hi\":{},\"category\":{},\"meaning\":{}}}",
            json_escape(t.en),
            json_escape(t.hi),
            json_escape(t.category),
            json_escape(t.meaning),
        ));
    }
    out.push(']');
    out
}

pub fn draft_snippets_json() -> String {
    let mut out = String::from("[");
    for (i, s) in SNIPPETS.iter().enumerate() {
        if i > 0 {
            out.push(',');
        }
        out.push_str(&format!(
            "{{\"id\":{},\"title\":{},\"lang\":{},\"body\":{}}}",
            json_escape(s.id),
            json_escape(s.title),
            json_escape(s.lang),
            json_escape(s.body),
        ));
    }
    out.push(']');
    out
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn searches_hindi_and_english_glossary() {
        let r1 = search_glossary_json("vakalat", "all");
        assert!(r1.contains("वकालतनामा"));
        let r2 = search_glossary_json("निषेधाज्ञा", "all");
        assert!(r2.contains("Injunction"));
        let r3 = draft_snippets_json();
        assert!(r3.contains("VERIFICATION:"));
        assert!(r3.contains("सत्यापन:"));
    }
}
