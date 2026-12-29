//! Offline Limitation Act, 1963 Schedule quick reference (Suits, Appeals, Applications).

use crate::json_escape;

pub struct LimitationArticle {
    pub article: &'static str,
    pub category: &'static str,
    pub description: &'static str,
    pub period: &'static str,
    pub start_point: &'static str,
}

pub const SCHEDULE: &[LimitationArticle] = &[
    LimitationArticle { article: "Art. 1", category: "Suit", description: "Balance due on mutual, open and current account", period: "3 years", start_point: "Close of year of last admitted/proved item" },
    LimitationArticle { article: "Art. 14", category: "Suit", description: "Price of goods sold and delivered (no fixed credit)", period: "3 years", start_point: "Date of delivery of goods" },
    LimitationArticle { article: "Art. 19", category: "Suit", description: "Money payable for money lent", period: "3 years", start_point: "When loan is made" },
    LimitationArticle { article: "Art. 21", category: "Suit", description: "Money lent under agreement payable on demand", period: "3 years", start_point: "When loan is made" },
    LimitationArticle { article: "Art. 24", category: "Suit", description: "Money received by defendant for plaintiff's use", period: "3 years", start_point: "When money is received" },
    LimitationArticle { article: "Art. 31", category: "Suit", description: "Bill of exchange / promissory note (fixed time)", period: "3 years", start_point: "When bill or note falls due" },
    LimitationArticle { article: "Art. 52", category: "Suit", description: "Arrears of rent", period: "3 years", start_point: "When arrears become due" },
    LimitationArticle { article: "Art. 54", category: "Suit", description: "Specific performance of a contract", period: "3 years", start_point: "Date fixed for performance, or refusal notice" },
    LimitationArticle { article: "Art. 55", category: "Suit", description: "Compensation for breach of contract", period: "3 years", start_point: "When contract is broken" },
    LimitationArticle { article: "Art. 56", category: "Suit", description: "Declare forgery of registered instrument", period: "3 years", start_point: "When issue/registration becomes known" },
    LimitationArticle { article: "Art. 58", category: "Suit", description: "Any other declaration suit", period: "3 years", start_point: "When right to sue first accrues" },
    LimitationArticle { article: "Art. 59", category: "Suit", description: "Cancel or set aside instrument or decree", period: "3 years", start_point: "When facts first become known to plaintiff" },
    LimitationArticle { article: "Art. 60", category: "Suit", description: "Set aside transfer of ward's property by guardian", period: "3 years", start_point: "When ward attains majority" },
    LimitationArticle { article: "Art. 61(a)", category: "Suit", description: "Redeem or recover possession of mortgaged immovable property", period: "30 years", start_point: "When right to redeem accrues" },
    LimitationArticle { article: "Art. 62", category: "Suit", description: "Enforce payment of money secured by mortgage/charge", period: "12 years", start_point: "When money sued for becomes due" },
    LimitationArticle { article: "Art. 64", category: "Suit", description: "Possession based on previous possession (not title)", period: "12 years", start_point: "Date of dispossession" },
    LimitationArticle { article: "Art. 65", category: "Suit", description: "Possession of immovable property based on title", period: "12 years", start_point: "When possession of defendant becomes adverse" },
    LimitationArticle { article: "Art. 75", category: "Suit", description: "Compensation for libel / slander", period: "1 year", start_point: "When libel published / words spoken" },
    LimitationArticle { article: "Art. 74", category: "Suit", description: "Compensation for malicious prosecution", period: "1 year", start_point: "Acquittal or termination of prosecution" },
    LimitationArticle { article: "Art. 110", category: "Suit", description: "Exclude person from joint family property", period: "12 years", start_point: "When exclusion becomes known" },
    LimitationArticle { article: "Art. 112", category: "Suit", description: "Any suit by or on behalf of Central/State Government", period: "30 years", start_point: "Same as private suit" },
    LimitationArticle { article: "Art. 113", category: "Suit", description: "Residuary suit (no period provided elsewhere)", period: "3 years", start_point: "When right to sue accrues" },
    LimitationArticle { article: "Art. 114", category: "Appeal", description: "Criminal appeal from acquittal (CrPC/BNSS)", period: "90 days", start_point: "Date of order of acquittal" },
    LimitationArticle { article: "Art. 115(a)", category: "Appeal", description: "Criminal appeal from death sentence", period: "30 days", start_point: "Date of sentence" },
    LimitationArticle { article: "Art. 115(b)", category: "Appeal", description: "Criminal appeal from other sentence to HC / other court", period: "60 / 30 days", start_point: "Date of sentence or order" },
    LimitationArticle { article: "Art. 116(a)", category: "Appeal", description: "Civil appeal to High Court", period: "90 days", start_point: "Date of decree or order" },
    LimitationArticle { article: "Art. 116(b)", category: "Appeal", description: "Civil appeal to District/subordinate court", period: "30 days", start_point: "Date of decree or order" },
    LimitationArticle { article: "Art. 117", category: "Appeal", description: "Intra-court appeal from HC decree/order", period: "30 days", start_point: "Date of decree or order" },
    LimitationArticle { article: "Art. 120", category: "Application", description: "Substitute legal representatives of deceased party", period: "90 days", start_point: "Date of death of party" },
    LimitationArticle { article: "Art. 121", category: "Application", description: "Set aside abatement of suit/appeal", period: "60 days", start_point: "Date of abatement" },
    LimitationArticle { article: "Art. 122", category: "Application", description: "Restore suit/appeal dismissed for default", period: "30 days", start_point: "Date of dismissal" },
    LimitationArticle { article: "Art. 123", category: "Application", description: "Set aside ex-parte decree (O.9 R.13)", period: "30 days", start_point: "Date of decree (or knowledge if no summons)" },
    LimitationArticle { article: "Art. 124", category: "Application", description: "Review of judgment (other than SC)", period: "30 days", start_point: "Date of decree or order" },
    LimitationArticle { article: "Art. 131", category: "Application", description: "Revision petition (Civil / Criminal)", period: "90 days", start_point: "Date of decree, order, or sentence" },
    LimitationArticle { article: "Art. 133(a)", category: "Application", description: "Special Leave Petition (SLP) to SC — death sentence", period: "60 days", start_point: "Date of judgment/order" },
    LimitationArticle { article: "Art. 133(c)", category: "Application", description: "Special Leave Petition (SLP) to SC — other cases", period: "90 days", start_point: "Date of judgment/order" },
    LimitationArticle { article: "Art. 134", category: "Application", description: "Delivery of possession by auction purchaser", period: "1 year", start_point: "When sale becomes absolute" },
    LimitationArticle { article: "Art. 135", category: "Application", description: "Enforcement of mandatory injunction decree", period: "3 years", start_point: "Date of decree or fixed date" },
    LimitationArticle { article: "Art. 136", category: "Application", description: "Execution of any decree (other than mandatory injunction)", period: "12 years", start_point: "When decree becomes enforceable" },
    LimitationArticle { article: "Art. 137", category: "Application", description: "Residuary application (no period provided elsewhere)", period: "3 years", start_point: "When right to apply accrues" },
];

pub fn search_schedule_json(query: &str, category: &str) -> String {
    let q = query.trim().to_lowercase();
    let cat = category.trim().to_lowercase();
    let mut out = String::from("[");
    let mut first = true;
    for a in SCHEDULE {
        if !cat.is_empty() && cat != "all" && a.category.to_lowercase() != cat {
            continue;
        }
        if !q.is_empty() {
            let hit = a.article.to_lowercase().contains(&q)
                || a.description.to_lowercase().contains(&q)
                || a.period.to_lowercase().contains(&q)
                || a.start_point.to_lowercase().contains(&q);
            if !hit {
                continue;
            }
        }
        if !first {
            out.push(',');
        }
        first = false;
        out.push_str(&format!(
            "{{\"article\":{},\"category\":{},\"description\":{},\"period\":{},\"startPoint\":{}}}",
            json_escape(a.article),
            json_escape(a.category),
            json_escape(a.description),
            json_escape(a.period),
            json_escape(a.start_point),
        ));
    }
    out.push(']');
    out
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn finds_execution_and_specific_performance() {
        assert!(search_schedule_json("execution", "all").contains("Art. 136"));
        assert!(search_schedule_json("specific performance", "suit").contains("Art. 54"));
    }
}
