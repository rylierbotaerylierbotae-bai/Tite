package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Chair
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.ProductCategory
import com.example.ui.theme.JetBrainsMonoFamily

fun categoryIcon(category: ProductCategory): ImageVector =
  when (category) {
    ProductCategory.TECH -> Icons.Filled.Devices
    ProductCategory.AUDIO -> Icons.Filled.Headphones
    ProductCategory.WORKSPACE -> Icons.Filled.Chair
    ProductCategory.WELLNESS -> Icons.Filled.Favorite
    ProductCategory.HOME -> Icons.Filled.Home
    ProductCategory.OTHER -> Icons.Filled.LocalOffer
  }

@Composable
fun categoryGradient(category: ProductCategory): Brush =
  when (category) {
    ProductCategory.TECH ->
      Brush.linearGradient(listOf(Color(0xFF0D7C5F), Color(0xFF065F46)))
    ProductCategory.AUDIO ->
      Brush.linearGradient(listOf(Color(0xFF1E293B), Color(0xFF334155)))
    ProductCategory.WORKSPACE ->
      Brush.linearGradient(listOf(Color(0xFF92400E), Color(0xFFD97706)))
    ProductCategory.WELLNESS ->
      Brush.linearGradient(listOf(Color(0xFF0F766E), Color(0xFF14B8A6)))
    ProductCategory.HOME ->
      Brush.linearGradient(listOf(Color(0xFF7C2D12), Color(0xFFEA580C)))
    ProductCategory.OTHER ->
      Brush.linearGradient(listOf(Color(0xFF312E81), Color(0xFF4F46E5)))
  }

@Composable
fun ProductVisualBadge(
  category: ProductCategory,
  brand: String,
  modifier: Modifier = Modifier,
) {
  Box(
    modifier = modifier.clip(MaterialTheme.shapes.medium).background(categoryGradient(category)),
    contentAlignment = Alignment.Center,
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
      modifier = Modifier.padding(10.dp),
    ) {
      Box(
        modifier = Modifier.size(38.dp).clip(CircleShape).background(Color(0x2EFFFFFF)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = categoryIcon(category),
          contentDescription = category.displayName,
          tint = Color.White,
          modifier = Modifier.size(20.dp),
        )
      }
      Spacer(modifier = Modifier.size(4.dp))
      Text(
        text = brand.uppercase().take(10),
        style = MaterialTheme.typography.labelSmall,
        color = Color(0xE6FFFFFF),
        fontWeight = FontWeight.Bold,
        maxLines = 1,
      )
    }
  }
}

@Composable
fun CommissionChip(
  commissionText: String,
  profitText: String,
  modifier: Modifier = Modifier,
) {
  Surface(
    color = MaterialTheme.colorScheme.tertiaryContainer,
    shape = MaterialTheme.shapes.extraSmall,
    modifier = modifier,
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = commissionText,
        style = MaterialTheme.typography.labelSmall,
        fontFamily = JetBrainsMonoFamily,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onTertiaryContainer,
      )
      Spacer(modifier = Modifier.width(5.dp))
      Text(
        text = "• $profitText/sale",
        style = MaterialTheme.typography.labelSmall,
        fontFamily = JetBrainsMonoFamily,
        color = MaterialTheme.colorScheme.onTertiaryContainer,
      )
    }
  }
}
