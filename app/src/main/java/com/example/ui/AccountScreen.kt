package com.example.ui

import android.content.Intent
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForwardIos
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.res.stringResource
import com.example.R
import com.example.data.AppConfig
import com.example.data.AppRoute
import com.example.data.ProfileSection
import com.example.data.SavedAddress
import com.example.firebase.GoogleAuthHelper
import com.example.notifications.StoreNotificationHelper
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.example.ui.theme.BrandGold
import com.example.ui.theme.BrandNavy
import com.example.ui.theme.BrandOrange
import com.example.ui.theme.DangerRed
import com.example.ui.theme.SuccessGreen

@Composable
fun AccountScreen(
    state: StoreUiState,
    viewModel: StoreViewModel,
    onRequestNotifPermission: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!state.user.isLoggedIn && state.profileSection != ProfileSection.LIVE_CHAT && state.profileSection != ProfileSection.SETTINGS) {
        OtpSignInView(
            state = state,
            viewModel = viewModel,
            onOpenSettings = { viewModel.setProfileSection(ProfileSection.SETTINGS) },
            onOpenChat = { viewModel.setProfileSection(ProfileSection.LIVE_CHAT) },
            modifier = modifier
        )
        return
    }

    when (state.profileSection) {
        ProfileSection.MENU -> ProfileDashboard(state, viewModel, onRequestNotifPermission, modifier)
        ProfileSection.EDIT_PROFILE -> EditProfilePane(state, viewModel) { viewModel.setProfileSection(ProfileSection.MENU) }
        ProfileSection.ORDERS -> OrdersSection(state, viewModel) { viewModel.setProfileSection(ProfileSection.MENU) }
        ProfileSection.COINS -> CoinsWalletPane(state) { viewModel.setProfileSection(ProfileSection.MENU) }
        ProfileSection.REFER -> ReferPane(state) { viewModel.setProfileSection(ProfileSection.MENU) }
        ProfileSection.LIVE_CHAT -> SupportChatPane(state, viewModel) { viewModel.setProfileSection(ProfileSection.MENU) }
        ProfileSection.SETTINGS -> AppSettingsPane(state, viewModel, onRequestNotifPermission) { viewModel.setProfileSection(ProfileSection.MENU) }
    }
}

@Composable
private fun OtpSignInView(
    state: StoreUiState,
    viewModel: StoreViewModel,
    onOpenSettings: () -> Unit,
    onOpenChat: () -> Unit,
    modifier: Modifier = Modifier
) {
    var emailMode by remember { mutableStateOf(false) }
    var phone by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var fullName by remember { mutableStateOf("") }
    var otpCode by remember { mutableStateOf("") }
    var refCode by remember { mutableStateOf("") }
    var googleLoading by remember { mutableStateOf(false) }
    var googleError by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    Column(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        SimpleTopBar(
            title = "Account",
            subtitle = "Orders, Coins & Saved Wishlist",
            actions = {
                IconButton(onClick = onOpenSettings) {
                    Icon(Icons.Rounded.NotificationsActive, contentDescription = "Notification alerts")
                }
            }
        )
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SelaiBazarLogo(compact = true)
                        Text("Sign in to SelaiBazar", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Button(
                            onClick = {
                                googleError = null
                                googleLoading = true
                                GoogleAuthHelper.launchInteractiveGoogleSignIn(
                                    context = context,
                                    scope = scope,
                                    onAuthSuccess = { fbUser ->
                                        googleLoading = false
                                        viewModel.onGoogleSignedIn(fbUser)
                                    },
                                    onAuthError = { msg ->
                                        googleLoading = false
                                        googleError = msg
                                    },
                                    onAuthCancelled = {
                                        googleLoading = false
                                    }
                                )
                            },
                            enabled = !googleLoading && !state.authBusy,
                            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("google_sign_in_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = BrandNavy)
                        ) {
                            if (googleLoading) {
                                CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                            } else {
                                Text("Sign in with Google", fontWeight = FontWeight.Bold)
                            }
                        }
                        googleError?.let {
                            Text(it, style = MaterialTheme.typography.bodySmall, color = DangerRed)
                        }
                        Text("Or continue with OTP", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = !emailMode, onClick = { emailMode = false }, label = { Text("Phone") })
                            FilterChip(selected = emailMode, onClick = { emailMode = true }, label = { Text("Email") })
                        }
                        if (!emailMode) {
                            OutlinedTextField(
                                value = phone,
                                onValueChange = { phone = it.filter(Char::isDigit).take(10) },
                                label = { Text("Mobile Number") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("login_phone_input")
                            )
                        } else {
                            OutlinedTextField(
                                value = email,
                                onValueChange = { email = it },
                                label = { Text("Email Address") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("login_email_input")
                            )
                        }
                        OutlinedTextField(
                            value = fullName,
                            onValueChange = { fullName = it },
                            label = { Text("Your Name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = refCode,
                            onValueChange = { refCode = it.uppercase() },
                            label = { Text("Referral Code (Optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = { if (!emailMode) viewModel.sendMobileOtp(phone) else viewModel.sendEmailOtp(email) },
                            enabled = !state.authBusy,
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("send_otp_button")
                        ) {
                            if (state.authBusy) CircularProgressIndicator(Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                            else Text("Request OTP")
                        }
                        state.otpSentMessage?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = SuccessGreen) }
                        OutlinedTextField(
                            value = otpCode,
                            onValueChange = { otpCode = it.filter(Char::isDigit).take(6) },
                            label = { Text("OTP Code") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("login_otp_input")
                        )
                        Button(
                            onClick = {
                                if (!emailMode) viewModel.verifyMobileOtpAndLogin(phone, otpCode, fullName, refCode)
                                else viewModel.verifyEmailOtpAndLogin(email, otpCode, fullName, refCode)
                            },
                            enabled = !state.authBusy && otpCode.length >= 4,
                            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("verify_otp_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = BrandNavy)
                        ) { Text("Verify & Sign In") }
                    }
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = onOpenChat, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Chat")
                    }
                    OutlinedButton(onClick = onOpenSettings, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Alerts")
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileDashboard(
    state: StoreUiState,
    viewModel: StoreViewModel,
    onRequestNotifPermission: () -> Unit,
    modifier: Modifier = Modifier
) {
    val u = state.user
    LazyColumn(
        modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(shape = RoundedCornerShape(18.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.horizontalGradient(listOf(BrandNavy, BrandOrange)))
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(Modifier.size(52.dp), shape = CircleShape, color = Color.White.copy(0.2f)) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Person, contentDescription = null, tint = Color.White)
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(u.displayName, style = MaterialTheme.typography.titleLarge, color = Color.White, fontWeight = FontWeight.Bold)
                        Text(listOf(u.phone, u.email).filter { it.isNotBlank() }.joinToString(" • "), color = Color.White.copy(0.9f), style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(4.dp))
                        Surface(color = BrandGold, shape = RoundedCornerShape(999.dp)) {
                            Text("${u.tier.name} • ${u.coins} Coins", color = Color(0xFF1A1600), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
                        }
                    }
                }
            }
        }
        if (!state.notificationPermissionGranted) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                    Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = BrandOrange)
                        Text("Allow auto notifications for order OTPs", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        Button(onClick = onRequestNotifPermission) { Text("Allow") }
                    }
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(16.dp)) {
                Column {
                    MenuRow(Icons.Rounded.ShoppingBag, "My Orders", "${state.orders.size} orders") { viewModel.setProfileSection(ProfileSection.ORDERS) }
                    MenuRow(Icons.Rounded.Edit, "Profile & Address", state.savedAddress.city.ifBlank { "Update address" }) { viewModel.setProfileSection(ProfileSection.EDIT_PROFILE) }
                    MenuRow(Icons.Rounded.MonetizationOn, "Coins Wallet", "${u.coins} coins") { viewModel.setProfileSection(ProfileSection.COINS) }
                    MenuRow(Icons.Rounded.CardGiftcard, "Refer & Earn", "${AppConfig.REFERRAL_BONUS_COINS} coins bonus") { viewModel.setProfileSection(ProfileSection.REFER) }
                    MenuRow(Icons.Rounded.Chat, "Live Support", "Order & store help") { viewModel.setProfileSection(ProfileSection.LIVE_CHAT) }
                    MenuRow(Icons.Rounded.NotificationsActive, "Alerts & Theme", if (state.notificationPermissionGranted) "Active" else "Off") { viewModel.setProfileSection(ProfileSection.SETTINGS) }
                    MenuRow(Icons.Rounded.Info, "Store Policies", "Shipping & returns") { viewModel.navigate(AppRoute.StaticPolicy("about")) }
                }
            }
        }
        item {
            val ctx = LocalContext.current
            val scope = rememberCoroutineScope()
            OutlinedButton(
                onClick = {
                    GoogleAuthHelper.signOut(
                        context = ctx,
                        scope = scope,
                        onBeforeSignOut = { viewModel.cancelFirestoreListeners() },
                        onComplete = { viewModel.logout() }
                    )
                },
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("logout_button"),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = DangerRed),
                border = BorderStroke(1.dp, DangerRed.copy(0.5f))
            ) {
                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Sign Out")
            }
        }
    }
}

@Composable
private fun MenuRow(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, contentDescription = null, tint = BrandOrange)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.AutoMirrored.Rounded.ArrowForwardIos, contentDescription = null, modifier = Modifier.size(14.dp))
    }
}

@Composable
private fun EditProfilePane(state: StoreUiState, viewModel: StoreViewModel, onBack: () -> Unit) {
    var name by remember { mutableStateOf(state.user.name) }
    var phone by remember { mutableStateOf(state.user.phone) }
    var street by remember { mutableStateOf(state.savedAddress.houseStreet) }
    var city by remember { mutableStateOf(state.savedAddress.city) }
    var st by remember { mutableStateOf(state.savedAddress.state) }
    var pin by remember { mutableStateOf(state.savedAddress.pincode) }
    var email by remember { mutableStateOf(state.user.email) }
    var otp by remember { mutableStateOf("") }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        SimpleTopBar(title = "Edit Profile", onBack = onBack)
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(name, { name = it }, label = { Text("Name") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(phone, { phone = it.filter(Char::isDigit).take(10) }, label = { Text("Phone") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(street, { street = it }, label = { Text("Street") }, modifier = Modifier.fillMaxWidth())
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(city, { city = it }, label = { Text("City") }, modifier = Modifier.weight(1f))
                            OutlinedTextField(pin, { pin = it.filter(Char::isDigit).take(6) }, label = { Text("PIN") }, modifier = Modifier.weight(1f))
                        }
                        OutlinedTextField(st, { st = it }, label = { Text("State") }, modifier = Modifier.fillMaxWidth())
                        Button(
                            onClick = { viewModel.updateUserProfile(name, phone, SavedAddress(name, phone, street, state.savedAddress.areaLandmark, city, st, pin)) },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Save Changes") }
                    }
                }
            }
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Email Verification", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        OutlinedTextField(email, { email = it }, label = { Text("Email") }, modifier = Modifier.fillMaxWidth())
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { viewModel.sendProfileEmailVerifyOtp(email) }) { Text("Send OTP") }
                            OutlinedTextField(otp, { otp = it }, label = { Text("OTP") }, modifier = Modifier.weight(1f))
                        }
                        Button(onClick = { viewModel.verifyProfileEmailOtp(email, otp) }, enabled = otp.length >= 4) { Text("Verify") }
                    }
                }
            }
        }
    }
}

@Composable
private fun CoinsWalletPane(state: StoreUiState, onBack: () -> Unit) {
    val tier = state.user.tier
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        SimpleTopBar(title = "Coins Wallet", onBack = onBack)
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Card(colors = CardDefaults.cardColors(containerColor = BrandNavy), shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${tier.name} Tier", color = Color.White.copy(0.8f), style = MaterialTheme.typography.labelLarge)
                    Text("${state.user.coins} Coins", color = BrandGold, style = MaterialTheme.typography.displaySmall)
                    Text("Redeem up to ${tier.percent}% (max ${tier.maxPerOrder} coins) on orders ₹${AppConfig.MIN_COINS_ORDER_AMOUNT}+", color = Color.White, style = MaterialTheme.typography.bodySmall)
                    LinearProgressIndicator(progress = { tier.progress }, modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)), color = BrandGold)
                    if (tier.nextName != null && tier.nextTarget != null) {
                        Text("₹${(tier.nextTarget - state.user.spend60d.toInt()).coerceAtLeast(0)} away from ${tier.nextName}", color = Color.White, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Tier Benefits (60-day spend)", fontWeight = FontWeight.Bold)
                    Text("Member: 2.5% (max 10 coins)", style = MaterialTheme.typography.bodySmall)
                    Text("Silver (₹1,500+): 5% (max 15 coins)", style = MaterialTheme.typography.bodySmall)
                    Text("Gold (₹3,500+): 6% (max 25 coins)", style = MaterialTheme.typography.bodySmall)
                    Text("Diamond (₹7,000+): 7% (max 35 coins)", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
private fun ReferPane(state: StoreUiState, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val code = state.user.referralCode.ifBlank { "SELAIBAZAR" }
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        SimpleTopBar(title = "Refer & Earn", onBack = onBack)
        Card(Modifier.padding(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Rounded.CardGiftcard, contentDescription = null, tint = BrandOrange, modifier = Modifier.size(44.dp))
                Text("Invite & Earn ${AppConfig.REFERRAL_BONUS_COINS} Coins", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(10.dp)) {
                    Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(code, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = BrandOrange)
                        IconButton(onClick = { clipboard.setText(AnnotatedString(code)) }) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy code")
                        }
                    }
                }
                Button(onClick = {
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, "Join SelaiBazar using code $code: ${AppConfig.STORE_DOMAIN}")
                    }
                    ctx.startActivity(Intent.createChooser(intent, "Share Code"))
                }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Rounded.Share, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Share Referral Code")
                }
            }
        }
    }
}

@Composable
private fun SupportChatPane(state: StoreUiState, viewModel: StoreViewModel, onBack: () -> Unit) {
    var draft by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        SimpleTopBar(
            title = "Live Support",
            subtitle = state.chatSessionId,
            onBack = onBack,
            actions = { TextButton(onClick = { viewModel.startNewChatSession() }) { Text("New") } }
        )
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(state.chatMessages, key = { it.id }) { m ->
                val mine = m.sender == "user"
                Box(Modifier.fillMaxWidth(), contentAlignment = if (mine) Alignment.CenterEnd else Alignment.CenterStart) {
                    Surface(
                        color = if (mine) BrandOrange else MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(0.84f)
                    ) {
                        Text(m.text, color = if (mine) Color.White else MaterialTheme.colorScheme.onSurface, modifier = Modifier.padding(12.dp))
                    }
                }
            }
        }
        Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 4.dp) {
            Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(draft, { draft = it }, placeholder = { Text("Type message…") }, singleLine = true, modifier = Modifier.weight(1f))
                IconButton(onClick = {
                    if (draft.isNotBlank()) {
                        viewModel.sendLiveChatMessage(draft)
                        draft = ""
                    }
                }) { Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send", tint = BrandOrange) }
            }
        }
    }
}

@Composable
private fun AppSettingsPane(
    state: StoreUiState,
    viewModel: StoreViewModel,
    onRequestNotifPermission: () -> Unit,
    onBack: () -> Unit
) {
    val ctx = LocalContext.current
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        SimpleTopBar(title = "Alerts & Settings", onBack = onBack)
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = BrandOrange)
                            Column {
                                Text("Auto Notifications", fontWeight = FontWeight.Bold)
                                Text(if (state.notificationPermissionGranted) "Allowed" else "Permission needed", style = MaterialTheme.typography.labelSmall, color = if (state.notificationPermissionGranted) SuccessGreen else DangerRed)
                            }
                        }
                        Switch(checked = state.autoNotificationsEnabled, onCheckedChange = { viewModel.setAutoNotificationsEnabled(it) })
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!state.notificationPermissionGranted) {
                            Button(onClick = onRequestNotifPermission, modifier = Modifier.weight(1f)) { Text("Allow") }
                        }
                        OutlinedButton(onClick = { StoreNotificationHelper.openAppNotificationSettings(ctx) }, modifier = Modifier.weight(1f)) {
                            Text("App Settings")
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.DarkMode, contentDescription = null, tint = BrandNavy)
                            Text("Dark Theme", fontWeight = FontWeight.Bold)
                        }
                        Switch(checked = state.darkMode, onCheckedChange = { viewModel.toggleDarkMode() })
                    }
                }
            }
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                val dbId = stringResource(id = R.string.firestore_database_id)
                val fbSignedIn = Firebase.auth.currentUser != null
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.LocalShipping, contentDescription = null, tint = SuccessGreen)
                        Text("Store Sync Info", fontWeight = FontWeight.Bold)
                    }
                    Text("Google Sheets Backend: Active", style = MaterialTheme.typography.bodySmall, color = SuccessGreen)
                    Text("Firebase Project: ${AppConfig.FIREBASE_PROJECT_ID}", style = MaterialTheme.typography.labelSmall, color = SuccessGreen)
                    Text("Firestore DB: $dbId", style = MaterialTheme.typography.labelSmall)
                    Text("Google Cloud Auth: ${if (fbSignedIn) "Connected" else "Sign in from Account"}", style = MaterialTheme.typography.labelSmall)
                    Text("Package ID: com.aistudio.selaibazar.store", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}
