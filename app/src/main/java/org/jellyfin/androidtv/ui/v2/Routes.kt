package org.jellyfin.androidtv.ui.v2

import org.jellyfin.androidtv.ui.navigation.RouteComposable
import org.jellyfin.androidtv.ui.v2.screen.BrowserScreen
import org.jellyfin.androidtv.ui.v2.screen.HomeScreen
import org.jellyfin.androidtv.ui.v2.screen.LibrariesScreen
import org.jellyfin.androidtv.ui.v2.screen.SearchScreen
import org.jellyfin.sdk.model.serializer.toUUIDOrNull

object Routes {
	const val MAIN = "/"
	const val SEARCH = "/search"
	const val LIBRARIES = "/libraries"
	const val BROWSER = "/browse"
}

val routes = mapOf<String, RouteComposable>(
	Routes.MAIN to { HomeScreen() },
	Routes.SEARCH to { SearchScreen() },
	Routes.LIBRARIES to { LibrariesScreen() },
	Routes.BROWSER to { context ->
		BrowserScreen(parentId = requireNotNull(context.parameters["parentId"]?.toUUIDOrNull()))
	},
)
