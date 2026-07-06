package com.example.wordhelper

import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView

/** Creates/updates/removes the small floating card that shows the definition + synonyms. */
class OverlayManager(private val context: Context) {

    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private var popupView: View? = null
    private val hideHandler = Handler(Looper.getMainLooper())
    private var hideRunnable: Runnable? = null

    fun show(info: WordInfo) {
        if (!Settings.canDrawOverlays(context)) return

        hideRunnable?.let { hideHandler.removeCallbacks(it) }

        if (popupView == null) {
            val view = LayoutInflater.from(context).inflate(R.layout.overlay_popup, null)
            popupView = view

            val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else
                @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE

            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                type,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                PixelFormat.TRANSLUCENT
            )
            params.gravity = Gravity.TOP
            params.y = 80

            view.findViewById<View>(R.id.closeButton).setOnClickListener { hide() }

            windowManager.addView(view, params)
        }

        val view = popupView ?: return
        view.findViewById<TextView>(R.id.wordText).text =
            info.word.replaceFirstChar { it.uppercase() }
        view.findViewById<TextView>(R.id.posText).text = info.partOfSpeech ?: ""
        view.findViewById<TextView>(R.id.definitionText).text =
            info.definition ?: "No definition found"

        val synonymsContainer = view.findViewById<LinearLayout>(R.id.synonymsContainer)
        synonymsContainer.removeAllViews()
        if (info.synonyms.isEmpty()) {
            synonymsContainer.visibility = View.GONE
        } else {
            synonymsContainer.visibility = View.VISIBLE
            for (syn in info.synonyms) {
                val chip = TextView(context)
                chip.text = syn
                chip.setPadding(28, 10, 28, 10)
                chip.setBackgroundResource(R.drawable.chip_background)
                chip.setTextColor(0xFF4527A0.toInt())
                chip.textSize = 12f
                val lp = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
                lp.marginEnd = 12
                chip.layoutParams = lp
                synonymsContainer.addView(chip)
            }
        }

        hideRunnable = Runnable { hide() }
        hideHandler.postDelayed(hideRunnable!!, 6000)
    }

    fun hide() {
        popupView?.let {
            try {
                windowManager.removeView(it)
            } catch (e: Exception) {
                // view already detached
            }
        }
        popupView = null
    }
}
