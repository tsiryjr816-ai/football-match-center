package com.prsocial.defilement

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.*

class MainActivity : Activity() {
    private lateinit var status: TextView
    private lateinit var spinner: Spinner

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = packageManager.queryIntentActivities(launcher, 0)
            .map { it.loadLabel(packageManager).toString() to it.activityInfo.packageName }
            .filter { it.second != packageName }
            .sortedBy { it.first.lowercase() }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(48, 96, 48, 48)
            setBackgroundColor(Color.parseColor("#050A18"))
        }
        fun text(value: String, size: Float) = TextView(this).apply {
            text = value
            textSize = size
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(0, 24, 0, 24)
        }
        fun button(value: String, action: () -> Unit) = Button(this).apply {
            text = value
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#123A8C"))
                cornerRadius = 48f
            }
            setOnClickListener { action() }
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = 32 }
        }

        status = text("", 16f)
        spinner = Spinner(this, Spinner.MODE_DIALOG).apply {
            adapter = ArrayAdapter(this@MainActivity,
                android.R.layout.simple_spinner_dropdown_item, apps.map { it.first })
        }

        root.addView(text("Défilement Libre", 28f))
        root.addView(status)
        root.addView(button("ACTIVER ACCESSIBILITÉ") {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        })
        root.addView(text("Application à ouvrir", 16f))
        root.addView(spinner)
        root.addView(button("START") {
            val service = ScrollService.instance
            val target = apps.getOrNull(spinner.selectedItemPosition)?.second
            val intent = target?.let { packageManager.getLaunchIntentForPackage(it) }
            if (service == null) {
                Toast.makeText(this, "Activez d'abord l'accessibilité", Toast.LENGTH_LONG).show()
            } else if (target != null && intent != null) {
                startActivity(intent)
                service.start(target)
            }
        })
        setContentView(root)
    }

    override fun onResume() {
        super.onResume()
        status.text = if (ScrollService.instance != null) "Accessibilité : AUTORISÉE"
                      else "Accessibilité : NON AUTORISÉE"
    }
}
