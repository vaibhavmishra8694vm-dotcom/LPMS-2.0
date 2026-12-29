//! Legal research output formatter converting markdown-like briefs into
//! WhatsApp-formatted text, clean plain text, or XSS-safe HTML.

fn html_escape(s: &str) -> String {
    let mut out = String::with_capacity(s.len());
    for ch in s.chars() {
        match ch {
            '&' => out.push_str("&amp;"),
            '<' => out.push_str("&lt;"),
            '>' => out.push_str("&gt;"),
            '"' => out.push_str("&quot;"),
            '\'' => out.push_str("&#39;"),
            c => out.push(c),
        }
    }
    out
}

/// Convert `**bold**` markers into `*bold*` for WhatsApp sharing and normalize bullet symbols.
pub fn to_whatsapp_text(markdown: &str) -> String {
    let mut out = String::with_capacity(markdown.len());
    for (idx, line) in markdown.lines().enumerate() {
        if idx > 0 {
            out.push('\n');
        }
        let t = line.trim_end();
        if let Some(h) = t.strip_prefix("### ") {
            out.push('*');
            out.push_str(h.trim());
            out.push('*');
        } else if let Some(h) = t.strip_prefix("## ") {
            out.push('*');
            out.push_str(&h.trim().to_uppercase());
            out.push('*');
        } else if let Some(h) = t.strip_prefix("# ") {
            out.push('*');
            out.push_str(&h.trim().to_uppercase());
            out.push('*');
        } else if let Some(b) = t.trim_start().strip_prefix("- ") {
            out.push_str("• ");
            out.push_str(&b.replace("**", "*"));
        } else {
            out.push_str(&t.replace("**", "*"));
        }
    }
    out
}

/// Strip markdown headings, emphasis markers, and backticks into clean plain text.
pub fn to_plain_text(markdown: &str) -> String {
    let mut out = String::with_capacity(markdown.len());
    for (idx, line) in markdown.lines().enumerate() {
        if idx > 0 {
            out.push('\n');
        }
        let stripped = line
            .trim_start_matches('#')
            .trim_start()
            .replace("**", "")
            .replace("__", "")
            .replace('`', "");
        out.push_str(&stripped);
    }
    out
}

/// Convert markdown-like legal notes into XSS-safe standalone HTML snippet.
pub fn to_safe_html(markdown: &str) -> String {
    let mut out = String::from("<div class=\"lpms-brief\">");
    let mut in_list = false;
    for line in markdown.lines() {
        let t = line.trim();
        if t.is_empty() {
            if in_list {
                out.push_str("</ul>");
                in_list = false;
            }
            continue;
        }
        if let Some(h) = t.strip_prefix("## ") {
            if in_list { out.push_str("</ul>"); in_list = false; }
            out.push_str(&format!("<h2>{}</h2>", html_escape(h.trim())));
        } else if let Some(h) = t.strip_prefix("# ") {
            if in_list { out.push_str("</ul>"); in_list = false; }
            out.push_str(&format!("<h1>{}</h1>", html_escape(h.trim())));
        } else if let Some(b) = t.strip_prefix("- ").or_else(|| t.strip_prefix("• ")) {
            if !in_list {
                out.push_str("<ul>");
                in_list = true;
            }
            out.push_str(&format!("<li>{}</li>", html_escape(b.trim())));
        } else {
            if in_list { out.push_str("</ul>"); in_list = false; }
            out.push_str(&format!("<p>{}</p>", html_escape(t)));
        }
    }
    if in_list {
        out.push_str("</ul>");
    }
    out.push_str("</div>");
    out
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn converts_markdown_to_whatsapp_and_xss_safe_html() {
        let md = "# Case Brief\n- **Issue**: <script>alert(1)</script>";
        assert_eq!(to_whatsapp_text(md), "*CASE BRIEF*\n• *Issue*: <script>alert(1)</script>");
        let html = to_safe_html(md);
        assert!(!html.contains("<script>"));
        assert!(html.contains("&lt;script&gt;"));
    }
}
