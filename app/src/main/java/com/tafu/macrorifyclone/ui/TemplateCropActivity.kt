package com.tafu.macrorifyclone.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.os.Bundle
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.tafu.macrorifyclone.engine.ImageDetector
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.min

/** ตัวส่ง bitmap ข้าม activity โดยไม่ผ่าน intent (bitmap ใหญ่เกิน parcel limit) */
object BitmapHolder {
    var bitmap: Bitmap? = null
}

class CropView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : View(context, attrs) {

    var bitmap: Bitmap? = null
        set(v) { field = v; invalidate() }

    private var startX = 0f; private var startY = 0f
    private var endX = 0f; private var endY = 0f
    private var hasRect = false

    private val dimPaint = Paint().apply { color = Color.argb(120, 0, 0, 0) }
    private val rectPaint = Paint().apply {
        style = Paint.Style.STROKE; strokeWidth = 4f; color = Color.rgb(0, 255, 120)
    }

    private fun scale(): Float {
        val b = bitmap ?: return 1f
        return min(width.toFloat() / b.width, height.toFloat() / b.height)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val b = bitmap ?: return
        val s = scale()
        canvas.save()
        canvas.scale(s, s)
        canvas.drawBitmap(b, 0f, 0f, null)
        canvas.restore()
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), dimPaint)
        if (hasRect) {
            val r = RectF(min(startX, endX), min(startY, endY), max(startX, endX), max(startY, endY))
            // โชว์ภาพจริงเฉพาะในกรอบ
            canvas.save()
            canvas.clipRect(r)
            canvas.scale(s, s)
            canvas.drawBitmap(b, 0f, 0f, null)
            canvas.restore()
            canvas.drawRect(r, rectPaint)
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                startX = event.x; startY = event.y
                endX = event.x; endY = event.y
                hasRect = true
            }
            MotionEvent.ACTION_MOVE -> { endX = event.x; endY = event.y }
        }
        invalidate()
        return true
    }

    /** @return ส่วนของ bitmap ที่อยู่ในกรอบ (พิกัดแปลงกลับเป็นสเกลภาพจริง) */
    fun cropped(): Bitmap? {
        val b = bitmap ?: return null
        if (!hasRect) return null
        val s = scale()
        val l = (min(startX, endX) / s).toInt().coerceIn(0, b.width - 1)
        val t = (min(startY, endY) / s).toInt().coerceIn(0, b.height - 1)
        val r = (max(startX, endX) / s).toInt().coerceIn(l + 1, b.width)
        val bo = (max(startY, endY) / s).toInt().coerceIn(t + 1, b.height)
        if (r - l < 8 || bo - t < 8) return null
        return Bitmap.createBitmap(b, l, t, r - l, bo - t)
    }
}

class TemplateCropActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val src = BitmapHolder.bitmap
        if (src == null) {
            Toast.makeText(this, "ไม่มีภาพหน้าจอ — เปิด Screen Capture แล้วกด 📷 จากปุ่มลอย", Toast.LENGTH_LONG).show()
            finish(); return
        }

        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val cropView = CropView(this).apply { bitmap = src }
        val nameInput = EditText(this).apply { hint = "ชื่อ template (a-z, 0-9, _)" }
        val saveBtn = Button(this).apply { text = "บันทึก Template" }

        root.addView(cropView, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        root.addView(nameInput)
        root.addView(saveBtn)
        setContentView(root)

        saveBtn.setOnClickListener {
            val name = nameInput.text.toString().trim()
                .replace(Regex("[^A-Za-z0-9_-]"), "_")
            if (name.isEmpty()) {
                Toast.makeText(this, "ตั้งชื่อก่อน", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val crop = cropView.cropped()
            if (crop == null) {
                Toast.makeText(this, "ลากกรอบเลือกพื้นที่ก่อน (อย่างน้อย 8x8 px)", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val f = File(ImageDetector.templatesDir(this), "$name.png")
            FileOutputStream(f).use { crop.compress(Bitmap.CompressFormat.PNG, 100, it) }
            Toast.makeText(this, "บันทึก template: $name", Toast.LENGTH_LONG).show()
            BitmapHolder.bitmap = null
            finish()
        }
    }
}
