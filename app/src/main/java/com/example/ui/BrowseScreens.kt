package com.example.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.AppConfig
import com.example.data.AppRoute
import com.example.data.Product
import com.example.notifications.StoreNotificationHelper
import com.example.ui.theme.BrandGold
import com.example.ui.theme.BrandNavy
import com.example.ui.theme.BrandOrange
import com.example.ui.theme.SuccessGreen

@Composable
fun SimpleTopBar(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable () -> Unit = {}
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 2.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(58.dp)
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (onBack != null) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("topbar_back_button")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
            } else {
                Spacer(Modifier.width(10.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
            actions()
        }
    }
}

@Composable
fun CategoriesScreen(
    state: StoreUiState,
    viewModel: StoreViewModel,
    modifier: Modifier = Modifier
) {
    val cats = state.categories
    var selected by remember(cats) { mutableStateOf(cats.firstOrNull().orEmpty()) }
    val matching = remember(state.products, selected) {
        if (selected.isBlank()) state.products
        else state.products.filter { it.category.equals(selected, ignoreCase = true) }
    }

    Column(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        SimpleTopBar(
            title = "All Categories",
            subtitle = "${cats.size} collections • ${state.products.size} products"
        )
        if (cats.isEmpty()) {
            EmptyStateView(
                icon = Icons.Rounded.ShoppingBag,
                title = "No categories loaded",
                subtitle = "Pull or refresh from Home to sync your live Google Sheet catalog.",
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Row(modifier = Modifier.fillMaxSize()) {
                // Split left rail
                LazyColumn(
                    modifier = Modifier
                        .width(110.dp)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.surface)
                ) {
                    items(cats) { cat ->
                        val active = cat == selected
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selected = cat }
                                .background(
                                    if (active) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                                    else Color.Transparent
                                )
                                .padding(horizontal = 10.dp, vertical = 14.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                if (active) {
                                    Box(
                                        modifier = Modifier
                                            .width(24.dp)
                                            .height(3.dp)
                                            .clip(RoundedCornerShape(2.dp))
                                            .background(BrandOrange)
                                    )
                                }
                                Text(
                                    text = cat,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                    color = if (active) BrandOrange else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val count = state.products.count { it.category.equals(cat, true) }
                                Text(
                                    text = "$count items",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Right product grid
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    contentPadding = PaddingValues(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(matching, key = { it.id }) { p ->
                        ProductCard(
                            product = p,
                            isWishlisted = p.id in state.wishlist,
                            onProductClick = { viewModel.navigate(AppRoute.ProductDetail(p.id)) },
                            onWishlistClick = { viewModel.toggleWishlist(p.id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ProductListScreen(
    title: String,
    subtitle: String,
    products: List<Product>,
    state: StoreUiState,
    viewModel: StoreViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        SimpleTopBar(title = title, subtitle = subtitle, onBack = onBack)
        if (products.isEmpty()) {
            EmptyStateView(
                icon = Icons.Rounded.ShoppingBag,
                title = "No products found",
                subtitle = "Try exploring another category or clearing your filters.",
                modifier = Modifier.fillMaxSize()
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 160.dp),
                contentPadding = PaddingValues(14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(products, key = { it.id }) { p ->
                    ProductCard(
                        product = p,
                        isWishlisted = p.id in state.wishlist,
                        onProductClick = { viewModel.navigate(AppRoute.ProductDetail(p.id)) },
                        onWishlistClick = { viewModel.toggleWishlist(p.id) },
                        onQuickAdd = {
                            viewModel.addToCart(
                                product = p,
                                color = p.colors.firstOrNull()?.name.orEmpty(),
                                size = p.sizes.firstOrNull().orEmpty(),
                                qty = p.minQty
                            )
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun AllBrandsScreen(
    state: StoreUiState,
    viewModel: StoreViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        SimpleTopBar(title = "All Brands", subtitle = "${state.brands.size} brands", onBack = onBack)
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 148.dp),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(state.brands) { brand ->
                val count = state.products.count { it.brand.equals(brand, true) }
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { viewModel.navigate(AppRoute.BrandStore(brand)) },
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            modifier = Modifier.size(48.dp),
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Storefront, contentDescription = null, tint = BrandNavy)
                            }
                        }
                        Text(brand, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("$count items", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
fun WishlistScreen(
    state: StoreUiState,
    viewModel: StoreViewModel,
    modifier: Modifier = Modifier
) {
    val wishedProducts = state.products.filter { it.id in state.wishlist }
    Column(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        SimpleTopBar(
            title = "My Wishlist",
            subtitle = "${wishedProducts.size} saved items"
        )
        if (wishedProducts.isEmpty()) {
            EmptyStateView(
                icon = Icons.Outlined.FavoriteBorder,
                title = "Your wishlist is empty",
                subtitle = "Tap the heart icon on any product to save it here for later.",
                actionLabel = "Explore Store",
                onAction = { viewModel.navigate(AppRoute.Home, clearToRoot = true) },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 160.dp),
                contentPadding = PaddingValues(14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(wishedProducts, key = { it.id }) { p ->
                    ProductCard(
                        product = p,
                        isWishlisted = true,
                        onProductClick = { viewModel.navigate(AppRoute.ProductDetail(p.id)) },
                        onWishlistClick = { viewModel.toggleWishlist(p.id) },
                        onQuickAdd = {
                            viewModel.addToCart(
                                product = p,
                                color = p.colors.firstOrNull()?.name.orEmpty(),
                                size = p.sizes.firstOrNull().orEmpty(),
                                qty = p.minQty
                            )
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun PlayReelsScreen(
    state: StoreUiState,
    viewModel: StoreViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val reels = state.reelProducts.ifEmpty { state.products.take(6) }
    val pagerState = rememberPagerState(pageCount = { reels.size.coerceAtLeast(1) })

    LaunchedEffect(pagerState.currentPage, reels.size) {
        reels.getOrNull(pagerState.currentPage)?.let { viewModel.trackVideoView(it.id) }
    }

    Box(modifier = modifier.fillMaxSize().background(Color.Black)) {
        if (reels.isEmpty()) {
            EmptyStateView(
                icon = Icons.Rounded.PlayArrow,
                title = "No reels yet",
                subtitle = "Product showcase reels will appear here as soon as videos are added to your Sheet.",
                modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
            )
        } else {
            VerticalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { page ->
                val product = reels[page]
                val stats = state.videoStats[product.id]
                val liked = product.id in state.likedVideos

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
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color.Black.copy(alpha = 0.3f),
                                        Color.Transparent,
                                        Color.Black.copy(alpha = 0.85f)
                                    )
                                )
                            )
                    )

                    // Play Video action center button if video URL exists
                    if (product.video.isNotBlank()) {
                        Surface(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .size(68.dp)
                                .clip(CircleShape)
                                .clickable {
                                    runCatching {
                                        context.startActivity(
                                            Intent(Intent.ACTION_VIEW, Uri.parse(product.video))
                                        )
                                    }
                                },
                            color = Color.Black.copy(alpha = 0.62f),
                            border = BorderStroke(2.dp, Color.White)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Rounded.PlayArrow,
                                    contentDescription = "Watch video",
                                    tint = Color.White,
                                    modifier = Modifier.size(38.dp)
                                )
                            }
                        }
                    }

                    // Right action rail
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 12.dp, bottom = 36.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            IconButton(onClick = { viewModel.toggleVideoLike(product.id) }) {
                                Icon(
                                    imageVector = if (liked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                    contentDescription = "Like reel",
                                    tint = if (liked) BrandOrange else Color.White,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                            Text(
                                text = "${stats?.likes ?: 0}",
                                color = Color.White,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                        IconButton(onClick = {
                            val send = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(
                                    Intent.EXTRA_TEXT,
                                    "Check out ${product.title} for ₹${product.price} on SelaiBazar: ${product.postUrl.ifBlank { AppConfig.STORE_DOMAIN }}"
                                )
                            }
                            context.startActivity(Intent.createChooser(send, "Share Product"))
                        }) {
                            Icon(Icons.Rounded.Share, contentDescription = "Share", tint = Color.White, modifier = Modifier.size(28.dp))
                        }
                        IconButton(onClick = {
                            viewModel.addToCart(
                                product,
                                product.colors.firstOrNull()?.name.orEmpty(),
                                product.sizes.firstOrNull().orEmpty(),
                                product.minQty
                            )
                        }) {
                            Icon(Icons.Rounded.ShoppingCart, contentDescription = "Add to cart", tint = BrandGold, modifier = Modifier.size(28.dp))
                        }
                    }

                    // Bottom Product Info Card
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth(0.78f)
                            .padding(start = 16.dp, bottom = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            color = BrandOrange,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = product.category.uppercase(),
                                color = Color.White,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        Text(
                            text = product.title,
                            color = Color.White,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2
                        )
                        Text(
                            text = "₹${product.price}" + if ((stats?.views ?: 0) > 0) "  •  ${stats?.views} views" else "",
                            color = BrandGold,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { viewModel.navigate(AppRoute.ProductDetail(product.id)) },
                                colors = ButtonDefaults.buttonColors(containerColor = BrandOrange),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("View Product")
                            }
                            OutlinedButton(
                                onClick = {
                                    viewModel.addToCart(
                                        product,
                                        product.colors.firstOrNull()?.name.orEmpty(),
                                        product.sizes.firstOrNull().orEmpty(),
                                        product.minQty
                                    )
                                },
                                border = BorderStroke(1.dp, Color.White),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("Add")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun NotificationsScreen(
    state: StoreUiState,
    viewModel: StoreViewModel,
    onRequestPermission: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    Column(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        SimpleTopBar(
            title = "Notifications",
            subtitle = "Live order updates & store alerts",
            onBack = onBack,
            actions = {
                TextButton(onClick = { viewModel.markNotificationsRead() }) {
                    Text("Mark read")
                }
            }
        )

        // Auto notification permission banner
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = if (state.notificationPermissionGranted)
                    MaterialTheme.colorScheme.secondaryContainer
                else MaterialTheme.colorScheme.primaryContainer
            ),
            shape = RoundedCornerShape(16.dp)
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = if (state.notificationPermissionGranted) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsOff,
                    contentDescription = null,
                    tint = if (state.notificationPermissionGranted) SuccessGreen else BrandOrange,
                    modifier = Modifier.size(28.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (state.notificationPermissionGranted) "Auto Notifications Active" else "Allow Auto Notifications",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (state.notificationPermissionGranted)
                            "You'll receive instant alerts for order status, Delivery OTP & restocks."
                        else "Enable notifications so you never miss order tracking or flash deals.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (!state.notificationPermissionGranted) {
                    Button(
                        onClick = onRequestPermission,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text("Allow")
                    }
                } else {
                    TextButton(onClick = { StoreNotificationHelper.openAppNotificationSettings(context) }) {
                        Text("Settings")
                    }
                }
            }
        }

        if (state.notifications.isEmpty()) {
            EmptyStateView(
                icon = Icons.Rounded.LocalOffer,
                title = "All caught up!",
                subtitle = "New order updates, restocks, and SelaiBazar offers will appear here automatically.",
                modifier = Modifier.fillMaxSize()
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(state.notifications, key = { it.uniqueTag }) { notif ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (notif.type == "ORDER" || notif.type == "ORDER_UPDATE") {
                                    viewModel.openOrdersSection()
                                } else if (notif.targetId.isNotBlank()) {
                                    viewModel.navigate(AppRoute.ProductDetail(notif.targetId))
                                }
                            },
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Surface(
                                modifier = Modifier.size(40.dp),
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (notif.type.contains("ORDER")) Icons.Rounded.ShoppingBag else Icons.Rounded.LocalOffer,
                                        contentDescription = null,
                                        tint = BrandOrange,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = notif.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = notif.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (notif.date.isNotBlank()) {
                                    Text(
                                        text = notif.date,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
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
fun StaticPolicyScreen(
    policyKey: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val (title, content) = AppConfig.STATIC_POLICIES[policyKey]
        ?: ("SelaiBazar" to "Visit www.selaibazar.com for store details.")

    Column(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        SimpleTopBar(title = title, onBack = onBack)
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(
                            text = content,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/${AppConfig.SUPPORT_WHATSAPP}"))
                                )
                            }
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen)
                    ) {
                        Icon(Icons.Rounded.Call, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("WhatsApp")
                    }
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:${AppConfig.SUPPORT_EMAIL}"))
                                )
                            }
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.Email, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Email Us")
                    }
                }
            }
        }
    }
}
