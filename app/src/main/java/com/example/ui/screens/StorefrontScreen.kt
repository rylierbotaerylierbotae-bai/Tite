package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AddLink
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AffiliateProduct
import com.example.data.model.ProductCategory
import com.example.data.model.StoreMetrics
import com.example.data.model.formatCommissionPercent
import com.example.data.model.formatCurrencyCents
import com.example.ui.components.CommissionChip
import com.example.ui.components.ProductVisualBadge
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.viewmodel.UiState

@Composable
fun StorefrontScreen(
  productsState: UiState<List<AffiliateProduct>>,
  metrics: StoreMetrics,
  selectedCategory: ProductCategory?,
  searchQuery: String,
  showProfitBadges: Boolean,
  isBusy: Boolean,
  onSelectCategory: (ProductCategory?) -> Unit,
  onSearchChange: (String) -> Unit,
  onOpenProductCheckout: (AffiliateProduct) -> Unit,
  onLaunchPartnerLink: (AffiliateProduct) -> Unit,
  onGoToGrabProducts: () -> Unit,
  onImportStarterCatalog: () -> Unit,
  modifier: Modifier = Modifier,
) {
  when (productsState) {
    UiState.Loading -> {
      Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
      }
    }
    is UiState.Error -> {
      Box(modifier = modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
        ) {
          Column(modifier = Modifier.padding(20.dp)) {
            Text(
              text = "Could not load storefront",
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onErrorContainer,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
              text = productsState.message,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onErrorContainer,
            )
          }
        }
      }
    }
    is UiState.Success -> {
      val activeProducts = productsState.data.filter { it.active }
      val filteredProducts =
        activeProducts.filter { item ->
          val matchesCat = selectedCategory == null || item.parsedCategory == selectedCategory
          val q = searchQuery.trim()
          val matchesQuery =
            q.isEmpty() ||
              item.title.contains(q, ignoreCase = true) ||
              item.brand.contains(q, ignoreCase = true) ||
              item.description.contains(q, ignoreCase = true)
          matchesCat && matchesQuery
        }

      BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWide = maxWidth >= 680.dp
        val rows = if (isWide) filteredProducts.chunked(2) else filteredProducts.map { listOf(it) }

        LazyColumn(
          modifier = Modifier.fillMaxSize(),
          contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
          verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          item {
            StorefrontHeroBanner(metrics = metrics)
          }

          item {
            OutlinedTextField(
              value = searchQuery,
              onValueChange = onSearchChange,
              modifier = Modifier.fillMaxWidth().testTag("storefront_search_input"),
              placeholder = { Text("Search sponsor products or brands...") },
              leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
              trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                  IconButton(onClick = { onSearchChange("") }) {
                    Icon(Icons.Filled.Close, contentDescription = "Clear search")
                  }
                }
              },
              singleLine = true,
              shape = MaterialTheme.shapes.medium,
            )
          }

          item {
            Row(
              modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              FilterChip(
                selected = selectedCategory == null,
                onClick = { onSelectCategory(null) },
                label = { Text("All (${activeProducts.size})") },
              )
              ProductCategory.entries.forEach { category ->
                val count = activeProducts.count { it.parsedCategory == category }
                if (count > 0 || selectedCategory == category) {
                  FilterChip(
                    selected = selectedCategory == category,
                    onClick = {
                      onSelectCategory(if (selectedCategory == category) null else category)
                    },
                    label = { Text("${category.displayName} ($count)") },
                  )
                }
              }
            }
          }

          if (activeProducts.isEmpty()) {
            item {
              EmptyStorefrontCard(
                isBusy = isBusy,
                onGoToGrabProducts = onGoToGrabProducts,
                onImportStarterCatalog = onImportStarterCatalog,
              )
            }
          } else if (filteredProducts.isEmpty()) {
            item {
              Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth(),
              ) {
                Column(
                  modifier = Modifier.padding(24.dp),
                  horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                  Text(
                    text = "No matching sponsor products",
                    style = MaterialTheme.typography.titleMedium,
                  )
                  Spacer(modifier = Modifier.height(6.dp))
                  Text(
                    text = "Try clearing your search or choosing another category.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }
          } else {
            items(rows, key = { row -> row.joinToString("-") { it.id } }) { rowItems ->
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                rowItems.forEach { product ->
                  StorefrontProductCard(
                    product = product,
                    showProfitBadges = showProfitBadges,
                    onOpenCheckout = { onOpenProductCheckout(product) },
                    onLaunchPartnerLink = { onLaunchPartnerLink(product) },
                    modifier = Modifier.weight(1f),
                  )
                }
                if (isWide && rowItems.size == 1) {
                  Spacer(modifier = Modifier.weight(1f))
                }
              }
            }
          }

          item {
            Spacer(modifier = Modifier.height(12.dp))
          }
        }
      }
    }
  }
}

@Composable
private fun StorefrontHeroBanner(metrics: StoreMetrics) {
  Card(
    shape = MaterialTheme.shapes.large,
    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Box(modifier = Modifier.fillMaxWidth().height(176.dp)) {
      Image(
        painter = painterResource(id = R.drawable.img_store_hero),
        contentDescription = stringResource(R.string.cd_hero_banner),
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
      )
      Box(
        modifier =
          Modifier.fillMaxSize()
            .background(
              Brush.verticalGradient(
                colors = listOf(Color(0x440E1116), Color(0xDD0E1116))
              )
            )
            .padding(18.dp),
      ) {
        Row(
          modifier = Modifier.align(Alignment.TopStart),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Surface(
            color = Color(0xCC0D7C5F),
            shape = MaterialTheme.shapes.extraSmall,
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector = Icons.Filled.Verified,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(14.dp),
              )
              Spacer(modifier = Modifier.width(4.dp))
              Text(
                text = "CURATED PARTNER STORE",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                fontWeight = FontWeight.Bold,
              )
            }
          }
        }

        Column(modifier = Modifier.align(Alignment.BottomStart)) {
          Text(
            text = "Shop Sponsor Favorites",
            style = MaterialTheme.typography.headlineMedium,
            color = Color.White,
          )
          Spacer(modifier = Modifier.height(4.dp))
          Text(
            text = stringResource(R.string.affiliate_disclosure),
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFFDCE4EE),
          )
          Spacer(modifier = Modifier.height(8.dp))
          Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
              text = "${metrics.activeProductCount} Live Picks",
              style = MaterialTheme.typography.labelMedium,
              fontFamily = JetBrainsMonoFamily,
              color = Color(0xFFA7F3D0),
            )
            Text(
              text = "${metrics.transactionCount} Orders • ${formatCurrencyCents(metrics.totalProfitCents)} Earned",
              style = MaterialTheme.typography.labelMedium,
              fontFamily = JetBrainsMonoFamily,
              color = Color(0xFFFCD34D),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun StorefrontProductCard(
  product: AffiliateProduct,
  showProfitBadges: Boolean,
  onOpenCheckout: () -> Unit,
  onLaunchPartnerLink: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Card(
    shape = MaterialTheme.shapes.large,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    modifier =
      modifier
        .fillMaxWidth()
        .clickable(onClick = onOpenCheckout)
        .testTag("store_product_card_${product.id}"),
  ) {
    Column(modifier = Modifier.padding(14.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
      ) {
        ProductVisualBadge(
          category = product.parsedCategory,
          brand = product.brand,
          modifier = Modifier.size(76.dp),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = product.brand.uppercase(),
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.primary,
              fontWeight = FontWeight.Bold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f),
            )
            Text(
              text = formatCurrencyCents(product.priceCents),
              style = MaterialTheme.typography.titleMedium,
              fontFamily = JetBrainsMonoFamily,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onSurface,
            )
          }
          Spacer(modifier = Modifier.height(3.dp))
          Text(
            text = product.title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
          if (product.description.isNotBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
              text = product.description,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }

      if (showProfitBadges) {
        Spacer(modifier = Modifier.height(10.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          CommissionChip(
            commissionText = "${formatCommissionPercent(product.commissionBps)} Comm.",
            profitText = "+${formatCurrencyCents(product.profitPerUnitCents)}",
          )
          Text(
            text = "${product.clicks} clicks • ${product.conversions} sold",
            style = MaterialTheme.typography.labelSmall,
            fontFamily = JetBrainsMonoFamily,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      Spacer(modifier = Modifier.height(12.dp))
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Button(
          onClick = onOpenCheckout,
          modifier = Modifier.weight(1f).height(48.dp).testTag("buy_product_button"),
          shape = MaterialTheme.shapes.small,
          colors =
            ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.primary,
              contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
        ) {
          Icon(
            imageVector = Icons.Filled.ShoppingBag,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text("Buy & Pay")
        }
        OutlinedButton(
          onClick = onLaunchPartnerLink,
          modifier = Modifier.height(48.dp).testTag("partner_link_button"),
          shape = MaterialTheme.shapes.small,
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
            contentDescription = "Open affiliate partner link",
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(4.dp))
          Text("Link")
        }
      }
    }
  }
}

@Composable
private fun EmptyStorefrontCard(
  isBusy: Boolean,
  onGoToGrabProducts: () -> Unit,
  onImportStarterCatalog: () -> Unit,
) {
  Card(
    shape = MaterialTheme.shapes.large,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.padding(20.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Image(
        painter = painterResource(id = R.drawable.img_empty_catalog),
        contentDescription = stringResource(R.string.cd_empty_catalog),
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxWidth().height(160.dp).clip(MaterialTheme.shapes.medium),
      )
      Spacer(modifier = Modifier.height(16.dp))
      Text(
        text = "Your Sponsor Storefront is Ready",
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Spacer(modifier = Modifier.height(6.dp))
      Text(
        text =
          "Grab products from any sponsor URL, embed your affiliate referral link, and earn a percentage commission on every transaction.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Spacer(modifier = Modifier.height(16.dp))
      Button(
        onClick = onGoToGrabProducts,
        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("empty_grab_product_button"),
        shape = MaterialTheme.shapes.small,
      ) {
        Icon(Icons.Filled.AddLink, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text("Grab Your First Affiliate Product")
      }
      Spacer(modifier = Modifier.height(8.dp))
      OutlinedButton(
        onClick = onImportStarterCatalog,
        enabled = !isBusy,
        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("load_starter_pack_button"),
        shape = MaterialTheme.shapes.small,
      ) {
        if (isBusy) {
          CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
        } else {
          Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(8.dp))
          Text("Load Starter Sponsor Pack (4 Items)")
        }
      }
    }
  }
}
