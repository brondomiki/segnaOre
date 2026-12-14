package it.segnaore

import java.util.Locale
import kotlin.math.roundToInt

/**
 * Orari di lavoro: uno o più intervalli (in minuti dalla mezzanotte) e una pausa.
 *
 * Esempi riconosciuti: "7-19 pausa 1", "dalle 7 alle 19 con un'ora di pausa",
 * "7-12 e 13-19", "dalle 7 alle 12 e dalle 13 alle 19", "7:30-12:30 13:30-17",
 * "dalle 8 alle 12 e dalle 1 alle 5" (= 13-17), "22-6" (turno di notte),
 * "7-19 pausa 30" (minuti), "7-19 pausa mezz'ora".
 */
data class Shifts(val ranges: List<Pair<Int, Int>>, val pauseMin: Int) {

    val minutes: Int get() = ranges.sumOf { it.second - it.first } - pauseMin

    val hours: Double get() = (minutes / 60.0 * 100).roundToInt() / 100.0

    /** "07:00-12:00, 13:00-19:00" oppure "07:00-19:00, pausa 1 h". */
    fun label(): String {
        val parts = ranges.map { (a, b) -> "${clock(a)}-${clock(b)}" }.toMutableList()
        if (pauseMin > 0) {
            parts += if (pauseMin % 60 == 0) "pausa ${pauseMin / 60} h" else "pausa $pauseMin min"
        }
        return parts.joinToString(", ")
    }

    companion object {
        fun clock(min: Int): String {
            val m = ((min % 1440) + 1440) % 1440
            return String.format(Locale.ROOT, "%02d:%02d", m / 60, m % 60)
        }

        /** Fine prima dell'inizio = pomeriggio (8-5 -> 8-17) o turno di notte (22-6). */
        fun normalize(startIn: Int, endIn: Int, prevEnd: Int? = null): Pair<Int, Int> {
            var start = startIn
            var end = endIn
            if (prevEnd != null && start < prevEnd && start + 720 >= prevEnd) start += 720
            if (start >= 1440) start -= 1440
            if (end <= start) end = if (end < 720 && end + 720 > start) end + 720 else end + 1440
            return start to end
        }

        private val hourWords = mapOf(
            "un" to 1, "uno" to 1, "una" to 1, "due" to 2, "tre" to 3, "quattro" to 4,
            "cinque" to 5, "sei" to 6, "sette" to 7, "otto" to 8, "nove" to 9, "dieci" to 10,
            "undici" to 11, "dodici" to 12, "tredici" to 13, "quattordici" to 14,
            "quindici" to 15, "sedici" to 16, "diciassette" to 17, "diciotto" to 18,
            "diciannove" to 19, "venti" to 20, "ventuno" to 21, "ventidue" to 22,
            "ventitre" to 23, "ventiquattro" to 24, "mezzogiorno" to 12, "mezzanotte" to 24
        )
        private val minuteWords = mapOf(
            "mezza" to 30, "mezzo" to 30, "un quarto" to 15, "tre quarti" to 45,
            "quindici" to 15, "trenta" to 30, "quarantacinque" to 45
        )

        private val hourAlt = hourWords.keys.sortedByDescending { it.length }.joinToString("|")
        private const val MIN_ALT = "mezza|mezzo|un quarto|tre quarti|quindici|trenta|quarantacinque"
        private val time = "(\\d{1,2}(?:[:.,]\\d{2})?|\\b(?:$hourAlt)\\b)(?:\\s+e\\s+($MIN_ALT)\\b)?"
        private val rangeRe = Regex(
            "(?:\\bdalle\\s+|\\bdall'\\s*|\\bda\\s+)?$time\\s*" +
                "(?:-|–|—|\\bfino\\s+alle\\b|\\balle\\b|\\ball'|\\ba\\b)\\s*$time"
        )
        private val pauseRe = Regex("\\b(pausa|pause|pranzo|break)\\b")

        fun normalizeText(input: String): String = input.lowercase(Locale.ITALIAN)
            .replace('’', '\'').replace("é", "e").replace("è", "e").trim()

        /** true se il testo contiene almeno un intervallo orario (anche non valido). */
        fun looksLikeRange(text: String): Boolean = rangeRe.containsMatchIn(normalizeText(text))

        private fun timeMin(h: String, m: String?): Int? {
            var mm = 0
            val hh: Int = if (h.first().isDigit()) {
                val p = h.split(':', '.', ',')
                if (p.size > 1) mm = p[1].toInt()
                p[0].toInt()
            } else hourWords[h] ?: return null
            if (!m.isNullOrEmpty()) mm = minuteWords[m] ?: return null
            if (hh > 24 || mm > 59) return null
            return hh * 60 + mm
        }

        private val pauseHint = Regex("\\d|\\b(un|una|uno|due|tre|mezz|quarto|quarti|mezza)\\b")

        private fun pauseMinutes(segIn: String): Int? {
            val s = segIn.trim()
            if (!pauseHint.containsMatchIn(s)) return null
            val h = HoursParser.parse(s)
            if (h != null && h <= 4.0) return (h * 60).roundToInt()
            val raw = Regex("\\d+").find(s)?.value?.toIntOrNull()
            if (raw != null && raw in 5..240) return raw
            return null
        }

        /** Pausa scritta nel campo apposito: vuoto = 0, "1" = 1 ora, "30" = 30 minuti, "1,5", "mezz'ora". */
        fun parsePause(text: String): Int? {
            val t = normalizeText(text)
            if (t.isEmpty()) return 0
            return pauseMinutes(t)
        }

        /** Costruisce gli orari dalle fasce scelte con l'orologio (ognuna dopo la precedente). */
        fun of(raw: List<Pair<Int, Int>>, pauseMin: Int): Shifts? {
            val ranges = mutableListOf<Pair<Int, Int>>()
            raw.forEach { (a, b) -> ranges += normalize(a, b, ranges.lastOrNull()?.second) }
            val s = Shifts(ranges, pauseMin)
            if (ranges.isEmpty() || s.minutes <= 0 || s.hours > 24.0) return null
            return s
        }

        /** Riconosce uno o più intervalli con pausa facoltativa; null se non ci sono o non hanno senso. */
        fun parse(input: String): Shifts? {
            val t = normalizeText(input)
            val ranges = mutableListOf<Pair<Int, Int>>()
            val rest = StringBuilder()
            var last = 0
            for (m in rangeRe.findAll(t)) {
                val g = m.groupValues
                val a = timeMin(g[1], g[2]) ?: return null
                val b = timeMin(g[3], g[4]) ?: return null
                ranges += normalize(if (a == 1440) 0 else a, b, ranges.lastOrNull()?.second)
                rest.append(t, last, m.range.first).append(" | ")
                last = m.range.last + 1
            }
            if (ranges.isEmpty()) return null
            rest.append(t.substring(last))
            val r = rest.toString()

            var pause = 0
            val pm = pauseRe.find(r)
            if (pm != null) {
                val after = r.substring(pm.range.last + 1).substringBefore('|')
                    .replace(Regex("^\\s*(pranzo|di|da|:)\\s*"), "")
                val before = r.substring(0, pm.range.first).substringAfterLast('|')
                pause = pauseMinutes(after) ?: pauseMinutes(before) ?: return null
            }
            val s = Shifts(ranges, pause)
            if (s.minutes <= 0 || s.hours > 24.0) return null
            return s
        }
    }
}
