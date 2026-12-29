//! Indian legal drafting template library (EN & HI) ported & expanded from `DraftTemplates.kt`.

use crate::json_escape;

pub const HEADER_NOTE: &str = "Template skeleton. Review and adapt before use.";

pub struct DraftTemplateSpec {
    pub id: &'static str,
    pub subtitle: &'static str,
    pub default_title: &'static str,
    pub skeleton: &'static str,
}

pub const TEMPLATES: &[DraftTemplateSpec] = &[
    DraftTemplateSpec {
        id: "Blank",
        subtitle: "Start from a clean page",
        default_title: "Untitled Draft",
        skeleton: "Template skeleton. Review and adapt before use.\n\nDate: {{date}}\nPlace: {{place}}\n\n1. ",
    },
    DraftTemplateSpec {
        id: "Legal Notice",
        subtitle: "Sender, addressee, numbered facts & demand",
        default_title: "Legal Notice",
        skeleton: "Template skeleton. Review and adapt before use.\n\nLEGAL NOTICE\n\nDate: {{date}}\nRef: {{case_number}}\n\nTo,\n{{opposite_party}}\n\nFrom,\n{{advocate_name}}\nEnrolment No.: {{enrolment_no}}\n{{office_address}}\n\nUnder instructions from my client:\n{{client_name}}\n{{client_address}}\n\nSubject: {{subject}}\n\nSir / Madam,\n\n1. [Brief background / relationship between parties]\n\n2. [Key facts and dates]\n\n3. [Default / breach / grievance]\n\n4. [Specific demand and compliance period — e.g. 15 / 30 days]\n\n5. [Consequence of non-compliance]\n\nYours faithfully,\n{{advocate_name}}\nPlace: {{place}}",
    },
    DraftTemplateSpec {
        id: "Reply to Notice",
        subtitle: "Reference to notice, preliminary & para-wise reply",
        default_title: "Reply to Legal Notice",
        skeleton: "Template skeleton. Review and adapt before use.\n\nREPLY TO LEGAL NOTICE\n\nDate: {{date}}\nRef: {{case_number}}\n\nTo,\n{{opposite_party}}\n\nFrom,\n{{advocate_name}}\nEnrolment No.: {{enrolment_no}}\n{{office_address}}\n\nOn behalf of my client:\n{{client_name}}\n{{client_address}}\n\nSubject: Reply to notice dated {{notice_date}}\n\nSir / Madam,\n\nPreliminary Objections:\n1. [Preliminary objection / denial]\n\nPara-wise Reply:\n2. [Reply to paragraph 1]\n\n3. [Reply to paragraph 2]\n\n4. [Closing stand / request to withdraw notice]\n\nYours faithfully,\n{{advocate_name}}\nPlace: {{place}}",
    },
    DraftTemplateSpec {
        id: "Vakalatnama",
        subtitle: "Authority to appear before Hon'ble Court",
        default_title: "Vakalatnama",
        skeleton: "Template skeleton. Review and adapt before use.\n\nIN THE COURT OF {{court}}\n\nCase No.: {{case_number}}\n{{petitioner}}  Versus  {{respondent}}\n\nVAKALATNAMA\n\nI/We, {{client_name}}, do hereby appoint and retain {{advocate_name}}, Advocate (Enrolment No.: {{enrolment_no}}), Office: {{office_address}}, to appear, act, plead, and prosecute/defend the above matter on my/our behalf.\n\nAccepted by:\n{{advocate_name}}\n\nClient Signature: ___________________\nDate: {{date}}\nPlace: {{place}}",
    },
    DraftTemplateSpec {
        id: "NI 138 Notice",
        subtitle: "Statutory 15-day demand notice for cheque bounce",
        default_title: "Notice u/s 138 NI Act",
        skeleton: "Template skeleton. Review and adapt before use.\n\nSTATUTORY DEMAND NOTICE UNDER SECTION 138(b), NEGOTIABLE INSTRUMENTS ACT, 1881\n\nDate: {{date}}\n\nTo,\n{{opposite_party}}\n\nFrom,\n{{advocate_name}}\nEnrolment No.: {{enrolment_no}}\n{{office_address}}\n\n1. That my client {{client_name}} and you had a legally enforceable debt/liability of Rs. [AMOUNT].\n\n2. That in discharge of the said liability, you issued Cheque No. [CHEQUE_NO] dated [CHEQUE_DATE] drawn on [BANK_NAME] for Rs. [AMOUNT].\n\n3. That on presentation, the said cheque was returned dishonoured vide return memo dated [MEMO_DATE] with remark '[REASON]'.\n\n4. That you are hereby called upon to pay the cheque amount of Rs. [AMOUNT] within 15 days from receipt of this notice, failing which criminal prosecution u/s 138 NI Act shall be initiated.\n\nYours faithfully,\n{{advocate_name}}",
    },
    DraftTemplateSpec {
        id: "Bail Application",
        subtitle: "Regular bail u/s 480 / 483 BNSS (437 / 439 CrPC)",
        default_title: "Regular Bail Application",
        skeleton: "Template skeleton. Review and adapt before use.\n\nIN THE COURT OF {{court}}\n\nBail Application No.: {{case_number}}\n{{petitioner}}  Versus  {{respondent}}\n\nFIR No.: [FIR_NO]  |  PS: [POLICE_STATION]  |  Sections: [SECTIONS]\n\nAPPLICATION FOR REGULAR BAIL U/S 480/483 BNSS\n\n1. That the applicant is innocent and has been falsely implicated in the present case.\n\n2. That the applicant has been in judicial custody since [ARREST_DATE].\n\n3. That investigation is complete / no further custodial interrogation is required.\n\n4. That the applicant has deep roots in society and undertakes to abide by all bail conditions.\n\nPRAYER:\nIt is respectfully prayed that the applicant be enlarged on regular bail.\n\nCounsel:\n{{advocate_name}}\nDate: {{date}}",
    },
    DraftTemplateSpec {
        id: "Anticipatory Bail",
        subtitle: "Pre-arrest bail u/s 482 BNSS (438 CrPC)",
        default_title: "Anticipatory Bail Application",
        skeleton: "Template skeleton. Review and adapt before use.\n\nIN THE COURT OF {{court}}\n\nAPPLICATION FOR ANTICIPATORY BAIL U/S 482 BNSS (438 CrPC)\n\nFIR No.: [FIR_NO]  |  PS: [POLICE_STATION]  |  Sections: [SECTIONS]\nApplicant: {{client_name}}\n\n1. That the applicant apprehends arrest in connection with the above-noted FIR.\n\n2. That the allegations are civil in nature / motivated and custodial interrogation is unnecessary.\n\n3. That the applicant is ready and willing to join investigation as and when directed.\n\n4. That the applicant has no criminal antecedents and undertakes not to tamper with evidence.\n\nPRAYER:\nGrant anticipatory bail to the applicant in the event of arrest.\n\nDate: {{date}}\n{{advocate_name}}",
    },
    DraftTemplateSpec {
        id: "Civil Plaint",
        subtitle: "Suit valuation, cause of action, relief & verification",
        default_title: "Civil Plaint",
        skeleton: "Template skeleton. Review and adapt before use.\n\nIN THE COURT OF {{court}}\n\nCivil Suit No.: {{case_number}}\n{{petitioner}} ... Plaintiff\nVERSUS\n{{respondent}} ... Defendant\n\nSUIT FOR [DECLARATION / RECOVERY / INJUNCTION]\n\n1. Description of parties.\n\n2. Brief material facts giving rise to the suit.\n\n3. Cause of Action: Arose on [DATE] at [PLACE] and is continuing.\n\n4. Jurisdiction & Limitation: Suit is within territorial/pecuniary jurisdiction and within limitation.\n\n5. Valuation & Court Fee: Valued at Rs. [AMOUNT]; court fee of Rs. [FEE] affixed.\n\nPRAYER:\nPass decree for [RELIEF] with costs and interest.\n\nVERIFICATION:\nVerified at {{place}} on {{date}}.\n\nPlaintiff / Counsel: {{advocate_name}}",
    },
    DraftTemplateSpec {
        id: "Written Statement",
        subtitle: "Preliminary objections & para-wise denial",
        default_title: "Written Statement",
        skeleton: "Template skeleton. Review and adapt before use.\n\nIN THE COURT OF {{court}}\n\nSuit No.: {{case_number}}\n{{petitioner}} ... Plaintiff\nVERSUS\n{{respondent}} ... Defendant\n\nWRITTEN STATEMENT ON BEHALF OF THE DEFENDANT\n\nPRELIMINARY OBJECTIONS:\n1. The suit is not maintainable in law or on facts.\n2. The suit is barred by limitation / non-joinder of necessary parties.\n\nPARA-WISE REPLY:\n3. Para 1 of the plaint is admitted / denied for want of knowledge.\n4. Para 2 of the plaint is specifically denied.\n\nPRAYER:\nDismiss the suit with exemplary costs.\n\nVERIFICATION:\nVerified at {{place}} on {{date}}.\nCounsel: {{advocate_name}}",
    },
    DraftTemplateSpec {
        id: "Interim Injunction",
        subtitle: "Order XXXIX Rule 1 & 2 CPC stay application",
        default_title: "Injunction Application O.39 R.1-2",
        skeleton: "Template skeleton. Review and adapt before use.\n\nIN THE COURT OF {{court}}\n\nAPPLICATION UNDER ORDER XXXIX RULE 1 & 2 READ WITH SECTION 151 CPC\n\nCase No.: {{case_number}}\n{{petitioner}}  Versus  {{respondent}}\n\n1. Prima Facie Case: The plaintiff has a strong prima facie case based on registered/revenue documents.\n\n2. Balance of Convenience: Lies wholly in favour of the plaintiff.\n\n3. Irreparable Injury: If status quo / injunction is refused, plaintiff shall suffer irreparable loss.\n\nPRAYER:\nRestrain the defendant from alienating/dispossessing the suit property pending disposal.\n\nDate: {{date}}\n{{advocate_name}}",
    },
    DraftTemplateSpec {
        id: "Affidavit",
        subtitle: "Sworn statement with deponent & verification",
        default_title: "Affidavit",
        skeleton: "Template skeleton. Review and adapt before use.\n\nIN THE COURT OF {{court}}\n\nCase No.: {{case_number}}\n{{petitioner}}  Versus  {{respondent}}\n\nAFFIDAVIT\n\nI, {{client_name}}, S/o / D/o / W/o [PARENT_NAME], aged [AGE] years, R/o {{client_address}}, do hereby solemnly affirm and state on oath as under:\n\n1. That I am the [PLAINTIFF/DEFENDANT/APPLICANT] and am well conversant with the facts.\n\n2. That the accompanying application has been drafted under my instructions and is true.\n\nDEPONENT\n\nVERIFICATION:\nVerified at {{place}} on {{date}} that contents are true and nothing material is concealed.\n\nDEPONENT",
    },
    DraftTemplateSpec {
        id: "Caveat Petition",
        subtitle: "Section 148A CPC pre-hearing notice",
        default_title: "Caveat u/s 148A CPC",
        skeleton: "Template skeleton. Review and adapt before use.\n\nIN THE COURT OF {{court}}\n\nCAVEAT PETITION UNDER SECTION 148A CPC\n\nCaveator: {{client_name}}\nExpected Applicant: {{opposite_party}}\n\n1. That the caveator apprehends institution of proceedings/interim application regarding [SUBJECT].\n\n2. That no ex-parte interim order be passed without prior notice and opportunity of hearing.\n\n3. Copy served on expected opposite party by registered post.\n\nDate: {{date}}\nCounsel: {{advocate_name}}",
    },
    DraftTemplateSpec {
        id: "RTI Application",
        subtitle: "Right to Information Act, 2005 request",
        default_title: "RTI Application",
        skeleton: "Template skeleton. Review and adapt before use.\n\nAPPLICATION UNDER SECTION 6(1), RIGHT TO INFORMATION ACT, 2005\n\nDate: {{date}}\n\nTo,\nThe Public Information Officer (PIO),\n[DEPARTMENT / OFFICE ADDRESS]\n\nApplicant: {{client_name}}\nAddress: {{client_address}}\n\nInformation Sought:\n1. Certified copy of [RECORD / ORDER].\n2. Action taken report on representation dated [DATE].\n3. File noting relating to the above.\n\nFee: Rs. 10/- enclosed via IPO/e-Receipt No. [NO].\n\nSignature: {{client_name}}",
    },
    DraftTemplateSpec {
        id: "Consumer Complaint",
        subtitle: "Consumer Protection Act, 2019 complaint",
        default_title: "Consumer Complaint",
        skeleton: "Template skeleton. Review and adapt before use.\n\nBEFORE THE DISTRICT CONSUMER DISPUTES REDRESSAL COMMISSION, {{place}}\n\nComplainant: {{client_name}}\nOpposite Party: {{opposite_party}}\n\nCOMPLAINT U/S 35, CONSUMER PROTECTION ACT, 2019\n\n1. Complainant purchased goods/availed service on [DATE] for Rs. [AMOUNT].\n\n2. Deficiency in service / unfair trade practice committed by Opposite Party.\n\n3. Prayer: Refund/replacement with interest, compensation of Rs. [COMP], and litigation costs.\n\nDate: {{date}}\nCounsel: {{advocate_name}}",
    },
    DraftTemplateSpec {
        id: "Compromise Deed",
        subtitle: "Mutual settlement u/o XXIII Rule 3 CPC",
        default_title: "Compromise / Settlement Deed",
        skeleton: "Template skeleton. Review and adapt before use.\n\nMEMORANDUM OF COMPROMISE / SETTLEMENT\n\nCase No.: {{case_number}}  |  Court: {{court}}\nFirst Party: {{petitioner}}\nSecond Party: {{respondent}}\n\n1. Parties have amicably resolved all disputes without coercion or undue influence.\n\n2. Terms of settlement: [INSERT TERMS / PAYMENT SCHEDULE].\n\n3. Both parties agree to withdraw/dispose of all pending cases upon compliance.\n\nDate: {{date}}\nFirst Party: ___________   Second Party: ___________\nCounsel: {{advocate_name}}",
    },
    DraftTemplateSpec {
        id: "Hindi Notice (नोटिस)",
        subtitle: "हिंदी विधिक नोटिस प्रारूप",
        default_title: "विधिक नोटिस",
        skeleton: "प्रारूप ढाँचा — उपयोग से पूर्व जाँच व संशोधन करें।\n\nविधिक नोटिस\n\nदिनांक: {{date}}\nसंदर्भ: {{case_number}}\n\nप्रति,\n{{opposite_party}}\n\nप्रेषक,\n{{advocate_name}}, अधिवक्ता\nपंजीकरण सं.: {{enrolment_no}}\n{{office_address}}\n\nमेरे मुवक्किल {{client_name}} के निर्देशानुसार आपको सूचित किया जाता है कि:\n1. [तथ्यों एवं संबंधों का विवरण]\n2. [चूक / विवाद का विवरण]\n3. [मांग एवं समय-सीमा — 15 दिवस]\n\nअनुपालन न करने पर माननीय न्यायालय में विधिक कार्यवाही की जाएगी।\n\nभवदीय,\n{{advocate_name}}",
    },
    DraftTemplateSpec {
        id: "Hindi Bail (जमानत)",
        subtitle: "जमानत प्रार्थना-पत्र प्रारूप (हिंदी)",
        default_title: "जमानत प्रार्थना-पत्र",
        skeleton: "प्रारूप ढाँचा — उपयोग से पूर्व जाँच व संशोधन करें।\n\nसमक्ष माननीय न्यायालय: {{court}}\n\nजमानत प्रार्थना-पत्र संख्या: {{case_number}}\n{{petitioner}}  बनाम  {{respondent}}\n\nप्रथम सूचना रिपोर्ट सं.: [FIR_NO] | थाना: [PS] | धाराएँ: [SECTIONS]\n\n1. प्रार्थी निर्दोष है एवं उसे झूठा फंसाया गया है।\n2. प्रार्थी दिनांक [DATE] से न्यायिक अभिरक्षा में निरुद्ध है।\n3. प्रार्थी माननीय न्यायालय की सभी शर्तों का पालन करने को तत्पर है।\n\nप्रार्थना: प्रार्थी को जमानत पर रिहा करने की कृपा करें।\n\nदिनांक: {{date}}\nअधिवक्ता: {{advocate_name}}",
    },
    DraftTemplateSpec {
        id: "Execution Petition",
        subtitle: "Order XXI CPC decree enforcement",
        default_title: "Execution Petition O.21",
        skeleton: "Template skeleton. Review and adapt before use.\n\nIN THE COURT OF {{court}}\n\nEXECUTION PETITION UNDER ORDER XXI RULE 11 CPC\n\nDecree Holder: {{petitioner}}\nJudgment Debtor: {{respondent}}\nDecree Date: [DECREE_DATE]  |  Suit No.: {{case_number}}\n\n1. Decretal Amount / Relief: Rs. [AMOUNT] with interest @ [RATE]% p.a.\n2. Previous execution/payment: None / Rs. [PAID].\n3. Mode of assistance sought: Attachment & sale of property / warrant.\n\nDate: {{date}}\nCounsel: {{advocate_name}}",
    },
];

pub fn list_templates_json() -> String {
    let mut out = String::from("[");
    for (i, t) in TEMPLATES.iter().enumerate() {
        if i > 0 {
            out.push(',');
        }
        out.push_str(&format!(
            "{{\"type\":{},\"subtitle\":{},\"defaultTitle\":{},\"skeleton\":{}}}",
            json_escape(t.id),
            json_escape(t.subtitle),
            json_escape(t.default_title),
            json_escape(t.skeleton)
        ));
    }
    out.push(']');
    out
}

pub fn get_template_skeleton(template_type: &str) -> &'static str {
    let needle = template_type.trim().to_lowercase();
    TEMPLATES
        .iter()
        .find(|t| t.id.to_lowercase() == needle)
        .map(|t| t.skeleton)
        .unwrap_or(TEMPLATES[0].skeleton)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn contains_english_and_hindi_templates() {
        let j = list_templates_json();
        assert!(j.contains("NI 138 Notice"));
        assert!(j.contains("विधिक नोटिस"));
        assert!(get_template_skeleton("Bail Application").contains("480/483 BNSS"));
    }
}
