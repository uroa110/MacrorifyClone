package com.tafu.macrorifyclone.engine

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Point
import android.graphics.Rect
import org.opencv.android.OpenCVLoader
import org.opencv.android.Utils
import org.opencv.core.Core
import org.opencv.core.Mat
import org.opencv.imgproc.Imgproc
import java.io.File

/**
 * Phase 9: Template matching ด้วย OpenCV (TM_CCOEFF_NORMED)
 * ข้อจำกัด v1: ไม่มี auto-scaling — template ต้องถูก capture จากความละเอียดจอเดียวกับตอนรัน
 */
object ImageDetector {

    @Volatile private var inited = false

    @Synchronized
    private fun ensureInit(): Boolean {
        if (!inited) inited = OpenCVLoader.initLocal()
        return inited
    }

    fun templatesDir(ctx: Context): File =
        File(ctx.filesDir, "templates").apply { mkdirs() }

    fun listTemplates(ctx: Context): List<String> =
        templatesDir(ctx).listFiles { f -> f.extension == "png" }
            ?.map { it.nameWithoutExtension } ?: emptyList()

    /**
     * @return จุดกึ่งกลางของ match ที่ดีที่สุด หรือ null ถ้าไม่เจอ/ความมั่นใจต่ำกว่า threshold
     */
    fun find(
        ctx: Context,
        templateName: String,
        minConfidence: Double = 0.8,
        region: Rect? = null
    ): Point? {
        if (!ensureInit()) return null
        val frame = ScreenCaptureServiceBridge.frame() ?: return null
        val tplFile = File(templatesDir(ctx), "$templateName.png")
        if (!tplFile.exists()) return null
        val tplBmp = BitmapFactory.decodeFile(tplFile.absolutePath) ?: return null

        val srcMat = Mat()
        Utils.bitmapToMat(frame, srcMat)

        var offX = 0
        var offY = 0
        val searchMat = if (region != null) {
            val r = Rect(
                region.left.coerceIn(0, srcMat.cols() - 1),
                region.top.coerceIn(0, srcMat.rows() - 1),
                region.right.coerceIn(1, srcMat.cols()),
                region.bottom.coerceIn(1, srcMat.rows())
            )
            offX = r.left; offY = r.top
            srcMat.submat(r.top, r.bottom, r.left, r.right)
        } else srcMat

        val tplMat = Mat()
        Utils.bitmapToMat(tplBmp, tplMat)

        val srcGray = Mat(); val tplGray = Mat()
        Imgproc.cvtColor(searchMat, srcGray, Imgproc.COLOR_RGBA2GRAY)
        Imgproc.cvtColor(tplMat, tplGray, Imgproc.COLOR_RGBA2GRAY)

        if (tplGray.cols() > srcGray.cols() || tplGray.rows() > srcGray.rows()) return null

        val result = Mat()
        Imgproc.matchTemplate(srcGray, tplGray, result, Imgproc.TM_CCOEFF_NORMED)
        val mm = Core.minMaxLoc(result)

        return if (mm.maxVal >= minConfidence) {
            Point(
                offX + mm.maxLoc.x.toInt() + tplGray.cols() / 2,
                offY + mm.maxLoc.y.toInt() + tplGray.rows() / 2
            )
        } else null
    }
}

/** ตัวกลางกัน circular import ระหว่าง engine กับ service package */
object ScreenCaptureServiceBridge {
    fun frame() = com.tafu.macrorifyclone.service.ScreenCaptureService.grabFrame()
}
