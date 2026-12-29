package com.lpms.app.ui.components

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

/**
 * Zero-permission speech-to-text dictation button using Android's system RecognizerIntent
 * (supports Hindi `hi-IN` and English `en-IN` with graceful fallback if speech service is missing).
 */
@Composable
fun VoiceDictationButton(
    onTextRecognized: (String) -> Unit,
    languageTag: String = "en-IN",
    prompt: String = "Speak proceedings or notes…",
    tint: Color = Color.Unspecified,
    onUnavailable: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val spoken = matches?.firstOrNull()?.trim().orEmpty()
            if (spoken.isNotEmpty()) {
                onTextRecognized(spoken)
            }
        }
    }

    IconButton(
        onClick = {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
                putExtra(RecognizerIntent.EXTRA_PROMPT, prompt)
            }
            val ok = runCatching { launcher.launch(intent) }.isSuccess
            if (!ok) onUnavailable?.invoke()
        },
        modifier = modifier.minimumInteractiveComponentSize(),
    ) {
        Icon(
            imageVector = Icons.Rounded.Mic,
            contentDescription = "Voice dictation",
            tint = tint,
        )
    }
}
