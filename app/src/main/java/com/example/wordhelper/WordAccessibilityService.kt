package com.example.wordhelper

import android.accessibilityservice.AccessibilityService
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import java.util.concurrent.Executors

/**
 * Watches text changes in whatever field currently has focus (any app, any keyboard
 * including Gboard) and triggers a definition/synonym lookup for the word being typed.
 */
class WordAccessibilityService : AccessibilityService() {

    private val executor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())
    private var debounceRunnable: Runnable? = null
    private var lastLookedUpWord: String = ""

    private lateinit var overlayManager: OverlayManager

    override fun onServiceConnected() {
        super.onServiceConnected()
        overlayManager = OverlayManager(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (event.eventType != AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED &&
            event.eventType != AccessibilityEvent.TYPE_VIEW_TEXT_SELECTION_CHANGED
        ) return

        val source = event.source ?: return
        val fullText = source.text?.toString() ?: return
        val cursor = source.textSelectionStart.takeIf { it >= 0 } ?: fullText.length

        // If the char right before the cursor is a delimiter (space/punctuation),
        // the word just before it was just "finished" -> look it up immediately.
        val delimiterJustTyped = cursor in 1..fullText.length && !fullText[cursor - 1].isLetter()

        val word = extractWordBeforeCursor(fullText, cursor, delimiterJustTyped)
        if (word.length < 3) return

        debounceRunnable?.let { mainHandler.removeCallbacks(it) }

        // Finished word -> lookup right away. Still-typing word -> short debounce
        // so we don't hit the API on every single keystroke.
        val delay = if (delimiterJustTyped) 0L else 450L

        debounceRunnable = Runnable { performLookup(word) }
        mainHandler.postDelayed(debounceRunnable!!, delay)
    }

    private fun extractWordBeforeCursor(
        text: String,
        cursor: Int,
        delimiterJustTyped: Boolean
    ): String {
        var end = if (delimiterJustTyped) cursor - 1 else cursor
        if (end > text.length) end = text.length
        if (end < 0) return ""
        var start = end
        while (start > 0 && text[start - 1].isLetter()) start--
        if (end <= start) return ""
        return text.substring(start, end)
    }

    private fun performLookup(word: String) {
        val normalized = word.lowercase()
        if (normalized == lastLookedUpWord) return
        lastLookedUpWord = normalized

        executor.execute {
            val info = DictionaryApi.lookup(normalized)
            mainHandler.post {
                if (info != null) {
                    overlayManager.show(info)
                } else {
                    overlayManager.hide()
                }
            }
        }
    }

    override fun onInterrupt() {}
}
