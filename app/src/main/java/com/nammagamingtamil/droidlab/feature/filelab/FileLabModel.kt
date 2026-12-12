package com.nammagamingtamil.droidlab.feature.filelab

import android.app.Application
import android.net.Uri
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.nammagamingtamil.droidlab.R
import java.io.IOException
import java.util.zip.ZipException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal data class FileTaskState(
    val busy: Boolean = false,
    val cancelling: Boolean = false,
    val bytes: Long = 0,
    @StringRes val operation: Int = R.string.fl_working,
    @StringRes val message: Int? = null,
)

internal class FileLabModel(app: Application) : AndroidViewModel(app) {
    val explorer = ExplorerState()
    val archives = ArchiveState()
    val integrity = IntegrityState()
    val apkState = ApkState()
    val documents = Documents(app)
    val apk = ApkLens(app, documents)
    private val mutable = MutableStateFlow(FileTaskState())
    val task = mutable.asStateFlow()
    private var job: Job? = null

    fun browse(uri: Uri, label: String? = null, opened: () -> Unit = {}) {
        val large = archives.large
        run({ p -> (label ?: documents.displayName(uri)) to documents.archiveEntries(uri, p, large) },
            ioError = R.string.fl_bad_archive, result = { (name, items) ->
                archives.open(uri, name, items)
                opened()
            }, operation = R.string.fl_read_archive)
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
        if (job?.isCompleted == false) return
        mutable.value = FileTaskState(busy = true, operation = operation)
        job = viewModelScope.launch {
            try {
                val value = withContext(Dispatchers.IO) {
                    var total = 0L
                    var lastUpdate = 0L
                    work { amount ->
                        ensureActive()
                        total += amount
                        val now = android.os.SystemClock.elapsedRealtime()
                        if (now - lastUpdate >= 120 && amount != 0L) {
                            mutable.update { it.copy(bytes = total) }
                            lastUpdate = now
                        }
                    }
                }
                mutable.value = FileTaskState(message = success)
                result(value)
            } catch (cancelled: CancellationException) {
                message(R.string.fl_cancelled)
                throw cancelled
            } catch (e: Exception) {
                message(when (e) {
                    is InvalidName -> R.string.fl_invalid_name
                    is NameTaken -> R.string.fl_duplicate
                    is UnsupportedArchive -> R.string.fl_unsupported_archive
                    is InvalidArchive, is ZipException -> R.string.fl_bad_archive
                    is LimitExceeded -> R.string.fl_limit
                    is PartialOutput -> R.string.fl_partial
                    is MoveUnsupported -> R.string.fl_move_unsupported
                    is SecurityException -> R.string.fl_access_lost
                    is IOException -> ioError
                    else -> ioError
                })
            } finally {
                mutable.update { it.copy(busy = false, cancelling = false) }
            }
        }
    }

    fun cancel() {
        if (job?.isActive == true) {
            mutable.update { it.copy(cancelling = true) }
            job?.cancel()
        }
    }
}
