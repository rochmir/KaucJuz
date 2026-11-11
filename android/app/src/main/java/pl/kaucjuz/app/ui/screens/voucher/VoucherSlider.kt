package pl.kaucjuz.app.ui.screens.voucher

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import pl.kaucjuz.app.R
import pl.kaucjuz.app.ui.rememberAppHaptics
import pl.kaucjuz.app.ui.theme.KaucGradient
import pl.kaucjuz.app.ui.theme.KaucTheme
import pl.kaucjuz.app.ui.theme.kaucShadow
import kotlin.math.roundToInt

private const val THRESHOLD = 0.85f

/**
 * Suwak „Przesuń, aby oznaczyć jako wykorzystany” (.d-suwak z demo):
 * - tor z gradientowym wypełnieniem rosnącym za gałką,
 * - tekst zanikający wraz z postępem,
 * - okrągła gałka z ikoną ArrowForward / CheckCircle,
 * - próg 0.85 zatwierdza akcję,
 * - stuknięcie w gałkę szturcha suwak bez zatwierdzania,
 * - TalkBack: customActions.
 */
@Composable
fun VoucherSlider(
    onConfirmed: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = KaucTheme.colors
    val density = LocalDensity.current
    val coroutineScope = rememberCoroutineScope()
    val haptics = rememberAppHaptics()

    val trackHeight = 56.dp
    val trackShape = RoundedCornerShape(16.dp)
    val knobSize = 48.dp
    val knobMargin = 4.dp
    val knobShape = RoundedCornerShape(14.dp)

    val offsetAnim = remember { Animatable(0f) }
    var isConfirmed by remember { mutableStateOf(false) }
    var passedThreshold by remember { mutableStateOf(false) }
    var totalDragDistance by remember { mutableFloatStateOf(0f) }

    val talkbackActionLabel = stringResource(R.string.voucher_slider_talkback_action)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(trackHeight)
            .kaucShadow(trackShape)
            .clip(trackShape)
            .background(c.pow)
            .semantics {
                customActions = listOf(
                    CustomAccessibilityAction(talkbackActionLabel) {
                        if (!isConfirmed) {
                            isConfirmed = true
                            haptics.confirm()
                            coroutineScope.launch {
                                onConfirmed()
                            }
                            true
                        } else {
                            false
                        }
                    },
                )
            },
    ) {
        val trackWidthPx = constraints.maxWidth.toFloat()
        val knobSizePx = with(density) { knobSize.toPx() }
        val knobMarginPx = with(density) { knobMargin.toPx() }
        val maxDragPx = (trackWidthPx - knobSizePx - 2 * knobMarginPx).coerceAtLeast(0f)

        val progress = if (maxDragPx > 0f) (offsetAnim.value / maxDragPx).coerceIn(0f, 1f) else 0f
        val textAlpha = (1f - progress * 1.5f).coerceIn(0f, 1f)

        // Gradientowe wypełnienie rosnące za gałką
        val fillWidthDp = with(density) { (offsetAnim.value + knobSizePx + knobMarginPx * 2).toDp() }
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .size(width = fillWidthDp, height = trackHeight)
                .background(KaucGradient),
        )

        // Zanikający tekst
        Text(
            text = stringResource(R.string.voucher_swipe_to_use),
            color = c.pom,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 60.dp, end = 16.dp)
                .alpha(textAlpha)
                .align(Alignment.Center),
        )

        // Gałka suwaka
        Box(
            modifier = Modifier
                .offset { IntOffset(x = (knobMarginPx + offsetAnim.value).roundToInt(), y = knobMarginPx.roundToInt()) }
                .size(knobSize)
                .clip(knobShape)
                .pointerInput(maxDragPx, isConfirmed) {
                    if (isConfirmed) return@pointerInput

                    detectHorizontalDragGestures(
                        onDragStart = {
                            totalDragDistance = 0f
                        },
                        onDragEnd = {
                            if (isConfirmed) return@detectHorizontalDragGestures

                            // Jeśli ruch był minimalny (tap / stuknięcie), tylko szturchnij
                            val tapThresholdPx = with(density) { 6.dp.toPx() }
                            if (totalDragDistance < tapThresholdPx) {
                                coroutineScope.launch {
                                    val nudgePx = with(density) { 12.dp.toPx() }
                                    offsetAnim.animateTo(nudgePx, tween(120))
                                    offsetAnim.animateTo(0f, tween(180))
                                }
                                return@detectHorizontalDragGestures
                            }

                            val finalProgress = if (maxDragPx > 0f) offsetAnim.value / maxDragPx else 0f
                            if (finalProgress >= THRESHOLD) {
                                isConfirmed = true
                                haptics.confirm()
                                coroutineScope.launch {
                                    offsetAnim.animateTo(maxDragPx, tween(150))
                                    onConfirmed()
                                }
                            } else {
                                coroutineScope.launch {
                                    offsetAnim.animateTo(0f, tween(250))
                                }
                            }
                            passedThreshold = false
                        },
                        onDragCancel = {
                            if (!isConfirmed) {
                                coroutineScope.launch {
                                    offsetAnim.animateTo(0f, tween(250))
                                }
                            }
                            passedThreshold = false
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            if (isConfirmed) return@detectHorizontalDragGestures
                            change.consume()
                            totalDragDistance += kotlin.math.abs(dragAmount)
                            val newOffset = (offsetAnim.value + dragAmount).coerceIn(0f, maxDragPx)
                            val currProgress = if (maxDragPx > 0f) newOffset / maxDragPx else 0f

                            if (currProgress >= THRESHOLD && !passedThreshold) {
                                passedThreshold = true
                                haptics.tick()
                            } else if (currProgress < THRESHOLD && passedThreshold) {
                                passedThreshold = false
                            }

                            coroutineScope.launch {
                                offsetAnim.snapTo(newOffset)
                            }
                        },
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (isConfirmed) Icons.Rounded.CheckCircle else Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = null,
                tint = c.tusz,
                modifier = Modifier.size(28.dp),
            )
        }
    }
}
