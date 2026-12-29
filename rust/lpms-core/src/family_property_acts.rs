//! Offline quick reference across key Indian civil, family, property, commercial & special Acts.

use crate::json_escape;

pub struct ActProvision {
    pub act: &'static str,
    pub section: &'static str,
    pub title: &'static str,
    pub remedy_note: &'static str,
}

pub const PROVISIONS: &[ActProvision] = &[
    ActProvision { act: "NI Act 1881", section: "s.138", title: "Dishonour of Cheque", remedy_note: "Present within 3m; notice within 30d of memo; pay window 15d; file complaint within 30d thereafter." },
    ActProvision { act: "NI Act 1881", section: "s.142(2)", title: "Territorial Jurisdiction", remedy_note: "Court where payee/holder maintains bank account (where cheque is delivered for collection)." },
    ActProvision { act: "NI Act 1881", section: "s.143A", title: "Interim Compensation", remedy_note: "Up to 20% of cheque amount payable by drawer during trial upon pleading not guilty." },
    ActProvision { act: "NI Act 1881", section: "s.148", title: "Appellate Deposit", remedy_note: "Appellate court may order minimum 20% deposit of fine/compensation pending appeal." },
    ActProvision { act: "HMA 1955", section: "s.9", title: "Restitution of Conjugal Rights", remedy_note: "Decree directing spouse withdrawing without reasonable excuse to resume cohabitation." },
    ActProvision { act: "HMA 1955", section: "s.13", title: "Contested Divorce", remedy_note: "Grounds: cruelty, desertion (2 yrs), adultery, unsoundness, conversion, renunciation." },
    ActProvision { act: "HMA 1955", section: "s.13B", title: "Mutual Consent Divorce", remedy_note: "1 yr separation; 6m cooling-off period (waivable per Amardeep Singh v. Harveen Kaur)." },
    ActProvision { act: "HMA 1955", section: "s.24 / s.25", title: "Maintenance Pendente Lite & Permanent Alimony", remedy_note: "Interim support during proceedings + permanent alimony at/after decree." },
    ActProvision { act: "DV Act 2005", section: "s.12", title: "Application to Magistrate", remedy_note: "Domestic incident report; seek Protection (s.18), Residence (s.19), Monetary (s.20), Custody (s.21)." },
    ActProvision { act: "DV Act 2005", section: "s.23", title: "Interim & Ex-Parte Relief", remedy_note: "Urgent interim orders based on affidavit before final adjudication." },
    ActProvision { act: "Specific Relief Act", section: "s.10 / s.14", title: "Specific Performance of Contract", remedy_note: "Now mandatory rule subject to exceptions under 2018 Amendment Act." },
    ActProvision { act: "Specific Relief Act", section: "s.34", title: "Declaratory Decree", remedy_note: "Proviso bars bare declaration where plaintiff omits available further relief (e.g. possession)." },
    ActProvision { act: "Specific Relief Act", section: "s.38 / s.39", title: "Perpetual & Mandatory Injunction", remedy_note: "Permanent restraint or direction to undo wrongful act." },
    ActProvision { act: "Transfer of Property Act", section: "s.53A", title: "Part Performance", remedy_note: "Shield for transferee in possession; registered contract mandatory after 2001 amendment." },
    ActProvision { act: "Transfer of Property Act", section: "s.54", title: "Sale of Immovable Property", remedy_note: "Value >= Rs. 100 requires registered sale deed (agreement to sell creates no title)." },
    ActProvision { act: "Transfer of Property Act", section: "s.106", title: "Quit Notice (Lease Termination)", remedy_note: "15 days notice for monthly lease; 6 months for agricultural/manufacturing lease." },
    ActProvision { act: "Registration Act", section: "s.17 / s.49", title: "Compulsory Registration", remedy_note: "Unregistered compulsorily registrable document inadmissible to prove title (collateral purpose allowed)." },
    ActProvision { act: "Consumer Protection 2019", section: "s.35 / s.69", title: "Consumer Complaint & Limitation", remedy_note: "File within 2 years of cause of action; District Commission up to Rs. 50 lakh." },
    ActProvision { act: "Arbitration Act 1996", section: "s.9", title: "Interim Measures by Court", remedy_note: "Preservation of assets/injunction before, during, or post-award before enforcement." },
    ActProvision { act: "Arbitration Act 1996", section: "s.11", title: "Appointment of Arbitrator", remedy_note: "High Court / SC appoints arbitrator if parties fail to agree." },
    ActProvision { act: "Arbitration Act 1996", section: "s.34", title: "Set Aside Arbitral Award", remedy_note: "3 months + max 30 days grace (strictly non-extendable beyond 120d)." },
    ActProvision { act: "Motor Vehicles Act", section: "s.166", title: "MACT Claim Petition", remedy_note: "Compensation for motor accident death/injury; verify statutory filing period amendments." },
    ActProvision { act: "RTI Act 2005", section: "s.6 / s.19", title: "Information Request & Appeals", remedy_note: "PIO replies in 30d (48h life/liberty); 1st Appeal 30d; 2nd Appeal 90d." },
    ActProvision { act: "IBC 2016", section: "s.7 / s.9", title: "CIRP Application (NCLT)", remedy_note: "Minimum default threshold Rs. 1 Crore; Form 1 (Financial) or Form 5 after s.8 demand notice (Operational)." },
];

pub fn search_acts_json(query: &str) -> String {
    let q = query.trim().to_lowercase();
    let mut out = String::from("[");
    let mut first = true;
    for p in PROVISIONS {
        if !q.is_empty() {
            let hit = p.act.to_lowercase().contains(&q)
                || p.section.to_lowercase().contains(&q)
                || p.title.to_lowercase().contains(&q)
                || p.remedy_note.to_lowercase().contains(&q);
            if !hit { continue; }
        }
        if !first { out.push(','); }
        first = false;
        out.push_str(&format!(
            "{{\"act\":{},\"section\":{},\"title\":{},\"note\":{}}}",
            json_escape(p.act),
            json_escape(p.section),
            json_escape(p.title),
            json_escape(p.remedy_note),
        ));
    }
    out.push(']');
    out
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn finds_ni_act_and_arbitration_s34() {
        assert!(search_acts_json("143A").contains("20%"));
        assert!(search_acts_json("arbitral award").contains("s.34"));
    }
}
