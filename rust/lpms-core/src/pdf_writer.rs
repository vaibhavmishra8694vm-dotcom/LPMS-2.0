//! Zero-dependency pure-Rust PDF 1.4 vector generator for LPMS reports and slips.
//! Produces standards-compliant, multi-page A4 PDF bytes with headers, cards, lines,
//! wrapped text, and running page numbers using the built-in Helvetica / Helvetica-Bold fonts.

const A4_W: f32 = 595.0;
const A4_H: f32 = 842.0;
const MARGIN: f32 = 40.0;

pub struct PdfDoc {
    pages: Vec<String>,
    current: String,
    cursor_y: f32,
    header_title: String,
    footer_text: String,
}

fn escape_pdf_string(input: &str) -> String {
    let mut out = String::with_capacity(input.len());
    for ch in input.chars() {
        match ch {
            '\\' => out.push_str("\\\\"),
            '(' => out.push_str("\\("),
            ')' => out.push_str("\\)"),
            '\r' => {}
            '\n' => out.push(' '),
            c if c.is_ascii() && (c as u8) >= 32 => out.push(c),
            '—' | '–' => out.push('-'),
            '•' => out.push('*'),
            '₹' => out.push_str("Rs."),
            '‘' | '’' => out.push('\''),
            '“' | '”' => out.push('"'),
            '·' => out.push('-'),
            _ => out.push(' '),
        }
    }
    out
}

fn wrap_ascii(text: &str, max_chars: usize) -> Vec<String> {
    let mut lines = Vec::new();
    let limit = max_chars.max(12);
    for para in text.lines() {
        let trimmed = para.trim();
        if trimmed.is_empty() {
            lines.push(String::new());
            continue;
        }
        let mut cur = String::new();
        for word in trimmed.split_whitespace() {
            if cur.is_empty() {
                if word.len() <= limit {
                    cur.push_str(word);
                } else {
                    let mut rem = word;
                    while rem.len() > limit {
                        lines.push(rem[..limit].to_string());
                        rem = &rem[limit..];
                    }
                    cur.push_str(rem);
                }
            } else if cur.len() + 1 + word.len() <= limit {
                cur.push(' ');
                cur.push_str(word);
            } else {
                lines.push(cur);
                cur = word.to_string();
            }
        }
        if !cur.is_empty() {
            lines.push(cur);
        }
    }
    if lines.is_empty() {
        lines.push(String::new());
    }
    lines
}

impl PdfDoc {
    pub fn new(header_title: &str, subtitle: &str, footer_text: &str) -> Self {
        let mut doc = Self {
            pages: Vec::new(),
            current: String::new(),
            cursor_y: A4_H - 96.0,
            header_title: header_title.to_string(),
            footer_text: footer_text.to_string(),
        };
        doc.draw_banner(header_title, subtitle);
        doc
    }

    fn draw_banner(&mut self, title: &str, subtitle: &str) {
        // Navy header banner
        self.current.push_str("0.102 0.227 0.420 rg\n");
        self.current.push_str(&format!("0 {:.1} {:.1} 72 re f\n", A4_H - 72.0, A4_W));
        self.current.push_str("1 1 1 rg\n");
        self.draw_text_raw(MARGIN, A4_H - 34.0, 16.0, true, title);
        if !subtitle.is_empty() {
            self.current.push_str("0.85 0.90 0.96 rg\n");
            self.draw_text_raw(MARGIN, A4_H - 54.0, 9.5, false, subtitle);
        }
        self.current.push_str("0.07 0.09 0.15 rg\n");
        self.cursor_y = A4_H - 96.0;
    }

    fn draw_text_raw(&mut self, x: f32, y: f32, size: f32, bold: bool, text: &str) {
        let font = if bold { "/F2" } else { "/F1" };
        let esc = escape_pdf_string(text);
        self.current.push_str(&format!(
            "BT {font} {size:.1} Tf {x:.1} {y:.1} Td ({esc}) Tj ET\n"
        ));
    }

    fn draw_footer(&mut self, page_no: usize, total_pages: usize) {
        self.current.push_str("0.80 0.84 0.90 RG 0.8 w\n");
        self.current.push_str(&format!("{MARGIN:.1} 32 m {:.1} 32 l S\n", A4_W - MARGIN));
        self.current.push_str("0.35 0.39 0.45 rg\n");
        let footer = self.footer_text.clone();
        self.draw_text_raw(MARGIN, 18.0, 8.0, false, &footer);
        let p_label = format!("Page {page_no} of {total_pages}");
        self.draw_text_raw(A4_W - MARGIN - 64.0, 18.0, 8.0, false, &p_label);
    }

    fn ensure_space(&mut self, needed_pt: f32) {
        if self.cursor_y - needed_pt < 48.0 {
            let finished = std::mem::take(&mut self.current);
            self.pages.push(finished);
            let title = self.header_title.clone();
            self.draw_banner(&format!("{title} (cont.)"), "");
        }
    }

    pub fn add_section_heading(&mut self, title: &str) {
        self.ensure_space(28.0);
        self.cursor_y -= 6.0;
        self.current.push_str("0.102 0.227 0.420 rg\n");
        self.draw_text_raw(MARGIN, self.cursor_y, 11.5, true, title);
        self.cursor_y -= 6.0;
        self.current.push_str("0.102 0.227 0.420 RG 1.0 w\n");
        self.current.push_str(&format!(
            "{MARGIN:.1} {:.1} m {:.1} {:.1} l S\n",
            self.cursor_y,
            A4_W - MARGIN,
            self.cursor_y
        ));
        self.current.push_str("0.07 0.09 0.15 rg\n");
        self.cursor_y -= 14.0;
    }

    pub fn add_key_value(&mut self, key: &str, value: &str) {
        let lines = wrap_ascii(value, 68);
        let h = (lines.len() as f32) * 13.5 + 4.0;
        self.ensure_space(h);
        self.current.push_str("0.30 0.35 0.42 rg\n");
        self.draw_text_raw(MARGIN, self.cursor_y, 9.5, true, key);
        self.current.push_str("0.07 0.09 0.15 rg\n");
        for (i, line) in lines.iter().enumerate() {
            self.draw_text_raw(MARGIN + 115.0, self.cursor_y - (i as f32) * 13.5, 9.5, false, line);
        }
        self.cursor_y -= h;
    }

    pub fn add_paragraph(&mut self, text: &str) {
        let lines = wrap_ascii(text, 88);
        for line in lines {
            self.ensure_space(14.0);
            self.draw_text_raw(MARGIN, self.cursor_y, 9.5, false, &line);
            self.cursor_y -= 13.0;
        }
        self.cursor_y -= 4.0;
    }

    pub fn add_table_row(&mut self, col_a: &str, col_b: &str, col_c: &str, is_header: bool) {
        self.ensure_space(20.0);
        let row_h = 18.0;
        let top = self.cursor_y + 12.0;
        if is_header {
            self.current.push_str("0.93 0.95 0.98 rg\n");
            self.current.push_str(&format!(
                "{MARGIN:.1} {:.1} {:.1} {row_h:.1} re f\n",
                top - row_h,
                A4_W - MARGIN * 2.0
            ));
        }
        self.current.push_str("0.80 0.84 0.90 RG 0.6 w\n");
        self.current.push_str(&format!(
            "{MARGIN:.1} {:.1} {:.1} {row_h:.1} re S\n",
            top - row_h,
            A4_W - MARGIN * 2.0
        ));
        self.current.push_str(if is_header { "0.102 0.227 0.420 rg\n" } else { "0.07 0.09 0.15 rg\n" });
        self.draw_text_raw(MARGIN + 6.0, self.cursor_y, 8.8, is_header, col_a);
        self.draw_text_raw(MARGIN + 120.0, self.cursor_y, 8.8, is_header, col_b);
        self.draw_text_raw(MARGIN + 380.0, self.cursor_y, 8.8, is_header, col_c);
        self.cursor_y -= row_h;
    }

    /// Serialize the entire document into standards-compliant PDF 1.4 bytes.
    pub fn finish(mut self) -> Vec<u8> {
        self.pages.push(std::mem::take(&mut self.current));
        let total = self.pages.len();
        for idx in 0..total {
            self.current = std::mem::take(&mut self.pages[idx]);
            self.draw_footer(idx + 1, total);
            self.pages[idx] = std::mem::take(&mut self.current);
        }

        // Object layout:
        // 1 = Catalog, 2 = Pages, 3 = F1 (Helvetica), 4 = F2 (Helvetica-Bold)
        // For each page i: 5 + 2*i = Page object, 6 + 2*i = Content stream
        let mut objects: Vec<Vec<u8>> = Vec::new();
        let kids: Vec<String> = (0..total).map(|i| format!("{} 0 R", 5 + 2 * i)).collect();
        objects.push(b"<< /Type /Catalog /Pages 2 0 R >>".to_vec());
        objects.push(
            format!("<< /Type /Pages /Kids [{}] /Count {} >>", kids.join(" "), total).into_bytes(),
        );
        objects.push(b"<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>".to_vec());
        objects.push(b"<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica-Bold >>".to_vec());

        for (i, content) in self.pages.iter().enumerate() {
            let content_obj_num = 6 + 2 * i;
            objects.push(
                format!(
                    "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 {A4_W:.0} {A4_H:.0}] /Resources << /Font << /F1 3 0 R /F2 4 0 R >> >> /Contents {content_obj_num} 0 R >>"
                )
                .into_bytes(),
            );
            let stream_bytes = content.as_bytes();
            let mut s = format!("<< /Length {} >>\nstream\n", stream_bytes.len()).into_bytes();
            s.extend_from_slice(stream_bytes);
            s.extend_from_slice(b"endstream");
            objects.push(s);
        }

        let mut pdf = b"%PDF-1.4\n%\xE2\xE3\xCF\xD3\n".to_vec();
        let mut offsets = Vec::with_capacity(objects.len() + 1);
        offsets.push(0usize);
        for (idx, body) in objects.iter().enumerate() {
            offsets.push(pdf.len());
            pdf.extend_from_slice(format!("{} 0 obj\n", idx + 1).as_bytes());
            pdf.extend_from_slice(body);
            pdf.extend_from_slice(b"\nendobj\n");
        }

        let xref_pos = pdf.len();
        pdf.extend_from_slice(format!("xref\n0 {}\n", objects.len() + 1).as_bytes());
        pdf.extend_from_slice(b"0000000000 65535 f \n");
        for off in &offsets[1..] {
            pdf.extend_from_slice(format!("{off:010} 00000 n \n").as_bytes());
        }
        pdf.extend_from_slice(
            format!(
                "trailer\n<< /Size {} /Root 1 0 R >>\nstartxref\n{xref_pos}\n%%EOF\n",
                objects.len() + 1
            )
            .as_bytes(),
        );
        pdf
    }
}

/// Convenience builder generating a valid Case Summary PDF from structured TSV text.
pub fn build_case_report_pdf(title: &str, subtitle: &str, body_text: &str, footer: &str) -> Vec<u8> {
    let mut doc = PdfDoc::new(title, subtitle, footer);
    for line in body_text.lines() {
        let t = line.trim();
        if t.is_empty() {
            doc.cursor_y -= 6.0;
        } else if t.starts_with("## ") {
            doc.add_section_heading(&t[3..]);
        } else if let Some((k, v)) = t.split_once(": ") {
            if k.len() <= 24 {
                doc.add_key_value(k, v);
            } else {
                doc.add_paragraph(t);
            }
        } else if t.contains('\t') {
            let cols: Vec<&str> = t.split('\t').collect();
            doc.add_table_row(
                cols.first().copied().unwrap_or(""),
                cols.get(1).copied().unwrap_or(""),
                cols.get(2).copied().unwrap_or(""),
                false,
            );
        } else {
            doc.add_paragraph(t);
        }
    }
    doc.finish()
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn generates_valid_multipage_pdf() {
        let mut body = String::from("## CASE DETAILS\nCase No.: CS 42/2026\nCourt: District Court\n");
        body.push_str("## PROCEEDINGS\n");
        for i in 1..=70 {
            body.push_str(&format!("{i:02}/12/26\tHearing entry number {i} for arguments\tNext\n"));
        }
        let bytes = build_case_report_pdf("CASE FILE", "CS 42/2026", &body, "LPMS 2.0");
        assert!(bytes.starts_with(b"%PDF-1.4\n"));
        let text = String::from_utf8_lossy(&bytes);
        assert!(text.contains("/Count 2") || text.contains("/Count 3"), "expected multi-page PDF");
        assert!(text.contains("%%EOF"));
    }
}
