package com.example.autoadskipper

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Path
import android.graphics.Rect
import android.os.Build
import android.util.Log
import android.view.Display
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import kotlinx.coroutines.*
import java.util.concurrent.Executors

class AdSkipperService : AccessibilityService() {

    private lateinit var prefs: AppPreferences
    private val imageDetector = ImageAdDetector()
    private val serviceScope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var scanJob: Job? = null

    private val screenshotExecutor = Executors.newSingleThreadExecutor()

    private var lastWhitelistedAppTime: Long = 0L
    private var lastWhitelistedPackage: String = ""
    private var currentPackageName: String = ""

    private val ignoredSystemPackages = setOf(
        "com.android.systemui",
        "android",
        "com.google.android.inputmethod.latin",
        "com.samsung.android.honeyboard"
    )

    private val redirectPackages = setOf(
        "com.android.vending",
        "com.android.chrome",
        "org.mozilla.firefox",
        "com.sec.android.app.sbrowser"
    )

    private val adKeywords = listOf(
        "skip", "skip ad", "reklamı geç", "reklami gec",
        "close", "kapat", "dismiss", ">>", "✕", "×"
    )

    override fun onServiceConnected() {
        super.onServiceConnected()
        prefs = AppPreferences(this)
        startPeriodicScanner()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || !prefs.isServiceEnabled) return

        val pkgName = event.packageName?.toString() ?: return
        if (ignoredSystemPackages.contains(pkgName)) return

        currentPackageName = pkgName

        val whitelist = prefs.whitelistedPackages
        val isTargetApp = whitelist.contains(pkgName)

        if (isTargetApp) {
            lastWhitelistedAppTime = System.currentTimeMillis()
            lastWhitelistedPackage = pkgName
            return
        }

        // Whitelist'te seçili uygulamadan başka bir uygulamaya yönlendirme olursa (15 sn pencere)
        if (whitelist.isNotEmpty() && pkgName != packageName && lastWhitelistedPackage.isNotEmpty()) {
            val timeDiff = System.currentTimeMillis() - lastWhitelistedAppTime
            if (timeDiff in 1..15000 && !isLauncherPackage(pkgName)) {
                returnToTargetApp(lastWhitelistedPackage)
            }
        } else if (whitelist.isEmpty() && redirectPackages.contains(pkgName)) {
            // Whitelist boşsa sadece Play Store / tarayıcı yönlendirmelerinden geri dön (10 sn pencere)
            val timeDiff = System.currentTimeMillis() - lastWhitelistedAppTime
            if (timeDiff in 1..10000) {
                performGlobalAction(GLOBAL_ACTION_BACK)
            }
        }
    }

    private fun returnToTargetApp(targetPackage: String) {
        // Önce mağaza/tarayıcı katmanını kapatmak için geri tuşu gönder
        performGlobalAction(GLOBAL_ACTION_BACK)

        // Ardından doğrudan önceki hedef uygulamayı öne getir
        serviceScope.launch {
            delay(400)
            try {
                val launchIntent = packageManager.getLaunchIntentForPackage(targetPackage)?.apply {
                    addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP
                    )
                }
                if (launchIntent != null) {
                    startActivity(launchIntent)
                }
            } catch (e: Exception) {
                Log.e("AdSkipper", "Hedef uygulamaya dönülemedi: ${e.message}")
            }
        }
    }

    private fun isLauncherPackage(pkgName: String): Boolean {
        val intent = packageManager.getLaunchIntentForPackage(pkgName)
        return pkgName.contains("launcher", ignoreCase = true) ||
                pkgName.contains("home", ignoreCase = true) ||
                intent == null
    }

    private fun startPeriodicScanner() {
        scanJob?.cancel()
        scanJob = serviceScope.launch {
            while (isActive) {
                if (prefs.isServiceEnabled && shouldScanCurrentApp()) {
                    performHybridScan()
                }
                val delayMs = (prefs.scanIntervalSeconds * 1000L).coerceAtLeast(1000L)
                delay(delayMs)
            }
        }
    }

    private fun shouldScanCurrentApp(): Boolean {
        if (currentPackageName == packageName || redirectPackages.contains(currentPackageName)) {
            return false
        }
        val whitelist = prefs.whitelistedPackages
        return whitelist.isEmpty() || whitelist.contains(currentPackageName)
    }

    private fun performHybridScan() {
        val rootNode = rootInActiveWindow ?: return

        val clickedByNode = findAndClickNode(rootNode)
        rootNode.recycle()

        if (clickedByNode) {
            prefs.skippedCount += 1
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            takeScreenshotAndDetect()
        }
    }

    private fun findAndClickNode(node: AccessibilityNodeInfo?): Boolean {
        if (node == null) return false

        val text = node.text?.toString()?.lowercase()?.trim() ?: ""
        val contentDesc = node.contentDescription?.toString()?.lowercase()?.trim() ?: ""
        val viewId = node.viewIdResourceName?.lowercase() ?: ""

        val isMatch = adKeywords.any { keyword ->
            text == keyword || contentDesc == keyword ||
                    (keyword.length > 3 && (text.contains(keyword) || contentDesc.contains(keyword))) ||
                    viewId.contains("close") || viewId.contains("skip")
        }

        if (isMatch && node.isVisibleToUser) {
            val rect = Rect()
            node.getBoundsInScreen(rect)

            val displayHeight = resources.displayMetrics.heightPixels
            if (rect.top < displayHeight * 0.35 && rect.width() > 20 && rect.height() > 20) {
                if (node.isClickable) {
                    node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                } else {
                    dispatchClick(rect.centerX().toFloat(), rect.centerY().toFloat())
                }
                return true
            }
        }

        for (i in 0 until node.childCount) {
            val child = node.getChild(i)
            if (findAndClickNode(child)) {
                child?.recycle()
                return true
            }
            child?.recycle()
        }
        return false
    }

    private fun takeScreenshotAndDetect() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            takeScreenshot(
                Display.DEFAULT_DISPLAY,
                screenshotExecutor,
                object : TakeScreenshotCallback {
                    override fun onSuccess(screenshot: ScreenshotResult) {
                        val hardwareBuffer = screenshot.hardwareBuffer
                        val colorSpace = screenshot.colorSpace
                        val bitmap = Bitmap.wrapHardwareBuffer(hardwareBuffer, colorSpace)
                            ?.copy(Bitmap.Config.ARGB_8888, false)
                        hardwareBuffer.close()

                        if (bitmap != null) {
                            imageDetector.detectAdButton(bitmap) { point ->
                                if (point != null) {
                                    prefs.skippedCount += 1
                                    dispatchClick(point.x.toFloat(), point.y.toFloat())
                                }
                                bitmap.recycle()
                            }
                        }
                    }

                    override fun onFailure(errorCode: Int) {
                        Log.e("AdSkipper", "Screenshot failed: $errorCode")
                    }
                }
            )
        }
    }

    private fun dispatchClick(x: Float, y: Float) {
        val path = Path().apply { moveTo(x, y) }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, 100))
            .build()
        dispatchGesture(gesture, null, null)
    }

    override fun onInterrupt() {
        scanJob?.cancel()
    }

    override fun onDestroy() {
        super.onDestroy()
        scanJob?.cancel()
        serviceScope.cancel()
        screenshotExecutor.shutdown()
    }
}
