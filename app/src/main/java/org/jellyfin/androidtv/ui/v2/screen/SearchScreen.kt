package org.jellyfin.androidtv.ui.v2.screen

import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import org.jellyfin.androidtv.ui.base.Text
import org.jellyfin.androidtv.ui.base.button.Button
import org.jellyfin.androidtv.ui.navigation.LocalRouter
import org.jellyfin.androidtv.ui.v2.Routes
import org.jellyfin.androidtv.ui.v2.composable.Navigation
import org.jellyfin.androidtv.ui.v2.composable.NavigationLayout

@Composable
fun SearchScreen() {
	val router = LocalRouter.current

	NavigationLayout(
		navigation = { Navigation() },
	) {
		Row {
			Text("Search page", color = Color.White)

			Button(
				onClick = {
					router.push(Routes.MAIN)
				}
			) {
				Text("Go to main page")
			}
		}
	}
}
