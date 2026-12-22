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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.ShoppingCart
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
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.AppConfig
import com.example.data.AppRoute
import com.example.data.CheckoutStep
import com.example.data.SavedAddress
import com.example.ui.theme.BrandNavy
import com.example.ui.theme.BrandOrange
import com.example.ui.theme.SuccessGreen
import kotlinx.coroutines.launch

@Composable
fun CartCheckoutScreen(
    state: StoreUiState,
    viewModel: StoreViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var fullName by remember(state.savedAddress) { mutableStateOf(state.savedAddress.fullName.ifBlank { state.user.name }) }
    var phone by remember(state.savedAddress) { mutableStateOf(state.savedAddress.phone.ifBlank { state.user.phone }) }
    var houseStreet by remember(state.savedAddress) { mutableStateOf(state.savedAddress.houseStreet) }
    var areaLandmark by remember(state.savedAddress) { mutableStateOf(state.savedAddress.areaLandmark) }
    var city by remember(state.savedAddress) { mutableStateOf(state.savedAddress.city) }
    var stateName by remember(state.savedAddress) { mutableStateOf(state.savedAddress.state) }
    var pincode by remember(state.savedAddress) { mutableStateOf(state.savedAddress.pincode.ifBlank { state.deliveryPincode }) }
    var pinStatus by remember { mutableStateOf("") }

    var couponInput by remember { mutableStateOf("") }
    var selectedOnlinePayment by remember { mutableStateOf(false) }
    val codAllowedForAll = state.cart.all { it.product.codAllowed }

    LaunchedEffect(pincode) {
        if (pincode.length == 6 && city.isBlank()) {
            val loc = viewModel.lookupPincode(pincode)
            if (loc != null) {
                city = loc.city
                stateName = loc.state
                if (areaLandmark.isBlank()) areaLandmark = loc.area
                pinStatus = "${loc.city}, ${loc.state}"
            }
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            SimpleTopBar(
                title = "Cart & Checkout",
                subtitle = if (state.cart.isEmpty()) "Empty cart" else "${state.cartCount} item(s) • Step ${state.checkoutStep.ordinal + 1}/3",
                onBack = onBack
            )
        }
    ) { padding ->
        if (state.cart.isEmpty() && state.lastPlacedOrder == null) {
            EmptyStateView(
                icon = Icons.Rounded.ShoppingCart,
                title = "Your cart is empty",
                subtitle = "Add tailoring tools, threads, or boutique supplies to start shopping.",
                actionLabel = "Continue Shopping",
                onAction = { viewModel.navigate(AppRoute.Home, clearToRoot = true) },
                modifier = Modifier.fillMaxSize().padding(padding)
            )
            return@Scaffold
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(MaterialTheme.colorScheme.background),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Stepper Indicator
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StepPill("1. Address", state.checkoutStep == CheckoutStep.ADDRESS, Modifier.weight(1f)) {
                        viewModel.setCheckoutStep(CheckoutStep.ADDRESS)
                    }
                    StepPill("2. Confirm", state.checkoutStep == CheckoutStep.CONFIRM, Modifier.weight(1f)) {
                        if (fullName.isNotBlank() && pincode.length == 6 && houseStreet.isNotBlank()) {
                            viewModel.saveShippingAddress(SavedAddress(fullName, phone, houseStreet, areaLandmark, city, stateName, pincode))
                            viewModel.setCheckoutStep(CheckoutStep.CONFIRM)
                        }
                    }
                    StepPill("3. Payment", state.checkoutStep == CheckoutStep.PAYMENT, Modifier.weight(1f)) {
                        if (state.savedAddress.isComplete) viewModel.setCheckoutStep(CheckoutStep.PAYMENT)
                    }
                }
            }

            // Cart Items (always compactly visible on Step 1)
            if (state.checkoutStep == CheckoutStep.ADDRESS) {
                items(state.cart, key = { it.key }) { item ->
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AsyncImage(
                                model = item.product.primaryImage,
                                contentDescription = item.product.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { viewModel.navigate(AppRoute.ProductDetail(item.product.id)) }
                            )
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(item.product.title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                val variant = listOf(item.color, item.size).filter { it.isNotBlank() }.joinToString(" • ")
                                if (variant.isNotBlank()) {
                                    Text(variant, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text("₹${item.lineTotal}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = BrandOrange)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(onClick = { viewModel.updateCartQuantity(item.key, -1) }) {
                                        Icon(Icons.Rounded.Remove, contentDescription = "Decrease")
                                    }
                                    Text("${item.quantity}", fontWeight = FontWeight.Bold)
                                    IconButton(onClick = { viewModel.updateCartQuantity(item.key, 1) }) {
                                        Icon(Icons.Rounded.Add, contentDescription = "Increase")
                                    }
                                    Spacer(Modifier.weight(1f))
                                    IconButton(onClick = { viewModel.moveCartItemToWishlist(item) }) {
                                        Icon(Icons.Outlined.FavoriteBorder, contentDescription = "Move to wishlist")
                                    }
                                    IconButton(onClick = { viewModel.removeFromCart(item.key) }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove")
                                    }
                                }
                            }
                        }
                    }
                }

                // Shipping Address Form
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("Delivery Address", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            OutlinedTextField(
                                value = fullName,
                                onValueChange = { fullName = it },
                                label = { Text("Full Name") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = phone,
                                onValueChange = { phone = it.filter { c -> c.isDigit() }.take(10) },
                                label = { Text("10-digit Mobile Number") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = pincode,
                                    onValueChange = { pincode = it.filter { c -> c.isDigit() }.take(6) },
                                    label = { Text("PIN Code") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                Button(
                                    onClick = {
                                        scope.launch {
                                            val loc = viewModel.lookupPincode(pincode)
                                            if (loc != null) {
                                                city = loc.city
                                                stateName = loc.state
                                                if (areaLandmark.isBlank()) areaLandmark = loc.area
                                                pinStatus = "Auto-filled: ${loc.city}, ${loc.state}"
                                            } else {
                                                pinStatus = "PIN not found"
                                            }
                                            viewModel.checkDeliveryPincode(pincode)
                                        }
                                    },
                                    modifier = Modifier.height(54.dp),
                                    shape = RoundedCornerShape(10.dp)
                                ) { Text("Autofill") }
                            }
                            if (pinStatus.isNotBlank()) {
                                Text(pinStatus, style = MaterialTheme.typography.labelSmall, color = SuccessGreen)
                            }
                            OutlinedTextField(
                                value = houseStreet,
                                onValueChange = { houseStreet = it },
                                label = { Text("House / Flat / Road / Street") },
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = areaLandmark,
                                onValueChange = { areaLandmark = it },
                                label = { Text("Area / Landmark (Optional)") },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = city,
                                    onValueChange = { city = it },
                                    label = { Text("City / District") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = stateName,
                                    onValueChange = { stateName = it },
                                    label = { Text("State") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Button(
                                onClick = {
                                    val addr = SavedAddress(fullName, phone, houseStreet, areaLandmark, city, stateName, pincode)
                                    viewModel.saveShippingAddress(addr)
                                    if (addr.isComplete) {
                                        viewModel.setCheckoutStep(CheckoutStep.CONFIRM)
                                    }
                                },
                                enabled = fullName.isNotBlank() && phone.length == 10 && houseStreet.isNotBlank() && city.isNotBlank() && pincode.length == 6,
                                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("checkout_continue_confirm"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Continue to Order Summary")
                            }
                        }
                    }
                }
            }

            if (state.checkoutStep == CheckoutStep.CONFIRM) {
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Delivering To", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                TextButton(onClick = { viewModel.setCheckoutStep(CheckoutStep.ADDRESS) }) {
                                    Text("Change")
                                }
                            }
                            Text(state.savedAddress.fullName, fontWeight = FontWeight.SemiBold)
                            Text(state.savedAddress.toFormattedString(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("+91 ${state.savedAddress.phone}", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }

                // Coupon Card
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Rounded.LocalOffer, contentDescription = null, tint = BrandOrange)
                                Text("Apply Coupon", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = couponInput,
                                    onValueChange = { couponInput = it.uppercase() },
                                    placeholder = { Text("Enter coupon code") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                Button(
                                    onClick = { viewModel.applyCoupon(couponInput) },
                                    modifier = Modifier.height(54.dp),
                                    shape = RoundedCornerShape(10.dp)
                                ) { Text("Apply") }
                            }
                            state.appliedCoupon?.let { c ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = c.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (c.valid) SuccessGreen else MaterialTheme.colorScheme.error
                                    )
                                    if (c.valid) {
                                        TextButton(onClick = { viewModel.clearCoupon() }) { Text("Remove") }
                                    }
                                }
                            }
                        }
                    }
                }

                // SelaiBazar Coins Card
                if (state.user.isLoggedIn && state.user.coins > 0) {
                    item {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.MonetizationOn, contentDescription = null, tint = Color(0xFFB57C00))
                                    Column {
                                        Text("Use SelaiBazar Coins (${state.user.coins})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text(
                                            text = if (state.cartSubtotal < AppConfig.MIN_COINS_ORDER_AMOUNT)
                                                "Minimum order ₹${AppConfig.MIN_COINS_ORDER_AMOUNT} required"
                                            else "Save ₹${state.maxRedeemableCoins} (${state.user.tier.name} tier)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Switch(
                                    checked = state.useCoinsAtCheckout && state.maxRedeemableCoins > 0,
                                    enabled = state.maxRedeemableCoins > 0,
                                    onCheckedChange = { viewModel.toggleUseCoins(it) }
                                )
                            }
                        }
                    }
                }

                // Price Breakdown Card
                item {
                    PriceBreakdownCard(state = state)
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = { viewModel.setCheckoutStep(CheckoutStep.PAYMENT) },
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("checkout_continue_payment"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Proceed to Payment • ₹${state.payableTotal}", fontWeight = FontWeight.Bold)
                    }
                }
            }

            if (state.checkoutStep == CheckoutStep.PAYMENT) {
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("Choose Payment Method", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

                            PaymentOptionRow(
                                selected = !selectedOnlinePayment && codAllowedForAll,
                                enabled = codAllowedForAll,
                                title = "Cash on Delivery (COD)",
                                subtitle = if (codAllowedForAll) "Pay cash or UPI when parcel arrives"
                                else "Disabled because an item requires Prepaid",
                                onClick = { if (codAllowedForAll) selectedOnlinePayment = false }
                            )

                            PaymentOptionRow(
                                selected = selectedOnlinePayment || !codAllowedForAll,
                                enabled = true,
                                title = "Online Payment (PhonePe / UPI / Card)",
                                subtitle = "Includes secure 4-digit Prepaid Delivery OTP",
                                onClick = { selectedOnlinePayment = true }
                            )
                        }
                    }
                }

                item { PriceBreakdownCard(state = state) }

                if (state.pendingOnlineOrderId != null) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text("Waiting for Payment Confirmation (#${state.pendingOnlineOrderId})", fontWeight = FontWeight.Bold)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = { viewModel.verifyPendingOnlinePayment() }) {
                                        Text("I Have Paid — Verify")
                                    }
                                    state.pendingPaymentRedirectUrl?.let { url ->
                                        OutlinedButton(onClick = {
                                            runCatching {
                                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                            }
                                        }) { Text("Reopen") }
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    val useOnline = selectedOnlinePayment || !codAllowedForAll
                    Button(
                        onClick = {
                            viewModel.placeOrder(
                                isOnlinePayment = useOnline,
                                paymentMethodLabel = if (useOnline) "PhonePe Online" else "Cash on Delivery",
                                onOnlineRedirect = { url ->
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                    }
                                }
                            )
                        },
                        enabled = !state.isPlacingOrder,
                        modifier = Modifier.fillMaxWidth().height(54.dp).testTag("place_order_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = BrandOrange)
                    ) {
                        if (state.isPlacingOrder) {
                            CircularProgressIndicator(modifier = Modifier.size(22.dp), color = Color.White, strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Rounded.Payments, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (useOnline) "Pay ₹${state.payableTotal} Securely" else "Place COD Order • ₹${state.payableTotal}",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }

    state.lastPlacedOrder?.let { order ->
        AlertDialog(
            onDismissRequest = { viewModel.dismissOrderSuccess() },
            icon = { Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = SuccessGreen, modifier = Modifier.size(44.dp)) },
            title = { Text("Order Placed! #${order.orderId}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Thank you for shopping with SelaiBazar! Total payable: ₹${order.total} (${order.paymentMethod}).")
                    if (order.deliveryOtp.isNotBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("PREPAID DELIVERY OTP", style = MaterialTheme.typography.labelSmall, color = BrandNavy)
                                Text(order.deliveryOtp, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold, color = BrandNavy)
                                Text("Share only when receiving your parcel", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.dismissOrderSuccess()
                    viewModel.openOrdersSection()
                }) { Text("Track Order") }
            },
            dismissButton = {
                TextButton(onClick = {
                    viewModel.dismissOrderSuccess()
                    viewModel.navigate(AppRoute.Home, clearToRoot = true)
                }) { Text("Home") }
            }
        )
    }
}

@Composable
private fun StepPill(label: String, active: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Surface(
        modifier = modifier.height(40.dp).clip(RoundedCornerShape(10.dp)).clickable(onClick = onClick),
        color = if (active) BrandOrange else MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, if (active) BrandOrange else MaterialTheme.colorScheme.outline)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = if (active) Color.White else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun PriceBreakdownCard(state: StoreUiState) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Text("Price Details", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            SummaryRow("MRP Total", "₹${state.cartMrpTotal}")
            if (state.cartSavings > 0) SummaryRow("Product Discount", "-₹${state.cartSavings}", SuccessGreen)
            SummaryRow("Subtotal", "₹${state.cartSubtotal}")
            SummaryRow("Delivery Fee", if (state.shippingFee == 0) "FREE" else "₹${state.shippingFee}", if (state.shippingFee == 0) SuccessGreen else null)
            if (state.couponDiscount > 0) SummaryRow("Coupon Discount", "-₹${state.couponDiscount}", SuccessGreen)
            if (state.appliedCoinsDiscount > 0) SummaryRow("SelaiBazar Coins", "-₹${state.appliedCoinsDiscount}", SuccessGreen)
            if (state.includedGst > 0.01) SummaryRow("Included GST", "₹${"%.2f".format(state.includedGst)}")
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
            SummaryRow("Total Payable", "₹${state.payableTotal}", bold = true)
        }
    }
}

@Composable
private fun SummaryRow(label: String, value: String, valueColor: Color? = null, bold: Boolean = false) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = if (bold) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal)
        Text(
            text = value,
            style = if (bold) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold || valueColor != null) FontWeight.Bold else FontWeight.Medium,
            color = valueColor ?: MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun PaymentOptionRow(
    selected: Boolean,
    enabled: Boolean,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f),
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) BrandOrange else MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RadioButton(selected = selected, onClick = onClick, enabled = enabled)
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
