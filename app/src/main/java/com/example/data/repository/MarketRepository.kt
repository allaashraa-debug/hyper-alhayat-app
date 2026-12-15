package com.example.data.repository

import android.content.Context
import android.util.Log
import com.example.R
import com.example.data.local.DefaultProducts
import com.example.data.local.OrderDao
import com.example.data.local.ProductDao
import com.example.data.model.Order
import com.example.data.model.OrderRating
import com.example.data.model.Product
import com.example.data.model.StaffAccount
import com.example.data.model.StaffPasswordHasher
import com.example.util.OrderNotificationHelper
import org.json.JSONObject
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentChange
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

class MarketRepository(
    private val context: Context,
    private val productDao: ProductDao,
    private val orderDao: OrderDao,
    private val scope: CoroutineScope
) {
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(
        context.getString(R.string.firestore_database_id)
    )

    val allProducts: Flow<List<Product>> = productDao.getAllProducts()
    val allOrders: Flow<List<Order>> = orderDao.getAllOrders()

    private val _staffAccounts = MutableStateFlow<List<StaffAccount>>(emptyList())
    val staffAccounts: StateFlow<List<StaffAccount>> = _staffAccounts.asStateFlow()

    private val _cloudStoreOpen = MutableStateFlow<Boolean?>(null)
    val cloudStoreOpen: StateFlow<Boolean?> = _cloudStoreOpen.asStateFlow()

    private val _orderRatings = MutableStateFlow<Map<String, OrderRating>>(emptyMap())
    val orderRatings: StateFlow<Map<String, OrderRating>> = _orderRatings.asStateFlow()

    private val ratingsPrefs by lazy {
        context.getSharedPreferences("hyper_order_ratings_prefs", Context.MODE_PRIVATE)
    }

    private var isFirstOrdersSnapshot = true
    private val notifiedOrderIds = mutableSetOf<String>()
    private val pendingOrderStatusUpdates = ConcurrentHashMap.newKeySet<String>()
    private var storeOrdersListener: ListenerRegistration? = null
    private var staffAccountsListener: ListenerRegistration? = null
    private var orderRatingsListener: ListenerRegistration? = null
    @Volatile
    private var deletedProductIds: Set<String> = emptySet()

    init {
        OrderNotificationHelper.initAndSubscribe(context)
        loadCachedOrderRatings()
        syncOrderRatingsFromFirestore()
        syncDeletedProductsFromFirestore()
        syncStoreStatusFromFirestore()
        syncProductsFromFirestore()
        scope.launch(Dispatchers.IO) {
            seedMissingDefaultsLocally()
        }
    }

    private fun docToProduct(doc: DocumentSnapshot): Product? {
        return try {
            val data = doc.data ?: return null
            val name = (data["name"] as? String)?.trim().orEmpty()
            if (name.isEmpty()) return null
            val isFlash = (data["isFlashDeal"] as? Boolean)
                ?: (data["flashDeal"] as? Boolean)
                ?: false
            val isAvail = (data["isAvailable"] as? Boolean)
                ?: (data["available"] as? Boolean)
                ?: true
            val stockVal = (data["stock"] as? Number)?.toInt()?.coerceAtLeast(0)
                ?: if (isAvail) 25 else 0
            Product(
                id = doc.id,
                name = name,
                category = (data["category"] as? String) ?: "grocery",
                price = (data["price"] as? Number)?.toDouble() ?: 0.0,
                originalPrice = (data["originalPrice"] as? Number)?.toDouble() ?: 0.0,
                isFlashDeal = isFlash,
                dealBadge = (data["dealBadge"] as? String) ?: "",
                weight = (data["weight"] as? String) ?: "",
                stock = stockVal,
                imageUrl = (data["imageUrl"] as? String) ?: "",
                isAvailable = isAvail && stockVal > 0
            )
        } catch (e: Exception) {
            Log.w("Firestore", "Failed to parse product ${doc.id}: ${e.message}")
            null
        }
    }

    private fun docToOrder(doc: DocumentSnapshot): Order? {
        return try {
            val data = doc.data ?: return null
            Order(
                id = doc.id,
                userId = (data["userId"] as? String) ?: "guest",
                customerName = (data["customerName"] as? String) ?: "",
                customerPhone = (data["customerPhone"] as? String) ?: "",
                customerAddress = (data["customerAddress"] as? String) ?: "",
                paymentMethod = (data["paymentMethod"] as? String) ?: "cash",
                status = (data["status"] as? String) ?: "new",
                itemsJson = (data["itemsJson"] as? String) ?: "",
                subtotal = (data["subtotal"] as? Number)?.toDouble() ?: 0.0,
                deliveryFee = (data["deliveryFee"] as? Number)?.toDouble() ?: 0.0,
                grandTotal = (data["grandTotal"] as? Number)?.toDouble() ?: 0.0,
                stockDeducted = (data["stockDeducted"] as? Boolean) ?: false,
                stockRestored = (data["stockRestored"] as? Boolean) ?: false,
                createdAtTimestamp = (data["createdAtTimestamp"] as? Number)?.toLong() ?: System.currentTimeMillis()
            )
        } catch (e: Exception) {
            Log.w("Firestore", "Failed to parse order ${doc.id}: ${e.message}")
            null
        }
    }

    private fun syncDeletedProductsFromFirestore() {
        try {
            db.collection("store_settings").document("deleted_products")
                .addSnapshotListener { doc, error ->
                    if (error != null) return@addSnapshotListener
                    try {
                        val ids = (doc?.get("ids") as? List<*>)?.mapNotNull { it as? String }?.toSet() ?: emptySet()
                        deletedProductIds = ids
                        if (ids.isNotEmpty()) {
                            scope.launch(Dispatchers.IO) {
                                ids.forEach { delId -> productDao.deleteProductById(delId) }
                            }
                        }
                    } catch (e: Exception) {
                        Log.w("Firestore", "Failed to process deleted_products: ${e.message}")
                    }
                }
        } catch (e: Exception) {
            Log.w("Firestore", "Failed to initialize deleted_products listener: ${e.message}")
        }
    }

    private fun syncProductsFromFirestore() {
        try {
            db.collection("products").addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.w("Firestore", "Products sync listen failed: ${error.message}")
                    return@addSnapshotListener
                }
                try {
                    if (snapshot != null && !snapshot.isEmpty) {
                        val deleted = deletedProductIds
                        val cloudProducts = snapshot.documents
                            .mapNotNull { docToProduct(it) }
                            .filter { it.id !in deleted }
                        if (cloudProducts.isNotEmpty()) {
                            scope.launch(Dispatchers.IO) {
                                productDao.insertProducts(cloudProducts)
                            }
                        }
                    }
                } catch (e: Exception) {
                    Log.w("Firestore", "Error processing products snapshot: ${e.message}")
                }
            }
        } catch (e: Exception) {
            Log.w("Firestore", "Failed to initialize product listener: ${e.message}")
        }
    }

    suspend fun checkIsOwnerAdminOnServer(): Boolean = withContext(Dispatchers.IO) {
        try {
            db.collection("admins").limit(1).get(Source.SERVER).await()
            true
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
    }

    fun updateCloudAdminAccess(isOwnerAdmin: Boolean) {
        if (isOwnerAdmin) {
            if (storeOrdersListener == null) {
                syncStoreOrdersFromFirestore()
            }
            if (staffAccountsListener == null) {
                syncStaffAccountsFromFirestore()
            }
        } else {
            storeOrdersListener?.remove()
            storeOrdersListener = null
            staffAccountsListener?.remove()
            staffAccountsListener = null
            isFirstOrdersSnapshot = true
            _staffAccounts.value = emptyList()
        }
    }

    private fun syncStoreStatusFromFirestore() {
        try {
            db.collection("store_settings").document("status")
                .addSnapshotListener { doc, error ->
                    if (error != null) return@addSnapshotListener
                    val open = doc?.getBoolean("isOpen")
                    if (open != null) {
                        _cloudStoreOpen.value = open
                    }
                }
        } catch (e: Exception) {
            Log.w("Firestore", "Failed to initialize store status listener: ${e.message}")
        }
    }

    suspend fun setStoreOpenStatus(open: Boolean): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            db.collection("store_settings").document("status")
                .set(mapOf("isOpen" to open, "updatedAt" to System.currentTimeMillis()))
                .await()
            _cloudStoreOpen.value = open
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("Firestore", "Failed to update store status: ${e.message}")
            Result.failure(e)
        }
    }

    private fun syncStaffAccountsFromFirestore() {
        try {
            staffAccountsListener?.remove()
            staffAccountsListener = db.collection("staff_accounts")
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        Log.w("Firestore", "Staff accounts listen failed: ${error.message}")
                        return@addSnapshotListener
                    }
                    try {
                        val list = snapshot?.documents?.mapNotNull { doc ->
                            val data = doc.data ?: return@mapNotNull null
                            StaffAccount(
                                email = (data["email"] as? String) ?: doc.id,
                                name = (data["name"] as? String) ?: "",
                                role = (data["role"] as? String) ?: "catalog_editor",
                                isActive = (data["isActive"] as? Boolean) ?: true,
                                passwordSalt = (data["passwordSalt"] as? String) ?: "",
                                passwordHash = (data["passwordHash"] as? String) ?: "",
                                staffUid = (data["staffUid"] as? String) ?: "",
                                createdBy = (data["createdBy"] as? String) ?: "",
                                createdAt = (data["createdAt"] as? Number)?.toLong() ?: 0L,
                                updatedAt = (data["updatedAt"] as? Number)?.toLong() ?: 0L
                            )
                        }?.sortedByDescending { it.createdAt } ?: emptyList()
                        _staffAccounts.value = list
                    } catch (e: Exception) {
                        Log.w("Firestore", "Error parsing staff_accounts: ${e.message}")
                    }
                }
        } catch (e: Exception) {
            Log.w("Firestore", "Failed to initialize staff_accounts listener: ${e.message}")
        }
    }

    suspend fun verifyStaffCredentials(email: String, password: String): Result<StaffAccount> = withContext(Dispatchers.IO) {
        val cleanEmail = email.trim().lowercase()
        if (cleanEmail.isBlank() || password.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("يرجى إدخال البريد الإلكتروني وكلمة السر"))
        }
        try {
            val snap = db.collection("staff_accounts").document(cleanEmail).get().await()
            if (!snap.exists()) {
                return@withContext Result.failure(IllegalStateException("هذا الحساب غير مسجل كموظف من قِبل الإدارة"))
            }
            val data = snap.data ?: emptyMap()
            val account = StaffAccount(
                email = (data["email"] as? String) ?: snap.id,
                name = (data["name"] as? String) ?: "",
                role = (data["role"] as? String) ?: "catalog_editor",
                isActive = (data["isActive"] as? Boolean) ?: false,
                passwordSalt = (data["passwordSalt"] as? String) ?: "",
                passwordHash = (data["passwordHash"] as? String) ?: "",
                staffUid = (data["staffUid"] as? String) ?: "",
                createdBy = (data["createdBy"] as? String) ?: "",
                createdAt = (data["createdAt"] as? Number)?.toLong() ?: 0L,
                updatedAt = (data["updatedAt"] as? Number)?.toLong() ?: 0L
            )
            if (!account.isActive) {
                return@withContext Result.failure(IllegalStateException("تم إيقاف هذا الحساب من قِبل الإدارة 🔒"))
            }
            if (!StaffPasswordHasher.verifyPassword(password, account.passwordSalt, account.passwordHash)) {
                return@withContext Result.failure(IllegalArgumentException("كلمة سر الموظف غير صحيحة ❌"))
            }
            Result.success(account)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("Firestore", "Staff verification failed: ${e.message}")
            Result.failure(e)
        }
    }

    suspend fun saveStaffAccount(
        name: String,
        email: String,
        password: String,
        ownerEmail: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val cleanEmail = email.trim().lowercase()
        val cleanName = name.trim()
        if (cleanName.isBlank() || !cleanEmail.contains("@") || password.length < 4) {
            return@withContext Result.failure(IllegalArgumentException("بيانات الموظف غير مكتملة (الاسم، إيميل صحيح، كلمة سر 4 أحرف+)"))
        }
        try {
            val existingDoc = db.collection("staff_accounts").document(cleanEmail).get().await()
            val existingUid = (existingDoc.getString("staffUid")) ?: ""
            val existingCreatedAt = existingDoc.getLong("createdAt") ?: System.currentTimeMillis()

            val salt = StaffPasswordHasher.generateSalt()
            val hash = StaffPasswordHasher.hashPassword(salt, password)
            val now = System.currentTimeMillis()
            val payload = hashMapOf<String, Any>(
                "email" to cleanEmail,
                "name" to cleanName,
                "role" to "catalog_editor",
                "isActive" to true,
                "passwordSalt" to salt,
                "passwordHash" to hash,
                "createdBy" to ownerEmail.lowercase(),
                "createdAt" to existingCreatedAt,
                "updatedAt" to now
            )
            if (existingUid.isNotBlank()) {
                payload["staffUid"] = existingUid
            }
            db.collection("staff_accounts").document(cleanEmail).set(payload).await()
            if (existingUid.isNotBlank()) {
                db.collection("staff_by_uid").document(existingUid).set(
                    mapOf(
                        "email" to cleanEmail,
                        "role" to "catalog_editor",
                        "isActive" to true,
                        "updatedAt" to now
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("Firestore", "Failed to save staff account: ${e.message}")
            Result.failure(e)
        }
    }

    suspend fun toggleStaffActive(staff: StaffAccount, active: Boolean): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val now = System.currentTimeMillis()
            db.collection("staff_accounts").document(staff.email.lowercase())
                .update(mapOf("isActive" to active, "updatedAt" to now))
                .await()
            if (staff.staffUid.isNotBlank()) {
                db.collection("staff_by_uid").document(staff.staffUid)
                    .update(mapOf("isActive" to active, "updatedAt" to now))
                    .await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("Firestore", "Failed to toggle staff active: ${e.message}")
            Result.failure(e)
        }
    }

    suspend fun updateStaffPassword(staff: StaffAccount, newPassword: String): Result<Unit> = withContext(Dispatchers.IO) {
        if (newPassword.length < 4) {
            return@withContext Result.failure(IllegalArgumentException("كلمة السر يجب أن تكون 4 أحرف على الأقل"))
        }
        try {
            val salt = StaffPasswordHasher.generateSalt()
            val hash = StaffPasswordHasher.hashPassword(salt, newPassword)
            db.collection("staff_accounts").document(staff.email.lowercase())
                .update(
                    mapOf(
                        "passwordSalt" to salt,
                        "passwordHash" to hash,
                        "updatedAt" to System.currentTimeMillis()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("Firestore", "Failed to update staff password: ${e.message}")
            Result.failure(e)
        }
    }

    suspend fun deleteStaffAccount(staff: StaffAccount): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            db.collection("staff_accounts").document(staff.email.lowercase()).delete().await()
            if (staff.staffUid.isNotBlank()) {
                db.collection("staff_by_uid").document(staff.staffUid).delete().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("Firestore", "Failed to delete staff account: ${e.message}")
            Result.failure(e)
        }
    }

    private fun syncStoreOrdersFromFirestore() {
        try {
            storeOrdersListener?.remove()
            storeOrdersListener = db.collection("store_orders").addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.w("Firestore", "Store orders sync listen failed: ${error.message}")
                    return@addSnapshotListener
                }
                try {
                    if (snapshot != null) {
                        val isFirst = isFirstOrdersSnapshot
                        isFirstOrdersSnapshot = false

                        val cloudOrders = snapshot.documents.mapNotNull { docToOrder(it) }

                        if (isFirst) {
                            cloudOrders.forEach { notifiedOrderIds.add(it.id) }
                        } else {
                            // Check for new incoming orders
                            for (dc in snapshot.documentChanges) {
                                if (dc.type == DocumentChange.Type.ADDED) {
                                    val order = docToOrder(dc.document) ?: continue
                                    if (order.id !in notifiedOrderIds && order.status == "new") {
                                        notifiedOrderIds.add(order.id)
                                        OrderNotificationHelper.showNewOrderNotification(
                                            context = context,
                                            orderId = order.id,
                                            customerName = order.customerName,
                                            total = order.grandTotal
                                        )
                                    }
                                }
                            }
                        }

                        if (cloudOrders.isNotEmpty()) {
                            scope.launch(Dispatchers.IO) {
                                for (order in cloudOrders) {
                                    orderDao.insertOrder(order)
                                }
                            }
                        }
                    }
                } catch (e: Exception) {
                    Log.w("Firestore", "Error processing store_orders snapshot: ${e.message}")
                }
            }
        } catch (e: Exception) {
            Log.w("Firestore", "Failed to initialize store_orders listener: ${e.message}")
        }
    }

    private suspend fun seedMissingDefaultsLocally() {
        try {
            val existingIds = productDao.getAllProductIds().toSet()
            val deleted = deletedProductIds
            val missing = DefaultProducts.getList().filter { it.id !in existingIds && it.id !in deleted }
            if (missing.isNotEmpty()) {
                productDao.insertProducts(missing)
            }
        } catch (e: Exception) {
            Log.w("Room", "Failed to seed missing default products locally: ${e.message}")
        }
    }

    suspend fun ensureDefaultProducts() = withContext(Dispatchers.IO) {
        seedMissingDefaultsLocally()
        try {
            val defaults = DefaultProducts.getList().filter { it.id !in deletedProductIds }
            val snapshot = db.collection("products").get().await()
            val existingCloudIds = snapshot.documents.map { it.id }.toSet()
            val missingCloud = defaults.filter { it.id !in existingCloudIds }
            if (missingCloud.isNotEmpty()) {
                val batch = db.batch()
                missingCloud.forEach { prod ->
                    val docRef = db.collection("products").document(prod.id)
                    batch.set(docRef, prod)
                }
                batch.commit().await()
                Log.d("Firestore", "Seeded ${missingCloud.size} missing default products to Firestore")
            }
        } catch (e: Exception) {
            Log.w("Firestore", "Could not seed missing defaults to cloud: ${e.message}")
        }
    }

    suspend fun addProduct(product: Product) = withContext(Dispatchers.IO) {
        productDao.insertProduct(product)
        try {
            db.collection("products").document(product.id).set(product).await()
        } catch (e: Exception) {
            Log.w("Firestore", "Failed to sync added product to cloud: ${e.message}")
        }
    }

    suspend fun updateProductPriceAndWeight(productId: String, newPrice: Double, newWeight: String) =
        withContext(Dispatchers.IO) {
            productDao.updatePriceAndWeight(productId, newPrice, newWeight)
            try {
                db.collection("products").document(productId).update(
                    mapOf(
                        "price" to newPrice,
                        "weight" to newWeight
                    )
                ).await()
            } catch (e: Exception) {
                Log.w("Firestore", "Failed to update product in cloud: ${e.message}")
            }
        }

    suspend fun deleteProduct(productId: String) = withContext(Dispatchers.IO) {
        productDao.deleteProductById(productId)
        try {
            db.collection("products").document(productId).delete().await()
        } catch (e: Exception) {
            Log.w("Firestore", "Failed to delete product in cloud: ${e.message}")
        }
    }

    private suspend fun resolveOrderProductQuantities(order: Order): List<Pair<Product, Int>> {
        val items = order.getItems()
        if (items.isEmpty()) return emptyList()
        val grouped = linkedMapOf<String, Pair<Product, Int>>()
        for (item in items) {
            val qty = item.quantity.coerceAtLeast(0)
            if (qty <= 0) continue
            val existingProd = if (item.productId.isNotBlank()) {
                productDao.getProductById(item.productId)
            } else null
            val resolvedProd = existingProd ?: Product(
                id = item.productId.ifBlank { item.name },
                name = item.name,
                price = item.price,
                weight = item.weight,
                stock = 25,
                isAvailable = true
            )
            val key = resolvedProd.id
            val prev = grouped[key]
            grouped[key] = if (prev != null) {
                prev.copy(second = prev.second + qty)
            } else {
                resolvedProd to qty
            }
        }
        return grouped.values.toList()
    }

    private fun productStockPayload(prod: Product, newStock: Int): Map<String, Any> {
        val safeStock = newStock.coerceAtLeast(0)
        return mapOf(
            "id" to prod.id,
            "name" to prod.name,
            "category" to prod.category,
            "price" to prod.price,
            "originalPrice" to prod.originalPrice,
            "isFlashDeal" to prod.isFlashDeal,
            "flashDeal" to prod.isFlashDeal,
            "dealBadge" to prod.dealBadge,
            "weight" to prod.weight,
            "stock" to safeStock,
            "available" to (safeStock > 0),
            "isAvailable" to (safeStock > 0),
            "imageUrl" to prod.imageUrl
        )
    }

    suspend fun insertOrder(order: Order) = withContext(Dispatchers.IO) {
        val currentUserId = Firebase.auth.currentUser?.uid ?: "guest"
        val orderToSave = order.copy(
            userId = currentUserId,
            stockDeducted = true,
            stockRestored = false
        )
        orderDao.insertOrder(orderToSave)

        val aggregated = resolveOrderProductQuantities(orderToSave)

        // Deduct local product stocks immediately
        aggregated.forEach { (prod, qty) ->
            val newLocalStock = (prod.stock - qty).coerceAtLeast(0)
            productDao.updateStock(prod.id, newLocalStock, newLocalStock > 0)
        }

        // 1. Atomically deduct stock & save order to store_orders cloud
        try {
            val orderRef = db.collection("store_orders").document(order.id)
            val prodRefs = aggregated.map { (prod, qty) ->
                Triple(prod, qty, db.collection("products").document(prod.id))
            }
            db.runTransaction { tx ->
                val prodSnapshots = prodRefs.map { (prod, qty, ref) ->
                    val snap = tx.get(ref)
                    Triple(prod, qty, snap to ref)
                }
                prodSnapshots.forEach { (prod, qty, snapAndRef) ->
                    val (snap, ref) = snapAndRef
                    if (snap.exists()) {
                        val currentStock = (snap.getLong("stock")?.toInt()) ?: prod.stock
                        val newStock = (currentStock - qty).coerceAtLeast(0)
                        if (newStock < currentStock) {
                            tx.update(
                                ref,
                                mapOf(
                                    "stock" to newStock,
                                    "available" to (newStock > 0),
                                    "isAvailable" to (newStock > 0)
                                )
                            )
                        }
                    }
                }
                tx.set(orderRef, orderToSave)
                null
            }.await()
            Log.d("Firestore", "Order ${order.id} uploaded and stock deducted atomically")
        } catch (e: Exception) {
            Log.w("Firestore", "Transaction upload failed, falling back to set: ${e.message}")
            try {
                db.collection("store_orders").document(order.id).set(orderToSave).await()
            } catch (e2: Exception) {
                Log.w("Firestore", "Failed to sync order to store_orders: ${e2.message}")
            }
        }

        // 2. Also sync to user's personal orders subcollection if signed in
        val authUser = Firebase.auth.currentUser
        if (authUser != null) {
            try {
                db.collection("users")
                    .document(authUser.uid)
                    .collection("orders")
                    .document(order.id)
                    .set(orderToSave)
                    .await()
            } catch (e: Exception) {
                Log.w("Firestore", "Failed to sync order to user collection: ${e.message}")
            }
        }
    }

    suspend fun updateOrderStatus(orderId: String, newStatus: String): String = withContext(Dispatchers.IO) {
        if (!pendingOrderStatusUpdates.add(orderId)) {
            return@withContext "جاري معالجة تحديث هذا الطلب بالفعل..."
        }

        try {
            val localOrder = orderDao.getOrderById(orderId)
            if (newStatus == "cancelled" && localOrder?.status == "cancelled" && localOrder.stockRestored) {
                return@withContext "الطلب ملغي بالفعل وتم إرجاع كمياته للمخزون مسبقاً ✅"
            }

            val resolvedItems = if (localOrder != null) resolveOrderProductQuantities(localOrder) else emptyList()
            val orderRef = db.collection("store_orders").document(orderId)

            var finalDeducted = localOrder?.stockDeducted ?: false
            var finalRestored = localOrder?.stockRestored ?: false
            val updatedProductStocks = mutableListOf<Pair<String, Int>>()

            val txAction: String = try {
                db.runTransaction { tx ->
                    val orderSnap = tx.get(orderRef)
                    val serverDeducted = orderSnap.getBoolean("stockDeducted") ?: (localOrder?.stockDeducted ?: false)
                    val serverRestored = orderSnap.getBoolean("stockRestored") ?: (localOrder?.stockRestored ?: false)

                    val prodReads = resolvedItems.map { (prod, qty) ->
                        val ref = db.collection("products").document(prod.id)
                        val snap = tx.get(ref)
                        Triple(prod, qty, snap to ref)
                    }

                    if (newStatus == "cancelled") {
                        if (serverDeducted && !serverRestored && prodReads.isNotEmpty()) {
                            prodReads.forEach { (prod, qty, snapAndRef) ->
                                val (snap, ref) = snapAndRef
                                val baseStock = (snap.getLong("stock")?.toInt()) ?: prod.stock
                                val restoredStock = baseStock.coerceAtLeast(0) + qty
                                tx.set(ref, productStockPayload(prod, restoredStock), SetOptions.merge())
                                updatedProductStocks.add(prod.id to restoredStock)
                            }
                            tx.set(
                                orderRef,
                                mapOf(
                                    "status" to "cancelled",
                                    "stockDeducted" to true,
                                    "stockRestored" to true,
                                    "cancelledAt" to System.currentTimeMillis()
                                ),
                                SetOptions.merge()
                            )
                            finalDeducted = true
                            finalRestored = true
                            "restored"
                        } else {
                            tx.set(
                                orderRef,
                                mapOf(
                                    "status" to "cancelled",
                                    "cancelledAt" to System.currentTimeMillis()
                                ),
                                SetOptions.merge()
                            )
                            finalDeducted = serverDeducted
                            finalRestored = serverRestored
                            if (serverRestored) "already_restored" else "cancelled_no_deduct"
                        }
                    } else {
                        val shouldDeduct = (serverRestored || (newStatus == "completed" && !serverDeducted)) && prodReads.isNotEmpty()
                        if (shouldDeduct) {
                            prodReads.forEach { (prod, qty, snapAndRef) ->
                                val (snap, ref) = snapAndRef
                                val baseStock = (snap.getLong("stock")?.toInt()) ?: prod.stock
                                val deductedStock = (baseStock - qty).coerceAtLeast(0)
                                tx.set(ref, productStockPayload(prod, deductedStock), SetOptions.merge())
                                updatedProductStocks.add(prod.id to deductedStock)
                            }
                            tx.set(
                                orderRef,
                                mapOf(
                                    "status" to newStatus,
                                    "stockDeducted" to true,
                                    "stockRestored" to false
                                ),
                                SetOptions.merge()
                            )
                            finalDeducted = true
                            finalRestored = false
                            "deducted"
                        } else {
                            tx.set(orderRef, mapOf("status" to newStatus), SetOptions.merge())
                            finalDeducted = serverDeducted
                            finalRestored = serverRestored
                            "status_only"
                        }
                    }
                }.await()
            } catch (e: Exception) {
                Log.w("Firestore", "Order status transaction failed: ${e.message}")
                return@withContext "تعذر تحديث حالة الطلب سحابياً، تأكد من الاتصال بالإنترنت"
            }

            // Mirror updates into local Room database immediately
            orderDao.updateOrderStatusAndStockFlags(orderId, newStatus, finalDeducted, finalRestored)
            updatedProductStocks.forEach { (pid, newStock) ->
                productDao.updateStock(pid, newStock, newStock > 0)
            }

            // Update user subcollection if signed in & owned by current user
            val authUser = Firebase.auth.currentUser
            if (authUser != null && (localOrder == null || localOrder.userId == authUser.uid)) {
                try {
                    db.collection("users")
                        .document(authUser.uid)
                        .collection("orders")
                        .document(orderId)
                        .update(
                            mapOf(
                                "status" to newStatus,
                                "stockDeducted" to finalDeducted,
                                "stockRestored" to finalRestored
                            )
                        )
                        .await()
                } catch (e: Exception) {
                    Log.w("Firestore", "Failed to update order status in user collection: ${e.message}")
                }
            }

            when (txAction) {
                "restored" -> "تم إلغاء الطلب وإرجاع جميع الكميات إلى المخزون في السحابة تلقائياً ♻️"
                "already_restored" -> "الطلب ملغي بالفعل وتم إرجاع مخزونه مسبقاً ولن يُكرر الإرجاع ✅"
                "cancelled_no_deduct" -> "تم إلغاء الطلب (لم يكن قد تم خصم مخزونه مسبقاً)"
                "deducted" -> "تم تحديث حالة الطلب وخصم الكميات من المخزون بنجاح 📦"
                else -> "تم تحديث حالة الطلب بنجاح"
            }
        } finally {
            pendingOrderStatusUpdates.remove(orderId)
        }
    }

    private fun loadCachedOrderRatings() {
        try {
            val rawJson = ratingsPrefs.getString("ratings_map_json", null) ?: return
            val obj = JSONObject(rawJson)
            val parsed = linkedMapOf<String, OrderRating>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val oid = keys.next()
                val item = obj.optJSONObject(oid) ?: continue
                val stars = item.optInt("stars", 5).coerceIn(1, 5)
                parsed[oid] = OrderRating(
                    orderId = oid,
                    stars = stars,
                    comment = item.optString("comment", ""),
                    customerName = item.optString("customerName", ""),
                    createdAt = item.optLong("createdAt", System.currentTimeMillis()),
                    updatedAt = item.optLong("updatedAt", System.currentTimeMillis())
                )
            }
            if (parsed.isNotEmpty()) {
                _orderRatings.value = parsed
            }
        } catch (e: Exception) {
            Log.w("Ratings", "Failed to load cached order ratings: ${e.message}")
        }
    }

    private fun saveCachedOrderRatings(map: Map<String, OrderRating>) {
        try {
            val root = JSONObject()
            map.forEach { (oid, rating) ->
                val item = JSONObject().apply {
                    put("orderId", rating.orderId)
                    put("stars", rating.stars)
                    put("comment", rating.comment)
                    put("customerName", rating.customerName)
                    put("createdAt", rating.createdAt)
                    put("updatedAt", rating.updatedAt)
                }
                root.put(oid, item)
            }
            ratingsPrefs.edit().putString("ratings_map_json", root.toString()).apply()
        } catch (e: Exception) {
            Log.w("Ratings", "Failed to save cached order ratings: ${e.message}")
        }
    }

    private fun syncOrderRatingsFromFirestore() {
        try {
            orderRatingsListener?.remove()
            orderRatingsListener = db.collection("order_ratings")
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        Log.w("Firestore", "Order ratings listen failed: ${error.message}")
                        return@addSnapshotListener
                    }
                    try {
                        val merged = _orderRatings.value.toMutableMap()
                        snapshot?.documents?.forEach { doc ->
                            val data = doc.data ?: return@forEach
                            val stars = (data["stars"] as? Number)?.toInt()?.coerceIn(1, 5) ?: return@forEach
                            val rating = OrderRating(
                                orderId = (data["orderId"] as? String) ?: doc.id,
                                stars = stars,
                                comment = (data["comment"] as? String) ?: "",
                                customerName = (data["customerName"] as? String) ?: "",
                                createdAt = (data["createdAt"] as? Number)?.toLong() ?: System.currentTimeMillis(),
                                updatedAt = (data["updatedAt"] as? Number)?.toLong() ?: System.currentTimeMillis()
                            )
                            merged[doc.id] = rating
                        }
                        _orderRatings.value = merged
                        saveCachedOrderRatings(merged)
                    } catch (e: Exception) {
                        Log.w("Firestore", "Error parsing order_ratings snapshot: ${e.message}")
                    }
                }
        } catch (e: Exception) {
            Log.w("Firestore", "Failed to initialize order_ratings listener: ${e.message}")
        }
    }

    suspend fun submitOrderRating(
        orderId: String,
        stars: Int,
        comment: String,
        customerName: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val cleanOrderId = orderId.trim()
        if (cleanOrderId.isBlank() || cleanOrderId.length > 128) {
            return@withContext Result.failure(IllegalArgumentException("رقم الطلب غير صالح"))
        }
        val safeStars = stars.coerceIn(1, 5)
        val safeComment = comment.trim().take(500)
        val safeCustomerName = customerName.trim().ifBlank { "عميل هايبر الحياة" }.take(60)
        val now = System.currentTimeMillis()

        val existing = _orderRatings.value[cleanOrderId]
        val createdAt = existing?.createdAt ?: now
        val newRating = OrderRating(
            orderId = cleanOrderId,
            stars = safeStars,
            comment = safeComment,
            customerName = safeCustomerName,
            createdAt = createdAt,
            updatedAt = now
        )

        // Update local cache and StateFlow immediately
        val updatedMap = _orderRatings.value.toMutableMap()
        updatedMap[cleanOrderId] = newRating
        _orderRatings.value = updatedMap
        saveCachedOrderRatings(updatedMap)

        try {
            val docRef = db.collection("order_ratings").document(cleanOrderId)
            val remoteSnap = docRef.get().await()
            if (remoteSnap.exists()) {
                val remoteCreatedAt = (remoteSnap.get("createdAt") as? Number)?.toLong() ?: createdAt
                docRef.update(
                    mapOf(
                        "orderId" to cleanOrderId,
                        "stars" to safeStars,
                        "comment" to safeComment,
                        "customerName" to safeCustomerName,
                        "createdAt" to remoteCreatedAt,
                        "updatedAt" to now
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "orderId" to cleanOrderId,
                        "stars" to safeStars,
                        "comment" to safeComment,
                        "customerName" to safeCustomerName,
                        "createdAt" to createdAt,
                        "updatedAt" to now
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("Firestore", "Failed to sync rating to Firestore: ${e.message}")
            Result.failure(e)
        }
    }
}
