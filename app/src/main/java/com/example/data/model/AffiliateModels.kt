package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.net.URI
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToLong

enum class ProductCategory(val displayName: String, val imageKey: String) {
  TECH("Tech & Gear", "tech"),
  AUDIO("Audio", "audio"),
  WORKSPACE("Workspace", "workspace"),
  WELLNESS("Wellness", "wellness"),
  HOME("Home", "home"),
  OTHER("Curated", "default");

  companion object {
    fun fromRaw(raw: String?): ProductCategory =
      entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: OTHER
  }
}

@Keep
@IgnoreExtraProperties
data class AffiliateProduct(
  @DocumentId val id: String = "",
  val userId: String = "",
  val title: String = "",
  val brand: String = "",
  val description: String = "",
  val category: String = ProductCategory.TECH.name,
  val imageKey: String = "tech",
  val affiliateUrl: String = "",
  val affiliateTag: String = "",
  val priceCents: Long = 0L,
  val commissionBps: Long = 1000L,
  val active: Boolean = true,
  val clicks: Long = 0L,
  val conversions: Long = 0L,
  val totalSalesCents: Long = 0L,
  val totalProfitCents: Long = 0L,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  val parsedCategory: ProductCategory
    get() = ProductCategory.fromRaw(category)

  val profitPerUnitCents: Long
    get() = ((priceCents * commissionBps) / 10_000.0).roundToLong()

  val trackedUrl: String
    get() = buildTrackedAffiliateUrl(affiliateUrl, affiliateTag)
}

@Keep
@IgnoreExtraProperties
data class AffiliateTransaction(
  @DocumentId val id: String = "",
  val userId: String = "",
  val productId: String = "",
  val productTitle: String = "",
  val brand: String = "",
  val quantity: Long = 1L,
  val unitPriceCents: Long = 0L,
  val grossAmountCents: Long = 0L,
  val commissionBps: Long = 1000L,
  val profitCents: Long = 0L,
  val status: String = "COMPLETED",
  val buyerLabel: String = "Storefront Checkout",
  @ServerTimestamp val createdAt: Timestamp? = null,
)

data class StoreMetrics(
  val totalProfitCents: Long = 0L,
  val totalSalesCents: Long = 0L,
  val totalClicks: Long = 0L,
  val totalConversions: Long = 0L,
  val transactionCount: Int = 0,
  val activeProductCount: Int = 0,
  val totalProductCount: Int = 0,
  val avgCommissionBps: Long = 0L,
) {
  val conversionRatePercent: Double
    get() =
      if (totalClicks <= 0L) 0.0
      else ((totalConversions.toDouble() / totalClicks.toDouble()) * 100.0).coerceAtMost(100.0)
}

data class ParsedUrlDraft(
  val normalizedUrl: String,
  val inferredBrand: String,
  val inferredTitle: String,
  val inferredCategory: ProductCategory,
)

fun formatCurrencyCents(cents: Long): String {
  val formatter = NumberFormat.getCurrencyInstance(Locale.US)
  return formatter.format(cents / 100.0)
}

fun formatCommissionPercent(bps: Long): String {
  val whole = bps / 100
  val tenths = (bps % 100) / 10
  return if (tenths == 0L) "$whole%" else "$whole.$tenths%"
}

fun buildTrackedAffiliateUrl(baseUrl: String, affiliateTag: String): String {
  val trimmedUrl = baseUrl.trim()
  if (trimmedUrl.isEmpty()) return ""
  val normalized =
    if (trimmedUrl.startsWith("http://", ignoreCase = true) ||
      trimmedUrl.startsWith("https://", ignoreCase = true)
    ) {
      trimmedUrl
    } else {
      "https://$trimmedUrl"
    }
  val cleanTag = affiliateTag.trim()
  if (cleanTag.isEmpty() || normalized.contains("ref=") || normalized.contains("tag=")) {
    return normalized
  }
  val separator = if (normalized.contains("?")) "&" else "?"
  return "$normalized${separator}ref=$cleanTag"
}

fun parseProductDraftFromUrl(rawUrl: String): ParsedUrlDraft? {
  val cleaned = rawUrl.trim()
  if (cleaned.isBlank()) return null
  val withScheme =
    if (cleaned.startsWith("http://", ignoreCase = true) ||
      cleaned.startsWith("https://", ignoreCase = true)
    ) {
      cleaned
    } else {
      "https://$cleaned"
    }

  val uri = runCatching { URI(withScheme) }.getOrNull() ?: return null
  val host = uri.host?.lowercase(Locale.US)?.removePrefix("www.") ?: return null
  if (!host.contains('.')) return null

  val brandToken =
    host.split('.').firstOrNull { it !in setOf("shop", "store", "buy", "partner", "go", "get") }
      ?: host.substringBefore('.')
  val inferredBrand =
    brandToken.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.US) else it.toString() }
      .take(60)

  val pathSegments =
    uri.path
      ?.split('/')
      ?.map { it.trim() }
      ?.filter { it.isNotBlank() && it !in setOf("dp", "gp", "product", "products", "p", "item", "shop") }
      .orEmpty()

  val bestSlug =
    pathSegments.maxByOrNull { it.length }
      ?.replace(Regex("[-_]+"), " ")
      ?.replace(Regex("\\s+"), " ")
      ?.trim()
      ?.split(' ')
      ?.take(6)
      ?.joinToString(" ") { word ->
        word.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.US) else it.toString() }
      }
      ?.take(120)
      .orEmpty()

  val inferredTitle = if (bestSlug.isNotBlank()) bestSlug else "$inferredBrand Featured Product"

  val lowerCombined = "$host ${uri.path.orEmpty()}".lowercase(Locale.US)
  val inferredCategory =
    when {
      lowerCombined.contains("audio") ||
        lowerCombined.contains("headphone") ||
        lowerCombined.contains("speaker") ||
        lowerCombined.contains("mic") -> ProductCategory.AUDIO
      lowerCombined.contains("desk") ||
        lowerCombined.contains("chair") ||
        lowerCombined.contains("lamp") ||
        lowerCombined.contains("stand") -> ProductCategory.WORKSPACE
      lowerCombined.contains("health") ||
        lowerCombined.contains("watch") ||
        lowerCombined.contains("fitness") ||
        lowerCombined.contains("sleep") -> ProductCategory.WELLNESS
      lowerCombined.contains("home") ||
        lowerCombined.contains("coffee") ||
        lowerCombined.contains("kitchen") -> ProductCategory.HOME
      else -> ProductCategory.TECH
    }

  return ParsedUrlDraft(
    normalizedUrl = withScheme.take(500),
    inferredBrand = inferredBrand.ifBlank { "Partner" },
    inferredTitle = inferredTitle,
    inferredCategory = inferredCategory,
  )
}
