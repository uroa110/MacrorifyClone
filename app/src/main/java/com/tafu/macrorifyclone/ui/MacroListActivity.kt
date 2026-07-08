package com.tafu.macrorifyclone.ui

import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.tafu.macrorifyclone.service.RecordService
import com.tafu.macrorifyclone.store.MacroRepository
import com.tafu.macrorifyclone.store.OnlineStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MacroListActivity : AppCompatActivity() {

    private lateinit var listContainer: LinearLayout
    private val ioScope = CoroutineScope(Dispatchers.Main)

    private val importLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
            uri ?: return@registerForActivityResult
            val json = contentResolver.openInputStream(uri)
                ?.bufferedReader()?.use { it.readText() }
            val name = json?.let { MacroRepository.importJson(this, it) }
            Toast.makeText(this,
                if (name != null) "Import สำเร็จ: $name" else "ไฟล์ไม่ใช่ macro JSON ที่ถูกต้อง",
                Toast.LENGTH_LONG).show()
            refresh()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 24, 24, 24)
        }
        val topRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        topRow.addView(Button(this).apply {
            text = "⏺ บันทึกใหม่"
            setOnClickListener {
                ContextCompat.startForegroundService(
                    this@MacroListActivity, Intent(this@MacroListActivity, RecordService::class.java))
                moveTaskToBack(true)
            }
        })
        topRow.addView(Button(this).apply {
            text = "Import"
            setOnClickListener { importLauncher.launch(arrayOf("application/json", "text/*")) }
        })
        topRow.addView(Button(this).apply {
            text = "Store"
            setOnClickListener { openStoreDialog() }
        })
        root.addView(topRow)

        listContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(ScrollView(this).apply { addView(listContainer) },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        setContentView(root)
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun refresh() {
        listContainer.removeAllViews()
        val active = MacroRepository.getActive(this)
        val names = MacroRepository.list(this)
        if (names.isEmpty()) {
            listContainer.addView(TextView(this).apply {
                text = "ยังไม่มี macro — กด ⏺ บันทึกใหม่ หรือสร้างจาก Script Editor"
                setPadding(0, 40, 0, 0)
            })
            return
        }
        names.forEach { name ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, 16, 0, 16)
            }
            row.addView(TextView(this).apply {
                text = if (name == active) "▶ $name (active)" else name
                textSize = 16f
            }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            row.addView(Button(this).apply {
                text = "ใช้"
                setOnClickListener {
                    MacroRepository.setActive(this@MacroListActivity, name)
                    Toast.makeText(this@MacroListActivity,
                        "ตั้ง active แล้ว — กด ▶ ที่ปุ่มลอยเพื่อเล่น", Toast.LENGTH_SHORT).show()
                    refresh()
                }
            })
            row.addView(Button(this).apply {
                text = "ลบ"
                setOnClickListener {
                    AlertDialog.Builder(this@MacroListActivity)
                        .setMessage("ลบ '$name'?")
                        .setPositiveButton("ลบ") { _, _ ->
                            MacroRepository.delete(this@MacroListActivity, name); refresh()
                        }
                        .setNegativeButton("ยกเลิก", null).show()
                }
            })
            listContainer.addView(row)
        }
    }

    private fun openStoreDialog() {
        val input = EditText(this).apply {
            hint = "URL ของ store index.json"
            setText("https://raw.githubusercontent.com/uroa110/MacrorifyClone/main/store/index.json")
        }
        AlertDialog.Builder(this)
            .setTitle("Macro Store")
            .setView(input)
            .setPositiveButton("โหลดรายการ") { _, _ -> fetchStore(input.text.toString().trim()) }
            .setNegativeButton("ยกเลิก", null)
            .show()
    }

    private fun fetchStore(url: String) {
        ioScope.launch {
            val entries = withContext(Dispatchers.IO) { OnlineStore.fetchIndex(url) }
            if (entries.isEmpty()) {
                Toast.makeText(this@MacroListActivity,
                    "โหลด index ไม่ได้ หรือรายการว่าง", Toast.LENGTH_LONG).show()
                return@launch
            }
            AlertDialog.Builder(this@MacroListActivity)
                .setTitle("เลือก macro ที่จะติดตั้ง")
                .setItems(entries.map { it.name }.toTypedArray()) { _, which ->
                    ioScope.launch {
                        val installed = withContext(Dispatchers.IO) {
                            OnlineStore.download(this@MacroListActivity, entries[which])
                        }
                        Toast.makeText(this@MacroListActivity,
                            if (installed != null) "ติดตั้งแล้ว: $installed" else "ดาวน์โหลดล้มเหลว",
                            Toast.LENGTH_LONG).show()
                        refresh()
                    }
                }.show()
        }
    }
}
