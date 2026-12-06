package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.data.model.AffiliateProduct
import com.example.data.model.AffiliateTransaction
import com.example.data.model.ProductCategory
import com.example.data.model.buildTrackedAffiliateUrl
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.math.roundToLong

class AffiliateRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth = Firebase.auth,
) {
  constructor(context: Context) : this(
    FirebaseFirestore.getInstance(
      context.applicationContext.getString(R.string.firestore_database_id)
    )
  )

  private fun requireUserId(): String {
    return auth.currentUser?.uid
      ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
  }

  fun observeProducts(userId: String): Flow<List<AffiliateProduct>> = flow {
    val uid = requireUserId()
    check(uid == userId) { "Signed-in user mismatch for products observation." }
    val path = "users/$uid/products"
    emitAll(
      db.collection("users")
        .document(uid)
        .collection("products")
        .orderBy("createdAt", Query.Direction.DESCENDING)
        .snapshots()
        .map { snapshot ->
          snapshot.toObjects(
            AffiliateProduct::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
          )
        }
        .catch { error ->
          val firestoreError =
            generateSequence(error) { it.cause }
              .filterIsInstance<FirebaseFirestoreException>()
              .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
          }
          throw error
        }
    )
  }

  fun observeTransactions(userId: String): Flow<List<AffiliateTransaction>> = flow {
    val uid = requireUserId()
    check(uid == userId) { "Signed-in user mismatch for transactions observation." }
    val path = "users/$uid/transactions"
    emitAll(
      db.collection("users")
        .document(uid)
        .collection("transactions")
        .orderBy("createdAt", Query.Direction.DESCENDING)
        .snapshots()
        .map { snapshot ->
          snapshot.toObjects(
            AffiliateTransaction::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
          )
        }
        .catch { error ->
          val firestoreError =
            generateSequence(error) { it.cause }
              .filterIsInstance<FirebaseFirestoreException>()
              .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
          }
          throw error
        }
    )
  }

  suspend fun addProduct(
    title: String,
    brand: String,
    description: String,
    category: ProductCategory,
    affiliateUrl: String,
    affiliateTag: String,
    priceCents: Long,
    commissionBps: Long,
    active: Boolean = true,
  ): Result<String> {
    var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/products"
    return try {
      val uid = requireUserId()
      val cleanTitle = title.trim()
      val cleanBrand = brand.trim()
      val cleanDesc = description.trim()
      val cleanTag = affiliateTag.trim()
      val trackedUrl = buildTrackedAffiliateUrl(affiliateUrl, cleanTag)

      require(cleanTitle.length in 1..120) { "Product title must be between 1 and 120 characters." }
      require(cleanBrand.length in 1..60) { "Brand name must be between 1 and 60 characters." }
      require(cleanDesc.length <= 600) { "Description must be 600 characters or fewer." }
      require(trackedUrl.length in 8..500 && trackedUrl.matches(Regex("^https?://.*"))) {
        "Please enter a valid http:// or https:// affiliate URL."
      }
      require(cleanTag.length <= 60) { "Affiliate tag must be 60 characters or fewer." }
      require(priceCents in 1L..100_000_000L) { "Price must be greater than $0.00." }
      require(commissionBps in 100L..8000L) { "Commission rate must be between 1% and 80%." }

      val docRef = db.collection("users").document(uid).collection("products").document()
      docPath = docRef.path

      val payload =
        mapOf<String, Any?>(
            "userId" to uid,
            "title" to cleanTitle,
            "brand" to cleanBrand,
            "description" to cleanDesc.ifEmpty { null },
            "category" to category.name,
            "imageKey" to category.imageKey,
            "affiliateUrl" to trackedUrl,
            "affiliateTag" to cleanTag.ifEmpty { null },
            "priceCents" to priceCents,
            "commissionBps" to commissionBps,
            "active" to active,
            "clicks" to 0L,
            "conversions" to 0L,
            "totalSalesCents" to 0L,
            "totalProfitCents" to 0L,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
          .filterValues { it != null }

      docRef.set(payload).await()
      Result.success(docRef.id)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun updateProduct(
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
  ): Result<Unit> {
    var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/products/$productId"
    return try {
      val uid = requireUserId()
      require(productId.isNotBlank()) { "Product ID must not be blank." }
      val cleanTitle = title.trim()
      val cleanBrand = brand.trim()
      val cleanDesc = description.trim()
      val cleanTag = affiliateTag.trim()
      val trackedUrl = buildTrackedAffiliateUrl(affiliateUrl, cleanTag)

      require(cleanTitle.length in 1..120) { "Product title must be between 1 and 120 characters." }
      require(cleanBrand.length in 1..60) { "Brand name must be between 1 and 60 characters." }
      require(cleanDesc.length <= 600) { "Description must be 600 characters or fewer." }
      require(trackedUrl.length in 8..500 && trackedUrl.matches(Regex("^https?://.*"))) {
        "Please enter a valid http:// or https:// affiliate URL."
      }
      require(cleanTag.length <= 60) { "Affiliate tag must be 60 characters or fewer." }
      require(priceCents in 1L..100_000_000L) { "Price must be greater than $0.00." }
      require(commissionBps in 100L..8000L) { "Commission rate must be between 1% and 80%." }

      val docRef = db.collection("users").document(uid).collection("products").document(productId)
      docPath = docRef.path

      val updates =
        mapOf<String, Any>(
          "title" to cleanTitle,
          "brand" to cleanBrand,
          "description" to cleanDesc,
          "category" to category.name,
          "imageKey" to category.imageKey,
          "affiliateUrl" to trackedUrl,
          "affiliateTag" to cleanTag,
          "priceCents" to priceCents,
          "commissionBps" to commissionBps,
          "active" to active,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      docRef.update(updates).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun toggleProductActive(productId: String, active: Boolean): Result<Unit> {
    var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/products/$productId"
    return try {
      val uid = requireUserId()
      require(productId.isNotBlank()) { "Product ID must not be blank." }
      val docRef = db.collection("users").document(uid).collection("products").document(productId)
      docPath = docRef.path
      docRef.update(mapOf("active" to active, "updatedAt" to FieldValue.serverTimestamp())).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun recordAffiliateClick(productId: String): Result<Unit> {
    var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/products/$productId"
    return try {
      val uid = requireUserId()
      require(productId.isNotBlank()) { "Product ID must not be blank." }
      val docRef = db.collection("users").document(uid).collection("products").document(productId)
      docPath = docRef.path
      docRef
        .update(
          mapOf(
            "clicks" to FieldValue.increment(1L),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun completeAffiliateTransaction(
    product: AffiliateProduct,
    quantity: Int,
    buyerLabel: String,
  ): Result<AffiliateTransaction> {
    var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/transactions"
    return try {
      val uid = requireUserId()
      require(product.id.isNotBlank()) { "Product ID must not be blank." }
      require(quantity in 1..99) { "Quantity must be between 1 and 99." }
      require(product.priceCents > 0L) { "Product price must be positive." }

      val cleanBuyer = buyerLabel.trim().take(80).ifBlank { "Storefront Checkout" }
      val qtyLong = quantity.toLong()
      val grossAmountCents = product.priceCents * qtyLong
      val profitCents =
        ((grossAmountCents * product.commissionBps) / 10_000.0).roundToLong()

      val productRef = db.collection("users").document(uid).collection("products").document(product.id)
      val txRef = db.collection("users").document(uid).collection("transactions").document()
      docPath = txRef.path

      val txPayload =
        mapOf<String, Any>(
          "userId" to uid,
          "productId" to product.id,
          "productTitle" to product.title.take(120),
          "brand" to product.brand.take(60),
          "quantity" to qtyLong,
          "unitPriceCents" to product.priceCents,
          "grossAmountCents" to grossAmountCents,
          "commissionBps" to product.commissionBps,
          "profitCents" to profitCents,
          "status" to "COMPLETED",
          "buyerLabel" to cleanBuyer,
          "createdAt" to FieldValue.serverTimestamp(),
        )

      val batch = db.batch()
      batch.set(txRef, txPayload)
      batch.update(
        productRef,
        mapOf(
          "conversions" to FieldValue.increment(qtyLong),
          "totalSalesCents" to FieldValue.increment(grossAmountCents),
          "totalProfitCents" to FieldValue.increment(profitCents),
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      )
      batch.commit().await()

      Result.success(
        AffiliateTransaction(
          id = txRef.id,
          userId = uid,
          productId = product.id,
          productTitle = product.title,
          brand = product.brand,
          quantity = qtyLong,
          unitPriceCents = product.priceCents,
          grossAmountCents = grossAmountCents,
          commissionBps = product.commissionBps,
          profitCents = profitCents,
          status = "COMPLETED",
          buyerLabel = cleanBuyer,
        )
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, docPath)
      Result.failure(e)
    }
  }

  suspend fun deleteProduct(productId: String): Result<Unit> {
    var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/products/$productId"
    return try {
      val uid = requireUserId()
      require(productId.isNotBlank()) { "Product ID must not be blank." }
      val docRef = db.collection("users").document(uid).collection("products").document(productId)
      docPath = docRef.path
      docRef.delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, docPath)
      Result.failure(e)
    }
  }

  suspend fun deleteTransaction(transactionId: String): Result<Unit> {
    var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/transactions/$transactionId"
    return try {
      val uid = requireUserId()
      require(transactionId.isNotBlank()) { "Transaction ID must not be blank." }
      val docRef =
        db.collection("users").document(uid).collection("transactions").document(transactionId)
      docPath = docRef.path
      docRef.delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, docPath)
      Result.failure(e)
    }
  }

  suspend fun importStarterSponsorCatalog(): Result<Int> {
    var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/products"
    return try {
      val uid = requireUserId()
      val colRef = db.collection("users").document(uid).collection("products")
      docPath = colRef.path

      val starterItems =
        listOf(
          StarterSeed(
            title = "Keychron Q1 Pro Mechanical Keyboard",
            brand = "Keychron",
            description =
              "CNC aluminum wireless mechanical keyboard with hot-swappable tactile switches and Mac/Win layouts.",
            category = ProductCategory.TECH,
            url = "https://www.keychron.com/products/keychron-q1-pro-qmk-via-wireless-custom-mechanical-keyboard",
            tag = "sponsorcart-tech",
            priceCents = 19900L,
            commissionBps = 1200L,
          ),
          StarterSeed(
            title = "Sony WH-1000XM5 Studio Headphones",
            brand = "Sony Audio",
            description =
              "Flagship active noise-canceling wireless headphones with 30-hour battery and multipoint Bluetooth.",
            category = ProductCategory.AUDIO,
            url = "https://electronics.sony.com/audio/headphones/headband/p/wh1000xm5-b",
            tag = "sponsorcart-audio",
            priceCents = 34900L,
            commissionBps = 1000L,
          ),
          StarterSeed(
            title = "BenQ ScreenBar Halo Desk Light",
            brand = "BenQ",
            description =
              "Asymmetric monitor light bar with wireless rotary dimmer puck and zero screen glare.",
            category = ProductCategory.WORKSPACE,
            url = "https://www.benq.com/en-us/lighting/monitor-light/screenbar-halo.html",
            tag = "sponsorcart-desk",
            priceCents = 16900L,
            commissionBps = 1500L,
          ),
          StarterSeed(
            title = "Fellow Stagg EKG Pro Kettle",
            brand = "Fellow",
            description =
              "Precision pour-over electric kettle with PID temperature control and brew stopwatch.",
            category = ProductCategory.HOME,
            url = "https://fellowproducts.com/products/stagg-ekg-pro-electric-kettle",
            tag = "sponsorcart-home",
            priceCents = 19500L,
            commissionBps = 1400L,
          ),
        )

      val batch = db.batch()
      starterItems.forEach { item ->
        val docRef = colRef.document()
        val payload =
          mapOf<String, Any>(
            "userId" to uid,
            "title" to item.title,
            "brand" to item.brand,
            "description" to item.description,
            "category" to item.category.name,
            "imageKey" to item.category.imageKey,
            "affiliateUrl" to buildTrackedAffiliateUrl(item.url, item.tag),
            "affiliateTag" to item.tag,
            "priceCents" to item.priceCents,
            "commissionBps" to item.commissionBps,
            "active" to true,
            "clicks" to 0L,
            "conversions" to 0L,
            "totalSalesCents" to 0L,
            "totalProfitCents" to 0L,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        batch.set(docRef, payload)
      }
      batch.commit().await()
      Result.success(starterItems.size)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, docPath)
      Result.failure(e)
    }
  }

  private data class StarterSeed(
    val title: String,
    val brand: String,
    val description: String,
    val category: ProductCategory,
    val url: String,
    val tag: String,
    val priceCents: Long,
    val commissionBps: Long,
  )
}
