package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddLink
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AffiliateProduct
import com.example.data.model.ProductCategory
import com.example.data.model.buildTrackedAffiliateUrl
import com.example.data.model.formatCommissionPercent
import com.example.data.model.formatCurrencyCents
import com.example.data.model.parseProductDraftFromUrl
import com.example.ui.components.CommissionChip
import com.example.ui.components.ProductVisualBadge
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.viewmodel.UiState
import kotlin.math.roundToInt
import kotlin.math.roundToLong

@Composable
fun CatalogScreen(
  productsState: UiState<List<AffiliateProduct>>,
  isBusy: Boolean,
  onOpenGrabProductSheet: (AffiliateProduct?) -> Unit,
  onToggleActive: (AffiliateProduct) -> Unit,
  onDeleteProduct: (AffiliateProduct) -> Unit,
  onImportStarterCatalog: () -> Unit,
  onCopiedLink: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val clipboardManager = LocalClipboardManager.current
  var pendingDelete by remember { mutableStateOf<AffiliateProduct?>(null) }

  pendingDelete?.let { target ->
    AlertDialog(
      onDismissRequest = { pendingDelete = null },
      title = { Text("Remove Sponsor Product?") },
      text = {
        Text(
          "Remove \"${target.title}\" from your storefront catalog? Past completed transactions remain in your earnings ledger."
        )
      },
      confirmButton = {
        Button(
          onClick = {
            onDeleteProduct(target)
            pendingDelete = null
          }
        ) {
          Text("Remove")
        }
      },
      dismissButton = {
        TextButton(onClick = { pendingDelete = null }) { Text("Cancel") }
      },
    )
  }

  when (productsState) {
    UiState.Loading -> {
      Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
      }
    }
    is UiState.Error -> {
      Box(modifier = modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Text(text = productsState.message, color = MaterialTheme.colorScheme.error)
      }
    }
    is UiState.Success -> {
      val products = productsState.data
      LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        item {
          Card(
            colors =
              CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
            shape = MaterialTheme.shapes.large,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(modifier = Modifier.padding(18.dp)) {
              Text(
                text = "Grab Other Products & Embed Links",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
              )
              Spacer(modifier = Modifier.height(6.dp))
              Text(
                text =
                  "Paste any partner URL, set your commission %, and publish directly to your storefront UI.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
              )
              Spacer(modifier = Modifier.height(14.dp))
              Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                  onClick = { onOpenGrabProductSheet(null) },
                  modifier =
                    Modifier.weight(1f).height(48.dp).testTag("grab_new_product_button"),
                  shape = MaterialTheme.shapes.small,
                ) {
                  Icon(
                    Icons.Filled.AddLink,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                  )
                  Spacer(modifier = Modifier.width(6.dp))
                  Text("Grab Product")
                }
                if (products.isEmpty()) {
                  OutlinedButton(
                    onClick = onImportStarterCatalog,
                    enabled = !isBusy,
                    modifier = Modifier.height(48.dp),
                    shape = MaterialTheme.shapes.small,
                  ) {
                    Text("Load Samples")
                  }
                }
              }
            }
          }
        }

        item {
          Row(
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "Managed Sponsor Links (${products.size})",
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
              text = "${products.count { it.active }} live",
              style = MaterialTheme.typography.labelMedium,
              fontFamily = JetBrainsMonoFamily,
              color = MaterialTheme.colorScheme.primary,
            )
          }
        }

        if (products.isEmpty()) {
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
                  text = "No affiliate products yet",
                  style = MaterialTheme.typography.titleMedium,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                  text = "Tap \"Grab Product\" above to embed your first sponsor link.",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        } else {
          items(products, key = { it.id }) { product ->
            CatalogProductRowCard(
              product = product,
              onToggleActive = { onToggleActive(product) },
              onEdit = { onOpenGrabProductSheet(product) },
              onCopyLink = {
                clipboardManager.setText(AnnotatedString(product.trackedUrl))
                onCopiedLink()
              },
              onDelete = { pendingDelete = product },
            )
          }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
      }
    }
  }
}

@Composable
private fun CatalogProductRowCard(
  product: AffiliateProduct,
  onToggleActive: () -> Unit,
  onEdit: () -> Unit,
  onCopyLink: () -> Unit,
  onDelete: () -> Unit,
) {
  Card(
    shape = MaterialTheme.shapes.medium,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    modifier = Modifier.fillMaxWidth().testTag("catalog_item_${product.id}"),
  ) {
    Column(modifier = Modifier.padding(14.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        ProductVisualBadge(
          category = product.parsedCategory,
          brand = product.brand,
          modifier = Modifier.size(60.dp),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = product.title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = "${product.brand} • ${formatCurrencyCents(product.priceCents)}",
            style = MaterialTheme.typography.bodySmall,
            fontFamily = JetBrainsMonoFamily,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Spacer(modifier = Modifier.height(4.dp))
          CommissionChip(
            commissionText = formatCommissionPercent(product.commissionBps),
            profitText = "+${formatCurrencyCents(product.profitPerUnitCents)}",
          )
        }
        Switch(
          checked = product.active,
          onCheckedChange = { onToggleActive() },
          modifier = Modifier.testTag("toggle_active_${product.id}"),
        )
      }

      Spacer(modifier = Modifier.height(10.dp))
      Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = MaterialTheme.shapes.extraSmall,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(
          text = product.trackedUrl,
          style = MaterialTheme.typography.bodySmall,
          fontFamily = JetBrainsMonoFamily,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
        )
      }

      Spacer(modifier = Modifier.height(8.dp))
      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
      Row(
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text =
            "${product.clicks} clicks • ${product.conversions} sold • ${formatCurrencyCents(product.totalProfitCents)} profit",
          style = MaterialTheme.typography.labelSmall,
          fontFamily = JetBrainsMonoFamily,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.weight(1f),
        )
        Row {
          IconButton(onClick = onCopyLink, modifier = Modifier.size(48.dp)) {
            Icon(Icons.Filled.ContentCopy, contentDescription = "Copy tracked link")
          }
          IconButton(onClick = onEdit, modifier = Modifier.size(48.dp)) {
            Icon(Icons.Filled.Edit, contentDescription = "Edit affiliate product")
          }
          IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
            Icon(
              Icons.Filled.DeleteOutline,
              contentDescription = "Remove product",
              tint = MaterialTheme.colorScheme.error,
            )
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GrabProductSheet(
  editingProduct: AffiliateProduct?,
  isBusy: Boolean,
  onDismiss: () -> Unit,
  onSaveProduct: (
    title: String,
    brand: String,
    description: String,
    category: ProductCategory,
    affiliateUrl: String,
    affiliateTag: String,
    priceCents: Long,
    commissionBps: Long,
    active: Boolean,
  ) -> Unit,
) {
  BackHandler(onBack = onDismiss)

  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var urlInput by remember(editingProduct?.id) { mutableStateOf(editingProduct?.affiliateUrl.orEmpty()) }
  var titleInput by remember(editingProduct?.id) { mutableStateOf(editingProduct?.title.orEmpty()) }
  var brandInput by remember(editingProduct?.id) { mutableStateOf(editingProduct?.brand.orEmpty()) }
  var descInput by remember(editingProduct?.id) { mutableStateOf(editingProduct?.description.orEmpty()) }
  var tagInput by remember(editingProduct?.id) {
    mutableStateOf(editingProduct?.affiliateTag?.ifBlank { "sponsorcart" } ?: "sponsorcart")
  }
  var priceInput by remember(editingProduct?.id) {
    mutableStateOf(
      if (editingProduct != null && editingProduct.priceCents > 0L) {
        String.format("%.2f", editingProduct.priceCents / 100.0)
      } else {
        ""
      }
    )
  }
  var category by remember(editingProduct?.id) {
    mutableStateOf(editingProduct?.parsedCategory ?: ProductCategory.TECH)
  }
  var commissionPercentFloat by remember(editingProduct?.id) {
    mutableFloatStateOf(((editingProduct?.commissionBps ?: 1200L) / 100f).coerceIn(1f, 50f))
  }
  var activeState by remember(editingProduct?.id) { mutableStateOf(editingProduct?.active ?: true) }
  var validationError by remember { mutableStateOf<String?>(null) }

  val parsedPriceCents =
    remember(priceInput) {
      priceInput.toDoubleOrNull()?.let { (it * 100.0).roundToLong() } ?: 0L
    }
  val commissionBps = (commissionPercentFloat.roundToInt().coerceIn(1, 80)) * 100L
  val previewProfitCents = ((parsedPriceCents * commissionBps) / 10_000.0).roundToLong()
  val previewTrackedUrl = buildTrackedAffiliateUrl(urlInput, tagInput)

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .navigationBarsPadding()
          .padding(horizontal = 20.dp)
          .padding(bottom = 24.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text(
        text = if (editingProduct == null) "Grab & Embed Product" else "Edit Sponsor Product",
        style = MaterialTheme.typography.headlineSmall,
      )

      OutlinedTextField(
        value = urlInput,
        onValueChange = { if (it.length <= 500) urlInput = it },
        label = { Text("Partner / Product URL") },
        placeholder = { Text("https://partner.com/products/wireless-mouse") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("grab_url_input"),
      )

      OutlinedButton(
        onClick = {
          val draft = parseProductDraftFromUrl(urlInput)
          if (draft == null) {
            validationError = "Enter a valid website URL first (e.g., https://brand.com/item)"
          } else {
            validationError = null
            urlInput = draft.normalizedUrl
            if (brandInput.isBlank()) brandInput = draft.inferredBrand
            if (titleInput.isBlank()) titleInput = draft.inferredTitle
            category = draft.inferredCategory
          }
        },
        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("autofill_url_button"),
        shape = MaterialTheme.shapes.small,
      ) {
        Icon(Icons.Filled.AutoFixHigh, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text("Auto-Fill Brand & Title from URL")
      }

      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = brandInput,
          onValueChange = { if (it.length <= 60) brandInput = it },
          label = { Text("Sponsor Brand") },
          singleLine = true,
          modifier = Modifier.weight(1f).testTag("grab_brand_input"),
        )
        OutlinedTextField(
          value = priceInput,
          onValueChange = { input ->
            if (input.length <= 10 && input.all { it.isDigit() || it == '.' }) {
              priceInput = input
            }
          },
          label = { Text("Price ($)") },
          placeholder = { Text("129.00") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          modifier = Modifier.weight(1f).testTag("grab_price_input"),
        )
      }

      OutlinedTextField(
        value = titleInput,
        onValueChange = { if (it.length <= 120) titleInput = it },
        label = { Text("Product Title") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("grab_title_input"),
      )

      OutlinedTextField(
        value = descInput,
        onValueChange = { if (it.length <= 600) descInput = it },
        label = { Text("Storefront Pitch (optional)") },
        maxLines = 3,
        modifier = Modifier.fillMaxWidth(),
      )

      OutlinedTextField(
        value = tagInput,
        onValueChange = { if (it.length <= 60) tagInput = it },
        label = { Text("Affiliate Referral Tag") },
        placeholder = { Text("sponsorcart-20") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )

      Text(
        text = "Category",
        style = MaterialTheme.typography.labelLarge,
      )
      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        ProductCategory.entries.forEach { cat ->
          FilterChip(
            selected = category == cat,
            onClick = { category = cat },
            label = { Text(cat.displayName) },
          )
        }
      }

      // Commission Rate Slider + Presets
      Column {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "Affiliate Commission Rate",
            style = MaterialTheme.typography.labelLarge,
          )
          Text(
            text = "${commissionPercentFloat.roundToInt()}%",
            style = MaterialTheme.typography.titleMedium,
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
          )
        }
        Slider(
          value = commissionPercentFloat,
          onValueChange = { commissionPercentFloat = it },
          valueRange = 1f..50f,
          steps = 48,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          listOf(8, 12, 15, 20, 25).forEach { preset ->
            FilterChip(
              selected = commissionPercentFloat.roundToInt() == preset,
              onClick = { commissionPercentFloat = preset.toFloat() },
              label = { Text("$preset%") },
            )
          }
        }
      }

      // Live Preview Card
      Surface(
        color = MaterialTheme.colorScheme.tertiaryContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(12.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = "Estimated Profit / Sale",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onTertiaryContainer,
            )
            Text(
              text = "+${formatCurrencyCents(previewProfitCents)}",
              style = MaterialTheme.typography.titleMedium,
              fontFamily = JetBrainsMonoFamily,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onTertiaryContainer,
            )
          }
          if (previewTrackedUrl.isNotBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
              text = previewTrackedUrl,
              style = MaterialTheme.typography.bodySmall,
              fontFamily = JetBrainsMonoFamily,
              color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.8f),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }

      if (validationError != null) {
        Text(
          text = validationError.orEmpty(),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.error,
        )
      }

      Button(
        onClick = {
          val cleanTitle = titleInput.trim()
          val cleanBrand = brandInput.trim()
          val tracked = buildTrackedAffiliateUrl(urlInput, tagInput)
          when {
            cleanTitle.isEmpty() -> validationError = "Please enter a product title."
            cleanBrand.isEmpty() -> validationError = "Please enter the sponsor brand name."
            tracked.length < 8 || !tracked.matches(Regex("^https?://.*")) ->
              validationError = "Please enter a valid http:// or https:// product URL."
            parsedPriceCents <= 0L ->
              validationError = "Please enter a valid product price greater than $0.00."
            else -> {
              validationError = null
              onSaveProduct(
                cleanTitle,
                cleanBrand,
                descInput.trim(),
                category,
                tracked,
                tagInput.trim(),
                parsedPriceCents,
                commissionBps,
                activeState,
              )
            }
          }
        },
        enabled = !isBusy,
        modifier = Modifier.fillMaxWidth().height(54.dp).testTag("save_affiliate_product_button"),
        shape = MaterialTheme.shapes.medium,
      ) {
        if (isBusy) {
          CircularProgressIndicator(
            modifier = Modifier.size(22.dp),
            color = MaterialTheme.colorScheme.onPrimary,
            strokeWidth = 2.5.dp,
          )
        } else {
          Text(
            text = if (editingProduct == null) "Publish to Storefront" else "Save Changes",
            style = MaterialTheme.typography.labelLarge,
          )
        }
      }
    }
  }
}
