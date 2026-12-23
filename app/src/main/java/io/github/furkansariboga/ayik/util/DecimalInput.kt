/*
    AYIK - Abstinence Clock
    Copyright (C) 2026  Furkan Sarıboğa
    Licensed under GPL v3 — see LICENSE file.
*/
package io.github.furkansariboga.ayik.util

/** Reads numbers typed with any keyboard: comma or point, Latin or native digits. */
object DecimalInput {

    private val DECIMAL = Regex("[0-9]*\\.?[0-9]*")
    private val INTEGER = Regex("[0-9]*")

    private fun normalize(text: String): String = buildString {
        text.forEach { c ->
            append(
                when {
                    c.isDigit() -> Character.getNumericValue(c)
                    c == ',' || c == '\u066B' -> '.' // U+066B: Arabic decimal separator
                    else -> c
                }
            )
        }
    }

    fun isValidDecimal(text: String): Boolean = DECIMAL.matches(normalize(text))

    fun isValidInteger(text: String): Boolean = INTEGER.matches(normalize(text))

    fun parseDecimal(text: String): Double? = normalize(text).toDoubleOrNull()

    fun parseInteger(text: String): Int? = normalize(text).toIntOrNull()
}
