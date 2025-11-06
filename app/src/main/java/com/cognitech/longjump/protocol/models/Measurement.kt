package com.cognitech.longjump.protocol.models

/**
 * LJ/Protocol: Measurement data model
 */
data class Measurement(
    val distance: Float,
    val unit: String,
    val battery: Int,
    val timestamp: Long = System.currentTimeMillis()
)
