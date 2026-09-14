package com.erfangholami.solidshare.presentation.main

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.erfangholami.solidshare.R
import com.erfangholami.solidshare.presentation.navigation.SharedContainerRoute
import com.erfangholami.solidshare.presentation.util.openDownloadedFile

@Composable
internal fun HandleShareOpenEvents(
    viewModel: ShareViewModel,
    onNavigate: (Any) -> Unit,
    onNoApp: () -> Unit,
) {
    val context = LocalContext.current
    val openWithChooser = stringResource(R.string.open_with_chooser)
    val navigate by rememberUpdatedState(onNavigate)
    val noApp by rememberUpdatedState(onNoApp)
    LaunchedEffect(viewModel) {
        viewModel.openEvent.collect { event ->
            when (event) {
                is ShareViewModel.OpenEvent.OpenFile ->
                    if (!context.openDownloadedFile(event.file, event.mimeType, openWithChooser)) {
                        noApp()
                    }

                is ShareViewModel.OpenEvent.BrowseContainer ->
                    navigate(
                        SharedContainerRoute(
                            containerUrl = event.containerUrl,
                            ownerWebId = event.ownerWebId,
                        ),
                    )

                is ShareViewModel.OpenEvent.OpenEntity -> navigate(event.route)
            }
        }
    }
}
