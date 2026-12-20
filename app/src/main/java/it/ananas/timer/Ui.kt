package it.ananas.timer

import android.app.Activity
import android.content.Context
import android.os.Build
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

/** Piccoli aiuti per costruire le schermate senza file di layout. */
object Ui {
    val YELLOW = Color.parseColor("#FFD23F")
    val INK = Color.parseColor("#1D2A12")
    val LEAF = Color.parseColor("#2F7D32")
    val CARD = Color.parseColor("#FFF8DC")
    val ACCENT = Color.parseColor("#E2471B")
    val DIM = Color.parseColor("#6B5A1A")

    fun dp(c: Context, v: Int) = (v * c.resources.displayMetrics.density).toInt()

    fun text(c: Context, s: String, sp: Float, color: Int = INK, bold: Boolean = false): TextView =
        TextView(c).apply {
            text = s
            textSize = sp
            setTextColor(color)
            gravity = Gravity.CENTER
            if (bold) setTypeface(typeface, Typeface.BOLD)
        }

    fun button(c: Context, label: String, primary: Boolean, onClick: () -> Unit): Button =
        Button(c).apply {
            text = label
            isAllCaps = false
            textSize = 17f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(if (primary) YELLOW else INK)
            background = GradientDrawable().apply {
                cornerRadius = dp(c, 28).toFloat()
                setColor(if (primary) INK else Color.TRANSPARENT)
                setStroke(dp(c, 2), INK)
            }
            minHeight = dp(c, 52)
            setPadding(dp(c, 22), 0, dp(c, 22), 0)
            setOnClickListener { onClick() }
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(c, 10) }
        }

    fun card(c: Context): GradientDrawable = GradientDrawable().apply {
        cornerRadius = dp(c, 20).toFloat()
        setColor(CARD)
    }

    /**
     * Barre di sistema. Da Android 15 le app occupano tutto lo schermo: il contenuto
     * si sposta sotto la barra di stato e sopra la barra di navigazione aggiungendo
     * spazio a [root]. Prima di Android 15 si colora la barra di stato con [color].
     * [lightBg] = sfondo chiaro, quindi icone di sistema scure.
     * Va chiamata dopo setContentView.
     */
    fun systemBars(a: Activity, root: View, color: Int, lightBg: Boolean) {
        if (Build.VERSION.SDK_INT >= 35) {
            val l = root.paddingLeft
            val t = root.paddingTop
            val r = root.paddingRight
            val b = root.paddingBottom
            root.setOnApplyWindowInsetsListener { v, insets ->
                val bars = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
                v.setPadding(l + bars.left, t + bars.top, r + bars.right, b + bars.bottom)
                insets
            }
            root.requestApplyInsets()
        } else {
            @Suppress("DEPRECATION")
            a.window.statusBarColor = color
        }
        if (Build.VERSION.SDK_INT >= 30) {
            val mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
                if (Build.VERSION.SDK_INT >= 35) WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS else 0
            a.window.insetsController?.setSystemBarsAppearance(if (lightBg) mask else 0, mask)
        } else {
            @Suppress("DEPRECATION")
            a.window.decorView.systemUiVisibility =
                if (lightBg) View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR else 0
        }
    }
}
