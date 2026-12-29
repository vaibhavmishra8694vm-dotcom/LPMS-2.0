//! Offline Code of Civil Procedure, 1908 (CPC) Orders I–LI & key Rules quick reference.

use crate::json_escape;

pub struct CpcOrderRef {
    pub order: &'static str,
    pub title: &'static str,
    pub key_rules: &'static str,
    pub practice_note: &'static str,
}

pub const CPC_ORDERS: &[CpcOrderRef] = &[
    CpcOrderRef { order: "Order I", title: "Parties to Suits", key_rules: "R.8 (Representative suit), R.10(2) (Add/strike party)", practice_note: "Joinder, misjoinder & non-joinder of necessary/proper parties." },
    CpcOrderRef { order: "Order II", title: "Frame of Suit", key_rules: "R.2 (Suit to include whole claim)", practice_note: "Omission to sue for part of claim bars subsequent suit without leave." },
    CpcOrderRef { order: "Order III", title: "Recognised Agents and Pleaders", key_rules: "R.4 (Appointment of pleader / Vakalatnama)", practice_note: "Governs advocate authority, appearance, and withdrawal." },
    CpcOrderRef { order: "Order IV", title: "Institution of Suits", key_rules: "R.1 (Suit commenced by plaint)", practice_note: "Plaint presented in duplicate with required particulars." },
    CpcOrderRef { order: "Order V", title: "Issue and Service of Summons", key_rules: "R.9 (Court/courier), R.20 (Substituted service)", practice_note: "Publication in newspaper when defendant avoids service." },
    CpcOrderRef { order: "Order VI", title: "Pleadings Generally", key_rules: "R.17 (Amendment of pleadings)", practice_note: "Due diligence threshold after commencement of trial." },
    CpcOrderRef { order: "Order VII", title: "Plaint", key_rules: "R.10 (Return), R.11 (Rejection), R.14 (Documents)", practice_note: "R.11 tests bar by law, limitation, court fee, or no cause of action on plaint alone." },
    CpcOrderRef { order: "Order VIII", title: "Written Statement, Set-Off & Counter-Claim", key_rules: "R.1 (30/90 days; Commercial 120 strict), R.6A (Counter-claim)", practice_note: "Forfeiture rules differ strictly in Commercial Suits." },
    CpcOrderRef { order: "Order IX", title: "Appearance of Parties & Consequence of Non-Appearance", key_rules: "R.4/R.9 (Restoration), R.7, R.13 (Set aside ex-parte decree)", practice_note: "Show sufficient cause for non-appearance; 30 days under Art. 123." },
    CpcOrderRef { order: "Order XI", title: "Discovery and Inspection", key_rules: "R.1 (Interrogatories), R.14 (Production of documents)", practice_note: "Compels disclosure of relevant documents in opposite party's possession." },
    CpcOrderRef { order: "Order XII", title: "Admissions", key_rules: "R.6 (Judgment on admissions)", practice_note: "Clear, unequivocal admission entitles decree without full trial." },
    CpcOrderRef { order: "Order XIV", title: "Settlement of Issues", key_rules: "R.1 (Framing issues), R.2 (Preliminary issue), R.5 (Amend issues)", practice_note: "Court frames issues of fact and law from pleadings." },
    CpcOrderRef { order: "Order XVI", title: "Summoning & Attendance of Witnesses", key_rules: "R.1 (List of witnesses within 15 days)", practice_note: "Deposit diet money & process fee for court summons." },
    CpcOrderRef { order: "Order XVII", title: "Adjournments", key_rules: "R.1 (Max 3 adjournments proviso)", practice_note: "Courts may impose costs for adjournments." },
    CpcOrderRef { order: "Order XVIII", title: "Hearing of the Suit & Examination of Witnesses", key_rules: "R.4 (Evidence by affidavit), R.17 (Recall witness)", practice_note: "Cross-examination follows examination-in-chief affidavit." },
    CpcOrderRef { order: "Order XX", title: "Judgment and Decree", key_rules: "R.1 (Pronouncement), R.6 (Contents of decree), R.12 (Mesne profits)", practice_note: "Decree must agree with judgment." },
    CpcOrderRef { order: "Order XXI", title: "Execution of Decrees & Orders", key_rules: "R.11 (Application), R.22 (Notice), R.54 (Attachment), R.97 (Resistance)", practice_note: "Governs attachment, sale, arrest, and possession delivery." },
    CpcOrderRef { order: "Order XXII", title: "Death, Marriage & Insolvency of Parties", key_rules: "R.3/R.4 (Substitution of LRs — 90 days), R.9 (Set aside abatement)", practice_note: "Failure to bring LRs on record abates suit." },
    CpcOrderRef { order: "Order XXIII", title: "Withdrawal & Adjustment of Suits", key_rules: "R.1 (Withdrawal), R.3 (Lawful compromise decree)", practice_note: "Signed written compromise required for consent decree." },
    CpcOrderRef { order: "Order XXVI", title: "Commissions", key_rules: "R.1 (Examine witness), R.9 (Local investigation / Amin)", practice_note: "Used for site inspection, demarcation, and accounts." },
    CpcOrderRef { order: "Order XXXII", title: "Suits by or against Minors", key_rules: "R.1 (Next friend), R.3 (Guardian ad litem), R.7 (Compromise leave)", practice_note: "Court permission mandatory for minor compromise." },
    CpcOrderRef { order: "Order XXXVII", title: "Summary Procedure", key_rules: "R.1-R.3 (Leave to defend within 10 days)", practice_note: "Applies to bills, hundis, promissory notes & written contracts." },
    CpcOrderRef { order: "Order XXXVIII", title: "Arrest & Attachment Before Judgment", key_rules: "R.5 (Attachment before judgment)", practice_note: "Extraordinary relief when defendant is disposing property to defeat decree." },
    CpcOrderRef { order: "Order XXXIX", title: "Temporary Injunctions & Interlocutory Orders", key_rules: "R.1 & R.2 (Injunction), R.2A (Breach/contempt), R.3 (Ex-parte notice)", practice_note: "Three tests: prima facie case, balance of convenience, irreparable injury." },
    CpcOrderRef { order: "Order XL", title: "Appointment of Receivers", key_rules: "R.1 (Receiver for preservation of property)", practice_note: "Harsh remedy applied cautiously when property is in danger of waste." },
    CpcOrderRef { order: "Order XLI", title: "Appeals from Original Decrees", key_rules: "R.1 (Memo), R.5 (Stay of execution), R.27 (Additional evidence)", practice_note: "First appeal lies on both facts and law." },
    CpcOrderRef { order: "Order XLIII", title: "Appeals from Orders", key_rules: "R.1 (Appealable orders incl. O.39 R.1-2, O.9 R.13, O.7 R.10)", practice_note: "Misc. civil appeal from listed interlocutory orders." },
    CpcOrderRef { order: "Order XLVII", title: "Review", key_rules: "R.1 (Discovery of new matter or error apparent on face of record)", practice_note: "Not a rehearing in disguise; 30 days under Art. 124." },
];

pub fn search_cpc_orders_json(query: &str) -> String {
    let q = query.trim().to_lowercase();
    let mut out = String::from("[");
    let mut first = true;
    for r in CPC_ORDERS {
        if !q.is_empty() {
            let hit = r.order.to_lowercase().contains(&q)
                || r.title.to_lowercase().contains(&q)
                || r.key_rules.to_lowercase().contains(&q)
                || r.practice_note.to_lowercase().contains(&q);
            if !hit {
                continue;
            }
        }
        if !first {
            out.push(',');
        }
        first = false;
        out.push_str(&format!(
            "{{\"order\":{},\"title\":{},\"keyRules\":{},\"note\":{}}}",
            json_escape(r.order),
            json_escape(r.title),
            json_escape(r.key_rules),
            json_escape(r.practice_note),
        ));
    }
    out.push(']');
    out
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn searches_cpc_order_39_and_7_11() {
        assert!(search_cpc_orders_json("injunction").contains("Order XXXIX"));
        assert!(search_cpc_orders_json("rejection").contains("Order VII"));
    }
}
