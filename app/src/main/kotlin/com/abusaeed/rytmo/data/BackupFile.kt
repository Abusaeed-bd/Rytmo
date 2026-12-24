package com.abusaeed.rytmo.data

import android.util.Base64
import com.abusaeed.rytmo.domain.RawCodec
import com.abusaeed.rytmo.domain.keeping
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import org.json.JSONArray
import org.json.JSONObject

/** One file with everything Rytmo has saved, for the user to keep wherever they like. */
object BackupFile {
    private const val FORMAT = 1

    suspend fun write(out: OutputStream, database: RytmoDatabase, settings: Settings) {
        val days = database.days()
        val notes = database.notes()
        val root = JSONObject().put("app", "rytmo").put("format", FORMAT)

        root.put("daily", array(days.all()) { d ->
            JSONObject()
                .put("date", d.date).put("asleepMin", d.asleepMin).put("inBedMin", d.inBedMin)
                .put("awakeMin", d.awakeMin).put("deepMin", d.deepMin).put("remMin", d.remMin)
                .put("lightMin", d.lightMin).put("bedTime", d.bedTime).put("wakeTime", d.wakeTime)
                .put("hrvMs", d.hrvMs).put("sleepHr", d.sleepHr).put("spo2", d.spo2).put("steps", d.steps)
                .put("activeKcal", d.activeKcal).put("sleepSource", d.sleepSource)
                .put("stepsSource", d.stepsSource).put("load", d.load)
        })
        root.put("raw", array(days.raw()) {
            JSONObject().put("date", it.date).put("data", Base64.encodeToString(it.data, Base64.NO_WRAP))
        })
        root.put("journal", array(notes.journal()) { JSONObject().put("date", it.date).put("tag", it.tag) })
        root.put("logs", array(notes.logs()) {
            JSONObject().put("time", it.time).put("type", it.type).put("value", it.value).put("note", it.note)
        })
        root.put("feedback", array(notes.feedback()) {
            JSONObject().put("date", it.date).put("advice", it.advice).put("helpful", it.helpful)
        })
        root.put(
            "settings",
            JSONObject().put("age", settings.age).put("sleepNeed", settings.sleepNeedMin)
                .put("wakeAt", settings.wakeAt).put("cycle", settings.trackCycle),
        )
        GZIPOutputStream(out).bufferedWriter().use { it.write(root.toString()) }
    }

    /** Adds what is in the file to what is already saved. Nothing saved is removed. */
    suspend fun read(input: InputStream, database: RytmoDatabase, settings: Settings): Int {
        val root = JSONObject(GZIPInputStream(input).bufferedReader().use { it.readText() })
        require(root.optString("app") == "rytmo" && root.optInt("format") == FORMAT) { "Not a Rytmo backup" }
        val days = database.days()
        val notes = database.notes()

        val current = days.all().associateBy { it.date }
        val rows = objects(root, "daily").map { o ->
            fun int(key: String) = if (o.isNull(key)) null else o.getInt(key)
            fun long(key: String) = if (o.isNull(key)) null else o.getLong(key)
            fun double(key: String) = if (o.isNull(key)) null else o.getDouble(key)
            fun text(key: String) = if (o.isNull(key)) null else o.getString(key)
            val filed = DayEntity(
                o.getString("date"), int("asleepMin"), int("inBedMin"), int("awakeMin"), int("deepMin"),
                int("remMin"), int("lightMin"), long("bedTime"), long("wakeTime"), double("hrvMs"),
                double("sleepHr"), double("spo2"), long("steps"), double("activeKcal"),
                text("sleepSource"), text("stepsSource"), double("load"),
            ).toDomain()
            (current[filed.date.toString()]?.toDomain()?.keeping(filed) ?: filed).toEntity()
        }
        days.insert(rows)

        objects(root, "raw").forEach {
            val date = it.getString("date")
            val filed = RawCodec.decode(Base64.decode(it.getString("data"), Base64.NO_WRAP))
            val saved = days.raw(date)?.let { row -> RawCodec.decode(row.data) }
            val merged = if (saved == null) filed else filed.plus(saved)
            days.insertRaw(RawEntity(date, RawCodec.encode(merged)))
        }
        objects(root, "journal").forEach { notes.tick(JournalEntity(it.getString("date"), it.getString("tag"))) }
        val known = notes.logs().map { Triple(it.time, it.type, it.value) }.toSet()
        objects(root, "logs").forEach {
            val row = LogEntity(
                time = it.getLong("time"), type = it.getString("type"),
                value = it.getDouble("value"), note = it.getString("note"),
            )
            if (Triple(row.time, row.type, row.value) !in known) notes.add(row)
        }
        objects(root, "feedback").forEach {
            notes.rate(FeedbackEntity(it.getString("date"), it.getString("advice"), it.getBoolean("helpful")))
        }
        root.optJSONObject("settings")?.let {
            if (settings.age == 0) {
                settings.age = it.optInt("age")
                settings.sleepNeedMin = it.optInt("sleepNeed", 480)
                settings.wakeAt = it.optInt("wakeAt", 420)
                settings.trackCycle = it.optBoolean("cycle")
            }
        }
        return rows.size
    }

    private fun <T> array(items: List<T>, convert: (T) -> JSONObject) =
        JSONArray().apply { items.forEach { put(convert(it)) } }

    private fun objects(root: JSONObject, key: String): List<JSONObject> {
        val array = root.optJSONArray(key) ?: return emptyList()
        return (0 until array.length()).map { array.getJSONObject(it) }
    }
}
