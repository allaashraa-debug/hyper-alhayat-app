package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppDatabase
import com.example.data.model.AdminRole
import com.example.data.model.CartItem
import com.example.data.model.Order
import com.example.data.model.OrderItem
import com.example.data.model.OrderRating
import com.example.data.model.Product
import com.example.data.model.StaffAccount
import com.example.data.repository.MarketRepository
import com.example.util.OrderNotificationHelper
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val adminPrefs by lazy {
        getApplication<Application>().getSharedPreferences("hyper_admin_prefs", android.content.Context.MODE_PRIVATE)
    }

    private val _localOrderIds = MutableStateFlow<Set<String>>(emptySet())
    private val _currentUserId = MutableStateFlow<String?>(null)

    private val _adminRole = MutableStateFlow(AdminRole.NONE)
    val adminRole: StateFlow<AdminRole> = _adminRole.asStateFlow()

    private val _verifiedStaffName = MutableStateFlow("")
    val verifiedStaffName: StateFlow<String> = _verifiedStaffName.asStateFlow()

    private val _ownerEmail = MutableStateFlow("")
    val ownerEmail: StateFlow<String> = _ownerEmail.asStateFlow()

    private val _isAuthChecking = MutableStateFlow(false)
    val isAuthChecking: StateFlow<Boolean> = _isAuthChecking.asStateFlow()

    private val _isStoreOpen = MutableStateFlow(true)
    val isStoreOpen: StateFlow<Boolean> = _isStoreOpen.asStateFlow()

    private val repository: MarketRepository
    init {
        val db = AppDatabase.getDatabase(application, viewModelScope)
        repository = MarketRepository(application, db.productDao(), db.orderDao(), viewModelScope)
        _localOrderIds.value = adminPrefs.getStringSet("local_customer_order_ids", emptySet())?.toSet() ?: emptySet()
        _isStoreOpen.value = adminPrefs.getBoolean("is_store_open", true)

        viewModelScope.launch {
            repository.cloudStoreOpen.collect { open ->
                if (open != null) {
                    _isStoreOpen.value = open
                    adminPrefs.edit().putBoolean("is_store_open", open).apply()
                }
            }
        }
    }

    val products: StateFlow<List<Product>> = repository.allProducts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val staffAccounts: StateFlow<List<StaffAccount>> = repository.staffAccounts

    val allOrders: StateFlow<List<Order>> = repository.allOrders
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val orderRatings: StateFlow<Map<String, OrderRating>> = repository.orderRatings

    // Customer-visible orders: strictly scoped to this device's placed orders or signed-in UID
    val customerOrders: StateFlow<List<Order>> = combine(
        allOrders,
        _localOrderIds,
        _currentUserId
    ) { orders, localIds, uid ->
        orders.filter { ord ->
            ord.id in localIds || (!uid.isNullOrBlank() && ord.userId == uid)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val newOrdersCount: StateFlow<Int> = combine(
        repository.allOrders,
        _adminRole
    ) { orders, role ->
        if (role == AdminRole.OWNER_ADMIN) orders.count { it.status == "new" } else 0
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    private val _selectedCategory = MutableStateFlow("all")
    val selectedCategory: StateFlow<String> = _selectedCategory.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _cart = MutableStateFlow<Map<String, CartItem>>(emptyMap())
    val cart: StateFlow<Map<String, CartItem>> = _cart.asStateFlow()

    // Dialog & Navigation states
    private val _showCartSheet = MutableStateFlow(false)
    val showCartSheet: StateFlow<Boolean> = _showCartSheet.asStateFlow()

    private val _showCheckoutDialog = MutableStateFlow(false)
    val showCheckoutDialog: StateFlow<Boolean> = _showCheckoutDialog.asStateFlow()

    private val _showInvoiceDialog = MutableStateFlow(false)
    val showInvoiceDialog: StateFlow<Boolean> = _showInvoiceDialog.asStateFlow()

    private val _activeInvoiceOrder = MutableStateFlow<Order?>(null)
    val activeInvoiceOrder: StateFlow<Order?> = _activeInvoiceOrder.asStateFlow()

    private val _showCustomerOrdersDialog = MutableStateFlow(false)
    val showCustomerOrdersDialog: StateFlow<Boolean> = _showCustomerOrdersDialog.asStateFlow()

    private val _showAdminPinDialog = MutableStateFlow(false)
    val showAdminPinDialog: StateFlow<Boolean> = _showAdminPinDialog.asStateFlow()

    private val _showAdminPanel = MutableStateFlow(false)
    val showAdminPanel: StateFlow<Boolean> = _showAdminPanel.asStateFlow()

    private val _adminActiveTab = MutableStateFlow(0) // 0: Products, 1: Orders
    val adminActiveTab: StateFlow<Int> = _adminActiveTab.asStateFlow()

    private val _adminOrderFilter = MutableStateFlow("all")
    val adminOrderFilter: StateFlow<String> = _adminOrderFilter.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _ratingTargetOrder = MutableStateFlow<Order?>(null)
    val ratingTargetOrder: StateFlow<Order?> = _ratingTargetOrder.asStateFlow()

    // Filtered Products
    val filteredProducts: StateFlow<List<Product>> = combine(
        products,
        selectedCategory,
        searchQuery
    ) { prodList, cat, query ->
        val defaultOrderMap = com.example.data.local.DefaultProducts.getList()
            .mapIndexed { index, p -> p.id to index }
            .toMap()
        var list = prodList
        if (cat == "deals") {
            list = list.filter { it.isFlashDeal || (it.originalPrice > it.price) }
        } else if (cat != "all") {
            list = list.filter { it.category == cat }
        }
        val cleanQuery = query.trim().lowercase()
        if (cleanQuery.isNotEmpty()) {
            list = list.filter { it.name.lowercase().contains(cleanQuery) }
        }
        list.sortedWith(
            compareBy<Product>(
                { if (it.id.startsWith("nov_")) 0 else if (it.isFlashDeal || it.originalPrice > it.price) 1 else 2 },
                { defaultOrderMap[it.id] ?: Int.MAX_VALUE },
                { it.name }
            )
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Cart calculations
    val cartSubtotal: StateFlow<Double> = _cart.combine(MutableStateFlow(0)) { itemsMap, _ ->
        itemsMap.values.sumOf { it.product.price * it.quantity }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    val freeShippingThreshold = 200.0

    fun selectCategory(cat: String) {
        _selectedCategory.value = cat
    }

    fun onSearchQueryChange(query: String) {
        _searchQuery.value = query
    }

    fun addToCart(product: Product) {
        val currentProd = products.value.find { it.id == product.id } ?: product
        if (!currentProd.isAvailable || currentProd.stock <= 0) {
            showToast("عذراً، نفذت كمية \"${currentProd.name}\" حالياً ❌")
            return
        }
        val current = _cart.value.toMutableMap()
        val existing = current[product.id]
        val nextQty = (existing?.quantity ?: 0) + 1
        if (nextQty > currentProd.stock) {
            showToast("عذراً، المتوفر من \"${currentProd.name}\" هو ${currentProd.stock} فقط")
            return
        }
        if (existing != null) {
            current[product.id] = existing.copy(product = currentProd, quantity = nextQty)
        } else {
            current[product.id] = CartItem(product = currentProd, quantity = 1)
        }
        _cart.value = current
        showToast("تمت إضافة \"${currentProd.name}\" إلى السلة 🛒")
    }

    fun updateCartQuantity(productId: String, delta: Int) {
        val current = _cart.value.toMutableMap()
        val existing = current[productId] ?: return
        val newQty = existing.quantity + delta
        if (newQty <= 0) {
            current.remove(productId)
        } else {
            val latestProd = products.value.find { it.id == productId } ?: existing.product
            if (delta > 0 && (!latestProd.isAvailable || newQty > latestProd.stock)) {
                showToast("عذراً، المتوفر من \"${latestProd.name}\" هو ${latestProd.stock} فقط")
                return
            }
            current[productId] = existing.copy(product = latestProd, quantity = newQty)
        }
        _cart.value = current
    }

    fun removeFromCart(productId: String) {
        val current = _cart.value.toMutableMap()
        current.remove(productId)
        _cart.value = current
    }

    fun clearCart() {
        _cart.value = emptyMap()
    }

    fun openCart() {
        _showCartSheet.value = true
    }

    fun closeCart() {
        _showCartSheet.value = false
    }

    fun openCheckout() {
        if (!_isStoreOpen.value) {
            showToast("⚠️ المتجر مغلق حالياً. مواعيد العمل من ٨:٠٠ ص حتى ١٢:٠٠ منتصف الليل")
            return
        }
        if (_cart.value.isEmpty()) {
            showToast("سلتك فارغة! أضف منتجات أولاً")
            return
        }
        _showCartSheet.value = false
        _showCheckoutDialog.value = true
    }

    fun closeCheckout() {
        _showCheckoutDialog.value = false
    }

    fun openCustomerOrders() {
        _showCustomerOrdersDialog.value = true
    }

    fun closeCustomerOrders() {
        _showCustomerOrdersDialog.value = false
    }

    fun reorderOrder(order: Order) {
        val items = order.getItems()
        if (items.isEmpty()) {
            showToast("لا توجد منتجات مسجلة في هذه الفاتورة")
            return
        }
        val currentProducts = products.value.associateBy { it.id }
        val newCart = mutableMapOf<String, CartItem>()
        items.forEach { orderItem ->
            val prod = currentProducts[orderItem.productId] ?: Product(
                id = orderItem.productId,
                name = orderItem.name,
                price = orderItem.price,
                weight = orderItem.weight
            )
            newCart[prod.id] = CartItem(product = prod, quantity = orderItem.quantity)
        }
        _cart.value = newCart
        _showCustomerOrdersDialog.value = false
        _showCartSheet.value = true
        showToast("تمت إعادة إضافة منتجات الفاتورة #${order.id} إلى السلة 🛒")
    }

    fun toggleStoreOpen(open: Boolean) {
        if (_adminRole.value != AdminRole.OWNER_ADMIN) {
            showToast("⚠️ هذه الصلاحية خاصة بمدير المتجر فقط")
            return
        }
        _isStoreOpen.value = open
        adminPrefs.edit().putBoolean("is_store_open", open).apply()
        viewModelScope.launch {
            repository.setStoreOpenStatus(open)
        }
        if (open) {
            showToast("تم فتح المتجر بنجاح واستقبال الطلبات متاح 🟢")
        } else {
            showToast("تم إغلاق المتجر وإيقاف استقبال الطلبات مؤقتاً 🔴")
        }
    }

    fun onFirebaseAuthChanged(user: FirebaseUser?) {
        _currentUserId.value = user?.uid
        if (user == null || !user.isEmailVerified) {
            _adminRole.value = AdminRole.NONE
            _verifiedStaffName.value = ""
            _ownerEmail.value = ""
            _showAdminPanel.value = false
            repository.updateCloudAdminAccess(false)
            return
        }
        viewModelScope.launch {
            val isOwner = repository.checkIsOwnerAdminOnServer()
            if (isOwner) {
                _adminRole.value = AdminRole.OWNER_ADMIN
                _ownerEmail.value = user.email?.trim().orEmpty()
                repository.updateCloudAdminAccess(true)
                repository.ensureDefaultProducts()
            } else {
                if (_adminRole.value == AdminRole.OWNER_ADMIN) {
                    _adminRole.value = AdminRole.NONE
                    _ownerEmail.value = ""
                    _showAdminPanel.value = false
                }
                repository.updateCloudAdminAccess(false)
            }
        }
    }

    fun openAdminPin() {
        when (_adminRole.value) {
            AdminRole.OWNER_ADMIN, AdminRole.STAFF_CATALOG -> {
                if (_adminRole.value == AdminRole.STAFF_CATALOG) {
                    _adminActiveTab.value = 0
                }
                _showAdminPanel.value = true
            }
            AdminRole.NONE -> {
                _showAdminPinDialog.value = true
            }
        }
    }

    fun closeAdminPin() {
        _showAdminPinDialog.value = false
    }

    fun verifyOwnerAdminAccess(user: FirebaseUser?) {
        if (user == null) {
            showToast("يرجى تسجيل الدخول بحساب Google أولاً")
            return
        }
        if (!user.isEmailVerified) {
            showToast("يجب أن يكون البريد الإلكتروني موثقاً عبر Google ❌")
            return
        }
        viewModelScope.launch {
            _isAuthChecking.value = true
            val isOwner = repository.checkIsOwnerAdminOnServer()
            _isAuthChecking.value = false
            if (isOwner) {
                _adminRole.value = AdminRole.OWNER_ADMIN
                _ownerEmail.value = user.email?.trim().orEmpty()
                _verifiedStaffName.value = user.displayName ?: "المدير"
                repository.updateCloudAdminAccess(true)
                repository.ensureDefaultProducts()
                _showAdminPinDialog.value = false
                _showAdminPanel.value = true
                showToast("أهلاً بك مدير المتجر! تم فتح لوحة الإدارة 👑")
            } else {
                showToast("هذا الحساب ليس حساب المدير المعتمد ❌")
            }
        }
    }

    fun verifyStaffAccess(user: FirebaseUser?, staffPassword: String) {
        if (user == null || user.email.isNullOrBlank()) {
            showToast("يرجى تسجيل الدخول بحساب Google الخاص بالموظف أولاً")
            return
        }
        if (!user.isEmailVerified) {
            showToast("يجب أن يكون البريد الإلكتروني موثقاً عبر Google")
            return
        }
        if (staffPassword.isBlank()) {
            showToast("يرجى إدخال كلمة سر الموظف التي استلمتها من الإدارة")
            return
        }
        viewModelScope.launch {
            _isAuthChecking.value = true
            val result = repository.verifyStaffCredentials(user.email!!, staffPassword)
            _isAuthChecking.value = false
            result.onSuccess { staff ->
                _adminRole.value = AdminRole.STAFF_CATALOG
                _verifiedStaffName.value = staff.name
                _adminActiveTab.value = 0
                repository.updateCloudAdminAccess(false)
                _showAdminPinDialog.value = false
                _showAdminPanel.value = true
                showToast("أهلاً بك يا ${staff.name} • صلاحية إدخال البضاعة والأسعار 📦")
            }.onFailure { err ->
                showToast(err.message ?: "تعذر التحقق من صلاحية الموظف ❌")
            }
        }
    }

    fun logoutAdminSession() {
        _adminRole.value = AdminRole.NONE
        _verifiedStaffName.value = ""
        _ownerEmail.value = ""
        _showAdminPanel.value = false
        repository.updateCloudAdminAccess(false)
        showToast("تم إغلاق جلسة الإدارة بأمان 🔒")
    }

    fun closeAdminPanel() {
        _showAdminPanel.value = false
    }

    fun openAdminOrdersDirectly() {
        if (_adminRole.value == AdminRole.OWNER_ADMIN) {
            _showAdminPinDialog.value = false
            _showAdminPanel.value = true
            _adminActiveTab.value = 1
            _adminOrderFilter.value = "new"
        } else {
            openAdminPin()
        }
    }

    fun setAdminTab(tab: Int) {
        _adminActiveTab.value = tab
    }

    fun setAdminOrderFilter(filter: String) {
        _adminOrderFilter.value = filter
    }

    fun submitOrder(
        customerName: String,
        customerPhone: String,
        customerAddress: String,
        paymentMethod: String
    ) {
        if (!_isStoreOpen.value) {
            showToast("⚠️ عذراً! المتجر مغلق حالياً ولا يمكن تأكيد الطلب.")
            return
        }
        val itemsMap = _cart.value
        if (itemsMap.isEmpty()) return

        val subtotal = itemsMap.values.sumOf { it.product.price * it.quantity }
        val deliveryFee = if (subtotal >= freeShippingThreshold || subtotal == 0.0) 0.0 else 20.0
        val grandTotal = subtotal + deliveryFee
        val orderId = "ORD-" + (System.currentTimeMillis() % 1000000).toString().padStart(6, '0')

        val orderItems = itemsMap.values.map {
            OrderItem(
                productId = it.product.id,
                name = it.product.name,
                price = it.product.price,
                quantity = it.quantity,
                weight = it.product.weight
            )
        }

        val order = Order(
            id = orderId,
            customerName = customerName.trim(),
            customerPhone = customerPhone.trim(),
            customerAddress = customerAddress.trim(),
            paymentMethod = paymentMethod,
            status = "new",
            itemsJson = Order.itemsToJson(orderItems),
            subtotal = subtotal,
            deliveryFee = deliveryFee,
            grandTotal = grandTotal,
            stockDeducted = true,
            stockRestored = false,
            createdAtTimestamp = System.currentTimeMillis()
        )

        val nextLocalIds = _localOrderIds.value + orderId
        _localOrderIds.value = nextLocalIds
        adminPrefs.edit().putStringSet("local_customer_order_ids", nextLocalIds).apply()

        viewModelScope.launch {
            repository.insertOrder(order)
            OrderNotificationHelper.showCustomerOrderConfirmationNotification(
                context = getApplication(),
                orderId = orderId,
                total = grandTotal
            )
            _activeInvoiceOrder.value = order
            _showCheckoutDialog.value = false
            _showInvoiceDialog.value = true
            clearCart()
            showToast("تم تسجيل وإرسال طلبك بنجاح! 🚀")
        }
    }

    fun openOrderRating(order: Order) {
        _ratingTargetOrder.value = order
    }

    fun closeOrderRating() {
        _ratingTargetOrder.value = null
    }

    fun submitOrderRating(orderId: String, stars: Int, comment: String, customerName: String) {
        viewModelScope.launch {
            val res = repository.submitOrderRating(orderId, stars, comment, customerName)
            _ratingTargetOrder.value = null
            if (res.isSuccess) {
                showToast("شكراً لتقييمك (${stars} ⭐)! رأيك يساعدنا نتحسن دائماً 💛")
            } else {
                showToast("تم حفظ تقييمك (${stars} ⭐) على جهازك وسيتم مزامنته تلقائياً ⭐")
            }
        }
    }

    fun closeInvoice() {
        _showInvoiceDialog.value = false
    }

    fun showInvoiceForOrder(order: Order) {
        _activeInvoiceOrder.value = order
        _showInvoiceDialog.value = true
    }

    fun adminUpdateProduct(productId: String, newPrice: Double, newWeight: String) {
        if (_adminRole.value == AdminRole.NONE) {
            showToast("غير مصرح بتعديل المنتجات ❌")
            return
        }
        viewModelScope.launch {
            repository.updateProductPriceAndWeight(productId, newPrice, newWeight)
            showToast("تم تحديث بيانات المنتج بنجاح ✨")
        }
    }

    fun adminAddProduct(
        name: String,
        category: String,
        price: Double,
        weight: String,
        imageUrl: String
    ) {
        if (_adminRole.value == AdminRole.NONE) {
            showToast("غير مصرح بإضافة المنتجات ❌")
            return
        }
        val newId = "prod-" + System.currentTimeMillis()
        val finalImage = imageUrl.ifBlank {
            "https://images.unsplash.com/photo-1542838132-92c53300491e?w=500"
        }
        val product = Product(
            id = newId,
            name = name.trim(),
            category = category,
            price = price,
            weight = weight.trim(),
            imageUrl = finalImage
        )
        viewModelScope.launch {
            repository.addProduct(product)
            showToast("تمت إضافة المنتج للمتجر بنجاح 📦")
        }
    }

    fun adminDeleteProduct(productId: String) {
        if (_adminRole.value == AdminRole.NONE) {
            showToast("غير مصرح بحذف المنتجات ❌")
            return
        }
        viewModelScope.launch {
            repository.deleteProduct(productId)
            showToast("تم حذف المنتج من المتجر")
        }
    }

    fun adminUpdateOrderStatus(orderId: String, newStatus: String) {
        if (_adminRole.value != AdminRole.OWNER_ADMIN) {
            showToast("تحديث الطلبات متاح للمدير فقط ❌")
            return
        }
        viewModelScope.launch {
            val message = repository.updateOrderStatus(orderId, newStatus)
            showToast(message)
        }
    }

    fun addOrUpdateStaff(name: String, email: String, password: String) {
        if (_adminRole.value != AdminRole.OWNER_ADMIN) {
            showToast("إدارة الموظفين متاحة للمدير فقط ❌")
            return
        }
        viewModelScope.launch {
            repository.saveStaffAccount(name, email, password, _ownerEmail.value.ifBlank { "owner" })
                .onSuccess { showToast("تم حفظ بيانات الموظف وكلمة السر بنجاح ✅") }
                .onFailure { showToast(it.message ?: "تعذر حفظ بيانات الموظف") }
        }
    }

    fun toggleStaffActive(staff: StaffAccount, active: Boolean) {
        if (_adminRole.value != AdminRole.OWNER_ADMIN) return
        viewModelScope.launch {
            repository.toggleStaffActive(staff, active)
                .onSuccess { showToast(if (active) "تم تفعيل حساب ${staff.name} 🟢" else "تم إيقاف حساب ${staff.name} 🔴") }
                .onFailure { showToast(it.message ?: "تعذر تحديث حالة الموظف") }
        }
    }

    fun resetStaffPassword(staff: StaffAccount, newPassword: String) {
        if (_adminRole.value != AdminRole.OWNER_ADMIN) return
        viewModelScope.launch {
            repository.updateStaffPassword(staff, newPassword)
                .onSuccess { showToast("تم تحديث كلمة سر ${staff.name} بنجاح 🔑") }
                .onFailure { showToast(it.message ?: "تعذر تحديث كلمة السر") }
        }
    }

    fun deleteStaff(staff: StaffAccount) {
        if (_adminRole.value != AdminRole.OWNER_ADMIN) return
        viewModelScope.launch {
            repository.deleteStaffAccount(staff)
                .onSuccess { showToast("تم حذف الموظف ${staff.name} وإلغاء صلاحيته فوراً") }
                .onFailure { showToast(it.message ?: "تعذر حذف الموظف") }
        }
    }

    fun showToast(message: String) {
        _toastMessage.value = message
    }

    fun clearToast() {
        _toastMessage.value = null
    }
}
