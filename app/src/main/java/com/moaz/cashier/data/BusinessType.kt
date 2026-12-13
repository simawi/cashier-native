package com.moaz.cashier.data

/**
 * Business-type onboarding presets (v1.10.15): pharmacy / grocery /
 * cafe / clothing / general. Chosen after manager setup and
 * changeable in Settings. Applying a preset only writes settings
 * (type, suggested categories, option flags) — it never wipes or
 * rewrites existing products, sales or customers.
 *
 * [labelAr] and [suggestedCategories] are Arabic source strings:
 * display them through tr() so English shows the translation, while
 * the stored category value stays the Arabic canonical name.
 */
data class BusinessPreset(
    val id: String,
    val labelAr: String,
    val suggestedCategories: List<String>,
    /** Expiry-date tracking emphasised (pharmacy / grocery). */
    val expiryTracking: Boolean,
    /** Variants (sizes/colours) emphasised (clothing). */
    val variantsEmphasis: Boolean,
    /** Sold-by-weight default for new products (grocery). */
    val weightDefault: Boolean,
    /** Default unit label shown as a hint in the product editor. */
    val defaultUnitAr: String,
    /**
     * Product-name example shown as the editor placeholder for this
     * business type (v1.10.19), e.g. a shirt for clothing instead of
     * the grocery sugar example. Arabic source string: display it
     * through tr() like [labelAr].
     */
    val productNameExampleAr: String
)

object BusinessTypes {
    const val PHARMACY = "pharmacy"
    const val GROCERY = "grocery"
    const val CAFE = "cafe"
    const val CLOTHING = "clothing"
    const val GENERAL = "general"

    val ALL: List<BusinessPreset> = listOf(
        BusinessPreset(
            id = PHARMACY,
            labelAr = "صيدلية",
            suggestedCategories = listOf(
                "أدوية", "فيتامينات ومكملات", "عناية شخصية",
                "مستلزمات طبية", "أم وطفل"
            ),
            expiryTracking = true,
            variantsEmphasis = false,
            weightDefault = false,
            defaultUnitAr = "علبة",
            productNameExampleAr = "مثال: دواء مناسب"
        ),
        BusinessPreset(
            id = GROCERY,
            labelAr = "بقالة / سوبر ماركت",
            suggestedCategories = listOf(
                "مواد غذائية", "مشروبات", "ألبان وأجبان",
                "خضار وفواكه", "منظفات", "حلويات"
            ),
            expiryTracking = true,
            variantsEmphasis = false,
            weightDefault = true,
            defaultUnitAr = "كيلوغرام",
            productNameExampleAr = "مثال: سكر 1 كيلو"
        ),
        BusinessPreset(
            id = CAFE,
            labelAr = "كافيه / مطعم",
            suggestedCategories = listOf(
                "مشروبات ساخنة", "مشروبات باردة", "حلويات",
                "وجبات", "إضافات"
            ),
            expiryTracking = false,
            variantsEmphasis = false,
            weightDefault = false,
            defaultUnitAr = "كوب",
            productNameExampleAr = "مثال: قهوة عربية"
        ),
        BusinessPreset(
            id = CLOTHING,
            labelAr = "ملابس",
            suggestedCategories = listOf(
                "رجالي", "نسائي", "أطفال", "أحذية", "إكسسوارات"
            ),
            expiryTracking = false,
            variantsEmphasis = true,
            weightDefault = false,
            defaultUnitAr = "قطعة",
            productNameExampleAr = "مثال: قميص رجالي"
        ),
        BusinessPreset(
            id = GENERAL,
            labelAr = "محل عام",
            suggestedCategories = listOf(
                "عام", "جديد", "عروض"
            ),
            expiryTracking = false,
            variantsEmphasis = false,
            weightDefault = false,
            defaultUnitAr = "قطعة",
            productNameExampleAr = "مثال: منتج عام"
        )
    )

    /** Preset for [id]; unknown/blank ids fall back to general. */
    fun preset(id: String?): BusinessPreset =
        ALL.firstOrNull { it.id == id } ?: ALL.last()
}
