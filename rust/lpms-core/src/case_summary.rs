//! Pure case/notebook title and summary builder ported from `CaseSummaryBuilder.kt`.

/// Build research notebook title from case number and parties display string.
pub fn build_notebook_title(case_number: &str, parties: &str) -> String {
    let cn = case_number.trim();
    let pt = parties.trim();
    match (cn.is_empty(), pt.is_empty()) {
        (false, false) => format!("{cn} - {pt}"),
        (false, true) => cn.to_string(),
        (true, false) => pt.to_string(),
        (true, true) => "Case Research Notebook".to_string(),
    }
}

/// Build research source title for an attached document.
pub fn build_document_source_title(title: &str, doc_type: &str) -> String {
    let base = if title.trim().is_empty() { "Document" } else { title.trim() };
    let dt = doc_type.trim();
    if dt.is_empty() { base.to_string() } else { format!("{base} ({dt})") }
}

/// Build concise research source title from the first non-empty line of a pinned note.
pub fn build_pinned_note_source_title(note_text: &str) -> String {
    let first_line = note_text
        .lines()
        .map(str::trim)
        .find(|l| !l.is_empty())
        .unwrap_or("");
    let joined: String = first_line
        .split_whitespace()
        .take(6)
        .collect::<Vec<_>>()
        .join(" ");
    let clipped: String = joined.chars().take(48).collect();
    let final_s = clipped.trim();
    if final_s.is_empty() {
        "Case note".to_string()
    } else {
        format!("Case note: {final_s}")
    }
}

/// Build plain-text case summary from structured fields + hearing TSV (`date\tstage\tnextDate\tproceedings`).
#[allow(clippy::too_many_arguments)]
pub fn build_case_summary_text(
    case_number: &str,
    court: &str,
    case_type: &str,
    parties: &str,
    our_side: &str,
    client_name: &str,
    filing_date: &str,
    stage: &str,
    status: &str,
    disposal_date: &str,
    notes: &str,
    hearings_tsv: &str,
) -> String {
    let mut sb = String::from("CASE SUMMARY\n");
    let push_if = |s: &mut String, label: &str, val: &str| {
        let t = val.trim();
        if !t.is_empty() {
            s.push_str(label);
            s.push_str(": ");
            s.push_str(t);
            s.push('\n');
        }
    };
    push_if(&mut sb, "Case Number", case_number);
    push_if(&mut sb, "Court", court);
    push_if(&mut sb, "Case Type", case_type);
    push_if(&mut sb, "Parties", parties);
    push_if(&mut sb, "Our Side", our_side);
    push_if(&mut sb, "Client", client_name);
    push_if(&mut sb, "Filing Date", filing_date);
    push_if(&mut sb, "Current Stage", stage);
    let st = if status.trim().is_empty() { "Active" } else { status.trim() };
    sb.push_str("Status: ");
    sb.push_str(st);
    sb.push('\n');
    if st.eq_ignore_ascii_case("Disposed") {
        push_if(&mut sb, "Disposal Date", disposal_date);
    }
    if !notes.trim().is_empty() {
        sb.push_str("\nCase Notes:\n");
        sb.push_str(notes.trim());
        sb.push('\n');
    }

    let mut rows: Vec<(&str, &str, &str, &str)> = Vec::new();
    for line in hearings_tsv.lines() {
        if line.trim().is_empty() {
            continue;
        }
        let cols: Vec<&str> = line.split('\t').collect();
        let d = cols.first().map(|s| s.trim()).unwrap_or("");
        if d.is_empty() {
            continue;
        }
        rows.push((
            d,
            cols.get(1).map(|s| s.trim()).unwrap_or(""),
            cols.get(2).map(|s| s.trim()).unwrap_or(""),
            cols.get(3).map(|s| s.trim()).unwrap_or(""),
        ));
    }
    rows.sort_by(|a, b| a.0.cmp(b.0));
    if !rows.is_empty() {
        sb.push_str("\nHearing History:\n");
        for (d, stg, nx, proc_txt) in rows {
            sb.push_str("- Date: ");
            sb.push_str(d);
            if !stg.is_empty() {
                sb.push_str(" | Stage: ");
                sb.push_str(stg);
            }
            if !nx.is_empty() {
                sb.push_str(" | Next Date: ");
                sb.push_str(nx);
            }
            if !proc_txt.is_empty() {
                sb.push_str(" | Proceedings: ");
                sb.push_str(proc_txt);
            }
            sb.push('\n');
        }
    }
    sb.trim().to_string()
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn builds_titles_and_chronological_summary() {
        assert_eq!(build_notebook_title("CS 1/26", "A vs B"), "CS 1/26 - A vs B");
        assert_eq!(build_document_source_title("FIR", "Evidence"), "FIR (Evidence)");
        assert_eq!(build_pinned_note_source_title("\n  First key point for trial tomorrow night\n"), "Case note: First key point for trial tomorrow");
        let sum = build_case_summary_text(
            "CS 1/26", "Civil Court", "Civil", "A vs B", "Petitioner", "Ram",
            "2026-01-01", "Evidence", "Active", "", "Important",
            "2026-05-01\tEvidence\t2026-06-01\tPW-1 examined\n2026-02-01\tNotice\t\tIssued\n",
        );
        assert!(sum.find("2026-02-01").unwrap() < sum.find("2026-05-01").unwrap());
    }
}
