# Ananas – timer che blocca le app

## Come funziona
- **Blocco 30 min**: le app scelte sono bloccate. Alla fine: **+1 ananas**.
- **Pausa 5 min**: app sbloccate. Poi il blocco successivo parte da solo.
- **5 ananas** → la pausa diventa uno **sblocco lungo da 30 min** (si spendono 5 ananas).
- Finito un blocco, se **non** premi Pausa e continui, ogni **20 min** prendi **1 ananas bonus** (conta anche per arrivare a 5).
- Se interrompi un blocco prima dei 30 minuti, quell'ananas non vale.
- Durante il blocco non puoi cambiare la lista delle app né azzerare.

## Compilare l'APK

### Con GitHub (senza installare niente)
1. Crea un repository su GitHub e carica dentro tutti i file di questa cartella.
2. Vai nella scheda **Actions**: parte da solo il lavoro "Compila APK" (ci mette 3–5 minuti).
3. Apri il lavoro finito e scarica **Ananas-apk** in fondo alla pagina: dentro c'è `app-debug.apk`.

### Con Android Studio
1. File → Open → scegli questa cartella.
2. Se chiede di usare Gradle o di creare il wrapper, accetta.
3. Build → Build APK(s). L'APK è in `app/build/outputs/apk/debug/`.

## Installare e attivare sul telefono
1. Copia l'APK sul telefono e aprilo. Consenti "Installa app sconosciute" se lo chiede.
2. Apri **Ananas** e consenti le notifiche.
3. Tocca **Attiva il blocco (Accessibilità)** → "Ananas – blocco app" → attiva.
   - Se l'interruttore è grigio: Impostazioni → App → Ananas → ⋮ (in alto a destra) →
     **Consenti impostazioni con limitazioni**, poi riprova.
4. Tocca **Scegli le app da bloccare** e spunta quelle che vuoi.
5. Su alcuni telefoni (Xiaomi, Huawei, Samsung…) togli Ananas dall'ottimizzazione batteria,
   così il timer non viene fermato in background.

## Note
- Il blocco funziona così: quando apri un'app della lista durante un blocco, Ananas ti riporta alla Home
  e mostra la schermata "App bloccata".
- Il conteggio si basa sugli orari: anche se il telefono si riavvia, quando riapri l'app il tempo è giusto.
