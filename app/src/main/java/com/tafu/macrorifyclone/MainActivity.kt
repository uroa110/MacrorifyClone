package com.tafu.macrorifyclone

import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.text.TextUtils
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.tafu.macrorifyclone.databinding.ActivityMainBinding
import com.tafu.macrorifyclone.service.ClickAccessibilityService
import com.tafu.macrorifyclone.service.OverlayService
import com.tafu.macrorifyclone.service.ScreenCaptureService
import com.tafu.macrorifyclone.ui.MacroListActivity
import com.tafu.macrorifyclone.ui.ScriptEditorActivity

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    private val captureLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK && result.data != null) {
            val i = Intent(this, ScreenCaptureService::class.java)
                .putExtra(ScreenCaptureService.EXTRA_RESULT_CODE, result.resultCode)
                .putExtra(ScreenCaptureService.EXTRA_RESULT_DATA, result.data)
            ContextCompat.startForegroundService(this, i)
        }
        updateStatus()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnEnableAccessibility.setOnClickListener {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }
        binding.btnEnableOverlay.setOnClickListener {
            if (!Settings.canDrawOverlays(this)) {
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")))
            }
        }
        binding.btnScreenCapture.setOnClickListener {
            val mgr = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            captureLauncher.launch(mgr.createScreenCaptureIntent())
        }
        binding.btnStartOverlay.setOnClickListener {
            when {
                !isAccessibilityServiceEnabled() ->
                    binding.tvStatus.text = "สถานะ: ยังไม่ได้เปิด Accessibility Service (ขั้นที่ 1)"
                !Settings.canDrawOverlays(this) ->
                    binding.tvStatus.text = "สถานะ: ยังไม่ได้อนุญาต Overlay (ขั้นที่ 2)"
                else -> {
                    ContextCompat.startForegroundService(this, Intent(this, OverlayService::class.java))
                    binding.tvStatus.text = "สถานะ: ปุ่มลอยเริ่มทำงานแล้ว ✅"
                }
            }
        }
        binding.btnMacroList.setOnClickListener {
            startActivity(Intent(this, MacroListActivity::class.java))
        }
        binding.btnScriptEditor.setOnClickListener {
            startActivity(Intent(this, ScriptEditorActivity::class.java))
        }
    }

    override fun onResume() {
        super.onResume()
        updateStatus()
    }

    private fun updateStatus() {
        val a11y = if (isAccessibilityServiceEnabled()) "✅" else "❌"
        val overlay = if (Settings.canDrawOverlays(this)) "✅" else "❌"
        val capture = if (ScreenCaptureService.running) "✅" else "❌"
        binding.tvStatus.text =
            "Accessibility $a11y   Overlay $overlay   Capture $capture\n" +
            "(Capture จำเป็นเฉพาะฟีเจอร์ Image/Text detection)"
    }

    private fun isAccessibilityServiceEnabled(): Boolean {
        val expected = "$packageName/${ClickAccessibilityService::class.java.canonicalName}"
        val enabled = Settings.Secure.getString(
            contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
        val splitter = TextUtils.SimpleStringSplitter(':')
        splitter.setString(enabled)
        while (splitter.hasNext()) {
            if (splitter.next().equals(expected, ignoreCase = true)) return true
        }
        return false
    }
}
