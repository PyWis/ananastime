# Ananas – timer che blocca le app

## Come funziona
- **Blocco 30 min**: le app scelte sono bloccate. Alla fine: **+1 ananas**.
- **Pausa 5 min**: app sbloccate. Poi il blocco successivo parte da solo.
- **5 ananas** → la pausa diventa uno **sblocco lungo da 30 min** (si spendono 5 ananas).
- Finito un blocco, se **non** premi Pausa e continui, ogni **20 min** prendi **1 ananas bonus** (conta anche per arrivare a 5).
  Al massimo **3 bonus** di fila: poi premi **Riattiva bonus** per guadagnarne altri 3.
- Con **Termina sessione** (in tempo extra o in pausa) chiudi il ciclo: le ananas guadagnate restano.
- Se interrompi un blocco prima dei 30 minuti, quell'ananas non vale.
- Durante il blocco non puoi cambiare la lista delle app né azzerare.
- **Telefono, Impostazioni e schermata Home** non si possono bloccare.
- **Niente imbrogli**: se durante una sessione sposti l'orologio del telefono o togli uno dei permessi,
  Ananas se ne accorge e **si ferma per 72 ore**: le app restano libere e non puoi iniziare blocchi.

## Scaricare e installare
1. Dal telefono Android apri: **https://github.com/PyWis/ananastime/releases/latest/download/Ananas.apk**
2. Apri il file scaricato e installalo (se lo chiede, consenti "Installa app sconosciute").
3. Apri **Ananas** e consenti le notifiche.
4. Tocca **1. Consenti "Accesso ai dati di utilizzo"** → cerca Ananas → attiva.
5. Tocca **2. Consenti "Mostra sopra altre app"** → attiva.
6. Tocca **Scegli le app da bloccare** e spunta quelle che vuoi.
7. Su alcuni telefoni (Xiaomi, Huawei, Samsung…) togli Ananas dall'ottimizzazione batteria,
   così il timer non viene fermato in background.
8. **Xiaomi, Redmi e POCO**: serve anche il permesso **"Mostra finestre pop-up durante l'esecuzione
   in background"** (Impostazioni → App → Ananas → Altre autorizzazioni), altrimenti la schermata
   "App bloccata" non compare. Su questi telefoni Ananas mostra il pulsante **3** che apre la pagina giusta.

Ananas non usa l'Accessibilità: legge solo quale app è aperta e la copre con la schermata "App bloccata".

## Per chi sviluppa
Ogni modifica caricata su `main` viene compilata da GitHub Actions e pubblicata in *Releases*.

- Compilare e provare in locale (serve l'Android SDK, indicato in `local.properties` con `sdk.dir=...`):
  `./gradlew testReleaseUnitTest assembleRelease`
- Ogni versione pubblicata contiene anche **Ananas.aab**, il file da caricare sul Play Store
  (firmato con la stessa chiave, che vale come "chiave di caricamento").
- Le regole stanno in `Rules.kt` (senza dipendenze da Android) e sono provate in `RulesTest.kt`.
- Firma: segreti `KEYSTORE_B64`, `KEYSTORE_PASSWORD` e, se la password della chiave è diversa,
  `KEY_PASSWORD`. L'alias della chiave è `ananas`.
