package com.upchiapas.fittrack.features.calculator.domain

import javax.inject.Inject

enum class FormulaSex { MAN, WOMAN }
enum class ActivityLevel(val factor: Double) {
    SEDENTARY(1.2), LIGHT(1.375), MODERATE(1.55), INTENSE(1.725)
}
enum class BmiCategory { UNDERWEIGHT, NORMAL, OVERWEIGHT, OBESITY }

data class CalculatorInput(
    val weight: String = "",
    val height: String = "",
    val age: String = "",
    val sex: FormulaSex = FormulaSex.MAN,
    val activity: ActivityLevel = ActivityLevel.MODERATE,
    val months: String = ""
)

data class CalculatorResult(
    val bmi: Double?,
    val category: BmiCategory?,
    val basal: Double?,
    val maintenance: Double?,
    val age: Int
)

data class CalculatorEvaluation(
    val weightError: Boolean,
    val heightError: Boolean,
    val ageError: Boolean,
    val result: CalculatorResult?,
    val monthsError: Boolean = false
)

class EvaluateCalculator @Inject constructor() {
    operator fun invoke(input: CalculatorInput): CalculatorEvaluation {
        fun decimal(value: String): Double? {
            if (!value.matches(Regex("[0-9]+([.,][0-9]+)?"))) return null
            return value.replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() && it > 0 }
        }
        val weight = decimal(input.weight)
        val height = decimal(input.height)
        val age = input.age.takeIf { it.matches(Regex("[0-9]+")) }?.toIntOrNull()
        val months = if (age != null && age < 20)
            input.months.takeIf { it.matches(Regex("[0-9]+")) }?.toIntOrNull()?.takeIf { it in 0..11 }
        else 0
        if (weight == null || height == null || age == null || months == null) {
            return CalculatorEvaluation(weight == null, height == null, age == null, null, age != null && age < 20 && months == null)
        }
        val metres = height / 100.0
        val bmi = if (age < 2) null else (weight / metres / metres).takeIf { it.isFinite() && it > 0 }
        val category = if (age < 2) WhoWeightForLength.category(weight, height, input.sex)
        else if (bmi == null) null
        else if (age < 20) CdcBmiReference.category(bmi, input.sex, age * 12 + months)
        else when {
            bmi < 18.5 -> BmiCategory.UNDERWEIGHT
            bmi < 25 -> BmiCategory.NORMAL
            bmi < 30 -> BmiCategory.OVERWEIGHT
            else -> BmiCategory.OBESITY
        }
        // Mifflin-St Jeor covers the requested adult range; the FAO/WHO/UNU
        // weight-based equation is used for older adults (table 5, age > 60).
        val basal = when {
            age < 19 -> PediatricEnergy.basal(age, weight, input.sex)
            age <= 78 -> 10 * weight + 6.25 * height - 5.0 * (age + months / 12.0) +
                if (input.sex == FormulaSex.MAN) 5 else -161
            input.sex == FormulaSex.MAN -> 13.5 * weight + 487
            else -> 10.5 * weight + 596
        }.takeIf { it.isFinite() && it > 0 }
        val maintenance = if (age < 19) PediatricEnergy.eer(age, months, weight, height, input.sex, input.activity)
            .takeIf { it.isFinite() && it > 0 }
        else basal?.let { (it * input.activity.factor).takeIf { value -> value.isFinite() && value > 0 } }
        return CalculatorEvaluation(false, false, false, CalculatorResult(bmi, category, basal, maintenance, age))
    }
}