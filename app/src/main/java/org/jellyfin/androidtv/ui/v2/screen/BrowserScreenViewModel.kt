package org.jellyfin.androidtv.ui.v2.screen

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.jellyfin.androidtv.data.repository.ItemRepository
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.client.exception.ApiClientException
import org.jellyfin.sdk.api.client.extensions.itemsApi
import org.jellyfin.sdk.api.client.extensions.playlistsApi
import org.jellyfin.sdk.api.client.extensions.userLibraryApi
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.ItemSortBy
import org.jellyfin.sdk.model.api.SortOrder
import timber.log.Timber
import java.util.UUID

internal data class BrowserScreenUiState(
	val parent: BaseItemDto? = null,
	val items: List<BaseItemDto> = emptyList(),
	val hasMore: Boolean = true,
	val loadFailed: Boolean = false,
	val initialLoadComplete: Boolean = false,
)

internal class BrowserScreenViewModel(
	private val api: ApiClient,
	private val parentId: UUID,
) : ViewModel() {
	private val _uiState = MutableStateFlow(BrowserScreenUiState())
	val uiState = _uiState.asStateFlow()

	private val loadMutex = Mutex()
	private var refreshPending = false

	suspend fun loadThrough(itemCount: Int, refresh: Boolean = false) = loadMutex.withLock {
		refreshPending = refreshPending || refresh
		val cached = _uiState.value
		if (!refreshPending && (!cached.hasMore || cached.items.size >= itemCount)) return@withLock

		_uiState.value = cached.copy(loadFailed = false)
		try {
			val folder = cached.parent?.takeUnless { refreshPending } ?: withContext(Dispatchers.IO) {
				api.userLibraryApi.getItem(itemId = parentId).content
			}
			val sortBy = when (folder.type) {
				BaseItemKind.SERIES, BaseItemKind.SEASON, BaseItemKind.MUSIC_ALBUM -> numberedSort
				else -> listOf(ItemSortBy.SORT_NAME)
			}

			val targetCount = maxOf(itemCount, cached.items.size)
			val loadedItems = if (refreshPending) mutableListOf() else cached.items.toMutableList()
			var moreItems = refreshPending || cached.hasMore
			if (!refreshPending) _uiState.value = _uiState.value.copy(parent = folder)

			while (moreItems && loadedItems.size < targetCount) {
				val startIndex = loadedItems.size
				val page = withContext(Dispatchers.IO) {
					if (folder.type == BaseItemKind.PLAYLIST) {
						api.playlistsApi.getPlaylistItems(
							playlistId = parentId,
							startIndex = startIndex,
							limit = PAGE_SIZE,
							fields = ItemRepository.browseFields,
						).content
					} else {
						api.itemsApi.getItems(
							parentId = parentId,
							startIndex = startIndex,
							limit = PAGE_SIZE,
							sortBy = sortBy,
							sortOrder = listOf(SortOrder.ASCENDING),
							fields = ItemRepository.browseFields,
						).content
					}
				}
				loadedItems += page.items
				moreItems = page.items.isNotEmpty() && loadedItems.size < page.totalRecordCount
				if (!refreshPending) {
					_uiState.value = _uiState.value.copy(items = loadedItems.toList(), hasMore = moreItems)
				}
			}
			// Replace the cached results together once the refreshed range is ready.
			_uiState.value = BrowserScreenUiState(
				parent = folder,
				items = loadedItems.toList(),
				hasMore = moreItems,
				initialLoadComplete = true,
			)
			refreshPending = false
		} catch (error: ApiClientException) {
			Timber.w(error, "Unable to browse folder %s", parentId)
			_uiState.value = _uiState.value.copy(loadFailed = true, initialLoadComplete = true)
		}
	}

	companion object {
		const val PAGE_SIZE = 60
		private val numberedSort = listOf(ItemSortBy.PARENT_INDEX_NUMBER, ItemSortBy.INDEX_NUMBER, ItemSortBy.SORT_NAME)
	}
}
