package com.example.zkylight.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.zkylight.model.LockUnlockMethod
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import kotlin.random.Random

private val PanelBg = Color(0xFF161E2E)
private val PanelSurface = Color(0xFF232F46)
private val PanelBorder = Color(0xFF334155)
private val PanelAccent = Color(0xFF64748B)
private val PanelActive = Color(0xFF0D9488)
private val PanelTextPrimary = Color(0xFFE2E8F0)
private val PanelTextMuted = Color(0xFF94A3B8)

/**
 * Understated, compact visual Unlock popover anchored right beside the bottom-left Lock/Unlock button
 * so it stays out of the center of the screen and less obvious to toddlers while guiding older kids clearly.
 */
@Composable
fun SectionUnlockDialog(
    method: LockUnlockMethod,
    lockedSectionName: String,
    parentPin: String,
    onDismiss: () -> Unit,
    onUnlocked: () -> Unit
) {
    if (method == LockUnlockMethod.PARENT_PIN) {
        ParentPinDialog(
            expectedPin = parentPin,
            title = "Unlock $lockedSectionName",
            subtitle = "Enter the 4-digit Parent PIN to unlock",
            onDismiss = onDismiss,
            onSuccess = onUnlocked
        )
        return
    }

    // Subtle full-screen tap-outside-to-dismiss scrim (very faint so screen doesn't flash/attract toddlers)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.16f))
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                onClick = onDismiss
            )
    ) {
        // Anchored bottom-left right beside the left nav rail's Lock/Unlock button
        Surface(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 78.dp, bottom = 14.dp)
                .width(296.dp)
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() },
                    onClick = {} // consume clicks inside panel
                ),
            shape = RoundedCornerShape(20.dp),
            color = PanelBg.copy(alpha = 0.96f),
            border = BorderStroke(1.dp, PanelBorder),
            shadowElevation = 8.dp
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.LockOpen,
                            contentDescription = null,
                            tint = PanelTextMuted,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Unlock $lockedSectionName",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = PanelTextPrimary
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(26.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close",
                            tint = PanelTextMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                when (method) {
                    LockUnlockMethod.SWIPE_UP_AND_HOLD_5S -> SwipeUpAndHoldUnlockBody(onUnlocked = onUnlocked)
                    LockUnlockMethod.HOLD_5S -> HoldOnlyUnlockBody(durationMs = 5_000L, onUnlocked = onUnlocked)
                    LockUnlockMethod.SEQUENCE_123_HOLD -> Sequence123AndHoldUnlockBody(onUnlocked = onUnlocked)
                    LockUnlockMethod.SIMPLE_MATH -> SimpleMathUnlockBody(onUnlocked = onUnlocked)
                    LockUnlockMethod.PARENT_PIN -> Unit
                }
            }
        }
    }
}

@Composable
private fun SwipeUpAndHoldUnlockBody(
    onUnlocked: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val latestUnlocked by rememberUpdatedState(onUnlocked)
    val density = LocalDensity.current

    val trackHeightDp = 212.dp
    val handleSizeDp = 58.dp
    val travelPx = with(density) { (trackHeightDp - handleSizeDp - 14.dp).toPx() }.coerceAtLeast(1f)

    var swipeFraction by remember { mutableFloatStateOf(0f) }
    var isHoldingAtTop by remember { mutableStateOf(false) }
    var holdProgress by remember { mutableFloatStateOf(0f) }

    val swipedUp = swipeFraction >= 0.84f
    val remainingSec = ((1f - holdProgress) * 5f).toInt().coerceIn(0, 4) + 1

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        StepGuidePill(
            stepNum = "1",
            label = "Swipe Up ↑",
            done = swipedUp,
            active = !swipedUp,
            modifier = Modifier.weight(1f)
        )
        StepGuidePill(
            stepNum = "2",
            label = if (isHoldingAtTop) "Hold ${remainingSec}s" else "Hold 5s",
            done = holdProgress >= 1f,
            active = swipedUp,
            modifier = Modifier.weight(1f)
        )
    }

    Text(
        text = if (isHoldingAtTop) "Keep holding at the top… ${remainingSec}s" else "Drag lock up to the top, then hold 5 sec",
        style = MaterialTheme.typography.labelMedium,
        color = if (isHoldingAtTop) Color(0xFF5EEAD4) else PanelTextMuted,
        textAlign = TextAlign.Center
    )

    Box(
        modifier = Modifier
            .width(96.dp)
            .height(trackHeightDp)
            .clip(RoundedCornerShape(48.dp))
            .background(PanelSurface)
            .border(
                width = 1.5.dp,
                color = if (isHoldingAtTop) PanelActive else PanelBorder,
                shape = RoundedCornerShape(48.dp)
            )
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    var holdJob: Job? = null
                    var unlocked = false
                    val startY = down.position.y
                    val startFraction = swipeFraction

                    fun stopHolding() {
                        holdJob?.cancel()
                        holdJob = null
                        isHoldingAtTop = false
                        holdProgress = 0f
                    }

                    fun startHoldingIfNeeded() {
                        if (holdJob != null || unlocked) return
                        isHoldingAtTop = true
                        val holdStart = System.currentTimeMillis()
                        holdJob = scope.launch {
                            while (true) {
                                val elapsed = System.currentTimeMillis() - holdStart
                                holdProgress = (elapsed / 5_000f).coerceIn(0f, 1f)
                                if (elapsed >= 5_000L) {
                                    unlocked = true
                                    latestUnlocked()
                                    break
                                }
                                delay(40)
                            }
                        }
                    }

                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull() ?: break
                            if (!change.pressed) break
                            change.consume()
                            val deltaUpPx = startY - change.position.y
                            val nextFraction = (startFraction + deltaUpPx / travelPx).coerceIn(0f, 1f)
                            swipeFraction = nextFraction
                            if (nextFraction >= 0.84f) {
                                startHoldingIfNeeded()
                            } else if (holdJob != null) {
                                stopHolding()
                            }
                        }
                    } finally {
                        if (!unlocked) {
                            stopHolding()
                            swipeFraction = 0f
                        }
                    }
                }
            }
            .padding(7.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        // Top hold zone
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .size(handleSizeDp)
                .clip(CircleShape)
                .border(
                    width = 1.5.dp,
                    color = if (isHoldingAtTop) PanelActive else PanelBorder,
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            if (!isHoldingAtTop) {
                Text(
                    text = "HOLD\n5s",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = PanelTextMuted,
                    textAlign = TextAlign.Center,
                    lineHeight = 12.sp
                )
            }
        }

        // Subtle upward chevron indicators
        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy((-8).dp)
        ) {
            repeat(3) { idx ->
                Icon(
                    imageVector = Icons.Default.KeyboardArrowUp,
                    contentDescription = null,
                    tint = PanelTextMuted.copy(alpha = 0.25f + idx * 0.18f),
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        // Draggable handle
        val offsetY = -(swipeFraction * travelPx).roundToInt()
        Box(
            modifier = Modifier
                .offset { IntOffset(0, offsetY) }
                .size(handleSizeDp)
                .clip(CircleShape)
                .background(if (isHoldingAtTop) PanelActive else PanelAccent),
            contentAlignment = Alignment.Center
        ) {
            if (isHoldingAtTop) {
                CircularProgressIndicator(
                    progress = { holdProgress },
                    modifier = Modifier.size(handleSizeDp - 4.dp),
                    color = Color.White,
                    trackColor = Color.White.copy(alpha = 0.25f),
                    strokeWidth = 4.dp
                )
                Text(
                    text = "${remainingSec}s",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            } else {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = "Drag up to unlock",
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }

    if (isHoldingAtTop) {
        LinearProgressIndicator(
            progress = { holdProgress },
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(RoundedCornerShape(999.dp)),
            color = PanelActive,
            trackColor = PanelSurface
        )
    }
}

@Composable
private fun HoldOnlyUnlockBody(
    durationMs: Long,
    onUnlocked: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val latestUnlocked by rememberUpdatedState(onUnlocked)
    var isHolding by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    val totalSecs = (durationMs / 1000L).toInt()
    val remainingSec = ((1f - progress) * totalSecs).toInt().coerceIn(0, (totalSecs - 1).coerceAtLeast(0)) + 1

    Text(
        text = "Press & hold the circle for $totalSecs seconds",
        style = MaterialTheme.typography.labelMedium,
        color = PanelTextMuted,
        textAlign = TextAlign.Center
    )

    Box(
        modifier = Modifier
            .size(126.dp)
            .clip(CircleShape)
            .background(if (isHolding) PanelActive else PanelSurface)
            .border(1.5.dp, if (isHolding) PanelActive else PanelBorder, CircleShape)
            .pointerInput(durationMs) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    var unlocked = false
                    isHolding = true
                    val startMs = System.currentTimeMillis()
                    val job = scope.launch {
                        while (true) {
                            val elapsed = System.currentTimeMillis() - startMs
                            progress = (elapsed.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                            if (elapsed >= durationMs) {
                                unlocked = true
                                latestUnlocked()
                                break
                            }
                            delay(40)
                        }
                    }
                    try {
                        while (true) {
                            val ev = awaitPointerEvent()
                            if (ev.changes.none { it.pressed }) break
                        }
                    } finally {
                        job.cancel()
                        if (!unlocked) {
                            isHolding = false
                            progress = 0f
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        if (isHolding) {
            CircularProgressIndicator(
                progress = { progress },
                modifier = Modifier.size(116.dp),
                color = Color.White,
                trackColor = Color.White.copy(alpha = 0.2f),
                strokeWidth = 5.dp
            )
            Text(
                text = "${remainingSec}s",
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Default.LockOpen,
                    contentDescription = null,
                    tint = PanelTextPrimary,
                    modifier = Modifier.size(28.dp)
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "HOLD ${totalSecs}s",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = PanelTextPrimary
                )
            }
        }
    }
}

@Composable
private fun Sequence123AndHoldUnlockBody(
    onUnlocked: () -> Unit
) {
    var nextStep by remember { mutableIntStateOf(1) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        StepGuidePill(stepNum = "1", label = "Tap 1→2→3", done = nextStep >= 4, active = nextStep < 4, modifier = Modifier.weight(1f))
        StepGuidePill(stepNum = "2", label = "Hold 3s", done = false, active = nextStep >= 4, modifier = Modifier.weight(1f))
    }

    if (nextStep < 4) {
        Text(
            text = "Tap 1, then 2, then 3 in order",
            style = MaterialTheme.typography.labelMedium,
            color = PanelTextMuted,
            textAlign = TextAlign.Center
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(156.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(PanelSurface)
                .padding(12.dp)
        ) {
            SequenceTargetCircle(
                number = 1,
                done = nextStep > 1,
                isNext = nextStep == 1,
                onClick = { nextStep = if (nextStep == 1) 2 else 1 },
                modifier = Modifier.align(Alignment.TopStart)
            )
            SequenceTargetCircle(
                number = 2,
                done = nextStep > 2,
                isNext = nextStep == 2,
                onClick = { nextStep = if (nextStep == 2) 3 else 1 },
                modifier = Modifier.align(Alignment.BottomCenter)
            )
            SequenceTargetCircle(
                number = 3,
                done = nextStep > 3,
                isNext = nextStep == 3,
                onClick = { nextStep = if (nextStep == 3) 4 else 1 },
                modifier = Modifier.align(Alignment.TopEnd)
            )
        }
    } else {
        HoldOnlyUnlockBody(durationMs = 3_000L, onUnlocked = onUnlocked)
    }
}

@Composable
private fun SequenceTargetCircle(
    number: Int,
    done: Boolean,
    isNext: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .size(52.dp)
            .clickable(onClick = onClick),
        shape = CircleShape,
        color = when {
            done -> Color(0xFF16A34A)
            isNext -> PanelActive
            else -> PanelBg
        },
        border = BorderStroke(1.5.dp, if (isNext) PanelActive else PanelBorder)
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (done) {
                Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
            } else {
                Text(
                    text = number.toString(),
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = PanelTextPrimary
                )
            }
        }
    }
}

@Composable
private fun SimpleMathUnlockBody(
    onUnlocked: () -> Unit
) {
    var seed by remember { mutableIntStateOf(0) }
    var wrongNote by remember { mutableStateOf(false) }

    val problem = remember(seed) {
        val rng = Random(System.nanoTime() + seed)
        val a = rng.nextInt(4, 12)
        val b = rng.nextInt(3, 10)
        val answer = a + b
        val distractors = buildSet {
            while (size < 3) {
                val candidate = answer + rng.nextInt(-4, 5)
                if (candidate > 0 && candidate != answer) add(candidate)
            }
        }
        Triple("$a + $b = ?", answer, (distractors + answer).shuffled(rng))
    }

    Text(
        text = "Solve to unlock:",
        style = MaterialTheme.typography.labelMedium,
        color = PanelTextMuted
    )

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = PanelSurface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = problem.first,
            modifier = Modifier.padding(vertical = 12.dp),
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            color = PanelTextPrimary,
            textAlign = TextAlign.Center
        )
    }

    if (wrongNote) {
        Text(
            text = "Try again",
            style = MaterialTheme.typography.labelSmall,
            color = Color(0xFFF87171)
        )
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        problem.third.forEach { option ->
            Button(
                onClick = {
                    if (option == problem.second) {
                        onUnlocked()
                    } else {
                        wrongNote = true
                        seed++
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = PanelSurface,
                    contentColor = PanelTextPrimary
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(
                    text = option.toString(),
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun StepGuidePill(
    stepNum: String,
    label: String,
    done: Boolean,
    active: Boolean,
    modifier: Modifier = Modifier
) {
    val bg = when {
        done -> Color(0xFF15803D).copy(alpha = 0.25f)
        active -> PanelActive.copy(alpha = 0.24f)
        else -> PanelSurface
    }
    val fg = when {
        done -> Color(0xFF4ADE80)
        active -> Color(0xFF5EEAD4)
        else -> PanelTextMuted
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = bg,
        border = BorderStroke(1.dp, fg.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(
                text = if (done) "✓" else "$stepNum.",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = fg
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = fg,
                maxLines = 1
            )
        }
    }
}
