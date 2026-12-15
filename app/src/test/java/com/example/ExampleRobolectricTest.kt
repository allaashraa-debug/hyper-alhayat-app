package com.example

import com.example.data.local.DefaultProducts
import com.example.data.model.Order
import com.example.data.model.OrderItem
import com.example.util.CustomerAnalyticsHelper
import com.example.util.OrderWhatsAppHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleMarketUnitTest {

    @Test
    fun defaultProductsListContainsSupermarketItems() {
        val defaultList = DefaultProducts.getList()
        assertTrue(defaultList.isNotEmpty())
        assertEquals(31, defaultList.size)
        val novOffers = defaultList.filter { it.id.startsWith("nov_") }
        assertEquals(15, novOffers.size)
        assertTrue(novOffers.all { it.isFlashDeal && it.imageUrl.startsWith("./offers/") })
        assertTrue(novOffers.all { com.example.util.ProductImageResolver.resolve(it.imageUrl) is Int })
        assertTrue(defaultList.any { it.name.contains("أرز") })
    }

    @Test
    fun orderItemsJsonSerializationAndDeserialization() {
        val items = listOf(
            OrderItem("p1", "أرز الضحى فاخر", 34.0, 2, "1 كجم"),
            OrderItem("p2", "سكر أبيض ناعم", 35.0, 1, "1 كجم")
        )
        val json = Order.itemsToJson(items)
        val order = Order(
            id = "ORD-123456",
            customerName = "أحمد محمد",
            customerPhone = "01012345678",
            customerAddress = "القاهرة، مصر",
            paymentMethod = "cash",
            status = "new",
            itemsJson = json,
            subtotal = 103.0,
            deliveryFee = 20.0,
            grandTotal = 123.0
        )

        val retrievedItems = order.getItems()
        assertEquals(2, retrievedItems.size)
        assertEquals("أرز الضحى فاخر", retrievedItems[0].name)
        assertEquals(2, retrievedItems[0].quantity)

        val waMessage = OrderWhatsAppHelper.formatOrderMessage(order)
        assertTrue(waMessage.contains("ORD-123456"))
        assertTrue(waMessage.contains("أحمد محمد"))
        assertTrue(waMessage.contains("123.00 ج.م"))
        assertTrue(waMessage.contains("تأكيد الطلب"))
        assertTrue(waMessage.contains("https://wa.me/201012345678?text="))

        val confirmMsg = OrderWhatsAppHelper.buildCustomerConfirmMessage(order)
        assertTrue(confirmMsg.contains("أحمد محمد"))
        assertTrue(confirmMsg.contains("ORD-123456"))
        assertTrue(confirmMsg.contains("جاري الآن تجهيز طلبك"))
    }

    @Test
    fun customerAnalyticsAggregatesTopBuyersAndTopProducts() {
        assertEquals("01012345678", CustomerAnalyticsHelper.normalizePhoneKey("+201012345678"))
        assertEquals("01012345678", CustomerAnalyticsHelper.normalizePhoneKey("00201012345678"))
        assertEquals("201012345678", CustomerAnalyticsHelper.toWhatsAppNumber("01012345678"))

        val orders = listOf(
            Order(
                id = "ORD-1",
                customerName = "منى حسن",
                customerPhone = "01012345678",
                customerAddress = "المعادي شارع 9",
                status = "completed",
                itemsJson = Order.itemsToJson(
                    listOf(
                        OrderItem("o1", "طبق بيض أبيض", 120.0, 2, "30 بيضة"),
                        OrderItem("o2", "زيت حلوة لتر", 100.0, 1, "1 لتر")
                    )
                ),
                grandTotal = 340.0,
                createdAtTimestamp = 1000L
            ),
            Order(
                id = "ORD-2",
                customerName = "منى حسن",
                customerPhone = "+201012345678",
                customerAddress = "مدينة نصر عباس العقاد",
                status = "new",
                itemsJson = Order.itemsToJson(
                    listOf(OrderItem("o1", "طبق بيض أبيض", 120.0, 3, "30 بيضة"))
                ),
                grandTotal = 750.0,
                createdAtTimestamp = 2000L
            ),
            Order(
                id = "ORD-3",
                customerName = "كريم علي",
                customerPhone = "01122334455",
                customerAddress = "الدقي",
                status = "cancelled",
                itemsJson = Order.itemsToJson(
                    listOf(OrderItem("o2", "زيت حلوة لتر", 100.0, 5, "1 لتر"))
                ),
                grandTotal = 500.0,
                createdAtTimestamp = 3000L
            ),
            Order(
                id = "ORD-4",
                customerName = "كريم علي",
                customerPhone = "01122334455",
                customerAddress = "الدقي",
                status = "completed",
                itemsJson = Order.itemsToJson(
                    listOf(OrderItem("o2", "زيت حلوة لتر", 100.0, 2, "1 لتر"))
                ),
                grandTotal = 200.0,
                createdAtTimestamp = 4000L
            )
        )

        val profiles = CustomerAnalyticsHelper.buildCustomerProfiles(orders)
        assertEquals(2, profiles.size)
        // Top buyer should be منى حسن (1090 ج.م, 2 valid orders, 2 distinct addresses)
        val topBuyer = profiles[0]
        assertEquals("01012345678", topBuyer.phoneKey)
        assertEquals(2, topBuyer.ordersCount)
        assertEquals(1090.0, topBuyer.totalSpent, 0.01)
        assertEquals("مدينة نصر عباس العقاد", topBuyer.latestAddress)
        assertEquals(2, topBuyer.allAddresses.size)
        assertTrue(topBuyer.isVip)

        // Cancelled order ORD-3 excluded from product stats
        val topProducts = CustomerAnalyticsHelper.buildTopProducts(orders, limit = 5)
        assertEquals(2, topProducts.size)
        assertEquals("طبق بيض أبيض", topProducts[0].productName)
        assertEquals(5, topProducts[0].totalQuantity)
        assertEquals(2, topProducts[0].orderCount)

        val personalized = CustomerAnalyticsHelper.personalizeOfferMessage("خصم لك يا {الاسم}!", "منى")
        assertEquals("خصم لك يا منى!", personalized)

        val csv = CustomerAnalyticsHelper.buildCustomersCsv(profiles)
        assertTrue(csv.contains("منى حسن"))
        assertTrue(csv.contains("01012345678"))
    }

    @Test
    fun orderRatingSummaryAndCategoryDealsWorkProperly() {
        val ratings = listOf(
            com.example.data.model.OrderRating(orderId = "ORD-1", stars = 5, comment = "ممتاز"),
            com.example.data.model.OrderRating(orderId = "ORD-2", stars = 4, comment = "جيد جدا"),
            com.example.data.model.OrderRating(orderId = "ORD-3", stars = 3, comment = "مقبول")
        )
        val summary = com.example.data.model.OrderRatingsSummary.fromRatings(ratings)
        assertEquals(3, summary.totalCount)
        assertEquals(4.0, summary.averageStars, 0.01)

        val dealsCat = com.example.data.model.AvailableCategories.find { it.id == "deals" }
        assertTrue(dealsCat != null && dealsCat.title.contains("عروض اليوم"))
    }
}
