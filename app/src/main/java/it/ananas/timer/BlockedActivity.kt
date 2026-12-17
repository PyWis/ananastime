package it.ananas.timer

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView

/** Schermata mostrata quando si apre un'app bloccata. */
class BlockedActivity : Activity() {

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var title: TextView
    private lateinit var info: TextView

    private val tick = object : Runnable {
        override fun run() {
            refresh()
            handler.postDelayed(this, 1000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Ui.INK
        val c = this
        val pad = Ui.dp(c, 28)
        val root = LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(pad, pad, pad, pad)
            setBackgroundColor(Ui.INK)
        }
        root.addView(Ui.text(c, "🍍", 72f))
        title = Ui.text(c, "App bloccata", 30f, Ui.YELLOW, true)
        info = Ui.text(c, "", 18f, Ui.CARD)
        root.addView(title)
        root.addView(info)
        root.addView(Ui.button(c, "Torna alla Home", false) { goHome() }.apply {
            setTextColor(Ui.YELLOW)
            background = android.graphics.drawable.GradientDrawable().apply {
                cornerRadius = Ui.dp(c, 28).toFloat(); setStroke(Ui.dp(c, 2), Ui.YELLOW)
            }
        })
        root.addView(Ui.button(c, "Apri Ananas", false) {
            startActivity(Intent(c, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            finish()
        }.apply {
            setTextColor(Ui.YELLOW)
            background = android.graphics.drawable.GradientDrawable().apply {
                cornerRadius = Ui.dp(c, 28).toFloat(); setStroke(Ui.dp(c, 2), Ui.YELLOW)
            }
        })
        setContentView(root)
    }

    override fun onResume() {
        super.onResume()
        handler.post(tick)
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(tick)
    }

    private fun refresh() {
        val s = Engine.load(this)
        val now = System.currentTimeMillis()
        if (!Engine.isBlocking(s, now)) {
            title.text = "App sbloccata"
            info.text = "Ora puoi usarla"
            return
        }
        title.text = "App bloccata"
        info.text = when (s.phase) {
            Engine.BLOCKED -> "Mancano " + Engine.fmt(s.end - now) + " alla prossima ananas"
            Engine.OVER -> "Sei in tempo extra: apri Ananas e premi Pausa per sbloccare"
            else -> "Pausa finita: sei di nuovo in blocco"
        }
    }

    private fun goHome() {
        startActivity(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        finish()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        goHome()
    }
}
