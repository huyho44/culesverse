package vn.hcmut.culesverse.ui.common

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import vn.hcmut.culesverse.CulesApp
import vn.hcmut.culesverse.data.ApiError
import vn.hcmut.culesverse.data.remote.CulesApi
import vn.hcmut.culesverse.data.remote.Page
import vn.hcmut.culesverse.data.toApiError

/** The three states every screen shows (NFR-04: loading, content, error with retry). */
sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val error: ApiError) : UiState<Nothing>
}

val api: CulesApi get() = CulesApp.container.client.api

/** Runs an API call and returns its result, or the [ApiError] it failed with. */
suspend fun <T> call(block: suspend CulesApi.() -> T): Result<T> =
    try {
        Result.success(api.block())
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (e: Throwable) {
        Result.failure(e.toApiError())
    }

/**
 * A ViewModel that loads one value from the API, with reload.
 * Most read-only screens are just `LoadViewModel { matches("live") }`.
 */
open class LoadViewModel<T>(private val loader: suspend CulesApi.() -> T) : ViewModel() {
    protected val _state = MutableStateFlow<UiState<T>>(UiState.Loading)
    val state: StateFlow<UiState<T>> = _state.asStateFlow()

    init { load() }

    fun load(showSpinner: Boolean = true) {
        if (showSpinner) _state.value = UiState.Loading
        viewModelScope.launch {
            call(loader)
                .onSuccess { _state.value = UiState.Success(it) }
                .onFailure { _state.value = UiState.Error(it as ApiError) }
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

open class PagedViewModel<T>(private val loader: suspend CulesApi.(cursor: String?) -> Page<T>) : ViewModel() {
    private val _state = MutableStateFlow<UiState<PagedList<T>>>(UiState.Loading)
    val state: StateFlow<UiState<PagedList<T>>> = _state.asStateFlow()

    init { refresh() }

    fun refresh() {
        _state.value = UiState.Loading
        viewModelScope.launch {
            call { loader(null) }
                .onSuccess { _state.value = UiState.Success(PagedList(it.items, it.nextCursor)) }
                .onFailure { _state.value = UiState.Error(it as ApiError) }
        }
    }

    fun loadMore() {
        val current = (_state.value as? UiState.Success)?.data ?: return
        val cursor = current.nextCursor ?: return
        if (current.loadingMore) return
        _state.value = UiState.Success(current.copy(loadingMore = true))
        viewModelScope.launch {
            call { loader(cursor) }
                .onSuccess { _state.value = UiState.Success(PagedList(current.items + it.items, it.nextCursor)) }
                .onFailure { _state.value = UiState.Success(current) }
        }
    }

    fun replaceItem(predicate: (T) -> Boolean, transform: (T) -> T) {
        val current = (_state.value as? UiState.Success)?.data ?: return
        _state.value = UiState.Success(current.copy(items = current.items.map { if (predicate(it)) transform(it) else it }))
    }
}
