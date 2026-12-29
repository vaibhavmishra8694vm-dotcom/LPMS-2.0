//! Offline BNSS 2023 vs CrPC 1973 procedural milestones, statutory timelines, and remedies.

use crate::json_escape;

pub struct ProcedureRef {
    pub stage: &'static str,
    pub bnss: &'static str,
    pub crpc: &'static str,
    pub timeline: &'static str,
    pub summary: &'static str,
}

pub const PROCEDURES: &[ProcedureRef] = &[
    ProcedureRef { stage: "Zero FIR / e-FIR Registration", bnss: "s.173(1)-(2)", crpc: "s.154", timeline: "Immediate (e-FIR signed in 3 days)", summary: "Information of cognizable offence recorded at any police station regardless of territorial jurisdiction." },
    ProcedureRef { stage: "Preliminary Enquiry (3-7 yr offences)", bnss: "s.173(3)", crpc: "New", timeline: "Within 14 days (DSP permission)", summary: "Optional preliminary enquiry to verify prima facie case for offences punishable 3 to less than 7 years." },
    ProcedureRef { stage: "Arrest & Notice of Appearance", bnss: "s.35(3)", crpc: "s.41A", timeline: "Prior notice for <=7 yr offences", summary: "Arnesh Kumar principle codified: issue appearance notice instead of mechanical arrest unless necessary." },
    ProcedureRef { stage: "Production before Magistrate", bnss: "s.58", crpc: "s.57", timeline: "Within 24 hours (excl. journey)", summary: "Constitutional mandate (Art. 22) prohibiting police custody beyond 24 hours without Magistrate order." },
    ProcedureRef { stage: "Police / Judicial Custody Remand", bnss: "s.187", crpc: "s.167", timeline: "15d PC (in 40/60d) | Default bail 60/90d", summary: "Default/statutory bail accrues if chargesheet not filed within 60 days (<10 yr) or 90 days (>=10 yr/life/death)." },
    ProcedureRef { stage: "Police Investigation Report / Chargesheet", bnss: "s.193", crpc: "s.173", timeline: "60/90 days (90d+ for complex)", summary: "Final report with witness statements, seizure memos, electronic evidence; progress update to informant within 90 days." },
    ProcedureRef { stage: "Magistrate Complaint / 156(3) Direction", bnss: "s.175(3)", crpc: "s.156(3)", timeline: "After SP approach + affidavit", summary: "Affidavit required showing prior written complaint to SP; court considers police submissions before ordering FIR." },
    ProcedureRef { stage: "Cognizance of Offence by Magistrate", bnss: "s.210", crpc: "s.190", timeline: "Upon complaint, report, or info", summary: "Magistrate hears accused before taking cognizance on private complaint (s.223 BNSS)." },
    ProcedureRef { stage: "Supply of Copies to Accused", bnss: "s.230", crpc: "s.207", timeline: "Within 14 days of production", summary: "Free supply of FIR, police report, statements, and electronic records (may be furnished digitally)." },
    ProcedureRef { stage: "Committal to Court of Session", bnss: "s.232", crpc: "s.209", timeline: "Within 90 days (max 180d)", summary: "Offences exclusively triable by Court of Session committed promptly after supplying copies." },
    ProcedureRef { stage: "Discharge Application (Sessions)", bnss: "s.250", crpc: "s.227", timeline: "Within 60 days of committal", summary: "Accused seeks discharge if record shows no sufficient ground for proceeding." },
    ProcedureRef { stage: "Framing of Charge (Sessions)", bnss: "s.251", crpc: "s.228", timeline: "Within 60 days from first hearing on charge", summary: "Formal charge read over and explained to accused; plea recorded." },
    ProcedureRef { stage: "Trial in Absentia (Proclaimed Offender)", bnss: "s.356", crpc: "New", timeline: "After 90 days of framing charge", summary: "Enables inquiry, trial, and judgment against absconding proclaimed offenders after due safeguards." },
    ProcedureRef { stage: "Admission/Denial of Documents", bnss: "s.330", crpc: "s.294", timeline: "Within 30 days of supply", summary: "Streamlines trial by dispensing formal proof of admitted genuine documents." },
    ProcedureRef { stage: "Examination of Accused", bnss: "s.351", crpc: "s.313", timeline: "After prosecution evidence closes", summary: "Opportunity for accused to personally explain incriminating circumstances on record." },
    ProcedureRef { stage: "Pronouncement of Judgment", bnss: "s.258", crpc: "s.235", timeline: "Within 30 days (ext. 45d)", summary: "Judgment after arguments; copy uploaded online within 7 days (s.392 BNSS)." },
    ProcedureRef { stage: "Maximum Detention of Undertrial", bnss: "s.479", crpc: "s.436A", timeline: "1/2 max term (1/3 first-time offender)", summary: "First-time undertrial eligible for bail after serving 1/3rd of maximum sentence (except life/death)." },
    ProcedureRef { stage: "Regular Bail", bnss: "s.480 / s.483", crpc: "s.437 / s.439", timeline: "No statutory bar", summary: "Bail before Magistrate (s.480) or Court of Session / High Court (s.483)." },
    ProcedureRef { stage: "Anticipatory Bail", bnss: "s.482", crpc: "s.438", timeline: "Pre-arrest", summary: "Direction for release on bail in event of arrest by Court of Session or High Court." },
    ProcedureRef { stage: "Compounding of Offences", bnss: "s.359", crpc: "s.320", timeline: "Before final judgment", summary: "Enumerates offences compoundable directly by victim or with court permission." },
    ProcedureRef { stage: "Inherent Powers / Quashing of FIR", bnss: "s.528", crpc: "s.482", timeline: "No fixed limitation", summary: "High Court inherent power to prevent abuse of process or secure ends of justice (Bhajan Lal guidelines)." },
    ProcedureRef { stage: "Maintenance Order", bnss: "s.144", crpc: "s.125", timeline: "Interim application disposed in 60d", summary: "Maintenance for wife, children, and parents unable to maintain themselves." },
    ProcedureRef { stage: "Conditional Order for Public Nuisance", bnss: "s.152", crpc: "s.133", timeline: "Summary proceedings", summary: "District/Sub-Divisional Magistrate power to remove public nuisance or unlawful obstruction." },
    ProcedureRef { stage: "Urgent Order in Apprehended Danger", bnss: "s.163", crpc: "s.144", timeline: "Max 2 months (ext. 6m by State)", summary: "Prohibitory order in urgent cases of nuisance or apprehended danger." },
    ProcedureRef { stage: "Land/Water Possession Dispute", bnss: "s.164", crpc: "s.145", timeline: "Summary possession status", summary: "Executive Magistrate determines actual possession where dispute threatens breach of peace." },
    ProcedureRef { stage: "Plea Bargaining", bnss: "s.289-s.300", crpc: "s.265A-265L", timeline: "Apply within 30 days of framing charge", summary: "Available for offences punishable up to 7 years (excl. socio-economic/women/children offences)." },
    ProcedureRef { stage: "Victim Compensation Scheme", bnss: "s.396", crpc: "s.357A", timeline: "Post-trial or interim", summary: "State compensation routed through DLSA/SLSA for rehabilitation of victims." },
];

pub fn search_procedures_json(query: &str) -> String {
    let q = query.trim().to_lowercase();
    let mut out = String::from("[");
    let mut first = true;
    for p in PROCEDURES {
        if !q.is_empty() {
            let hit = p.stage.to_lowercase().contains(&q)
                || p.bnss.to_lowercase().contains(&q)
                || p.crpc.to_lowercase().contains(&q)
                || p.timeline.to_lowercase().contains(&q)
                || p.summary.to_lowercase().contains(&q);
            if !hit {
                continue;
            }
        }
        if !first { out.push(','); }
        first = false;
        out.push_str(&format!(
            "{{\"stage\":{},\"bnss\":{},\"crpc\":{},\"timeline\":{},\"summary\":{}}}",
            json_escape(p.stage),
            json_escape(p.bnss),
            json_escape(p.crpc),
            json_escape(p.timeline),
            json_escape(p.summary),
        ));
    }
    out.push(']');
    out
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn finds_remand_and_quashing() {
        assert!(search_procedures_json("187").contains("Default bail"));
        assert!(search_procedures_json("482").contains("s.528"));
    }
}
