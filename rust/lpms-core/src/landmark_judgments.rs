//! Offline quick reference for essential Supreme Court of India landmark judgments.

use crate::json_escape;

pub struct LandmarkCase {
    pub title: &'static str,
    pub citation: &'static str,
    pub year: u16,
    pub topic: &'static str,
    pub ratio: &'static str,
}

pub const LANDMARKS: &[LandmarkCase] = &[
    LandmarkCase { title: "Kesavananda Bharati v. State of Kerala", citation: "(1973) 4 SCC 225", year: 1973, topic: "Constitution", ratio: "Parliament may amend the Constitution but cannot alter its Basic Structure." },
    LandmarkCase { title: "Maneka Gandhi v. Union of India", citation: "(1978) 1 SCC 248", year: 1978, topic: "Constitution", ratio: "Procedure established by law under Art. 21 must be fair, just, and reasonable (Golden Triangle: Art. 14, 19, 21)." },
    LandmarkCase { title: "K.S. Puttaswamy v. Union of India", citation: "(2017) 10 SCC 1", year: 2017, topic: "Constitution", ratio: "Right to Privacy is an intrinsic Fundamental Right protected under Art. 21." },
    LandmarkCase { title: "S.R. Bommai v. Union of India", citation: "(1994) 3 SCC 1", year: 1994, topic: "Constitution", ratio: "Art. 356 President's Rule is subject to judicial review; federalism and secularism are basic features." },
    LandmarkCase { title: "D.K. Basu v. State of West Bengal", citation: "(1997) 1 SCC 416", year: 1997, topic: "Criminal", ratio: "Mandatory arrest guidelines: arrest memo, intimation to relative, medical exam, lawyer access." },
    LandmarkCase { title: "Lalita Kumari v. Govt. of Uttar Pradesh", citation: "(2014) 2 SCC 1", year: 2014, topic: "Criminal", ratio: "Registration of FIR is mandatory if information discloses a cognizable offence; limited preliminary enquiry exceptions." },
    LandmarkCase { title: "Arnesh Kumar v. State of Bihar", citation: "(2014) 8 SCC 273", year: 2014, topic: "Criminal", ratio: "No automatic arrest in offences punishable up to 7 years (incl. s.498A); compliance with s.41A/35(3) mandatory." },
    LandmarkCase { title: "Satender Kumar Antil v. CBI", citation: "(2022) 10 SCC 51", year: 2022, topic: "Criminal", ratio: "Bail is the rule, jail is the exception; structured bail guidelines for Categories A-D offences." },
    LandmarkCase { title: "State of Haryana v. Bhajan Lal", citation: "1992 Supp (1) SCC 335", year: 1992, topic: "Criminal", ratio: "Seven classic categories for High Court quashing of FIR/criminal proceedings under s.482 CrPC / s.528 BNSS." },
    LandmarkCase { title: "Gian Singh v. State of Punjab", citation: "(2012) 10 SCC 303", year: 2012, topic: "Criminal", ratio: "High Court may quash non-compoundable private/commercial/matrimonial disputes on genuine compromise." },
    LandmarkCase { title: "Arjun Panditrao Khotkar v. Kailash Kushanrao Gorantyal", citation: "(2020) 7 SCC 1", year: 2020, topic: "Evidence", ratio: "Section 65B(4) certificate is mandatory condition precedent for secondary electronic evidence (now s.63 BSA)." },
    LandmarkCase { title: "Dashrath Rupsingh Rathod v. State of Maharashtra", citation: "(2014) 9 SCC 129", year: 2014, topic: "NI Act", ratio: "Historic cheque bounce territorial jurisdiction ruling (later amended by s.142(2) NI Act to payee bank branch)." },
    LandmarkCase { title: "Meters & Instruments Pvt. Ltd. v. Kanchan Mehta", citation: "(2018) 1 SCC 560", year: 2018, topic: "NI Act", ratio: "Speedy compounding and discharge on deposit of assessed cheque amount + interest/costs in s.138 NI Act cases." },
    LandmarkCase { title: "Rajnesh v. Neha", citation: "(2021) 2 SCC 324", year: 2021, topic: "Family", ratio: "Uniform Affidavit of Disclosure of Assets & Liabilities; maintenance payable from date of filing application." },
    LandmarkCase { title: "Shayara Bano v. Union of India", citation: "(2017) 9 SCC 1", year: 2017, topic: "Family", ratio: "Instant triple talaq (talaq-e-biddat) declared unconstitutional and manifestly arbitrary." },
    LandmarkCase { title: "Navtej Singh Johar v. Union of India", citation: "(2018) 10 SCC 1", year: 2018, topic: "Constitution", ratio: "Decriminalized consensual adult same-sex relations by reading down Section 377 IPC." },
    LandmarkCase { title: "Vishaka v. State of Rajasthan", citation: "(1997) 6 SCC 241", year: 1997, topic: "Labour", ratio: "Laid down workplace sexual harassment prevention guidelines (codified later in POSH Act 2013)." },
    LandmarkCase { title: "M.C. Mehta v. Union of India (Oleum Gas)", citation: "(1987) 1 SCC 395", year: 1987, topic: "Tort", ratio: "Established principle of Absolute Liability for hazardous industries without exceptions." },
    LandmarkCase { title: "Suraj Lamp & Industries v. State of Haryana", citation: "(2012) 1 SCC 656", year: 2012, topic: "Property", ratio: "SA/GPA/Will transfers do not convey title or create ownership in immovable property; registered deed required." },
    LandmarkCase { title: "Anathula Sudhakar v. P. Buchi Reddy", citation: "(2008) 4 SCC 594", year: 2008, topic: "Civil", ratio: "Clarified when to file suit for bare injunction vs declaration with consequential possession relief." },
    LandmarkCase { title: "Revajeetu Builders v. Narayanaswamy & Sons", citation: "(2009) 10 SCC 84", year: 2009, topic: "Civil", ratio: "Guiding principles for allowing or refusing amendment of pleadings under Order VI Rule 17 CPC." },
    LandmarkCase { title: "Collector, Land Acquisition v. Mst. Katiji", citation: "(1987) 2 SCC 107", year: 1987, topic: "Limitation", ratio: "Liberal justice-oriented approach to condonation of delay under Section 5 Limitation Act." },
    LandmarkCase { title: "S.P. Chengalvaraya Naidu v. Jagannath", citation: "(1994) 1 SCC 1", year: 1994, topic: "Civil", ratio: "Fraud vitiates every solemn act; decree obtained by fraud is a nullity and can be challenged anywhere." },
    LandmarkCase { title: "Prakash v. Phulavati / Vineeta Sharma v. Rakesh Sharma", citation: "(2020) 9 SCC 1", year: 2020, topic: "Family", ratio: "Daughters hold coparcenary birthright in HUF property regardless of whether father was alive on 9 Sep 2005." },
    LandmarkCase { title: "Bachan Singh v. State of Punjab", citation: "(1980) 2 SCC 684", year: 1980, topic: "Criminal", ratio: "Death penalty upheld only in the 'rarest of rare' cases after balancing aggravating and mitigating factors." },
    LandmarkCase { title: "D.P. Chadha v. Triyugi Narain Mishra", citation: "(2001) 2 SCC 221", year: 2001, topic: "Ethics", ratio: "Advocate owes dual duty to client and court; misleading court constitutes serious professional misconduct." },
];

pub fn search_landmarks_json(query: &str, topic_filter: &str) -> String {
    let q = query.trim().to_lowercase();
    let tf = topic_filter.trim().to_lowercase();
    let mut out = String::from("[");
    let mut first = true;
    for l in LANDMARKS {
        if !tf.is_empty() && tf != "all" && l.topic.to_lowercase() != tf {
            continue;
        }
        if !q.is_empty() {
            let hit = l.title.to_lowercase().contains(&q)
                || l.citation.to_lowercase().contains(&q)
                || l.topic.to_lowercase().contains(&q)
                || l.ratio.to_lowercase().contains(&q)
                || l.year.to_string().contains(&q);
            if !hit { continue; }
        }
        if !first { out.push(','); }
        first = false;
        out.push_str(&format!(
            "{{\"title\":{},\"citation\":{},\"year\":{},\"topic\":{},\"ratio\":{}}}",
            json_escape(l.title),
            json_escape(l.citation),
            l.year,
            json_escape(l.topic),
            json_escape(l.ratio),
        ));
    }
    out.push(']');
    out
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn finds_arnesh_kumar_and_rajnesh_v_neha() {
        assert!(search_landmarks_json("arnesh", "all").contains("(2014) 8 SCC 273"));
        assert!(search_landmarks_json("disclosure", "family").contains("Rajnesh v. Neha"));
    }
}
