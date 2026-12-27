package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AppLanguage
import com.example.ui.theme.CoreXBrandTokens
import com.example.voice.VoiceState
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun LiveVoiceCallOverlay(
    language: AppLanguage,
    autoLoopEnabled: Boolean,
    isThinking: Boolean,
    voiceState: VoiceState,
    lastTranscript: String,
    lastReply: String,
    onSelectLanguage: (AppLanguage) -> Unit,
    onToggleAutoLoop: () -> Unit,
    onToggleMic: () -> Unit,
    onInterruptSpeaking: () -> Unit,
    onOpenSettings: () -> Unit,
    onHangUp: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onHangUp)

    val phaseStatus = when {
        voiceState.isListening -> when (language) {
            AppLanguage.UZ -> "TINGLAMOQDA..."
            AppLanguage.RU -> "СЛУШАЮ..."
            AppLanguage.EN -> "LISTENING..."
        }
        isThinking -> when (language) {
            AppLanguage.UZ -> "FIKRLAMOQDA..."
            AppLanguage.RU -> "ДУМАЮ..."
            AppLanguage.EN -> "THINKING..."
        }
        voiceState.isSynthesizingAudio -> when (language) {
            AppLanguage.UZ -> "OVOZ TAYYORLANMOQDA..."
            AppLanguage.RU -> "ГОТОВЛЮ ГОЛОС..."
            AppLanguage.EN -> "PREPARING VOICE..."
        }
        voiceState.isSpeaking -> when (language) {
            AppLanguage.UZ -> "GAPIRMOQDA..."
            AppLanguage.RU -> "ГОВОРЮ..."
            AppLanguage.EN -> "SPEAKING..."
        }
        else -> when (language) {
            AppLanguage.UZ -> "TAYYOR."
            AppLanguage.RU -> "ГОТОВ."
            AppLanguage.EN -> "READY."
        }
    }

    val infinite = rememberInfiniteTransition(label = "LiveOrb")
    val rotation by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isThinking || voiceState.isListening) 3600 else 10000, easing = LinearEasing)
        ),
        label = "OrbRotate"
    )
    val pulse by infinite.animateFloat(
        initialValue = 0.92f,
        targetValue = if (voiceState.isListening || voiceState.isSpeaking) 1.12f else 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "OrbPulse"
    )

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top bar: Back, UZ/RU/EN pill, Settings
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onHangUp,
                    modifier = Modifier.testTag("live_call_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Orqaga"
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier.padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        AppLanguage.entries.forEach { lang ->
                            val selected = lang == language
                            Surface(
                                shape = CircleShape,
                                color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                modifier = Modifier
                                    .heightIn(min = 40.dp)
                                    .clip(CircleShape)
                                    .clickable { onSelectLanguage(lang) }
                                    .testTag("live_lang_${lang.name}")
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                                ) {
                                    Text(
                                        text = lang.shortLabel,
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.testTag("live_call_settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "Ovoz sozlamalari"
                    )
                }
            }

            // Center Orb & Transcript
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(20.dp),
                modifier = Modifier.weight(1f, fill = false)
            ) {
                val cyan = Color(0xFF22D3EE)
                val violet = Color(0xFFA78BFA)
                val amber = Color(0xFFF59E0B)

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(240.dp)
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val baseR = size.minDimension * 0.28f * pulse

                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(cyan.copy(alpha = 0.25f), Color.Transparent),
                                center = center,
                                radius = size.minDimension * 0.48f * pulse
                            ),
                            radius = size.minDimension * 0.48f * pulse,
                            center = center
                        )

                        rotate(rotation, pivot = center) {
                            drawArc(
                                color = cyan.copy(alpha = 0.85f),
                                startAngle = 0f,
                                sweepAngle = 82f,
                                useCenter = false,
                                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                            )
                            drawArc(
                                color = amber.copy(alpha = 0.75f),
                                startAngle = 125f,
                                sweepAngle = 74f,
                                useCenter = false,
                                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                            )
                            drawArc(
                                color = violet.copy(alpha = 0.85f),
                                startAngle = 240f,
                                sweepAngle = 86f,
                                useCenter = false,
                                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                            )
                        }

                        drawCircle(
                            color = Color(0xFF0F172A),
                            radius = baseR,
                            center = center
                        )
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(cyan.copy(alpha = 0.9f), cyan.copy(alpha = 0.2f), Color.Transparent),
                                center = center,
                                radius = baseR * 0.52f
                            ),
                            radius = baseR * 0.52f,
                            center = center
                        )

                        val ticks = 28
                        for (i in 0 until ticks) {
                            val angleRad = Math.toRadians((i * (360.0 / ticks)) + rotation * 0.5)
                            val inner = baseR * 0.56f
                            val outer = baseR * (if (i % 2 == 0) 0.84f else 0.72f)
                            val sx = center.x + (cos(angleRad) * inner).toFloat()
                            val sy = center.y + (sin(angleRad) * inner).toFloat()
                            val ex = center.x + (cos(angleRad) * outer).toFloat()
                            val ey = center.y + (sin(angleRad) * outer).toFloat()
                            drawLine(
                                color = if (i % 2 == 0) cyan else violet,
                                start = Offset(sx, sy),
                                end = Offset(ex, ey),
                                strokeWidth = 2.2.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                        }
                    }
                }

                Text(
                    text = phaseStatus,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = androidx.compose.ui.unit.TextUnit.Unspecified
                    ),
                    color = MaterialTheme.colorScheme.primary
                )

                val helperNote = when {
                    voiceState.isKeylessSttRecording -> "Kalitsiz O'zbekcha AI STT • Tugatish uchun mikrofonni bosing"
                    voiceState.isSynthesizingAudio -> "CoreX AI (Kalitsiz) o'zbekcha ovoz tayyorlamoqda..."
                    language == AppLanguage.UZ -> "Kalitsiz O'zbekcha AI Ovoz • Gapirish uchun mikrofonni bosing"
                    else -> null
                }
                if (helperNote != null) {
                    Text(
                        text = helperNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }

                val displayTranscript = voiceState.partialTranscript.ifBlank { lastTranscript }
                if (displayTranscript.isNotBlank() || lastReply.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (displayTranscript.isNotBlank()) {
                                Text(
                                    text = "\"$displayTranscript\"",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            if (lastReply.isNotBlank()) {
                                Text(
                                    text = lastReply,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center,
                                    maxLines = 4,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }

            // Bottom call controls
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = if (autoLoopEnabled) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(
                        1.dp,
                        if (autoLoopEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                    ),
                    onClick = onToggleAutoLoop,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("live_call_auto_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Autorenew,
                            contentDescription = null,
                            tint = if (autoLoopEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Auto",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (autoLoopEnabled) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                IconButton(
                    onClick = onInterruptSpeaking,
                    enabled = voiceState.isSpeaking,
                    modifier = Modifier
                        .size(52.dp)
                        .testTag("live_call_mute_tts_button")
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.VolumeOff,
                                contentDescription = "Ovozni to'xtatish",
                                tint = if (voiceState.isSpeaking) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                            )
                        }
                    }
                }

                IconButton(
                    onClick = onToggleMic,
                    modifier = Modifier
                        .size(64.dp)
                        .testTag("live_call_mic_button")
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                            .background(Brush.linearGradient(CoreXBrandTokens.sparkGradient)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (voiceState.isListening) Icons.Rounded.Mic else Icons.Rounded.MicOff,
                            contentDescription = if (voiceState.isListening) "Mikrofonni o'chirish" else "Gapirish",
                            tint = Color.White,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }

                IconButton(
                    onClick = onHangUp,
                    modifier = Modifier
                        .size(56.dp)
                        .testTag("live_call_hangup_button")
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.CallEnd,
                                contentDescription = "Qo'ng'iroqni yakunlash",
                                tint = MaterialTheme.colorScheme.onError
                            )
                        }
                    }
                }
            }
        }
    }
}
