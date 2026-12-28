package org.jellyfin.androidtv.ui.v2.screen

import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import coil3.compose.AsyncImage
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.data.service.BackgroundService
import org.jellyfin.androidtv.ui.base.Icon
import org.jellyfin.androidtv.ui.base.JellyfinTheme
import org.jellyfin.androidtv.ui.base.Text
import org.jellyfin.androidtv.ui.base.button.Button
import org.jellyfin.androidtv.ui.base.indication.FocusBorderIndication
import org.jellyfin.androidtv.ui.composable.item.ItemCard
import org.jellyfin.androidtv.ui.composable.item.ItemCardBaseItemOverlay
import org.jellyfin.androidtv.ui.navigation.LocalRouter
import org.jellyfin.androidtv.ui.navigation.focus.focusKey
import org.jellyfin.androidtv.ui.v2.Routes
import org.jellyfin.androidtv.ui.v2.composable.Navigation
import org.jellyfin.androidtv.ui.v2.composable.NavigationLayout
import org.jellyfin.androidtv.ui.v2.extension.icon
import org.jellyfin.androidtv.util.apiclient.albumPrimaryImage
import org.jellyfin.androidtv.util.apiclient.getUrl
import org.jellyfin.androidtv.util.apiclient.itemBackdropImages
import org.jellyfin.androidtv.util.apiclient.itemImages
import org.jellyfin.androidtv.util.apiclient.seriesPrimaryImage
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.CollectionType
import org.jellyfin.sdk.model.api.ImageType
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinActivityViewModel
import org.koin.core.parameter.parametersOf
import java.util.UUID

@Composable
fun BrowserScreen(parentId: UUID) {
	val viewModel = koinActivityViewModel<BrowserScreenViewModel>(key = "browser:$parentId") { parametersOf(parentId) }
	val browser by viewModel.uiState.collectAsStateWithLifecycle()
	val backgroundService = koinInject<BackgroundService>()
	val router = LocalRouter.current
	val lifecycle = LocalLifecycleOwner.current.lifecycle
	val gridState = rememberLazyGridState()
	var requestedItemCount by rememberSaveable(parentId) { mutableIntStateOf(BrowserScreenViewModel.PAGE_SIZE) }
	var retryCount by remember { mutableIntStateOf(0) }

	LaunchedEffect(viewModel, lifecycle) {
		// Start a brand-new browse before its enter animation finishes.
		var initialRequest = if (viewModel.uiState.value.initialLoadComplete) null else requestedItemCount to retryCount
		initialRequest?.let { viewModel.loadThrough(it.first) }

		lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
			var refresh = initialRequest == null
			snapshotFlow { requestedItemCount to retryCount }.collect { request ->
				if (request != initialRequest) viewModel.loadThrough(request.first, refresh)
				initialRequest = null
				refresh = false
			}
		}
	}

	LaunchedEffect(viewModel, gridState) {
		snapshotFlow {
			val lastVisibleIndex = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
			val loadedCount = browser.items.size
			val nearEnd = lastVisibleIndex >= browser.items.lastIndex - 12
			if (browser.hasMore && !browser.loadFailed && loadedCount >= requestedItemCount && nearEnd) {
				loadedCount + BrowserScreenViewModel.PAGE_SIZE
			} else {
				maxOf(requestedItemCount, loadedCount)
			}
		}.collect { itemCount ->
			requestedItemCount = itemCount
		}
	}

	val artwork = when (browser.parent?.type) {
		BaseItemKind.SERIES -> BrowserArtwork.Poster
		BaseItemKind.SEASON -> BrowserArtwork.Landscape
		BaseItemKind.MUSIC_ALBUM, BaseItemKind.PLAYLIST -> BrowserArtwork.Square
		else -> when (browser.parent?.collectionType) {
			CollectionType.MOVIES, CollectionType.TVSHOWS, CollectionType.BOXSETS -> BrowserArtwork.Poster
			CollectionType.MUSIC -> BrowserArtwork.Square
			else -> BrowserArtwork.Landscape
		}
	}
	val items = browser.items
	val itemKeys = remember(items) {
		val occurrences = mutableMapOf<String, Int>()
		items.map { item ->
			val id = item.playlistItemId ?: item.id.toString()
			val occurrence = occurrences.getOrDefault(id, 0)
			occurrences[id] = occurrence + 1
			"item_${id}_$occurrence"
		}
	}

	NavigationLayout(navigation = { Navigation(initialFocus = browser.items.isEmpty() && !browser.hasMore && !browser.loadFailed) }) {
		Column(Modifier.fillMaxSize()) {
			browser.parent?.name?.let { title ->
				Text(
					text = title,
					color = JellyfinTheme.colorScheme.listHeader,
					style = JellyfinTheme.typography.listHeadline,
					modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 16.dp),
					maxLines = 1,
					overflow = TextOverflow.Ellipsis,
				)
			}
			// Give the grid its restored item range before applying its saved scroll position.
			if (!browser.initialLoadComplete) {
				Text(stringResource(R.string.loading), modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp))
				return@Column
			}
			LazyVerticalGrid(
				columns = GridCells.Adaptive(artwork.minWidth),
				state = gridState,
				modifier = Modifier
					.fillMaxWidth()
					.weight(1f)
					.focusRestorer(),
				contentPadding = PaddingValues(horizontal = 24.dp, vertical = 16.dp),
				horizontalArrangement = Arrangement.spacedBy(16.dp),
				verticalArrangement = Arrangement.spacedBy(16.dp),
			) {
				itemsIndexed(
					items = items,
					key = { index, _ -> itemKeys[index] },
				) { index, item ->
					val onOpen: (() -> Unit)? = if (item.id != parentId && item.isBrowsable) {
						{ router.push(Routes.BROWSER, mapOf("parentId" to item.id.toString())) }
					} else null

					BrowserCard(
						item = item,
						artwork = artwork,
						onOpen = onOpen,
						onFocus = { backgroundService.setBackground(item) },
						modifier = Modifier.focusKey(itemKeys[index], initialFocus = index == 0),
					)
				}

				when {
					browser.loadFailed -> item(key = "error", span = { GridItemSpan(maxLineSpan) }) {
						Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
							Text(stringResource(R.string.browser_load_error))
							Button(
								onClick = { retryCount++ },
								modifier = Modifier.focusKey("retry", initialFocus = browser.items.isEmpty()),
							) {
								Text(stringResource(R.string.home_rows_retry))
							}
						}
					}

					!browser.hasMore && browser.items.isEmpty() -> item(key = "empty", span = { GridItemSpan(maxLineSpan) }) {
						Text(stringResource(R.string.lbl_no_items))
					}

					browser.hasMore && browser.items.size < requestedItemCount -> item(key = "loading", span = { GridItemSpan(maxLineSpan) }) {
						Text(stringResource(R.string.loading))
					}
				}
			}
		}
	}
}

private val BaseItemDto.isBrowsable
	get() = isFolder == true || when (type) {
		BaseItemKind.FOLDER,
		BaseItemKind.BOX_SET,
		BaseItemKind.MUSIC_ALBUM,
		BaseItemKind.PHOTO_ALBUM,
		BaseItemKind.PLAYLIST,
		BaseItemKind.SEASON,
		BaseItemKind.SERIES -> true
		else -> false
	}

private enum class BrowserArtwork(val aspectRatio: Float, val minWidth: Dp) {
	Poster(2f / 3f, 112.dp),
	Landscape(16f / 9f, 160.dp),
	Square(1f, 136.dp),
}

@Composable
private fun BrowserCard(
	item: BaseItemDto,
	artwork: BrowserArtwork,
	onOpen: (() -> Unit)?,
	onFocus: () -> Unit,
	modifier: Modifier = Modifier,
) {
	val api = koinInject<ApiClient>()
	val imageUrl = remember(item, artwork, api) {
		val images = item.itemImages
		val landscapeImage = if (artwork == BrowserArtwork.Landscape) {
			images[ImageType.THUMB] ?: item.itemBackdropImages.firstOrNull()
		} else null
		val image = landscapeImage ?: images[ImageType.PRIMARY] ?: item.albumPrimaryImage ?: item.seriesPrimaryImage
		image?.getUrl(api, maxWidth = 600)
	}
	val shape = JellyfinTheme.shapes.medium
	val interactionSource = remember { MutableInteractionSource() }
	val interaction = if (onOpen == null) {
		Modifier.focusable(interactionSource = interactionSource)
	} else {
		Modifier.clickable(interactionSource = interactionSource, indication = null, role = Role.Button, onClick = onOpen)
	}

	Column(
		modifier = modifier
			.onFocusChanged { if (it.isFocused) onFocus() }
			.then(interaction),
		verticalArrangement = Arrangement.spacedBy(6.dp),
	) {
		ItemCard(
			shape = shape,
			modifier = Modifier
				.aspectRatio(artwork.aspectRatio)
				.indication(
					interactionSource = interactionSource,
					indication = FocusBorderIndication(
						width = 2.dp,
						color = JellyfinTheme.colorScheme.onBackground,
						shape = shape,
					),
				),
			image = {
				Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
					val icon = when {
						item.collectionType != null -> item.collectionType.icon
						item.isBrowsable -> R.drawable.ic_folder
						item.type == BaseItemKind.AUDIO -> R.drawable.ic_music_note
						item.type == BaseItemKind.PHOTO -> R.drawable.ic_photo
						else -> R.drawable.ic_movie
					}
					Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(40.dp))
					AsyncImage(
						model = imageUrl,
						contentDescription = null,
						contentScale = ContentScale.Crop,
						modifier = Modifier.fillMaxSize(),
					)
				}
			},
			overlay = { ItemCardBaseItemOverlay(item) },
		)
		Text(
			text = item.name.orEmpty(),
			color = JellyfinTheme.colorScheme.listHeader,
			minLines = 2,
			maxLines = 2,
			overflow = TextOverflow.Ellipsis,
		)
	}
}
