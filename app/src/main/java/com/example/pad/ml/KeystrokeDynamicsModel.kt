package com.example.pad.ml

import android.content.Context
import android.util.Log
import com.example.pad.data.FeatureVector
import com.example.pad.data.KeystrokeSequence
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.exp
import kotlin.random.Random


class KeystrokeDynamicsModel {

    private var weights = FloatArray(FeatureVector.FEATURE_COUNT) { Random.nextFloat() * 0.01f }
    private var bias = 0f

    private var featureMeans = FloatArray(FeatureVector.FEATURE_COUNT)
    private var featureStds = FloatArray(FeatureVector.FEATURE_COUNT)

    private val learningRate = 0.01f
    private val epochs = 100
    private val regularizationStrength = 0.001f

    suspend fun train(ownerSequences: List<KeystrokeSequence>): Boolean =
        withContext(Dispatchers.Default) {

            try {
                val positiveFeatures =
                    ownerSequences.map { FeatureVector.fromKeystrokeSequence(it) }

                val negativeFeatures = generateNegativeSamples(positiveFeatures)

                val allFeatures = positiveFeatures + negativeFeatures
                val labels =
                    FloatArray(allFeatures.size) { if (it < positiveFeatures.size) 1f else 0f }

                normalizeFeatures(allFeatures.map { it.toFloatArray() })

                val normalizedFeatures = allFeatures.map { normalizeVector(it.toFloatArray()) }

                Log.d("Equinox", "Training model with:")
                Log.d("Equinox", "  Positive samples: ${positiveFeatures.size}")
                Log.d("Equinox", "  Negative samples: ${negativeFeatures.size}")
                Log.d("Equinox", "  Total samples: ${allFeatures.size}")
                Log.d("Equinox", "  Feature means: ${featureMeans.contentToString()}")
                Log.d("Equinox", "  Feature stds: ${featureStds.contentToString()}")

                trainLogisticRegression(normalizedFeatures, labels)

                Log.d("Equinox", "Training completed:")
                Log.d("Equinox", "  Final weights: ${weights.contentToString()}")
                Log.d("Equinox", "  Final bias: $bias")

                true
            } catch (e: Exception) {
                e.printStackTrace()
                false
            }
        }


    suspend fun predict(sequence: KeystrokeSequence): Float = withContext(Dispatchers.Default) {
        try {
            val featureVector = FeatureVector.fromKeystrokeSequence(sequence)
            val normalizedFeatures = normalizeVector(featureVector.toFloatArray())

            val logit = bias + normalizedFeatures.zip(weights).sumOf { (feature, weight) ->
                (feature * weight).toDouble()
            }.toFloat()

            val prediction = sigmoid(logit)

//            Log.d("Equinox", "Prediction debug:")
//            Log.d("Equinox", "  Raw features: ${featureVector.toFloatArray().contentToString()}")
//            Log.d("Equinox", "  Normalized features: ${normalizedFeatures.contentToString()}")
//            Log.d("Equinox", "  Logit: $logit, Prediction: $prediction")
//            Log.d("Equinox", "  Bias: $bias")
//            Log.d("Equinox", "  Weights: ${weights.contentToString()}")

            prediction

        } catch (e: Exception) {
            e.printStackTrace()
            0.5f
        }
    }

    suspend fun saveModel(context: Context, filename: String): Boolean =
        withContext(Dispatchers.IO) {
            try {
                val file = File(context.filesDir, filename)
                FileOutputStream(file).use { fos ->

                    fos.write(weights.size.toString().toByteArray())
                    fos.write("\n".toByteArray())

                    weights.forEach { weight ->
                        fos.write("$weight\n".toByteArray())
                    }

                    fos.write("$bias\n".toByteArray())

                    featureMeans.forEach { mean ->
                        fos.write("$mean\n".toByteArray())
                    }

                    featureStds.forEach { std ->
                        fos.write("$std\n".toByteArray())
                    }
                }
                true
            } catch (e: Exception) {
                e.printStackTrace()
                false
            }
        }

    suspend fun loadModel(context: Context, filename: String): Boolean =
        withContext(Dispatchers.IO) {
            try {
                val file = File(context.filesDir, filename)
                if (!file.exists()) return@withContext false

                val lines = file.readLines()
                var index = 0

                val weightCount = lines[index++].toInt()
                
                if (weightCount != FeatureVector.FEATURE_COUNT) {
                    Log.w("Equinox", "Model incompatible: saved features=$weightCount, current=${FeatureVector.FEATURE_COUNT}. Ignoring saved model.")
                    return@withContext false
                }
                
                weights = FloatArray(weightCount) { lines[index++].toFloat() }

                bias = lines[index++].toFloat()

                featureMeans = FloatArray(FeatureVector.FEATURE_COUNT) { lines[index++].toFloat() }
                featureStds = FloatArray(FeatureVector.FEATURE_COUNT) { lines[index++].toFloat() }

                true
            } catch (e: Exception) {
                e.printStackTrace()
                false
            }
        }

    private fun generateNegativeSamples(positiveFeatures: List<FeatureVector>): List<FeatureVector> {
        val negativeFeatures = mutableListOf<FeatureVector>()
        val random = Random(42)

        // Generate negative samples with moderate variations
        repeat(positiveFeatures.size) { // Same number of negative samples
            val baseFeature = positiveFeatures.random(random)

            val noisyFeature = FeatureVector(
                // Moderate variations to create reasonable separation
                meanDwellTime = baseFeature.meanDwellTime * (0.6 + random.nextDouble() * 0.8),
                stdDwellTime = baseFeature.stdDwellTime * (0.7 + random.nextDouble() * 0.6),
                meanLatency = baseFeature.meanLatency * (0.5 + random.nextDouble() * 1.0),
                stdLatency = baseFeature.stdLatency * (0.6 + random.nextDouble() * 0.8),
                typingRhythm = baseFeature.typingRhythm * (0.7 + random.nextDouble() * 0.6),
                pressureVariability = baseFeature.pressureVariability * (0.6 + random.nextDouble() * 0.8)
            )

            negativeFeatures.add(noisyFeature)
        }

        // Remove completely random samples to avoid extreme distributions

        return negativeFeatures
    }

    private fun normalizeFeatures(features: List<FloatArray>) {
        val featureCount = features.first().size

        featureMeans = FloatArray(featureCount) { featureIndex ->
            features.map { it[featureIndex] }.average().toFloat()
        }

        featureStds = FloatArray(featureCount) { featureIndex ->
            val mean = featureMeans[featureIndex]
            val variance =
                features.map { (it[featureIndex] - mean) * (it[featureIndex] - mean) }.average()
            val std = kotlin.math.sqrt(variance).toFloat()
            // Use a more reasonable minimum std to avoid extreme normalization
            when {
                std < 1e-3f -> 1.0f  // If std is too small, use 1.0 (no normalization)
                else -> std
            }
        }
    }

    private fun normalizeVector(features: FloatArray): FloatArray {
        return FloatArray(features.size) { i ->
            if (featureStds[i] > 1e-3f) {
                // Clamp normalized values to prevent extreme values
                val normalized = (features[i] - featureMeans[i]) / featureStds[i]
                normalized.coerceIn(-10f, 10f)  // Prevent extreme normalized values
            } else {
                // If std is too small, just use the raw feature value scaled down
                features[i] * 0.01f
            }
        }
    }

    private fun trainLogisticRegression(features: List<FloatArray>, labels: FloatArray) {
        // Stochastic gradient descent with regularization
        repeat(epochs) { epoch ->
            val indices = (0 until features.size).shuffled()

            indices.forEach { sampleIndex ->
                val sample = features[sampleIndex]
                val prediction = sigmoid(bias + sample.zip(weights).sumOf { (feature, weight) ->
                    (feature * weight).toDouble()
                }.toFloat())

                val error = labels[sampleIndex] - prediction

                // Update weights with L2 regularization and gradient clipping
                for (i in weights.indices) {
                    val gradient = error * sample[i] - regularizationStrength * weights[i]
                    val clippedGradient = gradient.coerceIn(-1f, 1f)  // Clip gradients
                    weights[i] += learningRate * clippedGradient
                    weights[i] = weights[i].coerceIn(-10f, 10f)  // Clip weights
                }
                val biasGradient = error.coerceIn(-1f, 1f)
                bias += learningRate * biasGradient
                bias = bias.coerceIn(-10f, 10f)  // Clip bias
            }
        }
    }

    private fun sigmoid(x: Float): Float {
        return (1.0 / (1.0 + exp(-x.toDouble()))).toFloat()
    }

    companion object {
        const val MODEL_FILENAME = "keystroke_model.dat"
    }
}