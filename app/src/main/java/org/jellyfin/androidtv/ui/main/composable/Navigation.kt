package org.jellyfin.androidtv.ui.main.composable

import androidx.activity.compose.LocalActivity
import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.auth.repository.SessionRepository
import org.jellyfin.androidtv.auth.repository.UserRepository
import org.jellyfin.androidtv.ui.base.Icon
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
			.padding(4.dp)
			.focusKey("navigation")
			.focusRestorer()
			.verticalScroll(rememberScrollState())
	) {
		Button(
			onClick = {
				if (activity != null && !activity.isFinishing) {
					mediaManager.clearAudioQueue()
					sessionRepository.destroyCurrentSession()
					activity.startActivity(ActivityDestinations.startup(activity))
					activity.finishAfterTransition()
				}
			},
			colors = ButtonDefaults.colors(containerColor = Color.Transparent),
			contentPadding = PaddingValues(start = 8.dp, top = 5.dp, end = 10.dp, bottom = 5.dp),
			modifier = Modifier
				.fillMaxWidth()
				.focusKey("account")
		) {
			val currentUser by userRepository.currentUser.collectAsStateWithLifecycle()
			val userImage = remember(currentUser, api) { currentUser?.primaryImage?.getUrl(api) }

			ProfilePicture(
				url = userImage,
				contentDescription = stringResource(R.string.lbl_switch_user),
				modifier = Modifier
					.clip(CircleShape)
					.size(34.dp),
			)
			Spacer(modifier = Modifier.width(8.dp))
			Text(text = currentUser?.name.orEmpty(), softWrap = false, overflow = TextOverflow.Ellipsis)
		}

		Button(
			onClick = { router.push(Routes.SEARCH) },
			colors = ButtonDefaults.colors(containerColor = Color.Transparent),
			modifier = Modifier
				.fillMaxWidth()
				.focusKey("search")
		) {
			Icon(
				painter = painterResource(R.drawable.ic_search),
				contentDescription = stringResource(R.string.lbl_search),
			)
			Spacer(modifier = Modifier.width(8.dp))
			Text(text = stringResource(R.string.lbl_search), softWrap = false, overflow = TextOverflow.Ellipsis)
		}

		Button(
			onClick = { router.push(Routes.MAIN) },
			colors = ButtonDefaults.colors(containerColor = Color.Transparent),
			modifier = Modifier
				.fillMaxWidth()
				.focusKey("home", initialFocus = initialFocus)
		) {
			Icon(
				painter = painterResource(R.drawable.ic_house),
				contentDescription = stringResource(R.string.lbl_home),
			)
			Spacer(modifier = Modifier.width(8.dp))
			Text(text = stringResource(R.string.lbl_home), softWrap = false, overflow = TextOverflow.Ellipsis)
		}

		userViews.take(5).forEach { userView ->
			Button(
				onClick = { ItemLauncherHelper.launchUserView(context, userView) },
				colors = ButtonDefaults.colors(containerColor = Color.Transparent),
				modifier = Modifier
					.fillMaxWidth()
					.focusKey("library_${userView.id}"),
			) {
				Icon(
					painter = painterResource(userView.collectionType.libraryIcon),
					contentDescription = userView.name,
				)
				Spacer(modifier = Modifier.width(8.dp))
				Text(
					text = userView.name.orEmpty(),
					softWrap = false,
					overflow = TextOverflow.Ellipsis,
				)
			}
		}

		Button(
			onClick = {
				if (router.backStack.lastOrNull()?.route != Routes.LIBRARIES) router.push(Routes.LIBRARIES)
			},
			colors = ButtonDefaults.colors(containerColor = Color.Transparent),
			modifier = Modifier
				.fillMaxWidth()
				.focusKey("more"),
		) {
			Icon(painterResource(R.drawable.ic_more), contentDescription = null)
			Spacer(Modifier.width(8.dp))
			Text(text = stringResource(R.string.lbl_more), softWrap = false, overflow = TextOverflow.Ellipsis)
		}

		Spacer(Modifier.weight(1f))

		Button(
			onClick = { settingsViewModel.show() },
			colors = ButtonDefaults.colors(containerColor = Color.Transparent),
			modifier = Modifier
				.fillMaxWidth()
				.focusKey("settings")
		) {
			Icon(
				painter = painterResource(R.drawable.ic_settings),
				contentDescription = stringResource(R.string.settings),
			)
			Spacer(modifier = Modifier.width(8.dp))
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
