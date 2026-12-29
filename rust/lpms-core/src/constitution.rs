//! Offline Constitution of India key Articles quick reference for Indian advocates.

use crate::json_escape;

pub struct ConstArticle {
    pub article: &'static str,
    pub part: &'static str,
    pub title: &'static str,
    pub summary: &'static str,
}

pub const ARTICLES: &[ConstArticle] = &[
    ConstArticle { article: "Art. 12", part: "Part III", title: "Definition of State", summary: "Includes Union/State governments, Parliament, Legislatures, local and other authorities." },
    ConstArticle { article: "Art. 13", part: "Part III", title: "Laws inconsistent with Fundamental Rights", summary: "Pre- and post-constitutional laws void to the extent of contravention (judicial review)." },
    ConstArticle { article: "Art. 14", part: "Part III", title: "Equality before Law", summary: "Equal protection of laws; bars arbitrariness and permits reasonable classification." },
    ConstArticle { article: "Art. 15", part: "Part III", title: "Prohibition of Discrimination", summary: "Bars discrimination on religion, race, caste, sex, or place of birth; enables special provisions." },
    ConstArticle { article: "Art. 16", part: "Part III", title: "Equality in Public Employment", summary: "Equal opportunity in matters of state employment and reservation provisions." },
    ConstArticle { article: "Art. 19", part: "Part III", title: "Six Freedoms of Citizens", summary: "Speech, assembly, association, movement, residence, and profession subject to reasonable restrictions." },
    ConstArticle { article: "Art. 20", part: "Part III", title: "Protection in respect of Conviction", summary: "No ex-post facto law, no double jeopardy, no self-incrimination." },
    ConstArticle { article: "Art. 21", part: "Part III", title: "Protection of Life and Personal Liberty", summary: "Due process standard; covers dignity, privacy (Puttaswamy), speedy trial, legal aid, livelihood." },
    ConstArticle { article: "Art. 21A", part: "Part III", title: "Right to Education", summary: "Free and compulsory education for children aged 6 to 14 years." },
    ConstArticle { article: "Art. 22", part: "Part III", title: "Protection against Arrest & Detention", summary: "Grounds of arrest, lawyer access, production before Magistrate within 24 hours." },
    ConstArticle { article: "Art. 25", part: "Part III", title: "Freedom of Religion", summary: "Freedom of conscience and right to profess, practise, and propagate religion." },
    ConstArticle { article: "Art. 32", part: "Part III", title: "Constitutional Remedies (SC Writs)", summary: "Direct approach to Supreme Court for Habeas Corpus, Mandamus, Prohibition, Quo Warranto, Certiorari." },
    ConstArticle { article: "Art. 39A", part: "Part IV", title: "Equal Justice and Free Legal Aid", summary: "State obligation to secure justice and provide free legal aid." },
    ConstArticle { article: "Art. 44", part: "Part IV", title: "Uniform Civil Code", summary: "Directive principle to secure UCC throughout India." },
    ConstArticle { article: "Art. 50", part: "Part IV", title: "Separation of Judiciary from Executive", summary: "Independence of judicial functioning in public services." },
    ConstArticle { article: "Art. 51A", part: "Part IV-A", title: "Fundamental Duties", summary: "11 civic duties of citizens (42nd Amendment 1976 + 86th Amendment)." },
    ConstArticle { article: "Art. 72", part: "Part V", title: "Pardoning Power of President", summary: "Grant pardons, reprieves, respites, remissions, or commutations." },
    ConstArticle { article: "Art. 124", part: "Part V", title: "Establishment of Supreme Court", summary: "Composition, appointment, and tenure of Supreme Court Judges." },
    ConstArticle { article: "Art. 131", part: "Part V", title: "Original Jurisdiction of Supreme Court", summary: "Disputes between Union and States or between States." },
    ConstArticle { article: "Art. 136", part: "Part V", title: "Special Leave Petition (SLP)", summary: "Discretionary power of Supreme Court to grant leave to appeal from any court/tribunal." },
    ConstArticle { article: "Art. 141", part: "Part V", title: "Law Declared by Supreme Court Binding", summary: "Precedent binding on all courts within the territory of India." },
    ConstArticle { article: "Art. 142", part: "Part V", title: "Complete Justice", summary: "Supreme Court power to pass decrees/orders necessary for complete justice." },
    ConstArticle { article: "Art. 161", part: "Part VI", title: "Pardoning Power of Governor", summary: "State executive clemency powers within state law domain." },
    ConstArticle { article: "Art. 214", part: "Part VI", title: "High Courts for States", summary: "Establishes a High Court for each State." },
    ConstArticle { article: "Art. 226", part: "Part VI", title: "Writ Jurisdiction of High Courts", summary: "Wider than Art. 32: covers Fundamental Rights AND any other legal right." },
    ConstArticle { article: "Art. 227", part: "Part VI", title: "Superintendence of High Courts", summary: "Judicial and administrative supervisory power over subordinate courts and tribunals." },
    ConstArticle { article: "Art. 246", part: "Part XI", title: "Distribution of Legislative Powers", summary: "Seventh Schedule: Union, State, and Concurrent Lists." },
    ConstArticle { article: "Art. 265", part: "Part XII", title: "No Tax without Authority of Law", summary: "No tax shall be levied or collected except by authority of law." },
    ConstArticle { article: "Art. 300A", part: "Part XII", title: "Right to Property", summary: "Constitutional legal right: no person deprived of property save by authority of law." },
    ConstArticle { article: "Art. 311", part: "Part XIV", title: "Protection of Civil Servants", summary: "Inquiry and opportunity of hearing before dismissal/removal/reduction in rank." },
    ConstArticle { article: "Art. 324", part: "Part XV", title: "Election Commission of India", summary: "Superintendence, direction, and control of elections." },
    ConstArticle { article: "Art. 352", part: "Part XVIII", title: "National Emergency", summary: "Proclamation on war, external aggression, or armed rebellion." },
    ConstArticle { article: "Art. 356", part: "Part XVIII", title: "President's Rule", summary: "Failure of constitutional machinery in a State (subject to S.R. Bommai review)." },
    ConstArticle { article: "Art. 368", part: "Part XX", title: "Amendment of Constitution", summary: "Procedure for amendment; subject to Basic Structure Doctrine (Kesavananda Bharati)." },
];

pub fn search_constitution_json(query: &str) -> String {
    let q = query.trim().to_lowercase();
    let mut out = String::from("[");
    let mut first = true;
    for a in ARTICLES {
        if !q.is_empty() {
            let hit = a.article.to_lowercase().contains(&q)
                || a.part.to_lowercase().contains(&q)
                || a.title.to_lowercase().contains(&q)
                || a.summary.to_lowercase().contains(&q);
            if !hit {
                continue;
            }
        }
        if !first {
            out.push(',');
        }
        first = false;
        out.push_str(&format!(
            "{{\"article\":{},\"part\":{},\"title\":{},\"summary\":{}}}",
            json_escape(a.article),
            json_escape(a.part),
            json_escape(a.title),
            json_escape(a.summary),
        ));
    }
    out.push(']');
    out
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn searches_writ_and_slp_articles() {
        assert!(search_constitution_json("226").contains("Writ Jurisdiction"));
        assert!(search_constitution_json("SLP").contains("Art. 136"));
    }
}
