package com.example.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import androidx.exifinterface.media.ExifInterface
import com.example.model.AccentPreset
import com.example.model.AppThemeMode
import com.example.model.BusinessCardProfile
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.min

/**
 * Lightweight, application-private persistent snapshot of the Primary profile's widget-facing
 * fields plus a pre-rendered circular thumbnail cache (`filesDir/widget_cache/`).
 *
 * Room remains the single authoritative source of profile records; this store is strictly a
 * derived rendering cache optimized for immediate AppWidgetProvider initialization.
 */
data class WidgetSnapshot(
    val version: Int = WidgetSnapshotStore.CURRENT_VERSION,
    val sequence: Long = 0L,
    val hasProfile: Boolean = false,
    val profileId: String? = null,
    val fullName: String = "",
    val title: String = "",
    val organization: String = "",
    val department: String = "",
    val initials: String = "C",
    val titleInitials: String = "",
    val accentPreset: AccentPreset = AccentPreset.SAPPHIRE,
    val themeMode: AppThemeMode = AppThemeMode.DARK,
    val sourcePhotoPath: String? = null,
    val sourcePhotoFingerprint: String? = null,
    val thumbnailPath: String? = null
) {
    val displayOrganizationLine: String
        get() = listOf(department, organization).filter { it.isNotBlank() }.joinToString(" · ")

    val displayCompactOrganization: String
        get() = organization.ifBlank { department }.trim()

    companion object {
        fun fromProfile(
            profile: BusinessCardProfile?,
            themeMode: AppThemeMode,
            sequence: Long = 0L,
            sourcePhotoFingerprint: String? = null,
            thumbnailPath: String? = null
        ): WidgetSnapshot {
            if (profile == null) {
                return WidgetSnapshot(
                    sequence = sequence,
                    hasProfile = false,
                    themeMode = themeMode
                )
            }
            return WidgetSnapshot(
                sequence = sequence,
                hasProfile = true,
                profileId = profile.id,
                fullName = profile.fullName.ifBlank { profile.effectiveLabel },
                title = profile.title.trim(),
                organization = profile.organization.trim(),
                department = profile.department.trim(),
                initials = profile.initials,
                titleInitials = profile.titleInitials,
                accentPreset = profile.appearance.accent,
                themeMode = themeMode,
                sourcePhotoPath = profile.photoPath,
                sourcePhotoFingerprint = sourcePhotoFingerprint,
                thumbnailPath = thumbnailPath
            )
        }
    }
}

data class WidgetRenderMetrics(
    val path: String,
    val widgetCount: Int,
    val usedSnapshotFastPath: Boolean,
    val snapshotLoadMs: Double,
    val bitmapDecodeMs: Double,
    val remoteViewsBuildMs: Double,
    val appWidgetSubmitMs: Double,
    val dbFallbackMs: Double,
    val totalMs: Double
)

object WidgetSnapshotStore {

    internal const val CURRENT_VERSION = 1
    internal const val THUMBNAIL_SIZE_PX = 112
    private const val PREFS_NAME = "cardora_widget_snapshot"
    private const val CACHE_DIR_NAME = "widget_cache"

    private const val KEY_VERSION = "snapshot_version"
    private const val KEY_SEQUENCE = "snapshot_sequence"
    private const val KEY_HAS_PROFILE = "snapshot_has_profile"
    private const val KEY_PROFILE_ID = "snapshot_profile_id"
    private const val KEY_FULL_NAME = "snapshot_full_name"
    private const val KEY_TITLE = "snapshot_title"
    private const val KEY_ORGANIZATION = "snapshot_organization"
    private const val KEY_DEPARTMENT = "snapshot_department"
    private const val KEY_INITIALS = "snapshot_initials"
    private const val KEY_TITLE_INITIALS = "snapshot_title_initials"
    private const val KEY_ACCENT_NAME = "snapshot_accent_name"
    private const val KEY_THEME_MODE = "snapshot_theme_mode"
    private const val KEY_SOURCE_PHOTO_PATH = "snapshot_source_photo_path"
    private const val KEY_SOURCE_FINGERPRINT = "snapshot_source_fingerprint"
    private const val KEY_THUMBNAIL_PATH = "snapshot_thumbnail_path"

    private val writeLock = Any()
    private val lastMetrics = AtomicReference<WidgetRenderMetrics?>(null)

    internal fun recordMetrics(metrics: WidgetRenderMetrics) {
        lastMetrics.set(metrics)
    }

    internal fun getLastMetrics(): WidgetRenderMetrics? = lastMetrics.get()

    internal fun clearMetrics() {
        lastMetrics.set(null)
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun cacheDir(context: Context): File =
        File(context.applicationContext.filesDir, CACHE_DIR_NAME).apply {
            if (!exists()) mkdirs()
        }

    fun currentSequence(context: Context): Long {
        synchronized(writeLock) {
            return prefs(context).getLong(KEY_SEQUENCE, 0L)
        }
    }

    fun loadSnapshot(context: Context): WidgetSnapshot? {
        val sp = prefs(context)
        val version = sp.getInt(KEY_VERSION, -1)
        if (version != CURRENT_VERSION) return null

        val hasProfile = sp.getBoolean(KEY_HAS_PROFILE, false)
        val profileId = sp.getString(KEY_PROFILE_ID, null)
        if (hasProfile && profileId.isNullOrBlank()) return null

        val accent = AccentPreset.fromIdentifier(sp.getString(KEY_ACCENT_NAME, null))
        val themeMode = sp.getString(KEY_THEME_MODE, null)?.let { raw ->
            runCatching { AppThemeMode.valueOf(raw) }.getOrNull()
        } ?: AppThemeMode.DARK

        return WidgetSnapshot(
            version = version,
            sequence = sp.getLong(KEY_SEQUENCE, 0L),
            hasProfile = hasProfile,
            profileId = profileId,
            fullName = sp.getString(KEY_FULL_NAME, "") ?: "",
            title = sp.getString(KEY_TITLE, "") ?: "",
            organization = sp.getString(KEY_ORGANIZATION, "") ?: "",
            department = sp.getString(KEY_DEPARTMENT, "") ?: "",
            initials = (sp.getString(KEY_INITIALS, null) ?: "C").ifBlank { "C" },
            titleInitials = sp.getString(KEY_TITLE_INITIALS, "") ?: "",
            accentPreset = accent,
            themeMode = themeMode,
            sourcePhotoPath = sp.getString(KEY_SOURCE_PHOTO_PATH, null),
            sourcePhotoFingerprint = sp.getString(KEY_SOURCE_FINGERPRINT, null),
            thumbnailPath = sp.getString(KEY_THUMBNAIL_PATH, null)
        )
    }

    /**
     * Atomically writes the derived widget snapshot and refreshes the pre-rendered circular
     * thumbnail only if the primary photo file changed.
     *
     * If [expectedBaseSequence] is supplied (e.g. from async DB reconciliation) and another
     * authoritative mutation has already advanced the sequence number, the older async write is
     * discarded to prevent stale overwrites.
     */
    fun syncFromAuthoritative(
        context: Context,
        primary: BusinessCardProfile?,
        themeMode: AppThemeMode,
        expectedBaseSequence: Long? = null
    ): WidgetSnapshot {
        synchronized(writeLock) {
            val sp = prefs(context)
            val currentSeq = sp.getLong(KEY_SEQUENCE, 0L)
            if (expectedBaseSequence != null && currentSeq != expectedBaseSequence) {
                return loadSnapshot(context) ?: WidgetSnapshot.fromProfile(null, themeMode, currentSeq)
            }

            val existing = loadSnapshot(context)
            val (fingerprint, thumbPath) = if (primary == null) {
                cleanupObsoleteThumbnails(context, keepPath = null)
                null to null
            } else {
                ensureThumbnailUpToDate(context, primary.photoPath, existing)
            }

            val newSeq = currentSeq + 1L
            val next = WidgetSnapshot.fromProfile(
                profile = primary,
                themeMode = themeMode,
                sequence = newSeq,
                sourcePhotoFingerprint = fingerprint,
                thumbnailPath = thumbPath
            )

            persistAtomically(sp, next)
            return next
        }
    }

    /**
     * Updates only theme mode on an existing valid snapshot. Returns null if no valid snapshot
     * exists yet (caller should fall back to [syncFromAuthoritative]).
     */
    fun updateThemeIfSnapshotValid(context: Context, themeMode: AppThemeMode): WidgetSnapshot? {
        synchronized(writeLock) {
            val sp = prefs(context)
            val existing = loadSnapshot(context) ?: return null
            val next = existing.copy(
                sequence = existing.sequence + 1L,
                themeMode = themeMode
            )
            persistAtomically(sp, next)
            return next
        }
    }

    /**
     * Replaces the snapshot with an explicit empty state (zero profiles) and removes any cached
     * widget thumbnails without touching original `card_images/` files.
     */
    fun clearToEmptyState(context: Context): WidgetSnapshot {
        synchronized(writeLock) {
            val sp = prefs(context)
            val nextSeq = sp.getLong(KEY_SEQUENCE, 0L) + 1L
            cleanupObsoleteThumbnails(context, keepPath = null)
            val empty = WidgetSnapshot(
                version = CURRENT_VERSION,
                sequence = nextSeq,
                hasProfile = false,
                themeMode = AppThemeMode.DARK
            )
            persistAtomically(sp, empty)
            return empty
        }
    }

    /**
     * Clears persisted snapshot prefs (leaving DB untouched), primarily for upgrade / recovery
     * testing. Does not delete original `card_images/`.
     */
    internal fun invalidateForTesting(context: Context, deleteThumbnails: Boolean = true) {
        synchronized(writeLock) {
            prefs(context).edit().clear().commit()
            if (deleteThumbnails) {
                cleanupObsoleteThumbnails(context, keepPath = null)
            }
        }
    }

    internal fun loadCachedThumbnailBitmap(snapshot: WidgetSnapshot?): Bitmap? {
        if (snapshot == null || !snapshot.hasProfile) return null
        val thumbPath = snapshot.thumbnailPath
        if (!thumbPath.isNullOrBlank()) {
            val thumbFile = File(thumbPath)
            if (thumbFile.exists() && thumbFile.isFile && thumbFile.length() > 0L) {
                val cached = runCatching { BitmapFactory.decodeFile(thumbFile.absolutePath) }.getOrNull()
                if (cached != null) return cached
            }
        }
        return null
    }

    internal fun buildCircularThumbnailBitmapFromSource(path: String?, sizePx: Int = THUMBNAIL_SIZE_PX): Bitmap? {
        if (path.isNullOrBlank()) return null
        val file = File(path)
        if (!file.exists() || !file.isFile || file.length() <= 0L) return null
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

            var sampleSize = 1
            while (bounds.outWidth / sampleSize > sizePx * 2 ||
                bounds.outHeight / sampleSize > sizePx * 2
            ) {
                sampleSize *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val raw = BitmapFactory.decodeFile(file.absolutePath, opts) ?: return null

            val orientation = runCatching {
                ExifInterface(file.absolutePath).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
            val oriented = applyExifOrientation(raw, orientation)

            // Center-crop square before scaling so non-square source photos maintain natural proportions
            val side = min(oriented.width, oriented.height).coerceAtLeast(1)
            val cropX = ((oriented.width - side) / 2).coerceAtLeast(0)
            val cropY = ((oriented.height - side) / 2).coerceAtLeast(0)
            val square = if (oriented.width == side && oriented.height == side) {
                oriented
            } else {
                val c = Bitmap.createBitmap(oriented, cropX, cropY, side, side)
                if (c !== oriented) oriented.recycle()
                c
            }

            val scaled = if (square.width == sizePx && square.height == sizePx) {
                square
            } else {
                val s = Bitmap.createScaledBitmap(square, sizePx, sizePx, true)
                if (s !== square) square.recycle()
                s
            }

            val output = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(output)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            val rect = Rect(0, 0, sizePx, sizePx)
            canvas.drawCircle(sizePx / 2f, sizePx / 2f, sizePx / 2f, paint)
            paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
            canvas.drawBitmap(scaled, rect, rect, paint)
            scaled.recycle()
            output
        }.getOrNull()
    }

    private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.setScale(-1f, 1f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.setRotate(180f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> {
                matrix.setRotate(180f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.setRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.setRotate(90f)
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.setRotate(-90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.setRotate(-90f)
            else -> return bitmap
        }
        val transformed = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (transformed !== bitmap) bitmap.recycle()
        return transformed
    }

    private fun ensureThumbnailUpToDate(
        context: Context,
        sourcePhotoPath: String?,
        existing: WidgetSnapshot?
    ): Pair<String?, String?> {
        if (sourcePhotoPath.isNullOrBlank()) {
            cleanupObsoleteThumbnails(context, keepPath = null)
            return null to null
        }
        val sourceFile = File(sourcePhotoPath)
        if (!sourceFile.exists() || !sourceFile.isFile || sourceFile.length() <= 0L) {
            cleanupObsoleteThumbnails(context, keepPath = null)
            return null to null
        }

        val fingerprint = computeFingerprint(sourceFile)
        val existingThumb = existing?.thumbnailPath
        if (existing != null &&
            existing.sourcePhotoPath == sourcePhotoPath &&
            existing.sourcePhotoFingerprint == fingerprint &&
            !existingThumb.isNullOrBlank()
        ) {
            val existingThumbFile = File(existingThumb)
            if (existingThumbFile.exists() && existingThumbFile.isFile && existingThumbFile.length() > 0L) {
                return fingerprint to existingThumb
            }
        }

        val thumbBitmap = buildCircularThumbnailBitmapFromSource(sourcePhotoPath, THUMBNAIL_SIZE_PX)
        if (thumbBitmap == null) {
            cleanupObsoleteThumbnails(context, keepPath = null)
            return null to null
        }

        val outName = "thumb_${fingerprint.take(16)}.png"
        val outFile = File(cacheDir(context), outName)
        val tmpFile = File(cacheDir(context), "$outName.tmp")
        val savedPath = runCatching {
            FileOutputStream(tmpFile).use { fos ->
                thumbBitmap.compress(Bitmap.CompressFormat.PNG, 100, fos)
                fos.flush()
            }
            if (!tmpFile.renameTo(outFile)) {
                tmpFile.copyTo(outFile, overwrite = true)
                tmpFile.delete()
            }
            outFile.absolutePath
        }.getOrNull()
        thumbBitmap.recycle()

        cleanupObsoleteThumbnails(context, keepPath = savedPath)
        return if (savedPath != null) fingerprint to savedPath else null to null
    }

    private fun computeFingerprint(file: File): String {
        val raw = "${file.absolutePath}:${file.length()}:${file.lastModified()}"
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun cleanupObsoleteThumbnails(context: Context, keepPath: String?) {
        runCatching {
            val dir = cacheDir(context)
            val keepCanonical = keepPath?.let { File(it).canonicalPath }
            dir.listFiles()?.forEach { child ->
                if (child.canonicalPath != keepCanonical) {
                    child.delete()
                }
            }
        }
    }

    private fun persistAtomically(sp: android.content.SharedPreferences, snapshot: WidgetSnapshot) {
        val editor = sp.edit()
        editor.clear()
        editor.putInt(KEY_VERSION, CURRENT_VERSION)
        editor.putLong(KEY_SEQUENCE, snapshot.sequence)
        editor.putBoolean(KEY_HAS_PROFILE, snapshot.hasProfile)
        editor.putString(KEY_THEME_MODE, snapshot.themeMode.name)
        if (snapshot.hasProfile) {
            editor.putString(KEY_PROFILE_ID, snapshot.profileId)
            editor.putString(KEY_FULL_NAME, snapshot.fullName)
            editor.putString(KEY_TITLE, snapshot.title)
            editor.putString(KEY_ORGANIZATION, snapshot.organization)
            editor.putString(KEY_DEPARTMENT, snapshot.department)
            editor.putString(KEY_INITIALS, snapshot.initials)
            editor.putString(KEY_TITLE_INITIALS, snapshot.titleInitials)
            editor.putString(KEY_ACCENT_NAME, snapshot.accentPreset.name)
            if (!snapshot.sourcePhotoPath.isNullOrBlank()) {
                editor.putString(KEY_SOURCE_PHOTO_PATH, snapshot.sourcePhotoPath)
            }
            if (!snapshot.sourcePhotoFingerprint.isNullOrBlank()) {
                editor.putString(KEY_SOURCE_FINGERPRINT, snapshot.sourcePhotoFingerprint)
            }
            if (!snapshot.thumbnailPath.isNullOrBlank()) {
                editor.putString(KEY_THUMBNAIL_PATH, snapshot.thumbnailPath)
            }
        }
        editor.commit()
    }
}
