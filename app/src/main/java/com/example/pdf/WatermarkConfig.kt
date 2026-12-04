package com.example.pdf

enum class WatermarkStyle {
    DIAGONAL,
    TILED,
    STAMP,
}

data class WatermarkConfig(
    val enabled: Boolean = true,
    val text: String = "SAYAN Press",
    val includeLogo: Boolean = true,
    val style: WatermarkStyle = WatermarkStyle.DIAGONAL,
    val opacity: Float = 0.16f,
)
