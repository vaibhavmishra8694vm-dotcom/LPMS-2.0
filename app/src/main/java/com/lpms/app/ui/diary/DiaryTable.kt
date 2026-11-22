package com.lpms.app.ui.diary

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.DiaryGridLine
import com.example.ui.theme.DiaryHeaderRowBg
import com.example.ui.theme.DiaryPageBg
import com.example.ui.theme.DiaryTextPrimary
import com.example.ui.theme.DiaryTextSecondary
import com.example.ui.theme.LoraFontFamily
import com.lpms.app.data.CaseEntity
import com.lpms.app.data.DiaryDateHeaderInfo
import com.lpms.app.data.DiaryEntry
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val DEFAULT_ROW_COUNT = 20

@Composable
fun DiaryTable(
    headerInfo: DiaryDateHeaderInfo,
    entries: List<DiaryEntry>,
    existingCases: List<CaseEntity>,
    onRowTextChange: (rowIndex: Int, caseNumber: String, court: String, parties: String, positionStage: String) -> Unit,
    onSelectExistingCase: (rowIndex: Int, existingCaseId: Long) -> Unit,
    onOpenCaseDetail: (Long) -> Unit,
    onPickPreviousDate: (rowIndex: Int, currentPreviousDate: String?) -> Unit,
    onPickNextDate: (rowIndex: Int, currentNextDate: String?) -> Unit,
    onLongPressRow: (DiaryEntry) -> Unit,
    flushSaveTrigger: Int = 0,
    onRowFocusChanged: (rowIndex: Int, focused: Boolean) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    val rowMap = remember(entries) {
        val map = LinkedHashMap<Int, DiaryEntry>()
        entries.forEach { entry ->
            var slot = entry.hearing.rowIndex.coerceAtLeast(0)
            while (map.containsKey(slot)) {
                slot++
            }
            map[slot] = entry
        }
        map
    }

    val maxOccupiedIndex = rowMap.keys.maxOrNull() ?: -1
    val totalRowCount = maxOf(DEFAULT_ROW_COUNT, maxOccupiedIndex + 3)

    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(bottom = 72.dp),
        modifier = modifier
            .fillMaxSize()
            .background(DiaryPageBg)
            .testTag("diary_table_${headerInfo.isoDate}"),
    ) {
        item(key = "table_header_${headerInfo.isoDate}") {
            DiaryTableHeaderRow(
                modifier = Modifier
                    .padding(horizontal = 6.dp)
                    .padding(top = 6.dp),
            )
        }

        items(
            count = totalRowCount,
            key = { rowIndex -> "${headerInfo.isoDate}_row_$rowIndex" },
        ) { rowIndex ->
            val entry = rowMap[rowIndex]
            DiaryRow(
                pageDate = headerInfo.isoDate,
                rowIndex = rowIndex,
                entry = entry,
                existingCases = existingCases,
                onTextChange = { caseNumber, court, parties, positionStage ->
                    onRowTextChange(rowIndex, caseNumber, court, parties, positionStage)
                },
                onSelectExistingCase = { caseId ->
                    onSelectExistingCase(rowIndex, caseId)
                },
                onOpenCaseDetail = onOpenCaseDetail,
                onPickPreviousDate = {
                    onPickPreviousDate(rowIndex, entry?.hearing?.previousDate)
                },
                onPickNextDate = {
                    onPickNextDate(rowIndex, entry?.hearing?.nextDate)
                },
                onLongPressRow = onLongPressRow,
                flushSaveTrigger = flushSaveTrigger,
                onCellFocusChanged = { focused ->
                    onRowFocusChanged(rowIndex, focused)
                    if (focused) {
                        coroutineScope.launch {
                            delay(200)
                            val itemIndex = rowIndex + 1 // +1 for table header item
                            val visible = listState.layoutInfo.visibleItemsInfo
                            val targetInfo = visible.firstOrNull { it.index == itemIndex }
                            val viewportHeight = listState.layoutInfo.viewportEndOffset -
                                listState.layoutInfo.viewportStartOffset
                            val needsScroll = targetInfo == null ||
                                targetInfo.offset < 0 ||
                                targetInfo.offset + targetInfo.size > (viewportHeight * 0.78f).toInt()
                            if (needsScroll) {
                                listState.animateScrollToItem(
                                    index = itemIndex,
                                    scrollOffset = -(viewportHeight / 6).coerceAtLeast(0),
                                )
                            }
                        }
                    }
                },
                modifier = Modifier.padding(horizontal = 6.dp),
            )
        }

        item(key = "footer_${headerInfo.isoDate}") {
            DiaryPageFooter(
                pageNumber = headerInfo.dayOfYear,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 14.dp),
            )
        }
    }
}

@Composable
private fun DiaryTableHeaderRow(modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxWidth()) {
        HorizontalDivider(
            thickness = 0.75.dp,
            color = DiaryGridLine,
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .background(DiaryHeaderRowBg),
        ) {
            GridVerticalLine()

            HeaderCell(
                text = stringResource(R.string.diary_col_previous_date),
                modifier = Modifier.weight(COL_PREV_DATE_WEIGHT),
            )

            GridVerticalLine()

            HeaderCell(
                text = stringResource(R.string.diary_col_case_court),
                modifier = Modifier.weight(COL_CASE_COURT_WEIGHT),
            )

            GridVerticalLine()

            HeaderCell(
                text = stringResource(R.string.diary_col_party_name),
                modifier = Modifier.weight(COL_PARTIES_WEIGHT),
            )

            GridVerticalLine()

            HeaderCell(
                text = stringResource(R.string.diary_col_position_stage),
                modifier = Modifier.weight(COL_POSITION_WEIGHT),
            )

            GridVerticalLine()

            HeaderCell(
                text = stringResource(R.string.diary_col_next_date),
                modifier = Modifier.weight(COL_NEXT_DATE_WEIGHT),
            )

            GridVerticalLine()
        }

        HorizontalDivider(
            thickness = 0.75.dp,
            color = DiaryGridLine,
        )
    }
}

@Composable
private fun HeaderCell(
    text: String,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxHeight()
            .padding(horizontal = 3.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            fontFamily = LoraFontFamily,
            fontStyle = FontStyle.Italic,
            fontWeight = FontWeight.SemiBold,
            fontSize = 10.5.sp,
            lineHeight = 13.sp,
            color = DiaryTextPrimary,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun DiaryPageFooter(
    pageNumber: Int,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = pageNumber.toString(),
            fontFamily = LoraFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 11.sp,
            color = DiaryTextSecondary,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .testTag("diary_footer_page_number"),
        )

        Text(
            text = stringResource(R.string.diary_footer_quote),
            fontFamily = LoraFontFamily,
            fontStyle = FontStyle.Italic,
            fontSize = 10.5.sp,
            lineHeight = 14.sp,
            color = DiaryTextSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .padding(horizontal = 36.dp)
                .testTag("diary_footer_quote"),
        )
    }
}
