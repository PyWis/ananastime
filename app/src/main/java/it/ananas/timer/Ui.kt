package it.ananas.timer

import android.content.Context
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
}
