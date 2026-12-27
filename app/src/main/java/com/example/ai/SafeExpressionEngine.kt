package com.example.ai

import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.util.Locale
import java.util.UUID
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.round
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/**
 * Safe pure-Kotlin mathematical, statistical, unit-conversion, hashing, encoding, and JSON utility engine.
 * Gives CoreX OpenJarvis-like deterministic calculation accuracy without dynamic code loading (Play Policy safe).
 */
object SafeExpressionEngine {

    fun evaluateMath(rawExpression: String): Result<Double> = runCatching {
        val expr = rawExpression
            .replace("×", "*")
            .replace("÷", "/")
            .replace("−", "-")
            .replace("π", PI.toString())
            .trim()
        require(expr.isNotBlank()) { "Ifoda bo'sh bo'lmasligi kerak." }
        Parser(expr).parse()
    }

    fun convertUnit(value: Double, fromRaw: String, toRaw: String): Result<Pair<Double, String>> = runCatching {
        val from = fromRaw.trim().lowercase(Locale.US)
        val to = toRaw.trim().lowercase(Locale.US)

        // Temperature special handling
        val tempUnits = setOf("c", "f", "k", "celsius", "fahrenheit", "kelvin")
        if (from in tempUnits && to in tempUnits) {
            val c = when (from) {
                "c", "celsius" -> value
                "f", "fahrenheit" -> (value - 32.0) * 5.0 / 9.0
                else -> value - 273.15
            }
            val out = when (to) {
                "c", "celsius" -> c
                "f", "fahrenheit" -> c * 9.0 / 5.0 + 32.0
                else -> c + 273.15
            }
            return@runCatching out to "$value $fromRaw = ${formatDouble(out)} $toRaw"
        }

        val length = mapOf(
            "mm" to 0.001, "cm" to 0.01, "m" to 1.0, "km" to 1000.0,
            "in" to 0.0254, "ft" to 0.3048, "yd" to 0.9144, "mi" to 1609.344
        )
        val mass = mapOf(
            "mg" to 0.000001, "g" to 0.001, "kg" to 1.0, "t" to 1000.0, "ton" to 1000.0,
            "oz" to 0.0283495, "lb" to 0.45359237
        )
        val data = mapOf(
            "b" to 1.0, "kb" to 1024.0, "mb" to 1024.0.pow(2),
            "gb" to 1024.0.pow(3), "tb" to 1024.0.pow(4)
        )
        val time = mapOf(
            "ms" to 0.001, "s" to 1.0, "sec" to 1.0, "min" to 60.0,
            "h" to 3600.0, "hr" to 3600.0, "d" to 86400.0, "day" to 86400.0
        )
        val speed = mapOf(
            "m/s" to 1.0, "km/h" to (1.0 / 3.6), "mph" to 0.44704, "knot" to 0.514444
        )
        val area = mapOf(
            "m2" to 1.0, "sqm" to 1.0, "km2" to 1_000_000.0,
            "ha" to 10_000.0, "acre" to 4046.8564, "ft2" to 0.092903
        )

        val table = listOf(length, mass, data, time, speed, area).firstOrNull {
            from in it && to in it
        } ?: error("Birliklar mos kelmadi yoki qo'llab-quvvatlanmaydi: $fromRaw -> $toRaw")

        val baseValue = value * table.getValue(from)
        val converted = baseValue / table.getValue(to)
        converted to "$value $fromRaw = ${formatDouble(converted)} $toRaw"
    }

    fun runUtility(operation: String, input: String): Result<String> = runCatching {
        when (operation.trim().lowercase(Locale.US)) {
            "sha256" -> {
                val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
                bytes.joinToString("") { "%02x".format(it) }
            }
            "md5" -> {
                val bytes = MessageDigest.getInstance("MD5").digest(input.toByteArray(Charsets.UTF_8))
                bytes.joinToString("") { "%02x".format(it) }
            }
            "base64_encode" -> Base64.encodeToString(input.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
            "base64_decode" -> String(Base64.decode(input.trim(), Base64.DEFAULT), Charsets.UTF_8)
            "uuid" -> UUID.randomUUID().toString()
            "json_format" -> {
                val trimmed = input.trim()
                if (trimmed.startsWith("[")) JSONArray(trimmed).toString(2)
                else JSONObject(trimmed).toString(2)
            }
            "word_count" -> {
                val words = input.trim().split(Regex("\\s+")).filter { it.isNotBlank() }.size
                val chars = input.length
                val lines = if (input.isEmpty()) 0 else input.lines().size
                "So'zlar: $words, Belgilar: $chars, Qatorlar: $lines"
            }
            "stats" -> {
                val nums = Regex("-?\\d+(?:\\.\\d+)?").findAll(input).map { it.value.toDouble() }.toList()
                require(nums.isNotEmpty()) { "Raqamlar topilmadi." }
                val sorted = nums.sorted()
                val sum = nums.sum()
                val mean = sum / nums.size
                val median = if (sorted.size % 2 == 0) {
                    (sorted[sorted.size / 2 - 1] + sorted[sorted.size / 2]) / 2.0
                } else {
                    sorted[sorted.size / 2]
                }
                val variance = nums.sumOf { (it - mean).pow(2) } / nums.size
                val std = sqrt(variance)
                "soni=${nums.size}, yig'indi=${formatDouble(sum)}, o'rtacha=${formatDouble(mean)}, median=${formatDouble(median)}, min=${formatDouble(sorted.first())}, max=${formatDouble(sorted.last())}, std=${formatDouble(std)}"
            }
            else -> error("Noma'lum amal: $operation")
        }
    }

    fun formatDouble(value: Double): String {
        if (value.isNaN() || value.isInfinite()) return value.toString()
        val rounded = round(value)
        return if (abs(value - rounded) < 1e-10 && abs(value) < 1e15) {
            rounded.toLong().toString()
        } else {
            String.format(Locale.US, "%.8f", value).trimEnd('0').trimEnd('.')
        }
    }

    private class Parser(private val src: String) {
        private var pos = -1
        private var ch = 0

        fun parse(): Double {
            nextChar()
            val x = parseExpression()
            if (pos < src.length) error("Kutilmagan belgi: '${ch.toChar()}' ($pos-pozitsiyada)")
            return x
        }

        private fun nextChar() {
            ch = if (++pos < src.length) src[pos].code else -1
        }

        private fun eat(target: Int): Boolean {
            while (ch == ' '.code || ch == '\t'.code) nextChar()
            if (ch == target) {
                nextChar()
                return true
            }
            return false
        }

        private fun parseExpression(): Double {
            var x = parseTerm()
            while (true) {
                x = when {
                    eat('+'.code) -> x + parseTerm()
                    eat('-'.code) -> x - parseTerm()
                    else -> return x
                }
            }
        }

        private fun parseTerm(): Double {
            var x = parseFactor()
            while (true) {
                x = when {
                    eat('*'.code) -> x * parseFactor()
                    eat('/'.code) -> {
                        val denom = parseFactor()
                        require(denom != 0.0) { "Nolga bo'lib bo'lmaydi." }
                        x / denom
                    }
                    eat('%'.code) -> x % parseFactor()
                    else -> return x
                }
            }
        }

        private fun parseFactor(): Double {
            if (eat('+'.code)) return parseFactor()
            if (eat('-'.code)) return -parseFactor()

            var x: Double
            val startPos = pos
            when {
                eat('('.code) -> {
                    x = parseExpression()
                    require(eat(')'.code)) { "Yopuvchi qavs ')' yetishmayapti." }
                }
                (ch in '0'.code..'9'.code) || ch == '.'.code -> {
                    while ((ch in '0'.code..'9'.code) || ch == '.'.code) nextChar()
                    x = src.substring(startPos, pos).toDouble()
                }
                ch in 'a'.code..'z'.code || ch in 'A'.code..'Z'.code -> {
                    while (ch in 'a'.code..'z'.code || ch in 'A'.code..'Z'.code || ch in '0'.code..'9'.code || ch == '_'.code) {
                        nextChar()
                    }
                    val ident = src.substring(startPos, pos).lowercase(Locale.US)
                    if (ident == "pi") {
                        x = PI
                    } else if (ident == "e") {
                        x = Math.E
                    } else {
                        val args = mutableListOf<Double>()
                        if (eat('('.code)) {
                            if (!eat(')'.code)) {
                                do {
                                    args.add(parseExpression())
                                } while (eat(','.code))
                                require(eat(')'.code)) { "Funksiya qavsi ')' yopilmagan: $ident" }
                            }
                        } else {
                            args.add(parseFactor())
                        }
                        x = applyFunc(ident, args)
                    }
                }
                else -> error("Noto'g'ri sintaksis: '$src'")
            }

            if (eat('^'.code)) {
                x = x.pow(parseFactor())
            }
            return x
        }

        private fun applyFunc(name: String, args: List<Double>): Double {
            require(args.isNotEmpty()) { "$name() uchun argument kerak." }
            val a = args[0]
            return when (name) {
                "sqrt" -> sqrt(a)
                "abs" -> abs(a)
                "sin" -> sin(Math.toRadians(a))
                "cos" -> cos(Math.toRadians(a))
                "tan" -> tan(Math.toRadians(a))
                "sinr" -> sin(a)
                "cosr" -> cos(a)
                "tanr" -> tan(a)
                "log", "log10" -> log10(a)
                "ln" -> ln(a)
                "floor" -> floor(a)
                "ceil" -> ceil(a)
                "round" -> round(a)
                "pow" -> {
                    require(args.size >= 2) { "pow(x, y) uchun 2 ta argument kerak." }
                    a.pow(args[1])
                }
                "min" -> args.minOrNull() ?: a
                "max" -> args.maxOrNull() ?: a
                "sum" -> args.sum()
                "mean", "avg" -> args.average()
                "median" -> {
                    val s = args.sorted()
                    if (s.size % 2 == 0) (s[s.size / 2 - 1] + s[s.size / 2]) / 2.0 else s[s.size / 2]
                }
                else -> error("Noma'lum funksiya: $name")
            }
        }
    }
}
