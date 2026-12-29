//! Fast zero-dependency case list filter & sorter ported from `CaseViewModel`.
//! Input TSV line format:
//! `id\tcaseNumber\tparties\tcourt\tcaseType\tstatus\tnextHearingIso\tupdatedAt`

use crate::json_escape;

/// Filter & sort case rows returning ordered JSON array of matching case IDs.
/// `sort_by`: `"next_hearing"`, `"updated"`, `"case_number"`, or `"status"`.
pub fn filter_and_sort_cases_json(
    cases_tsv: &str,
    query: &str,
    status_filter: &str,
    type_filter: &str,
    sort_by: &str,
) -> String {
    let q = crate::normalize_digits(query).trim().to_lowercase();
    let sf = status_filter.trim().to_lowercase();
    let tf = type_filter.trim().to_lowercase();

    struct Row<'a> {
        id: &'a str,
        case_no: &'a str,
        status: &'a str,
        next_date: &'a str,
        updated_at: i64,
    }

    let mut rows: Vec<Row<'_>> = Vec::new();
    for line in cases_tsv.lines() {
        if line.trim().is_empty() {
            continue;
        }
        let cols: Vec<&str> = line.split('\t').collect();
        if cols.len() < 6 {
            continue;
        }
        let id = cols[0].trim();
        let case_no = cols[1].trim();
        let parties = cols[2].trim();
        let court = cols[3].trim();
        let case_type = cols[4].trim();
        let status = cols[5].trim();
        let next_date = cols.get(6).map(|s| s.trim()).unwrap_or("");
        let updated_at: i64 = cols.get(7).and_then(|s| s.trim().parse().ok()).unwrap_or(0);

        if !sf.is_empty() && sf != "all" && status.to_lowercase() != sf {
            continue;
        }
        if !tf.is_empty() && tf != "all" && case_type.to_lowercase() != tf {
            continue;
        }
        if !q.is_empty() {
            let hit = case_no.to_lowercase().contains(&q)
                || parties.to_lowercase().contains(&q)
                || court.to_lowercase().contains(&q)
                || case_type.to_lowercase().contains(&q);
            if !hit {
                continue;
            }
        }
        rows.push(Row { id, case_no, status, next_date, updated_at });
    }

    match sort_by.trim().to_ascii_lowercase().as_str() {
        "next_hearing" => rows.sort_by(|a, b| {
            let a_empty = a.next_date.is_empty();
            let b_empty = b.next_date.is_empty();
            a_empty
                .cmp(&b_empty)
                .then_with(|| a.next_date.cmp(b.next_date))
                .then_with(|| b.updated_at.cmp(&a.updated_at))
        }),
        "case_number" => rows.sort_by(|a, b| a.case_no.to_lowercase().cmp(&b.case_no.to_lowercase())),
        "status" => rows.sort_by(|a, b| a.status.cmp(b.status).then_with(|| b.updated_at.cmp(&a.updated_at))),
        _ => rows.sort_by(|a, b| b.updated_at.cmp(&a.updated_at)),
    }

    let mut out = String::from("[");
    for (i, r) in rows.iter().enumerate() {
        if i > 0 {
            out.push(',');
        }
        out.push_str(&json_escape(r.id));
    }
    out.push(']');
    out
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn filters_and_sorts_by_next_hearing() {
        let tsv = "\
1\tCS 1/26\tRam vs Shyam\tDJ\tCivil\tActive\t2027-02-01\t100
2\tCR 9/26\tState vs X\tCJM\tCriminal\tDisposed\t\t200
3\tCS 5/26\tA vs B\tDJ\tCivil\tActive\t2027-01-05\t50
";
        assert_eq!(filter_and_sort_cases_json(tsv, "", "Active", "all", "next_hearing"), "[\"3\",\"1\"]");
        assert_eq!(filter_and_sort_cases_json(tsv, "state", "all", "all", "updated"), "[\"2\"]");
    }
}
