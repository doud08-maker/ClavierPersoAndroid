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
