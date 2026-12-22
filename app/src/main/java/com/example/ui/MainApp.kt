package com.example.ui

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.os.Build
import android.speech.RecognizerIntent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.AppRoute
import com.example.data.BottomTab
import com.example.data.ProfileSection
import com.example.data.UiNotice
import com.example.notifications.StoreNotificationHelper
import com.example.ui.theme.BrandOrange

@Composable
fun MainApp(viewModel: StoreViewModel) {
    val state = viewModel.uiState.collectAsState().value
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.onNotificationPermissionResult(granted)
    }

    val requestNotifPermission: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (!StoreNotificationHelper.hasNotificationPermission(context)) {
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                viewModel.onNotificationPermissionResult(true)
            }
        } else {
            viewModel.refreshPermissionStatus()
        }
    }

    // Automatically request notification permission on Android 13+ on first launch
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !StoreNotificationHelper.hasNotificationPermission(context)
        ) {
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val voiceSearchLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
                .orEmpty()
            if (spoken.isNotEmpty()) {
                viewModel.commitSearch(spoken)
                viewModel.navigate(AppRoute.Search)
            }
        }
    }

    val launchVoiceSearch: () -> Unit = {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Search SelaiBazar products…")
        }
        runCatching { voiceSearchLauncher.launch(intent) }
    }

    LaunchedEffect(Unit) {
        viewModel.notices.collect { notice ->
            val msg = when (notice) {
                is UiNotice.Info -> notice.message
                is UiNotice.Success -> notice.message
                is UiNotice.Error -> notice.message
            }
            snackbarHostState.showSnackbar(msg)
        }
    }

    val currentRoute = state.currentRoute
    val showBackHandler = currentRoute != AppRoute.Home || state.profileSection != ProfileSection.MENU
    BackHandler(enabled = showBackHandler) {
        viewModel.popBack()
    }

    val isTopLevelTab = currentRoute is AppRoute.Home ||
        currentRoute is AppRoute.Play ||
        currentRoute is AppRoute.Categories ||
        currentRoute is AppRoute.Wishlist ||
        currentRoute is AppRoute.Profile

    val selectedTab = when (currentRoute) {
        AppRoute.Home -> BottomTab.HOME
        AppRoute.Play -> BottomTab.PLAY
        AppRoute.Categories -> BottomTab.CATEGORIES
        AppRoute.Wishlist -> BottomTab.WISHLIST
        AppRoute.Profile -> BottomTab.PROFILE
        else -> BottomTab.HOME
    }

    val onSelectTab: (BottomTab) -> Unit = { tab ->
        val route = when (tab) {
            BottomTab.HOME -> AppRoute.Home
            BottomTab.PLAY -> AppRoute.Play
            BottomTab.CATEGORIES -> AppRoute.Categories
            BottomTab.WISHLIST -> AppRoute.Wishlist
            BottomTab.PROFILE -> AppRoute.Profile
        }
        if (tab == BottomTab.PROFILE && currentRoute == AppRoute.Profile) {
            viewModel.setProfileSection(ProfileSection.MENU)
        }
        viewModel.navigate(route, clearToRoot = true)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (isTopLevelTab && !useRail) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        BottomTab.entries.forEach { tab ->
                            val selected = tab == selectedTab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { onSelectTab(tab) },
                                icon = {
                                    TabIconWithBadge(
                                        tab = tab,
                                        selected = selected,
                                        wishlistCount = state.wishlist.size
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = BrandOrange,
                                    selectedTextColor = BrandOrange,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                ),
                                modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isTopLevelTab && useRail) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                        BottomTab.entries.forEach { tab ->
                            val selected = tab == selectedTab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { onSelectTab(tab) },
                                icon = {
                                    TabIconWithBadge(
                                        tab = tab,
                                        selected = selected,
                                        wishlistCount = state.wishlist.size
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) },
                                modifier = Modifier.testTag("rail_tab_${tab.name.lowercase()}")
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when (val route = currentRoute) {
                        AppRoute.Home -> HomeScreen(
                            state = state,
                            viewModel = viewModel,
                            onVoiceSearchClick = launchVoiceSearch
                        )
                        AppRoute.Play -> PlayReelsScreen(state = state, viewModel = viewModel)
                        AppRoute.Categories -> CategoriesScreen(state = state, viewModel = viewModel)
                        AppRoute.Wishlist -> WishlistScreen(state = state, viewModel = viewModel)
                        AppRoute.Profile -> AccountScreen(
                            state = state,
                            viewModel = viewModel,
                            onRequestNotifPermission = requestNotifPermission
                        )
                        AppRoute.Search -> SearchScreen(
                            state = state,
                            viewModel = viewModel,
                            onVoiceSearchClick = launchVoiceSearch,
                            onBack = { viewModel.popBack() }
                        )
                        is AppRoute.CategoryDetail -> {
                            val list = state.products.filter { it.category.equals(route.category, true) }
                            ProductListScreen(
                                title = route.category,
                                subtitle = "${list.size} products",
                                products = list,
                                state = state,
                                viewModel = viewModel,
                                onBack = { viewModel.popBack() }
                            )
                        }
                        AppRoute.AllBrands -> AllBrandsScreen(
                            state = state,
                            viewModel = viewModel,
                            onBack = { viewModel.popBack() }
                        )
                        is AppRoute.BrandStore -> {
                            val list = state.products.filter { it.brand.equals(route.brand, true) }
                            ProductListScreen(
                                title = route.brand,
                                subtitle = "${list.size} items in brand store",
                                products = list,
                                state = state,
                                viewModel = viewModel,
                                onBack = { viewModel.popBack() }
                            )
                        }
                        AppRoute.PopularProducts -> {
                            val list = state.products.sortedByDescending {
                                it.soldCount * 3 + it.reviewCount * 2 + it.discountPct
                            }
                            ProductListScreen(
                                title = "Popular Products",
                                subtitle = "Top trending items",
                                products = list,
                                state = state,
                                viewModel = viewModel,
                                onBack = { viewModel.popBack() }
                            )
                        }
                        is AppRoute.ProductDetail -> ProductDetailScreen(
                            productId = route.productId,
                            state = state,
                            viewModel = viewModel,
                            onBack = { viewModel.popBack() }
                        )
                        AppRoute.Notifications -> NotificationsScreen(
                            state = state,
                            viewModel = viewModel,
                            onRequestPermission = requestNotifPermission,
                            onBack = { viewModel.popBack() }
                        )
                        AppRoute.CartCheckout -> CartCheckoutScreen(
                            state = state,
                            viewModel = viewModel,
                            onBack = { viewModel.popBack() }
                        )
                        is AppRoute.StaticPolicy -> StaticPolicyScreen(
                            policyKey = route.policyKey,
                            onBack = { viewModel.popBack() }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TabIconWithBadge(
    tab: BottomTab,
    selected: Boolean,
    wishlistCount: Int
) {
    val icon: ImageVector = when (tab) {
        BottomTab.HOME -> if (selected) Icons.Filled.Home else Icons.Outlined.Home
        BottomTab.PLAY -> if (selected) Icons.Filled.PlayCircle else Icons.Outlined.PlayCircle
        BottomTab.CATEGORIES -> if (selected) Icons.Filled.Category else Icons.Outlined.Category
        BottomTab.WISHLIST -> if (selected) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder
        BottomTab.PROFILE -> if (selected) Icons.Filled.Person else Icons.Outlined.Person
    }
    if (tab == BottomTab.WISHLIST && wishlistCount > 0) {
        BadgedBox(badge = {
            Badge(containerColor = BrandOrange) {
                Text("${wishlistCount.coerceAtMost(99)}")
            }
        }) {
            Icon(icon, contentDescription = tab.label)
        }
    } else {
        Icon(icon, contentDescription = tab.label)
    }
}
