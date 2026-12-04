package vn.hcmut.culesverse.ui.common

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import vn.hcmut.culesverse.domain.model.ApiError
import vn.hcmut.culesverse.domain.model.Cached
import vn.hcmut.culesverse.domain.model.Page

/** The three states every screen shows (NFR-04: loading, content, error with retry). */
sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>

    /**
     * Content on screen. NFR-02/03 extras:
     * [updatedAt] when this data came from the server (epoch ms; for a saved copy, the time it was saved),
     * [refreshing] a reload is running while the content stays visible,
     * [refreshError] the last reload failed; the content shown is the previous one.
     */
    data class Success<T>(
        val data: T,
        val updatedAt: Long = System.currentTimeMillis(),
        val refreshing: Boolean = false,
        val refreshError: ApiError? = null,
    ) : UiState<T>

    data class Error(val error: ApiError) : UiState<Nothing>
}

/** Repositories fail only with ApiError; anything else is turned into one so the UI can always show it. */
fun Throwable.asApiError(): ApiError = this as? ApiError ?: ApiError("UNKNOWN", message ?: toString())

/** Starting a reload: keep the content if there is some (NFR-03), otherwise show the skeleton. */
fun <T> UiState<T>.reloading(showProgress: Boolean = true): UiState<T> =
    if (this is UiState.Success) copy(refreshing = showProgress, refreshError = null) else UiState.Loading

/** A reload failed: keep the content and its time, add the error (banner with Retry); with no content, show the error state. */
fun <T> UiState<T>.failedWith(error: ApiError): UiState<T> =
    if (this is UiState.Success) copy(refreshing = false, refreshError = error) else UiState.Error(error)

/** A saved copy shown while the server is asked for fresh data (NFR-02 cache-first). */
fun <T> Cached<T>.asRefreshingState(): UiState.Success<T> = UiState.Success(data, updatedAt = savedAt, refreshing = true)

/**
 * Builds one screen value from several repository calls (they can run in parallel with async).
 * Inside [block], getOrThrow() stops at the first failed call; that ApiError becomes the result.
 */
suspend fun <T> combineResults(block: suspend CoroutineScope.() -> T): Result<T> =
    try {
        Result.success(coroutineScope { block() })
    } catch (e: ApiError) {
        Result.failure(e)
    }

/**
 * A ViewModel that loads one value from a repository, with reload.
 * Most read-only screens are just `LoadViewModel { repo.standings(id) }`.
 * A reload keeps the loaded value on screen; if it fails, the value stays and a banner offers Retry.
 */
open class LoadViewModel<T>(private val loader: suspend () -> Result<T>) : ViewModel() {
    protected val _state = MutableStateFlow<UiState<T>>(UiState.Loading)
    val state: StateFlow<UiState<T>> = _state.asStateFlow()
    private var job: Job? = null

    init { load() }

    /** [showSpinner] = false after an action (vote, review...): reload quietly, without a progress bar. */
    fun load(showSpinner: Boolean = true) {
        job?.cancel() // a newer load replaces an older one still running
        _state.value = _state.value.reloading(showProgress = showSpinner)
        job = viewModelScope.launch {
            loader()
                .onSuccess { _state.value = UiState.Success(it) }
                .onFailure { _state.value = _state.value.failedWith(it.asApiError()) }
        }
    }

    /** Replace the loaded value after a successful action (vote, attend...) without reloading. */
    fun update(transform: (T) -> T) {
        val s = _state.value
        if (s is UiState.Success) _state.value = s.copy(data = transform(s.data))
    }
}

/** A cursor-paginated list ({ items, nextCursor }) with "load more". */
data class PagedList<T>(val items: List<T>, val nextCursor: String?, val loadingMore: Boolean = false)

/**
 * A paginated list. With [saved] (news, fixtures) it is cache-first (NFR-02): the copy saved on the
 * device is shown at once, then the first page is requested; if that fails the saved copy stays.
 */
open class PagedViewModel<T>(
    private val loader: suspend (cursor: String?) -> Result<Page<T>>,
    private val saved: (suspend () -> Cached<List<T>>?)? = null,
) : ViewModel() {
    private val _state = MutableStateFlow<UiState<PagedList<T>>>(UiState.Loading)
    val state: StateFlow<UiState<PagedList<T>>> = _state.asStateFlow()
    private var job: Job? = null

    init { refresh() }

    /** [showProgress] = false for a quiet reload (live matches every 30 s): no progress bar. */
    fun refresh(showProgress: Boolean = true) {
        job?.cancel()
        _state.value = _state.value.reloading(showProgress)
        job = viewModelScope.launch {
            if (_state.value is UiState.Loading) {
                // Nothing on screen yet: show the saved copy (no "load more" until the server answers).
                saved?.invoke()?.let { copy ->
                    _state.value = Cached(PagedList(copy.data, nextCursor = null), copy.savedAt).asRefreshingState()
                }
            }
            loader(null)
                .onSuccess { _state.value = UiState.Success(PagedList(it.items, it.nextCursor)) }
                .onFailure { _state.value = _state.value.failedWith(it.asApiError()) }
        }
    }

    fun loadMore() {
        val shown = _state.value as? UiState.Success ?: return
        val current = shown.data
        val cursor = current.nextCursor ?: return
        if (current.loadingMore || shown.refreshing) return
        _state.value = shown.copy(data = current.copy(loadingMore = true))
        job = viewModelScope.launch {
            loader(cursor)
                .onSuccess { _state.value = shown.copy(data = PagedList(current.items + it.items, it.nextCursor)) }
                .onFailure { _state.value = shown } // the "Load more" button comes back: tapping it retries
        }
    }

    fun replaceItem(predicate: (T) -> Boolean, transform: (T) -> T) {
        val shown = _state.value as? UiState.Success ?: return
        val current = shown.data
        _state.value = shown.copy(data = current.copy(items = current.items.map { if (predicate(it)) transform(it) else it }))
    }
}
