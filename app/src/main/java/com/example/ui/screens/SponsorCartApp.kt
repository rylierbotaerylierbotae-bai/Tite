package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AddLink
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.AddLink
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.data.model.AffiliateProduct
import com.example.data.remote.AffiliateRepository
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOut
import com.example.ui.viewmodel.StorefrontViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

enum class AppTab(val labelRes: Int) {
  STOREFRONT(R.string.nav_storefront),
  CATALOG(R.string.nav_catalog),
  EARNINGS(R.string.nav_earnings),
}

@Composable
fun AppContent() {
  var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

  DisposableEffect(Unit) {
    val listener = FirebaseAuth.AuthStateListener { auth -> currentUser = auth.currentUser }
    Firebase.auth.addAuthStateListener(listener)
    onDispose { Firebase.auth.removeAuthStateListener(listener) }
  }

  val user = currentUser
  if (user == null) {
    AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
  } else {
    val uid = user.uid
    key(uid) {
      val viewModel: StorefrontViewModel =
        viewModel(
          key = uid,
          factory =
            viewModelFactory {
              initializer {
                val app =
                  checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                  }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                StorefrontViewModel(AffiliateRepository(db), uid)
              }
            },
        )
      SponsorCartShell(
        userEmail = user.email.orEmpty(),
        viewModel = viewModel,
      )
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SponsorCartShell(
  userEmail: String,
  viewModel: StorefrontViewModel,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val credentialManager = remember(context) { CredentialManager.create(context) }
  val snackbarHostState = remember { SnackbarHostState() }

  val productsState by viewModel.productsState.collectAsStateWithLifecycle()
  val transactionsState by viewModel.transactionsState.collectAsStateWithLifecycle()
  val metrics by viewModel.storeMetrics.collectAsStateWithLifecycle()
  val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
  val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
  val showProfitBadges by viewModel.showProfitBadges.collectAsStateWithLifecycle()
  val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

  var currentTab by remember { mutableStateOf(AppTab.STOREFRONT) }
  var checkoutProduct by remember { mutableStateOf<AffiliateProduct?>(null) }
  var grabSheetOpen by remember { mutableStateOf(false) }
  var editingProduct by remember { mutableStateOf<AffiliateProduct?>(null) }
  var accountMenuOpen by remember { mutableStateOf(false) }

  if (currentTab != AppTab.STOREFRONT && checkoutProduct == null && !grabSheetOpen) {
    BackHandler { currentTab = AppTab.STOREFRONT }
  }

  LaunchedEffect(Unit) {
    viewModel.events.collect { message ->
      snackbarHostState.showSnackbar(message)
    }
  }

  val launchPartnerLink: (AffiliateProduct) -> Unit = { product ->
    val url = product.trackedUrl
    if (url.startsWith("https://", ignoreCase = true) ||
      url.startsWith("http://", ignoreCase = true)
    ) {
      viewModel.recordPartnerClick(product.id)
      val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
      runCatching { context.startActivity(intent) }
        .onFailure {
          scope.launch { snackbarHostState.showSnackbar("No browser available to open link") }
        }
    } else {
      scope.launch { snackbarHostState.showSnackbar("Invalid affiliate URL") }
    }
  }

  checkoutProduct?.let { product ->
    ProductCheckoutSheet(
      product = product,
      isBusy = isBusy,
      onDismiss = { checkoutProduct = null },
      onLaunchPartnerLink = launchPartnerLink,
      onCompletePayment = { target, qty, buyer, onDone ->
        viewModel.completeTransaction(target, qty, buyer, onDone)
      },
      onCopiedLink = {
        scope.launch { snackbarHostState.showSnackbar("Affiliate link copied") }
      },
    )
  }

  if (grabSheetOpen) {
    GrabProductSheet(
      editingProduct = editingProduct,
      isBusy = isBusy,
      onDismiss = {
        grabSheetOpen = false
        editingProduct = null
      },
      onSaveProduct = { title, brand, desc, cat, url, tag, priceCents, commissionBps, active ->
        val existing = editingProduct
        if (existing == null) {
          viewModel.addProduct(
            title = title,
            brand = brand,
            description = desc,
            category = cat,
            affiliateUrl = url,
            affiliateTag = tag,
            priceCents = priceCents,
            commissionBps = commissionBps,
            onSuccess = {
              grabSheetOpen = false
              editingProduct = null
            },
          )
        } else {
          viewModel.updateProduct(
            productId = existing.id,
            title = title,
            brand = brand,
            description = desc,
            category = cat,
            affiliateUrl = url,
            affiliateTag = tag,
            priceCents = priceCents,
            commissionBps = commissionBps,
            active = active,
            onSuccess = {
              grabSheetOpen = false
              editingProduct = null
            },
          )
        }
      },
    )
  }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useRail = maxWidth >= 600.dp

    Scaffold(
      snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
      topBar = {
        TopAppBar(
          title = {
            Text(
              text = stringResource(R.string.app_name),
              fontWeight = FontWeight.Bold,
            )
          },
          colors =
            TopAppBarDefaults.topAppBarColors(
              containerColor = MaterialTheme.colorScheme.background,
            ),
          actions = {
            if (currentTab == AppTab.STOREFRONT) {
              IconButton(
                onClick = { viewModel.toggleProfitBadges() },
                modifier = Modifier.testTag("toggle_commission_overlay"),
              ) {
                Icon(
                  imageVector =
                    if (showProfitBadges) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                  contentDescription =
                    if (showProfitBadges) "Hide creator commission badges"
                    else "Show creator commission badges",
                )
              }
            }
            Box {
              IconButton(
                onClick = { accountMenuOpen = true },
                modifier = Modifier.testTag("account_menu_button"),
              ) {
                Icon(
                  imageVector = Icons.Filled.AccountCircle,
                  contentDescription = "Account menu",
                )
              }
              DropdownMenu(
                expanded = accountMenuOpen,
                onDismissRequest = { accountMenuOpen = false },
              ) {
                if (userEmail.isNotBlank()) {
                  DropdownMenuItem(
                    text = { Text(userEmail, style = MaterialTheme.typography.bodySmall) },
                    onClick = { accountMenuOpen = false },
                    enabled = false,
                  )
                }
                DropdownMenuItem(
                  text = { Text(stringResource(R.string.sign_out)) },
                  leadingIcon = {
                    Icon(
                      Icons.AutoMirrored.Filled.Logout,
                      contentDescription = null,
                      modifier = Modifier.size(18.dp),
                    )
                  },
                  onClick = {
                    accountMenuOpen = false
                    signOut(credentialManager, scope)
                  },
                )
              }
            }
          },
        )
      },
      bottomBar = {
        if (!useRail) {
          NavigationBar(windowInsets = WindowInsets.navigationBars) {
            AppTab.entries.forEach { tab ->
              val selected = currentTab == tab
              NavigationBarItem(
                selected = selected,
                onClick = { currentTab = tab },
                icon = { TabIcon(tab = tab, selected = selected) },
                label = { Text(stringResource(tab.labelRes)) },
                modifier = Modifier.testTag("nav_${tab.name.lowercase()}"),
              )
            }
          }
        }
      },
    ) { innerPadding ->
      Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
        if (useRail) {
          NavigationRail {
            AppTab.entries.forEach { tab ->
              val selected = currentTab == tab
              NavigationRailItem(
                selected = selected,
                onClick = { currentTab = tab },
                icon = { TabIcon(tab = tab, selected = selected) },
                label = { Text(stringResource(tab.labelRes)) },
              )
            }
          }
        }

        Box(modifier = Modifier.weight(1f).fillMaxSize(), contentAlignment = Alignment.TopCenter) {
          val contentModifier = Modifier.widthIn(max = 880.dp).fillMaxSize()
          when (currentTab) {
            AppTab.STOREFRONT ->
              StorefrontScreen(
                productsState = productsState,
                metrics = metrics,
                selectedCategory = selectedCategory,
                searchQuery = searchQuery,
                showProfitBadges = showProfitBadges,
                isBusy = isBusy,
                onSelectCategory = viewModel::setSelectedCategory,
                onSearchChange = viewModel::setSearchQuery,
                onOpenProductCheckout = { checkoutProduct = it },
                onLaunchPartnerLink = launchPartnerLink,
                onGoToGrabProducts = {
                  currentTab = AppTab.CATALOG
                  editingProduct = null
                  grabSheetOpen = true
                },
                onImportStarterCatalog = viewModel::importStarterCatalog,
                modifier = contentModifier,
              )
            AppTab.CATALOG ->
              CatalogScreen(
                productsState = productsState,
                isBusy = isBusy,
                onOpenGrabProductSheet = { target ->
                  editingProduct = target
                  grabSheetOpen = true
                },
                onToggleActive = viewModel::toggleProductActive,
                onDeleteProduct = viewModel::deleteProduct,
                onImportStarterCatalog = viewModel::importStarterCatalog,
                onCopiedLink = {
                  scope.launch { snackbarHostState.showSnackbar("Affiliate link copied") }
                },
                modifier = contentModifier,
              )
            AppTab.EARNINGS ->
              EarningsScreen(
                productsState = productsState,
                transactionsState = transactionsState,
                metrics = metrics,
                onDeleteTransaction = viewModel::deleteTransaction,
                modifier = contentModifier,
              )
          }
        }
      }
    }
  }
}

@Composable
private fun TabIcon(tab: AppTab, selected: Boolean) {
  val icon =
    when (tab) {
      AppTab.STOREFRONT ->
        if (selected) Icons.Filled.Storefront else Icons.Outlined.Storefront
      AppTab.CATALOG ->
        if (selected) Icons.Filled.AddLink else Icons.Outlined.AddLink
      AppTab.EARNINGS ->
        if (selected) Icons.Filled.Analytics else Icons.Outlined.Analytics
    }
  Icon(imageVector = icon, contentDescription = stringResource(tab.labelRes))
}
