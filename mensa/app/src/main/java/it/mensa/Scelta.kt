package it.mensa

import java.text.Normalizer
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Trasforma la risposta (scritta o dettata) nei piatti scelti, e prepara i testi da leggere. */
object Scelta {
    enum class Comando { MENU, ORDINE, AGGIUNGI }

    /** Numeri in parole da 1 a 99 ("uno", "ventitre", "trentotto", ...), già senza accenti. */
    private val NUMERI: Map<String, Int> = run {
        val unita = listOf("", "uno", "due", "tre", "quattro", "cinque", "sei", "sette", "otto", "nove")
        val base = listOf(
            "dieci", "undici", "dodici", "tredici", "quattordici", "quindici", "sedici",
            "diciassette", "diciotto", "diciannove"
        )
        val decine = listOf("venti", "trenta", "quaranta", "cinquanta", "sessanta", "settanta", "ottanta", "novanta")
        val m = HashMap<String, Int>()
        for (i in 1..9) m[unita[i]] = i
        base.forEachIndexed { i, w -> m[w] = 10 + i }
        decine.forEachIndexed { i, d ->
            val v = 20 + 10 * i
            m[d] = v
            for (u in 1..9) {
                // "ventuno", "ventotto": la vocale finale cade davanti a uno e otto
                val w = if (u == 1 || u == 8) d.dropLast(1) + unita[u] else d + unita[u]
                m[w] = v + u
            }
        }
        m["un"] = 1; m["una"] = 1
        m
    }

    private val STOP = setOf(
        "il", "la", "lo", "i", "gli", "le", "al", "alla", "allo", "ai", "agli", "alle", "con", "di", "da",
        "del", "della", "in", "per", "nr", "gr", "un", "una", "uno", "poi", "anche", "voglio", "prendo", "vorrei"
    )

    fun norm(s: String): String =
        Normalizer.normalize(s.lowercase(Locale.ITALIAN), Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
            .replace(Regex("[^a-z0-9 ]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    fun comando(testo: String): Comando? {
        val t = norm(testo)
        return when {
            t.isEmpty() || t == "menu" || t.startsWith("ripeti") || t.contains("leggi il menu") ||
                t == "rileggi" || t.contains("dimmi il menu") -> Comando.MENU
            t.startsWith("aggiungi") || t.startsWith("anche") -> Comando.AGGIUNGI
            t.contains("cosa ho ordinato") || t.contains("che cosa ho ordinato") ||
                t.contains("mio ordine") || t == "ordine" || t == "riepilogo" -> Comando.ORDINE
            else -> null
        }
    }

    /** Numeri capiti: quelli validi per il menu e quelli detti ma che nel menu non ci sono. */
    data class Numeri(val validi: List<Int>, val fuoriMenu: List<Int>)

    /**
     * Estrae i numeri dei piatti. Il riconoscimento vocale spesso attacca i numeri detti di fila
     * ("uno undici ventuno" → "11121"): se un numero di tre o più cifre è più grande del menu
     * lo divido in pezzi validi. Un numero di una o due cifre fuori dal menu ("23" con 20 piatti)
     * non lo spezzo (diventerebbe 2 e 3, piatti mai chiesti): lo segnalo come fuori menu.
     */
    fun analizza(testo: String, max: Int): Numeri {
        val out = ArrayList<Int>()
        val fuori = ArrayList<Int>()
        val t = norm(testo).replace(Regex("(\\d)([a-z])"), "$1 $2").replace(Regex("([a-z])(\\d)"), "$1 $2")
        for (w in t.split(' ').filter { it.isNotEmpty() }) {
            val parola = NUMERI[w]
            when {
                parola != null -> if (parola <= max) out += parola else fuori += parola
                w.all { it.isDigit() } -> {
                    val n = w.trimStart('0').toIntOrNull()
                    when {
                        n == null -> Unit
                        n in 1..max -> out += n
                        w.length <= 2 -> fuori += n
                        else -> dividi(w, max)?.let { out += it } ?: fuori.add(n)
                    }
                }
            }
        }
        return Numeri(out.filter { it in 1..max }.distinct(), fuori.distinct())
    }

    fun numeri(testo: String, max: Int): List<Int> = analizza(testo, max).validi

    /**
     * Divide un numero attaccato in numeri di piatti validi (1..[max]).
     * Preferisce le divisioni crescenti (i piatti si dicono in ordine: primo, secondo, contorno),
     * poi quelle con meno pezzi. Esempi: "1223" → 12, 23; "21223" → 2, 12, 23.
     */
    fun dividi(cifre: String, max: Int): List<Int>? {
        if (cifre.length > 12) return null
        val tutte = ArrayList<List<Int>>()
        fun giro(i: Int, acc: List<Int>) {
            if (i == cifre.length) { tutte += acc; return }
            for (len in 1..2) {
                if (i + len > cifre.length) break
                val pezzo = cifre.substring(i, i + len)
                if (pezzo.startsWith("0")) continue
                val v = pezzo.toInt()
                if (v in 1..max) giro(i + len, acc + v)
            }
        }
        giro(0, emptyList())
        fun crescente(l: List<Int>) = l.zipWithNext().all { (x, y) -> y > x }
        return tutte.minWithOrNull(compareBy<List<Int>>({ if (crescente(it)) 0 else 1 }, { it.size }))
    }

    /** Numeri ("1, 12 e 21", "uno dodici ventuno") oppure nomi ("fusilli al tonno e patate"). */
    fun interpreta(testo: String, piatti: List<Piatto>): List<Piatto> {
        val numeri = numeri(testo, piatti.size)
        if (numeri.isNotEmpty()) return numeri.map { piatti[it - 1] }

        val pezzi = testo.lowercase(Locale.ITALIAN)
            .split(Regex(",|;|\\.|\\s+(?:e|poi|più|piu)\\s+"))
            .map { norm(it) }
            .filter { it.isNotEmpty() }
        val scelti = ArrayList<Piatto>()
        for (pezzo in pezzi) {
            val tok = pezzo.split(' ').filter { it.length > 2 && it !in STOP }
            if (tok.isEmpty()) continue
            var best: Piatto? = null
            var bestScore = 0.0
            for (p in piatti) {
                val nome = norm(p.nome)
                val score = tok.count { nome.contains(it) }.toDouble() / tok.size
                if (score > bestScore) { best = p; bestScore = score }
            }
            if (best != null && bestScore >= 0.5 && best !in scelti) scelti += best
        }
        return scelti
    }

    /** "Il piatto 23 non c'è: il menu di oggi ha 20 piatti." oppure null se i numeri detti sono tutti nel menu. */
    fun avvisoFuoriMenu(testo: String, menu: Menu): String? {
        val fuori = analizza(testo, menu.piatti.size).fuoriMenu
        if (fuori.isEmpty()) return null
        val chi = if (fuori.size == 1) "Il piatto ${fuori[0]} non c'è" else "I piatti ${fuori.joinToString(", ")} non ci sono"
        return "$chi: il menu di ${giorno(menu.data)} ha ${menu.piatti.size} piatti."
    }

    val CATEGORIE = linkedMapOf(
        "Primo" to "Primi", "Secondo" to "Secondi", "Contorno" to "Contorni", "PiattoUnico" to "Piatto unico"
    )

    fun bello(nome: String): String {
        val t = nome.lowercase(Locale.ITALIAN)
        return t.replaceFirstChar { it.titlecase(Locale.ITALIAN) }
    }

    private val giornoFmt = DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.ITALIAN)

    fun giorno(d: LocalDate, oggi: LocalDate = LocalDate.now()): String = when (d) {
        oggi -> "oggi"
        oggi.plusDays(1) -> "domani"
        else -> d.format(giornoFmt)
    }

    /**
     * Tutto il menu in un solo messaggio: così Android Auto lo legge per intero
     * e sul telefono non restano nascosti i primi.
     */
    fun testoMenu(menu: Menu): String {
        if (menu.piatti.isEmpty()) return "Non c'è nessun menu per ${giorno(menu.data)}."
        val sb = StringBuilder("Menu di ${giorno(menu.data)}.")
        for ((cat, piatti) in menu.piatti.groupBy { it.categoria }) {
            sb.append("\n").append(CATEGORIE[cat] ?: cat).append(": ")
            sb.append(piatti.joinToString("; ") { "${it.n}, ${bello(it.nome)}" + if (it.prenotato) " (ordinato)" else "" })
            sb.append(".")
        }
        val gia = menu.piatti.filter { it.prenotato }
        sb.append("\n")
        sb.append(
            if (gia.isNotEmpty()) "Hai già ordinato: ${elenco(gia)}. Rispondi con altri numeri per cambiare."
            else "Rispondi con i numeri dei piatti."
        )
        return sb.toString()
    }

    fun elenco(piatti: List<Piatto>) = piatti.joinToString(", ") { bello(it.nome) }
}
