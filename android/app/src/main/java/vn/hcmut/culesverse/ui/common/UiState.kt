package vn.hcmut.culesverse.ui.common

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import vn.hcmut.culesverse.domain.model.ApiError
import vn.hcmut.culesverse.domain.model.Page

/** The three states every screen shows (NFR-04: loading, content, error with retry). */
sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val error: ApiError) : UiState<Nothing>
}

/** Repositories fail only with ApiError; anything else is turned into one so the UI can always show it. */
fun Throwable.asApiError(): ApiError = this as? ApiError ?: ApiError("UNKNOWN", message ?: toString())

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
 */
open class LoadViewModel<T>(private val loader: suspend () -> Result<T>) : ViewModel() {
    protected val _state = MutableStateFlow<UiState<T>>(UiState.Loading)
    val state: StateFlow<UiState<T>> = _state.asStateFlow()

    init { load() }

    fun load(showSpinner: Boolean = true) {
        if (showSpinner) _state.value = UiState.Loading
        viewModelScope.launch {
            loader()
                .onSuccess { _state.value = UiState.Success(it) }
                .onFailure { _state.value = UiState.Error(it.asApiError()) }
        }
    }

    /** Replace the loaded value after a successful action (vote, attend...) without reloading. */
    fun update(transform: (T) -> T) {
        val s = _state.value
        if (s is UiState.Success) _state.value = UiState.Success(transform(s.data))
    }
}

/** A cursor-paginated list ({ items, nextCursor }) with "load more". */
data class PagedList<T>(val items: List<T>, val nextCursor: String?, val loadingMore: Boolean = false)

open class PagedViewModel<T>(private val loader: suspend (cursor: String?) -> Result<Page<T>>) : ViewModel() {
    private val _state = MutableStateFlow<UiState<PagedList<T>>>(UiState.Loading)
    val state: StateFlow<UiState<PagedList<T>>> = _state.asStateFlow()

    init { refresh() }

    fun refresh() {
        _state.value = UiState.Loading
        viewModelScope.launch {
            loader(null)
                .onSuccess { _state.value = UiState.Success(PagedList(it.items, it.nextCursor)) }
                .onFailure { _state.value = UiState.Error(it.asApiError()) }
        }
    }

    fun loadMore() {
        val current = (_state.value as? UiState.Success)?.data ?: return
        val cursor = current.nextCursor ?: return
        if (current.loadingMore) return
        _state.value = UiState.Success(current.copy(loadingMore = true))
        viewModelScope.launch {
            loader(cursor)
                .onSuccess { _state.value = UiState.Success(PagedList(current.items + it.items, it.nextCursor)) }
                .onFailure { _state.value = UiState.Success(current) }
        }
    }

    fun replaceItem(predicate: (T) -> Boolean, transform: (T) -> T) {
        val current = (_state.value as? UiState.Success)?.data ?: return
        _state.value = UiState.Success(current.copy(items = current.items.map { if (predicate(it)) transform(it) else it }))
    }
}
