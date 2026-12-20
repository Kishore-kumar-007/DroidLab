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
import androidx.core.content.FileProvider

internal data class Doc(
    val uri: Uri,
    override val name: String,
    val mime: String,
    override val size: Long?,
    override val modified: Long?,
    val flags: Int,
) : RowInfo {
    override val directory get() = mime == Document.MIME_TYPE_DIR
    fun supports(flag: Int) = flags and flag != 0
    val identity get() = uri.authority to DocumentsContract.getDocumentId(uri)
}

internal fun <D> verifyAndValidateCreatedDoc(
    returnedAuthority: String?,
    returnedId: String?,
    folderAuthority: String?,
    folderIdentity: Pair<String?, String>,
    siblingIdentities: Set<Pair<String?, String>>,
    findChild: (Pair<String?, String>) -> D?,
    deleteCreated: () -> Unit,
    validateCreated: (D) -> Unit,
): D {
    if (returnedAuthority != folderAuthority || returnedId == null) throw PartialOutput()
    val identity = returnedAuthority to returnedId
    if (identity == folderIdentity || identity in siblingIdentities) throw PartialOutput()
    return cleanOnFailure(deleteCreated) {
        val created = findChild(identity) ?: throw PartialOutput()
        validateCreated(created)
        created
    }
}

internal class Documents(private val context: Context) {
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
            .singleOrNull()?.takeIf { it.directory && it.identity.second == DocumentsContract.getTreeDocumentId(tree) } ?: throw IOException()
    }

    fun children(folder: Doc): List<Doc> = query(DocumentsContract.buildChildDocumentsUriUsingTree(folder.uri,
        DocumentsContract.getDocumentId(folder.uri)))

    fun resolveTrail(path: String): List<Doc> {
        val uris = path.split('\n').map(Uri::parse)
        if (uris.size !in 1..128) throw IOException()
        val tree = locations().firstOrNull {
            DocumentsContract.buildDocumentUriUsingTree(it, DocumentsContract.getTreeDocumentId(it)) == uris.first()
        } ?: throw SecurityException()
        val trail = mutableListOf(root(tree))
        for (uri in uris.drop(1)) {
            trail += children(trail.last()).singleOrNull { it.directory && it.uri == uri } ?: throw IOException()
        }
        return trail
    }

    private fun query(uri: Uri): List<Doc> = resolver.query(uri, columns, null, null, null)?.use { cursor ->
        if (cursor.extras.getBoolean(DocumentsContract.EXTRA_LOADING) ||
            cursor.extras.getString(DocumentsContract.EXTRA_ERROR) != null) throw IOException()
        val ids = hashSetOf<String>()
        buildList {
            while (cursor.moveToNext()) {
                val id = cursor.getString(0) ?: throw IOException()
                if (id.isEmpty() || !ids.add(id)) throw IOException()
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
        return verifyAndValidateCreatedDoc(
            returnedAuthority = returned.authority,
            returnedId = DocumentsContract.getDocumentId(returned),
            folderAuthority = folder.uri.authority,
            folderIdentity = folder.identity,
            siblingIdentities = siblings.mapTo(hashSetOf()) { it.identity },
            findChild = { identity -> children(folder).singleOrNull { it.identity == identity } },
            deleteCreated = { remove(returned) },
            validateCreated = { created ->
                if ((!keepBoth && created.name != actualName) || created.directory != (mime == Document.MIME_TYPE_DIR) ||
                    names.any { nameKey(it) == nameKey(created.name) }) throw NameTaken()
            },
        )
    }

    fun rename(parent: Doc, doc: Doc, name: String) {
        if (!validName(name)) throw InvalidName()
        if (name == doc.name) return
        if (!doc.supports(Document.FLAG_SUPPORTS_RENAME)) throw IOException()
        if (children(parent).any { it.identity != doc.identity && nameKey(it.name) == nameKey(name) }) throw NameTaken()
        val changed = DocumentsContract.renameDocument(resolver, doc.uri, name) ?: throw IOException()
        if (changed.authority != doc.uri.authority || children(parent).none {
                it.identity.second == DocumentsContract.getDocumentId(changed) && it.name == name && it.directory == doc.directory
            }) throw BatchFailure()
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
                val written = input(doc.uri).use { pump(it, out, progress = progress) }
                if (doc.size != null && doc.size != written) throw IOException()
            }
        }
        tree.forEach { copyNode(it, folder) }
    }

    private fun moveAcross(items: List<Doc>, source: Doc, destination: Doc, progress: (Long) -> Unit) {
        if (items.any { it.directory || !it.supports(Document.FLAG_SUPPORTS_DELETE) ||
                it.supports(Document.FLAG_VIRTUAL_DOCUMENT) }) throw MoveUnsupported()
        val names = children(destination).mapTo(hashSetOf()) { nameKey(it.name) }
        if (items.any { !names.add(nameKey(it.name)) }) throw NameTaken()
        for (item in items) {
            progress(0)
            if (item !in children(source)) throw IOException()
            val digest = java.security.MessageDigest.getInstance("SHA-256")
            val target = write(destination, item.name, item.mime, keepBoth = false, checkpoint = { progress(0) }) { out ->
                val length = java.security.DigestInputStream(input(item.uri), digest).use {
                    pump(it, out, progress = progress)
                }
                if (item.size != null && length != item.size) throw IOException()
            }
            cleanOnFailure({ remove(target.uri) }) {
                verifyMove(digest.digest().hex(), { hash(input(target.uri), progress) }, { hash(input(item.uri), progress) })
                if (item !in children(source) || children(destination).none { it.identity == target.identity && it.name == item.name })
                    throw IOException()
                progress(0)
            }
            // A provider may delete and then throw. Never roll back the verified destination here.
            try { remove(item.uri) } catch (_: Exception) { throw BatchFailure() }
        }
    }

    fun move(items: List<Doc>, source: Doc, destination: Doc, progress: (Long) -> Unit) {
        if (source.uri.authority != destination.uri.authority) return moveAcross(items, source, destination, progress)
        if (source.identity == destination.identity ||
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

    fun createZip(items: List<Doc>, destination: Doc, name: String, progress: (Long) -> Unit, level: Int = 6): Doc {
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
        return write(destination, name, "application/zip", checkpoint = { progress(0) }) { writeZip(it, sources, progress, level) }
    }

    fun <T> withLocalCopy(uri: Uri, suffix: String, progress: (Long) -> Unit, inputLimit: Long = ZIP_INPUT_LIMIT, action: (File) -> T): T {
        if (!cachePrepared) {
            if (!cache.isDirectory && !cache.mkdir()) throw IOException()
            cache.listFiles()?.filter { it.isFile && it.name.startsWith("filelab-") }?.forEach { it.delete() }
            cachePrepared = true
        }
        val file = File.createTempFile("filelab-", suffix, cache)
        try {
            input(uri).use { source -> file.outputStream().use { pump(source, it, inputLimit, progress) } }
            return action(file)
        } finally {
            file.delete()
        }
    }

    private fun <T> withArchive(uri: Uri, large: Boolean, progress: (Long) -> Unit, block: (ArchiveReader) -> T): T {
        val limits = ArchiveLimits.forOperation(large, context.cacheDir.usableSpace)
        return withLocalCopy(uri, ".archive", progress, limits.compressed) { block(ArchiveReader(it, limits)) }
    }

    fun archiveEntries(uri: Uri, progress: (Long) -> Unit, large: Boolean = false): List<ArchiveItem> =
        withArchive(uri, large, progress) { it.list(progress) }

    fun testArchive(uri: Uri, progress: (Long) -> Unit, large: Boolean = false) {
        withArchive(uri, large, progress) { reader ->
            val discard = object : OutputStream() {
                override fun write(b: Int) = Unit
                override fun write(b: ByteArray, off: Int, len: Int) = Unit
            }
            reader.visit(ArchiveVisitor { if (it.directory) null else discard }, progress)
        }
    }

    private fun mimeFor(name: String) = MimeTypeMap.getSingleton()
        .getMimeTypeFromExtension(nameKey(name.substringAfterLast('.', ""))) ?: "application/octet-stream"

    fun previewEntry(uri: Uri, name: String, progress: (Long) -> Unit, large: Boolean = false): Doc =
        withArchive(uri, large, progress) { reader ->
            val entry = reader.list(progress).singleOrNull { it.name == name && !it.directory } ?: throw InvalidArchive()
            val leaf = archivePath(name).last()
            val mime = mimeFor(leaf)
            if (!safePreviewMime(mime)) throw UnsupportedArchive()
            if (entry.size > PREVIEW_LIMIT || entry.size > context.cacheDir.usableSpace - 128 * MIB) throw LimitExceeded()
            val previews = File(context.cacheDir, "filelab-previews")
            if (!previews.isDirectory && !previews.mkdir()) throw IOException()
            // Keep only the most recent preview. Each gets a fresh URI, so older grants cannot expose a later file.
            previews.listFiles()?.forEach { old -> if (!old.deleteRecursively()) throw IOException() }
            val session = File(previews, java.util.UUID.randomUUID().toString())
            if (!session.mkdir()) throw IOException()
            val file = File(session, leaf)
            cleanOnFailure({ if (!session.deleteRecursively()) throw IOException() }) {
                reader.visit(ArchiveVisitor { item ->
                    if (item == entry) file.outputStream() else null
                }, progress)
                if (!file.isFile || file.length() != entry.size) throw InvalidArchive()
                val content = FileProvider.getUriForFile(context, context.packageName + ".filelab.preview", file)
                Doc(content, leaf, mime, file.length(), file.lastModified(), 0)
            }
        }

    fun extract(uri: Uri, destination: Doc, selected: Set<String>?, progress: (Long) -> Unit,
        folderName: String? = null, here: Boolean = false, large: Boolean = false): Doc =
        withArchive(uri, large, progress) { reader ->
            val all = reader.list(progress)
            val wanted = all.filter { selected == null || it.name in selected }.associateBy { it.name }
            if (selected != null && (selected.isEmpty() || selected.size != wanted.size)) throw InvalidArchive()
            val created = mutableListOf<Doc>()
            fun newDocument(parent: Doc, name: String, mime: String, keepBoth: Boolean): Doc =
                create(parent, name, mime, keepBoth).also { created.add(it) }
            fun rollback() {
                var incomplete = false
                for (doc in created.asReversed()) {
                    try {
                        if (doc.directory && children(doc).isNotEmpty()) incomplete = true else remove(doc.uri)
                    } catch (_: Exception) { incomplete = true }
                }
                if (incomplete) throw PartialOutput()
            }

            cleanOnFailure(::rollback) {
                val stem = displayName(uri)?.substringBeforeLast('.')?.takeIf(::validName) ?: "Archive"
                val root = if (here) destination else newDocument(destination, folderName ?: stem, Document.MIME_TYPE_DIR, true)
                val dirs = mutableMapOf(emptyList<String>() to root)
                reader.visit(ArchiveVisitor { item ->
                    if (item.name !in wanted) return@ArchiveVisitor null
                    val path = archivePath(item.name)
                    var parent = root
                    for (i in 1..(if (item.directory) path.size else path.size - 1)) {
                        progress(0)
                        parent = dirs.getOrPut(path.take(i)) {
                            newDocument(parent, path[i - 1], Document.MIME_TYPE_DIR, here && i == 1)
                        }
                    }
                    if (item.directory) null else {
                        val leaf = path.last()
                        output(newDocument(parent, leaf, mimeFor(leaf), here && path.size == 1).uri)
                    }
                }, progress)
                progress(0)
                root
            }
        }
}

internal fun safePreviewMime(mime: String): Boolean = mime == "text/plain" || mime == "application/pdf" ||
    mime in setOf("image/png", "image/jpeg", "image/webp", "image/gif", "image/bmp") ||
    mime.startsWith("audio/") || mime.startsWith("video/")
