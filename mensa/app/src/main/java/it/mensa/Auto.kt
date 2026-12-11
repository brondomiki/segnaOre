package it.mensa

import android.content.Intent
import android.os.Handler
import android.os.Looper
import androidx.car.app.CarAppService
import androidx.car.app.CarContext
import androidx.car.app.CarToast
import androidx.car.app.Screen
import androidx.car.app.Session
import androidx.car.app.model.Action
import androidx.car.app.model.ItemList
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.Template
import androidx.car.app.validation.HostValidator
import androidx.core.app.NotificationManagerCompat
import kotlin.concurrent.thread

/**
 * Icona "Mensa" nel menu delle app di Android Auto.
 * Senza questo servizio l'app esisteva solo come notifica: se la notifica del mattino
 * arrivava prima di collegare il telefono all'auto, in Android Auto non c'era niente.
 * Da qui si chiede il menu quando si vuole: arriva come messaggio, Android Auto lo legge
 * e si risponde a voce come sempre.
 */
class MensaCarService : CarAppService() {
    // App personale installata a mano: accettiamo qualunque host (Android Auto).
    override fun createHostValidator(): HostValidator = HostValidator.ALLOW_ALL_HOSTS_VALIDATOR

    override fun onCreateSession(): Session = object : Session() {
        override fun onCreateScreen(intent: Intent): Screen = HomeScreen(carContext)
    }
}

private val main = Handler(Looper.getMainLooper())

class HomeScreen(ctx: CarContext) : Screen(ctx) {
    private var menu: Menu? = null
    private var errore: String? = null
    private var caricamento = true

    init { carica() }

    private fun carica() {
        caricamento = true
        thread {
            try {
                val (_, m) = Azioni.caricaMenu(carContext.applicationContext)
                main.post { menu = m; errore = null; caricamento = false; invalidate() }
            } catch (e: Exception) {
                main.post { errore = e.message ?: "errore"; caricamento = false; invalidate() }
            }
        }
    }

    private fun leggiMenu() {
        CarToast.makeText(carContext, "Ti mando il menu…", CarToast.LENGTH_SHORT).show()
        val app = carContext.applicationContext
        thread {
            // tolta la vecchia notifica, quella nuova viene annunciata e letta da capo
            NotificationManagerCompat.from(app).cancel(Notifications.NOTIF_ID)
            Azioni.inviaMenu(app)
        }
    }

    override fun onGetTemplate(): Template {
        val b = ListTemplate.Builder().setTitle("Mensa").setHeaderAction(Action.APP_ICON)
        if (caricamento && menu == null && errore == null) return b.setLoading(true).build()

        val m = menu
        val giorno = m?.let { Scelta.giorno(it.data) } ?: "oggi"
        val gia = m?.piatti?.filter { it.prenotato }.orEmpty()
        val list = ItemList.Builder()
            .addItem(
                Row.Builder().setTitle("Leggimi il menu di $giorno")
                    .addText("Te lo leggo, poi rispondi a voce con i numeri")
                    .setOnClickListener { leggiMenu() }.build()
            )
            .addItem(
                Row.Builder().setTitle(if (gia.isEmpty()) "Non hai ancora ordinato" else "Hai ordinato")
                    .addText(
                        when {
                            errore != null -> "Non riesco a leggere il portale: $errore"
                            m == null -> "…"
                            gia.isEmpty() -> "Niente per $giorno"
                            else -> Scelta.elenco(gia)
                        }
                    )
                    .setOnClickListener { carica(); invalidate() }.build()
            )
        if (m != null && m.piatti.isNotEmpty()) {
            list.addItem(
                Row.Builder().setTitle("Vedi i piatti").addText("${m.piatti.size} piatti per $giorno")
                    .setOnClickListener { screenManager.push(PiattiScreen(carContext, m)) }.build()
            )
        }
        return b.setSingleList(list.build()).build()
    }
}

/** Elenco dei piatti (Android Auto ne mostra pochi mentre guidi, tutti da fermo). */
class PiattiScreen(ctx: CarContext, private val menu: Menu) : Screen(ctx) {
    override fun onGetTemplate(): Template {
        val list = ItemList.Builder()
        menu.piatti.forEach { p ->
            list.addItem(
                Row.Builder().setTitle("${p.n}. ${Scelta.bello(p.nome)}" + if (p.prenotato) " ✓" else "")
                    .addText(Scelta.CATEGORIE[p.categoria] ?: p.categoria).build()
            )
        }
        return ListTemplate.Builder().setTitle("Menu di ${Scelta.giorno(menu.data)}")
            .setHeaderAction(Action.BACK).setSingleList(list.build()).build()
    }
}
