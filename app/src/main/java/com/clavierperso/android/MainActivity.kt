package com.clavierperso.android

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val layout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(32, 64, 32, 24) }
        layout.addView(TextView(this).apply { text = "Clavier Perso\n\n1. Active le clavier dans les paramètres.\n2. Sélectionne-le comme clavier par défaut."; textSize = 20f })
        layout.addView(Button(this).apply { text = "Activer le clavier"; setOnClickListener { startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)) } })
        layout.addView(Button(this).apply { text = "Choisir le clavier"; setOnClickListener { (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager).showInputMethodPicker() } })
        setContentView(layout)
    }
}
