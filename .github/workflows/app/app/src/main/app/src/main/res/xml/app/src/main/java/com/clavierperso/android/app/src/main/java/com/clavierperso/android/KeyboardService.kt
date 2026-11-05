package com.clavierperso.android

import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.inputmethodservice.InputMethodService
import android.view.Gravity
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.PopupMenu
import android.widget.TextView

class KeyboardService : InputMethodService() {
    private var caps = false
    private var symbols = false
    private var oneHand = false
    private var root: LinearLayout? = null
    private val prefs by lazy { getSharedPreferences("keyboard", MODE_PRIVATE) }
    private val recent by lazy { mutableListOf<String>().apply { addAll(prefs.getString("recent", "😀,😂,❤️,👍,😍")!!.split(",")) } }
    private val clipboard by lazy { getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager }

    override fun onCreateInputView(): View {
        root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(Color.rgb(222, 226, 233)); setPadding(3, 4, 3, 6) }
        redraw()
        return root!!
    }

    private fun button(label: String, weight: Float = 1f, action: () -> Unit): Button = Button(this).apply {
        text = label; textSize = 18f; isAllCaps = false; setTextColor(Color.rgb(30, 34, 43));
        setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.WHITE))
        layoutParams = LinearLayout.LayoutParams(0, 52.dp, weight).apply { setMargins(2, 2, 2, 2) }
        setOnClickListener { action() }
    }
    private val Int.dp: Int get() = (this * resources.displayMetrics.density).toInt()
    private fun row(vararg keys: String) {
        val line = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        keys.forEach { key -> line.addView(button(key) { press(key) }) }
        root?.addView(line)
    }
    private fun press(key: String) {
        when (key) {
            "⌫" -> currentInputConnection?.deleteSurroundingText(1, 0)
            "⇧" -> { caps = !caps; redraw() }
            "?123", "ABC" -> { symbols = !symbols; redraw() }
            "⏎" -> currentInputConnection?.performEditorAction(EditorInfo.IME_ACTION_DONE)
            "espace" -> currentInputConnection?.commitText(" ", 1)
            "🌐" -> switchToNextInputMethod(false)
            else -> { currentInputConnection?.commitText(if (caps) key.uppercase() else key, 1); if (caps) { caps = false; redraw() } }
        }
    }
