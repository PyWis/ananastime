package it.ananas.timer

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class MainActivity : Activity() {

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var banner: TextView
    private lateinit var clock: TextView
    private lateinit var phase: TextView
    private lateinit var hint: TextView
    private lateinit var row: TextView
    private lateinit var stats: TextView
    private lateinit var buttons: LinearLayout
    private lateinit var setupBox: LinearLayout
    private lateinit var usageBtn: View
    private lateinit var overlayBtn: View
    private lateinit var appsBtn: TextView
    private var lastKey = ""

    private val tick = object : Runnable {
        override fun run() {
            refresh()
            handler.postDelayed(this, 1000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Ui.YELLOW
        val c = this
        val pad = Ui.dp(c, 20)

        val root = LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
        }

        root.addView(Ui.text(c, "Ananas", 34f, bold = true).apply { gravity = android.view.Gravity.START })

        banner = Ui.text(c, "", 16f, android.graphics.Color.WHITE, true).apply {
            setPadding(pad, Ui.dp(c, 12), pad, Ui.dp(c, 12))
            background = android.graphics.drawable.GradientDrawable().apply {
                cornerRadius = Ui.dp(c, 16).toFloat(); setColor(Ui.ACCENT)
            }
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = Ui.dp(c, 12) }
        }
        root.addView(banner)

        val timerCard = LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL
            background = Ui.card(c)
            setPadding(pad, Ui.dp(c, 28), pad, Ui.dp(c, 28))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = Ui.dp(c, 16) }
        }
        clock = Ui.text(c, "30:00", 64f, bold = true)
        phase = Ui.text(c, "Pronto", 22f, Ui.LEAF, true)
        hint = Ui.text(c, "", 15f, Ui.DIM)
        timerCard.addView(clock); timerCard.addView(phase); timerCard.addView(hint)
        root.addView(timerCard)

        row = Ui.text(c, "", 34f).apply {
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = Ui.dp(c, 18) }
        }
        root.addView(row)
        stats = Ui.text(c, "", 15f, Ui.DIM)
        root.addView(stats)

        buttons = LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = Ui.dp(c, 10) }
        }
        root.addView(buttons)

        // Impostazioni
        setupBox = LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = Ui.dp(c, 24) }
        }
        usageBtn = Ui.button(c, "1. Consenti \"Accesso ai dati di utilizzo\"", true) { openUsage() }
        overlayBtn = Ui.button(c, "2. Consenti \"Mostra sopra altre app\"", true) { openOverlay() }
        val appsButton = Ui.button(c, "Scegli le app da bloccare", false) {
            startActivity(Intent(c, AppPickerActivity::class.java))
        }
        appsBtn = appsButton
        setupBox.addView(usageBtn)
        setupBox.addView(overlayBtn)
        setupBox.addView(appsButton)
        setupBox.addView(Ui.button(c, "Azzera tutto", false) { confirmReset() })
        root.addView(setupBox)

        root.addView(Ui.text(
            c,
            "Blocco 30 min → +1 ananas · Pausa 5 min\n5 ananas = sblocco lungo da 30 min\nSe continui dopo il blocco: +1 ananas bonus ogni 20 min",
            14f, Ui.DIM
        ).apply {
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = Ui.dp(c, 20) }
        })

        val scroll = ScrollView(c).apply {
            setBackgroundColor(Ui.YELLOW)
            addView(root, ViewGroup.LayoutParams(-1, -2))
        }
        setContentView(scroll)

        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
    }

    override fun onResume() {
        super.onResume()
        lastKey = ""
        if (Engine.load(this).phase != Engine.IDLE) TimerService.start(this)
        handler.post(tick)
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(tick)
    }

    private fun refresh() {
        val msgs = Engine.step(this)
        if (msgs.isNotEmpty()) showBanner(msgs.last())
        val s = Engine.load(this)
        val now = System.currentTimeMillis()

        clock.text = Engine.clock(s, now)
        phase.text = Engine.label(s.phase)
        phase.setTextColor(if (s.phase == Engine.PAUSED || s.phase == Engine.LONG) Ui.ACCENT else Ui.LEAF)
        hint.text = if (s.phase == Engine.OVER)
            "Prossima ananas bonus tra " + Engine.fmt(Engine.nextBonusIn(s, now))
        else Engine.hint(s.phase)

        val full = minOf(s.n, Engine.GOAL)
        row.text = "🍍".repeat(full) + "○".repeat(Engine.GOAL - full) +
                if (s.n > Engine.GOAL) "  +${s.n - Engine.GOAL}" else ""
        stats.text = "Oggi: ${s.tot} ananas · ${s.bon} bonus · ${s.big} sblocchi lunghi"

        usageBtn.visibility = if (Perms.hasUsage(this)) View.GONE else View.VISIBLE
        overlayBtn.visibility = if (Perms.hasOverlay(this)) View.GONE else View.VISIBLE
        val n = Engine.blockedApps(this).size
        appsBtn.text = if (n == 0) "Scegli le app da bloccare" else "App da bloccare: $n"

        val key = s.phase + (s.n >= Engine.GOAL)
        if (key != lastKey) {
            lastKey = key
            buildButtons(s)
        }
    }

    private fun buildButtons(s: Engine.State) {
        buttons.removeAllViews()
        val c = this
        when (s.phase) {
            Engine.IDLE -> buttons.addView(Ui.button(c, "Inizia blocco (30 min)", true) {
                if (Engine.blockedApps(c).isEmpty()) {
                    showBanner("Prima scegli quali app bloccare")
                    return@button
                }
                if (!Perms.ready(c)) {
                    showBanner("Prima concedi i due permessi qui sotto (1 e 2)")
                    return@button
                }
                Engine.startBlock(c)
                TimerService.start(c)
                showBanner("Blocco iniziato: le app scelte sono bloccate")
                lastKey = ""; refresh()
            })
            Engine.BLOCKED -> buttons.addView(Ui.button(c, "Interrompi", false) {
                AlertDialog.Builder(c)
                    .setMessage("Se interrompi adesso, questa ananas non vale. Vuoi interrompere?")
                    .setPositiveButton("Interrompi") { _, _ ->
                        Engine.stop(c); showBanner("Blocco interrotto"); lastKey = ""; refresh()
                    }
                    .setNegativeButton("Continua", null)
                    .show()
            })
            Engine.OVER -> {
                val label = if (s.n >= Engine.GOAL) "Sblocco lungo (30 min)" else "Pausa (5 min)"
                buttons.addView(Ui.button(c, label, true) {
                    Engine.takeBreak(c)?.let { showBanner(it) }
                    TimerService.start(c)
                    lastKey = ""; refresh()
                })
            }
            Engine.PAUSED, Engine.LONG -> buttons.addView(Ui.button(c, "Torna subito al blocco", false) {
                Engine.startBlock(c)
                TimerService.start(c)
                lastKey = ""; refresh()
            })
        }
    }

    private fun showBanner(msg: String) {
        banner.text = msg
        banner.visibility = View.VISIBLE
    }

    private fun openUsage() {
        AlertDialog.Builder(this)
            .setTitle("Accesso ai dati di utilizzo")
            .setMessage(
                "Serve ad Ananas per sapere quale app hai aperto, così può bloccare quelle della tua lista.\n\n" +
                "Nella schermata che si apre cerca \"Ananas\" e attiva l'interruttore, poi torna qui."
            )
            .setPositiveButton("Apri impostazioni") { _, _ ->
                try {
                    startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, Uri.parse("package:$packageName")))
                } catch (e: Exception) {
                    startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                }
            }
            .setNegativeButton("Annulla", null)
            .show()
    }

    private fun openOverlay() {
        AlertDialog.Builder(this)
            .setTitle("Mostra sopra altre app")
            .setMessage(
                "Serve ad Ananas per coprire un'app bloccata con la schermata \"App bloccata\".\n\n" +
                "Nella schermata che si apre attiva l'interruttore, poi torna qui."
            )
            .setPositiveButton("Apri impostazioni") { _, _ ->
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            }
            .setNegativeButton("Annulla", null)
            .show()
    }

    private fun confirmReset() {
        if (Engine.isBlocking(Engine.load(this))) {
            showBanner("Durante il blocco non puoi azzerare")
            return
        }
        AlertDialog.Builder(this)
            .setMessage("Azzerare ananas e statistiche?")
            .setPositiveButton("Azzera") { _, _ -> Engine.reset(this); lastKey = ""; refresh() }
            .setNegativeButton("Annulla", null)
            .show()
    }
}
