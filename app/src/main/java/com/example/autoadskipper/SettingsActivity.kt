package com.example.autoadskipper

import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.SeekBar
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.example.autoadskipper.databinding.ActivitySettingsBinding

class SettingsActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySettingsBinding
    private lateinit var prefs: AppPreferences

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        prefs = AppPreferences(this)

        binding.btnBack.setOnClickListener { finish() }

        binding.switchAutoSkip.isChecked = prefs.isServiceEnabled
        binding.switchAutoSkip.setOnCheckedChangeListener { _, isChecked ->
            prefs.isServiceEnabled = isChecked
        }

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

        updateSelectedAppsText()
        binding.btnChooseApps.setOnClickListener { showWhitelistDialog() }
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
