package com.example.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.OrderRecord
import com.example.ui.theme.BrandGold
import com.example.ui.theme.BrandNavy
import com.example.ui.theme.BrandOrange
import com.example.ui.theme.DangerRed
import com.example.ui.theme.SuccessGreen

@Composable
fun OrdersSection(
    state: StoreUiState,
    viewModel: StoreViewModel,
    onBack: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var trackOrder by remember { mutableStateOf<OrderRecord?>(null) }
    var cancelOrder by remember { mutableStateOf<OrderRecord?>(null) }
    var returnOrder by remember { mutableStateOf<OrderRecord?>(null) }
    var reviewOrder by remember { mutableStateOf<OrderRecord?>(null) }
    var chatOrder by remember { mutableStateOf<OrderRecord?>(null) }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        SimpleTopBar(
            title = "My Orders",
            subtitle = "${state.orders.size} orders synced",
            onBack = onBack,
            actions = {
                IconButton(onClick = { viewModel.refreshOrders(silent = false) }) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Refresh orders")
                }
            }
        )

        if (state.isOrdersLoading && state.orders.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = BrandOrange)
            }
        } else if (state.orders.isEmpty()) {
            EmptyStateView(
                icon = Icons.Rounded.ShoppingBag,
                title = "No orders yet",
                subtitle = "Your placed orders, tracking timeline & prepaid Delivery OTPs appear here.",
                actionLabel = "Refresh",
                onAction = { viewModel.refreshOrders(silent = false) },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(state.orders, key = { it.orderId }) { order ->
                    OrderCard(
                        order = order,
                        onCopyOtp = { otp -> clipboard.setText(AnnotatedString(otp)) },
                        onTrack = { trackOrder = order },
                        onCancel = { cancelOrder = order },
                        onReturn = { returnOrder = order },
                        onReview = { reviewOrder = order },
                        onChat = { chatOrder = order }
                    )
                }
            }
        }
    }

    // Track timeline dialog
    trackOrder?.let { o ->
        AlertDialog(
            onDismissRequest = { trackOrder = null },
            title = { Text("Tracking #${o.orderId}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Current Status: ${o.status}", fontWeight = FontWeight.Bold, color = BrandOrange)
                    if (o.estimatedDelivery.isNotBlank()) {
                        Text("Est. Delivery: ${o.estimatedDelivery}", style = MaterialTheme.typography.bodySmall)
                    }
                    if (o.transactionId.isNotBlank()) {
                        Text("Ref: ${o.transactionId}", style = MaterialTheme.typography.bodySmall)
                    }
                    HorizontalDivider()
                    if (o.statusHistory.isEmpty()) {
                        Text("Live status synced from SelaiBazar dispatch sheet.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        o.statusHistory.forEach { entry ->
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Rounded.LocalShipping, contentDescription = null, modifier = Modifier.size(16.dp), tint = SuccessGreen)
                                Column {
                                    Text(entry.status, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                    if (entry.timestamp.isNotBlank()) Text(entry.timestamp, style = MaterialTheme.typography.labelSmall)
                                    if (entry.note.isNotBlank()) Text(entry.note, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { trackOrder = null }) { Text("Close") } }
        )
    }

    // Cancel dialog
    cancelOrder?.let { o ->
        var reason by remember { mutableStateOf("Changed my mind") }
        AlertDialog(
            onDismissRequest = { cancelOrder = null },
            title = { Text("Cancel Order #${o.orderId}?") },
            text = {
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Reason for cancellation") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.cancelOrder(o.orderId, reason)
                        cancelOrder = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DangerRed)
                ) { Text("Confirm Cancel") }
            },
            dismissButton = { TextButton(onClick = { cancelOrder = null }) { Text("Keep Order") } }
        )
    }

    // Return / Exchange dialog with zero-permission Photo Picker
    returnOrder?.let { o ->
        var reqType by remember { mutableStateOf("Return") }
        var reason by remember { mutableStateOf("") }
        var refundUpi by remember { mutableStateOf("") }
        var replacementVariant by remember { mutableStateOf("") }
        var pickedUris by remember { mutableStateOf<List<Uri>>(emptyList()) }
        val picker = rememberLauncherForActivityResult(
            ActivityResultContracts.PickMultipleVisualMedia(maxItems = 4)
        ) { uris -> pickedUris = uris }
        val firstItem = o.items.firstOrNull()

        AlertDialog(
            onDismissRequest = { returnOrder = null },
            title = { Text("Return / Exchange #${o.orderId}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = reqType == "Return", onClick = { reqType = "Return" }, label = { Text("Return") })
                        FilterChip(selected = reqType == "Exchange", onClick = { reqType = "Exchange" }, label = { Text("Exchange") })
                    }
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it },
                        label = { Text("Describe issue") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (reqType == "Return") {
                        OutlinedTextField(
                            value = refundUpi,
                            onValueChange = { refundUpi = it },
                            label = { Text("Refund UPI ID (name@upi)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        OutlinedTextField(
                            value = replacementVariant,
                            onValueChange = { replacementVariant = it },
                            label = { Text("Needed Color / Size") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    OutlinedButton(onClick = {
                        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }) {
                        Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (pickedUris.isEmpty()) "Add Photos (Max 4)" else "${pickedUris.size} photo(s) selected")
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.submitReturnRequest(
                            order = o,
                            productId = firstItem?.productId ?: o.orderId,
                            productTitle = firstItem?.title ?: o.itemsSummary.take(60),
                            requestType = reqType,
                            policyDays = 7,
                            replacementVariant = replacementVariant,
                            reason = reason,
                            refundUpi = refundUpi,
                            photoUris = pickedUris
                        )
                        returnOrder = null
                    },
                    enabled = reason.isNotBlank() && (reqType == "Exchange" || refundUpi.contains("@"))
                ) { Text("Submit Request") }
            },
            dismissButton = { TextButton(onClick = { returnOrder = null }) { Text("Cancel") } }
        )
    }

    // Rate & Review dialog with Photo Picker
    reviewOrder?.let { o ->
        var rating by remember { mutableIntStateOf(5) }
        var comment by remember { mutableStateOf("") }
        var pickedUris by remember { mutableStateOf<List<Uri>>(emptyList()) }
        val picker = rememberLauncherForActivityResult(
            ActivityResultContracts.PickMultipleVisualMedia(maxItems = 3)
        ) { uris -> pickedUris = uris }
        val productId = o.items.firstOrNull()?.productId ?: ""

        AlertDialog(
            onDismissRequest = { reviewOrder = null },
            title = { Text("Rate Your Order") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.Center, modifier = Modifier.fillMaxWidth()) {
                        (1..5).forEach { star ->
                            IconButton(onClick = { rating = star }) {
                                Icon(
                                    imageVector = if (star <= rating) Icons.Filled.Star else Icons.Outlined.StarBorder,
                                    contentDescription = "$star stars",
                                    tint = BrandGold,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = comment,
                        onValueChange = { comment = it },
                        label = { Text("Share your feedback") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedButton(onClick = {
                        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }) {
                        Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (pickedUris.isEmpty()) "Add Photos" else "${pickedUris.size} selected")
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.submitReview(
                            productId = productId.ifBlank { o.orderId },
                            orderId = o.orderId,
                            rating = rating,
                            comment = comment,
                            photoUris = pickedUris
                        )
                        reviewOrder = null
                    },
                    enabled = comment.isNotBlank()
                ) { Text("Submit Review") }
            },
            dismissButton = { TextButton(onClick = { reviewOrder = null }) { Text("Cancel") } }
        )
    }

    // Order Support Chat Dialog
    chatOrder?.let { o ->
        var msgInput by remember { mutableStateOf("") }
        LaunchedEffect(o.orderId) { viewModel.loadOrderChat(o.orderId) }
        val msgs = state.orderChatMessages[o.orderId].orEmpty()

        AlertDialog(
            onDismissRequest = { chatOrder = null },
            title = { Text("Order Chat #${o.orderId}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LazyColumn(modifier = Modifier.fillMaxWidth().height(180.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (msgs.isEmpty()) {
                            item { Text("Send a message to our dispatch team about this order.", style = MaterialTheme.typography.bodySmall) }
                        }
                        items(msgs, key = { it.id }) { m ->
                            Surface(
                                color = if (m.sender == "user") MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "${if (m.sender == "user") "You" else "Support"}: ${m.text}",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(8.dp)
                                )
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = msgInput,
                            onValueChange = { msgInput = it },
                            placeholder = { Text("Type message…") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = {
                            if (msgInput.isNotBlank()) {
                                viewModel.sendOrderChat(o.orderId, msgInput)
                                msgInput = ""
                            }
                        }) {
                            Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send", tint = BrandOrange)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { chatOrder = null }) { Text("Close") } }
        )
    }
}

@Composable
private fun OrderCard(
    order: OrderRecord,
    onCopyOtp: (String) -> Unit,
    onTrack: () -> Unit,
    onCancel: () -> Unit,
    onReturn: () -> Unit,
    onReview: () -> Unit,
    onChat: () -> Unit
) {
    val badgeColor = when {
        order.isCancelled -> DangerRed
        order.isDelivered -> SuccessGreen
        else -> BrandOrange
    }
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("#${order.orderId}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (order.date.isNotBlank()) {
                        Text(order.date, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Surface(color = badgeColor.copy(alpha = 0.14f), shape = RoundedCornerShape(999.dp)) {
                    Text(
                        text = order.status,
                        color = badgeColor,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Text(order.itemsSummary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Total: ₹${order.total} (${order.paymentMethod})", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                if (order.estimatedDelivery.isNotBlank() && !order.isDelivered && !order.isCancelled) {
                    Text("ETA: ${order.estimatedDelivery}", style = MaterialTheme.typography.labelSmall, color = SuccessGreen)
                }
            }

            // Prominent Prepaid Delivery OTP Card
            if (order.isPrepaid && order.deliveryOtp.isNotBlank() && !order.isDelivered && !order.isCancelled) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().clickable { onCopyOtp(order.deliveryOtp) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("PREPAID DELIVERY OTP", style = MaterialTheme.typography.labelSmall, color = BrandNavy)
                            Text(order.deliveryOtp, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = BrandNavy)
                        }
                        Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy Delivery OTP", tint = BrandNavy)
                    }
                }
            }

            if (order.refundRefId.isNotBlank()) {
                Text("Refund Ref: ${order.refundRefId}", style = MaterialTheme.typography.labelSmall, color = SuccessGreen)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(onClick = onTrack, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 6.dp)) {
                    Text("Track", style = MaterialTheme.typography.labelSmall)
                }
                OutlinedButton(onClick = onChat, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 6.dp)) {
                    Icon(Icons.Rounded.ChatBubbleOutline, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(3.dp))
                    Text("Chat", style = MaterialTheme.typography.labelSmall)
                }
                if (order.isDelivered) {
                    OutlinedButton(onClick = onReturn, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 6.dp)) {
                        Text("Return", style = MaterialTheme.typography.labelSmall)
                    }
                    Button(onClick = onReview, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 6.dp)) {
                        Text("Rate", style = MaterialTheme.typography.labelSmall)
                    }
                } else if (!order.isCancelled) {
                    OutlinedButton(
                        onClick = onCancel,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = DangerRed),
                        contentPadding = PaddingValues(horizontal = 6.dp)
                    ) {
                        Text("Cancel", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}
