package com.tafu.macrorifyclone.ui

import android.app.AlertDialog
import android.graphics.Typeface
import android.os.Bundle
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.tafu.macrorifyclone.model.Macro
import com.tafu.macrorifyclone.store.MacroRepository

class ScriptEditorActivity : AppCompatActivity() {

    private val sample = """
        # MacroScript ตัวอย่าง — วนหา template แล้วแตะ
        var i = 0
        while (i < 10) {
          if (clickImage("my_button")) {
            log("เจอปุ่ม แตะแล้ว x=" + lastX + " y=" + lastY)
            wait(1000)
          } else {
            log("ไม่เจอ รอ 2 วิ")
            wait(2000)
          }
          i = i + 1
        }
    """.trimIndent()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 24, 24, 24)
        }
        val editor = EditText(this).apply {
            typeface = Typeface.MONOSPACE
            textSize = 13f
            gravity = android.view.Gravity.TOP
            setHorizontallyScrolling(true)
            hint = "เขียน MacroScript ที่นี่…"
        }
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        row.addView(Button(this).apply {
            text = "ใส่ตัวอย่าง"
            setOnClickListener { editor.setText(sample) }
        })
        row.addView(Button(this).apply {
            text = "บันทึกเป็น Macro"
            setOnClickListener {
                val code = editor.text.toString()
                if (code.isBlank()) {
                    Toast.makeText(this@ScriptEditorActivity, "ยังไม่มีโค้ด", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                val nameInput = EditText(this@ScriptEditorActivity).apply { hint = "ชื่อ macro" }
                AlertDialog.Builder(this@ScriptEditorActivity)
                    .setTitle("บันทึกสคริปต์")
                    .setView(nameInput)
                    .setPositiveButton("บันทึก") { _, _ ->
                        val name = nameInput.text.toString().trim().ifEmpty { "script_${System.currentTimeMillis() / 1000}" }
                        MacroRepository.save(this@ScriptEditorActivity,
                            Macro(name = name, script = code, loopCount = 1))
                        MacroRepository.setActive(this@ScriptEditorActivity, name)
                        Toast.makeText(this@ScriptEditorActivity,
                            "บันทึกและตั้ง active แล้ว — กด ▶ ที่ปุ่มลอยเพื่อรัน", Toast.LENGTH_LONG).show()
                    }
                    .setNegativeButton("ยกเลิก", null).show()
            }
        })
        root.addView(row)
        root.addView(editor, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        setContentView(root)
    }
}
