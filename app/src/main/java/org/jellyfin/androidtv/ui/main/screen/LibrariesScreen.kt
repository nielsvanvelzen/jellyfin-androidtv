package org.jellyfin.androidtv.ui.main.screen

import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImagePainter
import coil3.compose.rememberAsyncImagePainter
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.constant.ImageType
import org.jellyfin.androidtv.ui.base.Icon
import org.jellyfin.androidtv.ui.base.JellyfinTheme
import org.jellyfin.androidtv.ui.base.Text
import org.jellyfin.androidtv.ui.base.button.ButtonBase
import org.jellyfin.androidtv.ui.itemhandling.BaseItemDtoBaseRowItem
import org.jellyfin.androidtv.ui.itemhandling.ItemLauncherHelper
import org.jellyfin.androidtv.ui.main.NavigationViewModel
import org.jellyfin.androidtv.ui.main.composable.Navigation
import org.jellyfin.androidtv.ui.main.composable.NavigationLayout
import org.jellyfin.androidtv.ui.main.composable.libraryIcon
import org.jellyfin.androidtv.ui.navigation.focus.focusKey
import org.jellyfin.androidtv.util.apiclient.getUrl
import org.jellyfin.androidtv.util.apiclient.itemBackdropImages
import org.jellyfin.sdk.api.client.ApiClient
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinActivityViewModel

@Composable
fun LibrariesScreen() {
	val viewModel = koinActivityViewModel<NavigationViewModel>()
	val userViews by viewModel.userViews.collectAsStateWithLifecycle()
	val libraries = userViews.orEmpty()
	val isEmpty = userViews?.isEmpty() == true
	val context = LocalContext.current
	val api = koinInject<ApiClient>()

	NavigationLayout(
		navigation = { Navigation(initialFocus = isEmpty) },
	) {
		LazyVerticalGrid(
			columns = GridCells.Adaptive(160.dp),
			modifier = Modifier
				.fillMaxSize()
				.focusRestorer(),
			contentPadding = PaddingValues(horizontal = 24.dp, vertical = 16.dp),
			horizontalArrangement = Arrangement.spacedBy(16.dp),
			verticalArrangement = Arrangement.spacedBy(16.dp),
		) {
			item(key = "header", span = { GridItemSpan(maxLineSpan) }) {
				Text(
					text = stringResource(R.string.pref_libraries),
					color = JellyfinTheme.colorScheme.listHeader,
					style = JellyfinTheme.typography.listHeadline,
				)
			}
			if (libraries.isEmpty()) {
				item(key = "status", span = { GridItemSpan(maxLineSpan) }) {
					Text(stringResource(if (isEmpty) R.string.lbl_no_items else R.string.loading))
				}
			}
			itemsIndexed(libraries, key = { _, library -> library.id.toString() }) { index, library ->
				val imageUrl = remember(library, api) {
					val image = BaseItemDtoBaseRowItem(library).getImage(ImageType.THUMB)
						?: library.itemBackdropImages.firstOrNull()
					image?.getUrl(api, maxWidth = 600)
				}
				val artwork = rememberAsyncImagePainter(imageUrl, contentScale = ContentScale.Crop)
				val artworkState by artwork.state.collectAsStateWithLifecycle()
				val shape = JellyfinTheme.shapes.medium
				var focused by remember { mutableStateOf(false) }
				ButtonBase(
					onClick = { ItemLauncherHelper.launchUserView(context, library) },
					shape = shape,
					modifier = Modifier
						.aspectRatio(16f / 9f)
						.focusKey("library_${library.id}", initialFocus = index == 0)
						.onFocusChanged { focused = it.isFocused }
						.border(2.dp, if (focused) JellyfinTheme.colorScheme.onBackground else Color.Transparent, shape),
				) {
					if (artworkState is AsyncImagePainter.State.Success) {
						Image(
							painter = artwork,
							contentDescription = library.name,
							contentScale = ContentScale.Crop,
							modifier = Modifier.fillMaxSize(),
						)
					} else {
						Column(
							modifier = Modifier
								.align(Alignment.Center)
								.padding(horizontal = 8.dp),
							horizontalAlignment = Alignment.CenterHorizontally,
							verticalArrangement = Arrangement.spacedBy(4.dp),
						) {
							Icon(
								painter = painterResource(library.collectionType.libraryIcon),
								contentDescription = null,
								modifier = Modifier.size(32.dp),
							)
							Text(
								text = library.name.orEmpty(),
								textAlign = TextAlign.Center,
								maxLines = 2,
								overflow = TextOverflow.Ellipsis,
							)
						}
					}
				}
			}
		}
	}
}
