package vn.hoctiengtrung.srs

import vn.hoctiengtrung.data.user.CardEntity
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToLong

/**
 * Thuật toán lặp lại ngắt quãng FSRS-5 (Free Spaced Repetition Scheduler) — cùng thuật toán
 * Anki dùng từ bản 23.10. Tham số mặc định là bộ tối ưu chung của FSRS-5.
 *
 * Đánh giá: 1 = Quên, 2 = Khó, 3 = Được, 4 = Dễ.
 * Trạng thái: 0 = mới, 1 = đang học, 2 = ôn tập, 3 = học lại.
 */
class Fsrs(
    private val desiredRetention: Double = 0.9,
    private val maximumInterval: Int = 36500,
) {
    private val w = doubleArrayOf(
        0.40255, 1.18385, 3.173, 15.69105, 7.1949, 0.5345, 1.4604, 0.0046, 1.54575, 0.1192,
        1.01925, 1.9395, 0.11, 0.29605, 2.2698, 0.2315, 2.9898, 0.51655, 0.6621,
    )

    /** Các bước học (phút) cho thẻ mới và thẻ học lại. */
    private val learningSteps = longArrayOf(1, 10)
    private val relearningSteps = longArrayOf(10)

    data class Result(val card: CardEntity, val scheduledDays: Double)

    fun retrievability(elapsedDays: Double, stability: Double): Double =
        (1 + FACTOR * elapsedDays / stability).pow(DECAY)

    private fun initStability(r: Int) = max(w[r - 1], 0.1)

    private fun initDifficulty(r: Int) = (w[4] - exp(w[5] * (r - 1)) + 1).coerceIn(1.0, 10.0)

    private fun nextDifficulty(d: Double, r: Int): Double {
        val delta = -w[6] * (r - 3)
        val dPrime = d + delta * (10 - d) / 9
        return (w[7] * initDifficulty(4) + (1 - w[7]) * dPrime).coerceIn(1.0, 10.0)
    }

    private fun recallStability(d: Double, s: Double, r: Double, rating: Int): Double {
        val hard = if (rating == 2) w[15] else 1.0
        val easy = if (rating == 4) w[16] else 1.0
        return s * (1 + exp(w[8]) * (11 - d) * s.pow(-w[9]) * (exp((1 - r) * w[10]) - 1) * hard * easy)
    }

    private fun forgetStability(d: Double, s: Double, r: Double): Double =
        min(w[11] * d.pow(-w[12]) * ((s + 1).pow(w[13]) - 1) * exp((1 - r) * w[14]), s)

    private fun shortTermStability(s: Double, rating: Int): Double =
        s * exp(w[17] * (rating - 3 + w[18]))

    fun intervalDays(stability: Double): Int {
        val i = stability / FACTOR * (desiredRetention.pow(1 / DECAY) - 1)
        return i.roundToLong().toInt().coerceIn(1, maximumInterval)
    }

    /** Tính trạng thái mới của thẻ sau khi người học chọn [rating] tại thời điểm [now]. */
    fun review(card: CardEntity, rating: Int, now: Long): Result {
        val elapsedDays = if (card.lastReview > 0) (now - card.lastReview) / DAY_MS.toDouble() else 0.0
        var s = card.stability
        var d = card.difficulty
        var state = card.state
        var step = card.step
        var lapses = card.lapses
        val due: Long

        when (state) {
            STATE_NEW -> {
                s = initStability(rating)
                d = initDifficulty(rating)
                state = STATE_LEARNING
                step = 0
            }
            else -> {
                val r = if (s > 0) retrievability(elapsedDays, s) else 1.0
                d = nextDifficulty(d, rating)
                s = when {
                    elapsedDays < 1 -> shortTermStability(s, rating)
                    rating == 1 -> forgetStability(d, s, r)
                    else -> recallStability(d, s, r, rating)
                }
            }
        }
        s = s.coerceAtLeast(0.01)

        fun graduate(): Long {
            state = STATE_REVIEW
            step = 0
            return now + intervalDays(s) * DAY_MS
        }

        when (state) {
            STATE_LEARNING, STATE_RELEARNING -> {
                val steps = if (state == STATE_LEARNING) learningSteps else relearningSteps
                due = when (rating) {
                    1 -> { step = 0; now + steps[0] * MIN_MS }
                    2 -> {
                        val cur = steps[step.coerceIn(0, steps.size - 1)]
                        val next = steps.getOrNull(step + 1) ?: (cur * 3 / 2)
                        now + ((cur + next) / 2) * MIN_MS
                    }
                    3 -> if (step + 1 < steps.size) { step += 1; now + steps[step] * MIN_MS } else graduate()
                    else -> graduate()
                }
            }
            else -> { // STATE_REVIEW
                due = if (rating == 1) {
                    lapses += 1
                    state = STATE_RELEARNING
                    step = 0
                    now + relearningSteps[0] * MIN_MS
                } else {
                    now + intervalDays(s) * DAY_MS
                }
            }
        }

        val updated = card.copy(
            due = due, stability = s, difficulty = d, reps = card.reps + 1, lapses = lapses,
            state = state, step = step, lastReview = now,
        )
        return Result(updated, (due - now) / DAY_MS.toDouble())
    }

    /** Xem trước khoảng thời gian cho cả 4 nút, để hiển thị trên nút bấm. */
    fun preview(card: CardEntity, now: Long): List<Long> =
        (1..4).map { review(card, it, now).card.due - now }

    companion object {
        const val DECAY = -0.5
        const val FACTOR = 19.0 / 81.0
        const val MIN_MS = 60_000L
        const val DAY_MS = 86_400_000L
        const val STATE_NEW = 0
        const val STATE_LEARNING = 1
        const val STATE_REVIEW = 2
        const val STATE_RELEARNING = 3

        /** "1 phút", "10 phút", "3 ngày", "2 tháng", "1,5 năm". */
        fun formatInterval(ms: Long): String {
            val minutes = ms / MIN_MS
            val days = ms / DAY_MS.toDouble()
            return when {
                minutes < 60 -> "${max(1, minutes)} phút"
                days < 1 -> "${minutes / 60} giờ"
                days < 30 -> "${days.roundToLong()} ngày"
                days < 365 -> "${(days / 30).roundToLong()} tháng"
                else -> String.format("%.1f năm", days / 365).replace('.', ',')
            }
        }
    }
}
