package com.upchiapas.fittrack.features.calculator.domain

/**
 * FAO/WHO/UNU table 5 BMR and Health Canada DRI 2023 EER.
 * Age is completed years plus completed months / 12; height is in cm.
 */
internal object PediatricEnergy {
    fun basal(years: Int, weight: Double, sex: FormulaSex): Double {
        val male = sex == FormulaSex.MAN
        return when {
            years < 3 -> if (male) 60.9 * weight - 54 else 61.0 * weight - 51
            years < 10 -> if (male) 22.7 * weight + 495 else 22.5 * weight + 499
            years < 18 -> if (male) 17.5 * weight + 651 else 12.2 * weight + 746
            else -> if (male) 15.3 * weight + 679 else 14.7 * weight + 496
        }
    }

    fun eer(years: Int, months: Int, weight: Double, height: Double, sex: FormulaSex, activity: ActivityLevel): Double {
        val age = years + months / 12.0
        val male = sex == FormulaSex.MAN
        if (years < 3) {
            val totalMonths = years * 12 + months
            val growth = if (male) when {
                totalMonths < 3 -> 200.0
                totalMonths < 6 -> 50.0
                else -> 20.0
            } else when {
                totalMonths < 3 -> 180.0
                totalMonths < 6 -> 60.0
                totalMonths < 12 -> 20.0
                else -> 15.0
            }
            return if (male) -716.45 - age + 17.82 * height + 15.06 * weight + growth
            else -69.15 + 80.0 * age + 2.65 * height + 54.15 * weight + growth
        }
        val coefficients = if (male) when (activity) {
            ActivityLevel.SEDENTARY -> doubleArrayOf(-447.51, 13.01, 13.15)
            ActivityLevel.LIGHT -> doubleArrayOf(19.12, 8.62, 20.28)
            ActivityLevel.MODERATE -> doubleArrayOf(-388.19, 12.66, 20.46)
            ActivityLevel.INTENSE -> doubleArrayOf(-671.75, 15.38, 23.25)
        } else when (activity) {
            ActivityLevel.SEDENTARY -> doubleArrayOf(55.59, 8.43, 17.07)
            ActivityLevel.LIGHT -> doubleArrayOf(-297.54, 12.77, 14.73)
            ActivityLevel.MODERATE -> doubleArrayOf(-189.55, 11.74, 18.34)
            ActivityLevel.INTENSE -> doubleArrayOf(-709.59, 18.22, 14.25)
        }
        val growth = when {
            years < 4 -> if (male) 20 else 15
            years < 9 -> 15
            years < 14 -> if (male) 25 else 30
            else -> 20
        }
        return coefficients[0] + (if (male) 3.68 else -22.25) * age +
            coefficients[1] * height + coefficients[2] * weight + growth
    }
}