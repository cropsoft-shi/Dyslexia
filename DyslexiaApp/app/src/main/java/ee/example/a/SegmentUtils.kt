package ee.example.a

// 工具函数 用于复用峰谷段提取 + 特征计算逻辑（和训练一致）
object SegmentUtils {

    fun findPeaksAndValleys(
        data: List<Float>,
        minProminence: Float = 2.0f,
        minDistance: Int = 50
    ): Pair<List<Int>, List<Int>> {
        val peaks = mutableListOf<Int>()
        val valleys = mutableListOf<Int>()

        for (i in minDistance until data.size - minDistance) {
            val window = data.subList(i - minDistance, i + minDistance + 1)

            val current = data[i]
            val isPeak = window.all { current >= it } && current - window.minOrNull()!! >= minProminence
            val isValley = window.all { current <= it } && window.maxOrNull()!! - current >= minProminence

            if (isPeak) peaks.add(i)
            if (isValley) valleys.add(i)
        }

        return Pair(peaks, valleys)
    }


    // 复制 Python 的 extract_segments() 提取波形
    fun extractSegments(data: List<Float>, peaks: List<Int>, valleys: List<Int>): List<Map<String, Any>> {
        val points = (peaks.map { it to "峰值" } + valleys.map { it to "谷值" }).sortedBy { it.first }
        val segments = mutableListOf<Map<String, Any>>()

        for (i in 0 until points.size - 1) {
            val (startIdx, startType) = points[i]
            val (endIdx, endType) = points[i + 1]
            if (startType != endType && endIdx > startIdx) {
                val segment = data.subList(startIdx, endIdx + 1)
                segments.add(
                    mapOf(
                        "segment" to segment,
                        "start_idx" to startIdx,
                        "end_idx" to endIdx,
                        "start_type" to startType,
                        "end_type" to endType,
                        "start_value" to data[startIdx],
                        "end_value" to data[endIdx],
                        "length" to (endIdx - startIdx + 1)
                    )
                )
            }
        }
        return segments
    }

    // 提取完整特征（参考 Python 的 calculate_segment_features）
    fun extractFeatures(segmentInfo: Map<String, Any>): Map<String, Any> {
        val segment = segmentInfo["segment"] as List<Float>
        val length = segmentInfo["length"] as Int
        val startValue = segmentInfo["start_value"] as Float
        val endValue = segmentInfo["end_value"] as Float
        val startType = segmentInfo["start_type"] as String
        val endType = segmentInfo["end_type"] as String

        val amplitudeChange = endValue - startValue
        val slope = if (length > 0) amplitudeChange / length else 0f
        val area = segment.sum() - (segment.minOrNull() ?: 0f) * segment.size

        val changes = segment.zipWithNext { a, b -> b - a }
        val avgChange = if (changes.isNotEmpty()) changes.average().toFloat() else 0f
        val stdChange = if (changes.isNotEmpty()) {
            val mean = avgChange
            kotlin.math.sqrt(changes.map { (it - mean) * (it - mean) }.average()).toFloat()
        } else 0f

        val residual = if (segment.size > 1) {
            val x = segment.indices.map { it.toFloat() }
            val coeff = linearFit(x, segment)
            val fitLine = x.map { coeff.first * it + coeff.second }
            segment.zip(fitLine).map { kotlin.math.abs(it.first - it.second) }.average().toFloat()
        } else 0f

        val isPeakToValley = (startType == "峰值" && endType == "谷值")
        val isValleyToPeak = (startType == "谷值" && endType == "峰值")
        val segmentType = if (isPeakToValley) "下降段" else "上升段"
        val acceleration = changes.zipWithNext { a, b -> b - a }
        val avgAcceleration = if (acceleration.isNotEmpty()) acceleration.average().toFloat() else 0f


        return mapOf(
            "amplitude_change" to amplitudeChange,
            "slope" to slope,
            "area" to area,
            "avg_change_rate" to avgChange,
            "std_change" to stdChange,
            "residuals" to residual,
            "avg_acceleration" to avgAcceleration,
            "is_peak_to_valley" to if (isPeakToValley) 1f else 0f,
            "is_valley_to_peak" to if (isValleyToPeak) 1f else 0f,
            "segment_type" to segmentType,
            "start_value" to startValue,
            "end_value" to endValue
        )
    }

    fun List<Float>.standardDeviation(): Float {
        if (this.isEmpty()) return 0f
        val mean = this.average().toFloat()
        return kotlin.math.sqrt(this.map { (it - mean) * (it - mean) }.average()).toFloat()
    }


    // 线性拟合函数 y = ax + b，返回 a 和 b
    private fun linearFit(x: List<Float>, y: List<Float>): Pair<Float, Float> {
        val avgX = x.average().toFloat()
        val avgY = y.average().toFloat()

        val num = x.zip(y).sumOf { (xi, yi) -> ((xi - avgX) * (yi - avgY)).toDouble() }
        val den = x.sumOf { ((it - avgX) * (it - avgX)).toDouble() }

        val slope = if (den != 0.0) num / den else 0.0
        val intercept = avgY.toDouble() - slope * avgX.toDouble()

        return slope.toFloat() to intercept.toFloat()
    }

    // 将 Map 特征转换为 FloatArray，按训练模型使用的顺序排列
    fun convertFeaturesToVector(features: Map<String, Any>): FloatArray {
        return floatArrayOf(
            features["amplitude_change"] as? Float ?: 0f,
            features["slope"] as? Float ?: 0f,
            features["area"] as? Float ?: 0f,
            features["avg_change_rate"] as? Float ?: 0f,
            features["std_change"] as? Float ?: 0f,
            features["residuals"] as? Float ?: 0f,
            features["avg_acceleration"] as? Float ?: 0f,
            features["is_peak_to_valley"] as? Float ?: 0f,
            features["is_valley_to_peak"] as? Float ?: 0f
        )
    }


}
