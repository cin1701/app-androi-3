package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.ExpenseCoral
import com.example.ui.theme.IncomeGreen
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

@Composable
fun VoiceWaveformChart(
    samples: List<Float>,
    isRecording: Boolean,
    isAnalyzing: Boolean,
    isFromVoice: Boolean,
    onCancelRecording: () -> Unit,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "voice_waveform_transition")
    val wavePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isRecording) 1100 else 1350, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_phase"
    )
    val scanProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "scan_progress"
    )
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 650, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "recording_dot_pulse"
    )

    val primaryColor = MaterialTheme.colorScheme.primary
    val accentCyan = Color(0xFF38BDF8)
    val surfaceVariantColor = MaterialTheme.colorScheme.onSurfaceVariant

    val tintColor = if (isRecording) {
        ExpenseCoral.copy(alpha = 0.08f)
    } else {
        primaryColor.copy(alpha = 0.09f)
    }

    GlassSurface(
        cornerRadius = 16.dp,
        tintColor = tintColor,
        modifier = modifier
            .fillMaxWidth()
            .testTag("ai_voice_waveform_chart")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    if (isRecording) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .alpha(pulseAlpha)
                                .clip(CircleShape)
                                .background(ExpenseCoral)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.voice_waveform_recording_badge),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = ExpenseCoral
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = primaryColor.copy(alpha = 0.12f)
                        ) {
                            Text(
                                text = "vi-VN",
                                style = MaterialTheme.typography.labelSmall,
                                color = primaryColor,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    } else if (isAnalyzing) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = primaryColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(
                                if (isFromVoice) {
                                    R.string.voice_waveform_analyzing_voice
                                } else {
                                    R.string.voice_waveform_analyzing_text
                                }
                            ),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = primaryColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (isRecording) {
                    TextButton(
                        onClick = onCancelRecording,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        modifier = Modifier.height(32.dp)
                    ) {
                        Text(
                            text = "Huỷ",
                            style = MaterialTheme.typography.labelMedium,
                            color = ExpenseCoral
                        )
                    }
                }
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                val safeSamples = if (samples.isNotEmpty()) samples else List(VOICE_WAVEFORM_BAR_COUNT) { 0.15f }
                val barCount = safeSamples.size
                val slotWidth = size.width / barCount
                val barWidth = (slotWidth * 0.56f).coerceIn(3.dp.toPx(), 7.dp.toPx())
                val centerY = size.height / 2f
                val maxHalfHeight = size.height * 0.44f

                // Subtle center axis line
                drawLine(
                    color = surfaceVariantColor.copy(alpha = 0.18f),
                    start = Offset(0f, centerY),
                    end = Offset(size.width, centerY),
                    strokeWidth = 1.dp.toPx()
                )

                // Soft sweeping beam during AI analysis
                if (!isRecording && isAnalyzing) {
                    val beamX = scanProgress * size.width
                    val beamRadius = size.width * 0.22f
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                Color.Transparent,
                                accentCyan.copy(alpha = 0.16f),
                                Color.Transparent
                            ),
                            startX = (beamX - beamRadius).coerceAtLeast(0f),
                            endX = (beamX + beamRadius).coerceAtMost(size.width)
                        ),
                        topLeft = Offset.Zero,
                        size = size
                    )
                }

                for (i in 0 until barCount) {
                    val rawAmp = safeSamples[i].coerceIn(0.08f, 1f)
                    val normalizedX = i.toFloat() / (barCount - 1).coerceAtLeast(1)

                    val animatedAmp = if (isRecording) {
                        val ripple = 0.05f * sin(wavePhase * 1.5f + i * 0.55f)
                        (rawAmp + ripple).coerceIn(0.10f, 1f)
                    } else {
                        val harmonic = 0.30f + 0.25f * sin(wavePhase * 1.8f - i * 0.42f)
                        val distanceToBeam = abs(normalizedX - scanProgress)
                        val beamBoost = (1f - (distanceToBeam / 0.22f).coerceIn(0f, 1f)) * 0.34f
                        val baseEnvelope = if (isFromVoice) (rawAmp * 0.55f + harmonic * 0.45f) else harmonic
                        (baseEnvelope + beamBoost).coerceIn(0.14f, 1f)
                    }

                    val barHeight = (animatedAmp * maxHalfHeight * 2f).coerceAtLeast(5.dp.toPx())
                    val left = i * slotWidth + (slotWidth - barWidth) / 2f
                    val top = centerY - barHeight / 2f

                    val barColor = if (isRecording) {
                        when {
                            animatedAmp > 0.72f -> lerp(accentCyan, ExpenseCoral, (animatedAmp - 0.72f) / 0.28f)
                            else -> lerp(primaryColor, accentCyan, animatedAmp)
                        }
                    } else {
                        val distanceToBeam = abs(normalizedX - scanProgress)
                        val highlightFactor = 1f - (distanceToBeam / 0.25f).coerceIn(0f, 1f)
                        lerp(primaryColor.copy(alpha = 0.72f), IncomeGreen, highlightFactor)
                    }

                    drawRoundRect(
                        color = barColor,
                        topLeft = Offset(left, top),
                        size = Size(barWidth, barHeight),
                        cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                    )
                }
            }

            Text(
                text = if (isRecording) {
                    "Hãy nói tự nhiên, VD: \"Cà phê sữa 35 nghìn bằng MoMo\""
                } else {
                    "Đang trích xuất số tiền, danh mục & ví phù hợp…"
                },
                style = MaterialTheme.typography.labelSmall,
                color = surfaceVariantColor
            )
        }
    }
}
