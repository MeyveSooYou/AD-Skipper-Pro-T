package com.example.autoadskipper

import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.PixelFormat
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.example.autoadskipper.databinding.ActivitySettingsBinding
import java.io.File
import java.io.FileOutputStream

class SettingsActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySettingsBinding
    private lateinit var prefs: AppPreferences

    override fun onCreate(savedInstanceState: Bundle?) {
        prefs = AppPreferences(this)
        super.onCreate(savedInstanceState)
        binding = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnBack.setOnClickListener { finish() }

        // Auto Skip Switch
        binding.switchAutoSkip.isChecked = prefs.isServiceEnabled
        binding.switchAutoSkip.setOnCheckedChangeListener { _, isChecked ->
            prefs.isServiceEnabled = isChecked
        }

        // Active App Notifications Switch
        binding.switchNotifications.isChecked = prefs.isNotificationsEnabled
        binding.switchNotifications.setOnCheckedChangeListener { _, isChecked ->
            prefs.isNotificationsEnabled = isChecked
        }

        // General Scan Interval Slider (1-10 sec)
        val currentSec = prefs.scanIntervalSeconds
        binding.seekInterval.progress = (currentSec - 1).coerceIn(0, 9)
        binding.tvIntervalTitle.text = getString(R.string.scan_interval_format, currentSec)

        binding.seekInterval.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                val sec = progress + 1
                binding.tvIntervalTitle.text = getString(R.string.scan_interval_format, sec)
                prefs.scanIntervalSeconds = sec
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })

        // Image Check Interval Slider (1-10 sec)
        val currentImgSec = prefs.imageCheckIntervalSeconds
        binding.seekImageCheckInterval.progress = (currentImgSec - 1).coerceIn(0, 9)
        binding.tvImageCheckIntervalTitle.text = getString(R.string.image_check_interval_format, currentImgSec)

        binding.seekImageCheckInterval.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                val sec = progress + 1
                binding.tvImageCheckIntervalTitle.text = getString(R.string.image_check_interval_format, sec)
                prefs.imageCheckIntervalSeconds = sec
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })

        // Similarity Threshold Slider (50% - 99%)
        val currentSim = prefs.similarityThresholdPercent
        binding.seekSimilarity.progress = (currentSim - 50).coerceIn(0, 49)
        binding.tvSimilarityTitle.text = getString(R.string.similarity_format, currentSim)

        binding.seekSimilarity.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                val sim = progress + 50
                binding.tvSimilarityTitle.text = getString(R.string.similarity_format, sim)
                prefs.similarityThresholdPercent = sim
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })

        updateRegionStatusText()
        binding.btnSelectRegion.setOnClickListener {
            if (!Settings.canDrawOverlays(this)) {
                Toast.makeText(this, getString(R.string.toast_overlay_permission), Toast.LENGTH_LONG).show()
                val intent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
                startActivity(intent)
            } else {
                showOverlayRegionSelector()
            }
        }

        updateSelectedAppsText()
        binding.btnChooseApps.setOnClickListener { showWhitelistDialog() }

        // Manual Language Selector
        updateLanguageText()
        binding.btnSelectLanguage.setOnClickListener { showLanguageDialog() }

        // Theme Selector
        updateThemeText()
        binding.btnSelectTheme.setOnClickListener { showThemeDialog() }
    }

    private fun updateThemeText() {
        binding.tvCurrentTheme.text = when (prefs.appTheme) {
            "light" -> getString(R.string.theme_light)
            "dark" -> getString(R.string.theme_dark)
            else -> getString(R.string.theme_system)
        }
    }

    private fun showThemeDialog() {
        val options = arrayOf(
            getString(R.string.theme_system),
            getString(R.string.theme_dark),
            getString(R.string.theme_light)
        )
        val codes = arrayOf("system", "dark", "light")
        val checkedIndex = codes.indexOf(prefs.appTheme).coerceAtLeast(0)

        AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle(getString(R.string.dialog_theme_title))
            .setSingleChoiceItems(options, checkedIndex) { dialog, which ->
                val selectedCode = codes[which]
                prefs.appTheme = selectedCode
                ThemeHelper.applyTheme(selectedCode)
                updateThemeText()
                dialog.dismiss()
            }
            .setNegativeButton(getString(R.string.action_cancel), null)
            .show()
    }

    private fun updateLanguageText() {
        binding.tvCurrentLanguage.text = when (prefs.appLanguage) {
            "en" -> getString(R.string.language_en)
            "tr" -> getString(R.string.language_tr)
            else -> getString(R.string.language_auto)
        }
    }

    private fun showLanguageDialog() {
        val options = arrayOf(
            getString(R.string.language_auto),
            getString(R.string.language_en),
            getString(R.string.language_tr)
        )
        val codes = arrayOf("auto", "en", "tr")
        val checkedIndex = codes.indexOf(prefs.appLanguage).coerceAtLeast(0)

        AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle(getString(R.string.dialog_language_title))
            .setSingleChoiceItems(options, checkedIndex) { dialog, which ->
                val selectedCode = codes[which]
                prefs.appLanguage = selectedCode
                LocaleHelper.applyLanguage(selectedCode)
                updateLanguageText()
                dialog.dismiss()
            }
            .setNegativeButton(getString(R.string.action_cancel), null)
            .show()
    }

    private fun updateRegionStatusText() {
        if (prefs.hasSavedRegion()) {
            val appLabel = try {
                val info = packageManager.getApplicationInfo(prefs.regionTargetPackage, 0)
                packageManager.getApplicationLabel(info).toString()
            } catch (e: Exception) {
                prefs.regionTargetPackage
            }
            binding.tvRegionStatus.text = getString(
                R.string.region_selector_saved,
                appLabel,
                prefs.regionWidth,
                prefs.regionHeight
            )
        } else {
            binding.tvRegionStatus.text = getString(R.string.region_selector_none)
        }
    }

    private fun showOverlayRegionSelector() {
        val windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            260,
            260,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 200
            y = 300
        }

        val container = FrameLayout(this).apply {
            setBackgroundResource(R.drawable.overlay_frame_bg)
        }

        val btnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM
            )
        }

        val btnSave = Button(this).apply {
            text = "OK"
            textSize = 10f
            setBackgroundColor(Color.parseColor("#00E676"))
            setTextColor(Color.BLACK)
        }

        val btnCancel = Button(this).apply {
            text = "X"
            textSize = 10f
            setBackgroundColor(Color.parseColor("#30303F"))
            setTextColor(Color.WHITE)
        }

        btnRow.addView(btnSave)
        btnRow.addView(btnCancel)
        container.addView(btnRow)

        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f

        container.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    params.x = initialX + (event.rawX - initialTouchX).toInt()
                    params.y = initialY + (event.rawY - initialTouchY).toInt()
                    windowManager.updateViewLayout(container, params)
                    true
                }
                else -> false
            }
        }

        btnCancel.setOnClickListener {
            windowManager.removeView(container)
        }

        btnSave.setOnClickListener {
            val saveX = params.x
            val saveY = params.y
            val saveW = params.width
            val saveH = params.height
            windowManager.removeView(container)

            val service = AdSkipperService.instance
            if (service == null) {
                Toast.makeText(this, getString(R.string.toast_region_failed), Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }

            service.captureScreenBitmap { bitmap ->
                runOnUiThread {
                    if (bitmap == null) {
                        Toast.makeText(this, getString(R.string.toast_region_failed), Toast.LENGTH_LONG).show()
                        return@runOnUiThread
                    }
                    val cx = saveX.coerceIn(0, bitmap.width - 1)
                    val cy = saveY.coerceIn(0, bitmap.height - 1)
                    val cw = saveW.coerceAtMost(bitmap.width - cx)
                    val ch = saveH.coerceAtMost(bitmap.height - cy)

                    if (cw > 10 && ch > 10) {
                        val crop = Bitmap.createBitmap(bitmap, cx, cy, cw, ch)
                        val file = File(filesDir, AdSkipperService.TEMPLATE_FILE_NAME)
                        FileOutputStream(file).use { out ->
                            crop.compress(Bitmap.CompressFormat.PNG, 100, out)
                        }
                        crop.recycle()

                        prefs.regionX = cx
                        prefs.regionY = cy
                        prefs.regionWidth = cw
                        prefs.regionHeight = ch
                        prefs.regionTargetPackage = prefs.whitelistedPackages.firstOrNull() ?: packageName
                        updateRegionStatusText()
                        Toast.makeText(this, getString(R.string.toast_region_saved), Toast.LENGTH_SHORT).show()
                    }
                    bitmap.recycle()
                }
            }
        }

        windowManager.addView(container, params)
    }

    private fun updateSelectedAppsText() {
        val count = prefs.whitelistedPackages.size
        binding.tvSelectedAppsCount.text = if (count > 0) {
            getString(R.string.whitelist_count, count)
        } else {
            getString(R.string.whitelist_all)
        }
    }

    private fun showWhitelistDialog() {
        val pm = packageManager
        val installedApps = pm.getInstalledApplications(PackageManager.GET_META_DATA)
            .filter { pm.getLaunchIntentForPackage(it.packageName) != null && it.packageName != packageName }
            .sortedBy { pm.getApplicationLabel(it).toString() }

        val appNames = installedApps.map { pm.getApplicationLabel(it).toString() }.toTypedArray()
        val appPackages = installedApps.map { it.packageName }
        val currentWhitelist = prefs.whitelistedPackages.toMutableSet()
        val checkedItems = BooleanArray(installedApps.size) { index ->
            currentWhitelist.contains(appPackages[index])
        }

        AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle(getString(R.string.dialog_whitelist_title))
            .setMultiChoiceItems(appNames, checkedItems) { _, which, isChecked ->
                if (isChecked) {
                    currentWhitelist.add(appPackages[which])
                } else {
                    currentWhitelist.remove(appPackages[which])
                }
            }
            .setPositiveButton(getString(R.string.action_save)) { _, _ ->
                prefs.whitelistedPackages = currentWhitelist
                updateSelectedAppsText()
                Toast.makeText(
                    this,
                    getString(R.string.toast_apps_saved, currentWhitelist.size),
                    Toast.LENGTH_SHORT
                ).show()
            }
            .setNegativeButton(getString(R.string.action_cancel), null)
            .show()
    }
}
