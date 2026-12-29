//! Gemini model tier classification, eligibility filtering, sorting, and token-limit formatting.

#[derive(Debug, Clone, Copy, PartialEq, Eq, PartialOrd, Ord)]
pub enum GeminiModelTier {
    FlashLite = 0,
    Flash = 1,
    Pro = 2,
    Other = 3,
}

impl GeminiModelTier {
    pub fn tag_label(self) -> &'static str {
        match self {
            Self::FlashLite => "Cheapest",
            Self::Flash => "Balanced",
            Self::Pro => "Best quality",
            Self::Other => "",
        }
    }
}

pub fn tier_for_id(model_id: &str) -> GeminiModelTier {
    let lower = model_id.trim().to_ascii_lowercase();
    if lower.contains("flash-lite") || lower.contains("flash_lite") {
        GeminiModelTier::FlashLite
    } else if lower.contains("flash") {
        GeminiModelTier::Flash
    } else if lower.contains("pro") {
        GeminiModelTier::Pro
    } else {
        GeminiModelTier::Other
    }
}

pub fn is_eligible_text_model(
    id: &str,
    display_name: &str,
    description: &str,
    supported_methods: &[&str],
) -> bool {
    let clean_id = id.trim().trim_start_matches("models/").to_ascii_lowercase();
    if !clean_id.starts_with("gemini-") {
        return false;
    }
    if !supported_methods.iter().any(|m| m.eq_ignore_ascii_case("generateContent")) {
        return false;
    }
    let hay = format!(
        "{} {} {}",
        clean_id,
        display_name.to_ascii_lowercase(),
        description.to_ascii_lowercase()
    );
    const EXCLUDED: &[&str] = &[
        "embedding", "imagen", "veo", "tts", "audio", "live", "whisper", "aqa", "robotics",
        "computer-use", "image-generation",
    ];
    !EXCLUDED.iter().any(|kw| hay.contains(kw))
}

pub fn format_token_limit(limit: Option<i64>) -> Option<String> {
    let n = limit?;
    if n <= 0 {
        return None;
    }
    if n >= 1_000_000 {
        let rounded_tenths = ((n as f64 / 100_000.0).round()) as i64;
        if rounded_tenths % 10 == 0 {
            Some(format!("{}M input tokens", rounded_tenths / 10))
        } else {
            Some(format!("{}.{}M input tokens", rounded_tenths / 10, rounded_tenths % 10))
        }
    } else if n >= 1_000 {
        let rounded_k = (n + 500) / 1_000;
        Some(format!("{}K input tokens", rounded_k))
    } else {
        Some(format!("{} input tokens", n))
    }
}

pub fn short_badge_label(model_id: &str) -> String {
    let trimmed = model_id.trim();
    let lower = trimmed.to_ascii_lowercase();
    let stripped = if let Some(rest) = lower.strip_prefix("gemini-") {
        &trimmed[trimmed.len() - rest.len()..]
    } else {
        trimmed
    };
    stripped
        .split('-')
        .filter(|s| !s.is_empty())
        .map(|part| {
            let mut cs = part.chars();
            match cs.next() {
                None => String::new(),
                Some(first) => first.to_uppercase().collect::<String>() + &cs.as_str().to_ascii_lowercase(),
            }
        })
        .collect::<Vec<_>>()
        .join(" ")
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn formats_token_limits_without_2_0m_or_truncation() {
        assert_eq!(format_token_limit(Some(1_990_000)).as_deref(), Some("2M input tokens"));
        assert_eq!(format_token_limit(Some(1_048_576)).as_deref(), Some("1M input tokens"));
        assert_eq!(format_token_limit(Some(1_500)).as_deref(), Some("2K input tokens"));
        assert_eq!(format_token_limit(Some(0)), None);
    }

    #[test]
    fn badge_label_strips_case_insensitively() {
        assert_eq!(short_badge_label("GEMINI-2.5-FLASH"), "2.5 Flash");
    }
}
