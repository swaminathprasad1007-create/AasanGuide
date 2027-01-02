package com.aasanguide.app

import android.accessibilityservice.AccessibilityService
import android.graphics.Rect
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class ScreenReaderService : AccessibilityService() {

    companion object {
        var instance: ScreenReaderService? = null
        var isSensitiveScreen: Boolean = false
        var onScreenChanged: (() -> Unit)? = null
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val pkg = event?.packageName?.toString()?.lowercase() ?: ""
        isSensitiveScreen = pkg.contains("bank") || pkg.contains("upi") ||
                pkg.contains("paytm") || pkg.contains("phonepe") ||
                pkg.contains("gpay") || pkg.contains("paisa")

        if (event?.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            onScreenChanged?.invoke()
        }
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        super.onDestroy()
        instance = null
    }

    fun getScreenElements(): List<ScreenItem> {
        val items = mutableListOf<ScreenItem>()
        val root = rootInActiveWindow ?: return items
        traverseNodes(root, items)
        return items
    }

    private fun traverseNodes(node: AccessibilityNodeInfo?, list: MutableList<ScreenItem>) {
        if (node == null) return
        if (node.isPassword) {
            isSensitiveScreen = true
            return
        }
        val label = (node.text?.toString() ?: node.contentDescription?.toString() ?: "").trim()
        if (label.isNotEmpty() && node.isVisibleToUser) {
            val rect = Rect()
            node.getBoundsInScreen(rect)
            if (rect.width() > 10 && rect.height() > 10) {
                list.add(ScreenItem(label, rect, node.isClickable))
            }
        }
        for (i in 0 until node.childCount) {
            traverseNodes(node.getChild(i), list)
        }
    }
}

data class ScreenItem(val text: String, val bounds: Rect, val clickable: Boolean)
