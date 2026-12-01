package com.example.util

import com.example.R

object ProductImageResolver {
    private val localOfferDrawables: Map<String, Int> = mapOf(
        "img_offer_white_eggs.jpg" to R.drawable.img_offer_white_eggs,
        "img_offer_sugar_pack.jpg" to R.drawable.img_offer_sugar_pack,
        "img_offer_rice_bag.jpg" to R.drawable.img_offer_rice_bag,
        "img_offer_rice_5pack.jpg" to R.drawable.img_offer_rice_5pack,
        "img_offer_pasta_pack.jpg" to R.drawable.img_offer_pasta_pack,
        "img_offer_tuna_single.jpg" to R.drawable.img_offer_tuna_single,
        "img_offer_tuna_5pack.jpg" to R.drawable.img_offer_tuna_5pack,
        "img_offer_oil_1l.jpg" to R.drawable.img_offer_oil_1l,
        "img_offer_oil_qadi_1l.jpg" to R.drawable.img_offer_oil_qadi_1l,
        "img_offer_oil_2l.jpg" to R.drawable.img_offer_oil_2l,
        "img_offer_oil_5l.jpg" to R.drawable.img_offer_oil_5l,
        "img_offer_milk_1l.jpg" to R.drawable.img_offer_milk_1l,
        "img_offer_burger_1kg.jpg" to R.drawable.img_offer_burger_1kg,
        "img_offer_cheese_dahab.jpg" to R.drawable.img_offer_cheese_dahab,
        "img_offer_cheese_rhodes.jpg" to R.drawable.img_offer_cheese_rhodes
    )

    fun resolve(imageUrl: String?): Any {
        val raw = imageUrl?.trim().orEmpty()
        if (raw.isEmpty()) return R.drawable.store_logo
        val fileName = raw.substringAfterLast('/')
        localOfferDrawables[fileName]?.let { return it }
        return raw
    }
}
