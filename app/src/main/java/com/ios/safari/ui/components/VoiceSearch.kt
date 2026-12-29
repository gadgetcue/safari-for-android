package com.ios.safari.ui.components

import android.Manifest
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognitionService
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.ios.safari.ui.icons.SafariGlyph
import com.ios.safari.ui.icons.SafariIcon
import com.ios.safari.ui.theme.SafariTheme
import com.ios.safari.ui.theme.popupTint
import com.ios.safari.ui.theme.SafariTypography

/**
 * Dictation that stays inside Safari, as on iOS: the words appear as they are spoken and the
 * search runs when the person stops. [onFallback] opens the system's own voice screen instead.
 */
@Composable
fun VoiceSearchOverlay(onResult: (String) -> Unit, onFallback: () -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val colors = SafariTheme.colors
    var allowed by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
    }
    var words by remember { mutableStateOf("") }
    var problem by remember { mutableStateOf<String?>(null) }
    var level by remember { mutableFloatStateOf(0f) }
    var attempt by remember { mutableIntStateOf(0) }
    // Phones ship different speech services and some are broken, so each gets a turn
    var service by remember { mutableIntStateOf(0) }
    val services = remember {
        listOf<ComponentName?>(null) + context.packageManager
            .queryIntentServices(Intent(RecognitionService.SERVICE_INTERFACE), 0)
            .map { ComponentName(it.serviceInfo.packageName, it.serviceInfo.name) }
            .sortedByDescending { "google" in it.packageName }
    }
    // Some phones have neither a usable speech service nor a voice screen of their own
    var missing by remember { mutableStateOf(false) }

    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) allowed = true else problem = "Allow the microphone to search by voice"
    }
    DisposableEffect(Unit) {
        if (!allowed) ask.launch(Manifest.permission.RECORD_AUDIO)
        onDispose { }
    }

    DisposableEffect(allowed, attempt, service) {
        var recognizer: SpeechRecognizer? = null
        fun nextService(code: Int) {
            if (service < services.lastIndex) service++
            else {
                android.util.Log.w("SafariVoice", "No speech service worked, last error $code")
                val screen = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).resolveActivity(context.packageManager)
                if (screen != null) {
                    onDismiss()
                    onFallback()
                } else {
                    missing = true
                    problem = "This phone has no speech service. Tap to get Speech Services by Google"
                }
            }
        }
        if (allowed) {
            words = ""
            problem = null
            missing = false
            recognizer = runCatching {
                val chosen = services[service]
                if (chosen == null) SpeechRecognizer.createSpeechRecognizer(context)
                else SpeechRecognizer.createSpeechRecognizer(context, chosen)
            }.getOrNull()
            if (recognizer == null) nextService(0)
            recognizer?.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) = Unit
                override fun onBeginningOfSpeech() = Unit
                override fun onRmsChanged(rmsdB: Float) { level = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f) }
                override fun onBufferReceived(buffer: ByteArray?) = Unit
                override fun onEndOfSpeech() { level = 0f }
                override fun onEvent(eventType: Int, params: Bundle?) = Unit

                override fun onPartialResults(partialResults: Bundle?) {
                    partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                        ?.takeIf { it.isNotBlank() }?.let { words = it }
                }

                override fun onResults(results: Bundle?) {
                    val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull() ?: words
                    if (spoken.isBlank()) {
                        problem = "Didn’t catch that. Tap the mic to try again"
                    } else {
                        onDismiss()
                        onResult(spoken)
                    }
                }

                override fun onError(error: Int) {
                    level = 0f
                    when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                            problem = "Didn’t catch that. Tap the mic to try again"
                        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                            problem = "Voice search needs a connection"
                        else -> nextService(error)
                    }
                }
            })
            recognizer?.startListening(
                Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_WEB_SEARCH)
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
                }
            )
        }
        onDispose { recognizer?.destroy() }
    }

    BackHandler(onBack = onDismiss)
    val swell by animateFloatAsState(level, spring(dampingRatio = 0.6f, stiffness = 600f), label = "voice")
    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0x33000000))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss)
    ) {
        LiquidGlassSurface(
            shape = CircleShape,
            elevation = 18.dp,
            popupBlur = true,
            tintColor = colors.popupTint,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp)
                .liquidPopup()
                .fillMaxWidth()
                .height(58.dp)
        ) {
            Row(Modifier.fillMaxSize().padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                // The mic breathes with the voice
                Box(Modifier.size(42.dp), contentAlignment = Alignment.Center) {
                    Box(Modifier.size((28f + 14f * swell).dp).clip(CircleShape).background(colors.accent.copy(alpha = 0.22f)))
                    Box(
                        Modifier.size(30.dp).clip(CircleShape).background(colors.accent).clickable {
                            // Without the microphone there is nothing to try again but asking for it
                            if (allowed) attempt++ else ask.launch(Manifest.permission.RECORD_AUDIO)
                        },
                        contentAlignment = Alignment.Center
                    ) {
                        SafariGlyph(SafariIcon.Mic, Color.White, size = 16.dp)
                    }
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    text = problem ?: words.ifBlank { "Listening…" },
                    style = SafariTypography.callout,
                    color = if (words.isBlank() || problem != null) colors.secondaryLabel else colors.label,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).clickable(enabled = missing) {
                        runCatching {
                            context.startActivity(
                                Intent(
                                    Intent.ACTION_VIEW,
                                    android.net.Uri.parse("https://play.google.com/store/apps/details?id=com.google.android.tts")
                                ).setPackage("com.android.vending").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                        onDismiss()
                    }
                )
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
                    listOf(0.6f, 1f, 0.75f, 0.45f).forEach { weight ->
                        Box(Modifier.width(3.dp).height((5f + 20f * swell * weight).dp).clip(CircleShape).background(colors.accent))
                    }
                }
                Spacer(Modifier.width(10.dp))
                Box(Modifier.size(32.dp).clip(CircleShape).clickable(onClick = onDismiss), contentAlignment = Alignment.Center) {
                    SafariGlyph(SafariIcon.CloseCircle, colors.secondaryLabel, size = 20.dp)
                }
            }
        }
    }
}
