package com.tafu.macrorifyclone.store

import android.content.Context
import com.tafu.macrorifyclone.model.Macro
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** Phase 12a: เก็บ macro เป็นไฟล์ JSON ใน internal storage */
object MacroRepository {

    private fun dir(ctx: Context): File = File(ctx.filesDir, "macros").apply { mkdirs() }

    fun list(ctx: Context): List<String> =
        dir(ctx).listFiles { f -> f.extension == "json" }
            ?.map { it.nameWithoutExtension }?.sorted() ?: emptyList()

    fun save(ctx: Context, macro: Macro) {
        File(dir(ctx), "${sanitize(macro.name)}.json")
            .writeText(macro.toJson().toString(2))
    }

    fun load(ctx: Context, name: String): Macro? {
        val f = File(dir(ctx), "${sanitize(name)}.json")
        if (!f.exists()) return null
        return runCatching { Macro.fromJson(JSONObject(f.readText())) }.getOrNull()
    }

    fun delete(ctx: Context, name: String): Boolean =
        File(dir(ctx), "${sanitize(name)}.json").delete()

    fun exportJson(ctx: Context, name: String): String? =
        load(ctx, name)?.toJson()?.toString(2)

    /** @return ชื่อ macro ที่ import สำเร็จ หรือ null */
    fun importJson(ctx: Context, json: String): String? = runCatching {
        val m = Macro.fromJson(JSONObject(json))
        save(ctx, m); m.name
    }.getOrNull()

    private fun sanitize(name: String) = name.replace(Regex("[^A-Za-z0-9ก-๙_.-]"), "_")

    // active macro ที่ปุ่มลอย ▶ จะเล่น
    private const val PREFS = "macro_prefs"
    private const val KEY_ACTIVE = "active_macro"

    fun setActive(ctx: Context, name: String) =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_ACTIVE, name).apply()

    fun getActive(ctx: Context): String? =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_ACTIVE, null)
}

/**
 * Phase 12b: Macro Store ออนไลน์แบบเบา — ใช้ GitHub repo เป็น backend
 * โครงสร้าง: วางไฟล์ store/index.json ใน repo สาธารณะ รูปแบบ:
 *   [{"name": "my_macro", "url": "https://raw.githubusercontent.com/<user>/<repo>/main/store/my_macro.json"}]
 * แล้ววางไฟล์ macro JSON แต่ละตัวคู่กัน — upload ผ่าน git push ปกติ
 */
object OnlineStore {

    data class Entry(val name: String, val url: String)

    /** ต้องเรียกจาก Dispatchers.IO */
    fun fetchIndex(indexUrl: String): List<Entry> {
        val text = httpGet(indexUrl) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(text)
            (0 until arr.length()).map {
                val o = arr.getJSONObject(it)
                Entry(o.getString("name"), o.getString("url"))
            }
        }.getOrElse { emptyList() }
    }

    /** ต้องเรียกจาก Dispatchers.IO — @return ชื่อ macro ที่ติดตั้ง หรือ null */
    fun download(ctx: Context, entry: Entry): String? {
        val json = httpGet(entry.url) ?: return null
        return MacroRepository.importJson(ctx, json)
    }

    private fun httpGet(url: String): String? = runCatching {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 10_000
        conn.readTimeout = 10_000
        conn.inputStream.bufferedReader().use { it.readText() }
    }.getOrNull()
}
