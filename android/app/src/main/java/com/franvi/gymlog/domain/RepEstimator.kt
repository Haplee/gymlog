package com.franvi.gymlog.domain

/**
 * Repeticiones aproximadas que caben con un peso dado, a partir de un 1RM de
 * referencia (Epley invertido: 1RM = peso × (1 + reps / 30)).
 *
 * Espejo de src/features/workout/lib/repEstimator.ts (web): es una orientación
 * antes de la serie, no una predicción. Sin una referencia fiable, o fuera del
 * rango submáximo donde Epley dice algo, se dice claramente en vez de inventar
 * un número.
 */
object RepEstimator {
    /** Máximo de reps donde la extrapolación de Epley sigue siendo fiable (igual que web). */
    const val MAX_FIABLE_REPS = 12

    sealed interface Estimate {
        data class Ok(val reps: Int) : Estimate
        data object InsufficientData : Estimate
        data object OutOfRange : Estimate
    }

    fun estimate(weightKg: Double, reference1RmKg: Double?): Estimate {
        if (
            !weightKg.isFinite() || weightKg <= 0.0 ||
            reference1RmKg == null || !reference1RmKg.isFinite() || reference1RmKg <= 0.0
        ) {
            return Estimate.InsufficientData
        }
        val reps = Math.round(30.0 * (reference1RmKg / weightKg - 1.0)).toInt()
        return if (reps < 1 || reps > MAX_FIABLE_REPS) Estimate.OutOfRange else Estimate.Ok(reps)
    }

    /**
     * 1RM de referencia a partir de series de trabajo ya registradas (máximo de
     * Epley por serie). Null si no hay ninguna serie con peso y reps útiles:
     * entonces no se estima nada en vez de inventar.
     */
    fun referenceOneRmKg(workingSets: List<Pair<Double, Int>>): Double? =
        workingSets
            .filter { it.first.isFinite() && it.first > 0.0 && it.second > 0 }
            .maxOfOrNull { OneRmCalculator.epley(it.first, it.second) }
            ?.takeIf { it.isFinite() && it > 0.0 }
}