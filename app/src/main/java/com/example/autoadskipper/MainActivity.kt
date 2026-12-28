package com.example.autoadskipper

import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.provider.Settings
import android.text.TextUtils
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.autoadskipper.databinding.ActivityMainBinding

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var prefs: AppPreferences

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        prefs = AppPreferences(this)

        binding.btnPowerContainer.setOnClickListener {
            if (!isAccessibilityServiceEnabled()) {
                val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                startActivity(intent)
                Toast.makeText(this, getString(R.string.toast_enable_service), Toast.LENGTH_LONG).show()
            } else {
                prefs.isServiceEnabled = !prefs.isServiceEnabled
                updatePowerButtonState()
            }
        }

        binding.btnSettings.setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }
    }

    override fun onResume() {
        super.onResume()
        updatePowerButtonState()
        binding.tvSkippedCount.text = prefs.skippedCount.toString()
    }

    private fun updatePowerButtonState() {
        val isServiceOn = isAccessibilityServiceEnabled() && prefs.isServiceEnabled

        if (isServiceOn) {
            binding.tvPowerStatus.text = getString(R.string.status_skip_ads)
            binding.tvSubStatus.text = getString(R.string.status_active)
            binding.tvSubStatus.setTextColor(Color.parseColor("#00E676"))

            val drawable = binding.btnPowerContainer.background as GradientDrawable
            drawable.setStroke(8, Color.parseColor("#00E676"))
            binding.ivPowerIcon.setColorFilter(Color.parseColor("#00E676"))
        } else {
            binding.tvPowerStatus.text = getString(R.string.status_off)
            binding.tvSubStatus.text = getString(R.string.status_tap_to_enable)
            binding.tvSubStatus.setTextColor(Color.parseColor("#8E8E93"))

            val drawable = binding.btnPowerContainer.background as GradientDrawable
            drawable.setStroke(4, Color.parseColor("#30303F"))
            binding.ivPowerIcon.setColorFilter(Color.parseColor("#8E8E93"))
        }
    }

    private fun isAccessibilityServiceEnabled(): Boolean {
        val expectedComponentName = "${packageName}/${AdSkipperService::class.java.canonicalName}"
        val enabledServicesSetting = Settings.Secure.getString(
            contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false

        val colonSplitter = TextUtils.SimpleStringSplitter(':')
        colonSplitter.setString(enabledServicesSetting)

        while (colonSplitter.hasNext()) {
            val componentName = colonSplitter.next()
            if (componentName.equals(expectedComponentName, ignoreCase = true)) {
                return true
            }
        }
        return false
    }
}
