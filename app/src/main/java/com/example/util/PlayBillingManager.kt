package com.example.util

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class PlayBillingState(
    val isReady: Boolean = false,
    val isLoading: Boolean = false,
    val isPurchasing: Boolean = false,
    val formattedPrice: String = "R$ 29,90",
    val offerDescription: String = "",
    val hasFreeTrialOffer: Boolean = false,
    val isProductAvailableInPlay: Boolean = false,
    val hasActivePlaySubscription: Boolean = false,
    val isPurchasePending: Boolean = false,
    val activePurchaseToken: String? = null,
    val isAutoRenewing: Boolean = false,
    val statusMessage: String? = null,
)

class PlayBillingManager(
    context: Context,
    private val onProEntitlementDetected: (purchaseToken: String, isAutoRenewing: Boolean) -> Unit,
    private val onSubscriptionInactiveDetected: () -> Unit,
    private val onUserMessage: (String) -> Unit,
) {
    private val appContext = context.applicationContext

    private val _state = MutableStateFlow(PlayBillingState())
    val state: StateFlow<PlayBillingState> = _state.asStateFlow()

    @Volatile
    private var cachedProductDetails: ProductDetails? = null

    private val purchasesUpdatedListener = PurchasesUpdatedListener { billingResult, purchases ->
        handlePurchasesUpdate(billingResult, purchases.orEmpty())
    }

    private val billingClient: BillingClient = BillingClient.newBuilder(appContext)
        .setListener(purchasesUpdatedListener)
        .enablePendingPurchases(
            PendingPurchasesParams.newBuilder()
                .enableOneTimeProducts()
                .enablePrepaidPlans()
                .build()
        )
        .enableAutoServiceReconnection()
        .build()

    fun startConnection() {
        if (billingClient.isReady) {
            querySubscriptionDetails()
            queryActiveSubscriptions(silent = true)
            return
        }
        _state.value = _state.value.copy(isLoading = true)
        billingClient.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(billingResult: BillingResult) {
                if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                    _state.value = _state.value.copy(
                        isReady = true,
                        isLoading = false,
                        statusMessage = null,
                    )
                    querySubscriptionDetails()
                    queryActiveSubscriptions(silent = true)
                } else {
                    Log.w(TAG, "Billing setup failed (${billingResult.responseCode}): ${billingResult.debugMessage}")
                    _state.value = _state.value.copy(
                        isReady = false,
                        isLoading = false,
                        statusMessage = friendlyBillingMessage(billingResult),
                    )
                }
            }

            override fun onBillingServiceDisconnected() {
                _state.value = _state.value.copy(isReady = false)
            }
        })
    }

    fun refreshPurchases(silent: Boolean = false) {
        if (!billingClient.isReady) {
            startConnection()
            if (!silent) {
                onUserMessage("Conectando à Google Play Store...")
            }
            return
        }
        querySubscriptionDetails()
        queryActiveSubscriptions(silent = silent)
    }

    private fun querySubscriptionDetails() {
        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(
                listOf(
                    QueryProductDetailsParams.Product.newBuilder()
                        .setProductId(PRO_SUBSCRIPTION_PRODUCT_ID)
                        .setProductType(BillingClient.ProductType.SUBS)
                        .build()
                )
            )
            .build()

        billingClient.queryProductDetailsAsync(params) { billingResult, result ->
            if (billingResult.responseCode != BillingClient.BillingResponseCode.OK) {
                Log.w(TAG, "queryProductDetailsAsync failed (${billingResult.responseCode}): ${billingResult.debugMessage}")
                return@queryProductDetailsAsync
            }
            val details = result.productDetailsList.firstOrNull { it.productId == PRO_SUBSCRIPTION_PRODUCT_ID }
            cachedProductDetails = details
            if (details == null) {
                _state.value = _state.value.copy(
                    isProductAvailableInPlay = false,
                    statusMessage = "Assinatura ainda não publicada ou indisponível no Google Play Console ($PRO_SUBSCRIPTION_PRODUCT_ID).",
                )
                return@queryProductDetailsAsync
            }

            val bestOffer = pickBestOffer(details)
            val phases = bestOffer?.pricingPhases?.pricingPhaseList.orEmpty()
            val recurringPhase = phases.lastOrNull { it.priceAmountMicros > 0L } ?: phases.lastOrNull()
            val hasFreeTrial = phases.any { it.priceAmountMicros == 0L }
            val priceText = recurringPhase?.formattedPrice?.takeIf { it.isNotBlank() } ?: "R$ 29,90"

            _state.value = _state.value.copy(
                isProductAvailableInPlay = true,
                formattedPrice = priceText,
                hasFreeTrialOffer = hasFreeTrial,
                offerDescription = if (hasFreeTrial) "Com período de teste grátis elegível na Google Play" else "",
                statusMessage = null,
            )
        }
    }

    private fun queryActiveSubscriptions(silent: Boolean) {
        val params = QueryPurchasesParams.newBuilder()
            .setProductType(BillingClient.ProductType.SUBS)
            .build()

        billingClient.queryPurchasesAsync(params) { billingResult, purchasesList ->
            if (billingResult.responseCode != BillingClient.BillingResponseCode.OK) {
                if (!silent) {
                    onUserMessage(friendlyBillingMessage(billingResult))
                }
                return@queryPurchasesAsync
            }

            val matching = purchasesList.filter { purchase ->
                purchase.productsList.any { it.productId == PRO_SUBSCRIPTION_PRODUCT_ID }
            }
            val purchased = matching.firstOrNull { it.purchaseState == Purchase.PurchaseState.PURCHASED }
            val pending = matching.any { it.purchaseState == Purchase.PurchaseState.PENDING }

            if (purchased != null) {
                acknowledgeIfNeeded(purchased)
                val autoRenewing = purchased.productsList
                    .firstOrNull { it.productId == PRO_SUBSCRIPTION_PRODUCT_ID }
                    ?.isAutoRenewing
                    ?: false
                _state.value = _state.value.copy(
                    hasActivePlaySubscription = true,
                    isPurchasePending = false,
                    activePurchaseToken = purchased.purchaseToken,
                    isAutoRenewing = autoRenewing,
                    isPurchasing = false,
                )
                onProEntitlementDetected(purchased.purchaseToken, autoRenewing)
                if (!silent) {
                    onUserMessage("Assinatura Lidaly Pro confirmada via Google Play!")
                }
            } else {
                _state.value = _state.value.copy(
                    hasActivePlaySubscription = false,
                    isPurchasePending = pending,
                    activePurchaseToken = null,
                    isAutoRenewing = false,
                    isPurchasing = false,
                )
                onSubscriptionInactiveDetected()
                if (!silent) {
                    onUserMessage(
                        if (pending) {
                            "Pagamento pendente de confirmação na Google Play."
                        } else {
                            "Nenhuma assinatura ativa encontrada nesta conta da Google Play."
                        }
                    )
                }
            }
        }
    }

    fun launchProSubscriptionFlow(activity: Activity?, userId: String) {
        if (activity == null) {
            onUserMessage("Não foi possível abrir a tela de assinatura.")
            return
        }
        if (!billingClient.isReady) {
            startConnection()
            onUserMessage("Conectando à Google Play Store. Tente novamente em instantes.")
            return
        }

        val details = cachedProductDetails
        val offer = details?.let { pickBestOffer(it) }
        if (details == null || offer == null) {
            querySubscriptionDetails()
            onUserMessage("Produto de assinatura ($PRO_SUBSCRIPTION_PRODUCT_ID) ainda não disponível na Google Play para este app.")
            return
        }

        _state.value = _state.value.copy(isPurchasing = true, statusMessage = null)

        val productParams = BillingFlowParams.ProductDetailsParams.newBuilder()
            .setProductDetails(details)
            .setOfferToken(offer.offerToken)
            .build()

        val flowParamsBuilder = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(productParams))

        if (userId.isNotBlank()) {
            flowParamsBuilder.setObfuscatedAccountId(userId.take(64))
        }

        val launchResult = billingClient.launchBillingFlow(activity, flowParamsBuilder.build())
        if (launchResult.responseCode != BillingClient.BillingResponseCode.OK) {
            _state.value = _state.value.copy(
                isPurchasing = false,
                statusMessage = friendlyBillingMessage(launchResult),
            )
            onUserMessage(friendlyBillingMessage(launchResult))
        }
    }

    private fun handlePurchasesUpdate(billingResult: BillingResult, purchases: List<Purchase>) {
        _state.value = _state.value.copy(isPurchasing = false)
        when (billingResult.responseCode) {
            BillingClient.BillingResponseCode.OK -> {
                val relevant = purchases.filter { p ->
                    p.productsList.any { it.productId == PRO_SUBSCRIPTION_PRODUCT_ID }
                }
                val purchased = relevant.firstOrNull { it.purchaseState == Purchase.PurchaseState.PURCHASED }
                val pending = relevant.any { it.purchaseState == Purchase.PurchaseState.PENDING }

                when {
                    purchased != null -> {
                        acknowledgeIfNeeded(purchased)
                        val autoRenewing = purchased.productsList
                            .firstOrNull { it.productId == PRO_SUBSCRIPTION_PRODUCT_ID }
                            ?.isAutoRenewing
                            ?: false
                        _state.value = _state.value.copy(
                            hasActivePlaySubscription = true,
                            isPurchasePending = false,
                            activePurchaseToken = purchased.purchaseToken,
                            isAutoRenewing = autoRenewing,
                        )
                        onProEntitlementDetected(purchased.purchaseToken, autoRenewing)
                        onUserMessage("Assinatura Lidaly Pro ativada com sucesso!")
                    }
                    pending -> {
                        _state.value = _state.value.copy(isPurchasePending = true)
                        onUserMessage("Pagamento em processamento na Google Play. O Lidaly Pro será liberado assim que confirmar.")
                    }
                }
            }
            BillingClient.BillingResponseCode.USER_CANCELED -> {
                onUserMessage("Assinatura cancelada antes da conclusão.")
            }
            BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED -> {
                queryActiveSubscriptions(silent = false)
            }
            else -> {
                val msg = friendlyBillingMessage(billingResult)
                _state.value = _state.value.copy(statusMessage = msg)
                onUserMessage(msg)
            }
        }
    }

    private fun acknowledgeIfNeeded(purchase: Purchase) {
        if (purchase.purchaseState != Purchase.PurchaseState.PURCHASED || purchase.isAcknowledged) return
        val params = AcknowledgePurchaseParams.newBuilder()
            .setPurchaseToken(purchase.purchaseToken)
            .build()
        billingClient.acknowledgePurchase(params) { ackResult ->
            if (ackResult.responseCode != BillingClient.BillingResponseCode.OK) {
                Log.w(TAG, "acknowledgePurchase failed (${ackResult.responseCode}): ${ackResult.debugMessage}")
            }
        }
    }

    private fun pickBestOffer(details: ProductDetails): ProductDetails.SubscriptionOfferDetails? {
        val offers = details.subscriptionOfferDetails.orEmpty()
        return offers.firstOrNull { offer ->
            offer.pricingPhases.pricingPhaseList.any { it.priceAmountMicros == 0L }
        } ?: offers.firstOrNull()
    }

    private fun friendlyBillingMessage(result: BillingResult): String {
        return when (result.responseCode) {
            BillingClient.BillingResponseCode.BILLING_UNAVAILABLE ->
                "Faturamento da Google Play indisponível neste aparelho ou nesta conta."
            BillingClient.BillingResponseCode.SERVICE_UNAVAILABLE,
            BillingClient.BillingResponseCode.NETWORK_ERROR ->
                "Sem conexão com a Google Play Store. Verifique sua internet."
            BillingClient.BillingResponseCode.ITEM_UNAVAILABLE ->
                "Plano Lidaly Pro ainda não disponível na Google Play."
            else -> "Não foi possível processar pela Google Play (${result.responseCode})."
        }
    }

    fun endConnection() {
        runCatching { billingClient.endConnection() }
    }

    companion object {
        private const val TAG = "PlayBillingManager"
        const val PRO_SUBSCRIPTION_PRODUCT_ID = "lidaly_pro_monthly"

        fun openPlaySubscriptionsManagement(context: Context) {
            val uri = Uri.parse(
                "https://play.google.com/store/account/subscriptions?sku=$PRO_SUBSCRIPTION_PRODUCT_ID&package=${context.packageName}"
            )
            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(intent) }
        }
    }
}
