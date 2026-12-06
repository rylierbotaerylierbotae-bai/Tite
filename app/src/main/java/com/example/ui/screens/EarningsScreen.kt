package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AffiliateProduct
import com.example.data.model.AffiliateTransaction
import com.example.data.model.StoreMetrics
import com.example.data.model.formatCommissionPercent
import com.example.data.model.formatCurrencyCents
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.viewmodel.UiState
import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun EarningsScreen(
  productsState: UiState<List<AffiliateProduct>>,
  transactionsState: UiState<List<AffiliateTransaction>>,
  metrics: StoreMetrics,
  onDeleteTransaction: (AffiliateTransaction) -> Unit,
  modifier: Modifier = Modifier,
) {
  val dateFormatter = remember { SimpleDateFormat("MMM d, h:mm a", Locale.US) }

  when (transactionsState) {
    UiState.Loading -> {
      Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
      }
    }
    is UiState.Error -> {
      Box(modifier = modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Text(text = transactionsState.message, color = MaterialTheme.colorScheme.error)
      }
    }
    is UiState.Success -> {
      val transactions = transactionsState.data
      val products = (productsState as? UiState.Success)?.data.orEmpty()
      val topProducts =
        products.filter { it.totalProfitCents > 0L }.sortedByDescending { it.totalProfitCents }.take(5)
      val maxProductProfit = topProducts.maxOfOrNull { it.totalProfitCents }?.coerceAtLeast(1L) ?: 1L

      LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        item {
          EarningsHeroCard(metrics = metrics)
        }

        if (topProducts.isNotEmpty()) {
          item {
            Card(
              shape = MaterialTheme.shapes.large,
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                  Icon(
                    Icons.AutoMirrored.Filled.TrendingUp,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                  )
                  Spacer(modifier = Modifier.width(8.dp))
                  Text(
                    text = "Top Earning Sponsor Products",
                    style = MaterialTheme.typography.titleMedium,
                  )
                }
                Spacer(modifier = Modifier.height(12.dp))
                topProducts.forEachIndexed { idx, prod ->
                  if (idx > 0) Spacer(modifier = Modifier.height(10.dp))
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                  ) {
                    Text(
                      text = prod.title,
                      style = MaterialTheme.typography.bodyMedium,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                      modifier = Modifier.weight(1f),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                      text = "+${formatCurrencyCents(prod.totalProfitCents)}",
                      style = MaterialTheme.typography.bodyMedium,
                      fontFamily = JetBrainsMonoFamily,
                      fontWeight = FontWeight.Bold,
                      color = MaterialTheme.colorScheme.primary,
                    )
                  }
                  Spacer(modifier = Modifier.height(4.dp))
                  LinearProgressIndicator(
                    progress = {
                      (prod.totalProfitCents.toFloat() / maxProductProfit.toFloat()).coerceIn(0.05f, 1f)
                    },
                    modifier = Modifier.fillMaxWidth().height(7.dp).clip(MaterialTheme.shapes.extraSmall),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                  )
                }
              }
            }
          }
        }

        item {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "Completed Transactions (${transactions.size})",
              style = MaterialTheme.typography.titleMedium,
            )
            Text(
              text = "Avg ${formatCommissionPercent(metrics.avgCommissionBps)}",
              style = MaterialTheme.typography.labelMedium,
              fontFamily = JetBrainsMonoFamily,
              color = MaterialTheme.colorScheme.tertiary,
            )
          }
        }

        if (transactions.isEmpty()) {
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
                Icon(
                  Icons.AutoMirrored.Filled.ReceiptLong,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.size(36.dp),
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                  text = "No completed orders yet",
                  style = MaterialTheme.typography.titleMedium,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                  text =
                    "Complete a checkout in your Storefront tab to see your affiliate commission profit appear here.",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        } else {
          items(transactions, key = { it.id }) { tx ->
            TransactionLedgerCard(
              transaction = tx,
              formattedDate = dateFormatter.format((tx.createdAt ?: Timestamp.now()).toDate()),
              onDelete = { onDeleteTransaction(tx) },
            )
          }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
      }
    }
  }
}

@Composable
private fun EarningsHeroCard(metrics: StoreMetrics) {
  Card(
    shape = MaterialTheme.shapes.large,
    modifier = Modifier.fillMaxWidth().testTag("earnings_hero_card"),
  ) {
    Box(
      modifier =
        Modifier.fillMaxWidth()
          .background(
            Brush.linearGradient(
              colors = listOf(Color(0xFF0A5C46), Color(0xFF111318))
            )
          )
          .padding(20.dp)
    ) {
      Column {
        Text(
          text = "NET AFFILIATE PROFIT EARNED",
          style = MaterialTheme.typography.labelSmall,
          fontWeight = FontWeight.Bold,
          color = Color(0xFFA7F3D0),
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
          text = formatCurrencyCents(metrics.totalProfitCents),
          style = MaterialTheme.typography.displaySmall,
          fontFamily = JetBrainsMonoFamily,
          fontWeight = FontWeight.Bold,
          color = Color.White,
        )
        Spacer(modifier = Modifier.height(16.dp))
        HorizontalDivider(color = Color(0x33FFFFFF))
        Spacer(modifier = Modifier.height(14.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          MetricColumn(
            label = "Gross Sales",
            value = formatCurrencyCents(metrics.totalSalesCents),
          )
          MetricColumn(
            label = "Orders",
            value = metrics.transactionCount.toString(),
          )
          MetricColumn(
            label = "Clicks",
            value = metrics.totalClicks.toString(),
          )
          MetricColumn(
            label = "Conv. Rate",
            value = String.format(Locale.US, "%.1f%%", metrics.conversionRatePercent),
          )
        }
      }
    }
  }
}

@Composable
private fun MetricColumn(label: String, value: String) {
  Column {
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = Color(0xFFCBD5E1),
    )
    Text(
      text = value,
      style = MaterialTheme.typography.titleMedium,
      fontFamily = JetBrainsMonoFamily,
      fontWeight = FontWeight.Bold,
      color = Color.White,
    )
  }
}

@Composable
private fun TransactionLedgerCard(
  transaction: AffiliateTransaction,
  formattedDate: String,
  onDelete: () -> Unit,
) {
  Card(
    shape = MaterialTheme.shapes.medium,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    modifier = Modifier.fillMaxWidth().testTag("transaction_card_${transaction.id}"),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = transaction.productTitle,
          style = MaterialTheme.typography.titleSmall,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text =
            "${transaction.brand} • ${transaction.quantity}× • ${transaction.buyerLabel}",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text =
            "$formattedDate • Order ${formatCurrencyCents(transaction.grossAmountCents)} @ ${formatCommissionPercent(transaction.commissionBps)}",
          style = MaterialTheme.typography.labelSmall,
          fontFamily = JetBrainsMonoFamily,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      Spacer(modifier = Modifier.width(8.dp))
      Column(horizontalAlignment = Alignment.End) {
        Text(
          text = "+${formatCurrencyCents(transaction.profitCents)}",
          style = MaterialTheme.typography.titleMedium,
          fontFamily = JetBrainsMonoFamily,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.primary,
        )
        Surface(
          color = MaterialTheme.colorScheme.primaryContainer,
          shape = MaterialTheme.shapes.extraSmall,
        ) {
          Text(
            text = transaction.status,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
          )
        }
      }
      IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
        Icon(
          Icons.Filled.DeleteOutline,
          contentDescription = "Delete transaction",
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}
