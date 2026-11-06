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
        minWidth = 0; minimumWidth = 0; minHeight = 0; minimumHeight = 0; setPadding(0, 0, 0, 0); includeFontPadding = false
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
    private fun redraw() {
        root?.removeAllViews()
        val toolbar = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        toolbar.addView(button("📋") { showClipboard() })
        toolbar.addView(button("⚙") { showSettings() })
        toolbar.addView(button("↔") { oneHand = !oneHand; redraw() })
        toolbar.addView(button("😊") { showEmoji() })
        root?.addView(toolbar)
        if (symbols) {
            row("1","2","3","4","5","6","7","8","9","0")
            row("@","#","€","%","&","-","+","(",")")
            row("*","\"",":",";","!","?","/","⌫")
        } else {
            row(*"azertyuiop".map { if (caps) it.uppercase() else it.toString() }.toTypedArray())
            row(*"qsdfghjklm".map { if (caps) it.uppercase() else it.toString() }.toTypedArray())
            row("⇧", *"wxcvbn".map { if (caps) it.uppercase() else it.toString() }.toTypedArray(), "⌫")
        }
        val bottom = LinearLayout(this)
        bottom.addView(button(if (symbols) "ABC" else "?123", 1.6f) { symbols = !symbols; redraw() })
        val emoji = button(recent.firstOrNull() ?: "😀") { insertEmoji(recent.firstOrNull() ?: "😀") }
        emoji.setOnLongClickListener { showEmoji(); true }
        bottom.addView(emoji)
        bottom.addView(button(",") { press(",") })
        bottom.addView(button("espace", 4f) { press("espace") })
        bottom.addView(button(".") { press(".") })
        bottom.addView(button("⏎") { press("⏎") })
        root?.addView(bottom)
        // Mode une main : on décale le clavier vers la droite avec un padding (évite de toucher aux layoutParams, nuls au démarrage)
        val side = if (oneHand) (resources.displayMetrics.widthPixels * .24f).toInt() else 3
        root?.setPadding(side, 4, 3, 6)
    }
    private fun insertEmoji(emoji: String) {
        currentInputConnection?.commitText(emoji, 1)
        recent.remove(emoji); recent.add(0, emoji)
        while (recent.size > 16) recent.removeAt(recent.lastIndex)
        prefs.edit().putString("recent", recent.joinToString(",")).apply()
        redraw()
    }
    private fun showEmoji() {
        val panel = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val back = button("← Retour") { redraw() }
        val header = LinearLayout(this); header.addView(back); panel.addView(header)
        val emojis = (recent + listOf("😀","😂","😍","🥰","😎","😭","😅","🤣","❤️","👍","🙏","🔥","🎉","😉","😘","🤔","😢","😡","💪","👌","😊","😋","🙃","😴","🥳","🤩","😇","👋","💯","⚽")).distinct()
        emojis.chunked(6).forEach { group ->
            val line = LinearLayout(this)
            group.forEach { emoji -> line.addView(button(emoji) { insertEmoji(emoji) }) }
            panel.addView(line)
        }
        root?.removeAllViews(); root?.addView(panel)
    }
    private fun showClipboard() {
        val clip = clipboard.primaryClip
        val value = if (clip != null && clip.itemCount > 0 && clip.description?.hasMimeType(ClipDescription.MIMETYPE_TEXT_PLAIN) == true) clip.getItemAt(0).coerceToText(this).toString() else ""
        root?.removeAllViews()
        val line = LinearLayout(this)
        line.addView(button("← Retour") { redraw() })
        root?.addView(line)
        val preview = TextView(this).apply { text = if (value.isEmpty()) "Presse-papiers vide ou contenu non textuel" else value.take(160); setPadding(12, 12, 12, 12) }
        root?.addView(preview)
        val actions = LinearLayout(this)
        actions.addView(button("Coller") { if (value.isNotEmpty()) currentInputConnection?.commitText(value, 1); redraw() })
        root?.addView(actions)
    }
    private fun showSettings() {
        root?.removeAllViews()
        val line = LinearLayout(this)
        line.addView(button("← Retour") { redraw() })
        root?.addView(line)
        root?.addView(TextView(this).apply { text = "Clavier AZERTY • Emoji récent • Mode une main\nVersion prototype 0.2"; textSize = 17f; setPadding(16, 16, 16, 16) })
    }
}
