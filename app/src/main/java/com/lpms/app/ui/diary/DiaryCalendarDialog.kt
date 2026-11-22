package com.lpms.app.ui.diary

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.ui.theme.AppTheme
import com.example.ui.theme.CardCornerShape
import com.example.ui.theme.ModuleColorPair
import com.lpms.app.data.DiaryDate

private val WEEKDAY_LABELS = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")

@Composable
fun DiaryCalendarDialog(
    title: String,
    selectedDate: String?,
    initialMonthDate: String,
    datesWithCases: Set<String>,
    showTodayShortcut: Boolean,
    showClearAction: Boolean = false,
    accentColors: ModuleColorPair = AppTheme.moduleColors.diary,
    onDateSelected: (String) -> Unit,
    onClearDate: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val todayIso = remember { DiaryDate.today() }
    val initialParts = remember(initialMonthDate) { DiaryDate.parseParts(initialMonthDate) }
    var displayYear by remember(initialMonthDate) { mutableIntStateOf(initialParts.first) }
    var displayMonth by remember(initialMonthDate) { mutableIntStateOf(initialParts.second) }

    val gridCells = remember(displayYear, displayMonth) {
        DiaryDate.buildMonthGridMondayFirst(displayYear, displayMonth)
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = CardCornerShape,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 380.dp)
                .testTag("diary_calendar_dialog"),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(accentColors.container)
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelMedium,
                        color = accentColors.content,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = selectedDate?.let { DiaryDate.formatFullDate(it) }
                            ?: DiaryDate.formatMonthYear(displayYear, displayMonth),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    IconButton(
                        onClick = {
                            val (y, m) = DiaryDate.shiftMonth(displayYear, displayMonth, -1)
                            displayYear = y
                            displayMonth = m
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("calendar_prev_month"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                            contentDescription = stringResource(R.string.cd_prev_month),
                            tint = accentColors.content,
                        )
                    }

                    Text(
                        text = DiaryDate.formatMonthYear(displayYear, displayMonth),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )

                    IconButton(
                        onClick = {
                            val (y, m) = DiaryDate.shiftMonth(displayYear, displayMonth, 1)
                            displayYear = y
                            displayMonth = m
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("calendar_next_month"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = stringResource(R.string.cd_next_month),
                            tint = accentColors.content,
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp),
                ) {
                    WEEKDAY_LABELS.forEach { dayLabel ->
                        Text(
                            text = dayLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                val rows = gridCells.chunked(7)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    rows.forEach { week ->
                        Row(modifier = Modifier.fillMaxWidth()) {
                            week.forEach { isoDate ->
                                if (isoDate == null) {
                                    Spacer(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(44.dp),
                                    )
                                } else {
                                    val dayNumber = DiaryDate.parseParts(isoDate).third
                                    val isSelected = isoDate == selectedDate
                                    val isToday = isoDate == todayIso
                                    val hasCases = isoDate in datesWithCases

                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(44.dp)
                                            .padding(2.dp)
                                            .clip(CircleShape)
                                            .then(
                                                when {
                                                    isSelected -> Modifier.background(accentColors.content)
                                                    isToday -> Modifier.border(
                                                        width = 1.5.dp,
                                                        color = accentColors.content,
                                                        shape = CircleShape,
                                                    )
                                                    else -> Modifier
                                                }
                                            )
                                            .clickable { onDateSelected(isoDate) }
                                            .testTag("calendar_day_$isoDate"),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center,
                                        ) {
                                            Text(
                                                text = dayNumber.toString(),
                                                style = MaterialTheme.typography.bodyMedium.copy(
                                                    fontWeight = if (isSelected || isToday) {
                                                        FontWeight.SemiBold
                                                    } else {
                                                        FontWeight.Normal
                                                    },
                                                ),
                                                color = when {
                                                    isSelected -> accentColors.onAccent
                                                    isToday -> accentColors.content
                                                    else -> MaterialTheme.colorScheme.onSurface
                                                },
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Box(
                                                modifier = Modifier
                                                    .size(5.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        when {
                                                            !hasCases -> Color.Transparent
                                                            isSelected -> accentColors.onAccent
                                                            else -> accentColors.content
                                                        }
                                                    ),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row {
                        if (showTodayShortcut) {
                            TextButton(
                                onClick = { onDateSelected(todayIso) },
                                modifier = Modifier.testTag("calendar_today_shortcut"),
                            ) {
                                Text(
                                    text = stringResource(R.string.diary_today),
                                    color = accentColors.content,
                                )
                            }
                        }
                        if (showClearAction && onClearDate != null && selectedDate != null) {
                            TextButton(
                                onClick = onClearDate,
                                modifier = Modifier.testTag("calendar_clear_date"),
                            ) {
                                Text(
                                    text = stringResource(R.string.diary_clear_date),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("calendar_cancel"),
                    ) {
                        Text(
                            text = stringResource(R.string.diary_cancel),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }
    }
}
