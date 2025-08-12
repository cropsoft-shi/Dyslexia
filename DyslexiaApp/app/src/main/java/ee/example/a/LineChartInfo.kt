package ee.example.a

internal enum class TextAlign {
    LEFT, CENTER, RIGHT
}

data class AxisInfo(val value: Float, val showText: String = value.toString())

