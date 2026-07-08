package com.tafu.macrorifyclone

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.TextUtils
import androidx.appcompat.app.AppCompatActivity
import com.tafu.macrorifyclone.databinding.ActivityMainBinding
import com.tafu.macrorifyclone.service.ClickAccessibilityService
import com.tafu.macrorifyclone.service.OverlayService

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnEnableAccessibility.setOnClickListener {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }

        binding.btnEnableOverlay.setOnClickListener {
            if (!Settings.canDrawOverlays(this)) {
                val intent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
                startActivity(intent)
            }
        }

        binding.btnStartOverlay.setOnClickListener {
            if (!isAccessibilityServiceEnabled()) {
                binding.tvStatus.text = "สถานะ: ยังไม่ได้เปิด Accessibility Service (ขั้นที่ 1)"
                return@setOnClickListener
            }
            if (!Settings.canDrawOverlays(this)) {
                binding.tvStatus.text = "สถานะ: ยังไม่ได้อนุญาต Overlay (ขั้นที่ 2)"
                return@setOnClickListener
            }
            androidx.core.content.ContextCompat.startForegroundService(
                this, Intent(this, OverlayService::class.java)
            )
            binding.tvStatus.text = "สถานะ: ปุ่มลอยเริ่มทำงานแล้ว ✅"
        }
    }

    override fun onResume() {
        super.onResume()
        updateStatus()
    }

    private fun updateStatus() {
        val a11yOk = isAccessibilityServiceEnabled()
        val overlayOk = Settings.canDrawOverlays(this)
        binding.tvStatus.text = when {
            !a11yOk -> "สถานะ: รอเปิด Accessibility Service"
            !overlayOk -> "สถานะ: รออนุญาต Overlay"
            else -> "สถานะ: พร้อมกดเริ่มปุ่มลอย"
        }
    }

    /**
     * เช็คว่า service ของเราถูกเปิดใน system settings จริง (ไม่ใช่แค่เช็ค instance != null
     * เพราะ instance จะเป็น null จนกว่า onServiceConnected จะถูกเรียก)
     */
    private fun isAccessibilityServiceEnabled(): Boolean {
        val expectedComponent = "$packageName/${ClickAccessibilityService::class.java.canonicalName}"
        val enabledServices = Settings.Secure.getString(
            contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        val splitter = TextUtils.SimpleStringSplitter(':')
        splitter.setString(enabledServices)
        while (splitter.hasNext()) {
            if (splitter.next().equals(expectedComponent, ignoreCase = true)) return true
        }
        return false
    }
}
