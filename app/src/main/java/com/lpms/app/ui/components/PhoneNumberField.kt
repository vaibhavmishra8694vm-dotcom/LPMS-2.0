package com.lpms.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R

data class CountryCodeOption(
    val code: String,
    val label: String,
)

val COMMON_COUNTRY_CODES = listOf(
    CountryCodeOption("+91", "India (+91)"),
    CountryCodeOption("+1", "USA / Canada (+1)"),
    CountryCodeOption("+44", "United Kingdom (+44)"),
    CountryCodeOption("+971", "UAE (+971)"),
    CountryCodeOption("+65", "Singapore (+65)"),
    CountryCodeOption("+61", "Australia (+61)"),
    CountryCodeOption("+49", "Germany (+49)"),
    CountryCodeOption("+33", "France (+33)"),
    CountryCodeOption("+94", "Sri Lanka (+94)"),
    CountryCodeOption("+977", "Nepal (+977)"),
    CountryCodeOption("+880", "Bangladesh (+880)"),
    CountryCodeOption("+81", "Japan (+81)"),
)

/**
 * Returns true if the number is either blank (when optional) or has exactly 10 numeric digits.
 */
fun isValidTenDigitPhone(
    value: String,
    required: Boolean = false,
): Boolean {
    val digits = value.filter { it.isDigit() }
    if (digits.isEmpty()) return !required
    return digits.length == 10
}

/**
 * Shared borderless tonal TextField styling across LPMS:
 * soft tonal fill with no outer border, keeping a subtle bottom focus highlight when active.
 */
@Composable
fun lpmsTonalTextFieldColors(
    accentColor: Color = MaterialTheme.colorScheme.primary,
): TextFieldColors {
    return TextFieldDefaults.colors(
        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
        disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        errorContainerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f),
        focusedIndicatorColor = accentColor,
        unfocusedIndicatorColor = Color.Transparent,
        disabledIndicatorColor = Color.Transparent,
        errorIndicatorColor = MaterialTheme.colorScheme.error,
        cursorColor = accentColor,
        focusedLabelColor = accentColor,
        unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/**
 * Phone number field with a country code selector on the left (+91 default),
 * digits-only input capped at 10 digits, live "7/10" counter, and error state.
 */
@Composable
fun PhoneNumberField(
    label: String,
    countryCode: String,
    onCountryCodeChange: (String) -> Unit,
    number: String,
    onNumberChange: (String) -> Unit,
    isError: Boolean = false,
    errorMessage: String = stringResource(R.string.phone_enter_10_digits),
    accentColor: Color = MaterialTheme.colorScheme.primary,
    testTagPrefix: String = "phone_field",
    modifier: Modifier = Modifier,
) {
    var codeMenuExpanded by remember { mutableStateOf(false) }
    val cleanDigits = remember(number) { number.filter { it.isDigit() }.take(10) }
    val fieldShape = RoundedCornerShape(16.dp)

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box {
                Row(
                    modifier = Modifier
                        .heightIn(min = 56.dp)
                        .clip(fieldShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .clickable { codeMenuExpanded = true }
                        .minimumInteractiveComponentSize()
                        .padding(horizontal = 12.dp)
                        .testTag("${testTagPrefix}_country_code"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = countryCode.ifBlank { "+91" },
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = stringResource(R.string.cd_select_country_code),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }

                DropdownMenu(
                    expanded = codeMenuExpanded,
                    onDismissRequest = { codeMenuExpanded = false },
                ) {
                    COMMON_COUNTRY_CODES.forEach { option ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = option.label,
                                    fontWeight = if (option.code == countryCode) {
                                        FontWeight.SemiBold
                                    } else {
                                        FontWeight.Normal
                                    },
                                    color = if (option.code == countryCode) {
                                        accentColor
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                )
                            },
                            onClick = {
                                onCountryCodeChange(option.code)
                                codeMenuExpanded = false
                            },
                        )
                    }
                }
            }

            TextField(
                value = cleanDigits,
                onValueChange = { raw ->
                    val filtered = raw.filter { it.isDigit() }.take(10)
                    onNumberChange(filtered)
                },
                label = { Text(label) },
                singleLine = true,
                isError = isError,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = fieldShape,
                colors = lpmsTonalTextFieldColors(accentColor = accentColor),
                trailingIcon = {
                    Text(
                        text = "${cleanDigits.length}/10",
                        style = MaterialTheme.typography.labelMedium,
                        color = when {
                            isError -> MaterialTheme.colorScheme.error
                            cleanDigits.length == 10 -> accentColor
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier
                            .padding(end = 10.dp)
                            .testTag("${testTagPrefix}_counter"),
                    )
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag(testTagPrefix),
            )
        }

        if (isError) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = errorMessage,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier
                    .padding(start = 12.dp)
                    .testTag("${testTagPrefix}_error"),
            )
        }
    }
}
