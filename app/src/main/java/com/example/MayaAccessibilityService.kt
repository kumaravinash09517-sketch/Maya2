package com.example

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.Bundle
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import kotlinx.coroutines.delay

class MayaAccessibilityService : AccessibilityService() {

  companion object {
    @Volatile
    var instance: MayaAccessibilityService? = null
      private set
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

  override fun onAccessibilityEvent(event: AccessibilityEvent?) {
    // No-op: screen state is inspected on demand via rootInActiveWindow.
  }

  override fun onInterrupt() {
    // No-op
  }

  suspend fun openApp(packageName: String): Boolean {
    val launchIntent =
      packageManager.getLaunchIntentForPackage(packageName)?.apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      } ?: return false

    return try {
      startActivity(launchIntent)
      val timeoutMs = 10_000L
      val pollIntervalMs = 250L
      var elapsedMs = 0L

      while (elapsedMs < timeoutMs) {
        val root = rootInActiveWindow
        val currentPkg = root?.packageName?.toString()
        safeRecycle(root)
        if (currentPkg == packageName) {
          delay(1_500L)
          return true
        }
        delay(pollIntervalMs)
        elapsedMs += pollIntervalMs
      }
      false
    } catch (_: Exception) {
      false
    }
  }

  suspend fun performClickByText(text: String, retries: Int = 6): Boolean {
    val query = text.trim()
    if (query.isEmpty()) return false

    repeat(retries) { attempt ->
      val root = rootInActiveWindow
      if (root != null) {
        val targetNode = findNodeByText(root, query)
        if (targetNode != null) {
          val clicked = clickNodeOrParent(targetNode)
          if (clicked) return true
        }
      }
      if (attempt < retries - 1) {
        delay(700L)
      }
    }
    return false
  }

  suspend fun typeTextInFocusedField(text: String, retries: Int = 6): Boolean {
    repeat(retries) { attempt ->
      val root = rootInActiveWindow
      if (root != null) {
        val focusedInput = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
        val targetNode =
          if (focusedInput != null && focusedInput.isEditable) {
            safeRecycle(root)
            focusedInput
          } else {
            safeRecycle(focusedInput)
            findFirstNode(root) { node -> node.isEditable }
          }

        if (targetNode != null) {
          targetNode.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
          targetNode.performAction(AccessibilityNodeInfo.ACTION_CLICK)
          val arguments =
            Bundle().apply {
              putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
            }
          val success =
            targetNode.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, arguments)
          safeRecycle(targetNode)
          if (success) return true
        }
      }
      if (attempt < retries - 1) {
        delay(700L)
      }
    }
    return false
  }

  private data class MatchSearchResult(
    val exact: AccessibilityNodeInfo? = null,
    val partial: AccessibilityNodeInfo? = null,
  )

  private fun findNodeByText(root: AccessibilityNodeInfo, query: String): AccessibilityNodeInfo? {
    val result = searchNodeRecursive(root, query)
    return if (result.exact != null) {
      safeRecycle(result.partial)
      result.exact
    } else {
      result.partial
    }
  }

  private fun searchNodeRecursive(
    node: AccessibilityNodeInfo,
    query: String,
    existingPartial: AccessibilityNodeInfo? = null,
  ): MatchSearchResult {
    val nodeText = node.text?.toString()?.trim().orEmpty()
    val nodeDesc = node.contentDescription?.toString()?.trim().orEmpty()

    if (nodeText.equals(query, ignoreCase = true) || nodeDesc.equals(query, ignoreCase = true)) {
      return MatchSearchResult(exact = node, partial = existingPartial)
    }

    var currentPartial = existingPartial
    var keepNodeAsPartial = false
    if (
      currentPartial == null &&
        (nodeText.contains(query, ignoreCase = true) ||
          nodeDesc.contains(query, ignoreCase = true))
    ) {
      currentPartial = node
      keepNodeAsPartial = true
    }

    for (i in 0 until node.childCount) {
      val child = node.getChild(i) ?: continue
      val childResult = searchNodeRecursive(child, query, currentPartial)
      currentPartial = childResult.partial
      if (childResult.exact != null) {
        if (!keepNodeAsPartial) {
          safeRecycle(node)
        }
        return MatchSearchResult(exact = childResult.exact, partial = currentPartial)
      }
    }

    if (!keepNodeAsPartial) {
      safeRecycle(node)
    }
    return MatchSearchResult(exact = null, partial = currentPartial)
  }

  private fun findFirstNode(
    root: AccessibilityNodeInfo,
    predicate: (AccessibilityNodeInfo) -> Boolean,
  ): AccessibilityNodeInfo? {
    if (predicate(root)) {
      return root
    }
    for (i in 0 until root.childCount) {
      val child = root.getChild(i) ?: continue
      val match = findFirstNode(child, predicate)
      if (match != null) {
        safeRecycle(root)
        return match
      }
    }
    safeRecycle(root)
    return null
  }

  private fun clickNodeOrParent(startNode: AccessibilityNodeInfo): Boolean {
    var current: AccessibilityNodeInfo? = startNode
    while (current != null) {
      if (current.isClickable) {
        val clicked = current.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        safeRecycle(current)
        return clicked
      }
      val parent = current.parent
      safeRecycle(current)
      current = parent
    }
    return false
  }

  private fun safeRecycle(node: AccessibilityNodeInfo?) {
    if (node == null) return
    try {
      @Suppress("DEPRECATION")
      node.recycle()
    } catch (_: IllegalStateException) {
      // Node already recycled or detached
    }
  }
}
