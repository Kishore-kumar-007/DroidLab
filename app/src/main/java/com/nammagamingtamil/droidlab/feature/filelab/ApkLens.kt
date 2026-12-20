package com.nammagamingtamil.droidlab.feature.filelab

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import androidx.core.graphics.drawable.toBitmap
import com.nammagamingtamil.droidlab.R
import java.io.File
import java.io.IOException
import java.security.cert.CertificateException
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.util.zip.ZipFile

internal const val APK_EXPORT_LIMIT = ZIP_EXPANDED_LIMIT

internal fun readBoundedApkLibraries(file: File, progress: (Long) -> Unit): Map<String, List<String>>? = try {
    val (count, cdBytes, _) = readZipCentralDirectoryHeader(file)
    if (count > 100_000 || cdBytes > 16L * MIB) null
    else ZipFile(file).use { zip ->
        if (zip.size() > 100_000) null
        else nativeLibraries(zip.entries().asSequence().map { progress(0); it.name }.toList())
    }
} catch (_: IOException) { null } catch (_: SecurityException) { null }

internal data class AppRow(val packageName: String, val label: String, val version: String? = null)
internal data class ApkFile(val name: String, val size: Long?, val sha256: String?, val libraries: Map<String, List<String>>?)
internal data class ApkPermission(val name: String, val granted: Boolean?)
internal data class ApkComponent(val kind: Int, val name: String)
internal data class ApkSigner(val fingerprint: String, val subject: String?, val issuer: String?, val current: Boolean)
internal data class ApkInfo(
    val app: AppRow,
    val icon: Bitmap?,
    val installed: Boolean,
    val version: String?,
    val versionCode: Long,
    val minSdk: Int?,
    val targetSdk: Int?,
    val files: List<ApkFile>,
    val permissions: List<ApkPermission>,
    val signers: List<ApkSigner>?,
    val components: List<ApkComponent>,
    val splitNames: List<String>?,
    val original: Uri? = null,
)

@Suppress("DEPRECATION")
internal class ApkLens(context: Context, private val documents: Documents) {
    private val packages = context.packageManager
    private val ownPackage = context.packageName
    private val flags = PackageManager.GET_PERMISSIONS or PackageManager.GET_SIGNING_CERTIFICATES or
        PackageManager.GET_ACTIVITIES or PackageManager.GET_RECEIVERS or PackageManager.GET_SERVICES or
        PackageManager.GET_PROVIDERS or PackageManager.MATCH_DISABLED_COMPONENTS

    fun apps(progress: (Long) -> Unit): List<AppRow> {
        val main = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val ids = packages.queryIntentActivities(main, 0).map { it.activityInfo.packageName }.toSet() + ownPackage
        return ids.mapNotNull { id ->
            progress(0)
            try {
                val info = packages.getApplicationInfo(id, 0)
                AppRow(id, info.loadLabel(packages).toString(), packages.getPackageInfo(id,0).versionName)
            } catch (_: PackageManager.NameNotFoundException) { null }
        }
    }

    fun icon(id: String): Bitmap? = try {
        packages.getApplicationIcon(id).toBitmap(96, 96)
    } catch (_: PackageManager.NameNotFoundException) { null } catch (_: RuntimeException) { null }

    fun inspect(id: String, progress: (Long) -> Unit): ApkInfo {
        val pkg = packages.getPackageInfo(id, flags)
        val (names, files) = installedFiles(pkg)
        return metadata(pkg, installed = true, names.drop(1), files, progress)
    }

    fun inspect(uri: Uri, progress: (Long) -> Unit): ApkInfo = documents.withLocalCopy(uri, ".apk", progress) { file ->
        val pkg = packages.getPackageArchiveInfo(file.absolutePath, flags) ?: throw IOException()
        pkg.applicationInfo?.apply {
            sourceDir = file.absolutePath
            publicSourceDir = file.absolutePath
        }
        metadata(pkg, installed = false, null, listOf(file), progress).copy(original = uri)
    }

    private fun installedFiles(pkg: PackageInfo): Pair<List<String>, List<File>> {
        val info = pkg.applicationInfo ?: throw IOException()
        val paths = info.splitSourceDirs.orEmpty().toList()
        val ids = pkg.splitNames.orEmpty().toList()
        val names = if (ids.size == paths.size) ids else paths.mapIndexed { index, path ->
            File(path).nameWithoutExtension.takeIf(::validName)?.let { "${index + 1}_$it" } ?: "part_${index + 1}"
        }
        return (listOf("base") + names) to (listOf(File(info.sourceDir ?: throw IOException())) + paths.map { File(it) })
    }

    fun checksum(info: ApkInfo, index: Int, progress: (Long) -> Unit): String {
        val pkg = packages.getPackageInfo(info.app.packageName, 0)
        val (splits,files) = installedFiles(pkg)
        if (!info.installed || pkg.longVersionCode != info.versionCode || splits.drop(1) != info.splitNames)
            throw IOException()
        val file = files.getOrNull(index) ?: throw IOException()
        val expected = info.files.getOrNull(index) ?: throw IOException()
        if ((index > 0 && file.name != expected.name) || file.length() != expected.size) throw IOException()
        return hash(file.inputStream(),progress)
    }

    fun export(id: String, destination: Doc, baseOnly: Boolean, progress: (Long) -> Unit): Doc {
        val pkg = packages.getPackageInfo(id, 0)
        val (names, files) = installedFiles(pkg)
        val stem = "${pkg.packageName}-${pkg.longVersionCode}"
        if (files.size == 1 || baseOnly) {
            val tag = if (files.size == 1) "" else "-base-only"
            return documents.write(destination, "$stem$tag.apk", APK_MIME, checkpoint = { progress(0) }) { out ->
                files.first().inputStream().use { pump(it, out, limit = APK_EXPORT_LIMIT, progress = progress) }
            }
        }
        val entries = backupNames(names).zip(files).map { (name, file) -> ZipSource(name) { file.inputStream() } }
        return documents.write(destination, "$stem-split-backup.zip", "application/zip", checkpoint = { progress(0) }) { writeZip(it, entries, progress) }
    }

    private fun metadata(pkg: PackageInfo, installed: Boolean, splits: List<String>?, files: List<File>, progress: (Long) -> Unit): ApkInfo {
        val info = pkg.applicationInfo
        val app = AppRow(pkg.packageName, info?.loadLabel(packages)?.toString() ?: pkg.packageName)
        val apkFiles = files.mapIndexed { i, file ->
            progress(0)
            val name = if (i == 0) "base.apk" else file.name
            val size = if (file.isFile && file.canRead()) file.length() else null
            val digest = if (installed) null else try { hash(file.inputStream(), progress) } catch (_: IOException) { null } catch (_: SecurityException) { null }
            val libraries = readBoundedApkLibraries(file, progress)
            ApkFile(name, size, digest, libraries)
        }
        val permissions = com.nammagamingtamil.droidlab.core.model.requestedPermissions(pkg, installed)
            .map { (name, granted) -> ApkPermission(name, granted) }
        val signers = pkg.signingInfo?.let { signing ->
            val current = signing.apkContentsSigners.orEmpty().toSet()
            (current + signing.signingCertificateHistory.orEmpty()).map { signature ->
                val bytes = signature.toByteArray()
                val certificate = try {
                    CertificateFactory.getInstance("X.509").generateCertificate(bytes.inputStream()) as? X509Certificate
                } catch (_: CertificateException) { null }
                ApkSigner(hash(bytes.inputStream()) {}, certificate?.subjectX500Principal?.name,
                    certificate?.issuerX500Principal?.name, signature in current)
            }.takeIf { it.isNotEmpty() }
        }
        val components = buildList {
            pkg.activities.orEmpty().forEach { add(ApkComponent(R.string.fl_activities, it.name)) }
            pkg.receivers.orEmpty().forEach { add(ApkComponent(R.string.fl_receivers, it.name)) }
            pkg.services.orEmpty().forEach { add(ApkComponent(R.string.fl_services, it.name)) }
            pkg.providers.orEmpty().forEach { add(ApkComponent(R.string.fl_providers, it.name)) }
        }
        val icon = try { info?.loadIcon(packages)?.toBitmap(96, 96) } catch (_: RuntimeException) { null }
        return ApkInfo(app, icon, installed, pkg.versionName, pkg.longVersionCode, info?.minSdkVersion,
            info?.targetSdkVersion, apkFiles, permissions, signers, components, splits)
    }

    companion object { const val APK_MIME = "application/vnd.android.package-archive" }
}
