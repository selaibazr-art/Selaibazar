package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Checkroom
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.AppConfig
import com.example.data.AppRoute
import com.example.data.Product
import com.example.data.ProfileSection
import com.example.ui.theme.BrandGold
import com.example.ui.theme.BrandNavy
import com.example.ui.theme.BrandOrange
import com.example.ui.theme.SuccessGreen
import kotlinx.coroutines.delay

@Composable
fun HomeScreen(
    state: StoreUiState,
    viewModel: StoreViewModel,
    onVoiceSearchClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val popular = state.products.sortedByDescending { it.soldCount * 3 + it.reviewCount * 2 + it.discountPct }.take(10)
    val mostLoved = state.products.sortedByDescending { it.avgRating * 10 + it.reviewCount }.take(8)
    val recommended = viewModel.recommendedProducts(8)
    val exploreRows = state.products.chunked(2)

    val banners = listOf(
        Triple(
            "Tailoring Essentials\nUp to 45% Off",
            if (state.promoBannerNote.isNotBlank()) state.promoBannerNote else "Threads, laces, scissors & boutique trims shipped fast.",
            "FREE SHIP ₹499+"
        ),
        Triple(
            "Earn SelaiBazar\nCoins on Orders",
            "Unlock Member, Silver, Gold & Diamond savings up to 7% off.",
            "COINS REWARDS"
        ),
        Triple(
            "Local Pickup PIN\n713142 Zero Fee",
            "2–4 days in West Bengal & reliable Pan-India delivery.",
            "FAST DISPATCH"
        )
    )
    val pagerState = rememberPagerState(pageCount = { banners.size })
    LaunchedEffect(Unit) {
        while (true) {
            delay(4200L)
            val next = (pagerState.currentPage + 1) % banners.size
            pagerState.animateScrollToPage(next)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Top Header Bar
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            shadowElevation = 2.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    SelaiBazarLogo(compact = false)

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        // Theme toggle
                        IconButton(
                            onClick = { viewModel.toggleDarkMode() },
                            modifier = Modifier.testTag("theme_toggle_button")
                        ) {
                            Icon(
                                imageVector = if (state.darkMode) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                                contentDescription = "Toggle dark mode",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        // Coins pill
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable {
                                    viewModel.setProfileSection(ProfileSection.COINS)
                                    viewModel.navigate(AppRoute.Profile)
                                }
                                .testTag("coins_header_button"),
                            color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.22f),
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MonetizationOn,
                                    contentDescription = "SelaiBazar Coins",
                                    tint = Color(0xFFB57C00),
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "${state.user.coins}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }

                        // Notifications Bell
                        IconButton(
                            onClick = { viewModel.navigate(AppRoute.Notifications) },
                            modifier = Modifier.testTag("notifications_header_button")
                        ) {
                            BadgedBox(
                                badge = {
                                    if (state.unreadNotifCount > 0) {
                                        Badge(containerColor = BrandOrange) {
                                            Text("${state.unreadNotifCount.coerceAtMost(9)}")
                                        }
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Notifications,
                                    contentDescription = "Notifications",
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }

                        // Cart Icon
                        IconButton(
                            onClick = { viewModel.navigate(AppRoute.CartCheckout) },
                            modifier = Modifier.testTag("cart_header_button")
                        ) {
                            BadgedBox(
                                badge = {
                                    if (state.cartCount > 0) {
                                        Badge(containerColor = BrandOrange) {
                                            Text("${state.cartCount.coerceAtMost(99)}")
                                        }
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ShoppingCart,
                                    contentDescription = "Open Cart",
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                // Search bar with voice button
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 4.dp)
                        .height(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { viewModel.navigate(AppRoute.Search) }
                        .testTag("home_search_bar"),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(start = 14.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "Search threads, lace, scissors, buttons…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        IconButton(
                            onClick = onVoiceSearchClick,
                            modifier = Modifier.testTag("home_voice_search_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Mic,
                                contentDescription = "Voice search",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }

        if (state.isRefreshing) {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.primary
            )
        }

        when {
            state.isLoading && state.products.isEmpty() -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "Syncing live SelaiBazar catalog…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            state.errorMessage != null && state.products.isEmpty() -> {
                EmptyStateView(
                    icon = Icons.Rounded.Refresh,
                    title = "Could not load store",
                    subtitle = state.errorMessage,
                    actionLabel = "Retry Sync",
                    onAction = { viewModel.refreshCatalogAndMeta(showSpinner = true) },
                    modifier = Modifier.fillMaxSize()
                )
            }
            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Quick Category Strip
                    item {
                        val cats = state.categories.take(10)
                        if (cats.isNotEmpty()) {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                item {
                                    CategoryChipBubble(
                                        label = "All",
                                        icon = Icons.Rounded.Category,
                                        accent = BrandNavy,
                                        onClick = { viewModel.navigate(AppRoute.Categories) }
                                    )
                                }
                                items(cats) { cat ->
                                    CategoryChipBubble(
                                        label = cat,
                                        icon = iconForCategory(cat),
                                        accent = BrandOrange,
                                        onClick = { viewModel.navigate(AppRoute.CategoryDetail(cat)) }
                                    )
                                }
                            }
                        }
                    }

                    // Auto-Sliding Hero Banner Carousel
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            HorizontalPager(
                                state = pagerState,
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                pageSpacing = 12.dp
                            ) { page ->
                                val (title, sub, badge) = banners[page]
                                HeroPromoBanner(
                                    title = title,
                                    subtitle = sub,
                                    badge = badge,
                                    ctaLabel = if (page == 1) "View Coins" else "Shop Now",
                                    onCtaClick = {
                                        when (page) {
                                            1 -> {
                                                viewModel.setProfileSection(ProfileSection.COINS)
                                                viewModel.navigate(AppRoute.Profile)
                                            }
                                            2 -> viewModel.navigate(AppRoute.StaticPolicy("shipping"))
                                            else -> viewModel.navigate(AppRoute.PopularProducts)
                                        }
                                    }
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                repeat(banners.size) { i ->
                                    Box(
                                        modifier = Modifier
                                            .padding(horizontal = 3.dp)
                                            .height(6.dp)
                                            .width(if (pagerState.currentPage == i) 20.dp else 6.dp)
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(
                                                if (pagerState.currentPage == i) BrandOrange
                                                else MaterialTheme.colorScheme.outline
                                            )
                                    )
                                }
                            }
                        }
                    }

                    // Compact Service Highlights Row
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TrustMiniPill(
                                icon = Icons.Rounded.LocalShipping,
                                label = "Free ≥ ₹${AppConfig.FREE_SHIPPING_THRESHOLD}",
                                modifier = Modifier.weight(1f)
                            )
                            TrustMiniPill(
                                icon = Icons.Rounded.Verified,
                                label = "GST Included",
                                modifier = Modifier.weight(1f)
                            )
                            TrustMiniPill(
                                icon = Icons.Rounded.Storefront,
                                label = "Pickup 713142",
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // Popular Products Horizontal Strip
                    if (popular.isNotEmpty()) {
                        item {
                            SectionHeader(
                                title = "Popular Products",
                                subtitle = "Top picks from SelaiBazar",
                                actionText = "View All",
                                onActionClick = { viewModel.navigate(AppRoute.PopularProducts) }
                            )
                            Spacer(Modifier.height(6.dp))
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(popular, key = { "pop_${it.id}" }) { product ->
                                    ProductCard(
                                        product = product,
                                        isWishlisted = product.id in state.wishlist,
                                        onProductClick = { viewModel.navigate(AppRoute.ProductDetail(product.id)) },
                                        onWishlistClick = { viewModel.toggleWishlist(product.id) },
                                        onQuickAdd = {
                                            viewModel.addToCart(
                                                product = product,
                                                color = product.colors.firstOrNull()?.name.orEmpty(),
                                                size = product.sizes.firstOrNull().orEmpty(),
                                                qty = product.minQty
                                            )
                                        },
                                        modifier = Modifier.width(172.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Shoppable Reels Strip (if catalog has videos)
                    if (state.reelProducts.isNotEmpty()) {
                        item {
                            SectionHeader(
                                title = "Shoppable Reels",
                                subtitle = "See products in action before you buy",
                                actionText = "Watch All",
                                onActionClick = { viewModel.navigate(AppRoute.Play) }
                            )
                            Spacer(Modifier.height(6.dp))
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(state.reelProducts.take(8), key = { "reel_${it.id}" }) { p ->
                                    ReelPreviewCard(
                                        product = p,
                                        views = state.videoStats[p.id]?.views ?: 0,
                                        onClick = { viewModel.navigate(AppRoute.Play) }
                                    )
                                }
                            }
                        }
                    }

                    // Best Brands Section
                    if (state.brands.isNotEmpty()) {
                        item {
                            SectionHeader(
                                title = "Top Brands",
                                subtitle = "Trusted tailoring & craft labels",
                                actionText = "All Brands",
                                onActionClick = { viewModel.navigate(AppRoute.AllBrands) }
                            )
                            Spacer(Modifier.height(6.dp))
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(state.brands.take(10)) { brand ->
                                    Surface(
                                        modifier = Modifier
                                            .height(48.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { viewModel.navigate(AppRoute.BrandStore(brand)) },
                                        color = MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 14.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.AutoAwesome,
                                                contentDescription = null,
                                                tint = BrandOrange,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = brand,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Explore All Products Grid Header
                    item {
                        SectionHeader(
                            title = "Explore All Products",
                            subtitle = "${state.products.size} live items synced from catalog",
                            actionText = "Filter",
                            onActionClick = { viewModel.navigate(AppRoute.Search) }
                        )
                    }

                    // Two-column product grid rows
                    items(exploreRows.take(12)) { pair ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            pair.forEach { product ->
                                ProductCard(
                                    product = product,
                                    isWishlisted = product.id in state.wishlist,
                                    onProductClick = { viewModel.navigate(AppRoute.ProductDetail(product.id)) },
                                    onWishlistClick = { viewModel.toggleWishlist(product.id) },
                                    onQuickAdd = {
                                        viewModel.addToCart(
                                            product = product,
                                            color = product.colors.firstOrNull()?.name.orEmpty(),
                                            size = product.sizes.firstOrNull().orEmpty(),
                                            qty = product.minQty
                                        )
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }

                    // Most Loved Strip
                    if (mostLoved.isNotEmpty()) {
                        item {
                            SectionHeader(
                                title = "Most Loved",
                                subtitle = "Highest-rated essentials by buyers"
                            )
                            Spacer(Modifier.height(6.dp))
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(mostLoved, key = { "love_${it.id}" }) { p ->
                                    ProductCard(
                                        product = p,
                                        isWishlisted = p.id in state.wishlist,
                                        onProductClick = { viewModel.navigate(AppRoute.ProductDetail(p.id)) },
                                        onWishlistClick = { viewModel.toggleWishlist(p.id) },
                                        modifier = Modifier.width(164.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Recommended For You
                    if (recommended.isNotEmpty()) {
                        item {
                            SectionHeader(
                                title = "Recommended For You",
                                subtitle = "Curated based on your browsing"
                            )
                            Spacer(Modifier.height(6.dp))
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(recommended, key = { "rec_${it.id}" }) { p ->
                                    ProductCard(
                                        product = p,
                                        isWishlisted = p.id in state.wishlist,
                                        onProductClick = { viewModel.navigate(AppRoute.ProductDetail(p.id)) },
                                        onWishlistClick = { viewModel.toggleWishlist(p.id) },
                                        modifier = Modifier.width(164.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Quick Policy Footer Links
                    item {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "SelaiBazar Store Info",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    PolicyChip("About") { viewModel.navigate(AppRoute.StaticPolicy("about")) }
                                    PolicyChip("Shipping") { viewModel.navigate(AppRoute.StaticPolicy("shipping")) }
                                    PolicyChip("Returns") { viewModel.navigate(AppRoute.StaticPolicy("returns")) }
                                    PolicyChip("Contact") { viewModel.navigate(AppRoute.StaticPolicy("contact")) }
                                }
                                Button(
                                    onClick = { viewModel.refreshCatalogAndMeta(showSpinner = false) },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Refresh Live Catalog")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryChipBubble(
    label: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(68.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Surface(
            modifier = Modifier.size(52.dp),
            shape = RoundedCornerShape(16.dp),
            color = accent.copy(alpha = 0.12f),
            border = BorderStroke(1.dp, accent.copy(alpha = 0.25f))
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = accent,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun TrustMiniPill(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(icon, contentDescription = null, tint = SuccessGreen, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ReelPreviewCard(
    product: Product,
    views: Int,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .width(136.dp)
            .height(198.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            AsyncImage(
                model = product.primaryImage,
                contentDescription = product.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.28f))
            )
            Icon(
                imageVector = Icons.Rounded.PlayCircle,
                contentDescription = "Play reel",
                tint = Color.White,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(44.dp)
            )
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.55f))
                    .padding(8.dp)
            ) {
                Text(
                    text = product.title,
                    color = Color.White,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "₹${product.price}" + if (views > 0) " • $views views" else "",
                    color = BrandGold,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun PolicyChip(label: String, onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .height(36.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(10.dp)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

private fun iconForCategory(category: String): ImageVector {
    val c = category.lowercase()
    return when {
        "scissor" in c || "cut" in c || "tool" in c -> Icons.Rounded.ContentCut
        "lace" in c || "border" in c || "trim" in c || "fabric" in c -> Icons.Rounded.Style
        "cloth" in c || "dress" in c || "blouse" in c || "fashion" in c -> Icons.Rounded.Checkroom
        else -> Icons.Rounded.AutoAwesome
    }
}
