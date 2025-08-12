package ee.example.a

object RealtimeDataHolder {
    private const val MAX_SIZE = 30000
    private val buffer = mutableListOf<Float>()
    var isCollecting = false

    fun add(value: Float) {
        if (isCollecting) {
            buffer.add(value)
            if (buffer.size > MAX_SIZE) {
                buffer.removeAt(0)
            }
        }
    }

    fun clear() {
        buffer.clear()
    }

    fun snapshot(): List<Float> {
        return buffer.toList()
    }

    fun getData(): List<Float> {
        return synchronized(this) {
            buffer.toList()
        }
    }

    /**
     * 使用 SegmentUtils 提取与模型训练一致的特征向量（每段一个）
     */
    fun extractFeatures(): List<FloatArray> {
        val raw = snapshot().filter { it.isFinite() }
        if (raw.size < 100) return emptyList() // 数据太短不提取

        val (peaks, valleys) = SegmentUtils.findPeaksAndValleys(raw)
        val segments = SegmentUtils.extractSegments(raw, peaks, valleys)

        return segments.map { segmentInfo ->
            val features = SegmentUtils.extractFeatures(segmentInfo)
            SegmentUtils.convertFeaturesToVector(features)
        }
    }

    /**
     * 可选：原有的统计特征保留为备用方法
     */
    fun extractStatisticalFeatures(): List<Float> {
        val raw = snapshot()
        val data = raw.filter { it.isFinite() }
        if (data.size < 5) return emptyList()

        val mean = data.average().toFloat()
        val max = data.maxOrNull() ?: 0f
        val min = data.minOrNull() ?: 0f
        val std = kotlin.math.sqrt(data.map { (it - mean) * (it - mean) }.average()).toFloat()

        val diff = data.zipWithNext { a, b -> b - a }
        val zeroCrossings = diff.zipWithNext().count { (a, b) -> a * b < 0 }

        return listOf(
            mean, max, min, std,
            diff.count { it > 0 }.toFloat(),
            diff.count { it < 0 }.toFloat(),
            zeroCrossings.toFloat(),
            data.first(), data.last(),
            (max - min),
            diff.maxOrNull() ?: 0f,
            diff.minOrNull() ?: 0f
        )
    }
}
