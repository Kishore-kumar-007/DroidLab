package com.nammagamingtamil.droidlab.feature.filelab

import android.content.Context
import android.graphics.*
import android.graphics.pdf.PdfRenderer
import android.media.MediaMetadataRetriever
import android.os.CancellationSignal
import android.provider.DocumentsContract.Document
import android.util.LruCache
import android.util.Size
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.io.File

internal class FilePreviews(private val context: Context) {
    private val resolver = context.contentResolver
    private val slots = Semaphore(2)
    private val cache = object : LruCache<String, Bitmap>(4 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.allocationByteCount
    }

    fun clear() = cache.evictAll()

    suspend fun load(doc: Doc, quality: Quality): Bitmap? {
        val n = quality.pixels
        if (n == 0 || doc.directory || doc.supports(Document.FLAG_VIRTUAL_DOCUMENT)) return null
        val key = previewKey(doc.uri.toString(), doc.modified, doc.size, n)
        return slots.withPermit {
            withContext(Dispatchers.IO) {
                key?.let { cache.get(it) }?.let { return@withContext it }
                val signal = CancellationSignal()
                val job = coroutineContext.job
                try {
                    val bitmap = suspendCancellableCoroutine<Bitmap?> { continuation ->
                        continuation.invokeOnCancellation { signal.cancel() }
                        val image = try { render(doc, n, signal) } catch (_: Exception) { null }
                        continuation.resumeWith(Result.success(image))
                    }
                    job.ensureActive()
                    if (key != null && bitmap != null && bitmap.allocationByteCount <= 256 * 1024) cache.put(key, bitmap)
                    bitmap
                } catch (_: OutOfMemoryError) { clear(); null }
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun render(doc: Doc, n: Int, signal: CancellationSignal): Bitmap? {
        if (doc.supports(Document.FLAG_SUPPORTS_THUMBNAIL)) {
            try { return resolver.loadThumbnail(doc.uri, Size(n,n), signal) } catch (_: Exception) { signal.throwIfCanceled() }
        }
        if (doc.size == null || doc.size <= 0) return null
        if (doc.mime.startsWith("image/") && doc.size <= 32L * MIB) {
            return ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, doc.uri)) { decoder, info, _ ->
                val side = maxOf(info.size.width, info.size.height)
                require(side in 1..32768)
                decoder.setTargetSampleSize(maxOf(1, side / n))
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
        }
        if (doc.mime.startsWith("video/") || doc.mime.startsWith("audio/")) {
            return resolver.openFileDescriptor(doc.uri, "r", signal)?.use { fd ->
                val reader = MediaMetadataRetriever()
                try {
                    reader.setDataSource(fd.fileDescriptor)
                    if (doc.mime.startsWith("video/")) reader.getScaledFrameAtTime(-1,
                        MediaMetadataRetriever.OPTION_CLOSEST_SYNC, n, n)
                    else {
                        val art = reader.embeddedPicture ?: return@use null
                        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                        BitmapFactory.decodeByteArray(art, 0, art.size, opts)
                        signal.throwIfCanceled()
                        opts.inSampleSize = Integer.highestOneBit(maxOf(1, maxOf(opts.outWidth,opts.outHeight) / n))
                        opts.inJustDecodeBounds = false
                        BitmapFactory.decodeByteArray(art, 0, art.size, opts)
                    }
                } finally { reader.release() }
            }
        }
        if (doc.mime == "application/pdf" && doc.size <= 16L * MIB) {
            return resolver.openFileDescriptor(doc.uri,"r",signal)?.use { fd ->
                PdfRenderer(fd).use { pdf ->
                    pdf.openPage(0).use { page ->
                        val scale = n.toFloat() / maxOf(page.width, page.height)
                        Bitmap.createBitmap((page.width * scale).toInt().coerceIn(1,n),
                            (page.height * scale).toInt().coerceIn(1,n), Bitmap.Config.ARGB_8888).also {
                            it.eraseColor(Color.WHITE)
                            page.render(it, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        }
                    }
                }
            }
        }
        if (apkCandidate(doc) && doc.size <= 32L * MIB) {
            val file = File.createTempFile("icon-", ".apk", context.cacheDir)
            try {
                resolver.openInputStream(doc.uri)?.use { input ->
                    file.outputStream().use { pump(input,it,32L*MIB) { signal.throwIfCanceled() } }
                } ?: return null
                val pm = context.packageManager
                return pm.getPackageArchiveInfo(file.path,0)?.applicationInfo?.apply {
                    sourceDir = file.path
                    publicSourceDir = file.path
                }?.loadIcon(pm)?.toBitmap(n,n)
            } finally { file.delete() }
        }
        return null
    }
}
