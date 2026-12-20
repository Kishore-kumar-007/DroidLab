package com.nammagamingtamil.droidlab.feature.filelab

import android.app.Application
import android.net.Uri
import android.os.SystemClock
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.nammagamingtamil.droidlab.R
import java.io.IOException
import java.util.zip.ZipException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal data class FileTaskState(
    val busy: Boolean = false,
    val cancelling: Boolean = false,
    val bytes: Long = 0,
    @StringRes val operation: Int = R.string.fl_working,
    @StringRes val message: Int? = null,
)

internal class FileTaskRunner(
    private val scope: CoroutineScope,
    private val io: CoroutineDispatcher = Dispatchers.IO,
    private val nowMs: () -> Long = { SystemClock.elapsedRealtime() },
) {
    private var job: Job? = null

    fun <T> run(
        work: (progress: (Long) -> Unit) -> T,
        @StringRes success: Int? = null,
        @StringRes ioError: Int = R.string.fl_io_error,
        @StringRes operation: Int = R.string.fl_working,
        onState: (FileTaskState) -> Unit,
        result: (T) -> Unit = {},
    ): Boolean {
        if (job != null) return false
        onState(FileTaskState(busy = true, operation = operation))
        var launched: Job? = null
        launched = scope.launch(start = CoroutineStart.LAZY) {
            var outcome: Result<T>? = null
            var failureMessage: Int? = null
            try {
                val value = withContext(io) {
                    var total = 0L
                    var lastUpdate = 0L
                    work { amount ->
                        ensureActive()
                        total += amount
                        val now = nowMs()
                        if (now - lastUpdate >= 120 && amount != 0L) {
                            onState(FileTaskState(busy = true, bytes = total, operation = operation))
                            lastUpdate = now
                        }
                    }
                }
                outcome = Result.success(value)
            } catch (cancelled: CancellationException) {
                failureMessage = R.string.fl_cancelled
                throw cancelled
            } catch (e: Exception) {
                failureMessage = when (e) {
                    is InvalidName -> R.string.fl_invalid_name
                    is NameTaken -> R.string.fl_duplicate
                    is UnsupportedArchive -> R.string.fl_unsupported_archive
                    is InvalidArchive, is ZipException -> R.string.fl_bad_archive
                    is LimitExceeded -> R.string.fl_limit
                    is BatchFailure -> R.string.fl2_batch
                    is PartialOutput -> R.string.fl_partial
                    is MoveUnsupported -> R.string.fl_move_unsupported
                    is SecurityException -> R.string.fl_access_lost
                    is IOException -> ioError
                    else -> ioError
                }
            } finally {
                if (job === launched) {
                    job = null
                    onState(FileTaskState(busy = false, cancelling = false, message = failureMessage))
                }
            }
            outcome?.onSuccess { value ->
                onState(FileTaskState(busy = false, cancelling = false, message = success))
                result(value)
            }
        }
        job = launched
        launched.start()
        return true
    }

    fun cancel(onCancelling: () -> Unit) {
        if (job?.isActive == true) {
            onCancelling()
            job?.cancel()
        }
    }
}

internal class FileLabModel(app: Application) : AndroidViewModel(app) {
    val explorer = ExplorerState()
    val previews = FilePreviews(app)
    private val settings = FileViews(app)
    val views = settings.data.stateIn(viewModelScope, SharingStarted.Eagerly, ViewOptions() to emptySet<String>())
    fun preference(change: suspend FileViews.() -> Unit) {
        viewModelScope.launch {
            try { settings.change() } catch (_: IOException) { message(R.string.fl_io_error) }
        }
    }
    val archives = ArchiveState()
    val integrity = IntegrityState()
    val apkState = ApkState()
    val documents = Documents(app)
    val apk = ApkLens(app, documents)
    private val mutable = MutableStateFlow(FileTaskState())
    val task = mutable.asStateFlow()
    private val runner = FileTaskRunner(viewModelScope)

    fun browse(uri: Uri, label: String? = null, opened: () -> Unit = {}) {
        val large = archives.large
        run({ p -> (label ?: documents.displayName(uri)) to documents.archiveEntries(uri, p, large) },
            ioError = R.string.fl_bad_archive, result = { (name, items) ->
                archives.open(uri, name, items)
                opened()
            }, operation = R.string.fl_read_archive)
    }

    fun checkFolder(folder: Doc) {
        viewModelScope.launch {
            val allowed = withContext(Dispatchers.IO) {
                val app = getApplication<Application>()
                app.checkUriPermission(folder.uri, android.os.Process.myPid(), android.os.Process.myUid(),
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) == android.content.pm.PackageManager.PERMISSION_GRANTED
            }
            if (!allowed && explorer.trail.lastOrNull() == folder) {
                explorer.trail=emptyList()
                explorer.entries=emptyList()
                explorer.selected=emptySet()
                explorer.detail=null
                explorer.clip=null
                previews.clear()
                message(R.string.fl_access_lost)
            }
        }
    }

    fun clearMessage() { mutable.update { it.copy(message = null) } }

    fun message(@StringRes message: Int) {
        mutable.update { it.copy(message = message) }
    }

    fun <T> run(
        work: (progress: (Long) -> Unit) -> T,
        @StringRes success: Int? = null,
        @StringRes ioError: Int = R.string.fl_io_error,
        @StringRes operation: Int = R.string.fl_working,
        result: (T) -> Unit = {},
    ) {
        runner.run(
            work = work,
            success = success,
            ioError = ioError,
            operation = operation,
            onState = { next ->
                mutable.update { prev ->
                    if (next.busy) next.copy(cancelling = prev.cancelling)
                    else next
                }
            },
            result = result,
        )
    }

    fun cancel() {
        runner.cancel { mutable.update { it.copy(cancelling = true) } }
    }
}