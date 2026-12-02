package com.rusub.overlay

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

/**
 * Listens exclusively to com.google.android.youtube accessibility trees to capture
 * active Russian or English CC subtitle lines in real time on Android / ColorOS 16.
 */
class YouTubeCaptionAccessibilityService : AccessibilityService() {
    private var lastText: String = ""

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg != "com.google.android.youtube") return

        val root = rootInActiveWindow ?: return
        val captured = findYouTubeCaptionText(root)
        if (captured.isNotBlank() && captured != lastText) {
            lastText = captured
            SubtitleOverlayService.onCaptionCaptured(captured)
        }
    }

    private fun findYouTubeCaptionText(node: AccessibilityNodeInfo?): String {
        if (node == null) return ""
        val viewId = node.viewIdResourceName ?: ""
        val text = node.text?.toString()?.trim() ?: ""

        // YouTube Android caption containers commonly contain "subtitle" or "caption" in resource IDs
        if (text.length in 2..240 && (viewId.contains("subtitle", true) || viewId.contains("caption", true))) {
            return text
        }

        for (i in 0 until node.childCount) {
            val found = findYouTubeCaptionText(node.getChild(i))
            if (found.isNotBlank()) return found
        }
        return ""
    }

    override fun onInterrupt() {
        // No-op
    }
}
