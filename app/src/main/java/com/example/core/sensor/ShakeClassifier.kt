package com.example.core.sensor

/**
 * Decides what a burst of movement means. Pure logic: feed it g-force samples and times.
 *
 * - [Verdict.CLEAR]: three hard shakes in a row. Reported at once.
 * - [Verdict.LIKELY]: a good shake that fell short of three hard ones. Ask, and treat silence as "no".
 * - [Verdict.UNSURE]: could be a shake, a drop or a run. Ask, but silence sends nothing.
 *
 * The last two are reported once the movement has stopped, so the question never interrupts
 * someone who is still trying to reach three hard shakes.
 */
class ShakeClassifier {
  enum class Verdict { NONE, UNSURE, LIKELY, CLEAR }

  private var clearCount = 0
  private var lastClearHitAt = NEVER

  private var hits = 0
  private var hardHits = 0
  private var currentHitIsHard = false
  private var burstStartedAt = 0L
  private var lastHitAt = NEVER

  fun onSample(gForce: Float, nowMs: Long, threshold: Float): Verdict {
    val finished = if (lastHitAt != NEVER && nowMs - lastHitAt > BURST_GAP_MS) finishBurst() else Verdict.NONE

    val hard = gForce > threshold
    if (hard || gForce > softThreshold(threshold)) recordHit(hard, nowMs)

    if (hard && (lastClearHitAt == NEVER || nowMs - lastClearHitAt >= HIT_SPACING_MS)) {
      if (lastClearHitAt != NEVER && nowMs - lastClearHitAt > BURST_GAP_MS) clearCount = 0
      lastClearHitAt = nowMs
      if (++clearCount >= HARD_HITS_FOR_SOS) {
        reset()
        return Verdict.CLEAR
      }
    }
    return finished
  }

  fun reset() {
    clearCount = 0
    lastClearHitAt = NEVER
    clearBurst()
  }

  private fun recordHit(hard: Boolean, nowMs: Long) {
    if (lastHitAt != NEVER && nowMs - lastHitAt < HIT_SPACING_MS) {
      // Same swing: its peak often arrives a few samples after it first crosses the soft limit.
      if (hard && !currentHitIsHard) {
        currentHitIsHard = true
        hardHits++
      }
      return
    }
    if (hits == 0) burstStartedAt = nowMs
    hits++
    if (hard) hardHits++
    currentHitIsHard = hard
    lastHitAt = nowMs
  }

  private fun finishBurst(): Verdict {
    // Nobody signals for this long; steady movement is more likely running or a rough ride.
    val sustained = lastHitAt - burstStartedAt > SUSTAINED_MS
    val verdict = when {
      hits >= 3 && hardHits >= 1 -> if (sustained) Verdict.UNSURE else Verdict.LIKELY
      hardHits >= 2 || (hits >= 4 && !sustained) -> Verdict.UNSURE
      else -> Verdict.NONE
    }
    clearBurst()
    return verdict
  }

  private fun clearBurst() {
    hits = 0
    hardHits = 0
    currentHitIsHard = false
    lastHitAt = NEVER
  }

  companion object {
    const val HARD_HITS_FOR_SOS = 3
    const val HIT_SPACING_MS = 500L
    const val BURST_GAP_MS = 2_500L
    const val SUSTAINED_MS = 10_000L
    private const val NEVER = Long.MIN_VALUE

    /** Never below 1.8 g, which ordinary walking and handling can reach. */
    fun softThreshold(threshold: Float): Float = (threshold * 0.75f).coerceAtLeast(1.8f).coerceAtMost(threshold)
  }
}
