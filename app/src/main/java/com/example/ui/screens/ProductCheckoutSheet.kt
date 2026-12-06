package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AffiliateProduct
import com.example.data.model.AffiliateTransaction
import com.example.data.model.formatCommissionPercent
import com.example.data.model.formatCurrencyCents
import com.example.ui.components.ProductVisualBadge
import com.example.ui.theme.JetBrainsMonoFamily
import kotlin.math.roundToLong

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProductCheckoutSheet(
  product: AffiliateProduct,
  isBusy: Boolean,
  onDismiss: () -> Unit,
  onLaunchPartnerLink: (AffiliateProduct) -> Unit,
  onCompletePayment: (product: AffiliateProduct, quantity: Int, buyerLabel: String, onDone: (AffiliateTransaction) -> Unit) -> Unit,
  onCopiedLink: () -> Unit,
) {
  BackHandler(onBack = onDismiss)

  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val clipboardManager = LocalClipboardManager.current
  var quantity by remember(product.id) { mutableIntStateOf(1) }
  var buyerLabel by remember(product.id) { mutableStateOf("In-Store Checkout") }
  var completedTx by remember(product.id) { mutableStateOf<AffiliateTransaction?>(null) }

  val grossCents = product.priceCents * quantity.toLong()
  val profitCents = ((grossCents * product.commissionBps) / 10_000.0).roundToLong()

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
    ) {
      val receipt = completedTx
      if (receipt != null) {
        OrderSuccessReceipt(
          transaction = receipt,
          product = product,
          onDone = onDismiss,
          onLaunchPartnerLink = { onLaunchPartnerLink(product) },
        )
      } else {
        Row(verticalAlignment = Alignment.CenterVertically) {
          ProductVisualBadge(
            category = product.parsedCategory,
            brand = product.brand,
            modifier = Modifier.size(72.dp),
          )
          Spacer(modifier = Modifier.width(14.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = product.brand.uppercase(),
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.primary,
              fontWeight = FontWeight.Bold,
            )
            Text(
              text = product.title,
              style = MaterialTheme.typography.titleLarge,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = "${formatCurrencyCents(product.priceCents)} each",
              style = MaterialTheme.typography.titleSmall,
              fontFamily = JetBrainsMonoFamily,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        if (product.description.isNotBlank()) {
          Spacer(modifier = Modifier.height(12.dp))
          Text(
            text = product.description,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Embedded Affiliate Link Card
        Surface(
          color = MaterialTheme.colorScheme.surfaceVariant,
          shape = MaterialTheme.shapes.medium,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "EMBEDDED AFFILIATE LINK",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Bold,
              )
              Text(
                text = product.trackedUrl,
                style = MaterialTheme.typography.bodySmall,
                fontFamily = JetBrainsMonoFamily,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            IconButton(
              onClick = {
                clipboardManager.setText(AnnotatedString(product.trackedUrl))
                onCopiedLink()
              },
              modifier = Modifier.size(48.dp),
            ) {
              Icon(Icons.Filled.ContentCopy, contentDescription = "Copy affiliate link")
            }
            IconButton(
              onClick = { onLaunchPartnerLink(product) },
              modifier = Modifier.size(48.dp),
            ) {
              Icon(
                Icons.AutoMirrored.Filled.OpenInNew,
                contentDescription = "Open external partner link",
              )
            }
          }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Quantity & Buyer Reference
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "Order Quantity",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Row(verticalAlignment = Alignment.CenterVertically) {
            FilledTonalIconButton(
              onClick = { if (quantity > 1) quantity-- },
              enabled = quantity > 1 && !isBusy,
              modifier = Modifier.size(48.dp),
            ) {
              Icon(Icons.Filled.Remove, contentDescription = "Decrease quantity")
            }
            Text(
              text = quantity.toString(),
              style = MaterialTheme.typography.titleMedium,
              fontFamily = JetBrainsMonoFamily,
              fontWeight = FontWeight.Bold,
              modifier = Modifier.padding(horizontal = 14.dp),
            )
            FilledTonalIconButton(
              onClick = { if (quantity < 99) quantity++ },
              enabled = quantity < 99 && !isBusy,
              modifier = Modifier.size(48.dp),
            ) {
              Icon(Icons.Filled.Add, contentDescription = "Increase quantity")
            }
          }
        }

        Spacer(modifier = Modifier.height(10.dp))

        OutlinedTextField(
          value = buyerLabel,
          onValueChange = { if (it.length <= 80) buyerLabel = it },
          label = { Text("Customer / Order Note") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
          shape = MaterialTheme.shapes.small,
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Transparent Profit & Payout Breakdown Card
        Card(
          colors =
            CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
          shape = MaterialTheme.shapes.medium,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(14.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text(
                text = "Order Subtotal ($quantity × ${formatCurrencyCents(product.priceCents)})",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
              )
              Text(
                text = formatCurrencyCents(grossCents),
                style = MaterialTheme.typography.bodyMedium,
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
              )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text(
                text = "Partner Commission Rate",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
              )
              Text(
                text = formatCommissionPercent(product.commissionBps),
                style = MaterialTheme.typography.bodyMedium,
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
              )
            }
            HorizontalDivider(
              modifier = Modifier.padding(vertical = 8.dp),
              color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.18f),
            )
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "Your Store Profit Earned",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
              )
              Text(
                text = "+${formatCurrencyCents(profitCents)}",
                style = MaterialTheme.typography.titleLarge,
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
              )
            }
          }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Button(
          onClick = {
            onCompletePayment(product, quantity, buyerLabel) { tx ->
              completedTx = tx
            }
          },
          enabled = !isBusy,
          modifier = Modifier.fillMaxWidth().height(54.dp).testTag("confirm_pay_order_button"),
          shape = MaterialTheme.shapes.medium,
          colors =
            ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.primary,
              contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
        ) {
          if (isBusy) {
            CircularProgressIndicator(
              modifier = Modifier.size(22.dp),
              color = MaterialTheme.colorScheme.onPrimary,
              strokeWidth = 2.5.dp,
            )
          } else {
            Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = "Pay ${formatCurrencyCents(grossCents)} & Complete Order",
              style = MaterialTheme.typography.labelLarge,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun OrderSuccessReceipt(
  transaction: AffiliateTransaction,
  product: AffiliateProduct,
  onDone: () -> Unit,
  onLaunchPartnerLink: () -> Unit,
) {
  Column(
    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Icon(
      imageVector = Icons.Filled.CheckCircle,
      contentDescription = "Order completed",
      tint = MaterialTheme.colorScheme.primary,
      modifier = Modifier.size(56.dp),
    )
    Spacer(modifier = Modifier.height(10.dp))
    Text(
      text = "Transaction Completed!",
      style = MaterialTheme.typography.headlineSmall,
      color = MaterialTheme.colorScheme.onSurface,
    )
    Spacer(modifier = Modifier.height(4.dp))
    Text(
      text = "${transaction.quantity} × ${transaction.productTitle}",
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(modifier = Modifier.height(16.dp))

    Surface(
      color = MaterialTheme.colorScheme.tertiaryContainer,
      shape = MaterialTheme.shapes.medium,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(
        modifier = Modifier.padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Text(
          text = "AFFILIATE PROFIT CREDITED",
          style = MaterialTheme.typography.labelSmall,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onTertiaryContainer,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
          text = "+${formatCurrencyCents(transaction.profitCents)}",
          style = MaterialTheme.typography.displaySmall,
          fontFamily = JetBrainsMonoFamily,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onTertiaryContainer,
        )
        Text(
          text =
            "${formatCommissionPercent(transaction.commissionBps)} of ${formatCurrencyCents(transaction.grossAmountCents)} order",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onTertiaryContainer,
        )
      }
    }

    Spacer(modifier = Modifier.height(18.dp))
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      OutlinedButton(
        onClick = { onLaunchPartnerLink() },
        modifier = Modifier.weight(1f).height(48.dp),
        shape = MaterialTheme.shapes.small,
      ) {
        Icon(
          Icons.AutoMirrored.Filled.OpenInNew,
          contentDescription = null,
          modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text("Partner Site")
      }
      Button(
        onClick = onDone,
        modifier = Modifier.weight(1f).height(48.dp).testTag("receipt_done_button"),
        shape = MaterialTheme.shapes.small,
      ) {
        Text("Done")
      }
    }
  }
}
