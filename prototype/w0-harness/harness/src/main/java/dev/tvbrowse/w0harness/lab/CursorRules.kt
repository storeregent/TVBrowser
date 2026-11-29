package dev.tvbrowse.w0harness.lab

import kotlin.math.ceil

object CursorRules {
    data class Point(val x: Float, val y: Float)
    fun step(repeat: Int, unit: Float = 16f): Float = unit * when {
        repeat >= 10 -> 4
        repeat >= 4 -> 2
        else -> 1
    }
    fun move(p: Point, key: Int, repeat: Int, width: Int, height: Int, unit: Float = 16f): Point {
        val step = step(repeat, unit)
        return Point((p.x + when (key) { 21 -> -step; 22 -> step; else -> 0f }).coerceIn(0f, (width - 1).coerceAtLeast(0).toFloat()),
            (p.y + when (key) { 19 -> -step; 20 -> step; else -> 0f }).coerceIn(0f, (height - 1).coerceAtLeast(0).toFloat()))
    }
    fun distribution(ms: List<Double>): Map<String, Any> {
        val values = ms.sorted()
        fun percentile(p: Double) = if (values.isEmpty()) 0.0 else values[(ceil(values.size * p).toInt() - 1).coerceAtLeast(0)]
        return mapOf("samples" to values.size, "p50Ms" to percentile(.50), "p95Ms" to percentile(.95),
            "maxMs" to (values.lastOrNull() ?: 0.0), "under16_7" to values.count { it < 16.7 },
            "from16_7to33_3" to values.count { it >= 16.7 && it <= 33.3 }, "over33_3" to values.count { it > 33.3 })
    }
}
