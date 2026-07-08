package com.tafu.macrorifyclone.engine

import android.graphics.Point
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.tasks.await

/**
 * Phase 10: Text Recognition ผ่าน ML Kit (on-device)
 * ⚠️ ข้อจำกัดสำคัญ: model นี้รองรับ Latin script เท่านั้น — อ่านภาษาไทยไม่ได้
 * ถ้าต้องการไทยจริงต้องเปลี่ยนไปใช้ Tesseract4Android + tha.traineddata (Phase ต่อยอด)
 */
object TextDetector {

    private val client by lazy {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }

    /** @return จุดกึ่งกลางของบรรทัดแรกที่มีข้อความนี้ หรือ null ถ้าไม่เจอ */
    suspend fun find(text: String): Point? {
        val frame = ScreenCaptureServiceBridge.frame() ?: return null
        val result = client.process(InputImage.fromBitmap(frame, 0)).await()
        for (block in result.textBlocks) {
            for (line in block.lines) {
                if (line.text.contains(text, ignoreCase = true)) {
                    val box = line.boundingBox ?: continue
                    return Point(box.centerX(), box.centerY())
                }
            }
        }
        return null
    }
}
