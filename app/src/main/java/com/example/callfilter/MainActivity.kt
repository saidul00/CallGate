package com.example.callfilter

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.core.app.ActivityCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.callfilter.ui.CallFilterScreen
import com.example.callfilter.ui.MainViewModel
import com.example.callfilter.ui.theme.CallFilterTheme

class MainActivity : ComponentActivity() {

    private val appContainer: AppContainer
        get() = (application as CallFilterApplication).container

    private val viewModel: MainViewModel by viewModels {
        MainViewModel.Factory(
            preferencesRepository = appContainer.preferencesRepository,
            permissionStatusProvider = appContainer.permissionStatusProvider,
        )
    }

    private var hasPromptedContactsInSession = false

    private val contactsPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { isGranted ->
        if (isGranted) {
            Toast.makeText(this, R.string.toast_contacts_granted, Toast.LENGTH_SHORT).show()
        } else {
            val shouldShowNow = ActivityCompat.shouldShowRequestPermissionRationale(
                this,
                Manifest.permission.READ_CONTACTS,
            )
            // When permanently denied ("Don't ask again"), Android won't show the system dialog again.
            if (!shouldShowNow && hasPromptedContactsInSession) {
                openAppSettings()
            } else {
                Toast.makeText(this, R.string.toast_contacts_denied, Toast.LENGTH_SHORT).show()
            }
            hasPromptedContactsInSession = true
        }
        viewModel.refreshPermissions()
    }

    private val callScreeningRoleLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) {
        viewModel.refreshPermissions()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        setContent {
            CallFilterTheme {
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                CallFilterScreen(
                    uiState = uiState,
                    onToggleAllowUnknown = viewModel::onToggleAllowUnknown,
                    onToggleBlockAllCalls = viewModel::onToggleBlockAllCalls,
                    onToggleOnlyAllowUnsaved = viewModel::onToggleOnlyAllowUnsaved,
                    onSelectBypassDuration = viewModel::onSelectBypassDuration,
                    onRequestCallScreeningRole = ::requestCallScreeningRole,
                    onRequestContactsPermission = ::requestContactsPermission,
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshPermissions()
    }

    private fun requestContactsPermission() {
        contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
    }

    private fun requestCallScreeningRole() {
        val intent = appContainer.permissionStatusProvider.createRequestCallScreeningRoleIntent()
        if (intent != null) {
            callScreeningRoleLauncher.launch(intent)
        } else {
            val snapshot = appContainer.permissionStatusProvider.getSnapshot()
            if (!snapshot.isCallScreeningRoleAvailable) {
                Toast.makeText(this, R.string.toast_role_unavailable, Toast.LENGTH_SHORT).show()
            }
            viewModel.refreshPermissions()
        }
    }

    private fun openAppSettings() {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", packageName, null),
        )
        startActivity(intent)
    }
}
