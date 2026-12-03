package com.nexa.assistant.services

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Intent
import android.graphics.Path
import android.graphics.Rect
import android.os.Bundle
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * Gives Nexa "hands": it can read what is on screen and tap, type, scroll and press system buttons.
 * It only does something when the assistant is asked to by the user; it never records anything.
 */
class NexaAccessibilityService : AccessibilityService() {

    companion object {
        @Volatile
        var instance: NexaAccessibilityService? = null
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onUnbind(intent: Intent?): Boolean {
        instance = null
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        instance = null
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}

    override fun onInterrupt() {}

    // ------------------------------------------------------------------ reading

    private suspend fun awaitRoot(): AccessibilityNodeInfo? {
        repeat(6) {
            val r = rootInActiveWindow
            if (r != null) return r
            delay(300)
        }
        return null
    }

    suspend fun readScreen(): String {
        val root = awaitRoot() ?: return "The screen content could not be read (the app may block it)."
        val sb = StringBuilder("App: ${root.packageName}\n")
        var count = 0

        fun walk(n: AccessibilityNodeInfo?, depth: Int) {
            if (n == null || depth > 40 || count >= 150) return
            if (n.isVisibleToUser) {
                val t = n.text?.toString()?.trim().orEmpty()
                val d = n.contentDescription?.toString()?.trim().orEmpty()
                val label = when {
                    n.isPassword -> "(password field)"
                    t.isNotEmpty() -> t
                    else -> d
                }
                if (label.isNotEmpty() || n.isEditable) {
                    val r = Rect()
                    n.getBoundsInScreen(r)
                    val tags = mutableListOf<String>()
                    if (n.isEditable) tags.add("input")
                    if (n.isClickable) tags.add("clickable")
                    if (n.isScrollable) tags.add("scrollable")
                    if (n.isChecked) tags.add("checked")
                    sb.append("- \"").append(label.take(100).replace("\n", " ")).append("\"")
                    if (tags.isNotEmpty()) sb.append(" [").append(tags.joinToString(",")).append("]")
                    sb.append(" at (").append(r.centerX()).append(",").append(r.centerY()).append(")\n")
                    count++
                }
            }
            for (i in 0 until n.childCount) walk(n.getChild(i), depth + 1)
        }

        walk(root, 0)
        if (count == 0) sb.append("(nothing readable on screen)")
        val dm = resources.displayMetrics
        sb.append("\nScreen size: ${dm.widthPixels}x${dm.heightPixels}")
        return sb.toString()
    }

    private fun findNode(root: AccessibilityNodeInfo, query: String, exactOnly: Boolean = false): AccessibilityNodeInfo? {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return null
        var exact: AccessibilityNodeInfo? = null
        var partial: AccessibilityNodeInfo? = null

        fun walk(n: AccessibilityNodeInfo?, depth: Int) {
            if (n == null || depth > 40 || exact != null) return
            if (n.isVisibleToUser) {
                val t = n.text?.toString()?.trim()?.lowercase()
                val d = n.contentDescription?.toString()?.trim()?.lowercase()
                if (t == q || d == q) {
                    exact = n
                    return
                }
                if (!exactOnly && partial == null &&
                    ((t != null && t.contains(q)) || (d != null && d.contains(q)))
                ) partial = n
            }
            for (i in 0 until n.childCount) walk(n.getChild(i), depth + 1)
        }

        walk(root, 0)
        return exact ?: partial
    }

    private fun findEditable(root: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        var found: AccessibilityNodeInfo? = null

        fun walk(n: AccessibilityNodeInfo?, depth: Int) {
            if (n == null || depth > 40 || found != null) return
            if (n.isVisibleToUser && n.isEditable) {
                found = n
                return
            }
            for (i in 0 until n.childCount) walk(n.getChild(i), depth + 1)
        }

        walk(root, 0)
        return found
    }

    // ------------------------------------------------------------------ acting

    private suspend fun clickNode(n: AccessibilityNodeInfo): Boolean {
        var cur: AccessibilityNodeInfo? = n
        var depth = 0
        while (cur != null && depth < 6) {
            if (cur.isClickable && cur.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true
            cur = cur.parent
            depth++
        }
        val r = Rect()
        n.getBoundsInScreen(r)
        return if (r.width() > 0 && r.height() > 0) tap(r.centerX().toFloat(), r.centerY().toFloat()) else false
    }

    suspend fun tapText(text: String): Boolean {
        val root = awaitRoot() ?: return false
        val node = findNode(root, text) ?: return false
        return clickNode(node)
    }

    suspend fun clickWhatsAppSend(): Boolean {
        repeat(8) {
            val root = rootInActiveWindow
            if (root != null) {
                val byId = root.findAccessibilityNodeInfosByViewId("com.whatsapp:id/send")
                val node = byId?.firstOrNull() ?: findNode(root, "Send", exactOnly = true)
                if (node != null && clickNode(node)) return true
            }
            delay(700)
        }
        return false
    }

    suspend fun typeText(text: String, append: Boolean): Boolean {
        val root = awaitRoot() ?: return false
        val target = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT) ?: findEditable(root) ?: return false
        val existing = if (target.isShowingHintText) "" else target.text?.toString().orEmpty()
        val newText = if (append) existing + text else text
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, newText)
        }
        return target.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
    }

    private suspend fun gesture(path: Path, durationMs: Long): Boolean =
        suspendCancellableCoroutine { cont ->
            val g = GestureDescription.Builder()
                .addStroke(GestureDescription.StrokeDescription(path, 0, durationMs.coerceAtLeast(1)))
                .build()
            val started = dispatchGesture(
                g,
                object : GestureResultCallback() {
                    override fun onCompleted(gestureDescription: GestureDescription?) {
                        if (cont.isActive) cont.resume(true)
                    }

                    override fun onCancelled(gestureDescription: GestureDescription?) {
                        if (cont.isActive) cont.resume(false)
                    }
                },
                null
            )
            if (!started && cont.isActive) cont.resume(false)
        }

    suspend fun tap(x: Float, y: Float): Boolean {
        val p = Path().apply { moveTo(x, y) }
        return gesture(p, 60)
    }

    /** direction = the way the finger moves. */
    suspend fun swipe(direction: String): Boolean {
        val dm = resources.displayMetrics
        val w = dm.widthPixels.toFloat()
        val h = dm.heightPixels.toFloat()
        val p = Path()
        when (direction) {
            "up" -> { p.moveTo(w / 2, h * 0.72f); p.lineTo(w / 2, h * 0.28f) }
            "down" -> { p.moveTo(w / 2, h * 0.28f); p.lineTo(w / 2, h * 0.72f) }
            "left" -> { p.moveTo(w * 0.8f, h / 2); p.lineTo(w * 0.2f, h / 2) }
            "right" -> { p.moveTo(w * 0.2f, h / 2); p.lineTo(w * 0.8f, h / 2) }
            else -> return false
        }
        return gesture(p, 380)
    }

    fun global(action: String): Boolean {
        val code = when (action) {
            "back" -> GLOBAL_ACTION_BACK
            "home" -> GLOBAL_ACTION_HOME
            "recents" -> GLOBAL_ACTION_RECENTS
            "notifications" -> GLOBAL_ACTION_NOTIFICATIONS
            "quick_settings" -> GLOBAL_ACTION_QUICK_SETTINGS
            "lock_screen" -> GLOBAL_ACTION_LOCK_SCREEN
            "screenshot" -> GLOBAL_ACTION_TAKE_SCREENSHOT
            else -> return false
        }
        return performGlobalAction(code)
    }
}
