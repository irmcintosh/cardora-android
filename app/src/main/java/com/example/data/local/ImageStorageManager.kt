package com.example.data.local

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import android.util.Base64
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileNotFoundException
import java.io.FileOutputStream
import java.io.InputStream
import java.util.UUID
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class ImageCropSpec(
    val scale: Float = 1f,
    val offsetXFraction: Float = 0f,
    val offsetYFraction: Float = 0f,
    val targetAspectRatio: Float = 1f
)

class ImageStorageManager(private val context: Context) {

    private val imagesDir: File
        get() = File(context.filesDir, "card_images").apply { if (!exists()) mkdirs() }

    private val importTempDir: File
        get() = File(context.cacheDir, "image_imports").apply { if (!exists()) mkdirs() }

    private val cameraTempDir: File
        get() = File(context.cacheDir, "camera").apply { if (!exists()) mkdirs() }

    /**
     * Allocates a FileProvider-backed temporary URI under cache/camera/ for zero-permission
     * camera capture via ActivityResultContracts.TakePicture.
     */
    fun createCameraCaptureFileAndUri(): Result<Pair<Uri, File>> = runCatching {
        val file = File(cameraTempDir, "cam_${UUID.randomUUID().toString().take(10)}.jpg")
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        uri to file
    }

    fun deleteTempFile(file: File?) {
        if (file == null) return
        runCatching {
            if (file.exists()) {
                file.delete()
            }
        }
    }

    /**
     * Imports an image URI (Photo Picker, SAF local/cloud documents, or FileProvider camera capture)
     * in a single pass via a staged cache file, supporting JPEG, PNG, WebP, and HEIC/HEIF
     * while normalizing EXIF orientation and preventing OOM.
     */
    suspend fun decodeSampledBitmap(uri: Uri, maxDimension: Int = 1440): Result<Bitmap> =
        withContext(Dispatchers.IO) {
            var stagedFile: File? = null
            try {
                stagedFile = stageUriToTempFile(uri)
                val decoded = decodeFileWithOrientation(stagedFile, maxDimension)
                Result.success(decoded)
            } catch (sec: SecurityException) {
                Result.failure(
                    IllegalStateException(
                        "Permission to access the selected image was denied. Please try selecting it again.",
                        sec
                    )
                )
            } catch (t: Throwable) {
                val message = t.message?.takeIf { it.isNotBlank() }
                    ?: "Unable to open the selected image."
                Result.failure(IllegalStateException(message, t))
            } finally {
                deleteTempFile(stagedFile)
            }
        }

    suspend fun decodeCapturedPhoto(file: File, maxDimension: Int = 1440): Result<Bitmap> =
        withContext(Dispatchers.IO) {
            runCatching {
                if (!file.exists() || file.length() <= 0L) {
                    error("Captured photo could not be read.")
                }
                decodeFileWithOrientation(file, maxDimension)
            }
        }

    private fun stageUriToTempFile(uri: Uri): File {
        if ("file".equals(uri.scheme, ignoreCase = true)) {
            val sourcePath = uri.path
            val sourceFile = if (!sourcePath.isNullOrBlank()) File(sourcePath) else null
            if (sourceFile == null || !sourceFile.exists() || !sourceFile.canRead()) {
                error("Unable to open the selected image file.")
            }
            val staged = File(importTempDir, "import_${UUID.randomUUID()}.tmp")
            sourceFile.inputStream().use { input ->
                copyWithLimit(input, staged)
            }
            if (staged.length() <= 0L) {
                deleteTempFile(staged)
                error("Selected image file is empty.")
            }
            return staged
        }

        val inputStream = openUriInputStream(uri)
            ?: error("Unable to open the selected image. If it is stored in the cloud, check your internet connection and try again.")

        val staged = File(importTempDir, "import_${UUID.randomUUID()}.tmp")
        return try {
            inputStream.use { input ->
                copyWithLimit(input, staged)
            }
            if (staged.length() <= 0L) {
                deleteTempFile(staged)
                error("Selected image could not be downloaded or is empty.")
            }
            staged
        } catch (t: Throwable) {
            deleteTempFile(staged)
            throw t
        }
    }

    private fun openUriInputStream(uri: Uri): InputStream? {
        val resolver = context.contentResolver
        // 1. Standard stream open
        val direct = try {
            resolver.openInputStream(uri)
        } catch (_: FileNotFoundException) {
            null
        }
        if (direct != null) return direct

        // 2. Typed asset descriptor (required for some virtual/cloud document providers like Drive/Photos)
        val typed = try {
            resolver.openTypedAssetFileDescriptor(uri, "image/*", null)?.createInputStream()
        } catch (_: Exception) {
            null
        }
        if (typed != null) return typed

        // 3. Generic asset descriptor fallback
        return try {
            resolver.openAssetFileDescriptor(uri, "r")?.createInputStream()
        } catch (_: Exception) {
            null
        }
    }

    private fun copyWithLimit(input: InputStream, destination: File) {
        val maxBytes = 40L * 1024L * 1024L // 40 MB safety cap
        var totalBytes = 0L
        val buffer = ByteArray(16 * 1024)
        FileOutputStream(destination).use { output ->
            while (true) {
                val read = input.read(buffer)
                if (read == -1) break
                totalBytes += read
                if (totalBytes > maxBytes) {
                    error("Selected image exceeds the 40 MB size limit.")
                }
                output.write(buffer, 0, read)
            }
            output.flush()
        }
    }

    private fun decodeFileWithOrientation(file: File, maxDimension: Int): Bitmap {
        // On API 28+, ImageDecoder supports JPEG, PNG, WebP, HEIC/HEIF and handles EXIF orientation natively.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val decodedWithImageDecoder = runCatching {
                val source = ImageDecoder.createSource(file)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val width = info.size.width
                    val height = info.size.height
                    if (width > maxDimension || height > maxDimension) {
                        val scale = min(
                            maxDimension.toFloat() / max(1, width).toFloat(),
                            maxDimension.toFloat() / max(1, height).toFloat()
                        )
                        val targetW = (width * scale).roundToInt().coerceAtLeast(1)
                        val targetH = (height * scale).roundToInt().coerceAtLeast(1)
                        decoder.setTargetSize(targetW, targetH)
                    }
                }
            }.getOrNull()
            if (decodedWithImageDecoder != null) {
                return decodedWithImageDecoder
            }
        }

        // Fallback (API 24-27 or non-standard streams / Robolectric): BitmapFactory + ExifInterface
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            error("Unsupported or corrupted image file. Supported formats include JPEG, PNG, WebP, and HEIC.")
        }

        var sampleSize = 1
        while (bounds.outWidth / sampleSize > maxDimension * 2 ||
            bounds.outHeight / sampleSize > maxDimension * 2
        ) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val rawBitmap = BitmapFactory.decodeFile(file.absolutePath, decodeOpts)
            ?: error("Unable to decode the selected image.")

        val orientation = runCatching {
            ExifInterface(file.absolutePath).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        return applyExifOrientation(rawBitmap, orientation)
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
        if (transformed !== bitmap) {
            bitmap.recycle()
        }
        return transformed
    }

    suspend fun saveCroppedBitmap(
        source: Bitmap,
        cropSpec: ImageCropSpec,
        maxOutputWidth: Int,
        prefix: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val softwareSource = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                source.config == Bitmap.Config.HARDWARE
            ) {
                source.copy(Bitmap.Config.ARGB_8888, false)
            } else {
                source
            }
            val cropped = cropBitmapPreservingAspect(softwareSource, cropSpec, maxOutputWidth)
            val fileName = "${prefix}_${UUID.randomUUID().toString().take(8)}.jpg"
            val outFile = File(imagesDir, fileName)
            FileOutputStream(outFile).use { fos ->
                cropped.compress(Bitmap.CompressFormat.JPEG, 90, fos)
            }
            if (cropped !== softwareSource) cropped.recycle()
            if (softwareSource !== source) softwareSource.recycle()
            outFile.absolutePath
        }
    }

    private fun cropBitmapPreservingAspect(
        source: Bitmap,
        spec: ImageCropSpec,
        maxOutputWidth: Int
    ): Bitmap {
        val srcW = source.width.toFloat()
        val srcH = source.height.toFloat()
        val targetRatio = spec.targetAspectRatio.coerceIn(0.4f, 3.0f)
        val srcRatio = srcW / srcH

        // Base crop box matching target aspect ratio inside source
        val baseCropW: Float
        val baseCropH: Float
        if (srcRatio > targetRatio) {
            baseCropH = srcH
            baseCropW = srcH * targetRatio
        } else {
            baseCropW = srcW
            baseCropH = srcW / targetRatio
        }

        val safeScale = spec.scale.coerceIn(1f, 4f)
        val cropW = (baseCropW / safeScale).coerceAtLeast(16f)
        val cropH = (baseCropH / safeScale).coerceAtLeast(16f)

        val maxShiftX = max(0f, (srcW - cropW) / 2f)
        val maxShiftY = max(0f, (srcH - cropH) / 2f)

        val centerX = (srcW / 2f) - (spec.offsetXFraction.coerceIn(-1f, 1f) * maxShiftX)
        val centerY = (srcH / 2f) - (spec.offsetYFraction.coerceIn(-1f, 1f) * maxShiftY)

        val left = (centerX - cropW / 2f).coerceIn(0f, srcW - cropW).roundToInt()
        val top = (centerY - cropH / 2f).coerceIn(0f, srcH - cropH).roundToInt()
        val width = min(cropW.roundToInt(), source.width - left).coerceAtLeast(1)
        val height = min(cropH.roundToInt(), source.height - top).coerceAtLeast(1)

        val scaleFactor = if (width > maxOutputWidth) maxOutputWidth.toFloat() / width.toFloat() else 1f
        val matrix = Matrix().apply { postScale(scaleFactor, scaleFactor) }
        return Bitmap.createBitmap(source, left, top, width, height, matrix, true)
    }

    suspend fun encodeImageToBase64(path: String?): String? = withContext(Dispatchers.IO) {
        if (path.isNullOrBlank()) return@withContext null
        val file = File(path)
        if (!file.exists() || !file.isFile) return@withContext null
        runCatching {
            val bytes = file.readBytes()
            Base64.encodeToString(bytes, Base64.NO_WRAP)
        }.getOrNull()
    }

    suspend fun restoreImageFromBase64(base64: String?, prefix: String): String? =
        withContext(Dispatchers.IO) {
            if (base64.isNullOrBlank()) return@withContext null
            runCatching {
                val bytes = Base64.decode(base64, Base64.DEFAULT)
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null

                var sampleSize = 1
                while (bounds.outWidth / sampleSize > 1600 || bounds.outHeight / sampleSize > 1600) {
                    sampleSize *= 2
                }
                val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
                    ?: return@runCatching null
                val outFile = File(imagesDir, "${prefix}_${UUID.randomUUID().toString().take(8)}.jpg")
                FileOutputStream(outFile).use { fos ->
                    decoded.compress(Bitmap.CompressFormat.JPEG, 90, fos)
                }
                decoded.recycle()
                outFile.absolutePath
            }.getOrNull()
        }

    suspend fun duplicateImage(path: String?, prefix: String): String? = withContext(Dispatchers.IO) {
        if (path.isNullOrBlank()) return@withContext null
        val src = File(path)
        if (!src.exists()) return@withContext null
        runCatching {
            val dst = File(imagesDir, "${prefix}_${UUID.randomUUID().toString().take(8)}.jpg")
            src.copyTo(dst, overwrite = true)
            dst.absolutePath
        }.getOrNull()
    }

    suspend fun deleteImageFile(path: String?) = withContext(Dispatchers.IO) {
        if (path.isNullOrBlank()) return@withContext
        runCatching {
            val file = File(path)
            if (file.exists() && file.parentFile?.canonicalPath == imagesDir.canonicalPath) {
                file.delete()
            }
        }
    }

    suspend fun clearAllImages() = withContext(Dispatchers.IO) {
        runCatching {
            imagesDir.listFiles()?.forEach { it.delete() }
            importTempDir.listFiles()?.forEach { it.delete() }
            cameraTempDir.listFiles()?.forEach { it.delete() }
        }
    }

    fun compressBitmapToPngBytes(bitmap: Bitmap): ByteArray {
        val stream = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
        return stream.toByteArray()
    }
}
