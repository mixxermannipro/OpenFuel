package com.example.data.model

import com.squareup.moshi.JsonClass

/**
 * Holds all 20 tracked micronutrients. Unknown values are strictly null (never fabricated).
 */
@JsonClass(generateAdapter = true)
data class MicroNutrients(
    val vitAUg: Double? = null,
    val vitCMg: Double? = null,
    val vitDUg: Double? = null,
    val vitEMg: Double? = null,
    val vitKUg: Double? = null,
    val vitB1Mg: Double? = null,
    val vitB2Mg: Double? = null,
    val vitB3Mg: Double? = null,
    val vitB6Mg: Double? = null,
    val vitB12Ug: Double? = null,
    val folatUg: Double? = null,
    val calciumMg: Double? = null,
    val eisenMg: Double? = null,
    val magnesiumMg: Double? = null,
    val kaliumMg: Double? = null,
    val natriumMg: Double? = null,
    val zinkMg: Double? = null,
    val phosphorMg: Double? = null,
    val jodUg: Double? = null,
    val selenUg: Double? = null
) {
    fun scaled(factor: Double): MicroNutrients = MicroNutrients(
        vitAUg = vitAUg?.times(factor),
        vitCMg = vitCMg?.times(factor),
        vitDUg = vitDUg?.times(factor),
        vitEMg = vitEMg?.times(factor),
        vitKUg = vitKUg?.times(factor),
        vitB1Mg = vitB1Mg?.times(factor),
        vitB2Mg = vitB2Mg?.times(factor),
        vitB3Mg = vitB3Mg?.times(factor),
        vitB6Mg = vitB6Mg?.times(factor),
        vitB12Ug = vitB12Ug?.times(factor),
        folatUg = folatUg?.times(factor),
        calciumMg = calciumMg?.times(factor),
        eisenMg = eisenMg?.times(factor),
        magnesiumMg = magnesiumMg?.times(factor),
        kaliumMg = kaliumMg?.times(factor),
        natriumMg = natriumMg?.times(factor),
        zinkMg = zinkMg?.times(factor),
        phosphorMg = phosphorMg?.times(factor),
        jodUg = jodUg?.times(factor),
        selenUg = selenUg?.times(factor)
    )

    operator fun plus(other: MicroNutrients): MicroNutrients = MicroNutrients(
        vitAUg = addNullable(vitAUg, other.vitAUg),
        vitCMg = addNullable(vitCMg, other.vitCMg),
        vitDUg = addNullable(vitDUg, other.vitDUg),
        vitEMg = addNullable(vitEMg, other.vitEMg),
        vitKUg = addNullable(vitKUg, other.vitKUg),
        vitB1Mg = addNullable(vitB1Mg, other.vitB1Mg),
        vitB2Mg = addNullable(vitB2Mg, other.vitB2Mg),
        vitB3Mg = addNullable(vitB3Mg, other.vitB3Mg),
        vitB6Mg = addNullable(vitB6Mg, other.vitB6Mg),
        vitB12Ug = addNullable(vitB12Ug, other.vitB12Ug),
        folatUg = addNullable(folatUg, other.folatUg),
        calciumMg = addNullable(calciumMg, other.calciumMg),
        eisenMg = addNullable(eisenMg, other.eisenMg),
        magnesiumMg = addNullable(magnesiumMg, other.magnesiumMg),
        kaliumMg = addNullable(kaliumMg, other.kaliumMg),
        natriumMg = addNullable(natriumMg, other.natriumMg),
        zinkMg = addNullable(zinkMg, other.zinkMg),
        phosphorMg = addNullable(phosphorMg, other.phosphorMg),
        jodUg = addNullable(jodUg, other.jodUg),
        selenUg = addNullable(selenUg, other.selenUg)
    )

    fun toDisplayRows(): List<MicroDisplayRow> = listOf(
        MicroDisplayRow("Vitamin A", "µg", vitAUg, 850.0),
        MicroDisplayRow("Vitamin C", "mg", vitCMg, 100.0),
        MicroDisplayRow("Vitamin D", "µg", vitDUg, 20.0),
        MicroDisplayRow("Vitamin E", "mg", vitEMg, 14.0),
        MicroDisplayRow("Vitamin K", "µg", vitKUg, 70.0),
        MicroDisplayRow("Vitamin B1", "mg", vitB1Mg, 1.2),
        MicroDisplayRow("Vitamin B2", "mg", vitB2Mg, 1.3),
        MicroDisplayRow("Vitamin B3", "mg", vitB3Mg, 15.0),
        MicroDisplayRow("Vitamin B6", "mg", vitB6Mg, 1.6),
        MicroDisplayRow("Vitamin B12", "µg", vitB12Ug, 4.0),
        MicroDisplayRow("Folat", "µg", folatUg, 300.0),
        MicroDisplayRow("Calcium", "mg", calciumMg, 1000.0),
        MicroDisplayRow("Eisen", "mg", eisenMg, 12.0),
        MicroDisplayRow("Magnesium", "mg", magnesiumMg, 350.0),
        MicroDisplayRow("Kalium", "mg", kaliumMg, 4000.0),
        MicroDisplayRow("Natrium", "mg", natriumMg, 1500.0),
        MicroDisplayRow("Zink", "mg", zinkMg, 11.0),
        MicroDisplayRow("Phosphor", "mg", phosphorMg, 700.0),
        MicroDisplayRow("Jod", "µg", jodUg, 200.0),
        MicroDisplayRow("Selen", "µg", selenUg, 70.0)
    )

    fun nonNullCount(): Int = toDisplayRows().count { it.value != null && it.value > 0.0 }

    companion object {
        val EMPTY = MicroNutrients()

        private fun addNullable(a: Double?, b: Double?): Double? = when {
            a == null && b == null -> null
            a == null -> b
            b == null -> a
            else -> a + b
        }
    }
}

data class MicroDisplayRow(
    val label: String,
    val unit: String,
    val value: Double?,
    val dailyRef: Double
) {
    val percent: Int?
        get() = value?.let { ((it / dailyRef) * 100.0).toInt().coerceAtLeast(0) }
}
