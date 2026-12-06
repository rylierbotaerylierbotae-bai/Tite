package com.example

import com.example.data.model.AffiliateProduct
import com.example.data.model.ProductCategory
import com.example.data.model.buildTrackedAffiliateUrl
import com.example.data.model.formatCommissionPercent
import com.example.data.model.formatCurrencyCents
import com.example.data.model.parseProductDraftFromUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class AffiliateModelsTest {

  @Test
  fun trackedUrlAppendsReferralTagSafely() {
    assertEquals(
      "https://keychron.com/products/q1-pro?ref=sponsorcart",
      buildTrackedAffiliateUrl("https://keychron.com/products/q1-pro", "sponsorcart"),
    )
    assertEquals(
      "https://keychron.com/products/q1-pro?color=black&ref=sponsorcart",
      buildTrackedAffiliateUrl("https://keychron.com/products/q1-pro?color=black", "sponsorcart"),
    )
    assertEquals(
      "https://keychron.com/products/q1-pro?ref=existing",
      buildTrackedAffiliateUrl("https://keychron.com/products/q1-pro?ref=existing", "sponsorcart"),
    )
  }

  @Test
  fun parseProductDraftExtractsBrandTitleAndCategory() {
    val draft =
      parseProductDraftFromUrl("https://www.sony.com/audio/wh-1000xm5-wireless-headphones")
    assertNotNull(draft)
    assertEquals("Sony", draft!!.inferredBrand)
    assertEquals(ProductCategory.AUDIO, draft.inferredCategory)
    assertEquals("Wh 1000xm5 Wireless Headphones", draft.inferredTitle)

    assertNull(parseProductDraftFromUrl("not-a-valid-host"))
  }

  @Test
  fun profitCalculationAndFormattingAreExact() {
    val product =
      AffiliateProduct(
        id = "prod_1",
        priceCents = 19900L,
        commissionBps = 1200L,
      )
    assertEquals(2388L, product.profitPerUnitCents)
    assertEquals("$199.00", formatCurrencyCents(product.priceCents))
    assertEquals("12%", formatCommissionPercent(product.commissionBps))
    assertEquals("12.5%", formatCommissionPercent(1250L))
  }
}
