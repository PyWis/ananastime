package it.ananas.timer

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Toast

/** Elenco delle app installate: spunta quelle da bloccare. */
class AppPickerActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (Rules.isBlocking(Engine.load(this), System.currentTimeMillis())) {
            Toast.makeText(this, "Durante il blocco non puoi cambiare la lista", Toast.LENGTH_LONG).show()
            finish()
            return
        }

        val c = this
        val pm = packageManager
        val neverBlock = Protected.packages(c)
        @Suppress("DEPRECATION")
        val apps = pm.queryIntentActivities(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0
        )
            .map { it.activityInfo.packageName to it.loadLabel(pm).toString() }
            .distinctBy { it.first }
            .filter { it.first !in neverBlock }
            .sortedBy { it.second.lowercase() }

        val chosen = Engine.blockedApps(c).toMutableSet()
        val pad = Ui.dp(c, 20)

        val root = LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
            setBackgroundColor(Ui.YELLOW)
        }
        root.addView(Ui.text(c, "App da bloccare", 28f, bold = true).apply { gravity = Gravity.START })
        root.addView(Ui.text(
            c,
            "Spunta le app che vuoi bloccare durante i blocchi da 30 minuti.\n" +
                "Telefono, Impostazioni e schermata Home non si possono bloccare.",
            15f, Ui.DIM
        ).apply {
            gravity = Gravity.START
        })

        val list = LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL
            background = Ui.card(c)
            setPadding(Ui.dp(c, 12), Ui.dp(c, 8), Ui.dp(c, 12), Ui.dp(c, 8))
        }
        for ((pkg, name) in apps) {
            list.addView(CheckBox(c).apply {
                text = name
                textSize = 17f
                setTextColor(Ui.INK)
                minHeight = Ui.dp(c, 48)
                isChecked = pkg in chosen
                setOnCheckedChangeListener { _, on ->
                    if (on) chosen.add(pkg) else chosen.remove(pkg)
                    Engine.setBlockedApps(c, chosen)
                }
            })
        }
        val scroll = ScrollView(c).apply {
            addView(list)
            layoutParams = LinearLayout.LayoutParams(-1, 0, 1f).apply { topMargin = Ui.dp(c, 12) }
        }
        root.addView(scroll)
        root.addView(Ui.button(c, "Fatto", true) { finish() })
        setContentView(root)
        Ui.systemBars(this, root, Ui.YELLOW, lightBg = true)
    }
}
