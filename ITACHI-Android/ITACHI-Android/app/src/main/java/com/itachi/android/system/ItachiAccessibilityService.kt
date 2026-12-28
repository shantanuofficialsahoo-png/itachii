package com.itachi.android.system

import android.accessibilityservice.AccessibilityService
import android.os.Bundle
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

/**
 * Optional Android Accessibility Service mirroring ITACHI.Hands for Windows UI Automation.
 * Only executes when enabled by the owner AND approved by ITACHI Guardian.
 */
class ItachiAccessibilityService : AccessibilityService() {

    data class ScreenNode(val index: Int, val label: String, val clickable: Boolean, val editable: Boolean, val ref: AccessibilityNodeInfo)

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Passive by design: ITACHI only inspects the screen when explicitly asked.
    }

    override fun onInterrupt() {
        // No continuous actions to interrupt.
    }

    override fun onDestroy() {
        super.onDestroy()
        if (instance === this) instance = null
    }

    fun inspectScreen(maxItems: Int = 45): Pair<String, List<ScreenNode>> {
        val root = rootInActiveWindow ?: return "No active window" to emptyList()
        val pkg = root.packageName?.toString() ?: "app"
        val items = mutableListOf<ScreenNode>()
        fun walk(node: AccessibilityNodeInfo?) {
            if (node == null || items.size >= maxItems) return
            val label = (node.text?.toString()?.takeIf { it.isNotBlank() }
                ?: node.contentDescription?.toString()?.takeIf { it.isNotBlank() })
            if (label != null && (node.isClickable || node.isEditable || label.length in 2..80)) {
                items.add(ScreenNode(items.size + 1, label.take(80), node.isClickable, node.isEditable, node))
            }
            for (i in 0 until node.childCount) {
                walk(node.getChild(i))
            }
        }
        walk(root)
        return pkg to items
    }

    fun pressLabel(query: String): Boolean {
        val (_, nodes) = inspectScreen(80)
        val q = query.trim().lowercase()
        val target = nodes.firstOrNull { it.label.lowercase() == q && it.clickable }
            ?: nodes.firstOrNull { it.label.lowercase().contains(q) && it.clickable }
            ?: nodes.firstOrNull { it.label.lowercase().contains(q) }
            ?: return false
        var cur: AccessibilityNodeInfo? = target.ref
        while (cur != null) {
            if (cur.isClickable) return cur.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            cur = cur.parent
        }
        return false
    }

    fun scroll(forward: Boolean): Boolean {
        val root = rootInActiveWindow ?: return false
        val action = if (forward) AccessibilityNodeInfo.ACTION_SCROLL_FORWARD else AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
        fun tryScroll(node: AccessibilityNodeInfo?): Boolean {
            if (node == null) return false
            if (node.isScrollable && node.performAction(action)) return true
            for (i in 0 until node.childCount) {
                if (tryScroll(node.getChild(i))) return true
            }
            return false
        }
        return tryScroll(root)
    }

    fun typeText(text: String): Boolean {
        val root = rootInActiveWindow ?: return false
        val focused = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT) ?: return false
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        return focused.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
    }

    companion object {
        @Volatile
        var instance: ItachiAccessibilityService? = null
            private set

        val isEnabled: Boolean get() = instance != null
    }
}
