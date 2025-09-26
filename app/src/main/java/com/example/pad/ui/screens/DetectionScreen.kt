package com.example.pad.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.pad.data.PredictionResult
import com.example.pad.ui.components.NumericKeyboard
import com.example.pad.viewmodel.BiometricAuthViewModel
import com.example.pad.viewmodel.DETECT_SAMPLES
import com.example.pad.viewmodel.HIGH_CONFIDENCE_THRESHOLD
import com.example.pad.viewmodel.MEDIUM_CONFIDENCE_THRESHOLD

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetectionScreen(
    viewModel: BiometricAuthViewModel,
    onNavigateToEnrollment: () -> Unit,
    modifier: Modifier = Modifier
) {
    val detectionState by viewModel.detectionState.collectAsStateWithLifecycle()
    val enrollmentState by viewModel.enrollmentState.collectAsStateWithLifecycle()
    val currentSequence by viewModel.currentSequence.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.resetVerification()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "Identity Verification",
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            textAlign = TextAlign.Center
        )

        if (!enrollmentState.isModelTrained) {
            NoModelWarning(onNavigateToEnrollment = onNavigateToEnrollment)
        } else {
            if (!detectionState.hasStartedVerification && detectionState.lastPrediction == null) {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Ready to verify your identity",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "You will type $DETECT_SAMPLES random sequences",
                            fontSize = 14.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                Button(
                    onClick = { viewModel.startVerification() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary
                    )
                ) {
                    Text(
                        text = "Start Verification",
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            if (detectionState.hasStartedVerification || detectionState.lastPrediction != null) {
                if (detectionState.hasStartedVerification) {
                    VerificationProgressSection(
                        current = detectionState.currentSampleNumber,
                        target = detectionState.targetSamples,
                        progress = detectionState.progress
                    )
                }

                if (detectionState.isProcessing || detectionState.lastPrediction != null) {
                    PredictionResultDisplay(
                        prediction = detectionState.lastPrediction,
                        isProcessing = detectionState.isProcessing
                    )
                }

                if (detectionState.hasStartedVerification && detectionState.lastPrediction == null) {
                    VerificationSequenceDisplay(
                        targetSequence = detectionState.currentTargetSequence,
                        currentSequence = currentSequence
                    )

                    NumericKeyboard(
                        onKeyPressed = { sample -> viewModel.addKeystroke(sample) },
                        onDeletePressed = { viewModel.deleteLastDigit() },
                        modifier = Modifier.padding(horizontal = 8.dp),
                        showConfirmButton = false,
                        enabled = true
                    )
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            OutlinedButton(
                onClick = onNavigateToEnrollment,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Back to Enrollment",
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

@Composable
private fun NoModelWarning(
    onNavigateToEnrollment: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer
        )
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Warning,
                contentDescription = null,
                modifier = Modifier.size(48.dp),
                tint = MaterialTheme.colorScheme.onErrorContainer
            )

            Text(
                text = "Model not trained",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onErrorContainer,
                textAlign = TextAlign.Center
            )

            Text(
                text = "You need to complete the enrollment process before verifying your identity.",
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onErrorContainer,
                textAlign = TextAlign.Center,
                lineHeight = 20.sp
            )

            Button(
                onClick = onNavigateToEnrollment,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error
                )
            ) {
                Text(
                    text = "Go to Enrollment",
                    color = MaterialTheme.colorScheme.onError
                )
            }
        }
    }
}

@Composable
private fun PredictionResultDisplay(
    prediction: PredictionResult?,
    isProcessing: Boolean,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .height(200.dp),
        colors = CardDefaults.cardColors(
            containerColor = when {
                isProcessing -> MaterialTheme.colorScheme.surfaceVariant
                prediction?.isOwner == true -> Color(0xFF4CAF50).copy(alpha = 0.1f)
                prediction?.isOwner == false -> Color(0xFFF44336).copy(alpha = 0.1f)
                else -> MaterialTheme.colorScheme.surfaceVariant
            }
        )
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            when {
                isProcessing -> {
                    ProcessingDisplay()
                }

                prediction != null -> {
                    PredictionDisplay(prediction = prediction)
                }

                else -> {
                    PlaceholderDisplay()
                }
            }
        }
    }
}

@Composable
private fun ProcessingDisplay() {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(32.dp),
            strokeWidth = 3.dp,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = "Analyzing pattern...",
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun PredictionDisplay(prediction: PredictionResult) {

    val backgroundColor = when {
        prediction.confidence >= HIGH_CONFIDENCE_THRESHOLD -> Color(0xFF4CAF50)
        prediction.confidence >= MEDIUM_CONFIDENCE_THRESHOLD -> Color(0xFFFF9800)
        else -> Color(0xFFF44336)
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(backgroundColor),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (prediction.isOwner) Icons.Filled.Check else Icons.Filled.Close,
                contentDescription = null,
                modifier = Modifier.size(32.dp),
                tint = Color.White
            )
        }
        Spacer(modifier = Modifier.padding(4.dp))

        Text(
            text = if (prediction.isOwner) "User Authenticated" else "Access Denied",
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = backgroundColor
        )
        Spacer(modifier = Modifier.padding(4.dp))

        Text(
            text = when {
                prediction.confidence >= HIGH_CONFIDENCE_THRESHOLD -> "High confidence"
                prediction.confidence >= MEDIUM_CONFIDENCE_THRESHOLD -> "Medium confidence"
                else -> "Low confidence"
            },
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface
        )

        Text(
            text = "Threshold: ${prediction.confidencePercentage}%",
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface
        )

        LinearProgressIndicator(
            progress = { prediction.confidence },
            modifier = Modifier
                .width(120.dp)
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp)),
            color = backgroundColor,
            trackColor = backgroundColor.copy(alpha = 0.3f),
        )
    }
}

@Composable
private fun PlaceholderDisplay() {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = Icons.Filled.Person,
            contentDescription = null,
            modifier = Modifier.size(40.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
        )
        Text(
            text = "Enter a sequence\nto verify your identity",
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
            textAlign = TextAlign.Center,
            lineHeight = 20.sp
        )
    }
}

@Composable
private fun VerificationProgressSection(
    current: Int,
    target: Int,
    progress: Float,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Verification Progress",
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "$current/$target",
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.primary
            )
        }

        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp),
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.primaryContainer,
        )
    }
}

@Composable
private fun VerificationSequenceDisplay(
    targetSequence: String,
    currentSequence: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "Type this sequence:",
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer
            )
        ) {
            Text(
                text = targetSequence.ifEmpty { "------" },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant
            )
        ) {
            Text(
                text = currentSequence.ifEmpty { "Enter sequence..." },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
                color = if (currentSequence.isEmpty())
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                else
                    MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}