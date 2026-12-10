package com.nammagamingtamil.droidlab.feature.filelab

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipFile

internal data class Doc(
    val uri: Uri,
    val name: String,
    val mime: String,
    val size: Long?,
    val modified: Long?,
    val flags: Int,
) {
    val directory get() = mime == Document.MIME_TYPE_DIR
    fun supports(flag: Int) = flags and flag != 0
    val identity get() = uri.authority to DocumentsContract.getDocumentId(uri)
}

internal class Documents(context: Context) {
    private val resolver = context.contentResolver
    private val cache = File(context.cacheDir, "filelab")
    private var cachePrepared = false
    private val columns = arrayOf(Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME,
        Document.COLUMN_MIME_TYPE, Document.COLUMN_SIZE, Document.COLUMN_LAST_MODIFIED, Document.COLUMN_FLAGS)

    fun locations(writable: Boolean = false): List<Uri> = resolver.persistedUriPermissions
        .filter { it.isReadPermission && (!writable || it.isWritePermission) && DocumentsContract.isTreeUri(it.uri) }
        .map { it.uri }

    fun remember(tree: Uri, flags: Int): Boolean {
        val modes = flags and (Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        if (modes and Intent.FLAG_GRANT_READ_URI_PERMISSION == 0) return false
        return try {
            resolver.takePersistableUriPermission(tree, modes)
            true
        } catch (_: SecurityException) { false }
    }

    fun forget(tree: Uri) {
        val grant = resolver.persistedUriPermissions.firstOrNull { it.uri == tree } ?: return
        val flags = (if (grant.isReadPermission) Intent.FLAG_GRANT_READ_URI_PERMISSION else 0) or
            (if (grant.isWritePermission) Intent.FLAG_GRANT_WRITE_URI_PERMISSION else 0)
        resolver.releasePersistableUriPermission(tree, flags)
    }

    fun root(tree: Uri): Doc {
        if (!DocumentsContract.isTreeUri(tree)) throw IOException()
        return query(DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree)))
            .singleOrNull()?.takeIf { it.directory } ?: throw IOException()
    }

    fun children(folder: Doc): List<Doc> = query(DocumentsContract.buildChildDocumentsUriUsingTree(folder.uri,
        DocumentsContract.getDocumentId(folder.uri)))

    private fun query(uri: Uri): List<Doc> = resolver.query(uri, columns, null, null, null)?.use { cursor ->
        if (cursor.extras.getBoolean(DocumentsContract.EXTRA_LOADING) ||
            cursor.extras.getString(DocumentsContract.EXTRA_ERROR) != null) throw IOException()
        buildList {
            while (cursor.moveToNext()) {
                val id = cursor.getString(0) ?: throw IOException()
                add(Doc(DocumentsContract.buildDocumentUriUsingTree(uri, id), cursor.getString(1) ?: id,
                    cursor.getString(2) ?: "application/octet-stream",
                    if (cursor.isNull(3)) null else cursor.getLong(3).takeIf { it >= 0 },
                    if (cursor.isNull(4)) null else cursor.getLong(4).takeIf { it > 0 },
                    cursor.getInt(5)))
            }
        }
    } ?: throw IOException()

    fun displayName(uri: Uri): String? = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
        ?.use { if (it.moveToFirst()) it.getString(0) else null }

    fun input(uri: Uri): InputStream {
        if (uri.scheme != ContentResolver.SCHEME_CONTENT) throw IOException()
        return resolver.openInputStream(uri) ?: throw IOException()
    }

    private fun output(uri: Uri): OutputStream = resolver.openOutputStream(uri, "wt") ?: throw IOException()

    fun create(folder: Doc, name: String, mime: String, keepBoth: Boolean = false): Doc {
        if (!validName(name)) throw InvalidName()
        if (!folder.supports(Document.FLAG_DIR_SUPPORTS_CREATE)) throw IOException()
        val siblings = children(folder)
        val names = siblings.mapTo(hashSetOf()) { it.name }
        val actualName = if (keepBoth) freeName(name, names) else name
        if (!keepBoth && names.any { nameKey(it) == nameKey(name) }) throw NameTaken()
        val returned = DocumentsContract.createDocument(resolver, folder.uri, mime, actualName) ?: throw IOException()
        if (returned.authority != folder.uri.authority) throw PartialOutput()
        val identity = returned.authority to DocumentsContract.getDocumentId(returned)
        if (identity == folder.identity || siblings.any { it.identity == identity }) throw PartialOutput()
        val created = children(folder).singleOrNull { it.identity == identity } ?: throw PartialOutput()
        return cleanOnFailure({ remove(created.uri) }) {
            if ((!keepBoth && created.name != actualName) || created.directory != (mime == Document.MIME_TYPE_DIR) ||
                names.any { nameKey(it) == nameKey(created.name) }) throw NameTaken()
            created
        }
    }

    fun rename(parent: Doc, doc: Doc, name: String) {
        if (!validName(name)) throw InvalidName()
        if (name == doc.name) return
        if (!doc.supports(Document.FLAG_SUPPORTS_RENAME)) throw IOException()
        if (children(parent).any { it.identity != doc.identity && nameKey(it.name) == nameKey(name) }) throw NameTaken()
        if (DocumentsContract.renameDocument(resolver, doc.uri, name) == null) throw IOException()
    }

    private fun remove(uri: Uri) {
        if (!DocumentsContract.deleteDocument(resolver, uri)) throw IOException()
    }

    fun delete(items: List<Doc>, progress: (Long) -> Unit) {
        for (doc in items) {
            progress(0)
            remove(doc.uri)
        }
    }

    fun write(folder: Doc, name: String, mime: String, keepBoth: Boolean = true, checkpoint: () -> Unit = {}, action: (OutputStream) -> Unit): Doc {
        val doc = create(folder, name, mime, keepBoth)
        return cleanOnFailure({ remove(doc.uri) }) {
            checkpoint()
            output(doc.uri).use(action)
            checkpoint()
            doc
        }
    }

    private data class Node(val doc: Doc, val children: List<Node>)

    private fun snapshot(items: List<Doc>, progress: (Long) -> Unit): List<Node> {
        val visited = mutableSetOf<Pair<String?, String>>()
        fun walk(doc: Doc, depth: Int): Node {
            progress(0)
            if (visited.size >= ZIP_ENTRY_LIMIT || depth >= ZIP_DEPTH_LIMIT) throw LimitExceeded()
            if (!visited.add(doc.identity) || doc.supports(Document.FLAG_VIRTUAL_DOCUMENT)) throw IOException()
            return Node(doc, if (doc.directory) children(doc).map { walk(it, depth + 1) } else emptyList())
        }
        return items.map { walk(it, 0) }
    }

    fun copy(items: List<Doc>, folder: Doc, progress: (Long) -> Unit) {
        val tree = snapshot(items, progress)
        fun contains(node: Node): Boolean = node.doc.identity == folder.identity || node.children.any(::contains)
        if (tree.any(::contains)) throw IOException()

        fun copyNode(node: Node, parent: Doc) {
            progress(0)
            val doc = node.doc
            if (doc.directory) {
                val target = create(parent, doc.name, Document.MIME_TYPE_DIR, keepBoth = true)
                cleanOnFailure({ remove(target.uri) }) { node.children.forEach { copyNode(it, target) } }
            } else write(parent, doc.name, doc.mime, checkpoint = { progress(0) }) { out ->
                input(doc.uri).use { pump(it, out, progress = progress) }
            }
        }
        tree.forEach { copyNode(it, folder) }
    }

    fun move(items: List<Doc>, source: Doc, destination: Doc, progress: (Long) -> Unit) {
        if (source.identity == destination.identity || source.uri.authority != destination.uri.authority ||
            items.any { !it.supports(Document.FLAG_SUPPORTS_MOVE) }) throw MoveUnsupported()
        val existing = children(destination).mapTo(hashSetOf()) { nameKey(it.name) }
        for (item in items) {
            progress(0)
            if (!existing.add(nameKey(item.name))) throw NameTaken()
            if (item.directory && (item.identity == destination.identity ||
                    DocumentsContract.isChildDocument(resolver, item.uri, destination.uri))) throw MoveUnsupported()
        }
        for (item in items) {
            progress(0)
            if (children(destination).any { nameKey(it.name) == nameKey(item.name) }) throw NameTaken()
            if (DocumentsContract.moveDocument(resolver, item.uri, source.uri, destination.uri) == null) throw MoveUnsupported()
        }
    }

    fun createZip(items: List<Doc>, destination: Doc, name: String, progress: (Long) -> Unit): Doc {
        val tree = snapshot(items, progress)
        val sources = buildList {
            fun addNode(node: Node, prefix: String) {
                val path = prefix + node.doc.name
                if (!validName(node.doc.name)) throw InvalidName()
                if (node.doc.directory) {
                    add(ZipSource("$path/"))
                    node.children.forEach { addNode(it, "$path/") }
                } else add(ZipSource(path) { input(node.doc.uri) })
            }
            tree.forEach { addNode(it, "") }
        }
        return write(destination, name, "application/zip", checkpoint = { progress(0) }) { writeZip(it, sources, progress) }
    }

    fun <T> withLocalCopy(uri: Uri, suffix: String, progress: (Long) -> Unit, action: (File) -> T): T {
        if (!cachePrepared) {
            if (!cache.isDirectory && !cache.mkdir()) throw IOException()
            cache.listFiles()?.filter { it.isFile && it.name.startsWith("filelab-") }?.forEach { it.delete() }
            cachePrepared = true
        }
        val file = File.createTempFile("filelab-", suffix, cache)
        try {
            input(uri).use { source -> file.outputStream().use { pump(source, it, ZIP_INPUT_LIMIT, progress) } }
            return action(file)
        } finally {
            file.delete()
        }
    }

    fun archiveEntries(uri: Uri, progress: (Long) -> Unit): List<ArchiveItem> =
        withLocalCopy(uri, ".zip", progress) { file ->
            ZipFile(file).use { zip ->
                checkedEntries(zip, checkpoint = { progress(0) }).map { ArchiveItem(it.name, it.size, it.isDirectory) }
            }
        }

    fun extract(uri: Uri, destination: Doc, selected: Set<String>?, progress: (Long) -> Unit): Doc {
        val named = displayName(uri)?.let { if (it.endsWith(".zip", true)) it.dropLast(4) else it }
        val name = named?.takeIf(::validName) ?: "ZIP"
        return withLocalCopy(uri, ".zip", progress) { file ->
            ZipFile(file).use { zip ->
                val all = checkedEntries(zip, checkpoint = { progress(0) })
                val entries = if (selected == null) all else all.filter { it.name in selected }
                if (selected != null && entries.size != selected.size) throw InvalidArchive()
                val root = create(destination, name, Document.MIME_TYPE_DIR, keepBoth = true)
                cleanOnFailure({ remove(root.uri) }) {
                    val directories = mutableMapOf(emptyList<String>() to root)
                    var remaining = ZIP_EXPANDED_LIMIT
                    for (entry in entries) {
                        progress(0)
                        val parts = archivePath(entry.name)
                        var parent = root
                        val depth = if (entry.isDirectory) parts.size else parts.size - 1
                        for (i in 1..depth) {
                            val path = parts.take(i)
                            parent = directories.getOrPut(path) { create(parent, parts[i - 1], Document.MIME_TYPE_DIR) }
                        }
                        if (!entry.isDirectory) {
                            val leaf = parts.last()
                            val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(nameKey(leaf.substringAfterLast('.', "")))
                            write(parent, leaf, mime ?: "application/octet-stream", keepBoth = false, checkpoint = { progress(0) }) { out ->
                                remaining -= readEntry(zip, entry, out, remaining, progress)
                            }
                        }
                    }
                    progress(0)
                    root
                }
            }
        }
    }
}

internal data class ArchiveItem(val name: String, val size: Long, val directory: Boolean)
