//! Chamber-wide advocate fee analytics computed in Rust from TSV rows.
//!
//! Input TSV line format: `caseId\tcaseNumber\tclientName\tkind\tamountRupees\tdate`
//! where `kind` is `AGREED_FEE`, `PAYMENT`, or `EXPENSE`.

use crate::json_escape;
use std::collections::BTreeMap;

#[derive(Default)]
struct CaseAcc {
    case_number: String,
    client_name: String,
    agreed: i64,
    received: i64,
    expenses: i64,
}

pub fn analyze_fees_json(entries_tsv: &str) -> String {
    let mut agreed_total: i64 = 0;
    let mut received_total: i64 = 0;
    let mut expenses_total: i64 = 0;
    let mut by_case: BTreeMap<String, CaseAcc> = BTreeMap::new();
    let mut by_month: BTreeMap<String, i64> = BTreeMap::new();

    for line in entries_tsv.lines() {
        let trimmed = line.trim();
        if trimmed.is_empty() {
            continue;
        }
        let cols: Vec<&str> = line.split('\t').collect();
        if cols.len() < 6 {
            continue;
        }
        let case_id = cols[0].trim();
        let case_no = cols[1].trim();
        let client_name = cols[2].trim();
        let kind = cols[3].trim();
        let amount: i64 = cols[4].trim().parse().unwrap_or(0).max(0);
        let date = cols[5].trim();

        let acc = by_case.entry(case_id.to_string()).or_insert_with(|| CaseAcc {
            case_number: if case_no.is_empty() { format!("Case #{case_id}") } else { case_no.to_string() },
            client_name: if client_name.is_empty() { "Unassigned".to_string() } else { client_name.to_string() },
            ..Default::default()
        });

        match kind {
            "AGREED_FEE" => {
                agreed_total = agreed_total.saturating_add(amount);
                acc.agreed = acc.agreed.saturating_add(amount);
            }
            "PAYMENT" => {
                received_total = received_total.saturating_add(amount);
                acc.received = acc.received.saturating_add(amount);
                if date.len() >= 7 && date.is_char_boundary(7) {
                    let ym = &date[..7];
                    *by_month.entry(ym.to_string()).or_insert(0) += amount;
                }
            }
            "EXPENSE" => {
                expenses_total = expenses_total.saturating_add(amount);
                acc.expenses = acc.expenses.saturating_add(amount);
            }
            _ => {}
        }
    }

    let balance_due = (agreed_total.saturating_add(expenses_total) - received_total).max(0);

    let mut overdue: Vec<(String, String, String, i64, i64, i64)> = by_case
        .into_iter()
        .filter_map(|(cid, acc)| {
            let due = (acc.agreed.saturating_add(acc.expenses) - acc.received).max(0);
            if due > 0 {
                Some((cid, acc.case_number, acc.client_name, acc.agreed + acc.expenses, acc.received, due))
            } else {
                None
            }
        })
        .collect();
    overdue.sort_by(|a, b| b.5.cmp(&a.5));

    let mut overdue_json = String::from("[");
    for (i, (cid, case_no, client, billed, paid, due)) in overdue.iter().enumerate() {
        if i > 0 {
            overdue_json.push(',');
        }
        overdue_json.push_str(&format!(
            "{{\"caseId\":{},\"caseNumber\":{},\"clientName\":{},\"billed\":{},\"received\":{},\"balanceDue\":{}}}",
            json_escape(cid),
            json_escape(case_no),
            json_escape(client),
            billed,
            paid,
            due
        ));
    }
    overdue_json.push(']');

    let mut months: Vec<(&String, &i64)> = by_month.iter().rev().take(6).collect();
    months.reverse();
    let mut monthly_json = String::from("[");
    for (i, (ym, amt)) in months.iter().enumerate() {
        if i > 0 {
            monthly_json.push(',');
        }
        monthly_json.push_str(&format!(
            "{{\"month\":{},\"collected\":{}}}",
            json_escape(ym),
            amt
        ));
    }
    monthly_json.push(']');

    format!(
        "{{\"agreedTotal\":{},\"receivedTotal\":{},\"expensesTotal\":{},\"balanceDue\":{},\"overdueCount\":{},\"overdueCases\":{},\"monthlyCollections\":{}}}",
        agreed_total,
        received_total,
        expenses_total,
        balance_due,
        overdue.len(),
        overdue_json,
        monthly_json
    )
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn computes_chamber_totals_and_overdue_sorted() {
        let tsv = "\
1\tCS 1/26\tRam\tAGREED_FEE\t50000\t2026-10-01
1\tCS 1/26\tRam\tPAYMENT\t20000\t2026-11-05
1\tCS 1/26\tRam\tEXPENSE\t2000\t2026-11-10
2\tCR 9/26\tShyam\tAGREED_FEE\t80000\t2026-12-01
2\tCR 9/26\tShyam\tPAYMENT\t10000\t2026-12-03
";
        let j = analyze_fees_json(tsv);
        assert!(j.contains("\"agreedTotal\":130000"), "got {j}");
        assert!(j.contains("\"receivedTotal\":30000"), "got {j}");
        assert!(j.contains("\"expensesTotal\":2000"), "got {j}");
        assert!(j.contains("\"balanceDue\":102000"), "got {j}");
        assert!(j.contains("\"overdueCount\":2"), "got {j}");
        let idx_shyam = j.find("Shyam").unwrap();
        let idx_ram = j.find("Ram").unwrap();
        assert!(idx_shyam < idx_ram, "Shyam (70k due) should appear before Ram (32k due)");
    }
}
