//! Offline BSA 2023 (Bharatiya Sakshya Adhiniyam) vs IEA 1872 quick reference
//! including the mandatory Section 63 BSA (65B IEA) electronic evidence certificate checklist.

use crate::json_escape;

pub struct EvidenceRef {
    pub topic: &'static str,
    pub bsa: &'static str,
    pub iea: &'static str,
    pub summary: &'static str,
}

pub const RULES: &[EvidenceRef] = &[
    EvidenceRef { topic: "Res Gestae (Same Transaction)", bsa: "s.4", iea: "s.6", summary: "Facts forming part of the same transaction are relevant even if not directly in issue." },
    EvidenceRef { topic: "Motive, Preparation & Conduct", bsa: "s.6", iea: "s.8", summary: "Previous or subsequent conduct influenced by fact in issue is relevant." },
    EvidenceRef { topic: "Test Identification Parade (TIP) / Alibi", bsa: "s.7 / s.9", iea: "s.9 / s.11", summary: "Identity facts and plea of alibi rendering alleged presence highly improbable." },
    EvidenceRef { topic: "Admissions Defined", bsa: "s.15", iea: "s.17", summary: "Oral, documentary, or electronic statement suggesting inference to fact in issue." },
    EvidenceRef { topic: "Confession Caused by Inducement/Threat", bsa: "s.22", iea: "s.24", summary: "Irrelevant in criminal proceeding if caused by threat, promise, or coercion." },
    EvidenceRef { topic: "Confession to Police / In Custody", bsa: "s.23(1)-(2)", iea: "s.25-s.27", summary: "Inadmissible against accused EXCEPT discovery statement leading to recovery of a distinct fact." },
    EvidenceRef { topic: "Dying Declaration", bsa: "s.26(a)", iea: "s.32(1)", summary: "Statement regarding cause of death or circumstances; can form sole basis of conviction if reliable." },
    EvidenceRef { topic: "Opinion of Experts", bsa: "s.39", iea: "s.45", summary: "Foreign law, science, art, handwriting, finger impressions, and electronic evidence examiner (s.39(2))." },
    EvidenceRef { topic: "Primary Evidence (incl. Electronic)", bsa: "s.57", iea: "s.62", summary: "Document itself; expanded Explanations 4-7 include electronic files stored in proper custody & video recordings." },
    EvidenceRef { topic: "Secondary Evidence", bsa: "s.58", iea: "s.63", summary: "Certified copies, mechanical copies, oral/written admissions, and counterparts." },
    EvidenceRef { topic: "Electronic Records Admissibility & Certificate", bsa: "s.63", iea: "s.65B", summary: "Requires Schedule Certificate (Part A by person in charge + Part B by expert) with SHA-256 hash value, device details, and lawful control declaration." },
    EvidenceRef { topic: "Presumption as to Electronic Agreements", bsa: "s.85", iea: "s.85A", summary: "Court presumes electronic agreements concluded by affixing electronic signature." },
    EvidenceRef { topic: "Burden of Proof", bsa: "s.104", iea: "s.101", summary: "Whoever desires any court to give judgment on a legal right must prove those facts." },
    EvidenceRef { topic: "Facts Especially Within Knowledge", bsa: "s.109", iea: "s.106", summary: "Burden shifts to person possessing exclusive knowledge (e.g. custodial/house death cases)." },
    EvidenceRef { topic: "Presumption of Abetment of Suicide (Married Woman)", bsa: "s.117", iea: "s.113A", summary: "May presume abetment within 7 years of marriage upon proof of cruelty." },
    EvidenceRef { topic: "Presumption as to Dowry Death", bsa: "s.118", iea: "s.113B", summary: "Shall presume dowry death where cruelty/harassment for dowry occurred soon before death." },
    EvidenceRef { topic: "Estoppel", bsa: "s.121", iea: "s.115", summary: "Bars party from denying truth of prior declaration acted upon by another." },
    EvidenceRef { topic: "Accomplice Testimony", bsa: "s.138", iea: "s.133", summary: "Competent witness; rule of prudence normally seeks corroboration in material particulars." },
    EvidenceRef { topic: "Cross-Examination & Veracity Questions", bsa: "s.143 / s.149", iea: "s.138 / s.146", summary: "Sequence: Exam-in-chief -> Cross-exam -> Re-exam; allows testing accuracy, position, and credit." },
    EvidenceRef { topic: "Contradiction with Previous Statement", bsa: "s.148", iea: "s.145", summary: "Prior written statement must be drawn to witness's attention before proving contradiction." },
    EvidenceRef { topic: "Hostile Witness", bsa: "s.157", iea: "s.154", summary: "Court may permit party calling witness to put cross-exam questions; evidence not wholly discarded." },
    EvidenceRef { topic: "Refreshing Memory", bsa: "s.162", iea: "s.159", summary: "Witness may refer to contemporaneous writing made at or soon after transaction." },
    EvidenceRef { topic: "Judge's Power to Question / Order Production", bsa: "s.168", iea: "s.165", summary: "Broad judicial power to discover truth by putting relevant questions." },
];

pub const S63_CHECKLIST: &str = "\
SECTION 63 BSA (65B IEA) ELECTRONIC RECORD CERTIFICATE CHECKLIST:
1. Identify the electronic record (CDR, WhatsApp export, CCTV, email, PDF) and manner produced.
2. Specify device make, model, serial/IMEI, or storage media details.
3. Confirm lawful control over the computer/device during the relevant period.
4. State that information was fed in the ordinary course of regular activity.
5. Confirm device was operating properly (or any malfunction did not affect accuracy).
6. Attach hash value (SHA-256 / MD5) and algorithm used per BSA Schedule.
7. Part A signed by person in charge / lawful custodian of the device.
8. Part B signed by an expert (where applicable under BSA 2023 Schedule).";

pub fn search_evidence_json(query: &str) -> String {
    let q = query.trim().to_lowercase();
    let mut out = String::from("[");
    let mut first = true;
    for r in RULES {
        if !q.is_empty() {
            let hit = r.topic.to_lowercase().contains(&q)
                || r.bsa.to_lowercase().contains(&q)
                || r.iea.to_lowercase().contains(&q)
                || r.summary.to_lowercase().contains(&q);
            if !hit { continue; }
        }
        if !first { out.push(','); }
        first = false;
        out.push_str(&format!(
            "{{\"topic\":{},\"bsa\":{},\"iea\":{},\"summary\":{}}}",
            json_escape(r.topic),
            json_escape(r.bsa),
            json_escape(r.iea),
            json_escape(r.summary),
        ));
    }
    out.push(']');
    out
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn finds_electronic_evidence_and_dying_declaration() {
        assert!(search_evidence_json("65b").contains("s.63"));
        assert!(search_evidence_json("dying").contains("s.26(a)"));
        assert!(S63_CHECKLIST.contains("SHA-256"));
    }
}
