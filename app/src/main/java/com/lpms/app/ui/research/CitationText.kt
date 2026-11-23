package com.lpms.app.ui.research

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.AppTheme

private val CITATION_GROUP_REGEX = Regex("\\[(\\d+(?:\\s*,\\s*\\d+)*)\\]")
private val BOLD_SPAN_REGEX = Regex("\\*\\*(.+?)\\*\\*")

/**
 * Renders Gemini answer text with inline citation markers like [1] or [1, 2]
 * displayed as small tappable coral chips that jump directly to the cited source and page.
 */
@Composable
fun CitationText(
    text: String,
    passages: List<ChatPassage>,
    onCitationClick: (ChatPassage) -> Unit,
    modifier: Modifier = Modifier,
) {
    val researchColors = AppTheme.moduleColors.research
    val passageByNumber = remember(passages) { passages.associateBy { it.number } }
    val citedNumbers = remember(text, passageByNumber) {
        val nums = linkedSetOf<Int>()
        for (match in CITATION_GROUP_REGEX.findAll(text)) {
            match.groupValues[1]
                .split(',')
                .mapNotNull { it.trim().toIntOrNull() }
                .filter { it in passageByNumber }
                .forEach { nums.add(it) }
        }
        nums
    }

    val annotated = remember(text, passageByNumber) {
        buildAnnotatedString {
            var cursor = 0
            for (match in CITATION_GROUP_REGEX.findAll(text)) {
                val start = match.range.first
                if (start > cursor) {
                    appendFormattedSegment(text.substring(cursor, start))
                }
                val numbers = match.groupValues[1]
                    .split(',')
                    .mapNotNull { it.trim().toIntOrNull() }
                val validNumbers = numbers.filter { it in passageByNumber }
                if (validNumbers.isEmpty()) {
                    append(match.value)
                } else {
                    validNumbers.forEachIndexed { idx, num ->
                        if (idx > 0) append(" ")
                        appendInlineContent(id = "cite_$num", alternateText = "[$num]")
                    }
                }
                cursor = match.range.last + 1
            }
            if (cursor < text.length) {
                appendFormattedSegment(text.substring(cursor))
            }
        }
    }

    val inlineContent: Map<String, InlineTextContent> = citedNumbers.associate { num ->
        val passage = passageByNumber.getValue(num)
        val openDesc = stringResource(R.string.cd_open_citation, num, passage.sourceTitle)
        "cite_$num" to InlineTextContent(
            placeholder = Placeholder(
                width = 24.sp,
                height = 20.sp,
                placeholderVerticalAlign = PlaceholderVerticalAlign.TextCenter,
            ),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 2.dp, vertical = 1.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(researchColors.container)
                    .clickable { onCitationClick(passage) }
                    .semantics { contentDescription = openDesc }
                    .testTag("chat_citation_chip_$num"),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = num.toString(),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        lineHeight = 12.sp,
                    ),
                    color = researchColors.content,
                )
            }
        }
    }

    Text(
        text = annotated,
        inlineContent = inlineContent,
        style = MaterialTheme.typography.bodyMedium.copy(
            lineHeight = 22.sp,
        ),
        color = MaterialTheme.colorScheme.onSurface,
        modifier = modifier,
    )
}

private fun androidx.compose.ui.text.AnnotatedString.Builder.appendFormattedSegment(
    segment: String,
) {
    var pos = 0
    for (match in BOLD_SPAN_REGEX.findAll(segment)) {
        val start = match.range.first
        if (start > pos) {
            append(segment.substring(pos, start))
        }
        withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) {
            append(match.groupValues[1])
        }
        pos = match.range.last + 1
    }
    if (pos < segment.length) {
        append(segment.substring(pos))
    }
}
