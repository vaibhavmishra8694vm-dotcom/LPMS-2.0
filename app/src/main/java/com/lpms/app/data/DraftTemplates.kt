package com.lpms.app.data

/**
 * Editable template skeletons for the Drafts module.
 * Each template contains only structural headings, numbered paragraph slots, and
 * double-brace placeholders rather than full legal wording.
 */
object DraftTemplates {

    const val HEADER_NOTE = "Template skeleton. Review and adapt before use."

    data class TemplateSpec(
        val type: String,
        val subtitle: String,
        val defaultTitle: String,
        val skeleton: String,
    )

    val allSpecs: List<TemplateSpec> = listOf(
        TemplateSpec(
            type = DraftTemplateType.BLANK,
            subtitle = "Start from a clean page",
            defaultTitle = "Untitled Draft",
            skeleton = """
                $HEADER_NOTE

                Date: {{date}}
                Place: {{place}}

                1. 
            """.trimIndent(),
        ),
        TemplateSpec(
            type = DraftTemplateType.LEGAL_NOTICE,
            subtitle = "Sender, addressee, numbered facts & demand",
            defaultTitle = "Legal Notice",
            skeleton = """
                $HEADER_NOTE

                LEGAL NOTICE

                Date: {{date}}
                Ref: {{case_number}}

                To,
                {{opposite_party}}

                From,
                {{advocate_name}}
                Enrolment No.: {{enrolment_no}}
                {{office_address}}

                Under instructions from my client:
                {{client_name}}
                {{client_address}}

                Subject: {{subject}}

                Sir / Madam,

                1. [Brief background / relationship between parties]

                2. [Key facts and dates]

                3. [Default / breach / grievance]

                4. [Specific demand and compliance period]

                5. [Consequence of non-compliance]

                Yours faithfully,
                {{advocate_name}}
                Place: {{place}}
            """.trimIndent(),
        ),
        TemplateSpec(
            type = DraftTemplateType.REPLY_TO_NOTICE,
            subtitle = "Reference to notice, preliminary & para-wise reply",
            defaultTitle = "Reply to Legal Notice",
            skeleton = """
                $HEADER_NOTE

                REPLY TO LEGAL NOTICE

                Date: {{date}}
                Ref: {{case_number}}

                To,
                {{opposite_party}}

                From,
                {{advocate_name}}
                Enrolment No.: {{enrolment_no}}
                {{office_address}}

                On behalf of my client:
                {{client_name}}
                {{client_address}}

                Subject: Reply to notice dated {{notice_date}}

                Sir / Madam,

                Preliminary Objections:
                1. [Preliminary objection / denial]

                Para-wise Reply:
                2. [Reply to paragraph 1]

                3. [Reply to paragraph 2]

                4. [Closing stand / request to withdraw notice]

                Yours faithfully,
                {{advocate_name}}
                Place: {{place}}
            """.trimIndent(),
        ),
        TemplateSpec(
            type = DraftTemplateType.VAKALATNAMA,
            subtitle = "Court heading, parties, appointment & signatures",
            defaultTitle = "Vakalatnama",
            skeleton = """
                $HEADER_NOTE

                VAKALATNAMA

                IN THE COURT OF {{court}}
                Case No.: {{case_number}}

                {{client_name}}
                ... Petitioner / Respondent

                VERSUS

                {{opposite_party}}
                ... Opposite Party

                I / We, {{client_name}}, residing at {{client_address}}, hereby appoint:

                {{advocate_name}}
                Enrolment No.: {{enrolment_no}}
                {{office_address}}

                1. [Scope of appearance and representation]

                2. [Authority to file pleadings, applications and inspect records]

                Date: {{date}}
                Place: {{place}}

                Accepted:                           Executant / Client:
                {{advocate_name}}                   {{client_name}}
            """.trimIndent(),
        ),
        TemplateSpec(
            type = DraftTemplateType.AFFIDAVIT,
            subtitle = "Court caption, deponent details, numbered paras & verification",
            defaultTitle = "Affidavit",
            skeleton = """
                $HEADER_NOTE

                AFFIDAVIT

                IN THE COURT OF {{court}}
                Case No.: {{case_number}}

                {{client_name}} vs {{opposite_party}}

                I, {{client_name}}, residing at {{client_address}}, do hereby solemnly affirm and state as under:

                1. [Identity / capacity of the deponent]

                2. [Statement of facts]

                3. [Supporting statement]

                VERIFICATION
                Verified at {{place}} on {{date}} that the contents of paragraphs 1 to 3 above are true to my knowledge and belief.

                DEPONENT
                {{client_name}}
            """.trimIndent(),
        ),
        TemplateSpec(
            type = DraftTemplateType.RENT_AGREEMENT,
            subtitle = "Parties, premises, term, rent & witness slots",
            defaultTitle = "Rent Agreement",
            skeleton = """
                $HEADER_NOTE

                RENT AGREEMENT

                Made at {{place}} on {{date}}

                BETWEEN
                Landlord / First Party: {{client_name}}, {{client_address}}

                AND
                Tenant / Second Party: {{opposite_party}}

                Premises: {{premises_address}}

                1. [Term / duration of tenancy]

                2. [Monthly rent and due date]

                3. [Security deposit terms]

                4. [Utilities, maintenance and use of premises]

                5. [Notice period and termination]

                IN WITNESS WHEREOF, the parties sign below on {{date}}.

                First Party: {{client_name}}
                Second Party: {{opposite_party}}

                Witness 1: {{witness_1}}
                Witness 2: {{witness_2}}
            """.trimIndent(),
        ),
        TemplateSpec(
            type = DraftTemplateType.BAIL_APPLICATION,
            subtitle = "Court caption, FIR/case details, grounds & prayer",
            defaultTitle = "Bail Application",
            skeleton = """
                $HEADER_NOTE

                BAIL APPLICATION

                IN THE COURT OF {{court}}
                Case / Bail App. No.: {{case_number}}

                Applicant / Accused: {{client_name}}
                Address: {{client_address}}

                VERSUS

                {{opposite_party}}

                FIR / Crime No.: {{fir_number}}
                Police Station: {{police_station}}
                Sections: {{sections}}

                1. [Brief facts of the case]

                2. [Grounds for bail]

                3. [Undertaking to cooperate and abide by conditions]

                PRAYER
                4. [Prayer for grant of bail]

                Place: {{place}}
                Date: {{date}}

                Through Counsel:
                {{advocate_name}}
                Enrolment No.: {{enrolment_no}}
                {{office_address}}
            """.trimIndent(),
        ),
    )

    fun specFor(templateType: String): TemplateSpec {
        return allSpecs.firstOrNull { it.type == templateType } ?: allSpecs.first()
    }
}
