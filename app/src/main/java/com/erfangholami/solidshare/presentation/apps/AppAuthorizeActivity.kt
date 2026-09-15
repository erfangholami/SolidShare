package com.erfangholami.solidshare.presentation.apps

import android.content.Intent
import android.os.Bundle
import androidx.activity.addCallback
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.erfangholami.androidsolidservices.host.authorize.AuthorizeProtocol
import com.erfangholami.androidsolidservices.host.authorize.AuthorizeResult
import com.erfangholami.androidsolidservices.host.authorize.CallerIdentity
import com.erfangholami.androidsolidservices.shared.result.ExceptionsErrorCode
import com.erfangholami.solidshare.presentation.MainActivity
import com.erfangholami.solidshare.presentation.sharing.SharedEntityRegistry
import com.erfangholami.solidshare.presentation.theme.AppTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * The consent screen another app launches through the SDK's `AuthorizeWithSolid` contract.
 *
 * It is an activity rather than a route because the caller starts it for a result, and it refuses
 * to run when it was not: Android names the calling package only in that case, and a grant
 * recorded against a caller it cannot name would be a grant for whoever asked next.
 */
@AndroidEntryPoint
class AppAuthorizeActivity : AppCompatActivity() {

    @Inject
    lateinit var entityRegistry: SharedEntityRegistry

    private val viewModel: AppAuthorizeViewModel by viewModels()

    private val addAccount = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val caller = CallerIdentity.of(this)
        if (caller == null) {
            finishWith(
                AuthorizeProtocol.errorResult(
                    ExceptionsErrorCode.UNKNOWN,
                    "Start this activity for a result, so the calling app can be identified.",
                ),
            )
            return
        }

        viewModel.start(AuthorizeProtocol.requestFrom(intent))

        onBackPressedDispatcher.addCallback(this) {
            finishWith(AuthorizeProtocol.cancelledResult())
        }

        setContent {
            AppTheme {
                val state by viewModel.uiState.collectAsStateWithLifecycle()

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    AppAuthorizeScreen(
                        caller = caller,
                        state = state,
                        registry = entityRegistry,
                        onSelectAccount = viewModel::selectAccount,
                        onAddAccount = ::openAddAccount,
                        onSelectLevel = viewModel::selectLevel,
                        onRemoveTarget = viewModel::removeTarget,
                        onAddTarget = viewModel::addTarget,
                        onAllow = {
                            viewModel.grant(caller.packageName, caller.label) { webId, grant ->
                                finishWith(AuthorizeProtocol.grantedResult(webId, grant))
                            }
                        },
                        onCancel = { finishWith(AuthorizeProtocol.cancelledResult()) },
                        onDismissError = viewModel::clearError,
                        modifier = Modifier.widthIn(max = 480.dp),
                    )
                }
            }
        }
    }

    private fun openAddAccount() {
        addAccount.launch(
            Intent(this, MainActivity::class.java)
                .putExtra(MainActivity.EXTRA_ADD_ACCOUNT, true)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        )
    }

    private fun finishWith(result: AuthorizeResult) {
        setResult(result.resultCode, result.data)
        finish()
    }
}
