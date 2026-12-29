package com.mochyy.mochymusic.ui.screens.profile

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavController
import com.mochyy.mochymusic.ui.utils.stableSystemBars
import com.prosperity.soundtrack.initSoundtrackPlatform
import com.prosperity.soundtrack.ui.AppColors
import com.prosperity.soundtrack.ui.LocalisedSoundtrackApp

@Composable
internal fun LocalisedSoundtrackScreen(navController: NavController) {
    val context = LocalContext.current
    remember(context) {
        initSoundtrackPlatform(context)
        true
    }
    val topInset = WindowInsets.stableSystemBars.asPaddingValues().calculateTopPadding()
    val bottomInset = WindowInsets.stableSystemBars.asPaddingValues().calculateBottomPadding()
    var appBackHandler by remember { mutableStateOf<(() -> Boolean)?>(null) }

    BackHandler {
        if (appBackHandler?.invoke() != true) {
            navController.popBackStack()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = topInset, bottom = bottomInset),
    ) {
        LocalisedSoundtrackApp(
            onCloseApp = { navController.popBackStack() },
            onRegisterBackHandler = { appBackHandler = it },
        )
    }
}
