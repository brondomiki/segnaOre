package it.mensa

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class MensaTest {
    private val html = """
        <label for="8_3_1234_14_2193_Primo" id="lbl8_3_1234_14_2193_Primo" class="tdDescrizione tooltip-f" dpiatto="FUSILLI  AL TONNO E OLIVE" kcal="547"><span></span>&nbsp;FUSILLI</label>
        <input id='qta8_3_1234_14_2193_Primo' type=hidden value='' class="txtQta" alt='R'>
        <label id="lbl8_3_1234_14_2113_Primo" dpiatto="FUSILLI ALL&#39; OLIO">x</label>
        <input id='qta8_3_1234_14_2113_Primo' type=hidden value='' alt='R'>
        <input type="checkbox" class="txtcursore" id="8_3_1234_15_9_Secondo" name="8_3_1234_15_9_Secondo" checked />
        <label id="lbl8_3_1234_15_9_Secondo" dpiatto="FETTINA DI TACCHINO AI FERRI">x</label>
        <input id='qta8_3_1234_15_9_Secondo' type=hidden value='' alt='R'>
        <label id="lbl8_3_1234_16_117_Contorno" dpiatto="PATATE PREZZEMOLATE">x</label>
        <input id='qta8_3_1234_16_117_Contorno' type=hidden value='1' alt='R'>
        <label id="lbl8_3_1234_16_237_Contorno" dpiatto="INSALATA E RADICCHIO (c)">x</label>
        <input id='qta8_3_1234_16_237_Contorno' type=hidden value='' alt='R'>
        <input name="txtIdGruppoFatturazione" type="text" value="2" id="txtIdGruppoFatturazione" />
        <input name="txtEsistePrenotazione" type="text" value="N" id="txtEsistePrenotazione" value="N" />
    """.trimIndent()

    private val piatti = MenuParser.parsePiatti(html)

    @Test fun leggeIlMenu() {
        assertEquals(5, piatti.size)
        assertEquals("FUSILLI AL TONNO E OLIVE", piatti[0].nome)
        assertEquals("FUSILLI ALL' OLIO", piatti[1].nome)
        assertEquals("Secondo", piatti[2].categoria)
        assertTrue(piatti[2].prenotato)
        assertTrue(piatti[3].prenotato)
        assertEquals(listOf(1, 2, 3, 4, 5), piatti.map { it.n })
        assertEquals("2", MenuParser.inputValueById(html, "txtIdGruppoFatturazione"))
        assertEquals("N", MenuParser.inputValueById(html, "txtEsistePrenotazione"))
    }

    private fun n(t: String) = Scelta.interpreta(t, piatti).map { it.n }

    @Test fun numeri() {
        assertEquals(listOf(1, 4), n("1, 4"))
        assertEquals(listOf(1, 4), n("Uno e quattro"))
        assertEquals(listOf(2, 3, 5), n("due tre cinque"))
        assertEquals(listOf(1), n("1 1"))
    }

    @Test fun numeriAttaccati() {
        assertEquals(listOf(1, 11, 21), Scelta.numeri("11121", 28))
        assertEquals(listOf(1, 11, 21), Scelta.numeri("1 1121", 28))
        assertEquals(listOf(3, 12, 25), Scelta.numeri("31225", 28))
        assertEquals(listOf(1, 11, 21), Scelta.numeri("1, 11 e 21", 28))
        assertEquals(listOf(12, 21), Scelta.numeri("12e21", 28))
        assertEquals(listOf(5, 13), Scelta.numeri("cinque 13", 28))
        assertEquals(listOf(20, 1), Scelta.numeri("201", 28))
        assertEquals(listOf(2, 12, 23), Scelta.numeri("2 1223", 28))
        assertEquals(listOf(2, 12, 23), Scelta.numeri("21223", 28))
        assertEquals(listOf(2, 12, 23), Scelta.numeri("2, 12, 23", 28))
        assertEquals(listOf(2, 12, 23), Scelta.numeri("due dodici ventitré", 28))
        assertEquals(Scelta.Comando.AGGIUNGI, Scelta.comando("Aggiungi 21"))
    }

    @Test fun nomi() {
        assertEquals(listOf(1, 4), n("fusilli al tonno, patate"))
        assertEquals(listOf(3, 4), n("fettina e patate"))
        assertEquals(listOf(5), n("insalata"))
        assertEquals(emptyList<Int>(), n("boh"))
    }

    @Test fun comandi() {
        assertEquals(Scelta.Comando.MENU, Scelta.comando("Menu"))
        assertEquals(Scelta.Comando.MENU, Scelta.comando("ripeti"))
        assertEquals(Scelta.Comando.ORDINE, Scelta.comando("Cosa ho ordinato?"))
        assertEquals(null, Scelta.comando("uno e tre"))
    }

    @Test fun giornoLavorativo() {
        fun at(g: Int, h: Int, m: Int) = java.time.LocalDateTime.of(2026, 11, g, h, m)
        assertEquals(LocalDate.of(2026, 11, 26), ItChef.giornoDaPrenotare(at(26, 7, 40)))  // giovedì prima delle 8:30
        assertEquals(LocalDate.of(2026, 11, 27), ItChef.giornoDaPrenotare(at(26, 8, 30)))  // giovedì dalle 8:30
        assertEquals(LocalDate.of(2026, 11, 30), ItChef.giornoDaPrenotare(at(27, 9, 0)))   // venerdì dopo → lunedì
        assertEquals(LocalDate.of(2026, 11, 30), ItChef.giornoDaPrenotare(at(28, 7, 0)))   // sabato → lunedì
    }

    @Test fun testoMenu() {
        val m = Menu(LocalDate.of(2026, 11, 27), piatti, "u", emptyMap())
        val t = Scelta.testoMenu(m)
        assertTrue(t.contains("\nPrimi: 1, Fusilli al tonno e olive; 2, Fusilli all' olio."))
        assertTrue(t.contains("Hai già ordinato"))
    }

    @Test fun profiloDaCampiNascosti() {
        val p = ProfiloParser.leggi("""
            <input type="hidden" name="ctl00${'$'}cphCorpo${'$'}txtIdUtente" id="cphCorpo_txtIdUtente" value="1234" />
            <input type="hidden" id="cphCorpo_txtIdClasse" value="77" />
            <select id="cphCorpo_cboCliente"><option value="0">--</option><option value="256" selected="selected">CAMST</option></select>
        """)
        assertEquals("1234", p["IdUtente"])
        assertEquals("77", p["IdClasse"])
        assertEquals("256", p["IdCliente"])
    }

    @Test fun profiloDalloScript() {
        val p = ProfiloParser.leggi("""<script>var lIdUtente = 4321; Apri('x.aspx?IdTipologia=9&IdDieta=4');</script>""")
        assertEquals("4321", p["IdUtente"])
        assertEquals("9", p["IdTipologia"])
        assertEquals("4", p["IdDieta"])
    }

    @Test fun profiloDalPortale() {
        val ric = """<input type="hidden" name="ctl00${'$'}cphCorpo${'$'}hSingoloUtente" id="cphCorpo_hSingoloUtente" value="S" />
            <input type="hidden" name="ctl00${'$'}cphCorpo${'$'}hIdUtente" id="cphCorpo_hIdUtente" value="1234" />
            <script>aSelezioni['IdCliente'] = -1; aSelezioni['IdUtente'] = -1; data: "{'IdUtente':'" + aSelezioni.IdUtente + "'}"</script>"""
        val p = ProfiloParser.leggi(ric)
        assertEquals("1234", p["IdUtente"])
        assertEquals(null, p["IdCliente"])
        val v = ProfiloParser.daVerificaUtente("""{"DataRicerca":"2026-12-14T00:00:00","IdClasse":77,"IdCliente":256,"IdDestinazione":542,"IdDieta":4,"IdServizio":0,"IdTipologia":9,"IdUtente":1234}""")
        assertEquals(mapOf("IdCliente" to "256", "IdDestinazione" to "542", "IdClasse" to "77", "IdUtente" to "1234", "IdTipologia" to "9", "IdDieta" to "4"), v)
    }

    @Test fun profiloAssente() {
        assertEquals(null, ProfiloParser.leggi("<html><input id='txtIdUtente' value='0'></html>")["IdUtente"])
    }
}
