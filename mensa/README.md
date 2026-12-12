# Mensa

App Android che ogni giorno lavorativo legge il menu della mensa Camst (portale ITChef, cucina di Quarto d'Altino) e te lo manda come messaggio.
In auto **Android Auto** te lo legge e tu rispondi a voce: l'app fa l'ordine sul portale.

## Installazione (anche per i colleghi)

Serve un telefono Android. Ognuno usa il proprio utente e la propria password ITChef.

**1. Scarica e installa l'app**

1. Dal telefono apri **github.com/brondomiki/segnaOre/releases** e cerca l'ultima release **"Mensa build …"**.
2. Tocca `Mensa.apk` per scaricarlo, poi apri il file scaricato.
3. Se Android avvisa che l'installazione è bloccata, tocca **Impostazioni**, attiva **Consenti da questa fonte** (per il browser o l'app File) e torna indietro per installare.
4. Se compare Play Protect, tocca **Altri dettagli → Installa comunque**.

**2. Configura l'app**

1. Apri **Mensa**, consenti le notifiche.
2. Inserisci utente e password ITChef, scegli l'orario del promemoria e premi **Salva**.
3. Se lo chiede, concedi **Sveglie e promemoria**.
4. Premi **"Mandami il menu adesso"** per provare.

**3. Abilita l'app in Android Auto** (solo se la usi in auto)

Android Auto mostra solo le app del Play Store, a meno di attivare le "fonti sconosciute":

1. Sul telefono apri le impostazioni di Android Auto (di solito **Impostazioni → Dispositivi connessi → Preferenze di connessione → Android Auto**, oppure cerca "Android Auto" nelle impostazioni).
2. Scorri in fondo e tocca **Versione** circa 10 volte, poi conferma per attivare le impostazioni sviluppatore.
3. Tocca il menu con i tre puntini in alto a destra → **Impostazioni sviluppatore**.
4. Attiva **Fonti sconosciute**.
5. Scollega e ricollega il telefono all'auto: compare l'icona **Mensa** e arrivano i messaggi col menu.

Per aggiornare basta installare la nuova `Mensa.apk` sopra quella vecchia: le impostazioni restano.

Fino alle 8:30 il menu e l'ordine sono per oggi, dopo per il giorno lavorativo successivo.
Toccando la notifica si apre l'app con il menu completo e le caselle per ordinare a mano.

## Cosa puoi rispondere

- numeri: "uno, undici e ventuno"
- nomi: "fusilli al tonno, fettina e patate"
- "menu" per riascoltarlo, "cosa ho ordinato"
- "aggiungi ventuno" per aggiungere un piatto a quelli già ordinati

Per cambiare l'ordine rispondi di nuovo con altri piatti: la nuova scelta sostituisce la precedente.

## Come funziona

| File | Ruolo |
|---|---|
| `ItChef.kt` | Login al portale, lettura del menu, prenotazione (`ITChefWS.asmx/GestionePrenotazioneMenuGiornoWS`, prima in modalità controllo e poi salvataggio) |
| `Scelta.kt` | Capisce la risposta (numeri in cifre o parole, nomi dei piatti) e prepara i testi |
| `Notifications.kt` | Notifica in stile messaggio compatibile con Android Auto |
| `Mensa.kt` | Sveglia giornaliera, ricevitori, operazioni |
| `MainActivity.kt` | Impostazioni |

## Per i colleghi

L'app non contiene dati personali: ognuno inserisce il proprio utente e la propria password ITChef.
Dopo l'accesso l'app legge dal portale gli ID del profilo di chi l'ha fatto (utente, classe, tipologia, dieta),
quindi menu e ordini sono sempre quelli del proprio account. Se non riesce a leggerli, non ordina niente e lo dice.

La password resta salvata solo sul telefono, nella memoria privata dell'app.
Gli unici valori fissi sono quelli della mensa, uguali per tutti (`ItChef.RISERVA`), usati solo se il portale non li mostra.
