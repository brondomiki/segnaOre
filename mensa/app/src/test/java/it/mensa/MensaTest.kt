package it.mensa

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class MensaTest {
    private val html = """
        <label for="8_3_5139_14_2193_Primo" id="lbl8_3_5139_14_2193_Primo" class="tdDescrizione tooltip-f" dpiatto="FUSILLI  AL TONNO E OLIVE" kcal="547"><span></span>&nbsp;FUSILLI</label>
        <input id='qta8_3_5139_14_2193_Primo' type=hidden value='' class="txtQta" alt='R'>
        <label id="lbl8_3_5139_14_2113_Primo" dpiatto="FUSILLI ALL&#39; OLIO">x</label>
        <input id='qta8_3_5139_14_2113_Primo' type=hidden value='' alt='R'>
        <input type="checkbox" class="txtcursore" id="8_3_5139_15_9_Secondo" name="8_3_5139_15_9_Secondo" checked />
        <label id="lbl8_3_5139_15_9_Secondo" dpiatto="FETTINA DI TACCHINO AI FERRI">x</label>
        <input id='qta8_3_5139_15_9_Secondo' type=hidden value='' alt='R'>
        <label id="lbl8_3_5139_16_117_Contorno" dpiatto="PATATE PREZZEMOLATE">x</label>
        <input id='qta8_3_5139_16_117_Contorno' type=hidden value='1' alt='R'>
        <label id="lbl8_3_5139_16_237_Contorno" dpiatto="INSALATA E RADICCHIO (c)">x</label>
        <input id='qta8_3_5139_16_237_Contorno' type=hidden value='' alt='R'>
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

    @Test fun numeriConVirgoleEdE() {
        // "4, 15, 23" detto a voce: tutte le forme in cui il riconoscimento può scriverlo
        for (t in listOf(
            "4, 15, 23", "4,15,23", "4, 15 e 23", "4 15 e 23", "4 15 23", "4.15.23", "4,15 23",
            "4, 15, 23.", "4 virgola 15 virgola 23", "quattro, quindici e ventitré", "quattro quindici ventitre",
            "4 quindici e 23", "4, 15e23", "41523", "4 1523", "15:23 4"
        )) {
            assertEquals(t, listOf(4, 15, 23), Scelta.numeri(t, 28).sorted())
        }
    }

    @Test fun numeriInParoleOltreIlQuaranta() {
        assertEquals(listOf(41, 48, 55), Scelta.numeri("quarantuno, quarantotto e cinquantacinque", 60))
    }

    @Test fun numeroFuoriMenuNonVieneSpezzato() {
        // con 20 piatti "23" non deve diventare 2 e 3: lo segnalo
        val a = Scelta.analizza("4, 15, 23", 20)
        assertEquals(listOf(4, 15), a.validi)
        assertEquals(listOf(23), a.fuoriMenu)
        assertEquals(listOf(30), Scelta.analizza("trenta", 20).fuoriMenu)
        assertEquals(emptyList<Int>(), Scelta.analizza("4, 15, 23", 28).fuoriMenu)
        val m = Menu(LocalDate.now(), piatti, "u", emptyMap())
        assertEquals("Il piatto 23 non c'è: il menu di oggi ha 5 piatti.", Scelta.avvisoFuoriMenu("1 e 23", m))
        assertEquals(null, Scelta.avvisoFuoriMenu("1 e 3", m))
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
}
