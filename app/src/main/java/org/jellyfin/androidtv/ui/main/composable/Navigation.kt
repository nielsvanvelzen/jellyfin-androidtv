package org.jellyfin.androidtv.ui.main.composable

import androidx.activity.compose.LocalActivity
import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.plus
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.auth.repository.SessionRepository
import org.jellyfin.androidtv.auth.repository.UserRepository
import org.jellyfin.androidtv.ui.base.Icon
import org.jellyfin.androidtv.ui.base.JellyfinTheme
import org.jellyfin.androidtv.ui.base.ProfilePicture
import org.jellyfin.androidtv.ui.base.Text
import org.jellyfin.androidtv.ui.base.button.Button
import org.jellyfin.androidtv.ui.base.button.ButtonDefaults
import org.jellyfin.androidtv.ui.itemhandling.ItemLauncherHelper
import org.jellyfin.androidtv.ui.main.NavigationViewModel
import org.jellyfin.androidtv.ui.main.Routes
import org.jellyfin.androidtv.ui.navigation.ActivityDestinations
import org.jellyfin.androidtv.ui.navigation.LocalRouter
import org.jellyfin.androidtv.ui.navigation.focus.focusKey
import org.jellyfin.androidtv.ui.playback.MediaManager
import org.jellyfin.androidtv.ui.settings.compat.SettingsViewModel
import org.jellyfin.androidtv.util.apiclient.getUrl
import org.jellyfin.androidtv.util.apiclient.primaryImage
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.model.api.CollectionType
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinActivityViewModel

@Composable
private fun NavigationButton(
	onClick: () -> Unit,
	prefix: @Composable () -> Unit,
	modifier: Modifier = Modifier,
	dense: Boolean = false,
	content: @Composable () -> Unit,
) {
	val padding = when {
		dense -> PaddingValues(4.dp) + PaddingValues(end = 4.dp)
		else -> PaddingValues(8.dp)
	}
	val prefixSize = when {
		dense -> 28.dp
		else -> 20.dp
	}

	Button(
		onClick = onClick,
		colors = ButtonDefaults.colors(
			containerColor = Color.Transparent,
		),
		shape = JellyfinTheme.shapes.medium,
		contentPadding = padding,
		modifier = Modifier
			.fillMaxWidth()
			.then(modifier)
	) {
		Box(
			modifier = Modifier
				.size(prefixSize)
		) {
			prefix()
		}
		Spacer(
			modifier = Modifier
			.width(padding.calculateStartPadding(LocalLayoutDirection.current))
		)
		content()
	}
}

@Composable
fun Navigation(initialFocus: Boolean = false) {
	val viewModel = koinActivityViewModel<NavigationViewModel>()
	val loadedUserViews by viewModel.userViews.collectAsStateWithLifecycle()
	val userViews = loadedUserViews.orEmpty()
	val router = LocalRouter.current
	val settingsViewModel = koinActivityViewModel<SettingsViewModel>()
	val activity = LocalActivity.current
	val context = LocalContext.current
	val sessionRepository = koinInject<SessionRepository>()
	val mediaManager = koinInject<MediaManager>()
	val userRepository = koinInject<UserRepository>()
	val api = koinInject<ApiClient>()

	Column(
		verticalArrangement = Arrangement.spacedBy(4.dp),
		modifier = Modifier
			.padding(12.dp)
			.fillMaxHeight()
			.focusKey("navigation")
			.focusRestorer()
			.verticalScroll(rememberScrollState())
	) {

		val currentUser by userRepository.currentUser.collectAsStateWithLifecycle()
		NavigationButton(
			onClick = {
				if (activity != null && !activity.isFinishing) {
					mediaManager.clearAudioQueue()
					sessionRepository.destroyCurrentSession()
					activity.startActivity(ActivityDestinations.startup(activity))
					activity.finishAfterTransition()
				}
			},
			prefix = {
				val userImage = remember(currentUser, api) { currentUser?.primaryImage?.getUrl(api) }
				ProfilePicture(
					url = userImage,
					contentDescription = stringResource(R.string.lbl_switch_user),
					modifier = Modifier.clip(CircleShape),
				)
			},
			dense = true,
			modifier = Modifier
				.focusKey("account")
		) {
			Text(text = currentUser?.name.orEmpty(), softWrap = false, overflow = TextOverflow.Ellipsis)
		}

		Spacer(Modifier.weight(1f))

		NavigationButton(
			onClick = { router.push(Routes.SEARCH) },
			prefix = {
				Icon(
					painter = painterResource(R.drawable.ic_search),
					contentDescription = stringResource(R.string.lbl_search),
				)
			},
			modifier = Modifier.focusKey("search"),
		) {
			Text(text = stringResource(R.string.lbl_search), softWrap = false, overflow = TextOverflow.Ellipsis)
		}

		NavigationButton(
			onClick = { router.push(Routes.MAIN) },
			prefix = {
				Icon(
					painter = painterResource(R.drawable.ic_house),
					contentDescription = stringResource(R.string.lbl_home),
				)
			},
			modifier = Modifier.focusKey("home", initialFocus = initialFocus),
		) {
			Text(text = stringResource(R.string.lbl_home), softWrap = false, overflow = TextOverflow.Ellipsis)
		}

		userViews.take(5).forEach { userView ->
			NavigationButton(
				onClick = { ItemLauncherHelper.launchUserView(context, userView) },
				prefix = {
					Icon(
						painter = painterResource(userView.collectionType.libraryIcon),
						contentDescription = userView.name,
					)
				},
				modifier = Modifier.focusKey("library_${userView.id}"),
			) {
				Text(
					text = userView.name.orEmpty(),
					softWrap = false,
					overflow = TextOverflow.Ellipsis,
				)
			}
		}

		NavigationButton(
			onClick = {
				if (router.backStack.lastOrNull()?.route != Routes.LIBRARIES) router.push(Routes.LIBRARIES)
			},
			prefix = {
				Icon(painterResource(R.drawable.ic_more), contentDescription = null)
			},
			modifier = Modifier.focusKey("more"),
		) {
			Text(text = stringResource(R.string.lbl_more), softWrap = false, overflow = TextOverflow.Ellipsis)
		}

		Spacer(Modifier.weight(1f))

		NavigationButton(
			onClick = { settingsViewModel.show() },
			prefix = {
				Icon(
					painter = painterResource(R.drawable.ic_settings),
					contentDescription = stringResource(R.string.settings),
				)
			},
			modifier = Modifier.focusKey("settings"),
		) {
			Text(text = stringResource(R.string.settings), softWrap = false, overflow = TextOverflow.Ellipsis)
		}
	}
}

internal val CollectionType?.libraryIcon: Int
	@DrawableRes get() = when (this) {
		CollectionType.MOVIES -> R.drawable.ic_movie
		CollectionType.MUSIC -> R.drawable.ic_music_note
		CollectionType.HOMEVIDEOS,
		CollectionType.PHOTOS -> R.drawable.ic_photo

		CollectionType.LIVETV -> R.drawable.ic_tv_play
		CollectionType.TVSHOWS -> R.drawable.ic_tv
		CollectionType.TRAILERS -> R.drawable.ic_trailer
		CollectionType.MUSICVIDEOS -> R.drawable.ic_music_video
		CollectionType.BOXSETS -> R.drawable.ic_video_library
		CollectionType.PLAYLISTS -> R.drawable.ic_queue

		null,
		CollectionType.UNKNOWN -> R.drawable.ic_help

		else -> R.drawable.ic_folder
	}
