//! Offline Case Conflict-of-Interest Checker.
//! Normalizes advocate/party names (strips honorifics like Shri, Smt., M/s., Mr., Adv.),
//! matches phone last-10-digits and computes token + edit-distance similarity.

use std::collections::HashSet;

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct ConflictCandidate<'a> {
    pub entity_type: &'a str, // "CLIENT" | "CASE"
    pub id: i64,
    pub display_name: &'a str,
    pub phone: &'a str,
    pub context_label: &'a str,
}

#[derive(Debug, Clone, PartialEq)]
pub struct ConflictMatch {
    pub entity_type: String,
    pub id: i64,
    pub display_name: String,
    pub context_label: String,
    pub severity: String, // "HIGH" | "MEDIUM"
    pub reason: String,
    pub score: f64,
}

fn normalize_name(raw: &str) -> String {
    let lower = raw.to_lowercase();
    const STRIP: &[&str] = &[
        "mr", "mrs", "ms", "miss", "dr", "shri", "smt", "kumari", "adv", "advocate",
        "m/s", "messrs", "hon", "late", "mohd", "md", "s/o", "w/o", "d/o",
    ];
    lower
        .split(|c: char| !c.is_alphanumeric() && !crate::is_devanagari_combining_mark(c))
        .filter(|tok| !tok.is_empty() && !STRIP.contains(tok))
        .collect::<Vec<_>>()
        .join(" ")
}

fn last10_digits(phone: &str) -> String {
    let digits: String = crate::normalize_digits(phone)
        .chars()
        .filter(|c| c.is_ascii_digit())
        .collect();
    if digits.len() >= 10 {
        digits[digits.len() - 10..].to_string()
    } else {
        digits
    }
}

fn levenshtein(a: &str, b: &str) -> usize {
    let av: Vec<char> = a.chars().collect();
    let bv: Vec<char> = b.chars().collect();
    let m = av.len();
    let n = bv.len();
    if m == 0 {
        return n;
    }
    if n == 0 {
        return m;
    }
    let mut prev: Vec<usize> = (0..=n).collect();
    let mut cur = vec![0usize; n + 1];
    for i in 1..=m {
        cur[0] = i;
        for j in 1..=n {
            let cost = if av[i - 1] == bv[j - 1] { 0 } else { 1 };
            cur[j] = (prev[j] + 1).min(cur[j - 1] + 1).min(prev[j - 1] + cost);
        }
        std::mem::swap(&mut prev, &mut cur);
    }
    prev[n]
}

fn name_similarity(norm_a: &str, norm_b: &str) -> f64 {
    if norm_a.is_empty() || norm_b.is_empty() {
        return 0.0;
    }
    if norm_a == norm_b {
        return 1.0;
    }
    let set_a: HashSet<&str> = norm_a.split_whitespace().collect();
    let set_b: HashSet<&str> = norm_b.split_whitespace().collect();
    let inter = set_a.intersection(&set_b).count() as f64;
    let union = set_a.union(&set_b).count().max(1) as f64;
    let jaccard = inter / union;

    let max_len = norm_a.chars().count().max(norm_b.chars().count()).max(1) as f64;
    let edit_sim = 1.0 - (levenshtein(norm_a, norm_b) as f64 / max_len);

    // Substring containment bonus only when shorter side has >= 5 chars
    let contain = if (norm_a.chars().count() >= 5 && norm_b.contains(norm_a))
        || (norm_b.chars().count() >= 5 && norm_a.contains(norm_b))
    {
        0.78
    } else {
        0.0
    };

    jaccard.max(edit_sim).max(contain)
}

pub fn check_conflicts(
    query_name: &str,
    query_phone: &str,
    candidates: &[ConflictCandidate<'_>],
) -> Vec<ConflictMatch> {
    let q_norm = normalize_name(query_name);
    let q_phone = last10_digits(query_phone);
    if q_norm.chars().count() < 3 && q_phone.len() < 10 {
        return Vec::new();
    }

    let mut matches = Vec::new();
    for c in candidates {
        let c_phone = last10_digits(c.phone);
        let phone_match = q_phone.len() == 10 && c_phone == q_phone;

        let c_norm = normalize_name(c.display_name);
        let sim = if q_norm.chars().count() >= 3 {
            name_similarity(&q_norm, &c_norm)
        } else {
            0.0
        };

        if phone_match || sim >= 0.68 {
            let (severity, reason, score) = if phone_match {
                ("HIGH", "Exact phone number match".to_string(), 1.0)
            } else if sim >= 0.88 {
                ("HIGH", format!("Strong name match ({}%)", (sim * 100.0).round() as i32), sim)
            } else {
                ("MEDIUM", format!("Possible name match ({}%)", (sim * 100.0).round() as i32), sim)
            };
            matches.push(ConflictMatch {
                entity_type: c.entity_type.to_string(),
                id: c.id,
                display_name: c.display_name.to_string(),
                context_label: c.context_label.to_string(),
                severity: severity.to_string(),
                reason,
                score,
            });
        }
    }

    matches.sort_by(|a, b| b.score.partial_cmp(&a.score).unwrap_or(std::cmp::Ordering::Equal));
    matches.truncate(20);
    matches
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn detects_fuzzy_name_and_phone_conflicts() {
        let list = vec![
            ConflictCandidate { entity_type: "CLIENT", id: 1, display_name: "Shri Ramesh Kumar", phone: "+91 9876543210", context_label: "Existing Client" },
            ConflictCandidate { entity_type: "CLIENT", id: 2, display_name: "Sita Devi", phone: "9111122222", context_label: "Existing Client" },
        ];
        let hits = check_conflicts("Mr. Rames Kumar", "", &list);
        assert_eq!(hits.len(), 1);
        assert_eq!(hits[0].id, 1);
        assert_eq!(hits[0].severity, "HIGH");

        let ph_hits = check_conflicts("Unrelated Name", "09876543210", &list);
        assert_eq!(ph_hits.len(), 1);
        assert_eq!(ph_hits[0].reason, "Exact phone number match");
    }
}
