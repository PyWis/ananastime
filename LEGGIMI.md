# Ananas – timer che blocca le app

## Come funziona
- **Blocco 30 min**: le app scelte sono bloccate. Alla fine: **+1 ananas**.
- **Pausa 5 min**: app sbloccate. Poi il blocco successivo parte da solo.
- **5 ananas** → la pausa diventa uno **sblocco lungo da 30 min** (si spendono 5 ananas).
- Finito un blocco, se **non** premi Pausa e continui, ogni **20 min** prendi **1 ananas bonus** (conta anche per arrivare a 5).
- Se interrompi un blocco prima dei 30 minuti, quell'ananas non vale.
- Durante il blocco non puoi cambiare la lista delle app né azzerare.

## Scaricare e installare
1. Dal telefono Android apri: **https://github.com/PyWis/ananastime/releases/latest/download/Ananas.apk**
2. Apri il file scaricato e installalo (se lo chiede, consenti "Installa app sconosciute").
3. Apri **Ananas** e consenti le notifiche.
4. Tocca **1. Consenti "Accesso ai dati di utilizzo"** → cerca Ananas → attiva.
5. Tocca **2. Consenti "Mostra sopra altre app"** → attiva.
6. Tocca **Scegli le app da bloccare** e spunta quelle che vuoi.
7. Su alcuni telefoni (Xiaomi, Huawei, Samsung…) togli Ananas dall'ottimizzazione batteria,
   così il timer non viene fermato in background.

Ananas non usa l'Accessibilità: legge solo quale app è aperta e la copre con la schermata "App bloccata".

## Per chi sviluppa
Ogni modifica caricata su `main` viene compilata da GitHub Actions e pubblicata in *Releases*.
