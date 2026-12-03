package com.example.util

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.example.data.model.Order
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class CustomerProfile(
    val phoneKey: String,
    val displayPhone: String,
    val whatsappDigits: String,
    val name: String,
    val latestAddress: String,
    val allAddresses: List<String>,
    val ordersCount: Int,
    val cancelledCount: Int,
    val totalSpent: Double,
    val lastOrderTimestamp: Long,
    val favoriteProducts: List<Pair<String, Int>>
) {
    val tierLabel: String
        get() = when {
            ordersCount >= 3 || totalSpent >= 1000.0 -> "عميل مميز VIP 👑"
            ordersCount == 2 -> "عميل متكرر ⭐"
            else -> "عميل جديد 🆕"
        }

    val isVip: Boolean
        get() = ordersCount >= 3 || totalSpent >= 1000.0
}

data class TopProductStat(
    val productName: String,
    val totalQuantity: Int,
    val orderCount: Int,
    val totalRevenue: Double
)

object CustomerAnalyticsHelper {

    fun normalizePhoneKey(rawPhone: String): String {
        val digits = rawPhone.filter { it.isDigit() }
        if (digits.isEmpty()) return ""
        return when {
            digits.startsWith("0020") && digits.length >= 14 -> "0" + digits.removePrefix("0020")
            digits.startsWith("201") && digits.length == 12 -> "0" + digits.removePrefix("20")
            digits.startsWith("1") && digits.length == 10 -> "0$digits"
            else -> digits
        }
    }

    fun toWhatsAppNumber(rawPhone: String): String {
        val digits = rawPhone.filter { it.isDigit() }
        if (digits.isEmpty()) return ""
        return when {
            digits.startsWith("00") -> digits.removePrefix("00")
            digits.startsWith("20") && digits.length >= 11 -> digits
            digits.startsWith("0") -> "2$digits"
            digits.startsWith("1") && digits.length == 10 -> "20$digits"
            else -> digits
        }
    }

    fun buildCustomerProfiles(orders: List<Order>): List<CustomerProfile> {
        if (orders.isEmpty()) return emptyList()

        val grouped = linkedMapOf<String, MutableList<Order>>()
        for (order in orders) {
            val key = normalizePhoneKey(order.customerPhone).ifBlank {
                "name_${order.customerName.trim().lowercase()}"
            }
            if (key == "name_") continue
            grouped.getOrPut(key) { mutableListOf() }.add(order)
        }

        return grouped.mapNotNull { (key, custOrders) ->
            val sortedNewest = custOrders.sortedByDescending { it.createdAtTimestamp }
            val latestOrder = sortedNewest.firstOrNull() ?: return@mapNotNull null

            val validOrders = sortedNewest.filter { it.status != "cancelled" && it.status != "archived" }
            val cancelledCount = sortedNewest.count { it.status == "cancelled" }

            val latestName = sortedNewest
                .firstOrNull { it.customerName.isNotBlank() }
                ?.customerName?.trim()
                ?: "عميل"

            val rawPhone = sortedNewest
                .firstOrNull { it.customerPhone.isNotBlank() }
                ?.customerPhone?.trim()
                ?: key

            val distinctAddresses = sortedNewest
                .map { it.customerAddress.trim() }
                .filter { it.isNotBlank() }
                .distinct()

            val productTotals = mutableMapOf<String, Int>()
            validOrders.forEach { ord ->
                ord.getItems().forEach { item ->
                    val name = item.name.trim()
                    if (name.isNotEmpty()) {
                        productTotals[name] = (productTotals[name] ?: 0) + item.quantity.coerceAtLeast(1)
                    }
                }
            }
            val favorites = productTotals.entries
                .sortedByDescending { it.value }
                .take(3)
                .map { it.key to it.value }

            CustomerProfile(
                phoneKey = key,
                displayPhone = rawPhone,
                whatsappDigits = toWhatsAppNumber(rawPhone),
                name = latestName,
                latestAddress = distinctAddresses.firstOrNull() ?: "غير مسجل",
                allAddresses = distinctAddresses,
                ordersCount = validOrders.size,
                cancelledCount = cancelledCount,
                totalSpent = validOrders.sumOf { it.grandTotal },
                lastOrderTimestamp = latestOrder.createdAtTimestamp,
                favoriteProducts = favorites
            )
        }.sortedWith(
            compareByDescending<CustomerProfile> { it.totalSpent }
                .thenByDescending { it.ordersCount }
                .thenByDescending { it.lastOrderTimestamp }
        )
    }

    fun buildTopProducts(orders: List<Order>, limit: Int = 10): List<TopProductStat> {
        val validOrders = orders.filter { it.status != "cancelled" && it.status != "archived" }
        val statsMap = linkedMapOf<String, Triple<Int, MutableSet<String>, Double>>()

        validOrders.forEach { order ->
            order.getItems().forEach { item ->
                val name = item.name.trim()
                if (name.isNotEmpty()) {
                    val qty = item.quantity.coerceAtLeast(1)
                    val revenue = item.price * qty
                    val current = statsMap[name]
                    if (current == null) {
                        statsMap[name] = Triple(qty, mutableSetOf(order.id), revenue)
                    } else {
                        current.second.add(order.id)
                        statsMap[name] = Triple(
                            current.first + qty,
                            current.second,
                            current.third + revenue
                        )
                    }
                }
            }
        }

        return statsMap.map { (name, data) ->
            TopProductStat(
                productName = name,
                totalQuantity = data.first,
                orderCount = data.second.size,
                totalRevenue = data.third
            )
        }
            .sortedWith(
                compareByDescending<TopProductStat> { it.totalQuantity }
                    .thenByDescending { it.totalRevenue }
            )
            .take(limit)
    }

    fun personalizeOfferMessage(template: String, customerName: String): String {
        val cleanName = customerName.trim().ifBlank { "عميلنا العزيز" }
        return if (template.contains("{الاسم}")) {
            template.replace("{الاسم}", cleanName)
        } else {
            "أهلاً بك يا $cleanName 🌹\n$template"
        }
    }

    fun sendOfferViaWhatsApp(context: Context, customer: CustomerProfile, messageTemplate: String) {
        val message = personalizeOfferMessage(messageTemplate, customer.name)
        val waDigits = customer.whatsappDigits
        if (waDigits.isBlank()) {
            Toast.makeText(context, "رقم الواتساب غير صالح لهذا العميل", Toast.LENGTH_SHORT).show()
            return
        }

        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("رسالة عرض هايبر الحياة", message))

        val encoded = try {
            URLEncoder.encode(message, StandardCharsets.UTF_8.toString())
        } catch (_: Exception) {
            message
        }

        val directIntent = Intent(Intent.ACTION_VIEW, Uri.parse("whatsapp://send?phone=$waDigits&text=$encoded")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(directIntent)
            return
        } catch (_: Exception) {}

        val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://api.whatsapp.com/send?phone=$waDigits&text=$encoded")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(webIntent)
        } catch (_: Exception) {
            Toast.makeText(context, "تم نسخ نص العرض للحافظة 📋", Toast.LENGTH_SHORT).show()
        }
    }

    fun copyCustomerInfo(context: Context, customer: CustomerProfile) {
        val summary = buildString {
            append("👤 الاسم: ${customer.name}\n")
            append("📞 الهاتف/واتساب: ${customer.displayPhone}\n")
            append("📍 العنوان: ${customer.latestAddress}\n")
            append("🛍️ عدد الطلبات: ${customer.ordersCount} | إجمالي المشتريات: ${String.format(Locale.US, "%.2f", customer.totalSpent)} ج.م")
        }
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("بيانات عميل هايبر الحياة", summary))
        Toast.makeText(context, "تم نسخ بيانات العميل للحافظة 📋", Toast.LENGTH_SHORT).show()
    }

    fun copyAllWhatsAppNumbers(context: Context, customers: List<CustomerProfile>) {
        val numbers = customers.map { it.displayPhone }.filter { it.isNotBlank() }.distinct()
        if (numbers.isEmpty()) {
            Toast.makeText(context, "لا توجد أرقام عملاء لنسخها حالياً", Toast.LENGTH_SHORT).show()
            return
        }
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("أرقام واتساب عملاء هايبر الحياة", numbers.joinToString("\n")))
        Toast.makeText(context, "تم نسخ ${numbers.size} رقم واتساب جاهز للإرسال 📋", Toast.LENGTH_LONG).show()
    }

    fun buildCustomersCsv(customers: List<CustomerProfile>): String {
        val df = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
        fun csvEscape(v: String): String = "\"" + v.replace("\"", "\"\"") + "\""
        val sb = StringBuilder()
        sb.append("الاسم,رقم الهاتف,رقم الواتساب,العنوان,عدد الطلبات,إجمالي المشتريات (ج.م),التصنيف,أكثر المنتجات طلباً,آخر طلب\n")
        customers.forEach { c ->
            val favs = c.favoriteProducts.joinToString(" | ") { "${it.first} (${it.second})" }
            val dateStr = if (c.lastOrderTimestamp > 0) df.format(Date(c.lastOrderTimestamp)) else ""
            sb.append(
                listOf(
                    csvEscape(c.name),
                    csvEscape(c.displayPhone),
                    csvEscape(c.whatsappDigits),
                    csvEscape(c.allAddresses.joinToString(" / ").ifBlank { c.latestAddress }),
                    c.ordersCount.toString(),
                    String.format(Locale.US, "%.2f", c.totalSpent),
                    csvEscape(c.tierLabel),
                    csvEscape(favs),
                    csvEscape(dateStr)
                ).joinToString(",")
            ).append("\n")
        }
        return sb.toString()
    }

    fun shareCustomersExport(context: Context, customers: List<CustomerProfile>) {
        if (customers.isEmpty()) {
            Toast.makeText(context, "لا توجد بيانات عملاء لتصديرها حالياً", Toast.LENGTH_SHORT).show()
            return
        }
        val df = SimpleDateFormat("yyyy/MM/dd", Locale.US)
        val reportText = buildString {
            append("📋 *قائمة عملاء متجر هايبر الحياة* (${customers.size} عميل)\n\n")
            customers.forEachIndexed { idx, c ->
                val dateStr = if (c.lastOrderTimestamp > 0) df.format(Date(c.lastOrderTimestamp)) else "-"
                append("${idx + 1}. ${c.name} (${c.tierLabel})\n")
                append("   📞 ${c.displayPhone} | 🛍️ ${c.ordersCount} طلب | 💵 ${String.format(Locale.US, "%.1f", c.totalSpent)} ج.م\n")
                append("   📍 ${c.latestAddress}\n")
                if (c.favoriteProducts.isNotEmpty()) {
                    append("   ⭐ المفضل: ${c.favoriteProducts.joinToString("، ") { "${it.first} (${it.second})" }}\n")
                }
                append("   🕒 آخر طلب: $dateStr\n\n")
            }
        }
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "بيانات عملاء هايبر الحياة")
            putExtra(Intent.EXTRA_TEXT, reportText)
        }
        val chooser = Intent.createChooser(sendIntent, "مشاركة / حفظ بيانات العملاء").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(chooser)
        } catch (_: Exception) {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText("عملاء هايبر الحياة", buildCustomersCsv(customers)))
            Toast.makeText(context, "تم نسخ جدول بيانات العملاء (CSV) للحافظة 📋", Toast.LENGTH_LONG).show()
        }
    }
}
