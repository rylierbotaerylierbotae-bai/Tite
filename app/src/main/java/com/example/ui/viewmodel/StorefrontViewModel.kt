package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.AffiliateProduct
import com.example.data.model.AffiliateTransaction
import com.example.data.model.ProductCategory
import com.example.data.model.StoreMetrics
import com.example.data.remote.AffiliateRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.math.roundToLong

sealed interface UiState<out T> {
  data object Loading : UiState<Nothing>

  data class Success<T>(val data: T) : UiState<T>

  data class Error(val message: String) : UiState<Nothing>
}

class StorefrontViewModel(
  private val repository: AffiliateRepository,
  private val currentUserId: String,
) : ViewModel() {

  val productsState: StateFlow<UiState<List<AffiliateProduct>>> =
    repository
      .observeProducts(currentUserId)
      .map<List<AffiliateProduct>, UiState<List<AffiliateProduct>>> { UiState.Success(it) }
      .catch { error ->
        val firestoreError =
          generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Error observing products", rootError)
        emit(UiState.Error(rootError.message ?: "Failed to load storefront products"))
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading,
      )

  val transactionsState: StateFlow<UiState<List<AffiliateTransaction>>> =
    repository
      .observeTransactions(currentUserId)
      .map<List<AffiliateTransaction>, UiState<List<AffiliateTransaction>>> { UiState.Success(it) }
      .catch { error ->
        val firestoreError =
          generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Error observing transactions", rootError)
        emit(UiState.Error(rootError.message ?: "Failed to load transactions"))
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading,
      )

  val storeMetrics: StateFlow<StoreMetrics> =
    combine(productsState, transactionsState) { prodState, txState ->
        val products = (prodState as? UiState.Success)?.data.orEmpty()
        val transactions = (txState as? UiState.Success)?.data.orEmpty()
        val totalProfit = transactions.sumOf { it.profitCents }
        val totalSales = transactions.sumOf { it.grossAmountCents }
        val totalClicks = products.sumOf { it.clicks }
        val totalConversions = products.sumOf { it.conversions }
        val avgBps =
          if (products.isEmpty()) 0L
          else (products.map { it.commissionBps }.average()).roundToLong()
        StoreMetrics(
          totalProfitCents = totalProfit,
          totalSalesCents = totalSales,
          totalClicks = totalClicks,
          totalConversions = totalConversions,
          transactionCount = transactions.size,
          activeProductCount = products.count { it.active },
          totalProductCount = products.size,
          avgCommissionBps = avgBps,
        )
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = StoreMetrics(),
      )

  private val _selectedCategory = MutableStateFlow<ProductCategory?>(null)
  val selectedCategory: StateFlow<ProductCategory?> = _selectedCategory.asStateFlow()

  private val _searchQuery = MutableStateFlow("")
  val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

  private val _showProfitBadges = MutableStateFlow(true)
  val showProfitBadges: StateFlow<Boolean> = _showProfitBadges.asStateFlow()

  private val _isBusy = MutableStateFlow(false)
  val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

  private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
  val events: SharedFlow<String> = _events.asSharedFlow()

  fun setSelectedCategory(category: ProductCategory?) {
    _selectedCategory.value = category
  }

  fun setSearchQuery(query: String) {
    _searchQuery.value = query
  }

  fun toggleProfitBadges() {
    _showProfitBadges.value = !_showProfitBadges.value
  }

  fun addProduct(
    title: String,
    brand: String,
    description: String,
    category: ProductCategory,
    affiliateUrl: String,
    affiliateTag: String,
    priceCents: Long,
    commissionBps: Long,
    onSuccess: () -> Unit = {},
  ) {
    viewModelScope.launch {
      _isBusy.value = true
      val result =
        repository.addProduct(
          title = title,
          brand = brand,
          description = description,
          category = category,
          affiliateUrl = affiliateUrl,
          affiliateTag = affiliateTag,
          priceCents = priceCents,
          commissionBps = commissionBps,
        )
      _isBusy.value = false
      result
        .onSuccess {
          _events.tryEmit("Added \"$title\" to your storefront")
          onSuccess()
        }
        .onFailure { err ->
          _events.tryEmit(err.localizedMessage ?: "Could not save product")
        }
    }
  }

  fun updateProduct(
    productId: String,
    title: String,
    brand: String,
    description: String,
    category: ProductCategory,
    affiliateUrl: String,
    affiliateTag: String,
    priceCents: Long,
    commissionBps: Long,
    active: Boolean,
    onSuccess: () -> Unit = {},
  ) {
    viewModelScope.launch {
      _isBusy.value = true
      val result =
        repository.updateProduct(
          productId = productId,
          title = title,
          brand = brand,
          description = description,
          category = category,
          affiliateUrl = affiliateUrl,
          affiliateTag = affiliateTag,
          priceCents = priceCents,
          commissionBps = commissionBps,
          active = active,
        )
      _isBusy.value = false
      result
        .onSuccess {
          _events.tryEmit("Updated \"$title\"")
          onSuccess()
        }
        .onFailure { err ->
          _events.tryEmit(err.localizedMessage ?: "Could not update product")
        }
    }
  }

  fun toggleProductActive(product: AffiliateProduct) {
    viewModelScope.launch {
      repository
        .toggleProductActive(product.id, !product.active)
        .onFailure { err ->
          _events.tryEmit(err.localizedMessage ?: "Could not update visibility")
        }
    }
  }

  fun recordPartnerClick(productId: String) {
    viewModelScope.launch {
      repository.recordAffiliateClick(productId)
    }
  }

  fun completeTransaction(
    product: AffiliateProduct,
    quantity: Int,
    buyerLabel: String,
    onCompleted: (AffiliateTransaction) -> Unit,
  ) {
    viewModelScope.launch {
      _isBusy.value = true
      val result = repository.completeAffiliateTransaction(product, quantity, buyerLabel)
      _isBusy.value = false
      result
        .onSuccess { tx ->
          onCompleted(tx)
        }
        .onFailure { err ->
          _events.tryEmit(err.localizedMessage ?: "Transaction failed")
        }
    }
  }

  fun deleteProduct(product: AffiliateProduct) {
    viewModelScope.launch {
      repository
        .deleteProduct(product.id)
        .onSuccess { _events.tryEmit("Removed \"${product.title}\"") }
        .onFailure { err -> _events.tryEmit(err.localizedMessage ?: "Delete failed") }
    }
  }

  fun deleteTransaction(transaction: AffiliateTransaction) {
    viewModelScope.launch {
      repository
        .deleteTransaction(transaction.id)
        .onSuccess { _events.tryEmit("Transaction removed from ledger") }
        .onFailure { err -> _events.tryEmit(err.localizedMessage ?: "Delete failed") }
    }
  }

  fun importStarterCatalog() {
    viewModelScope.launch {
      _isBusy.value = true
      val result = repository.importStarterSponsorCatalog()
      _isBusy.value = false
      result
        .onSuccess { count ->
          _events.tryEmit("Imported $count curated sponsor products")
        }
        .onFailure { err ->
          _events.tryEmit(err.localizedMessage ?: "Could not import starter catalog")
        }
    }
  }

  private companion object {
    const val TAG = "StorefrontVM"
    const val STOP_TIMEOUT_MILLIS = 5000L
  }
}
