package org.jellyfin.androidtv.ui.v2.screen

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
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

internal class BrowserState(
	private val api: ApiClient,
	private val parentId: UUID,
) {
	var parent by mutableStateOf<BaseItemDto?>(null)
		private set
	var items by mutableStateOf<List<BaseItemDto>>(emptyList())
		private set
	var hasMore by mutableStateOf(true)
		private set
	var loadFailed by mutableStateOf(false)
		private set

	suspend fun loadThrough(itemCount: Int) {
		loadFailed = false
		try {
			val folder = parent ?: withContext(Dispatchers.IO) {
				api.userLibraryApi.getItem(itemId = parentId).content
			}.also { parent = it }
			val sortBy = when (folder.type) {
				BaseItemKind.SERIES, BaseItemKind.SEASON, BaseItemKind.MUSIC_ALBUM -> numberedSort
				else -> listOf(ItemSortBy.SORT_NAME)
			}

			while (hasMore && items.size < itemCount) {
				val startIndex = items.size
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
				items += page.items
				hasMore = page.items.isNotEmpty() && items.size < page.totalRecordCount
			}
		} catch (error: ApiClientException) {
			Timber.w(error, "Unable to browse folder %s", parentId)
			loadFailed = true
		}
	}

	companion object {
		const val PAGE_SIZE = 60
		private val numberedSort = listOf(ItemSortBy.PARENT_INDEX_NUMBER, ItemSortBy.INDEX_NUMBER, ItemSortBy.SORT_NAME)
	}
}
