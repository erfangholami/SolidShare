package com.erfangholami.solidshare.presentation.wallet

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.erfangholami.solidshare.R
import com.erfangholami.solidshare.data.repo.auth.AuthRepository
import com.erfangholami.solidshare.data.repo.tickets.TicketsRepository
import com.erfangholami.solidshare.domain.model.TicketSummaryItem
import com.erfangholami.solidshare.presentation.components.PreviewSamples
import com.erfangholami.solidshare.presentation.navigation.TicketDetailRoute
import com.erfangholami.solidshare.presentation.theme.AppTheme
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

@HiltViewModel
class WalletHomeViewModel @Inject constructor(
    authRepository: AuthRepository,
    ticketsRepository: TicketsRepository,
) : ViewModel() {

    @Immutable
    data class State(
        val next: TicketSummaryItem? = null,
        val moreUpcoming: Int = 0,
        val loaded: Boolean = false,
    )

    @OptIn(ExperimentalCoroutinesApi::class)
    val state: StateFlow<State> = authRepository.activeWebIdFlow
        .filterNotNull()
        .distinctUntilChanged()
        .flatMapLatest { webId -> ticketsRepository.observeTickets(webId) }
        .map { tickets ->
            val (upcoming, _) = tickets.splitUpcoming()
            State(
                next = upcoming.firstOrNull(),
                moreUpcoming = (upcoming.size - 1).coerceAtLeast(0),
                loaded = true,
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), State())
}

@Composable
fun WalletHomeCardContent(onOpen: (Any) -> Unit) {
    val state by hiltViewModel<WalletHomeViewModel>().state.collectAsStateWithLifecycle()
    WalletHomeCardBody(state = state, onOpen = onOpen)
}

@Composable
internal fun WalletHomeCardBody(
    state: WalletHomeViewModel.State,
    onOpen: (Any) -> Unit,
) {
    val next = state.next
    Column(modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp)) {
        when {
            next != null -> {
                Text(
                    text = stringResource(R.string.home_wallet_next_up),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
                )
                PassCard(
                    data = next.toPassCardData(),
                    showBarcode = false,
                    onClick = { onOpen(TicketDetailRoute(next.uri)) },
                )
                if (state.moreUpcoming > 0) {
                    Text(
                        text = pluralStringResource(
                            R.plurals.home_wallet_more_upcoming,
                            state.moreUpcoming,
                            state.moreUpcoming,
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 4.dp, top = 8.dp),
                    )
                }
            }

            state.loaded -> Text(
                text = stringResource(R.string.home_wallet_no_upcoming),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp),
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun WalletHomeCardBodyPreview() {
    AppTheme {
        WalletHomeCardBody(
            state = WalletHomeViewModel.State(
                next = PreviewSamples.ticketSummary(),
                moreUpcoming = 2,
                loaded = true,
            ),
            onOpen = {},
        )
    }
}

@Preview(showBackground = true, widthDp = 360, name = "No upcoming")
@Composable
private fun WalletHomeCardBodyEmptyPreview() {
    AppTheme {
        WalletHomeCardBody(
            state = WalletHomeViewModel.State(loaded = true),
            onOpen = {},
        )
    }
}
