package com.rotagozu.app.domain.detection

import kotlin.math.sqrt

/** Son [durationMillis] süresindeki değerleri tutar; ortalama ve standart sapmalarını verir. */
class SlidingWindow(private val durationMillis: Long) {

    private class Entry(val timeMillis: Long, val value: Float)

    private val entries = ArrayDeque<Entry>()

    /** Pencerenin büyük bölümü dolmadan istatistikler güvenilir değildir. */
    val isReady: Boolean
        get() = entries.size >= MIN_SAMPLES &&
            entries.last().timeMillis - entries.first().timeMillis >= durationMillis * READY_RATIO

    fun add(timeMillis: Long, value: Float) {
        entries.addLast(Entry(timeMillis, value))
        while (timeMillis - entries.first().timeMillis > durationMillis) entries.removeFirst()
    }

    fun mean(): Float =
        if (entries.isEmpty()) 0f else (entries.sumOf { it.value.toDouble() } / entries.size).toFloat()

    fun standardDeviation(): Float {
        if (entries.isEmpty()) return 0f
        val mean = mean()
        val variance = entries.sumOf { ((it.value - mean) * (it.value - mean)).toDouble() } / entries.size
        return sqrt(variance).toFloat()
    }

    private companion object {
        const val MIN_SAMPLES = 10
        const val READY_RATIO = 0.8
    }
}
