package com.jnet.snappyedit.core

import android.content.Context
import android.content.SharedPreferences
import com.jnet.snappyedit.model.Defaults
import com.jnet.snappyedit.model.FilterSettings
import com.jnet.snappyedit.model.FrameSettings
import com.jnet.snappyedit.model.GeometrySettings
import com.jnet.snappyedit.model.OverlayItem
import com.jnet.snappyedit.model.OverlayKind
import com.jnet.snappyedit.model.Profile
import com.jnet.snappyedit.model.RecolorSettings
import com.jnet.snappyedit.model.SlideshowSettings
import com.jnet.snappyedit.model.VideoSettings
import com.jnet.snappyedit.model.WatermarkSettings
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * Persistent "last used" settings and named profiles.
 *
 * Every option used in the editors is stored here as soon as it changes, so the app restores the
 * previous session's values. Named profiles capture the whole set of defaults and can be applied
 * to restore them later.
 */
object SettingsStore {
    private const val PREFS_NAME = "snappy_settings"
    private const val KEY_FILTER = "filter"
    private const val KEY_GEOMETRY = "geometry"
    private const val KEY_RECOLOR = "recolor"
    private const val KEY_TEXT_TPL = "text_template"
    private const val KEY_EMOJI_TPL = "emoji_template"
    private const val KEY_STICKER_TPL = "sticker_template"
    private const val KEY_IMAGE_TPL = "image_template"
    private const val KEY_SLIDESHOW = "slideshow"
    private const val KEY_VIDEO = "video"
    private const val KEY_FRAME = "frame"
    private const val KEY_WATERMARK = "watermark"
    private const val KEY_PROFILES = "profiles"

    private lateinit var prefs: SharedPreferences

    private var filterCache: FilterSettings? = null
    private var geometryCache: GeometrySettings? = null
    private var recolorCache: RecolorSettings? = null
    private var textCache: OverlayItem? = null
    private var emojiCache: OverlayItem? = null
    private var stickerCache: OverlayItem? = null
    private var imageCache: OverlayItem? = null
    private var slideshowCache: SlideshowSettings? = null
    private var videoCache: VideoSettings? = null
    private var frameCache: FrameSettings? = null
    private var watermarkCache: WatermarkSettings? = null

    fun init(context: Context) {
        if (::prefs.isInitialized) return
        prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        Diag.info(ErrorCodes.PREF_LOAD, "SettingsStore", "Settings store ready")
    }

    private fun ensureInit() {
        if (!::prefs.isInitialized) {
            Diag.warn(ErrorCodes.PREF_LOAD, "SettingsStore", "SettingsStore used before init")
        }
    }

    fun newId(prefix: String = "ov"): String = "$prefix-${UUID.randomUUID().toString().take(8)}"

    // ----- filter -----
    fun loadFilter(): FilterSettings {
        filterCache?.let { return it }
        ensureInit()
        val value = Diag.guard(ErrorCodes.PREF_LOAD, "SettingsStore", FilterSettings()) {
            val raw = prefs.getString(KEY_FILTER, null)
            if (raw.isNullOrBlank()) FilterSettings()
            else FilterSettings.fromJson(JSONObject(raw))
        }
        filterCache = value
        return value
    }

    fun saveFilter(settings: FilterSettings) {
        filterCache = settings
        ensureInit()
        try {
            prefs.edit().putString(KEY_FILTER, settings.toJson().toString()).apply()
        } catch (t: Throwable) {
            Diag.error(ErrorCodes.PREF_SAVE, "SettingsStore", "Unable to save filter settings", t)
        }
    }

    // ----- geometry (crop / rotate preferences) -----
    fun loadGeometry(): GeometrySettings {
        geometryCache?.let { return it }
        ensureInit()
        val value = Diag.guard(ErrorCodes.PREF_LOAD, "SettingsStore", GeometrySettings()) {
            val raw = prefs.getString(KEY_GEOMETRY, null)
            if (raw.isNullOrBlank()) GeometrySettings()
            else GeometrySettings.fromJson(JSONObject(raw))
        }
        geometryCache = value
        return value
    }

    fun saveGeometry(settings: GeometrySettings) {
        geometryCache = settings
        ensureInit()
        try {
            prefs.edit().putString(KEY_GEOMETRY, settings.toJson().toString()).apply()
        } catch (t: Throwable) {
            Diag.error(ErrorCodes.PREF_SAVE, "SettingsStore", "Unable to save geometry settings", t)
        }
    }

    // ----- recolor -----
    fun loadRecolor(): RecolorSettings {
        recolorCache?.let { return it }
        ensureInit()
        val value = Diag.guard(ErrorCodes.PREF_LOAD, "SettingsStore", RecolorSettings()) {
            val raw = prefs.getString(KEY_RECOLOR, null)
            if (raw.isNullOrBlank()) RecolorSettings()
            else RecolorSettings.fromJson(JSONObject(raw))
        }
        recolorCache = value
        return value
    }

    fun saveRecolor(settings: RecolorSettings) {
        recolorCache = settings
        ensureInit()
        try {
            prefs.edit().putString(KEY_RECOLOR, settings.toJson().toString()).apply()
        } catch (t: Throwable) {
            Diag.error(ErrorCodes.PREF_SAVE, "SettingsStore", "Unable to save recolour settings", t)
        }
    }

    // ----- overlay templates -----
    private fun loadTemplate(key: String, fallback: OverlayItem): OverlayItem {
        ensureInit()
        return Diag.guard(ErrorCodes.PREF_LOAD, "SettingsStore", fallback) {
            val raw = prefs.getString(key, null)
            if (raw.isNullOrBlank()) fallback
            else OverlayItem.fromJson(JSONObject(raw)) ?: fallback
        }
    }

    private fun saveTemplate(key: String, item: OverlayItem) {
        ensureInit()
        try {
            prefs.edit().putString(key, item.toJson().toString()).apply()
        } catch (t: Throwable) {
            Diag.error(ErrorCodes.PREF_SAVE, "SettingsStore", "Unable to save $key", t)
        }
    }

    fun loadTextTemplate(): OverlayItem {
        textCache?.let { return it }
        val tpl = loadTemplate(KEY_TEXT_TPL, Defaults.textTemplate())
            .copy(kind = OverlayKind.TEXT)
        textCache = tpl
        return tpl
    }

    fun saveTextTemplate(item: OverlayItem) {
        textCache = item.copy(kind = OverlayKind.TEXT)
        saveTemplate(KEY_TEXT_TPL, textCache!!)
    }

    fun loadEmojiTemplate(): OverlayItem {
        emojiCache?.let { return it }
        val tpl = loadTemplate(KEY_EMOJI_TPL, Defaults.emojiTemplate())
            .copy(kind = OverlayKind.EMOJI)
        emojiCache = tpl
        return tpl
    }

    fun saveEmojiTemplate(item: OverlayItem) {
        emojiCache = item.copy(kind = OverlayKind.EMOJI)
        saveTemplate(KEY_EMOJI_TPL, emojiCache!!)
    }

    fun loadStickerTemplate(): OverlayItem {
        stickerCache?.let { return it }
        val tpl = loadTemplate(KEY_STICKER_TPL, Defaults.stickerTemplate())
            .copy(kind = OverlayKind.STICKER)
        stickerCache = tpl
        return tpl
    }

    fun saveStickerTemplate(item: OverlayItem) {
        stickerCache = item.copy(kind = OverlayKind.STICKER)
        saveTemplate(KEY_STICKER_TPL, stickerCache!!)
    }

    fun loadImageTemplate(): OverlayItem {
        imageCache?.let { return it }
        val tpl = loadTemplate(KEY_IMAGE_TPL, Defaults.imageTemplate())
            .copy(kind = OverlayKind.IMAGE)
        imageCache = tpl
        return tpl
    }

    fun saveImageTemplate(item: OverlayItem) {
        imageCache = item.copy(kind = OverlayKind.IMAGE)
        saveTemplate(KEY_IMAGE_TPL, imageCache!!)
    }

    // ----- slideshow -----
    fun loadSlideshow(): SlideshowSettings {
        slideshowCache?.let { return it }
        ensureInit()
        val value = Diag.guard(ErrorCodes.PREF_LOAD, "SettingsStore", SlideshowSettings()) {
            val raw = prefs.getString(KEY_SLIDESHOW, null)
            if (raw.isNullOrBlank()) SlideshowSettings()
            else SlideshowSettings.fromJson(JSONObject(raw))
        }
        slideshowCache = value
        return value
    }

    fun saveSlideshow(settings: SlideshowSettings) {
        slideshowCache = settings
        ensureInit()
        try {
            prefs.edit().putString(KEY_SLIDESHOW, settings.toJson().toString()).apply()
        } catch (t: Throwable) {
            Diag.error(ErrorCodes.PREF_SAVE, "SettingsStore", "Unable to save slideshow settings", t)
        }
    }

    // ----- video -----
    fun loadVideo(): VideoSettings {
        videoCache?.let { return it }
        ensureInit()
        val value = Diag.guard(ErrorCodes.PREF_LOAD, "SettingsStore", VideoSettings()) {
            val raw = prefs.getString(KEY_VIDEO, null)
            if (raw.isNullOrBlank()) VideoSettings()
            else VideoSettings.fromJson(JSONObject(raw))
        }
        videoCache = value
        return value
    }

    fun saveVideo(settings: VideoSettings) {
        videoCache = settings
        ensureInit()
        try {
            prefs.edit().putString(KEY_VIDEO, settings.toJson().toString()).apply()
        } catch (t: Throwable) {
            Diag.error(ErrorCodes.PREF_SAVE, "SettingsStore", "Unable to save video settings", t)
        }
    }

    // ----- frames & watermark -----
    fun loadFrame(): FrameSettings {
        frameCache?.let { return it }
        ensureInit()
        val value = Diag.guard(ErrorCodes.PREF_LOAD, "SettingsStore", FrameSettings()) {
            val raw = prefs.getString(KEY_FRAME, null)
            if (raw.isNullOrBlank()) FrameSettings() else FrameSettings.fromJson(JSONObject(raw))
        }
        frameCache = value
        return value
    }

    fun saveFrame(settings: FrameSettings) {
        frameCache = settings
        ensureInit()
        try {
            prefs.edit().putString(KEY_FRAME, settings.toJson().toString()).apply()
        } catch (t: Throwable) {
            Diag.error(ErrorCodes.PREF_SAVE, "SettingsStore", "Unable to save frame settings", t)
        }
    }

    fun loadWatermark(): WatermarkSettings {
        watermarkCache?.let { return it }
        ensureInit()
        val value = Diag.guard(ErrorCodes.PREF_LOAD, "SettingsStore", WatermarkSettings()) {
            val raw = prefs.getString(KEY_WATERMARK, null)
            if (raw.isNullOrBlank()) WatermarkSettings()
            else WatermarkSettings.fromJson(JSONObject(raw))
        }
        watermarkCache = value
        return value
    }

    fun saveWatermark(settings: WatermarkSettings) {
        watermarkCache = settings
        ensureInit()
        try {
            prefs.edit().putString(KEY_WATERMARK, settings.toJson().toString()).apply()
        } catch (t: Throwable) {
            Diag.error(ErrorCodes.PREF_SAVE, "SettingsStore", "Unable to save watermark settings", t)
        }
    }

    // ----- profiles -----
    fun currentSettingsAsProfile(name: String): Profile = Profile(
        name = name,
        filter = loadFilter(),
        geometry = loadGeometry(),
        recolor = loadRecolor(),
        textTemplate = loadTextTemplate(),
        emojiTemplate = loadEmojiTemplate(),
        stickerTemplate = loadStickerTemplate(),
        imageTemplate = loadImageTemplate(),
        slideshow = loadSlideshow(),
        video = loadVideo(),
        frame = loadFrame(),
        watermark = loadWatermark()
    )

    fun getProfiles(): List<Profile> {
        ensureInit()
        return Diag.guard(ErrorCodes.PREF_LOAD, "SettingsStore", emptyList<Profile>()) {
            val raw = prefs.getString(KEY_PROFILES, null)
            if (raw.isNullOrBlank()) return@guard emptyList()
            val array = JSONArray(raw)
            val result = ArrayList<Profile>(array.length())
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                result.add(Profile.fromJson(obj))
            }
            result
        }
    }

    private fun writeProfiles(profiles: List<Profile>) {
        ensureInit()
        try {
            val array = JSONArray()
            profiles.forEach { array.put(it.toJson()) }
            prefs.edit().putString(KEY_PROFILES, array.toString()).apply()
        } catch (t: Throwable) {
            Diag.error(ErrorCodes.PREF_SAVE, "SettingsStore", "Unable to write profiles", t)
        }
    }

    fun saveProfile(name: String): Boolean {
        val cleaned = name.trim()
        if (cleaned.isEmpty()) return false
        val existing = getProfiles().toMutableList()
        val profile = currentSettingsAsProfile(cleaned)
        val index = existing.indexOfFirst { it.name.equals(cleaned, ignoreCase = true) }
        if (index >= 0) existing[index] = profile else existing.add(profile)
        writeProfiles(existing)
        Diag.info(ErrorCodes.PREF_SAVE, "SettingsStore", "Saved profile '$cleaned'")
        return true
    }

    fun applyProfile(name: String): Profile? {
        val profile = getProfiles().firstOrNull { it.name == name } ?: return null
        saveFilter(profile.filter)
        saveGeometry(profile.geometry)
        saveRecolor(profile.recolor)
        saveTextTemplate(profile.textTemplate)
        saveEmojiTemplate(profile.emojiTemplate)
        saveStickerTemplate(profile.stickerTemplate)
        saveImageTemplate(profile.imageTemplate)
        saveSlideshow(profile.slideshow)
        saveVideo(profile.video)
        saveFrame(profile.frame)
        saveWatermark(profile.watermark)
        Diag.info(ErrorCodes.PREF_LOAD, "SettingsStore", "Applied profile '${profile.name}'")
        return profile
    }

    fun deleteProfile(name: String) {
        val remaining = getProfiles().filterNot { it.name == name }
        writeProfiles(remaining)
        Diag.info(ErrorCodes.PREF_SAVE, "SettingsStore", "Deleted profile '$name'")
    }

    // ----- JSON export / import of all settings and profiles -----
    fun exportAllJson(): JSONObject = JSONObject().apply {
        put("app", "SnappyEdit")
        put("format", 1)
        put("exportedAt", java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.US)
            .format(java.util.Date()))
        val arr = JSONArray()
        getProfiles().forEach { arr.put(it.toJson()) }
        put("profiles", arr)
        put("currentSettings", currentSettingsAsProfile("Last used").toJson())
    }

    fun importAllJson(raw: String): SettingsImportResult {
        return try {
            val root = JSONObject(raw)
            var importedProfiles = 0
            val profilesArray = root.optJSONArray("profiles")
            if (profilesArray != null) {
                val existing = getProfiles().toMutableList()
                for (i in 0 until profilesArray.length()) {
                    val obj = profilesArray.optJSONObject(i) ?: continue
                    val profile = Profile.fromJson(obj)
                    if (profile.name.isBlank()) continue
                    val idx = existing.indexOfFirst { it.name.equals(profile.name, ignoreCase = true) }
                    if (idx >= 0) existing[idx] = profile else existing.add(profile)
                    importedProfiles++
                }
                writeProfiles(existing)
            }
            val currentObj = root.optJSONObject("currentSettings")
                ?: root.optJSONObject("current")
                ?: root
            val hasSettings = currentObj.has("filter") || currentObj.has("geometry") ||
                currentObj.has("recolor") || currentObj.has("slideshow") ||
                currentObj.has("video") || currentObj.has("frame") ||
                currentObj.has("watermark") || currentObj.has("textTemplate")
            if (hasSettings) {
                val cur = Profile.fromJson(currentObj)
                if (currentObj.has("filter")) saveFilter(cur.filter)
                if (currentObj.has("geometry")) saveGeometry(cur.geometry)
                if (currentObj.has("recolor")) saveRecolor(cur.recolor)
                if (currentObj.has("textTemplate")) saveTextTemplate(cur.textTemplate)
                if (currentObj.has("emojiTemplate")) saveEmojiTemplate(cur.emojiTemplate)
                if (currentObj.has("stickerTemplate")) saveStickerTemplate(cur.stickerTemplate)
                if (currentObj.has("imageTemplate")) saveImageTemplate(cur.imageTemplate)
                if (currentObj.has("slideshow")) saveSlideshow(cur.slideshow)
                if (currentObj.has("video")) saveVideo(cur.video)
                if (currentObj.has("frame")) saveFrame(cur.frame)
                if (currentObj.has("watermark")) saveWatermark(cur.watermark)
            }
            if (importedProfiles == 0 && !hasSettings) {
                return SettingsImportResult(
                    success = false,
                    message = "No profiles or settings were found in that JSON file."
                )
            }
            Diag.info(
                ErrorCodes.PREF_LOAD,
                "SettingsStore",
                "Imported settings JSON: $importedProfiles profile(s), hasSettings=$hasSettings"
            )
            SettingsImportResult(
                success = true,
                message = if (importedProfiles > 0) {
                    "Imported $importedProfiles profile(s) and restored all settings."
                } else {
                    "Restored all settings from the JSON file."
                },
                profilesImported = importedProfiles
            )
        } catch (t: Throwable) {
            Diag.error(ErrorCodes.PREF_LOAD, "SettingsStore", "Failed to import settings JSON", t)
            SettingsImportResult(
                success = false,
                message = "Import failed (${ErrorCodes.PREF_LOAD}): ${t.message ?: t.javaClass.simpleName}"
            )
        }
    }
}


data class SettingsImportResult(
    val success: Boolean,
    val message: String,
    val profilesImported: Int = 0
)
