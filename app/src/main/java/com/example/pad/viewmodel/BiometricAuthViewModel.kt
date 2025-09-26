package com.example.pad.viewmodel

import android.content.Context
import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.pad.data.KeystrokeSample
import com.example.pad.data.KeystrokeSequence
import com.example.pad.data.PredictionResult
import com.example.pad.ml.KeystrokeDynamicsModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class BiometricAuthViewModel : ViewModel() {

    private val model = KeystrokeDynamicsModel()

    private val _enrollmentState = MutableStateFlow(EnrollmentState())
    val enrollmentState: StateFlow<EnrollmentState> = _enrollmentState.asStateFlow()

    private val _detectionState = MutableStateFlow(DetectionState())
    val detectionState: StateFlow<DetectionState> = _detectionState.asStateFlow()

    private val _currentSequence = MutableStateFlow("")
    val currentSequence: StateFlow<String> = _currentSequence.asStateFlow()

    private val _currentSamples = MutableStateFlow<List<KeystrokeSample>>(emptyList())

    private var appContext: Context? = null

    fun setContext(context: Context) {
        appContext = context.applicationContext
        loadModelIfExists()
    }

    fun addKeystroke(sample: KeystrokeSample) {
        // Only check max samples limit during enrollment, not during verification
        if (_enrollmentState.value.hasStartedEnrollment &&
            !_detectionState.value.hasStartedVerification &&
            _enrollmentState.value.isMaxSamplesReached
        ) {
            return
        }

        val currentSamples = _currentSamples.value.toMutableList()
        currentSamples.add(sample)
        _currentSamples.value = currentSamples

        val newSequence = _currentSequence.value + sample.key
        _currentSequence.value = newSequence

        if (_enrollmentState.value.hasStartedEnrollment &&
            newSequence == _enrollmentState.value.currentTargetSequence
        ) {
            confirmSequenceForEnrollment()
        } else if (_detectionState.value.hasStartedVerification &&
            newSequence == _detectionState.value.currentTargetSequence
        ) {
            confirmSequenceForVerification()
        }
    }

    fun deleteLastDigit() {
        // Only check max samples limit during enrollment, not during verification
        if (_enrollmentState.value.hasStartedEnrollment &&
            !_detectionState.value.hasStartedVerification &&
            _enrollmentState.value.isMaxSamplesReached
        ) {
            return
        }

        val currentSequence = _currentSequence.value
        if (currentSequence.isNotEmpty()) {
            _currentSequence.value = currentSequence.dropLast(1)

            val currentSamples = _currentSamples.value.toMutableList()
            if (currentSamples.isNotEmpty()) {
                currentSamples.removeLastOrNull()
                _currentSamples.value = currentSamples
            }
        }
    }

    fun confirmSequenceForEnrollment() {
        val sequence = _currentSequence.value
        val samples = _currentSamples.value
        val targetSequence = _enrollmentState.value.currentTargetSequence

        if (sequence == targetSequence && samples.isNotEmpty()) {
            val keystrokeSequence = KeystrokeSequence(
                samples = samples,
                sequenceNumber = sequence
            )

            val currentState = _enrollmentState.value
            val updatedSequences = currentState.collectedSequences + keystrokeSequence

            _enrollmentState.value = currentState.copy(
                collectedSequences = updatedSequences,
                samplesCount = updatedSequences.size,
                canTrain = updatedSequences.size >= TRAIN_SAMPLES
            )

            clearCurrentSequence()

            if (updatedSequences.size < TRAIN_SAMPLES) {
                generateNextTargetSequence()
            }
        }
    }

    fun startVerification() {
        Log.d("Equinox", "===== Starting verification process =====")
        Log.d("Equinox", "Initializing verification state for $DETECT_SAMPLES-sample collection")
        _detectionState.value = _detectionState.value.copy(
            hasStartedVerification = true,
            currentSampleNumber = 0,
            verificationSamples = emptyList(),
            lastPrediction = null
        )
        generateNextTargetSequenceForVerification()
    }

    private fun generateNextTargetSequenceForVerification() {
        val newSequence = generateRandomSequence()
        Log.d("Equinox", "Generated new target sequence for verification: $newSequence")
        _detectionState.value = _detectionState.value.copy(currentTargetSequence = newSequence)
    }

    fun confirmSequenceForVerification() {
        val sequence = _currentSequence.value
        val samples = _currentSamples.value
        val targetSequence = _detectionState.value.currentTargetSequence

        if (sequence == targetSequence && samples.isNotEmpty()) {
            val keystrokeSequence = KeystrokeSequence(
                samples = samples,
                sequenceNumber = sequence
            )

            val currentState = _detectionState.value
            val updatedSamples = currentState.verificationSamples + keystrokeSequence
            val nextSampleNumber = currentState.currentSampleNumber + 1

            _detectionState.value = currentState.copy(
                verificationSamples = updatedSamples,
                currentSampleNumber = nextSampleNumber
            )

            clearCurrentSequence()

            if (nextSampleNumber < DETECT_SAMPLES) {
                generateNextTargetSequenceForVerification()
            } else {
                performFinalVerification(updatedSamples)
            }
        }
    }

    private fun performFinalVerification(samples: List<KeystrokeSequence>) {
        Log.d("Equinox", "===== Starting final verification with ${samples.size} samples =====")
        _detectionState.value = _detectionState.value.copy(isProcessing = true)

        viewModelScope.launch {
            try {
                Log.d("Equinox", "Processing each sample for prediction...")
                val confidenceScores = samples.mapIndexed { index, sample ->
                    val confidence = model.predict(sample)
                    Log.d(
                        "Equinox",
                        "Sample ${index + 1}: sequence = ${sample.sequenceNumber} – confidence: $confidence"
                    )
                    confidence
                }

                val averageConfidence = confidenceScores.average().toFloat()
                val isOwner = averageConfidence >= HIGH_CONFIDENCE_THRESHOLD
                val result = PredictionResult(
                    isOwner = isOwner,
                    confidence = averageConfidence
                )

                Log.d("Equinox", "===== Final verification completed successfully =====")
                Log.d(
                    "Equinox",
                    "Final result: isOwner = ${result.isOwner}, confidence = ${result.confidence}"
                )

                _detectionState.value = _detectionState.value.copy(
                    lastPrediction = result,
                    isProcessing = false,
                    hasStartedVerification = false
                )
            } catch (e: Exception) {
                Log.e("Equinox", "===== Error during final verification =====", e)
                Log.e("Equinox", "Error details: ${e.message}")
                _detectionState.value = _detectionState.value.copy(
                    isProcessing = false,
                    lastPrediction = PredictionResult(isOwner = false, confidence = 0.5f),
                    hasStartedVerification = false
                )
            }
        }
    }

    fun resetVerification() {
        Log.d("Equinox", "===== Resetting verification state =====")
        Log.d("Equinox", "Clearing all previous verification data and results")
        _detectionState.value = DetectionState()
        clearCurrentSequence()
    }

    fun trainModel() {
        val sequences = _enrollmentState.value.collectedSequences
        if (sequences.size < 10) return

        _enrollmentState.value = _enrollmentState.value.copy(isTraining = true)

        viewModelScope.launch {
            try {
                val success = model.train(sequences)
                if (success) {
                    appContext?.let { context ->
                        model.saveModel(context, KeystrokeDynamicsModel.MODEL_FILENAME)
                        saveEnrollmentData(context, sequences)
                    }

                    _enrollmentState.value = _enrollmentState.value.copy(
                        isTraining = false,
                        isModelTrained = true
                    )
                } else {
                    _enrollmentState.value = _enrollmentState.value.copy(
                        isTraining = false,
                        trainError = "Training error. Need more samples."
                    )
                }
            } catch (e: Exception) {
                _enrollmentState.value = _enrollmentState.value.copy(
                    isTraining = false,
                    trainError = "Error: ${e.message}"
                )
            }
        }
    }

    fun startEnrollment() {
        _enrollmentState.value = _enrollmentState.value.copy(hasStartedEnrollment = true)
        generateNextTargetSequence()
    }

    fun resetEnrollment() {
        _enrollmentState.value = EnrollmentState()
        clearCurrentSequence()

        appContext?.let { context ->
            viewModelScope.launch {
                clearSavedData(context)
            }
        }
    }


    fun clearCurrentSequence() {
        _currentSequence.value = ""
        _currentSamples.value = emptyList()
    }

    private fun generateRandomSequence(): String {
        return (100000..999999).random().toString()
    }

    private fun generateNextTargetSequence() {
        val newSequence = generateRandomSequence()
        _enrollmentState.value = _enrollmentState.value.copy(currentTargetSequence = newSequence)
    }

    private fun loadModelIfExists() {
        appContext?.let { context ->
            viewModelScope.launch {
                try {
                    val modelLoaded =
                        model.loadModel(context, KeystrokeDynamicsModel.MODEL_FILENAME)
                    if (modelLoaded) {
                        _enrollmentState.value = _enrollmentState.value.copy(isModelTrained = true)
                        loadEnrollmentData(context)
                        Log.d("Equinox", "Model loaded successfully")
                    } else {
                        Log.d("Equinox", "No compatible model found or model load failed")
                    }
                } catch (e: Exception) {
                    Log.w("Equinox", "Error loading model: ${e.message}")
                    // Clear incompatible model file
                    try {
                        val modelFile =
                            java.io.File(context.filesDir, KeystrokeDynamicsModel.MODEL_FILENAME)
                        if (modelFile.exists()) {
                            modelFile.delete()
                            Log.d("Equinox", "Deleted incompatible model file")
                        }
                    } catch (deleteError: Exception) {
                        Log.w("Equinox", "Error deleting model file: ${deleteError.message}")
                    }
                }
            }
        }
    }


    private suspend fun saveEnrollmentData(context: Context, sequences: List<KeystrokeSequence>) {
        try {
            context.dataStore.edit { preferences ->
                preferences[PreferencesKeys.ENROLLMENT_COUNT] = sequences.size
                preferences[PreferencesKeys.MODEL_TRAINED] = true
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }


    private suspend fun loadEnrollmentData(context: Context) {
        try {
            val preferences = context.dataStore.data.first()
            val enrollmentCount = preferences[PreferencesKeys.ENROLLMENT_COUNT] ?: 0
            val modelTrained = preferences[PreferencesKeys.MODEL_TRAINED] ?: false

            if (modelTrained && enrollmentCount > 0) {
                _enrollmentState.value = _enrollmentState.value.copy(
                    samplesCount = enrollmentCount,
                    isModelTrained = true,
                    canTrain = false,
                    hasStartedEnrollment = true
                )
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }


    private suspend fun clearSavedData(context: Context) {
        try {

            context.dataStore.edit { preferences ->
                preferences.clear()
            }


            val modelFile = java.io.File(context.filesDir, KeystrokeDynamicsModel.MODEL_FILENAME)
            if (modelFile.exists()) {
                modelFile.delete()
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}


data class EnrollmentState(
    val collectedSequences: List<KeystrokeSequence> = emptyList(),
    val samplesCount: Int = 0,
    val canTrain: Boolean = false,
    val isTraining: Boolean = false,
    val isModelTrained: Boolean = false,
    val trainError: String? = null,
    val hasStartedEnrollment: Boolean = false,
    val currentTargetSequence: String = ""
) {
    val targetSamples = TRAIN_SAMPLES
    val progress: Float = (samplesCount.toFloat() / targetSamples).coerceAtMost(1f)
    val isMaxSamplesReached: Boolean = samplesCount >= TRAIN_SAMPLES
}


data class DetectionState(
    val isProcessing: Boolean = false,
    val lastPrediction: PredictionResult? = null,
    val hasStartedVerification: Boolean = false,
    val currentTargetSequence: String = "",
    val verificationSamples: List<KeystrokeSequence> = emptyList(),
    val currentSampleNumber: Int = 0
) {
    val targetSamples = DETECT_SAMPLES
    val progress: Float = (currentSampleNumber.toFloat() / targetSamples).coerceAtMost(1f)
}


private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "biometric_auth")

private object PreferencesKeys {
    val ENROLLMENT_COUNT = intPreferencesKey("enrollment_count")
    val MODEL_TRAINED = booleanPreferencesKey("model_trained")
}

const val TRAIN_SAMPLES = 10
const val DETECT_SAMPLES = 2
const val HIGH_CONFIDENCE_THRESHOLD = 0.75f
const val MEDIUM_CONFIDENCE_THRESHOLD = 0.50f
