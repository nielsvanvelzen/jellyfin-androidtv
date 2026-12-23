package org.jellyfin.androidtv.ui.v2

import org.jellyfin.androidtv.ui.navigation.RouteComposable
import org.jellyfin.androidtv.ui.v2.screen.HomeScreen
import org.jellyfin.androidtv.ui.v2.screen.LibrariesScreen
import org.jellyfin.androidtv.ui.v2.screen.SearchScreen

object Routes {
	const val MAIN = "/"
	const val SEARCH = "/search"
	const val LIBRARIES = "/libraries"
}

val routes = mapOf<String, RouteComposable>(
	Routes.MAIN to { HomeScreen() },
	Routes.SEARCH to { SearchScreen() },
	Routes.LIBRARIES to { LibrariesScreen() },
)
