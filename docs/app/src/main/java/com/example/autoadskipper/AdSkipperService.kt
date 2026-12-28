package com.example.autoadskipper

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Path
import android.graphics.Rect
import android.os.Build
import android.util.Log
import android.view.Display
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Toast
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.*
import java.io.File
import java.util.Locale
import java.util.concurrent.Executors

class AdSkipperService : AccessibilityService() {

    private lateinit var prefs: AppPreferences
    private val imageDetector = ImageAdDetector()
    private val serviceScope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var scanJob: Job? = null
    private var imageCheckJob: Job? = null
    private var notifTimerJob: Job? = null

    private val screenshotExecutor = Executors.newSingleThreadExecutor()

    private var lastWhitelistedAppTime: Long = 0L
    private var lastWhitelistedPackage: String = ""
    private var currentPackageName: String = ""
    private var activeNotifiedPackage: String = ""
    private var scanStartTimeMs: Long = 0L

    private val stopScanReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == ACTION_STOP_SCAN) {
                prefs.isServiceEnabled = false
                clearActiveNotification()
                Toast.makeText(
                    this@AdSkipperService,
                    getString(R.string.toast_scan_stopped),
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    companion object {
        const val CHANNEL_ID = "ad_skipper_active_channel"
        const val NOTIFICATION_ID = 1001
        const val TEMPLATE_FILE_NAME = "region_template.png"
        const val ACTION_STOP_SCAN = "com.example.autoadskipper.ACTION_STOP_SCAN"

        @Volatile
        var instance: AdSkipperService? = null
    }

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
        instance = this
        prefs = AppPreferences(this)
        createNotificationChannel()

        val filter = IntentFilter(ACTION_STOP_SCAN)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(stopScanReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(stopScanReceiver, filter)
        }

        startPeriodicScanner()
        startImageRegionScanner()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || !prefs.isServiceEnabled) {
            clearActiveNotification()
            return
        }

        val pkgName = event.packageName?.toString() ?: return
        if (ignoredSystemPackages.contains(pkgName)) return

        currentPackageName = pkgName

        val whitelist = prefs.whitelistedPackages
        val isTargetApp = whitelist.contains(pkgName)

        if (isTargetApp) {
            lastWhitelistedAppTime = System.currentTimeMillis()
            lastWhitelistedPackage = pkgName
            startOrUpdateActiveNotification(pkgName)
            return
        } else if (pkgName == packageName || isLauncherPackage(pkgName)) {
            clearActiveNotification()
        }

        if (whitelist.isNotEmpty() && pkgName != packageName && lastWhitelistedPackage.isNotEmpty()) {
            val timeDiff = System.currentTimeMillis() - lastWhitelistedAppTime
            if (timeDiff in 1..15000 && !isLauncherPackage(pkgName)) {
                returnToTargetApp(lastWhitelistedPackage)
            }
        } else if (whitelist.isEmpty() && redirectPackages.contains(pkgName)) {
            val timeDiff = System.currentTimeMillis() - lastWhitelistedAppTime
            if (timeDiff in 1..10000) {
                performGlobalAction(GLOBAL_ACTION_BACK)
            }
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notif_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notif_channel_desc)
                setShowBadge(false)
            }
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    private fun startOrUpdateActiveNotification(pkgName: String) {
        if (!prefs.isNotificationsEnabled) {
            clearActiveNotification()
            return
        }
        if (activeNotifiedPackage == pkgName && notifTimerJob?.isActive == true) return

        activeNotifiedPackage = pkgName
        scanStartTimeMs = System.currentTimeMillis()

        val appLabel = try {
            val info = packageManager.getApplicationInfo(pkgName, 0)
            packageManager.getApplicationLabel(info).toString()
        } catch (e: Exception) {
            pkgName
        }

        val stopIntent = Intent(ACTION_STOP_SCAN).setPackage(packageName)
        val stopPendingIntent = PendingIntent.getBroadcast(
            this,
            0,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        notifTimerJob?.cancel()
        notifTimerJob = serviceScope.launch {
            while (isActive && prefs.isServiceEnabled && prefs.isNotificationsEnabled && activeNotifiedPackage == pkgName) {
                val elapsedSeconds = ((System.currentTimeMillis() - scanStartTimeMs) / 1000L).coerceAtLeast(0L)
                val formattedDuration = formatDuration(elapsedSeconds)

                val isDark = when (prefs.appTheme) {
                    "light" -> false
                    "dark" -> true
                    else -> (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
                }
                val accentColor = Color.parseColor(if (isDark) "#00E676" else "#00C853")

                val notification = NotificationCompat.Builder(this@AdSkipperService, CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_adskipper_logo)
                    .setColor(accentColor)
                    .setContentTitle(getString(R.string.notif_active_title))
                    .setContentText(getString(R.string.notif_active_body, appLabel, formattedDuration))
                    .setOngoing(true)
                    .setSilent(true)
                    .setOnlyAlertOnce(true)
                    .setPriority(NotificationCompat.PRIORITY_LOW)
                    .addAction(
                        android.R.drawable.ic_menu_close_clear_cancel,
                        getString(R.string.notif_action_stop),
                        stopPendingIntent
                    )
                    .build()

                manager.notify(NOTIFICATION_ID, notification)
                delay(1000L)
            }
        }
    }

    private fun formatDuration(totalSeconds: Long): String {
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val seconds = totalSeconds % 60
        return if (hours > 0) {
            String.format(Locale.getDefault(), "%02d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.getDefault(), "%02d:%02d", minutes, seconds)
        }
    }

    private fun clearActiveNotification() {
        notifTimerJob?.cancel()
        notifTimerJob = null
        if (activeNotifiedPackage.isEmpty()) return
        activeNotifiedPackage = ""
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.cancel(NOTIFICATION_ID)
    }

    private fun returnToTargetApp(targetPackage: String) {
        performGlobalAction(GLOBAL_ACTION_BACK)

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
                    performNodeAndOcrScan()
                }
                val delayMs = (prefs.scanIntervalSeconds * 1000L).coerceAtLeast(1000L)
                delay(delayMs)
            }
        }
    }

    private fun startImageRegionScanner() {
        imageCheckJob?.cancel()
        imageCheckJob = serviceScope.launch {
            while (isActive) {
                if (prefs.isServiceEnabled &&
                    prefs.hasSavedRegion() &&
                    currentPackageName == prefs.regionTargetPackage &&
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
                ) {
                    checkSavedRegionOnly()
                }
                val delayMs = (prefs.imageCheckIntervalSeconds * 1000L).coerceAtLeast(1000L)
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

    private fun performNodeAndOcrScan() {
        val rootNode = rootInActiveWindow
        if (rootNode != null) {
            val clickedByNode = findAndClickNode(rootNode)
            rootNode.recycle()
            if (clickedByNode) {
                prefs.skippedCount += 1
                return
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            captureScreenBitmap { bitmap ->
                if (bitmap == null) return@captureScreenBitmap
                imageDetector.detectAdButton(bitmap) { point ->
                    if (point != null) {
                        prefs.skippedCount += 1
                        dispatchClick(point.x.toFloat(), point.y.toFloat())
                    }
                    bitmap.recycle()
                }
            }
        }
    }

    private fun checkSavedRegionOnly() {
        captureScreenBitmap { bitmap ->
            if (bitmap == null) return@captureScreenBitmap
            val templateFile = File(filesDir, TEMPLATE_FILE_NAME)
            if (!templateFile.exists()) {
                bitmap.recycle()
                return@captureScreenBitmap
            }

            val x = prefs.regionX.coerceIn(0, bitmap.width - 1)
            val y = prefs.regionY.coerceIn(0, bitmap.height - 1)
            val w = prefs.regionWidth.coerceAtMost(bitmap.width - x)
            val h = prefs.regionHeight.coerceAtMost(bitmap.height - y)

            if (w > 5 && h > 5) {
                val templateBitmap = BitmapFactory.decodeFile(templateFile.absolutePath)
                if (templateBitmap != null) {
                    val crop = Bitmap.createBitmap(bitmap, x, y, w, h)
                    val similarity = RegionMatcher.calculateSimilarityPercent(templateBitmap, crop)
                    val threshold = prefs.similarityThresholdPercent.toDouble()
                    crop.recycle()
                    templateBitmap.recycle()

                    if (similarity >= threshold) {
                        prefs.skippedCount += 1
                        dispatchClick((x + w / 2f), (y + h / 2f))
                    }
                }
            }
            bitmap.recycle()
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

    fun captureScreenBitmap(onResult: (Bitmap?) -> Unit) {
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
                        onResult(bitmap)
                    }

                    override fun onFailure(errorCode: Int) {
                        onResult(null)
                    }
                }
            )
        } else {
            onResult(null)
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
        imageCheckJob?.cancel()
        clearActiveNotification()
    }

    override fun onDestroy() {
        super.onDestroy()
        instance = null
        scanJob?.cancel()
        imageCheckJob?.cancel()
        notifTimerJob?.cancel()
        serviceScope.cancel()
        screenshotExecutor.shutdown()
        clearActiveNotification()
        try {
            unregisterReceiver(stopScanReceiver)
        } catch (e: Exception) {
            // Ignored
        }
    }
}
