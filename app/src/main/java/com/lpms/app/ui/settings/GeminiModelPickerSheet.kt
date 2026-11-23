package com.lpms.app.ui.settings

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.AppTheme
import com.example.ui.theme.PillShape
import com.lpms.app.data.GeminiModelCatalog
import com.lpms.app.data.GeminiModelInfo
import com.lpms.app.data.GeminiModelTier
import com.lpms.app.ui.components.lpmsTonalTextFieldColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GeminiModelPickerSheet(
    uiState: GeminiModelPickerUiState,
    selectedModelId: String,
    onSelectModel: (String) -> Unit,
    onRefreshList: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val moduleColors = AppTheme.moduleColors
    val accent = moduleColors.research

    val isCurrentCustom = remember(uiState.models, selectedModelId) {
        uiState.models.none { it.id.equals(selectedModelId, ignoreCase = true) }
    }
    var showCustomField by remember(isCurrentCustom) { mutableStateOf(isCurrentCustom) }
    var customModelDraft by remember(selectedModelId, isCurrentCustom) {
        mutableStateOf(if (isCurrentCustom) selectedModelId else "")
    }
    val isBusy = uiState.isLoading || uiState.isCheckingModel

    ModalBottomSheet(
        onDismissRequest = { if (!uiState.isCheckingModel) onDismiss() },
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.testTag("gemini_model_picker_sheet"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
        ) {
            // Header row: title + Refresh list button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.settings_gemini_model_sheet_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    onClick = onRefreshList,
                    enabled = !isBusy,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("gemini_models_refresh_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        tint = if (isBusy) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            accent.content
                        },
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.settings_gemini_model_refresh),
                        color = if (isBusy) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            accent.content
                        },
                    )
                }
            }

            if (isBusy) {
                Spacer(modifier = Modifier.height(6.dp))
                LinearProgressIndicator(
                    color = accent.content,
                    trackColor = accent.container,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(PillShape),
                )
                if (uiState.isCheckingModel) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.settings_gemini_model_checking),
                        style = MaterialTheme.typography.bodySmall,
                        color = accent.content,
                        modifier = Modifier.testTag("gemini_model_checking_label"),
                    )
                }
            }

            if (uiState.fallbackNote != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("gemini_models_fallback_note"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = uiState.fallbackNote,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            if (uiState.selectionError != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = moduleColors.destructive.container,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("gemini_model_error_banner"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = moduleColors.destructive.content,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = uiState.selectionError,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontWeight = FontWeight.Medium,
                            ),
                            color = moduleColors.destructive.content,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Scrollable single-choice list of models
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .testTag("gemini_models_list"),
                contentPadding = PaddingValues(vertical = 2.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(
                    items = uiState.models,
                    key = { it.id },
                ) { model ->
                    val isSelected = model.id.equals(selectedModelId, ignoreCase = true)
                    GeminiModelChoiceRow(
                        model = model,
                        selected = isSelected,
                        enabled = !uiState.isCheckingModel,
                        onClick = { onSelectModel(model.id) },
                    )
                }

                // Custom model ID entry
                item(key = "custom_model_entry") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp),
                    ) {
                        HorizontalDivider(
                            thickness = 1.dp,
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable(enabled = !uiState.isCheckingModel) {
                                    showCustomField = !showCustomField
                                }
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                                .testTag("gemini_custom_model_toggle"),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = null,
                                tint = accent.content,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = stringResource(R.string.settings_gemini_model_custom_button),
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontWeight = FontWeight.Medium,
                                ),
                                color = accent.content,
                            )
                        }

                        if (showCustomField) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                TextField(
                                    value = customModelDraft,
                                    onValueChange = { customModelDraft = it },
                                    placeholder = {
                                        Text(
                                            stringResource(
                                                R.string.settings_gemini_model_custom_hint,
                                            ),
                                        )
                                    },
                                    singleLine = true,
                                    enabled = !uiState.isCheckingModel,
                                    keyboardOptions = KeyboardOptions(autoCorrectEnabled = false),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = lpmsTonalTextFieldColors(accentColor = accent.content),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("gemini_custom_model_input"),
                                )
                                Button(
                                    onClick = { onSelectModel(customModelDraft) },
                                    enabled = customModelDraft.trim().isNotEmpty() &&
                                        !uiState.isCheckingModel,
                                    shape = PillShape,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = accent.content,
                                        contentColor = accent.onAccent,
                                    ),
                                    contentPadding = PaddingValues(
                                        horizontal = 16.dp,
                                        vertical = 12.dp,
                                    ),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("gemini_custom_model_apply"),
                                ) {
                                    Text(
                                        text = stringResource(
                                            R.string.settings_gemini_model_custom_apply,
                                        ),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(
                thickness = 1.dp,
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
            )
            Spacer(modifier = Modifier.height(8.dp))

            // Clickable pricing link (no hardcoded prices)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable {
                        runCatching {
                            val intent = Intent(
                                Intent.ACTION_VIEW,
                                Uri.parse(GeminiModelCatalog.PRICING_URL),
                            )
                            context.startActivity(intent)
                        }
                    }
                    .padding(horizontal = 6.dp, vertical = 8.dp)
                    .testTag("gemini_pricing_link"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.settings_gemini_pricing_link),
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = accent.content,
                        textDecoration = TextDecoration.Underline,
                    ),
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                    contentDescription = null,
                    tint = accent.content,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
private fun GeminiModelChoiceRow(
    model: GeminiModelInfo,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val moduleColors = AppTheme.moduleColors
    val accent = moduleColors.research
    val tokenLimitText = remember(model.inputTokenLimit) {
        GeminiModelCatalog.formatTokenLimit(model.inputTokenLimit)
    }

    val (tagBg, tagFg) = when (model.tier) {
        GeminiModelTier.FLASH_LITE ->
            moduleColors.statusActive.container to moduleColors.statusActive.content
        GeminiModelTier.FLASH ->
            accent.container to accent.content
        GeminiModelTier.PRO ->
            moduleColors.homeNav.container to moduleColors.homeNav.content
        GeminiModelTier.OTHER ->
            MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (selected) {
            accent.container.copy(alpha = 0.45f)
        } else {
            moduleColors.tonalCardBg
        },
        border = if (selected) {
            BorderStroke(1.dp, accent.content.copy(alpha = 0.6f))
        } else {
            null
        },
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .testTag("gemini_model_option_${model.id}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 60.dp)
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RadioButton(
                selected = selected,
                onClick = onClick,
                enabled = enabled,
                colors = RadioButtonDefaults.colors(
                    selectedColor = accent.content,
                    unselectedColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = model.displayName,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (model.tagLabel.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .clip(PillShape)
                                .background(tagBg)
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = model.tagLabel,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = tagFg,
                                maxLines = 1,
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                val metaLine = if (tokenLimitText != null) {
                    "${model.id} · $tokenLimitText"
                } else {
                    model.id
                }
                Text(
                    text = metaLine,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
