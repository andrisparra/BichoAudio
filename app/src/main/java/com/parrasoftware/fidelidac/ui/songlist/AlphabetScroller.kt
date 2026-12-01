package com.parrasoftware.fidelidac.ui.songlist

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val ScrollerLetters: List<Char> =
    listOf(TabContent.TOP, '0') + ('A'..'Z').toList() + TabContent.OTHER
private val ItemHeight = 17.dp

@Composable
internal fun AlphabetScroller(
    content: TabContent,
    gridState: LazyGridState,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    var dragLetter by remember { mutableStateOf<Char?>(null) }
    var bubbleLetter by remember { mutableStateOf('A') }
    val currentLetter by remember(content) {
        derivedStateOf { content.letters.getOrNull(gridState.firstVisibleItemIndex) }
    }
    val activeLetter by remember { derivedStateOf { dragLetter ?: currentLetter } }

    // Solo se muestra mientras se desliza el dedo; en reposo queda invisible (pero sigue sensible al toque).
    val barAlpha by animateFloatAsState(
        targetValue = if (dragLetter != null) 1f else 0f,
        animationSpec = tween(durationMillis = 180),
        label = "barAlpha",
    )

    // Salto directo (sin animación) mientras se arrastra: respuesta inmediata.
    LaunchedEffect(dragLetter, content) {
        val letter = dragLetter ?: return@LaunchedEffect
        gridState.scrollToItem(content.indexForLetter(letter))
    }

    Box(modifier.fillMaxHeight(), contentAlignment = Alignment.CenterEnd) {
        AnimatedVisibility(
            visible = dragLetter != null,
            enter = fadeIn() + scaleIn(spring(dampingRatio = 0.6f), initialScale = 0.6f),
            exit = fadeOut() + scaleOut(targetScale = 0.8f),
            modifier = Modifier.padding(end = 48.dp),
        ) {
            Box(
                Modifier.size(76.dp).clip(CircleShape).background(FidelColors.Gold),
                contentAlignment = Alignment.Center,
            ) {
                BasicText(
                    text = displayOf(bubbleLetter),
                    style = TextStyle(color = Color.Black, fontSize = 36.sp, fontWeight = FontWeight.Bold),
                )
            }
        }

        Column(
            Modifier
                .padding(end = 2.dp)
                .width(30.dp)
                .graphicsLayer { alpha = barAlpha }
                .clip(RoundedCornerShape(15.dp))
                .background(Color(0x66000000))
                .pointerInput(content) {
                    val itemPx = ItemHeight.toPx()
                    fun letterAt(y: Float) =
                        ScrollerLetters[(y / itemPx).toInt().coerceIn(0, ScrollerLetters.lastIndex)]
                    fun select(letter: Char) {
                        if (letter != dragLetter) {
                            dragLetter = letter
                            bubbleLetter = letter
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                    }
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        select(letterAt(down.position.y))
                        down.consume()
                        while (true) {
                            val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) break
                            select(letterAt(change.position.y))
                            change.consume()
                        }
                        dragLetter = null
                    }
                },
        ) {
            ScrollerLetters.forEach { letter ->
                LetterCell(
                    letter = letter,
                    active = letter == activeLetter && letter != TabContent.TOP,
                    exists = letter == TabContent.TOP || content.hasLetter(letter),
                )
            }
        }
    }
}

@Composable
private fun LetterCell(letter: Char, active: Boolean, exists: Boolean) {
    val scale by animateFloatAsState(if (active) 1.35f else 1f, spring(dampingRatio = 0.6f), label = "letterScale")
    Box(Modifier.height(ItemHeight).width(30.dp), contentAlignment = Alignment.Center) {
        if (letter == TabContent.TOP) {
            Canvas(Modifier.size(10.dp)) {
                val s = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
                val c = Color(0xB3FFFFFF)
                drawLine(c, Offset(size.width * .1f, size.height * .45f), Offset(size.width * .5f, size.height * .1f), s.width, StrokeCap.Round)
                drawLine(c, Offset(size.width * .9f, size.height * .45f), Offset(size.width * .5f, size.height * .1f), s.width, StrokeCap.Round)
                drawLine(c, Offset(size.width * .1f, size.height * .9f), Offset(size.width * .5f, size.height * .55f), s.width, StrokeCap.Round)
                drawLine(c, Offset(size.width * .9f, size.height * .9f), Offset(size.width * .5f, size.height * .55f), s.width, StrokeCap.Round)
            }
        } else {
            BasicText(
                text = displayOf(letter),
                style = TextStyle(
                    color = when {
                        active -> FidelColors.Gold
                        exists -> Color(0xCCFFFFFF)
                        else -> Color(0x40FFFFFF)
                    },
                    fontSize = 11.sp,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                    textAlign = TextAlign.Center,
                ),
                modifier = Modifier.graphicsLayer { scaleX = scale; scaleY = scale },
            )
        }
    }
}

private fun displayOf(c: Char): String = if (c == TabContent.OTHER) "#" else c.toString()
