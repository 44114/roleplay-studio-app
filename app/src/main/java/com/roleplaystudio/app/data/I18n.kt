package com.roleplaystudio.app.data

import android.content.Context
import org.json.JSONObject
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * The UI language follows the system (including Android's per-app language).
 * The web app's 11 translated JSON bundles are bundled as assets; Simplified
 * Chinese is the source language and therefore needs no bundle.
 */
object I18n {
    private const val SOURCE_CODE = "zh-CN"
    private const val FALLBACK_CODE = "en"

    private var selectedCode = SOURCE_CODE
    private var english: Map<String, String> = emptyMap()
    private var translations: Map<String, String> = emptyMap()
    private var appContext: Context? = null
    private var appLocale: Locale = Locale.SIMPLIFIED_CHINESE

    var isRtl: Boolean = false
        private set

    val languageCode: String
        get() = selectedCode

    fun init(context: Context) {
        appContext = context.applicationContext
        val locale = appContext!!.resources.configuration.locales[0]
        selectedCode = pickCode(locale)
        appLocale = localeForCode(selectedCode)
        isRtl = selectedCode == "ar"
        english = loadBundle("en")
        translations = if (selectedCode == SOURCE_CODE) emptyMap() else loadBundle(selectedCode)
    }

    private fun pickCode(locale: Locale): String {
        return when (locale.language.lowercase(Locale.ROOT)) {
            "zh" -> {
                val script = locale.script
                val country = locale.country.uppercase(Locale.ROOT)
                if (
                    script.equals("Hant", ignoreCase = true) ||
                    (script.isEmpty() && country in setOf("TW", "HK", "MO"))
                ) {
                    "zh-TW"
                } else {
                    SOURCE_CODE
                }
            }
            "en" -> "en"
            "es" -> "es"
            "fr" -> "fr"
            "de" -> "de"
            "pt" -> "pt"
            "ru" -> "ru"
            "ja" -> "ja"
            "ko" -> "ko"
            "ar" -> "ar"
            "hi" -> "hi"
            else -> FALLBACK_CODE
        }
    }

    private fun localeForCode(code: String): Locale = when (code) {
        "zh-CN" -> Locale.SIMPLIFIED_CHINESE
        "zh-TW" -> Locale.TRADITIONAL_CHINESE
        else -> Locale.forLanguageTag(code)
    }

    private fun loadBundle(code: String): Map<String, String> {
        val context = appContext ?: return emptyMap()
        return try {
            context.assets.open("locales/$code.json").bufferedReader(Charsets.UTF_8).use { reader ->
                val json = JSONObject(reader.readText())
                buildMap {
                    val keys = json.keys()
                    while (keys.hasNext()) {
                        val key = keys.next()
                        put(key, json.optString(key))
                    }
                }
            }
        } catch (_: Throwable) {
            emptyMap()
        }
    }

    fun t(source: String, params: Map<String, Any?> = emptyMap()): String {
        val template = when {
            selectedCode == SOURCE_CODE -> source
            translations[source] != null -> translations.getValue(source)
            english[source] != null -> english.getValue(source)
            else -> source
        }
        if (params.isEmpty()) return template
        var out = template
        for ((key, value) in params) {
            out = out.replace("{$key}", value?.toString() ?: "")
        }
        return out
    }

    fun t(source: String, vararg params: Pair<String, Any?>): String {
        if (params.isEmpty()) return t(source)
        return t(source, params.toMap())
    }

    /** Translate a known server-style message when it has no placeholders. */
    fun tOrNull(source: String): String? {
        if (selectedCode == SOURCE_CODE) return source
        return translations[source] ?: english[source]
    }

    fun formatUiDate(iso: String): String {
        val instant = parseInstantOrNull(iso) ?: return ""
        return DateTimeFormatter.ofPattern("MM-dd HH:mm", appLocale)
            .withZone(ZoneId.systemDefault())
            .format(instant)
    }

    fun formatExportDate(iso: String): String {
        val instant = parseInstantOrNull(iso) ?: Instant.now()
        return DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss", appLocale)
            .withZone(ZoneId.systemDefault())
            .format(instant)
    }

    fun nowIso(): String = Instant.now().toString()

    fun parseInstantOrNull(iso: String): Instant? = try {
        Instant.parse(iso)
    } catch (_: Throwable) {
        null
    }

    fun formatNumber(value: Int): String =
        java.text.NumberFormat.getIntegerInstance(appLocale).format(value)
}
