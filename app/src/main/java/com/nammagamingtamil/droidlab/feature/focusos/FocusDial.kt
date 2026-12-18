package com.nammagamingtamil.droidlab.feature.focusos

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nammagamingtamil.droidlab.R
import com.nammagamingtamil.droidlab.core.designsystem.*
import com.nammagamingtamil.droidlab.core.model.Profile
import java.util.Locale

@Composable
internal fun FocusTimerHero(
    session: FocusSession?,
    elapsed: Long,
    base: Profile,
    idleDurationMinutes: Int,
    idleWorkMinutes: Int = idleDurationMinutes,
    idleMode: FocusMode,
    idleLabel: String,
    idleLabelColorHex: Long,
    hapticsEnabled: Boolean,
    immersive: Boolean,
    onToggleImmersive: () -> Unit,
    onStart: () -> Unit,
    onPauseResume: () -> Unit,
    onSkip: () -> Unit,
    onTakeFlowBreak: () -> Unit,
    onReset: () -> Unit,
    onFinish: () -> Unit,
    onCancel: () -> Unit,
) {
    val tokens = LabThemeTokens.current
    val scheme = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val triggerHaptic: () -> Unit = {
        if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
    }

    val phase = session?.phaseAt(elapsed) ?: when (idleMode) {
        FocusMode.Pomodoro -> FocusPhase.Focus
        FocusMode.DeepFocus -> FocusPhase.Focus
        FocusMode.Flow -> FocusPhase.FlowWork
    }
    val dialColor = phaseAccentColor(phase, session?.labelColorHex ?: idleLabelColorHex, tokens, scheme)
    val trackColor = tokens.surfaceSubtle
    val targetProgress = when {
        session == null -> 1f
        phase == FocusPhase.FlowWork -> session.phaseProgress(elapsed)
        else -> (1f - session.phaseProgress(elapsed)).coerceIn(0f, 1f)
    }
    val animatedProgress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = if (tokens.enableMotion) tween(durationMillis = 350) else snap(),
        label = "focusDialProgress",
    )

    val displayedMs = when {
        session == null -> when (idleMode) {
            FocusMode.Flow -> 0L
            FocusMode.Pomodoro -> idleWorkMinutes.coerceAtMost(idleDurationMinutes) * MINUTE
            FocusMode.DeepFocus -> idleDurationMinutes * MINUTE
        }
        phase == FocusPhase.FlowWork -> elapsed
        else -> session.phaseRemaining(elapsed)
    }
    val formattedClock = formatClock(displayedMs)
    val phaseText = when {
        session == null -> when (idleMode) {
            FocusMode.Pomodoro -> stringResource(R.string.fo_mode_pomodoro)
            FocusMode.DeepFocus -> stringResource(R.string.fo_mode_deep)
            FocusMode.Flow -> stringResource(R.string.fo_mode_flow)
        }
        session.paused -> stringResource(R.string.fo_paused)
        phase == FocusPhase.ShortBreak -> stringResource(R.string.fo_phase_short_break)
        phase == FocusPhase.LongBreak -> stringResource(R.string.fo_phase_long_break)
        phase == FocusPhase.FlowWork -> stringResource(R.string.fo_phase_flow_work)
        phase == FocusPhase.FlowBreak -> stringResource(R.string.fo_phase_flow_break)
        else -> stringResource(R.string.fo_running)
    }

    val budgetMinutes = session?.let { (it.flowBreakBudgetAt(elapsed) / MINUTE).toInt() } ?: 0
    val dialCd = stringResource(
        if (phase == FocusPhase.FlowWork) R.string.fo_dial_desc_elapsed else R.string.fo_dial_desc,
        formattedClock,
    )

    @Composable
    fun DialRing(size: Dp) {
        val gestureMod = if (session != null) {
            Modifier
                .pointerInput(session.id, phase, budgetMinutes) {
                    var dragX = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { dragX = 0f },
                        onHorizontalDrag = { _, delta -> dragX += delta },
                        onDragEnd = {
                            if (kotlin.math.abs(dragX) > 96f) {
                                triggerHaptic()
                                if (phase == FocusPhase.FlowWork && budgetMinutes >= 1) onTakeFlowBreak()
                                else if (phase != FocusPhase.FlowWork) onSkip()
                            }
                        },
                    )
                }
                .pointerInput(session.id, session.paused) {
                    var dragY = 0f
                    detectVerticalDragGestures(
                        onDragStart = { dragY = 0f },
                        onVerticalDrag = { _, delta -> dragY += delta },
                        onDragEnd = {
                            if (dragY > 96f) {
                                triggerHaptic()
                                onPauseResume()
                            }
                        },
                    )
                }
        } else Modifier

        Box(
            modifier = Modifier
                .size(size)
                .then(gestureMod)
                .semantics { contentDescription = dialCd },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val strokePx = 14.dp.toPx()
                val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)
                val topLeft = Offset(strokePx / 2f, strokePx / 2f)
                drawArc(
                    color = trackColor,
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round),
                )
                drawArc(
                    color = dialColor,
                    startAngle = -90f,
                    sweepAngle = 360f * animatedProgress,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round),
                )
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(horizontal = 24.dp),
            ) {
                LabStatusBadge(
                    text = phaseText,
                    tone = if (phase.isBreak) LabBadgeTone.Warning else if (session != null && !session.paused) LabBadgeTone.Active else LabBadgeTone.Neutral,
                )
                Text(
                    text = formattedClock,
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum",
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
                val labelToShow = session?.label?.ifBlank { stringResource(session.effectiveProfile(base).label) }
                    ?: idleLabel.ifBlank { null }
                if (labelToShow != null) {
                    Text(
                        text = labelToShow,
                        style = MaterialTheme.typography.labelLarge,
                        color = dialColor,
                        maxLines = 1,
                    )
                }
                if (session != null && session.mode == FocusMode.Pomodoro && session.totalRounds > 1) {
                    RoundDotsIndicator(
                        current = session.roundIndexAt(elapsed),
                        total = session.totalRounds,
                        activeColor = dialColor,
                        inactiveColor = trackColor,
                    )
                }
            }
        }
    }

    @Composable
    fun ActionControls() {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (session == null) {
                LabPrimaryButton(
                    text = stringResource(R.string.fo_start),
                    icon = LabIcons.Play,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        triggerHaptic()
                        onStart()
                    },
                )
            } else {
                if (session.dnd) {
                    LabStatusBadge(
                        text = stringResource(R.string.fo_dnd_active_badge),
                        tone = LabBadgeTone.Active,
                        icon = LabIcons.Shield,
                    )
                }
                if (phase == FocusPhase.FlowWork && session.flowBreakRatio > 0) {
                    Text(
                        text = stringResource(R.string.fo_break_budget, budgetMinutes),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LabPrimaryButton(
                        text = stringResource(if (session.paused) R.string.fo_resume else R.string.fo_pause),
                        icon = if (session.paused) LabIcons.Play else LabIcons.Pause,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            triggerHaptic()
                            onPauseResume()
                        },
                    )
                    if (phase == FocusPhase.FlowWork) {
                        LabSecondaryButton(
                            text = stringResource(R.string.fo_take_break, budgetMinutes),
                            enabled = budgetMinutes >= 1,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                triggerHaptic()
                                onTakeFlowBreak()
                            },
                        )
                    } else if (session.mode == FocusMode.Pomodoro && session.segments.size > 1) {
                        LabSecondaryButton(
                            text = stringResource(R.string.fo_skip),
                            modifier = Modifier.weight(1f),
                            onClick = {
                                triggerHaptic()
                                onSkip()
                            },
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LabSecondaryButton(
                        text = stringResource(R.string.fo_finish),
                        modifier = Modifier.weight(1f),
                        onClick = {
                            triggerHaptic()
                            onFinish()
                        },
                    )
                    LabSecondaryButton(
                        text = stringResource(R.string.fo_reset),
                        modifier = Modifier.weight(1f),
                        onClick = {
                            triggerHaptic()
                            onReset()
                        },
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    androidx.compose.material3.TextButton(onClick = {
                        triggerHaptic()
                        onCancel()
                    }) {
                        Text(stringResource(R.string.nf_cancel))
                    }
                    androidx.compose.material3.TextButton(onClick = onToggleImmersive) {
                        Text(stringResource(if (immersive) R.string.fo_exit_immersive else R.string.fo_immersive))
                    }
                }
                Text(
                    text = stringResource(R.string.fo_swipe_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    LabCard(accentColor = dialColor, highlighted = session != null && !session.paused) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            if (maxWidth >= 560.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        DialRing(size = 220.dp)
                    }
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        ActionControls()
                    }
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    DialRing(size = if (immersive) 264.dp else 224.dp)
                    ActionControls()
                }
            }
        }
    }
}

@Composable
private fun RoundDotsIndicator(
    current: Int,
    total: Int,
    activeColor: Color,
    inactiveColor: Color,
) {
    val shown = total.coerceAtMost(8)
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = stringResource(R.string.fo_round_of, current, total),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            for (index in 1..shown) {
                val color = if (index <= current) activeColor else inactiveColor
                Box(
                    modifier = Modifier
                        .size(if (index == current) 10.dp else 7.dp)
                        .clip(CircleShape)
                        .background(color),
                )
            }
        }
    }
}

private fun phaseAccentColor(
    phase: FocusPhase,
    labelColorHex: Long,
    tokens: LabTokens,
    scheme: androidx.compose.material3.ColorScheme,
): Color = when {
    phase == FocusPhase.ShortBreak -> tokens.statusWarning
    phase == FocusPhase.LongBreak || phase == FocusPhase.FlowBreak -> scheme.tertiary
    labelColorHex != 0L -> Color(labelColorHex)
    else -> scheme.primary
}

internal fun formatClock(ms: Long): String {
    val totalSeconds = ((ms + 999L) / 1000L).coerceAtLeast(0L)
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.ROOT, "%02d:%02d", minutes, seconds)
    }
}
