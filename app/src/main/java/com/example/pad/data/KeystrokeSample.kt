package com.example.pad.data

data class KeystrokeSample(
    val key: String,
    val pressTime: Long,
    val releaseTime: Long,
    val x: Float,
    val y: Float,
    val dwellTime: Long = releaseTime - pressTime
)

data class KeystrokeSequence(
    val samples: List<KeystrokeSample>,
    val sequenceNumber: String,
    val timestamp: Long = System.currentTimeMillis()
) {
    fun getLatencies(): List<Long> {
        if (samples.size < 2) return emptyList()

        return samples.zipWithNext { current, next ->
            next.pressTime - current.releaseTime
        }
    }

    fun getDwellTimes(): List<Long> = samples.map { it.dwellTime }
}

data class FeatureVector(
    val meanDwellTime: Double,
    val stdDwellTime: Double,
    val meanLatency: Double,
    val stdLatency: Double,
    val typingRhythm: Double,
    val pressureVariability: Double
) {
    fun toFloatArray(): FloatArray = floatArrayOf(
        meanDwellTime.toFloat(),
        stdDwellTime.toFloat(),
        meanLatency.toFloat(),
        stdLatency.toFloat(),
        typingRhythm.toFloat(),
        pressureVariability.toFloat()
    )

    companion object {
        const val FEATURE_COUNT = 6

        fun fromKeystrokeSequence(sequence: KeystrokeSequence): FeatureVector {
            val dwellTimes = sequence.getDwellTimes().map { it.toDouble() }
            val latencies = sequence.getLatencies().map { it.toDouble() }

            val meanDwell = if (dwellTimes.isNotEmpty()) dwellTimes.average() else 0.0
            val stdDwell = if (dwellTimes.size > 1) {
                kotlin.math.sqrt(dwellTimes.map { (it - meanDwell) * (it - meanDwell) }.average())
            } else 0.0

            val meanLatency = if (latencies.isNotEmpty()) latencies.average() else 0.0
            val stdLatency = if (latencies.size > 1) {
                kotlin.math.sqrt(latencies.map { (it - meanLatency) * (it - meanLatency) }
                    .average())
            } else 0.0

            val typingRhythm = if (meanDwell > 0) meanLatency / meanDwell else 0.0


            val xCoords = sequence.samples.map { it.x.toDouble() }
            val yCoords = sequence.samples.map { it.y.toDouble() }
            val xVariance = if (xCoords.size > 1) {
                val meanX = xCoords.average()
                xCoords.map { (it - meanX) * (it - meanX) }.average()
            } else 0.0
            val yVariance = if (yCoords.size > 1) {
                val meanY = yCoords.average()
                yCoords.map { (it - meanY) * (it - meanY) }.average()
            } else 0.0
            val pressureVariability = kotlin.math.sqrt(xVariance + yVariance)

            return FeatureVector(
                meanDwellTime = meanDwell,
                stdDwellTime = stdDwell,
                meanLatency = meanLatency,
                stdLatency = stdLatency,
                typingRhythm = typingRhythm,
                pressureVariability = pressureVariability
            )
        }
    }
}

data class PredictionResult(
    val isOwner: Boolean,
    val confidence: Float,
) {
    val confidencePercentage: Int = (confidence * 100).toInt()
}