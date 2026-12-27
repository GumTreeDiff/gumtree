package sample

import kotlin.math.max

/**
 * A shape, see [area].
 * @param name its name
 */
sealed class Shape(val name: String) {
    abstract fun area(): Double

    data class Square(val side: Double) : Shape("square") {
        override fun area() = side * side
    }

    object Empty : Shape("empty") {
        override fun area(): Double = 0.0
    }
}

@Suppress("unused")
inline fun <reified T : Any> List<T>.largest(by: (T) -> Double): T? {
    var best: T? = null
    for (item in this) {
        best = when {
            best == null -> item
            by(item) > by(best) -> item
            else -> best
        }
    }
    return best ?: run { println("none of ${size} in $this"); null }
}
