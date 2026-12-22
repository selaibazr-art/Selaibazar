package com.example.ui

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AssignmentReturn
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material.icons.rounded.ThumbDown
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.data.AppConfig
import com.example.data.AppRoute
import com.example.ui.theme.BrandGold
import com.example.ui.theme.BrandNavy
import com.example.ui.theme.BrandOrange
import com.example.ui.theme.DangerRed
import com.example.ui.theme.SuccessGreen

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProductDetailScreen(
    productId: String,
    state: StoreUiState,
    viewModel: StoreViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val product = state.products.firstOrNull { it.id == productId }
    if (product == null) {
        Column(modifier = modifier.fillMaxSize()) {
            SimpleTopBar(title = "Product", onBack = onBack)
            EmptyStateView(
                icon = Icons.Rounded.ShoppingCart,
                title = "Product unavailable",
                subtitle = "It may have been updated or removed from the catalog.",
                actionLabel = "Back to Home",
                onAction = onBack
            )
        }
        return
    }

    var selectedColor by remember(product.id) { mutableStateOf(product.colors.firstOrNull()?.name.orEmpty()) }
    var selectedSize by remember(product.id) { mutableStateOf(product.sizes.firstOrNull().orEmpty()) }
    var quantity by remember(product.id) { mutableIntStateOf(product.minQty) }
    var pinInput by remember(state.deliveryPincode) { mutableStateOf(state.deliveryPincode) }
    var showLightbox by remember { mutableStateOf(false) }
    var showSizeChart by remember { mutableStateOf(false) }

    val gallery = remember(product.id, selectedColor) { product.displayImagesFor(selectedColor) }
    val pagerState = rememberPagerState(pageCount = { gallery.size.coerceAtLeast(1) })
    val unitPrice = product.unitPriceFor(selectedSize)
    val availStock = product.availableStockFor(selectedColor, selectedSize)
    val discount = AppConfig.discountPercent(unitPrice, product.oldPrice)
    val isWishlisted = product.id in state.wishlist
    val reviews = remember(state.reviews, product.id) {
        state.reviews.filter { it.productId == product.id }
    }
    val similar = remember(state.products, product.id) {
        state.products.filter { it.category == product.category && it.id != product.id }.take(8)
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            SimpleTopBar(
                title = product.brand,
                subtitle = product.category,
                onBack = onBack,
                actions = {
                    IconButton(onClick = { viewModel.toggleWishlist(product.id) }) {
                        Icon(
                            imageVector = if (isWishlisted) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                            contentDescription = "Wishlist",
                            tint = if (isWishlisted) BrandOrange else MaterialTheme.colorScheme.onSurface
                        )
                    }
                    IconButton(onClick = {
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(
                                Intent.EXTRA_TEXT,
                                "${product.title} at ₹$unitPrice on SelaiBazar!\n${product.postUrl.ifBlank { AppConfig.STORE_DOMAIN }}"
                            )
                        }
                        context.startActivity(Intent.createChooser(send, "Share Product"))
                    }) {
                        Icon(Icons.Rounded.Share, contentDescription = "Share product")
                    }
                }
            )
        },
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 8.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { viewModel.addToCart(product, selectedColor, selectedSize, quantity, openCart = false) },
                        enabled = availStock > 0,
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("pdp_add_to_cart_button"),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.5.dp, BrandOrange),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = BrandOrange)
                    ) {
                        Icon(Icons.Rounded.ShoppingCart, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Add to Cart", fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = { viewModel.addToCart(product, selectedColor, selectedSize, quantity, openCart = true) },
                        enabled = availStock > 0,
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("pdp_buy_now_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = BrandOrange)
                    ) {
                        Text(if (availStock > 0) "Buy Now ₹${unitPrice * quantity}" else "Out of Stock", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(MaterialTheme.colorScheme.background),
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Image Gallery Pager
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .background(MaterialTheme.colorScheme.surface)
                        .clickable { if (gallery.isNotEmpty()) showLightbox = true }
                ) {
                    HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { idx ->
                        val url = gallery.getOrNull(idx).orEmpty()
                        AsyncImage(
                            model = url,
                            contentDescription = product.title,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    if (discount > 0) {
                        Surface(
                            modifier = Modifier.align(Alignment.TopStart).padding(14.dp),
                            color = BrandOrange,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "$discount% OFF",
                                color = Color.White,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                    if (gallery.size > 1) {
                        Surface(
                            modifier = Modifier.align(Alignment.BottomCenter).padding(12.dp),
                            color = Color.Black.copy(alpha = 0.6f),
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = "${pagerState.currentPage + 1} / ${gallery.size}",
                                color = Color.White,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            // Title, Price, Stock
            item {
                Surface(color = MaterialTheme.colorScheme.surface) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = product.brand.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary,
                                fontWeight = FontWeight.Bold
                            )
                            RatingPill(rating = product.avgRating, count = product.reviewCount)
                            if (product.soldCount > 0) {
                                Text(
                                    text = "${product.soldCount}+ sold",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Text(
                            text = product.title,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "₹$unitPrice",
                                style = MaterialTheme.typography.displaySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (product.oldPrice > unitPrice) {
                                Text(
                                    text = "₹${product.oldPrice}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textDecoration = TextDecoration.LineThrough
                                )
                            }
                            if (discount > 0) {
                                Text(
                                    text = "Save ₹${product.oldPrice - unitPrice}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = SuccessGreen,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Text(
                            text = buildString {
                                append("Inclusive of all taxes")
                                if (product.gst > 0) append(" (${product.gst.toInt()}% GST)")
                                if (product.minQty > 1) append("  •  Min Order Qty: ${product.minQty}")
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = when {
                                availStock <= 0 -> "Currently Out of Stock"
                                availStock <= 8 -> "Hurry! Only $availStock left in stock"
                                else -> "In Stock ($availStock available)"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = if (availStock <= 0) DangerRed else if (availStock <= 8) BrandOrange else SuccessGreen
                        )
                    }
                }
            }

            // Color & Size Variant Selectors + Quantity Stepper
            if (product.colors.isNotEmpty() || product.sizes.isNotEmpty() || availStock > 0) {
                item {
                    Surface(color = MaterialTheme.colorScheme.surface) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            if (product.colors.isNotEmpty()) {
                                Text("Color: $selectedColor", style = MaterialTheme.typography.titleSmall)
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    product.colors.forEach { color ->
                                        val active = color.name == selectedColor
                                        val parsedHex = parseHexColor(color.hex)
                                        Surface(
                                            modifier = Modifier
                                                .height(48.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .border(
                                                    width = if (active) 2.dp else 1.dp,
                                                    color = if (active) BrandOrange else MaterialTheme.colorScheme.outline,
                                                    shape = RoundedCornerShape(10.dp)
                                                )
                                                .clickable { selectedColor = color.name },
                                            color = if (active) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                                            else MaterialTheme.colorScheme.surface
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                if (parsedHex != null) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(16.dp)
                                                            .clip(CircleShape)
                                                            .background(parsedHex)
                                                            .border(1.dp, Color.Gray.copy(0.4f), CircleShape)
                                                    )
                                                }
                                                Text(color.name, style = MaterialTheme.typography.labelLarge)
                                            }
                                        }
                                    }
                                }
                            }

                            if (product.sizes.isNotEmpty()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Size / Pack: $selectedSize", style = MaterialTheme.typography.titleSmall)
                                    if (product.sizeChart.isNotBlank()) {
                                        TextButton(onClick = { showSizeChart = true }) {
                                            Icon(Icons.Rounded.Straighten, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Size Chart")
                                        }
                                    }
                                }
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    product.sizes.forEach { size ->
                                        val active = size == selectedSize
                                        Surface(
                                            modifier = Modifier
                                                .height(48.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .border(
                                                    width = if (active) 2.dp else 1.dp,
                                                    color = if (active) BrandOrange else MaterialTheme.colorScheme.outline,
                                                    shape = RoundedCornerShape(10.dp)
                                                )
                                                .clickable { selectedSize = size },
                                            color = if (active) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                                            else MaterialTheme.colorScheme.surface
                                        ) {
                                            Box(modifier = Modifier.padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
                                                Text(size, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }

                            // Quantity stepper
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text("Quantity", style = MaterialTheme.typography.titleSmall)
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(
                                            onClick = { if (quantity > product.minQty) quantity-- },
                                            enabled = quantity > product.minQty
                                        ) {
                                            Icon(Icons.Rounded.Remove, contentDescription = "Decrease quantity")
                                        }
                                        Text(
                                            text = "$quantity",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 12.dp)
                                        )
                                        IconButton(
                                            onClick = { if (quantity < availStock) quantity++ },
                                            enabled = quantity < availStock
                                        ) {
                                            Icon(Icons.Rounded.Add, contentDescription = "Increase quantity")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Delivery PIN Checker
            item {
                Surface(color = MaterialTheme.colorScheme.surface) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Check Delivery & ETA", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = pinInput,
                                onValueChange = { pinInput = it.filter { c -> c.isDigit() }.take(6) },
                                label = { Text("Enter 6-digit PIN") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = { viewModel.checkDeliveryPincode(pinInput, product.weight, product.codAllowed) },
                                modifier = Modifier.height(52.dp),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                if (state.checkingServiceability) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        color = Color.White,
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Text("Check")
                                }
                            }
                        }
                        if (pinInput.length == 6 && !AppConfig.checkDeliveryZone(product, pinInput)) {
                            Text(
                                text = "Sorry, this product is restricted from delivering to PIN $pinInput.",
                                style = MaterialTheme.typography.bodySmall,
                                color = DangerRed
                            )
                        }
                        state.serviceability?.let { svc ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = if (svc.serviceable) SuccessGreen else DangerRed,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = if (svc.serviceable) {
                                        buildString {
                                            append("Deliverable to ${state.deliveryPincode}")
                                            val eta = svc.etdDate.ifBlank { svc.etdRange }
                                            if (eta.isNotBlank()) append(" • Est. $eta")
                                            if (svc.courierName.isNotBlank()) append(" via ${svc.courierName}")
                                        }
                                    } else svc.message.ifBlank { "Service unavailable at this PIN." },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (svc.serviceable) SuccessGreen else DangerRed
                                )
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            TrustIconRow(Icons.Rounded.AssignmentReturn, product.returnPolicy.label)
                            TrustIconRow(
                                Icons.Rounded.Payments,
                                if (product.codAllowed) "COD Available" else "Prepaid Only"
                            )
                            TrustIconRow(Icons.Rounded.VerifiedUser, "Quality Checked")
                        }
                    }
                }
            }

            // Description & Specs
            if (product.description.isNotBlank() || product.specs.isNotEmpty() || product.inTheBox.isNotBlank()) {
                item {
                    Surface(color = MaterialTheme.colorScheme.surface) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("Product Details", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            if (product.inTheBox.isNotBlank()) {
                                Text("In the Box: ${product.inTheBox}", style = MaterialTheme.typography.bodyMedium, color = BrandNavy)
                            }
                            if (product.description.isNotBlank()) {
                                Text(
                                    text = product.description,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (product.specs.isNotEmpty()) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                                product.specs.forEach { spec ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(spec.k, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(0.45f))
                                        Text(spec.v, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(0.55f))
                                    }
                                }
                            }
                            if (product.mfgInfo.isNotEmpty()) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                                Text("Manufacturer & Compliance", style = MaterialTheme.typography.titleSmall)
                                product.mfgInfo.forEach { info ->
                                    Row(modifier = Modifier.fillMaxWidth()) {
                                        Text(info.k, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(0.45f))
                                        Text(info.v, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(0.55f))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Ratings & Reviews
            item {
                Surface(color = MaterialTheme.colorScheme.surface) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Ratings & Reviews (${reviews.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            RatingPill(rating = product.avgRating, count = product.reviewCount)
                        }
                        if (reviews.isEmpty()) {
                            Text(
                                text = "No reviews yet. Delivered buyers can rate this product in My Orders.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            reviews.take(10).forEach { r ->
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(r.customerName, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                            Row {
                                                repeat(r.rating) {
                                                    Icon(Icons.Filled.Star, contentDescription = null, tint = BrandGold, modifier = Modifier.size(14.dp))
                                                }
                                            }
                                        }
                                        if (r.comment.isNotBlank()) {
                                            Text(r.comment, style = MaterialTheme.typography.bodySmall)
                                        }
                                        if (r.photos.isNotEmpty()) {
                                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                items(r.photos) { photo ->
                                                    AsyncImage(
                                                        model = photo,
                                                        contentDescription = "Customer photo",
                                                        contentScale = ContentScale.Crop,
                                                        modifier = Modifier.size(64.dp).clip(RoundedCornerShape(8.dp))
                                                    )
                                                }
                                            }
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            TextButton(onClick = { viewModel.voteReview(r, true) }) {
                                                Icon(Icons.Rounded.ThumbUp, contentDescription = "Helpful", modifier = Modifier.size(14.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("${r.likes}", style = MaterialTheme.typography.labelSmall)
                                            }
                                            TextButton(onClick = { viewModel.voteReview(r, false) }) {
                                                Icon(Icons.Rounded.ThumbDown, contentDescription = "Not helpful", modifier = Modifier.size(14.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("${r.dislikes}", style = MaterialTheme.typography.labelSmall)
                                            }
                                            if (r.date.isNotBlank()) {
                                                Spacer(Modifier.weight(1f))
                                                Text(r.date, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Similar Products
            if (similar.isNotEmpty()) {
                item {
                    SectionHeader(title = "Similar Products")
                    Spacer(Modifier.height(6.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(similar, key = { "sim_${it.id}" }) { p ->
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
        }
    }

    if (showLightbox && gallery.isNotEmpty()) {
        Dialog(
            onDismissRequest = { showLightbox = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
                HorizontalPager(
                    state = rememberPagerState(initialPage = pagerState.currentPage, pageCount = { gallery.size }),
                    modifier = Modifier.fillMaxSize()
                ) { idx ->
                    AsyncImage(
                        model = gallery[idx],
                        contentDescription = product.title,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                IconButton(
                    onClick = { showLightbox = false },
                    modifier = Modifier.align(Alignment.TopEnd).padding(16.dp)
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close preview", tint = Color.White)
                }
            }
        }
    }

    if (showSizeChart) {
        AlertDialog(
            onDismissRequest = { showSizeChart = false },
            title = { Text("Size Chart") },
            text = {
                if (product.sizeChart.startsWith("http")) {
                    AsyncImage(
                        model = AppConfig.normalizeImageUrl(product.sizeChart),
                        contentDescription = "Size chart",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxWidth().height(280.dp)
                    )
                } else {
                    Text(product.sizeChart)
                }
            },
            confirmButton = {
                TextButton(onClick = { showSizeChart = false }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun TrustIconRow(icon: ImageVector, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Icon(icon, contentDescription = null, tint = BrandNavy, modifier = Modifier.size(20.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

private fun parseHexColor(hex: String): Color? {
    val clean = hex.trim().removePrefix("#")
    if (clean.length != 6 && clean.length != 8) return null
    return runCatching {
        Color(android.graphics.Color.parseColor("#$clean"))
    }.getOrNull()
}
