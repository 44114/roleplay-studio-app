package com.roleplaystudio.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.roleplaystudio.app.AppViewModel
import com.roleplaystudio.app.data.I18n
import com.roleplaystudio.app.ui.theme.Muted
import com.roleplaystudio.app.ui.theme.RoleplayTheme
import com.roleplaystudio.app.ui.theme.Vermilion
import com.roleplaystudio.app.ui.theme.White

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun RoleplayApp(viewModel: AppViewModel = viewModel()) {
    val initializing by viewModel.initializing.collectAsStateWithLifecycle()
    val config by viewModel.config.collectAsStateWithLifecycle()
    val authenticated by viewModel.authenticated.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.toasts.collect { snackbarHostState.showSnackbar(it) }
    }

    CompositionLocalProvider(
        LocalLayoutDirection provides if (I18n.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr,
    ) {
        RoleplayTheme {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(White)
                    .semantics { testTagsAsResourceId = true },
            ) {
                when {
                    initializing -> LoadingScreen()
                    config == null -> SetupScreen(viewModel = viewModel)
                    !authenticated -> LoginScreen(viewModel = viewModel)
                    else -> StudioScreen(viewModel = viewModel)
                }

                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                )
            }
        }
    }
}

@Composable
private fun LoadingScreen() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(White),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            BrandMark(size = 44.dp)
            Spacer(Modifier.height(14.dp))
            BrandTitle()
            Spacer(Modifier.height(28.dp))
            CircularProgressIndicator(
                color = Vermilion,
                strokeWidth = 2.dp,
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = I18n.t("正在初始化…"),
                color = Muted,
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
            )
        }
    }
}
