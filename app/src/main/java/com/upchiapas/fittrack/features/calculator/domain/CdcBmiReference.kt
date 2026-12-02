package com.upchiapas.fittrack.features.calculator.domain

import kotlin.math.pow

/** CDC 2000 BMI-for-age thresholds; each row represents a completed month. */
internal object CdcBmiReference {
    internal data class Thresholds(val p5: Double, val p85: Double, val p95: Double)

    private val table: Map<Pair<FormulaSex, Int>, Thresholds>? by lazy {
        runCatching {
            val stream = checkNotNull(javaClass.classLoader?.getResourceAsStream("growth/CDCref_d.csv"))
            val nodes = mutableMapOf<Pair<FormulaSex, Double>, List<Double>>()
            stream.bufferedReader().useLines { lines ->
                val iterator = lines.iterator()
                val header = iterator.next().removePrefix("\uFEFF").split(',').map { it.trim().trim('"') }
                fun field(row: List<String>, name: String) = row[header.indexOf(name).also { require(it >= 0) }].trim().trim('"')
                iterator.forEach { line ->
                    val row = line.split(',')
                    if (field(row, "denom") != "age") return@forEach
                    val sex = when (field(row, "SEX")) {
                        "1" -> FormulaSex.MAN
                        "2" -> FormulaSex.WOMAN
                        else -> return@forEach
                    }
                    for (suffix in listOf("1", "2")) {
                        val age = field(row, "_AGEMOS$suffix").toDoubleOrNull() ?: continue
                        val values = listOf("_LBMI$suffix", "_MBMI$suffix", "_SBMI$suffix")
                            .map { field(row, it).toDoubleOrNull() ?: return@map Double.NaN }
                        if (values.any { !it.isFinite() } || values[1] <= 0 || values[2] <= 0) continue
                        val key = sex to age
                        val old = nodes.putIfAbsent(key, values)
                        require(old == null || old == values)
                    }
                }
            }
            val z = listOf(-1.6448536269514729, 1.0364333894937898, 1.6448536269514722)
            buildMap {
                for (sex in FormulaSex.entries) for (month in 24..239) {
                    val (l, m, s) = checkNotNull(nodes[sex to (month + 0.5)])
                    val values = z.map { q -> if (l == 0.0) m * kotlin.math.exp(s * q) else m * (1 + l * s * q).pow(1 / l) }
                    require(values[0] > 0 && values[0] < values[1] && values[1] < values[2])
                    put(sex to month, Thresholds(values[0], values[1], values[2]))
                }
            }.also { require(it.size == 432) }
        }.getOrNull()
    }

    internal fun thresholds(sex: FormulaSex, month: Int): Thresholds? = table?.get(sex to month)

    fun category(bmi: Double, sex: FormulaSex, month: Int): BmiCategory? {
        val limits = thresholds(sex, month) ?: return null
        if (!bmi.isFinite() || bmi <= 0) return null
        return when {
            bmi < limits.p5 -> BmiCategory.UNDERWEIGHT
            bmi < limits.p85 -> BmiCategory.NORMAL
            bmi < limits.p95 -> BmiCategory.OVERWEIGHT
            else -> BmiCategory.OBESITY
        }
    }
}