package com.upchiapas.fittrack.features.calculator.domain

import kotlin.math.pow

/** WHO 2006 weight-for-recumbent-length LMS; unavailable outside 45–110 cm. */
internal object WhoWeightForLength {
    private val boys by lazy { load(FormulaSex.MAN) }
    private val girls by lazy { load(FormulaSex.WOMAN) }

    private fun load(sex: FormulaSex): List<DoubleArray>? {
        val file = if (sex == FormulaSex.MAN) "boys" else "girls"
        return runCatching {
            val stream = checkNotNull(javaClass.classLoader?.getResourceAsStream("growth/who_${file}_official.csv"))
            stream.bufferedReader().useLines { lines ->
                val iterator = lines.iterator()
                val header = iterator.next().removePrefix("\uFEFF").split(',').map { it.trim().trim('"') }
                val indices = listOf("Length", "L", "M", "S").map { name -> header.indexOf(name).also { require(it >= 0) } }
                iterator.asSequence().filter { it.isNotBlank() }.map { row ->
                    val fields = row.split(',')
                    indices.map { fields[it].trim().trim('"').toDouble() }.toDoubleArray()
                }.toList()
            }.also { rows -> check(rows.size == 131 && rows.indices.all { rows[it][0] == 45.0 + it * 0.5 }) }
        }.getOrNull()
    }

    fun category(weight: Double, length: Double, sex: FormulaSex): BmiCategory? {
        if (length !in 45.0..110.0) return null
        val data = (if (sex == FormulaSex.MAN) boys else girls) ?: return null
        val position = (length - 45.0) * 2
        val index = position.toInt()
        val lower = data[index]
        val upper = data[minOf(index + 1, data.lastIndex)]
        val fraction = position - index
        fun value(i: Int) = lower[i] + (upper[i] - lower[i]) * fraction
        val l = value(1)
        val m = value(2)
        val s = value(3)
        val z = ((weight / m).pow(l) - 1.0) / (l * s)
        if (!z.isFinite()) return null
        return when {
            z < -2 -> BmiCategory.UNDERWEIGHT
            z > 2 -> BmiCategory.OVERWEIGHT
            else -> BmiCategory.NORMAL
        }
    }
}