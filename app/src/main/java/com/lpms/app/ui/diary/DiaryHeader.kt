package com.lpms.app.ui.diary

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.DiaryGridLine
import com.example.ui.theme.DiaryPageBg
import com.example.ui.theme.DiaryTextPrimary
import com.example.ui.theme.DiaryTextSecondary
import com.example.ui.theme.LoraFontFamily
import com.example.ui.theme.LpmsNavy
import com.example.ui.theme.LpmsWhite
import com.lpms.app.data.DiaryDate
import com.lpms.app.data.DiaryDateHeaderInfo

private val MINI_CAL_DAYS = listOf("M", "T", "W", "T", "F", "S", "S")

@Composable
fun DiaryHeader(
    headerInfo: DiaryDateHeaderInfo,
    todayIso: String,
    datesWithCases: Set<String>,
    onSelectDate: (String) -> Unit,
    onPreviousDay: () -> Unit,
    onNextDay: () -> Unit,
    collapsed: Boolean = false,
    showWeekNumber: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val miniGridCells = remember(headerInfo.year, headerInfo.monthZeroBased) {
        DiaryDate.buildMonthGridMondayFirst(headerInfo.year, headerInfo.monthZeroBased)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(DiaryPageBg),
    ) {
        AnimatedContent(
            targetState = collapsed,
            transitionSpec = {
                fadeIn(animationSpec = tween(180)) togetherWith fadeOut(animationSpec = tween(140))
            },
            label = "diary_header_collapse",
        ) { isCollapsed ->
            if (isCollapsed) {
                CompactDiaryHeader(
                    headerInfo = headerInfo,
                    showWeekNumber = showWeekNumber,
                    onPreviousDay = onPreviousDay,
                    onNextDay = onNextDay,
                )
            } else {
                ExpandedDiaryHeader(
                    headerInfo = headerInfo,
                    todayIso = todayIso,
                    datesWithCases = datesWithCases,
                    miniGridCells = miniGridCells,
                    showWeekNumber = showWeekNumber,
                    onSelectDate = onSelectDate,
                    onPreviousDay = onPreviousDay,
                    onNextDay = onNextDay,
                )
            }
        }

        // Thin dark-grey line below header
        HorizontalDivider(
            thickness = 1.dp,
            color = DiaryGridLine,
        )
    }
}

@Composable
private fun CompactDiaryHeader(
    headerInfo: DiaryDateHeaderInfo,
    showWeekNumber: Boolean,
    onPreviousDay: () -> Unit,
    onNextDay: () -> Unit,
) {
    val compactDate = remember(headerInfo.isoDate) {
        DiaryDate.formatFullDate(headerInfo.isoDate)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .testTag("diary_compact_header"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "$compactDate · ${headerInfo.weekdayName}",
                fontFamily = LoraFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = DiaryTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (showWeekNumber) {
                Text(
                    text = "W${headerInfo.weekOfYear}",
                    fontFamily = LoraFontFamily,
                    fontSize = 11.sp,
                    color = DiaryTextSecondary,
                    maxLines = 1,
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            IconButton(
                onClick = onPreviousDay,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(34.dp)
                    .testTag("diary_prev_day"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                    contentDescription = stringResource(R.string.cd_prev_day),
                    tint = LpmsNavy,
                    modifier = Modifier.size(20.dp),
                )
            }
            IconButton(
                onClick = onNextDay,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(34.dp)
                    .testTag("diary_next_day"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = stringResource(R.string.cd_next_day),
                    tint = LpmsNavy,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun ExpandedDiaryHeader(
    headerInfo: DiaryDateHeaderInfo,
    todayIso: String,
    datesWithCases: Set<String>,
    miniGridCells: List<String?>,
    showWeekNumber: Boolean,
    onSelectDate: (String) -> Unit,
    onPreviousDay: () -> Unit,
    onNextDay: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        // Left side: Week & Day-of-year, large day number, weekday name, and Prev/Next arrows
        Column(
            modifier = Modifier
                .weight(0.44f)
                .padding(end = 8.dp),
        ) {
            if (showWeekNumber) {
                Text(
                    text = "Week ${headerInfo.weekOfYear} - Day ${headerInfo.dayOfYear}",
                    fontFamily = LoraFontFamily,
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    color = DiaryTextSecondary,
                    modifier = Modifier.testTag("diary_week_day_label"),
                )
                Spacer(modifier = Modifier.height(4.dp))
            }

            Text(
                text = headerInfo.dayOfMonth.toString(),
                fontFamily = LoraFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 46.sp,
                lineHeight = 50.sp,
                color = DiaryTextPrimary,
                modifier = Modifier.testTag("diary_day_number"),
            )

            Text(
                text = headerInfo.weekdayName,
                fontFamily = LoraFontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 16.sp,
                lineHeight = 20.sp,
                color = DiaryTextPrimary,
                modifier = Modifier.testTag("diary_weekday_name"),
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                IconButton(
                    onClick = onPreviousDay,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(36.dp)
                        .testTag("diary_prev_day"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = stringResource(R.string.cd_prev_day),
                        tint = LpmsNavy,
                        modifier = Modifier.size(22.dp),
                    )
                }
                IconButton(
                    onClick = onNextDay,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(36.dp)
                        .testTag("diary_next_day"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = stringResource(R.string.cd_next_day),
                        tint = LpmsNavy,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }

        // Right side: MONTH YEAR + interactive mini month calendar (M T W T F S S)
        Column(
            modifier = Modifier.weight(0.56f),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = headerInfo.monthYearUpper,
                fontFamily = LoraFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                letterSpacing = 0.8.sp,
                color = LpmsNavy,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("diary_month_year"),
            )

            Spacer(modifier = Modifier.height(4.dp))

            // M T W T F S S header row
            Row(modifier = Modifier.fillMaxWidth()) {
                MINI_CAL_DAYS.forEach { label ->
                    Text(
                        text = label,
                        fontFamily = LoraFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.5.sp,
                        color = DiaryTextSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            Spacer(modifier = Modifier.height(2.dp))

            // Mini month calendar day rows
            val weeks = miniGridCells.chunked(7)
            weeks.forEach { week ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    week.forEach { dayIso ->
                        if (dayIso == null) {
                            Spacer(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(19.dp),
                            )
                        } else {
                            val dayNum = DiaryDate.parseParts(dayIso).third
                            val isCurrentPage = dayIso == headerInfo.isoDate
                            val isToday = dayIso == todayIso
                            val hasCases = dayIso in datesWithCases

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(19.dp)
                                    .padding(horizontal = 1.dp, vertical = 0.5.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .then(
                                        when {
                                            isCurrentPage -> Modifier.background(LpmsNavy)
                                            isToday -> Modifier.border(
                                                width = 1.dp,
                                                color = LpmsNavy,
                                                shape = RoundedCornerShape(4.dp),
                                            )
                                            else -> Modifier
                                        },
                                    )
                                    .clickable { onSelectDate(dayIso) }
                                    .testTag("mini_cal_$dayIso"),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = dayNum.toString(),
                                    fontFamily = LoraFontFamily,
                                    fontSize = 9.5.sp,
                                    lineHeight = 11.sp,
                                    fontWeight = if (isCurrentPage || hasCases) {
                                        FontWeight.Bold
                                    } else {
                                        FontWeight.Normal
                                    },
                                    color = when {
                                        isCurrentPage -> LpmsWhite
                                        hasCases -> LpmsNavy
                                        else -> DiaryTextPrimary
                                    },
                                    textAlign = TextAlign.Center,
                                )

                                if (hasCases && !isCurrentPage) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .padding(bottom = 1.dp)
                                            .size(2.5.dp)
                                            .clip(CircleShape)
                                            .background(LpmsNavy),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
