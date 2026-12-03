package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Order
import com.example.ui.theme.BrandDark
import com.example.ui.theme.BrandGreen
import com.example.ui.theme.BrandRed
import com.example.ui.theme.TextSecondary
import com.example.util.CustomerAnalyticsHelper
import com.example.util.CustomerProfile
import com.example.util.OrderWhatsAppHelper
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val DEFAULT_PROMO_TEMPLATE =
    "أهلاً بك يا {الاسم} 🌹\nعروض أول الشهر في هايبر الحياة بدأت 💥 خصومات قوية على البيض والسكر والزيت والأرز ومنتجات البيت 🛒\nاطلب الآن من التطبيق أو الموقع وتوصلك لباب البيت فوراً!"

private const val VIP_PROMO_TEMPLATE =
    "عميلنا المميز {الاسم} 👑\nتقديراً لثقتك الدائمة في هايبر الحياة، جهزنالك أقوى عروض التوفير اليوم وخصومات حصرية على طلباتك المفضلة 🎁🔥"

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminCustomersTab(
    orders: List<Order>
) {
    val context = LocalContext.current
    val allCustomers = remember(orders) { CustomerAnalyticsHelper.buildCustomerProfiles(orders) }
    val topProducts = remember(orders) { CustomerAnalyticsHelper.buildTopProducts(orders, limit = 5) }

    var searchQuery by remember { mutableStateOf("") }
    var selectedSort by remember { mutableStateOf("top_spent") } // top_spent, top_orders, recent, vip
    var offerMessage by remember { mutableStateOf(DEFAULT_PROMO_TEMPLATE) }

    val filteredCustomers = remember(allCustomers, searchQuery, selectedSort) {
        var list = allCustomers
        if (selectedSort == "vip") {
            list = list.filter { it.isVip }
        }
        val q = searchQuery.trim().lowercase()
        if (q.isNotEmpty()) {
            list = list.filter { c ->
                c.name.lowercase().contains(q) ||
                    c.displayPhone.contains(q) ||
                    c.phoneKey.contains(q) ||
                    c.latestAddress.lowercase().contains(q) ||
                    c.favoriteProducts.any { it.first.lowercase().contains(q) }
            }
        }
        when (selectedSort) {
            "top_orders" -> list.sortedWith(
                compareByDescending<CustomerProfile> { it.ordersCount }
                    .thenByDescending { it.totalSpent }
            )
            "recent" -> list.sortedByDescending { it.lastOrderTimestamp }
            else -> list.sortedWith(
                compareByDescending<CustomerProfile> { it.totalSpent }
                    .thenByDescending { it.ordersCount }
            )
        }
    }

    val vipCount = remember(allCustomers) { allCustomers.count { it.isVip } }
    val repeatCount = remember(allCustomers) { allCustomers.count { it.ordersCount >= 2 } }
    val topBuyer = allCustomers.firstOrNull()

    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .height(460.dp)
            .testTag("admin_customers_tab_list"),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 12.dp)
    ) {
        // CRM Summary Stats
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Card(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFEFF6FF)),
                    border = BorderStroke(1.dp, Color(0xFFBFDBFE))
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text("إجمالي العملاء 👥", fontSize = 10.sp, color = Color(0xFF1D4ED8), fontWeight = FontWeight.Bold)
                        Text(
                            "${allCustomers.size} عميل",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Black,
                            color = BrandDark
                        )
                        Text("متكرر الشراء: $repeatCount", fontSize = 9.5.sp, color = TextSecondary)
                    }
                }

                Card(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFFEF3C7)),
                    border = BorderStroke(1.dp, Color(0xFFFDE68A))
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text("عملاء VIP 👑", fontSize = 10.sp, color = Color(0xFF92400E), fontWeight = FontWeight.Bold)
                        Text(
                            "$vipCount عميل",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Black,
                            color = Color(0xFF78350F)
                        )
                        Text(
                            text = if (topBuyer != null) "الأعلى: ${topBuyer.name}" else "بانتظار الطلبات",
                            fontSize = 9.5.sp,
                            color = Color(0xFF92400E),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Top Requested Products Mini Strip
        if (topProducts.isNotEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF1F2)),
                    border = BorderStroke(1.dp, Color(0xFFFECDD3))
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "🔥 أكثر المنتجات طلباً لدى العملاء:",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Black,
                            color = Color(0xFF9F1239)
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            topProducts.forEachIndexed { idx, prod ->
                                Surface(
                                    color = Color.White,
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, Color(0xFFFDA4AF))
                                ) {
                                    Text(
                                        text = "${idx + 1}. ${prod.productName} (${prod.totalQuantity} وحدة • ${prod.orderCount} طلب)",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = BrandDark,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // WhatsApp Offer Message Composer & Bulk Export Actions
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFF0FDF4)),
                border = BorderStroke(1.dp, Color(0xFFBBF7D0))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Campaign,
                            contentDescription = null,
                            tint = Color(0xFF15803D),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "رسالة إرسال العروض والإعلانات للعملاء (واتساب)",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Black,
                            color = Color(0xFF166534)
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Surface(
                            color = Color.White,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, Color(0xFF86EFAC)),
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { offerMessage = DEFAULT_PROMO_TEMPLATE }
                        ) {
                            Text(
                                text = "قالب عروض الشهر 💥",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF166534),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                            )
                        }
                        Surface(
                            color = Color.White,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, Color(0xFF86EFAC)),
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { offerMessage = VIP_PROMO_TEMPLATE }
                        ) {
                            Text(
                                text = "قالب عملاء VIP 👑",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF92400E),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                            )
                        }
                    }

                    OutlinedTextField(
                        value = offerMessage,
                        onValueChange = { offerMessage = it },
                        label = { Text("نص العرض (استخدم {الاسم} لوضع اسم العميل تلقائياً)", fontSize = 10.sp) },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("customers_promo_message_input"),
                        shape = RoundedCornerShape(10.dp)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                CustomerAnalyticsHelper.copyAllWhatsAppNumbers(context, filteredCustomers)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .testTag("copy_all_whatsapp_btn"),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, Color(0xFF16A34A))
                        ) {
                            Icon(
                                imageVector = Icons.Default.ContentCopy,
                                contentDescription = null,
                                tint = Color(0xFF15803D),
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                "نسخ الأرقام (${filteredCustomers.size})",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF166534)
                            )
                        }

                        Button(
                            onClick = {
                                CustomerAnalyticsHelper.shareCustomersExport(context, filteredCustomers)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = BrandDark),
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .testTag("export_customers_btn"),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                "تصدير / حفظ القائمة",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }

        // Search & Sort Filters
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("ابحث بالاسم، رقم الواتساب، العنوان، أو المنتج...", fontSize = 11.sp) },
                    leadingIcon = {
                        Icon(imageVector = Icons.Default.Search, contentDescription = null, tint = BrandGreen, modifier = Modifier.size(18.dp))
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(imageVector = Icons.Default.Clear, contentDescription = "مسح", modifier = Modifier.size(16.dp))
                            }
                        }
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("customers_search_input"),
                    shape = RoundedCornerShape(12.dp)
                )

                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val sortOptions = listOf(
                        "top_spent" to "الأكثر شراءً 💰",
                        "top_orders" to "الأكثر طلبات 🔁",
                        "recent" to "الأحدث طلباً 🕒",
                        "vip" to "عملاء VIP 👑"
                    )
                    items(sortOptions) { (key, label) ->
                        val isSel = selectedSort == key
                        FilterChip(
                            selected = isSel,
                            onClick = { selectedSort = key },
                            label = {
                                Text(
                                    text = label,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = BrandRed,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }
            }
        }

        // Customers List
        if (filteredCustomers.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.People,
                            contentDescription = null,
                            tint = Color.LightGray,
                            modifier = Modifier.size(44.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = if (allCustomers.isEmpty()) {
                                "لا توجد بيانات عملاء مسجلة بعد\nتُحفظ بيانات العملاء تلقائياً فور وصول أي طلب"
                            } else {
                                "لا يوجد عملاء مطابقون للبحث الحالي"
                            },
                            fontSize = 12.sp,
                            color = TextSecondary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        } else {
            itemsIndexed(filteredCustomers, key = { _, c -> c.phoneKey }) { idx, customer ->
                CustomerCrmCard(
                    rank = idx + 1,
                    customer = customer,
                    onSendWhatsAppOffer = {
                        CustomerAnalyticsHelper.sendOfferViaWhatsApp(context, customer, offerMessage)
                    },
                    onCallCustomer = {
                        OrderWhatsAppHelper.callStore(context, customer.displayPhone)
                    },
                    onCopyCustomer = {
                        CustomerAnalyticsHelper.copyCustomerInfo(context, customer)
                    }
                )
            }
        }
    }
}

@Composable
private fun CustomerCrmCard(
    rank: Int,
    customer: CustomerProfile,
    onSendWhatsAppOffer: () -> Unit,
    onCallCustomer: () -> Unit,
    onCopyCustomer: () -> Unit
) {
    val dateFormat = remember { SimpleDateFormat("yyyy/MM/dd", Locale("ar", "EG")) }
    val lastDate = if (customer.lastOrderTimestamp > 0) dateFormat.format(Date(customer.lastOrderTimestamp)) else "-"
    val isTop3 = rank <= 3

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isTop3) Color(0xFFFFFBEB) else Color.White
        ),
        border = BorderStroke(
            1.dp,
            if (isTop3) Color(0xFFFDE68A) else Color(0xFFE5E7EB)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        color = if (isTop3) Color(0xFFD97706) else BrandDark,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "#$rank",
                            color = Color.White,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Black,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = customer.name,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Black,
                        color = BrandDark,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    color = if (customer.isVip) Color(0xFFFEF3C7) else Color(0xFFF1F5F9),
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text(
                        text = customer.tierLabel,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (customer.isVip) Color(0xFF92400E) else Color(0xFF475569),
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(imageVector = Icons.Default.Phone, contentDescription = null, tint = Color(0xFF15803D), modifier = Modifier.size(13.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "واتساب/هاتف: ${customer.displayPhone}",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF166534)
                )
            }

            Row(verticalAlignment = Alignment.Top) {
                Icon(imageVector = Icons.Default.LocationOn, contentDescription = null, tint = BrandRed, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Column {
                    Text(
                        text = "العنوان: ${customer.latestAddress}",
                        fontSize = 11.sp,
                        color = Color(0xFF334155)
                    )
                    if (customer.allAddresses.size > 1) {
                        Text(
                            text = "(+${customer.allAddresses.size - 1} عنوان إضافي مسجل)",
                            fontSize = 9.5.sp,
                            color = TextSecondary
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFFF8FAFC), RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "🛍️ ${customer.ordersCount} طلب",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = BrandDark
                )
                Text(
                    text = "💰 ${String.format(Locale.US, "%.1f", customer.totalSpent)} ج.م",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Black,
                    color = BrandRed
                )
                Text(
                    text = "🕒 $lastDate",
                    fontSize = 10.5.sp,
                    color = TextSecondary
                )
            }

            if (customer.favoriteProducts.isNotEmpty()) {
                Text(
                    text = "⭐ أكثر ما يطلبه: " + customer.favoriteProducts.joinToString("، ") { "${it.first} (×${it.second})" },
                    fontSize = 10.5.sp,
                    color = Color(0xFF475569),
                    fontWeight = FontWeight.Medium
                )
            }

            HorizontalDivider(color = Color(0xFFF1F5F9))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Button(
                    onClick = onSendWhatsAppOffer,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF25D366)),
                    shape = RoundedCornerShape(9.dp),
                    modifier = Modifier
                        .weight(1.6f)
                        .height(38.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Chat,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("إرسال عرض واتساب", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = Color.White)
                }

                Button(
                    onClick = onCallCustomer,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7)),
                    shape = RoundedCornerShape(9.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Call,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text("اتصال", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = Color.White)
                }

                OutlinedButton(
                    onClick = onCopyCustomer,
                    shape = RoundedCornerShape(9.dp),
                    modifier = Modifier.height(38.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.ContentCopy,
                        contentDescription = "نسخ البيانات",
                        tint = BrandDark,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}
