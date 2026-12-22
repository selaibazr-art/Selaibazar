package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import com.example.notifications.StoreNotificationHelper
import com.example.ui.MainApp
import com.example.ui.StoreViewModel
import com.example.ui.theme.SelaiBazarTheme

class MainActivity : ComponentActivity() {

    private val storeViewModel: StoreViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        StoreNotificationHelper.createChannels(this)
        handleNotificationIntent(intent)

        setContent {
            val state = storeViewModel.uiState.collectAsState().value
            SelaiBazarTheme(darkTheme = state.darkMode) {
                MainApp(viewModel = storeViewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleNotificationIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        storeViewModel.refreshPermissionStatus()
    }

    private fun handleNotificationIntent(intent: Intent?) {
        if (intent == null) return
        val route = intent.getStringExtra(StoreNotificationHelper.EXTRA_ROUTE)
        val targetId = intent.getStringExtra(StoreNotificationHelper.EXTRA_TARGET_ID)
        if (!route.isNullOrBlank()) {
            storeViewModel.handleDeepLink(route, targetId)
            intent.removeExtra(StoreNotificationHelper.EXTRA_ROUTE)
            intent.removeExtra(StoreNotificationHelper.EXTRA_TARGET_ID)
        }
    }
}
