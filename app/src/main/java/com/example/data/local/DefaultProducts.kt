package com.example.data.local

import com.example.data.model.Product

object DefaultProducts {
    fun getList(): List<Product> = listOf(
        // عروض أول الشهر (1 - 3 نوفمبر أو حتى نفاذ الكمية)
        Product(
            id = "nov_eggs",
            name = "طبق البيض الأبيض",
            category = "dairy",
            price = 120.0,
            originalPrice = 125.0,
            isFlashDeal = true,
            dealBadge = "عرض أول الشهر 💥",
            weight = "طبق 30 بيضة",
            stock = 30,
            imageUrl = "./offers/img_offer_white_eggs.jpg"
        ),
        Product(
            id = "nov_sugar5",
            name = "5 أكياس سكر كيلو كامل",
            category = "grocery",
            price = 140.0,
            originalPrice = 150.0,
            isFlashDeal = true,
            dealBadge = "وفر 10 ج.م ⚡",
            weight = "5 × 1 كجم",
            stock = 35,
            imageUrl = "./offers/img_offer_sugar_pack.jpg"
        ),
        Product(
            id = "nov_rice_ostora",
            name = "أرز الأسطورة",
            category = "grocery",
            price = 25.0,
            originalPrice = 27.0,
            isFlashDeal = true,
            dealBadge = "وفر 2 ج.م ⚡",
            weight = "1 كجم",
            stock = 60,
            imageUrl = "./offers/img_offer_rice_bag.jpg"
        ),
        Product(
            id = "nov_rice_haboba5",
            name = "5 أكياس أرز حبوبة",
            category = "grocery",
            price = 150.0,
            originalPrice = 160.0,
            isFlashDeal = true,
            dealBadge = "وفر 10 ج.م ⚡",
            weight = "5 × 1 كجم",
            stock = 30,
            imageUrl = "./offers/img_offer_rice_5pack.jpg"
        ),
        Product(
            id = "nov_pasta5",
            name = "5 أكياس مكرونة حوا أو الملكة",
            category = "grocery",
            price = 80.0,
            originalPrice = 85.0,
            isFlashDeal = true,
            dealBadge = "وفر 5 ج.م ⚡",
            weight = "5 أكياس",
            stock = 40,
            imageUrl = "./offers/img_offer_pasta_pack.jpg"
        ),
        Product(
            id = "nov_tuna1",
            name = "تونة سي كويست (علبة)",
            category = "grocery",
            price = 32.0,
            originalPrice = 35.0,
            isFlashDeal = true,
            dealBadge = "والـ 5 علب بـ 150ج 🔥",
            weight = "1 علبة",
            stock = 50,
            imageUrl = "./offers/img_offer_tuna_single.jpg"
        ),
        Product(
            id = "nov_tuna5",
            name = "عرض 5 علب تونة سي كويست",
            category = "grocery",
            price = 150.0,
            originalPrice = 175.0,
            isFlashDeal = true,
            dealBadge = "وفر 25 ج.م 💥",
            weight = "5 علب",
            stock = 25,
            imageUrl = "./offers/img_offer_tuna_5pack.jpg"
        ),
        Product(
            id = "nov_oil_helwa1",
            name = "زيت حلوة 1 لتر",
            category = "grocery",
            price = 100.0,
            originalPrice = 105.0,
            isFlashDeal = true,
            dealBadge = "وفر 5 ج.م ⚡",
            weight = "1 لتر",
            stock = 40,
            imageUrl = "./offers/img_offer_oil_1l.jpg"
        ),
        Product(
            id = "nov_oil_qadi_malaka1",
            name = "زيت القاضي أو الملكة 1 لتر",
            category = "grocery",
            price = 85.0,
            originalPrice = 95.0,
            isFlashDeal = true,
            dealBadge = "وفر 10 ج.م 🔥",
            weight = "1 لتر",
            stock = 40,
            imageUrl = "./offers/img_offer_oil_qadi_1l.jpg"
        ),
        Product(
            id = "nov_oil_qaliya225",
            name = "زيت قلية 2.25 لتر",
            category = "grocery",
            price = 215.0,
            originalPrice = 220.0,
            isFlashDeal = true,
            dealBadge = "وفر 5 ج.م ⚡",
            weight = "2.25 لتر",
            stock = 25,
            imageUrl = "./offers/img_offer_oil_2l.jpg"
        ),
        Product(
            id = "nov_oil_5l",
            name = "زيت حلوة أو قلية 5 لتر",
            category = "grocery",
            price = 420.0,
            originalPrice = 430.0,
            isFlashDeal = true,
            dealBadge = "وفر 10 ج.م ⚡",
            weight = "5 لتر",
            stock = 20,
            imageUrl = "./offers/img_offer_oil_5l.jpg"
        ),
        Product(
            id = "nov_milk_juhayna1",
            name = "لبن جهينة 1 لتر",
            category = "dairy",
            price = 50.0,
            originalPrice = 55.0,
            isFlashDeal = true,
            dealBadge = "وفر 5 ج.م ⚡",
            weight = "1 لتر",
            stock = 45,
            imageUrl = "./offers/img_offer_milk_1l.jpg"
        ),
        Product(
            id = "nov_burger_1kg",
            name = "برجر المراعي أو دايم 1 كيلو",
            category = "frozen",
            price = 135.0,
            originalPrice = 150.0,
            isFlashDeal = true,
            dealBadge = "وفر 15 ج.م 🔥",
            weight = "1 كجم",
            stock = 25,
            imageUrl = "./offers/img_offer_burger_1kg.jpg"
        ),
        Product(
            id = "nov_cheese_dahab",
            name = "جبنة دهب ربع كيلو",
            category = "dairy",
            price = 20.0,
            originalPrice = 0.0,
            isFlashDeal = true,
            dealBadge = "بـ 20 ج بس 💥",
            weight = "250 جرام (ربع كيلو)",
            stock = 50,
            imageUrl = "./offers/img_offer_cheese_dahab.jpg"
        ),
        Product(
            id = "nov_cheese_rhodes",
            name = "جبنة رودس ربع كيلو (أي طعم)",
            category = "dairy",
            price = 30.0,
            originalPrice = 33.0,
            isFlashDeal = true,
            dealBadge = "وفر 3 ج.م ⚡",
            weight = "250 جرام (أي طعم)",
            stock = 50,
            imageUrl = "./offers/img_offer_cheese_rhodes.jpg"
        ),
        Product(
            id = "p1",
            name = "أرز الضحى أو الساعة فاخر",
            category = "grocery",
            price = 29.0,
            originalPrice = 34.0,
            isFlashDeal = true,
            dealBadge = "وفر 5 ج.م ⚡",
            weight = "1 كجم",
            imageUrl = "https://images.unsplash.com/photo-1586201375761-83865001e31c?w=500"
        ),
        Product(
            id = "p2",
            name = "سكر أبيض ناعم مميز",
            category = "grocery",
            price = 29.5,
            originalPrice = 35.0,
            isFlashDeal = true,
            dealBadge = "سوبر توفير 🔥",
            weight = "1 كجم",
            imageUrl = "https://images.unsplash.com/photo-1581441363689-1ed3dcf2d4d1?w=500"
        ),
        Product(
            id = "p3",
            name = "زيت عافية ذرة / عباد الشمس",
            category = "grocery",
            price = 72.0,
            originalPrice = 85.0,
            isFlashDeal = true,
            dealBadge = "خصم 15% ⚡",
            weight = "800 مل",
            imageUrl = "https://images.unsplash.com/photo-1474979266404-7eaacbcd87c5?w=500"
        ),
        Product(
            id = "p4",
            name = "سمن روابي أو الهانم أصلي",
            category = "grocery",
            price = 95.0,
            weight = "700 جرام",
            imageUrl = "https://images.unsplash.com/photo-1589985270860-0e7820980c57?w=500"
        ),
        Product(
            id = "p5",
            name = "مكرونة الملكة أو الإيطالية",
            category = "grocery",
            price = 22.0,
            weight = "400 جرام",
            imageUrl = "https://images.unsplash.com/photo-1621996346565-e3d5d6281298?w=500"
        ),
        Product(
            id = "p6",
            name = "صلصة طماطم هارفست / جهينه",
            category = "grocery",
            price = 16.0,
            weight = "300 جرام",
            imageUrl = "https://images.unsplash.com/photo-1541592106381-b31e9677c0e5?w=500"
        ),
        Product(
            id = "p7",
            name = "شاي العروسة أو ليبتون الناعم",
            category = "beverages",
            price = 55.0,
            weight = "250 جرام",
            imageUrl = "https://images.unsplash.com/photo-1576092768241-dec231879fc3?w=500"
        ),
        Product(
            id = "p8",
            name = "حليب جهينه أو المراعي طبيعي",
            category = "dairy",
            price = 42.0,
            weight = "1 لتر",
            imageUrl = "https://images.unsplash.com/photo-1563636619-e9143da7973b?w=500"
        ),
        Product(
            id = "p9",
            name = "جبنة بريزيدون مثلثات أو فلاحي",
            category = "dairy",
            price = 48.0,
            weight = "عبوة 8 قطع",
            imageUrl = "https://images.unsplash.com/photo-1559561853-08451507cbe7?w=500"
        ),
        Product(
            id = "p10",
            name = "بيض طازج أحمر مميز",
            category = "dairy",
            price = 145.0,
            originalPrice = 165.0,
            isFlashDeal = true,
            dealBadge = "وفر 20 ج.م 🥚",
            weight = "كرتونة 30 بيضة",
            imageUrl = "https://images.unsplash.com/photo-1516448835821-39a4891152a5?w=500"
        ),
        Product(
            id = "p11",
            name = "تفاح أمريكي أحمر طازج",
            category = "fruits",
            price = 60.0,
            weight = "1 كجم",
            imageUrl = "https://images.unsplash.com/photo-1560806887-1e4cd0b6cbd6?w=500"
        ),
        Product(
            id = "p12",
            name = "موز بلدي سكري طازج",
            category = "fruits",
            price = 30.0,
            weight = "1 كجم",
            imageUrl = "https://images.unsplash.com/photo-1571771894821-ce9b6c11b08e?w=500"
        ),
        Product(
            id = "p13",
            name = "طماطم بلدي حمراء طازجة",
            category = "fruits",
            price = 18.0,
            weight = "1 كجم",
            imageUrl = "https://images.unsplash.com/photo-1592924357228-91a4daadcfea?w=500"
        ),
        Product(
            id = "p14",
            name = "بطاطس تحمير وقلي طازجة",
            category = "fruits",
            price = 20.0,
            weight = "1 كجم",
            imageUrl = "https://images.unsplash.com/photo-1518977676601-b53f82aba655?w=500"
        ),
        Product(
            id = "p15",
            name = "خبز بلدي طازج مخابز",
            category = "bakery",
            price = 10.0,
            weight = "5 أرغفة",
            imageUrl = "https://images.unsplash.com/photo-1509440159596-0249088772ff?w=500"
        ),
        Product(
            id = "p16",
            name = "مسحوق غسيل إريال أوتوماتيك",
            category = "cleaning",
            price = 105.0,
            originalPrice = 125.0,
            isFlashDeal = true,
            dealBadge = "وفر 20 ج.م 🧹",
            weight = "2.5 كجم",
            imageUrl = "https://images.unsplash.com/photo-1585842378054-ee2e52f94ba2?w=500"
        )
    )
}
