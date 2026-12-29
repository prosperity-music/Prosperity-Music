// Screens.kt

package com.mochyy.mochymusic.ui.screens

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import com.mochyy.mochymusic.R

@Immutable
sealed class Screens(
    @StringRes val titleId: Int,
    val iconIdInactive: Int,
    val iconIdActive: Int,
    val route: String,
) {
    object Home : Screens(
        titleId = R.string.home,
        iconIdInactive = R.raw.home,
        iconIdActive = R.raw.home_filled,
        route = "home"
    )

    object Search : Screens(
        titleId = R.string.search,
        iconIdInactive = R.raw.search,
        iconIdActive = R.raw.search_filled,
        route = "search_input"
    )

    object Library : Screens(
        titleId = R.string.your_library,
        iconIdInactive = R.raw.lib,
        iconIdActive = R.raw.lib_fill,
        route = "library"
    )

    object Profile : Screens(
        titleId = R.string.nav_profile,
        iconIdInactive = R.drawable.person,
        iconIdActive = R.drawable.person,
        route = "github_social"
    )

    object Explore : Screens(
        titleId = R.string.app_name,
        iconIdInactive = R.drawable.ic_mochy_mark,
        iconIdActive = R.drawable.ic_mochy_mark,
        route = "explore"
    )

    object Settings : Screens(
        titleId = R.string.settings,
        iconIdInactive = R.drawable.nav_mochy_outline,
        iconIdActive = R.drawable.nav_mochy_filled,
        route = "settings"
    )

    companion object {
        val MainScreens = listOf(Home, Search, Profile, Explore)
    }
}

enum class NavigationTab {
    HOME, SEARCH
}

enum class DarkMode {
    AUTO, ON, OFF
}

enum class LyricsPosition {
    LEFT, CENTER, RIGHT
}

enum class OptionStats {
    WEEKS, MONTHS, YEARS, CONTINUOUS
}
