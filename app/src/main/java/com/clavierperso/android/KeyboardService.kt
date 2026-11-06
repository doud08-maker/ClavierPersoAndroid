package com.clavierperso.android

import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.inputmethodservice.InputMethodService
import android.text.InputType
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class KeyboardService : InputMethodService() {
    private var caps = false
    private var capsLock = false
    private var autoShift = false
    private var lastShift = 0L
    private var symbols = false
    private var oneHand = false
    private var autoCapOk = true
    private var privateField = false
    private var root: LinearLayout? = null
    private val prefs by lazy { getSharedPreferences("keyboard", MODE_PRIVATE) }
    private val recent by lazy { mutableListOf<String>().apply { addAll(prefs.getString("recent", "😀,😂,❤️,👍,😍")!!.split(",")) } }
    private val clipboard by lazy { getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager }
    private val handler = android.os.Handler(android.os.Looper.getMainLooper())
    private var repeating: Runnable? = null

    // ---- Prédiction de mots (français + anglais) ----
    private class Dict(val words: Array<String>, val norms: Array<String>)
    @Volatile private var dictFr: Dict? = null
    @Volatile private var dictEn: Dict? = null
    private val accents = Regex("\\p{M}+")
    private val sug = mutableListOf<Button>()

    // ---- Appui long : accents, symboles et chiffres ----
    private var popup: android.widget.PopupWindow? = null
    private val altKeys = mapOf(
        "a" to listOf("à", "â", "æ", "ä", "1"),
        "z" to listOf("2"),
        "e" to listOf("é", "è", "ê", "ë", "€", "3"),
        "r" to listOf("4"),
        "t" to listOf("5"),
        "y" to listOf("ÿ", "6"),
        "u" to listOf("ù", "û", "ü", "7"),
        "i" to listOf("î", "ï", "8"),
        "o" to listOf("ô", "œ", "ö", "9"),
        "p" to listOf("0"),
        "c" to listOf("ç"),
        "n" to listOf("ñ"),
        "s" to listOf("$", "§"),
        "l" to listOf("£")
    )

    // ---- Emojis par catégories ----
    private var emojiCat = 0
    private val emojiCats: List<Pair<String, List<String>>> = listOf(
        "😀" to listOf("😀","😃","😄","😁","😆","😅","😂","🤣","😊","😇","🙂","🙃","😉","😌","😍","🥰","😘","😗","😙","😚","😋","😛","😝","😜","🤪","🤨","🧐","🤓","😎","🥳","😏","😒","😞","😔","😟","😕","🙁","😣","😖","😫","😩","🥺","😢","😭","😤","😠","😡","🤬","🤯","😳","🥵","🥶","😱","😨","😰","😥","😓","🤗","🤔","🤭","🤫","🤥","😶","😐","😑","😬","🙄","😯","😦","😧","😮","😲","🥱","😴","🤤","😪","😵","🤐","🥴","🤢","🤮","🤧","😷","🤒","🤕"),
        "👍" to listOf("👍","👎","👌","✌️","🤞","🤟","🤘","🤙","👈","👉","👆","👇","☝️","✋","🤚","🖐️","🖖","👋","🤏","💪","🙏","👏","🙌","🤝","✍️","🤳"),
        "❤️" to listOf("❤️","🧡","💛","💚","💙","💜","🖤","🤍","🤎","💔","❣️","💕","💞","💓","💗","💖","💘","💝","💯","💥","✨","🔥","🎉","🎊"),
        "🐶" to listOf("🐶","🐱","🐭","🐹","🐰","🦊","🐻","🐼","🐨","🐯","🦁","🐮","🐷","🐸","🐵","🙈","🙉","🙊","🐔","🐧","🐦","🐤","🦆","🦅","🦉","🦇","🐺","🐗","🐴","🦄","🐝","🐛","🦋","🐌","🐞","🐢","🐍","🐙","🐠","🐬","🐳"),
        "🍔" to listOf("🍏","🍎","🍐","🍊","🍋","🍌","🍉","🍇","🍓","🍒","🍑","🥭","🍍","🥥","🥝","🍅","🥑","🥦","🥕","🌽","🍞","🥐","🧀","🍔","🍟","🍕","🌭","🥪","🌮","🍣","🍜","🍝","🍦","🍩","🍪","🎂","🍰","☕","🍺","🍷","🥂"),
        "⚽" to listOf("⚽","🏀","🏈","⚾","🎾","🏐","🏉","🎱","🏓","🥊","🎯","🎮","🎲","🎸","🎹","🎧","🎬","🎤","🏆","🥇","🚗","🚕","🚌","🚓","🚑","🚒","🚲","🛵","✈️","🚀","🚢","🏠","🏖️","🏔️","🌍","🌙","☀️","⭐","🌈","☔","❄️"),
        "💡" to listOf("📱","💻","⌚","📷","💡","🔑","💰","💳","📦","🎁","⏰","✅","❌","⚠️","❓","❗","➕","➖","➡️","⬅️","⬆️","⬇️","🔔","🔒")
    )

    override fun onCreate() {
        super.onCreate()
        Thread { loadDictionaries() }.start()
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        val t = info?.inputType ?: 0
        val cls = t and InputType.TYPE_MASK_CLASS
        val v = t and InputType.TYPE_MASK_VARIATION
        val pwd = (cls == InputType.TYPE_CLASS_TEXT && (v == InputType.TYPE_TEXT_VARIATION_PASSWORD || v == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD || v == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD)) || (cls == InputType.TYPE_CLASS_NUMBER && v == InputType.TYPE_NUMBER_VARIATION_PASSWORD)
        privateField = pwd
        autoCapOk = cls == InputType.TYPE_CLASS_TEXT && !pwd && v != InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS && v != InputType.TYPE_TEXT_VARIATION_URI
        caps = false; capsLock = false; autoShift = false
        if (root != null) redraw()
        autoCaps()
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        stopRepeat()
        popup?.dismiss()
        super.onFinishInputView(finishingInput)
    }

    override fun onUpdateSelection(oldSelStart: Int, oldSelEnd: Int, newSelStart: Int, newSelEnd: Int, candidatesStart: Int, candidatesEnd: Int) {
        super.onUpdateSelection(oldSelStart, oldSelEnd, newSelStart, newSelEnd, candidatesStart, candidatesEnd)
        autoCaps()
        updateSuggestions()
    }

    // ---- Majuscule automatique (début de champ, après . ! ?) ----
    private fun autoCaps() {
        if (!autoCapOk || capsLock) return
        val before = currentInputConnection?.getTextBeforeCursor(3, 0)?.toString() ?: return
        val want = before.isEmpty() || before.endsWith("\n") || Regex("[.!?]\\s+$").containsMatchIn(before)
        if (want && !caps) {
            caps = true; autoShift = true; redraw()
        } else if (!want && caps && autoShift) {
            caps = false; autoShift = false; redraw()
        }
    }

    // ---- Dictionnaires ----
    private fun strip(s: String): String = accents.replace(java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD), "")

    private fun readList(name: String): Dict? {
        try {
            val words = ArrayList<String>()
            val norms = ArrayList<String>()
            assets.open(name).bufferedReader().useLines { lines ->
                for (line in lines) {
                    val w = line.trim().substringBefore(' ').lowercase()
                    if (w.length < 2 || !w.all { it.isLetter() }) continue
                    words.add(w)
                    norms.add(strip(w))
                    if (words.size >= 40000) break
                }
            }
            return Dict(words.toTypedArray(), norms.toTypedArray())
        } catch (e: Exception) {
            return null
        }
    }

    private fun loadDictionaries() {
        dictFr = readList("words_fr.txt")
        dictEn = readList("words_en.txt")
    }

    private fun firstMatches(d: Dict?, p: String): List<Pair<Int, String>> {
        val out = ArrayList<Pair<Int, String>>()
        if (d == null) return out
        var i = 0
        while (i < d.norms.size && out.size < 3) {
            val n = d.norms[i]
            if (n.length > p.length && n.startsWith(p)) out.add(Pair(i, d.words[i]))
            i++
        }
        return out
    }

    private fun suggest(prefix: String): List<String> {
        val p = strip(prefix.lowercase())
        val all = firstMatches(dictFr, p) + firstMatches(dictEn, p)
        return all.sortedBy { it.first }.map { it.second }.distinct().take(3)
    }

    private fun currentPrefix(): String {
        val before = currentInputConnection?.getTextBeforeCursor(40, 0)?.toString() ?: ""
        val m = Regex("\\p{L}+$").find(before)
        return if (m != null) m.value else ""
    }

    private fun updateSuggestions() {
        if (sug.isEmpty()) return
        val prefix = if (privateField) "" else currentPrefix()
        val list = if (prefix.isEmpty()) emptyList() else suggest(prefix)
        for (i in sug.indices) {
            sug[i].text = if (i < list.size) list[i] else ""
            sug[i].isEnabled = i < list.size
        }
    }

    private fun matchCase(prefix: String, word: String): String {
        if (prefix.length > 1 && prefix.all { it.isUpperCase() }) return word.uppercase()
        if (prefix.isNotEmpty() && prefix[0].isUpperCase()) return word.replaceFirstChar { it.uppercase() }
        return word
    }

    private fun applySuggestion(word: String) {
        val ic = currentInputConnection ?: return
        val prefix = currentPrefix()
        ic.beginBatchEdit()
        ic.deleteSurroundingText(prefix.length, 0)
        ic.commitText(matchCase(prefix, word) + " ", 1)
        ic.endBatchEdit()
        updateSuggestions()
    }

    // ---- Clavier ----
    override fun onCreateInputView(): View {
        root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(Color.rgb(222, 226, 233)); setPadding(3, 4, 3, 6) }
        redraw()
        return root!!
    }

    private fun button(label: String, weight: Float = 1f, heightDp: Int = 52, action: () -> Unit): Button = Button(this).apply {
        text = label; textSize = 18f; isAllCaps = false; setTextColor(Color.rgb(30, 34, 43));
        setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.WHITE))
        minWidth = 0; minimumWidth = 0; minHeight = 0; minimumHeight = 0; setPadding(0, 0, 0, 0); includeFontPadding = false
        layoutParams = LinearLayout.LayoutParams(0, heightDp.dp, weight).apply { setMargins(2, 2, 2, 2) }
        setOnClickListener { action() }
    }
    private val Int.dp: Int get() = (this * resources.displayMetrics.density).toInt()

    private fun tint(b: Button, color: Int) {
        b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(color))
    }

    private fun row(vararg keys: String) {
        val line = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        keys.forEach { key ->
            val b = button(key) { press(key) }
            val options = altKeys[key.lowercase()]
            if (options != null) {
                b.setOnLongClickListener { longPressKey(b, options); true }
            }
            if (key == "⇧") {
                tint(b, if (capsLock) Color.rgb(120, 160, 255) else if (caps) Color.rgb(190, 210, 255) else Color.WHITE)
            }
            if (key == "⌫") attachRepeat(b)
            line.addView(b)
        }
        root?.addView(line)
    }

    // ---- Suppression qui se répète en appui long ----
    private fun attachRepeat(b: Button) {
        b.setOnTouchListener { v, ev ->
            when (ev.action) {
                MotionEvent.ACTION_DOWN -> {
                    v.isPressed = true
                    press("⌫")
                    val r = object : Runnable {
                        override fun run() {
                            press("⌫")
                            handler.postDelayed(this, 50)
                        }
                    }
                    repeating = r
                    handler.postDelayed(r, 400)
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    v.isPressed = false
                    stopRepeat()
                }
            }
            true
        }
    }

    private fun stopRepeat() {
        val r = repeating
        if (r != null) handler.removeCallbacks(r)
        repeating = null
    }

    private fun longPressKey(anchor: View, options: List<String>) {
        if (options.size == 1) {
            typeText(options[0])
        } else {
            showAlts(anchor, options)
        }
    }

    private fun showAlts(anchor: View, options: List<String>) {
        popup?.dismiss()
        val bar = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(4, 4, 4, 4) }
        options.forEach { o ->
            val label = if (caps && o[0].isLetter()) o.uppercase() else o
            val b = Button(this).apply {
                text = label; textSize = 20f; isAllCaps = false
                minWidth = 0; minimumWidth = 0; minHeight = 0; minimumHeight = 0; setPadding(0, 0, 0, 0)
                layoutParams = LinearLayout.LayoutParams(46.dp, 52.dp).apply { setMargins(2, 2, 2, 2) }
                setOnClickListener { typeText(label); popup?.dismiss() }
            }
            bar.addView(b)
        }
        val pw = android.widget.PopupWindow(bar, LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT, false)
        pw.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(Color.WHITE))
        pw.isOutsideTouchable = true
        pw.elevation = 12f
        popup = pw
        pw.showAsDropDown(anchor, 0, -(anchor.height + 64.dp))
    }

    private fun typeText(s: String) {
        currentInputConnection?.commitText(s, 1)
        if (caps && !capsLock) {
            caps = false; autoShift = false; redraw()
        } else {
            updateSuggestions()
        }
    }

    private fun sendKey(code: Int) {
        val ic = currentInputConnection ?: return
        ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
        ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
    }

    private fun pressEnter() {
        val ic = currentInputConnection ?: return
        val opts = currentInputEditorInfo?.imeOptions ?: 0
        val action = opts and EditorInfo.IME_MASK_ACTION
        val noEnterAction = (opts and EditorInfo.IME_FLAG_NO_ENTER_ACTION) != 0
        if (!noEnterAction && action != EditorInfo.IME_ACTION_NONE && action != EditorInfo.IME_ACTION_UNSPECIFIED) {
            ic.performEditorAction(action)
        } else {
            sendKey(KeyEvent.KEYCODE_ENTER)
        }
    }

    private fun press(key: String) {
        when (key) {
            "⌫" -> { sendKey(KeyEvent.KEYCODE_DEL); updateSuggestions() }
            "⇧" -> {
                val now = System.currentTimeMillis()
                if (capsLock) {
                    capsLock = false; caps = false
                } else if (now - lastShift < 400) {
                    capsLock = true; caps = true
                } else {
                    caps = !caps
                }
                autoShift = false
                lastShift = now
                redraw()
            }
            "?123", "ABC" -> { symbols = !symbols; redraw() }
            "⏎" -> pressEnter()
            "espace" -> { currentInputConnection?.commitText(" ", 1); updateSuggestions() }
            "🌐" -> switchToNextInputMethod(false)
            else -> typeText(if (caps) key.uppercase() else key)
        }
    }

    private fun redraw() {
        popup?.dismiss()
        root?.removeAllViews()
        sug.clear()
        val sugRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        for (i in 0 until 3) {
            val b = button("", 1f, 40) { applySuggestion(sug[i].text.toString()) }
            b.textSize = 16f
            sug.add(b)
            sugRow.addView(b)
        }
        root?.addView(sugRow)
        val toolbar = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        toolbar.addView(button("📋") { showClipboard() })
        toolbar.addView(button("⚙") { openSettings() })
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
        val punct = button(",.") { press(",") }
        punct.setOnLongClickListener { press("."); true }
        bottom.addView(punct)
        bottom.addView(button("espace", 6f) { press("espace") })
        bottom.addView(button("⏎", 1.6f) { press("⏎") })
        root?.addView(bottom)
        // Mode une main : on décale le clavier vers la droite avec un padding
        val side = if (oneHand) (resources.displayMetrics.widthPixels * .24f).toInt() else 3
        root?.setPadding(side, 4, 3, 6)
        updateSuggestions()
    }

    private fun insertEmoji(emoji: String, stay: Boolean = false) {
        currentInputConnection?.commitText(emoji, 1)
        recent.remove(emoji); recent.add(0, emoji)
        while (recent.size > 16) recent.removeAt(recent.lastIndex)
        prefs.edit().putString("recent", recent.joinToString(",")).apply()
        if (!stay) redraw()
    }

    private fun showEmoji() {
        popup?.dismiss()
        val panel = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val header = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val abc = button("ABC", 1.4f, 44) { redraw() }
        abc.textSize = 15f
        header.addView(abc)
        val tabRecent = button("🕘", 1f, 44) { emojiCat = 0; showEmoji() }
        tabRecent.textSize = 16f
        if (emojiCat == 0) tint(tabRecent, Color.rgb(190, 210, 255))
        header.addView(tabRecent)
        emojiCats.forEachIndexed { i, c ->
            val tab = button(c.first, 1f, 44) { emojiCat = i + 1; showEmoji() }
            tab.textSize = 16f
            if (emojiCat == i + 1) tint(tab, Color.rgb(190, 210, 255))
            header.addView(tab)
        }
        panel.addView(header)
        val list = if (emojiCat == 0) recent.toList() else emojiCats[emojiCat - 1].second
        val scroll = ScrollView(this)
        scroll.layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 232.dp)
        val grid = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        list.chunked(8).forEach { group ->
            val line = LinearLayout(this)
            group.forEach { e -> line.addView(button(e, 1f, 48) { insertEmoji(e, true) }) }
            repeat(8 - group.size) {
                val spacer = View(this)
                spacer.layoutParams = LinearLayout.LayoutParams(0, 48.dp, 1f)
                line.addView(spacer)
            }
            grid.addView(line)
        }
        scroll.addView(grid)
        panel.addView(scroll)
        root?.removeAllViews()
        root?.addView(panel)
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

    private fun openSettings() {
        val intent = android.content.Intent(android.provider.Settings.ACTION_INPUT_METHOD_SETTINGS)
            .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        startActivity(intent)
        requestHideSelf(0)
    }
}
