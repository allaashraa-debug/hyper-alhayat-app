package com.example.ui.screens

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.AdminRole
import com.example.data.model.AvailableCategories
import com.example.ui.MainViewModel
import com.example.ui.components.AdminAuthDialog
import com.example.ui.components.AdminPanelDialog
import com.example.ui.components.CartBottomSheet
import com.example.ui.components.CheckoutDialog
import com.example.ui.components.CustomerOrdersDialog
import com.example.ui.components.HeroBanner
import com.example.ui.components.InvoiceDialog
import com.example.ui.components.OrderRatingDialog
import com.example.ui.components.ProductCard
import com.example.ui.components.StoreFooter
import com.example.ui.components.TopAnnouncementBar
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Replay
import com.example.ui.theme.BackgroundLight
import com.example.ui.theme.BrandDark
import com.example.ui.theme.BrandGreen
import com.example.ui.theme.BrandRed
import com.example.ui.theme.BrandRedDark
import com.example.ui.theme.BrandYellowBright
import com.example.ui.theme.TextSecondary
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val products by viewModel.filteredProducts.collectAsState()
    val allRawProducts by viewModel.products.collectAsState()
    val cart by viewModel.cart.collectAsState()
    val allOrders by viewModel.allOrders.collectAsState()
    val customerOrders by viewModel.customerOrders.collectAsState()
    val newOrdersCount by viewModel.newOrdersCount.collectAsState()
    val adminRole by viewModel.adminRole.collectAsState()
    val verifiedStaffName by viewModel.verifiedStaffName.collectAsState()
    val ownerEmail by viewModel.ownerEmail.collectAsState()
    val isAuthChecking by viewModel.isAuthChecking.collectAsState()
    val staffAccounts by viewModel.staffAccounts.collectAsState()
    val selectedCategory by viewModel.selectedCategory.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val subtotal by viewModel.cartSubtotal.collectAsState()

    val showCartSheet by viewModel.showCartSheet.collectAsState()
    val showCheckoutDialog by viewModel.showCheckoutDialog.collectAsState()
    val showInvoiceDialog by viewModel.showInvoiceDialog.collectAsState()
    val activeInvoiceOrder by viewModel.activeInvoiceOrder.collectAsState()
    val showCustomerOrdersDialog by viewModel.showCustomerOrdersDialog.collectAsState()
    val showAdminPinDialog by viewModel.showAdminPinDialog.collectAsState()
    val showAdminPanel by viewModel.showAdminPanel.collectAsState()
    val adminActiveTab by viewModel.adminActiveTab.collectAsState()
    val adminOrderFilter by viewModel.adminOrderFilter.collectAsState()
    val toastMessage by viewModel.toastMessage.collectAsState()
    val isStoreOpen by viewModel.isStoreOpen.collectAsState()
    val orderRatings by viewModel.orderRatings.collectAsState()
    val ratingTargetOrder by viewModel.ratingTargetOrder.collectAsState()

    // Handle Toast
    LaunchedEffect(toastMessage) {
        toastMessage?.let {
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            viewModel.clearToast()
        }
    }

    val totalCartCount = cart.values.sumOf { it.quantity }

    var currentUser by remember { mutableStateOf(com.example.util.GoogleSignInHelper.getCurrentUser()) }
    val coroutineScope = rememberCoroutineScope()
    val credentialManager = remember { androidx.credentials.CredentialManager.create(context) }

    LaunchedEffect(Unit) {
        viewModel.onFirebaseAuthChanged(com.google.firebase.Firebase.auth.currentUser)
    }

    DisposableEffect(Unit) {
        val authListener = com.google.firebase.auth.FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
            viewModel.onFirebaseAuthChanged(auth.currentUser)
        }
        com.google.firebase.Firebase.auth.addAuthStateListener(authListener)
        onDispose {
            com.google.firebase.Firebase.auth.removeAuthStateListener(authListener)
        }
    }

    // Request Notification permission for Android 13+ (API 33+)
    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
        val permissionLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
            androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
        ) { /* handled */ }

        LaunchedEffect(Unit) {
            if (androidx.core.content.ContextCompat.checkSelfPermission(
                    context,
                    android.Manifest.permission.POST_NOTIFICATIONS
                ) != android.content.pm.PackageManager.PERMISSION_GRANTED
            ) {
                permissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = BackgroundLight,
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
            ) {
                // Announcement Bar with Cloud Auth & Owner-Only Live Orders Badge
                TopAnnouncementBar(
                    currentUser = currentUser,
                    isOwnerAdmin = adminRole == AdminRole.OWNER_ADMIN,
                    isStaffLoggedIn = adminRole == AdminRole.STAFF_CATALOG,
                    newOrdersCount = newOrdersCount,
                    onOpenMyOrders = { viewModel.openCustomerOrders() },
                    onOpenAdmin = { viewModel.openAdminPin() },
                    onSignInClicked = {
                        if (currentUser == null) {
                            com.example.util.GoogleSignInHelper.onGoogleSignInClicked(
                                context = context,
                                credentialManager = credentialManager,
                                onAuthSuccess = { user ->
                                    currentUser = user
                                    viewModel.onFirebaseAuthChanged(user)
                                    viewModel.showToast("أهلاً بك يا ${user.displayName ?: "عميلنا العزيز"} ☁️")
                                },
                                onAuthError = { err ->
                                    viewModel.showToast(err)
                                },
                                scope = coroutineScope
                            )
                        } else {
                            viewModel.showToast("مسجل بحساب: ${currentUser?.email}")
                        }
                    }
                )

                // Store Closed Alert Banner (when store is toggled closed by admin)
                if (!isStoreOpen) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("store_closed_banner"),
                        color = Color(0xFF7F1D1D) // Deep Maroon Alert
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "🌙 المتجر مغلق حالياً • مواعيد استقبال الطلبات يومياً من ٨:٠٠ ص حتى ١٢:٠٠ منتصف الليل • يمكنك تصفح المنتجات وسنستقبل طلباتكم فور الفتح",
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                lineHeight = 15.sp
                            )
                        }
                    }
                }

                // Live Admin Orders Alert Banner (Owner Admin ONLY)
                if (adminRole == AdminRole.OWNER_ADMIN && newOrdersCount > 0) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { viewModel.openAdminOrdersDirectly() }
                            .testTag("admin_live_new_orders_alert"),
                        color = Color(0xFFDC2626) // Vivid Alert Red
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 7.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.NotificationsActive,
                                    contentDescription = null,
                                    tint = BrandYellowBright,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "🚨 تنبيه للإدارة: لديك $newOrdersCount طلبات شراء جديدة واردة!",
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = "معاينة الطلبات ⬅",
                                color = BrandYellowBright,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Black
                            )
                        }
                    }
                }

                // Main Nav Header
                Surface(
                    color = Color.White,
                    shadowElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Logo and Title
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Surface(
                                    modifier = Modifier.size(48.dp),
                                    shape = RoundedCornerShape(14.dp),
                                    color = Color.White,
                                    border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                                    shadowElevation = 2.dp
                                ) {
                                    Image(
                                        painter = painterResource(id = R.drawable.store_logo),
                                        contentDescription = "شعار هايبر الحياة",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(3.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "هايبر الحياة",
                                        fontWeight = FontWeight.Black,
                                        fontSize = 17.sp,
                                        color = BrandDark
                                    )
                                    Text(
                                        text = "متعة التسوق • مدينة بدر",
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 10.sp,
                                        color = TextSecondary
                                    )
                                }
                            }

                            // Cart Button
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(BrandRed)
                                    .clickable { viewModel.openCart() }
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                                    .testTag("cart_header_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.ShoppingCart,
                                        contentDescription = "السلة",
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "السلة",
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Surface(
                                        color = Color.White,
                                        shape = CircleShape
                                    ) {
                                        Text(
                                            text = "$totalCartCount",
                                            color = BrandRed,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 11.sp,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Search Bar
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { viewModel.onSearchQueryChange(it) },
                            placeholder = {
                                Text(
                                    text = "ابحث عن أرز، زيت، سكر، جبنة، فواكه...",
                                    fontSize = 12.sp,
                                    color = TextSecondary
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Search,
                                    contentDescription = "بحث",
                                    tint = BrandRed,
                                    modifier = Modifier.size(20.dp)
                                )
                            },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { viewModel.onSearchQueryChange("") }) {
                                        Icon(
                                            imageVector = Icons.Default.Clear,
                                            contentDescription = "مسح",
                                            tint = Color.Gray,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("main_search_input"),
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = Color(0xFFF9FAFB),
                                unfocusedContainerColor = Color(0xFFF9FAFB),
                                focusedBorderColor = BrandRed,
                                unfocusedBorderColor = Color(0xFFE5E7EB)
                            )
                        )
                    }
                }
            }
        },
        bottomBar = {
            // Floating Cart Bottom Bar when cart has items
            AnimatedVisibility(
                visible = totalCartCount > 0,
                enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                exit = slideOutVertically(targetOffsetY = { it }) + fadeOut()
            ) {
                Surface(
                    color = Color.White,
                    shadowElevation = 8.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "$totalCartCount منتج في السلة",
                                fontSize = 11.sp,
                                color = TextSecondary,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "${String.format(Locale.US, "%.2f", subtotal)} ج.م",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Black,
                                color = BrandRed
                            )
                        }

                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(BrandRed)
                                .clickable { viewModel.openCart() }
                                .padding(horizontal = 20.dp, vertical = 12.dp)
                                .testTag("floating_cart_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.ShoppingCart,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "عرض السلة وإتمام الطلب",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Hero Banner with Rotating Daily Discount Offers Showcase & 1-Click Deals shortcut
            item(span = { GridItemSpan(2) }) {
                HeroBanner(
                    onOpenDeals = { viewModel.selectCategory("deals") },
                    products = allRawProducts,
                    cart = cart,
                    onAddToCart = { viewModel.addToCart(it) }
                )
            }

            // Quick Reorder Last Order Card (visible when customer has past orders)
            val latestOrder = customerOrders.firstOrNull()
            if (latestOrder != null) {
                item(span = { GridItemSpan(2) }) {
                    val latestRating = orderRatings[latestOrder.id]
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("quick_reorder_card"),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFF0FDF4)),
                        border = BorderStroke(1.dp, Color(0xFFBBF7D0))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "🔄 إعادة طلب آخر فاتورة (#${latestOrder.id})",
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Black,
                                    color = Color(0xFF166534)
                                )
                                Text(
                                    text = "${latestOrder.getItems().size} أصناف • ${String.format(Locale.US, "%.2f", latestOrder.grandTotal)} ج.م" +
                                        if (latestRating != null) " • تقييمك: ${"⭐".repeat(latestRating.stars)}" else "",
                                    fontSize = 10.5.sp,
                                    color = Color(0xFF15803D),
                                    fontWeight = FontWeight.Medium
                                )
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    color = Color(0xFFFFFBEB),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, Color(0xFFFDE68A)),
                                    modifier = Modifier
                                        .clickable { viewModel.openOrderRating(latestOrder) }
                                        .testTag("quick_rate_latest_order_button")
                                ) {
                                    Text(
                                        text = if (latestRating != null) "${latestRating.stars}⭐" else "قيّم ⭐",
                                        color = Color(0xFF92400E),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp)
                                    )
                                }
                                Surface(
                                    color = BrandGreen,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .clickable { viewModel.reorderOrder(latestOrder) }
                                        .testTag("quick_reorder_button")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Replay,
                                            contentDescription = "إعادة الطلب",
                                            tint = Color.White,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "اطلبها تاني",
                                            color = Color.White,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Black
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Categories Row Title
            item(span = { GridItemSpan(2) }) {
                Text(
                    text = "أقسام السوبرماركت",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Black,
                    color = BrandDark,
                    modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
                )
            }

            // Categories horizontal scrolling row
            item(span = { GridItemSpan(2) }) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(AvailableCategories, key = { it.id }) { cat ->
                        val isSelected = selectedCategory == cat.id
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (isSelected) BrandRed else Color.White)
                                .clickable { viewModel.selectCategory(cat.id) }
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                                .testTag("cat_chip_${cat.id}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(text = cat.iconEmoji, fontSize = 13.sp)
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = cat.title,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelected) Color.White else BrandDark
                                )
                            }
                        }
                    }
                }
            }

            // Dedicated First-of-Month Offers Banner ("عروض أول الشهر")
            item(span = { GridItemSpan(2) }) {
                val isDealsTab = selectedCategory == "deals"
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color.Transparent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(
                            androidx.compose.ui.graphics.Brush.horizontalGradient(
                                colors = listOf(
                                    Color(0xFF991B1B),
                                    BrandRed,
                                    Color(0xFFEA580C)
                                )
                            )
                        )
                        .clickable {
                            viewModel.selectCategory(if (isDealsTab) "all" else "deals")
                        }
                        .testTag("first_of_month_offers_banner")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = "عروض اليوم وأول الشهر 💥",
                                color = Color(0xFFFEF08A),
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Black
                            )
                            Text(
                                text = "عروض اليوم الطازجة + عروض أول الشهر السارية حتى نفاذ الكمية ⏳",
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                lineHeight = 15.sp
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            color = Color.White,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                text = if (isDealsTab) "كل المنتجات 🛒" else "عرض الكل 🔥",
                                color = BrandRed,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Black,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            // Section Header & Product Count
            item(span = { GridItemSpan(2) }) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp, bottom = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val activeCatTitle = AvailableCategories.find { it.id == selectedCategory }?.title ?: "المنتجات"
                    Text(
                        text = if (selectedCategory == "deals") "🔥 عروض اليوم وأول الشهر 💥" else "$activeCatTitle المتاحة",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Black,
                        color = BrandDark
                    )

                    Surface(
                        color = Color.White,
                        shape = RoundedCornerShape(12.dp),
                        shadowElevation = 1.dp
                    ) {
                        Text(
                            text = "عرض ${products.size} منتج",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextSecondary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // Empty state if search or category yields 0 products
            if (products.isEmpty()) {
                item(span = { GridItemSpan(2) }) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 40.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = null,
                                tint = Color.LightGray,
                                modifier = Modifier.size(54.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "لا توجد منتجات مطابقة للبحث حالياً",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = BrandDark
                            )
                            Text(
                                text = "جرب البحث بكلمات أخرى أو اختر قسماً مختلفاً",
                                fontSize = 11.sp,
                                color = TextSecondary
                            )
                        }
                    }
                }
            } else {
                // Product Grid items
                items(products, key = { it.id }) { product ->
                    val currentQty = cart[product.id]?.quantity ?: 0
                    ProductCard(
                        product = product,
                        currentCartQuantity = currentQty,
                        onAddToCart = { viewModel.addToCart(product) },
                        onIncreaseQty = { viewModel.updateCartQuantity(product.id, 1) },
                        onDecreaseQty = { viewModel.updateCartQuantity(product.id, -1) }
                    )
                }
            }

            // Footer with full details, address, branches, location, and social links
            item(span = { GridItemSpan(2) }) {
                StoreFooter()
            }
        }
    }

    // Cart Bottom Sheet
    if (showCartSheet) {
        CartBottomSheet(
            cartItems = cart.values.toList(),
            subtotal = subtotal,
            onDismiss = { viewModel.closeCart() },
            onIncreaseQty = { viewModel.updateCartQuantity(it, 1) },
            onDecreaseQty = { viewModel.updateCartQuantity(it, -1) },
            onRemoveItem = { viewModel.removeFromCart(it) },
            onCheckout = { viewModel.openCheckout() }
        )
    }

    // Checkout Dialog
    if (showCheckoutDialog) {
        CheckoutDialog(
            subtotal = subtotal,
            onDismiss = { viewModel.closeCheckout() },
            onSubmitOrder = { name, phone, addr, pay ->
                viewModel.submitOrder(name, phone, addr, pay)
            }
        )
    }

    // Invoice Success Dialog
    if (showInvoiceDialog && activeInvoiceOrder != null) {
        val invoiceOrder = activeInvoiceOrder!!
        InvoiceDialog(
            order = invoiceOrder,
            existingRating = orderRatings[invoiceOrder.id],
            onRateOrder = { viewModel.openOrderRating(invoiceOrder) },
            onDismiss = { viewModel.closeInvoice() }
        )
    }

    // Customer Past Orders Dialog (strictly customer-scoped orders only)
    if (showCustomerOrdersDialog) {
        CustomerOrdersDialog(
            orders = customerOrders,
            orderRatings = orderRatings,
            onDismiss = { viewModel.closeCustomerOrders() },
            onViewOrderInvoice = { order ->
                viewModel.closeCustomerOrders()
                viewModel.showInvoiceForOrder(order)
            },
            onReorderOrder = { order ->
                viewModel.reorderOrder(order)
            },
            onRateOrder = { order ->
                viewModel.openOrderRating(order)
            }
        )
    }

    // Order Rating Modal
    if (ratingTargetOrder != null) {
        val target = ratingTargetOrder!!
        OrderRatingDialog(
            order = target,
            existingRating = orderRatings[target.id],
            onDismiss = { viewModel.closeOrderRating() },
            onSubmitRating = { stars, comment ->
                viewModel.submitOrderRating(
                    orderId = target.id,
                    stars = stars,
                    comment = comment,
                    customerName = target.customerName
                )
            }
        )
    }

    // Admin / Staff Google Auth Dialog
    if (showAdminPinDialog) {
        AdminAuthDialog(
            currentUser = currentUser,
            isAuthChecking = isAuthChecking,
            onGoogleSignInClick = {
                com.example.util.GoogleSignInHelper.onGoogleSignInClicked(
                    context = context,
                    credentialManager = credentialManager,
                    onAuthSuccess = { user ->
                        currentUser = user
                        viewModel.onFirebaseAuthChanged(user)
                        viewModel.showToast("تم اختيار حساب: ${user.email ?: user.displayName ?: "Google"}")
                    },
                    onAuthError = { err ->
                        viewModel.showToast(err)
                    },
                    scope = coroutineScope
                )
            },
            onVerifyOwner = { viewModel.verifyOwnerAdminAccess(currentUser) },
            onVerifyStaff = { staffPassword -> viewModel.verifyStaffAccess(currentUser, staffPassword) },
            onDismiss = { viewModel.closeAdminPin() }
        )
    }

    // Admin / Staff Panel Dialog
    if (showAdminPanel) {
        AdminPanelDialog(
            adminRole = adminRole,
            staffName = verifiedStaffName,
            ownerEmail = ownerEmail.ifBlank { "حساب المدير المعتمد 🔒" },
            products = allRawProducts,
            orders = allOrders,
            orderRatings = orderRatings,
            staffAccounts = staffAccounts,
            activeTab = adminActiveTab,
            onTabSelected = { viewModel.setAdminTab(it) },
            orderFilter = adminOrderFilter,
            onFilterSelected = { viewModel.setAdminOrderFilter(it) },
            onDismiss = { viewModel.closeAdminPanel() },
            onLogoutAdmin = { viewModel.logoutAdminSession() },
            onUpdateProduct = { id, p, w -> viewModel.adminUpdateProduct(id, p, w) },
            onAddProduct = { n, c, p, w, img -> viewModel.adminAddProduct(n, c, p, w, img) },
            onDeleteProduct = { viewModel.adminDeleteProduct(it) },
            onUpdateOrderStatus = { id, st -> viewModel.adminUpdateOrderStatus(id, st) },
            onAddOrUpdateStaff = { name, email, pass -> viewModel.addOrUpdateStaff(name, email, pass) },
            onToggleStaffActive = { staff, active -> viewModel.toggleStaffActive(staff, active) },
            onResetStaffPassword = { staff, pass -> viewModel.resetStaffPassword(staff, pass) },
            onDeleteStaff = { staff -> viewModel.deleteStaff(staff) },
            isStoreOpen = isStoreOpen,
            onToggleStoreOpen = { viewModel.toggleStoreOpen(it) }
        )
    }
}
