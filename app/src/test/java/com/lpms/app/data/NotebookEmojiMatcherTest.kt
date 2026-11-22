package com.lpms.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NotebookEmojiMatcherTest {

    @Test
    fun matchesEnglishLegalAndDomainKeywords() {
        assertEquals("\u2696\uFE0F", NotebookEmojiMatcher.matchEmoji("Civil Procedure Code & Case Law"))
        assertEquals("\uD83D\uDE94", NotebookEmojiMatcher.matchEmoji("Bail Application under CrPC"))
        assertEquals("\uD83C\uDFE0", NotebookEmojiMatcher.matchEmoji("Rent and Property Dispute"))
        assertEquals("\uD83D\uDC68\u200D\uD83D\uDC69\u200D\uD83D\uDC67", NotebookEmojiMatcher.matchEmoji("Family Divorce Maintenance"))
        assertEquals("\uD83D\uDCC4", NotebookEmojiMatcher.matchEmoji("Commercial Agreement Drafting"))
        assertEquals("\uD83D\uDEE1\uFE0F", NotebookEmojiMatcher.matchEmoji("Cyber Crime & IT Act"))
        assertEquals("\uD83D\uDCA1", NotebookEmojiMatcher.matchEmoji("Property Rights & Patent IPR"))
        assertEquals("\uD83E\uDE7A", NotebookEmojiMatcher.matchEmoji("Medical Negligence Notes"))
        assertEquals("\uD83E\uDDE0", NotebookEmojiMatcher.matchEmoji("Forensic Psychology"))
        assertEquals("\uD83D\uDC69", NotebookEmojiMatcher.matchEmoji("Women Safety & Gender Law"))
        assertEquals("\uD83D\uDCB0", NotebookEmojiMatcher.matchEmoji("GST & Income Tax Appeals"))
        assertEquals("\u2696\uFE0F", NotebookEmojiMatcher.matchEmoji("Random Untitled Notes"))
        assertEquals("\u2696\uFE0F", NotebookEmojiMatcher.matchEmoji(""))
    }

    @Test
    fun matchesHindiKeywords() {
        assertEquals("\uD83E\uDDE0", NotebookEmojiMatcher.matchEmoji("मनोविज्ञान और कानून"))
        assertEquals("\uD83D\uDE94", NotebookEmojiMatcher.matchEmoji("जमानत और पुलिस रिपोर्ट"))
        assertEquals("\uD83C\uDFE0", NotebookEmojiMatcher.matchEmoji("जमीन और संपत्ति विवाद"))
        assertEquals("\uD83D\uDC68\u200D\uD83D\uDC69\u200D\uD83D\uDC67", NotebookEmojiMatcher.matchEmoji("पारिवारिक तलाक मामला"))
        assertEquals("\uD83D\uDCB0", NotebookEmojiMatcher.matchEmoji("टैक्स और बैंक वसूली"))
        assertEquals("\uD83D\uDC69", NotebookEmojiMatcher.matchEmoji("महिला अधिकार"))
    }

    @Test
    fun wordBoundaryPreventsFalseCyberMatchForWrit() {
        assertEquals("\uD83C\uDFDB\uFE0F", NotebookEmojiMatcher.matchEmoji("Writ Petition Article 226"))
    }

    @Test
    fun pickerContainsFortyUniqueEmojis() {
        assertEquals(40, NotebookEmojiMatcher.pickerEmojis.size)
        assertEquals(40, NotebookEmojiMatcher.pickerEmojis.distinct().size)
        assertTrue(NotebookEmojiMatcher.DEFAULT_EMOJI in NotebookEmojiMatcher.pickerEmojis)
    }
}
