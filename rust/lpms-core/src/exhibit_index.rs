//! Court Exhibit / Evidence mark suggester (`Ex. P-1`, `Ex. D-1`, `Mark A`).

/// Given existing exhibit marks (newline-separated) and a prefix (`"P"` for Plaintiff/Prosecution,
/// `"D"` for Defendant/Defence, `"CW"` for Court Witness, or `"MARK"` for unproved documents),
/// returns the next unused court exhibit mark.
pub fn suggest_next_exhibit(existing_marks_newline: &str, kind: &str) -> String {
    let norm_kind = kind.trim().to_ascii_uppercase();
    if norm_kind == "MARK" {
        let mut max_idx: u32 = 0;
        for line in existing_marks_newline.lines() {
            let up = line.trim().to_ascii_uppercase();
            if let Some(rest) = up.strip_prefix("MARK ") {
                let token = rest.trim();
                if token.len() == 1 {
                    let b = token.as_bytes()[0];
                    if (b'A'..=b'Z').contains(&b) {
                        max_idx = max_idx.max((b - b'A' + 1) as u32);
                    }
                }
            }
        }
        let next_idx = max_idx;
        if next_idx < 26 {
            return format!("Mark {}", (b'A' + next_idx as u8) as char);
        }
        return format!("Mark A-{}", next_idx - 25);
    }

    let prefix = match norm_kind.as_str() {
        "D" => "D",
        "CW" => "CW",
        _ => "P",
    };

    let mut max_num: u32 = 0;
    for line in existing_marks_newline.lines() {
        let cleaned = line
            .trim()
            .to_ascii_uppercase()
            .replace("EXHIBIT", "EX.")
            .replace("EX ", "EX.")
            .replace(" ", "");
        let target = format!("EX.{prefix}-");
        let target_alt = format!("EX.{prefix}");
        let tail = if let Some(r) = cleaned.strip_prefix(&target) {
            Some(r)
        } else {
            cleaned.strip_prefix(&target_alt).filter(|r| !r.is_empty() && r.chars().next().unwrap().is_ascii_digit())
        };
        if let Some(digits_part) = tail {
            let num_str: String = digits_part.chars().take_while(|c| c.is_ascii_digit()).collect();
            if let Ok(n) = num_str.parse::<u32>() {
                max_num = max_num.max(n);
            }
        }
    }
    format!("Ex. {prefix}-{}", max_num + 1)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn suggests_next_plaintiff_and_mark() {
        assert_eq!(suggest_next_exhibit("", "P"), "Ex. P-1");
        assert_eq!(suggest_next_exhibit("Ex. P-1\nEx. P-3\nEx. D-2", "P"), "Ex. P-4");
        assert_eq!(suggest_next_exhibit("Ex. P-1\nEx. D-2", "D"), "Ex. D-3");
        assert_eq!(suggest_next_exhibit("Mark A\nMark B", "MARK"), "Mark C");
    }
}
