package com.abusaeed.rytmo.domain

import java.time.LocalDate
import java.time.Period
import kotlin.math.roundToInt

enum class HeightUnit { FEET, CM }
enum class WeightUnit { KG, LB }
enum class DistanceUnit { KM, MILES }
enum class EnergyUnit { KCAL, KJ }

/** Everything is stored in metric units and kilocalories; these only change what is shown. */
object Units {
    private const val CM_PER_INCH = 2.54
    private const val LB_PER_KG = 2.2046226218
    private const val METRES_PER_MILE = 1609.344
    private const val KJ_PER_KCAL = 4.184

    fun feetInches(cm: Double): Pair<Int, Int> {
        val inches = (cm / CM_PER_INCH).roundToInt()
        return inches / 12 to inches % 12
    }

    fun centimetres(feet: Int, inches: Int): Double = (feet * 12 + inches) * CM_PER_INCH

    fun weight(kg: Double, unit: WeightUnit): Double = if (unit == WeightUnit.KG) kg else kg * LB_PER_KG

    fun kilograms(value: Double, unit: WeightUnit): Double = if (unit == WeightUnit.KG) value else value / LB_PER_KG

    fun distance(metres: Double, unit: DistanceUnit): Double =
        metres / if (unit == DistanceUnit.KM) 1000.0 else METRES_PER_MILE

    fun energy(kcal: Double, unit: EnergyUnit): Double = if (unit == EnergyUnit.KCAL) kcal else kcal * KJ_PER_KCAL

    fun kilocalories(value: Double, unit: EnergyUnit): Double = if (unit == EnergyUnit.KCAL) value else value / KJ_PER_KCAL

    /** Full years on [today]. */
    fun age(born: LocalDate, today: LocalDate): Int = Period.between(born, today).years
}
