package com.lpms.app.ui.settings

import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DataUsage
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.ShortText
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.AppTheme
import com.example.ui.theme.CardCornerShape
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.PillShape
import com.lpms.app.data.DailyGeminiUsage
import com.lpms.app.data.GeminiSettings
import com.lpms.app.data.GeminiSettingsRepository
import com.lpms.app.ui.components.lpmsTonalTextFieldColors
import java.text.NumberFormat

@Composable
fun GeminiSettingsSection(
    geminiSettings: GeminiSettings,
    savedApiKey: String,
    usage: DailyGeminiUsage,
    testState: GeminiConnectionTestState,
    onToggleUseGemini: (Boolean) -> Unit,
    onSaveApiKey: (String) -> Unit,
    onRemoveApiKey: () -> Unit,
    onSaveModelName: (String) -> Unit,
    onResetModelName: () -> Unit,
    onClickMaxAnswerLength: () -> Unit,
    onToggleSanitizeQuestions: (Boolean) -> Unit,
    onTestConnection: () -> Unit,
    onResetUsageCounter: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val moduleColors = AppTheme.moduleColors
    val accent = moduleColors.research

    var apiKeyDraft by remember { mutableStateOf(savedApiKey) }
    var apiKeyVisible by remember { mutableStateOf(false) }
    var modelDraft by remember { mutableStateOf(geminiSettings.modelName) }

    LaunchedEffect(savedApiKey) {
        apiKeyDraft = savedApiKey
    }
    LaunchedEffect(geminiSettings.modelName) {
        modelDraft = geminiSettings.modelName
    }

    val clipboardEmptyMsg = stringResource(R.string.settings_gemini_clipboard_empty)
    val modelSavedMsg = stringResource(R.string.settings_gemini_model_saved_msg)
    val modelResetMsg = stringResource(R.string.settings_gemini_model_reset_msg)
    val counterResetMsg = stringResource(R.string.settings_gemini_counter_reset_msg)
    val numberFormat = remember { NumberFormat.getIntegerInstance() }

    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.settings_section_ai_gemini).uppercase(),
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 11.5.sp,
            letterSpacing = 0.8.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 12.dp, bottom = 8.dp),
        )

        Surface(
            shape = CardCornerShape,
            color = moduleColors.tonalCardBg,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // 1. Use Gemini for answers switch
                val useGeminiSubtitle = when {
                    geminiSettings.isGeminiActive ->
                        stringResource(R.string.settings_gemini_use_desc_active)
                    geminiSettings.useGeminiForAnswers && !geminiSettings.hasApiKey ->
                        stringResource(R.string.settings_gemini_use_desc_no_key)
                    else ->
                        stringResource(R.string.settings_gemini_use_desc_offline)
                }
                GeminiSwitchRow(
                    icon = Icons.Rounded.AutoAwesome,
                    iconTint = accent.content,
                    iconBg = accent.container,
                    title = stringResource(R.string.settings_gemini_use_label),
                    subtitle = useGeminiSubtitle,
                    checked = geminiSettings.useGeminiForAnswers,
                    onCheckedChange = onToggleUseGemini,
                    testTag = "settings_gemini_use_switch",
                )

                GeminiGroupDivider()

                // 2. Gemini API key
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        GeminiIconBadge(
                            icon = Icons.Rounded.Key,
                            tint = accent.content,
                            bg = accent.container,
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Text(
                            text = stringResource(R.string.settings_gemini_api_key_label),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Medium,
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        Surface(
                            shape = PillShape,
                            color = if (geminiSettings.hasApiKey) {
                                moduleColors.statusActive.container
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            },
                        ) {
                            Text(
                                text = stringResource(
                                    if (geminiSettings.hasApiKey) {
                                        R.string.settings_gemini_key_saved_badge
                                    } else {
                                        R.string.settings_gemini_key_not_set_badge
                                    },
                                ),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = if (geminiSettings.hasApiKey) {
                                    moduleColors.statusActive.content
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    TextField(
                        value = apiKeyDraft,
                        onValueChange = { apiKeyDraft = it },
                        placeholder = {
                            Text(stringResource(R.string.settings_gemini_api_key_hint))
                        },
                        singleLine = true,
                        visualTransformation = if (apiKeyVisible) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            autoCorrectEnabled = false,
                        ),
                        trailingIcon = {
                            IconButton(
                                onClick = { apiKeyVisible = !apiKeyVisible },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("gemini_api_key_visibility_toggle"),
                            ) {
                                Icon(
                                    imageVector = if (apiKeyVisible) {
                                        Icons.Rounded.VisibilityOff
                                    } else {
                                        Icons.Rounded.Visibility
                                    },
                                    contentDescription = stringResource(
                                        R.string.cd_toggle_api_key_visibility,
                                    ),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        },
                        shape = RoundedCornerShape(16.dp),
                        colors = lpmsTonalTextFieldColors(accentColor = accent.content),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("gemini_api_key_input"),
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = stringResource(R.string.settings_gemini_api_key_help),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedButton(
                            onClick = {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE)
                                    as? ClipboardManager
                                val pasted = clipboard?.primaryClip
                                    ?.takeIf { it.itemCount > 0 }
                                    ?.getItemAt(0)
                                    ?.coerceToText(context)
                                    ?.toString()
                                    ?.trim()
                                    .orEmpty()
                                if (pasted.isEmpty()) {
                                    onShowMessage(clipboardEmptyMsg)
                                } else {
                                    apiKeyDraft = pasted
                                }
                            },
                            shape = PillShape,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("gemini_api_key_paste_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentPaste,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.settings_gemini_action_paste))
                        }

                        Button(
                            onClick = { onSaveApiKey(apiKeyDraft) },
                            enabled = apiKeyDraft.trim().isNotEmpty(),
                            shape = PillShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = accent.content,
                                contentColor = accent.onAccent,
                            ),
                            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("gemini_api_key_save_button"),
                        ) {
                            Text(stringResource(R.string.action_save))
                        }

                        Spacer(modifier = Modifier.weight(1f))

                        if (geminiSettings.hasApiKey) {
                            TextButton(
                                onClick = {
                                    apiKeyDraft = ""
                                    apiKeyVisible = false
                                    onRemoveApiKey()
                                },
                                colors = ButtonDefaults.textButtonColors(
                                    contentColor = moduleColors.destructive.content,
                                ),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("gemini_api_key_remove_button"),
                            ) {
                                Text(stringResource(R.string.settings_gemini_action_remove))
                            }
                        }
                    }
                }

                GeminiGroupDivider()

                // 3. Model name with Reset button
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        GeminiIconBadge(
                            icon = Icons.Rounded.Tune,
                            tint = accent.content,
                            bg = accent.container,
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Text(
                            text = stringResource(R.string.settings_gemini_model_label),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Medium,
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    TextField(
                        value = modelDraft,
                        onValueChange = { modelDraft = it },
                        placeholder = {
                            Text(stringResource(R.string.settings_gemini_model_hint))
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false),
                        shape = RoundedCornerShape(16.dp),
                        colors = lpmsTonalTextFieldColors(accentColor = accent.content),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("gemini_model_input"),
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    val trimmedModel = modelDraft.trim()
                    val isModelDirty =
                        trimmedModel.isNotBlank() && trimmedModel != geminiSettings.modelName
                    val isDefaultModel =
                        trimmedModel == GeminiSettingsRepository.DEFAULT_GEMINI_MODEL &&
                            geminiSettings.modelName == GeminiSettingsRepository.DEFAULT_GEMINI_MODEL

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Button(
                            onClick = {
                                onSaveModelName(trimmedModel)
                                onShowMessage(modelSavedMsg)
                            },
                            enabled = isModelDirty,
                            shape = PillShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = accent.content,
                                contentColor = accent.onAccent,
                            ),
                            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("gemini_model_save_button"),
                        ) {
                            Text(stringResource(R.string.action_save))
                        }

                        OutlinedButton(
                            onClick = {
                                modelDraft = GeminiSettingsRepository.DEFAULT_GEMINI_MODEL
                                onResetModelName()
                                onShowMessage(modelResetMsg)
                            },
                            enabled = !isDefaultModel,
                            shape = PillShape,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("gemini_model_reset_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.RestartAlt,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.action_reset))
                        }
                    }
                }

                GeminiGroupDivider()

                // 4. Max answer length
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 64.dp)
                        .clickable(onClick = onClickMaxAnswerLength)
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .testTag("settings_gemini_max_length_row"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    GeminiIconBadge(
                        icon = Icons.Rounded.ShortText,
                        tint = accent.content,
                        bg = accent.container,
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.settings_gemini_max_length_label),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Medium,
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = geminiSettings.maxAnswerLength.label,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }

                GeminiGroupDivider()

                // 5. Remove phone numbers and emails switch
                GeminiSwitchRow(
                    icon = Icons.Rounded.Shield,
                    iconTint = accent.content,
                    iconBg = accent.container,
                    title = stringResource(R.string.settings_gemini_sanitize_label),
                    subtitle = stringResource(R.string.settings_gemini_sanitize_desc),
                    checked = geminiSettings.sanitizeQuestions,
                    onCheckedChange = onToggleSanitizeQuestions,
                    titleMaxLines = 3,
                    testTag = "settings_gemini_sanitize_switch",
                )

                GeminiGroupDivider()

                // 6. Test connection
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 68.dp)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    GeminiIconBadge(
                        icon = Icons.Rounded.Bolt,
                        tint = accent.content,
                        bg = accent.container,
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.settings_gemini_test_label),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Medium,
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        val (statusText, statusColor) = when (testState) {
                            is GeminiConnectionTestState.Idle ->
                                stringResource(R.string.settings_gemini_test_idle) to
                                    MaterialTheme.colorScheme.onSurfaceVariant
                            is GeminiConnectionTestState.Testing ->
                                stringResource(R.string.settings_gemini_test_running) to
                                    accent.content
                            is GeminiConnectionTestState.Success ->
                                stringResource(
                                    R.string.settings_gemini_test_ok,
                                    testState.totalTokens,
                                ) to moduleColors.statusActive.content
                            is GeminiConnectionTestState.Error ->
                                testState.message to moduleColors.destructive.content
                        }
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.bodySmall,
                            color = statusColor,
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    OutlinedButton(
                        onClick = onTestConnection,
                        enabled = testState !is GeminiConnectionTestState.Testing,
                        shape = PillShape,
                        border = BorderStroke(1.dp, accent.content.copy(alpha = 0.5f)),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("gemini_test_connection_button"),
                    ) {
                        if (testState is GeminiConnectionTestState.Testing) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = accent.content,
                                modifier = Modifier.size(16.dp),
                            )
                        } else {
                            Text(
                                text = stringResource(R.string.settings_gemini_test_action),
                                color = accent.content,
                            )
                        }
                    }
                }

                GeminiGroupDivider()

                // 7. Usage today + Reset counter
                val formattedTokens = remember(usage.totalTokens) {
                    numberFormat.format(usage.totalTokens)
                }
                val usageSummary = if (usage.requests == 1) {
                    stringResource(
                        R.string.settings_gemini_usage_summary_singular,
                        formattedTokens,
                    )
                } else {
                    stringResource(
                        R.string.settings_gemini_usage_summary_plural,
                        usage.requests,
                        formattedTokens,
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 68.dp)
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .testTag("settings_gemini_usage_row"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    GeminiIconBadge(
                        icon = Icons.Rounded.DataUsage,
                        tint = accent.content,
                        bg = accent.container,
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.settings_gemini_usage_label),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Medium,
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = usageSummary,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontWeight = FontWeight.Medium,
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(R.string.settings_gemini_usage_subtext),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    TextButton(
                        onClick = {
                            onResetUsageCounter()
                            onShowMessage(counterResetMsg)
                        },
                        enabled = usage.requests > 0 || usage.totalTokens > 0L,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("gemini_reset_counter_button"),
                    ) {
                        Text(stringResource(R.string.settings_gemini_reset_counter))
                    }
                }

                GeminiGroupDivider()

                // 8. Always-visible Privacy card
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        1.dp,
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.7f),
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                        .testTag("settings_gemini_privacy_card"),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PrivacyTip,
                            contentDescription = null,
                            tint = accent.content,
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.settings_gemini_privacy_title),
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = stringResource(R.string.settings_gemini_privacy_body),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                lineHeight = 18.sp,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun GeminiPrivacyConsentDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val accent = AppTheme.moduleColors.research
    var understood by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = CardCornerShape,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = stringResource(R.string.settings_gemini_consent_title),
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = stringResource(R.string.settings_gemini_privacy_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { understood = !understood }
                        .padding(horizontal = 4.dp)
                        .testTag("gemini_consent_checkbox"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = understood,
                        onCheckedChange = { understood = it },
                        colors = CheckboxDefaults.colors(
                            checkedColor = accent.content,
                            checkmarkColor = accent.onAccent,
                        ),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.settings_gemini_consent_checkbox),
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontWeight = FontWeight.Medium,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                enabled = understood,
                shape = PillShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = accent.content,
                    contentColor = accent.onAccent,
                ),
                modifier = Modifier.testTag("gemini_consent_confirm_button"),
            ) {
                Text(stringResource(R.string.settings_gemini_consent_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.diary_cancel))
            }
        },
    )
}

@Composable
private fun GeminiGroupDivider() {
    HorizontalDivider(
        thickness = 1.dp,
        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.65f),
        modifier = Modifier.padding(horizontal = 16.dp),
    )
}

@Composable
private fun GeminiIconBadge(
    icon: ImageVector,
    tint: Color,
    bg: Color,
) {
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(bg),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun GeminiSwitchRow(
    icon: ImageVector,
    iconTint: Color,
    iconBg: Color,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
    titleMaxLines: Int = 1,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GeminiIconBadge(icon = icon, tint = iconTint, bg = iconBg)
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = titleMaxLines,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                checkedTrackColor = iconTint,
            ),
        )
    }
}
