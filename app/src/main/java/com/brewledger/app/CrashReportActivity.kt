package com.brewledger.app

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

/**
 * Zero-dependency standalone Activity (runs in `:crash` process) that displays the exact
 * uncaught exception stack trace with a one-tap Copy button so crashes can be diagnosed
 * directly on the phone without ADB.
 */
class CrashReportActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val trace = intent.getStringExtra(EXTRA_STACK_TRACE)
            ?: "No crash trace available."

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#121212"))
            setPadding(40, 96, 40, 48)
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        val title = TextView(this).apply {
            text = "Cadence Crash Report (v${BuildConfig.VERSION_NAME})"
            setTextColor(Color.parseColor("#FF8A80"))
            textSize = 19f
            setTypeface(Typeface.DEFAULT_BOLD)
            setPadding(0, 0, 0, 20)
        }
        root.addView(title)

        val btnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 0, 0, 20)
        }

        val copyBtn = Button(this).apply {
            text = "Copy Stack Trace"
            setOnClickListener {
                val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                cm?.setPrimaryClip(ClipData.newPlainText("Cadence Crash Trace", trace))
                Toast.makeText(this@CrashReportActivity, "Copied to clipboard", Toast.LENGTH_SHORT).show()
            }
        }
        btnRow.addView(copyBtn)

        val retryBtn = Button(this).apply {
            text = "Restart App"
            setOnClickListener {
                val launch = Intent(this@CrashReportActivity, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                }
                startActivity(launch)
                finish()
            }
        }
        btnRow.addView(retryBtn)
        root.addView(btnRow)

        val scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        }

        val traceView = TextView(this).apply {
            text = trace
            setTextColor(Color.parseColor("#EEEEEE"))
            textSize = 11.5f
            typeface = Typeface.MONOSPACE
            setTextIsSelectable(true)
        }
        scroll.addView(traceView)
        root.addView(scroll)

        setContentView(root)
    }

    companion object {
        const val EXTRA_STACK_TRACE = "extra_stack_trace"
    }
}
