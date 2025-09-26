package com.example.pad.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.pad.data.KeystrokeSample

@Composable
fun NumericKeyboard(
    onKeyPressed: (KeystrokeSample) -> Unit,
    onDeletePressed: () -> Unit,
    onConfirmPressed: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    showConfirmButton: Boolean = true,
    enabled: Boolean = true
) {
    LocalDensity.current

    Column(
        modifier = modifier.fillMaxWidth(0.8f),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        for (row in 0..2) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                for (col in 1..3) {
                    val number = row * 3 + col
                    NumericKey(
                        key = number.toString(),
                        onKeyPressed = onKeyPressed,
                        modifier = Modifier.weight(1f),
                        enabled = enabled
                    )
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ActionKey(
                text = "⌫",
                onClick = onDeletePressed,
                backgroundColor = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.weight(1f),
                enabled = enabled
            )
            NumericKey(
                key = "0",
                onKeyPressed = onKeyPressed,
                modifier = Modifier.weight(1f),
                enabled = enabled
            )

            if (showConfirmButton && onConfirmPressed != null) {
                ActionKey(
                    text = "✓",
                    onClick = onConfirmPressed,
                    backgroundColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.weight(1f),
                    enabled = enabled
                )
            } else {
                Spacer(modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun NumericKey(
    key: String,
    onKeyPressed: (KeystrokeSample) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    var isPressed by remember { mutableStateOf(false) }
    var pressStartTime by remember { mutableLongStateOf(0L) }
    var pressPosition by remember { mutableStateOf(Pair(0f, 0f)) }

    val backgroundColor = when {
        !enabled -> MaterialTheme.colorScheme.surface.copy(alpha = 0.5f)
        isPressed -> MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
        else -> MaterialTheme.colorScheme.surface
    }

    Box(
        modifier = modifier
            .aspectRatio(1.2f)
            .clip(RoundedCornerShape(8.dp))
            .background(backgroundColor)
            .border(
                1.dp,
                MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
                RoundedCornerShape(8.dp)
            )
            .pointerInput(key, enabled) {
                if (enabled) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            val pointer = event.changes.firstOrNull()

                            pointer?.let { change ->
                                when {
                                    change.pressed && !isPressed -> {
                                        isPressed = true
                                        pressStartTime = System.currentTimeMillis()
                                        pressPosition = Pair(change.position.x, change.position.y)
                                        change.consume()
                                    }

                                    !change.pressed && isPressed -> {
                                        isPressed = false
                                        val releaseTime = System.currentTimeMillis()

                                        val sample = KeystrokeSample(
                                            key = key,
                                            pressTime = pressStartTime,
                                            releaseTime = releaseTime,
                                            x = pressPosition.first,
                                            y = pressPosition.second
                                        )

                                        onKeyPressed(sample)
                                        change.consume()
                                    }
                                }
                            }
                        }
                    }
                } else {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            event.changes.forEach { it.consume() }
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = key,
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium,
            color = if (enabled) MaterialTheme.colorScheme.onSurface 
                   else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun ActionKey(
    text: String,
    onClick: () -> Unit,
    backgroundColor: Color,
    contentColor: Color,
    enabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    var isPressed by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .aspectRatio(1.2f)
            .clip(RoundedCornerShape(8.dp))
            .background(
                when {
                    !enabled -> backgroundColor.copy(alpha = 0.5f)
                    isPressed -> backgroundColor.copy(alpha = 0.8f)
                    else -> backgroundColor
                }
            )
            .border(
                1.dp,
                MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
                RoundedCornerShape(8.dp)
            )
            .then(
                if (enabled) {
                    Modifier.pointerInput(text) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent()
                                val pointer = event.changes.firstOrNull()

                                pointer?.let { change ->
                                    when {
                                        change.pressed && !isPressed -> {
                                            isPressed = true
                                            change.consume()
                                        }

                                        !change.pressed && isPressed -> {
                                            isPressed = false
                                            onClick()
                                            change.consume()
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Modifier.pointerInput(text) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent()
                                event.changes.forEach { it.consume() }
                            }
                        }
                    }
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium,
            color = if (enabled) contentColor else contentColor.copy(alpha = 0.5f),
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun SequenceDisplay(
    sequence: String,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Text(
            text = if (sequence.isEmpty()) "Enter a sequence..." else sequence,
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            color = if (sequence.isEmpty())
                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
            else
                MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}