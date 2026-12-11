package com.tik_market.ui.vendor

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tik_market.api.ApiClient
import com.tik_market.api.fetchShopByVendor
import com.tik_market.api.fetchVendorProducts
import com.tik_market.pos.*
import com.tik_market.utils.*
import kotlinx.coroutines.launch
import kotlinx.datetime.Clock
import kotlin.math.ceil

private val PosGreen = Color(0xFF138A52)
private val PosBackground = Color(0xFFF5F7F6)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VendorPosScreen(onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val printer = rememberPdfPrinter()
    val products = remember { mutableStateListOf<PosProduct>() }
    val events = remember { mutableStateListOf<PosEvent>() }
    var shopId by remember { mutableIntStateOf(0) }
    var shopName by remember { mutableStateOf("") }
    var online by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    var selectedProductId by remember { mutableIntStateOf(0) }
    var customProductName by remember { mutableStateOf("") }
    var quantity by remember { mutableStateOf("1") }
    var unitPrice by remember { mutableStateOf("") }
    var customer by remember { mutableStateOf("") }
    var payment by remember { mutableStateOf("cash") }
    var voiceText by remember { mutableStateOf("") }
    var stockQty by remember { mutableStateOf("1") }
    var stockDirection by remember { mutableStateOf("in") }
    var expenseLabel by remember { mutableStateOf("") }
    var expenseAmount by remember { mutableStateOf("") }
    var openingAmount by remember { mutableStateOf("") }
    var closingAmount by remember { mutableStateOf("") }
    var expandedProductMenu by remember { mutableStateOf(false) }
    var busySync by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf("") }

    val selectedProduct = products.firstOrNull { it.id == selectedProductId }
    val pendingCount = events.count { !it.synced }
    val todayKey = (Clock.System.now().toEpochMilliseconds() + 3_600_000L) / 86_400_000L
    val todaySales = events.filter { it.eventType == "sale" && (it.occurredAt + 3_600_000L) / 86_400_000L == todayKey }
    val todayTotal = todaySales.sumOf { it.total }
    val todayEvents = events.filter { (it.occurredAt + 3_600_000L) / 86_400_000L == todayKey }
    val expectedCash = (todayEvents.lastOrNull { it.eventType == "cash_open" }?.unitPrice ?: 0) +
        todaySales.filter { it.paymentMethod == "cash" }.sumOf { it.total } -
        todayEvents.filter { it.eventType == "expense" && it.paymentMethod == "cash" }.sumOf { it.cashAmount }
    val lastClose = todayEvents.lastOrNull { it.eventType == "cash_close" }

    fun persist() {
        if (shopId > 0) {
            PosStore.saveProducts(shopId, products.toList())
            PosStore.saveEvents(shopId, events.toList())
        }
    }

    suspend fun syncPending() {
        if (shopId <= 0 || busySync || !online) return
        val attemptedIds = events.filter { !it.synced }.map { it.eventId }.toSet()
        busySync = true
        try {
            events.filter { !it.synced }.forEach { event ->
                val result = runCatching { PosStore.sync(event) }.getOrNull()
                if (result?.ok == true) {
                    val index = events.indexOfFirst { it.eventId == event.eventId }
                    if (index >= 0) events[index] = event.copy(synced = true, stockConflict = result.stockConflict)
                }
            }
            persist()
            if (events.none { !it.synced }) {
                runCatching { PosStore.fetchEvents(shopId) }.getOrNull()?.let { remote ->
                    val merged = PosStore.mergeEvents(events.toList(), remote)
                    events.clear()
                    events.addAll(merged)
                    persist()
                }
                runCatching { ApiClient.fetchVendorProducts(shopId) }.getOrNull()?.let { fresh ->
                    PosStore.replaceCatalog(shopId, fresh)
                    products.clear()
                    products.addAll(PosStore.loadProducts(shopId))
                    if (products.none { it.id == selectedProductId }) selectedProductId = products.firstOrNull()?.id ?: 0
                }
            }
        } finally {
            busySync = false
            if (online && events.any { !it.synced && it.eventId !in attemptedIds }) {
                scope.launch { syncPending() }
            }
        }
    }

    LaunchedEffect(Unit) {
        val knownShopId = OfflinePosStorage.read("active_vendor_shop_id")?.toIntOrNull() ?: 0
        val shop = runCatching { ApiClient.fetchShopByVendor() }.getOrNull()
        online = shop != null
        shopId = shop?.id ?: knownShopId
        if (shopId > 0) {
            OfflinePosStorage.write("active_vendor_shop_id", shopId.toString())
            shopName = shop?.name ?: OfflinePosStorage.read("active_vendor_shop_name").orEmpty()
            shop?.name?.takeIf { it.isNotBlank() }?.let { OfflinePosStorage.write("active_vendor_shop_name", it) }
            products.addAll(PosStore.loadProducts(shopId))
            events.addAll(PosStore.loadEvents(shopId))
            selectedProductId = products.firstOrNull()?.id ?: 0
            if (online) syncPending()
        }
        loading = false
    }

    DisposableEffect(shopId) {
        val stop = observeConnectivity { connected ->
            online = connected
            if (connected && shopId > 0) scope.launch { syncPending() }
        }
        onDispose { stop() }
    }

    fun applyVoiceRecognition(recognized: String) {
        voiceText = recognized
        val lowered = recognized.lowercase()
        val match = products.firstOrNull { it.title.isNotBlank() && lowered.contains(it.title.lowercase()) }
            ?: products.firstOrNull { p -> p.title.split(' ').any { it.length > 3 && lowered.contains(it.lowercase()) } }
        if (match != null) {
            selectedProductId = match.id
            customProductName = ""
            if (unitPrice.isBlank()) unitPrice = match.price.toString()
        }
        val amountMatch = Regex("\\bà\\s*(\\d[\\d .,_]*)", RegexOption.IGNORE_CASE).find(recognized)
            ?: Regex("\\d[\\d .,_]*\\s*(?:FCFA|francs?)", RegexOption.IGNORE_CASE).find(recognized)
            ?: Regex("\\d[\\d .,_]*").findAll(recognized).lastOrNull()
        amountMatch?.groupValues?.lastOrNull()?.filter { it.isDigit() }?.toIntOrNull()?.let { unitPrice = it.toString() }
        val clientMatch = Regex("(?:\\bà|\\bpour)\\s+([^,.;]+)$", RegexOption.IGNORE_CASE).find(recognized)
        clientMatch?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotBlank() }?.let { customer = it }
        notice = "Vérifiez les informations reconnues avant d'enregistrer la vente."
    }

    DisposableEffect(Unit) {
        onDispose { PosSpeechRouter.callback = null }
    }

    fun saveSale() {
        if (shopId <= 0) { notice = "Ouvrez la caisse une première fois avec Internet pour charger votre boutique."; return }
        val amount = unitPrice.toIntOrNull()
        val qty = quantity.toIntOrNull()
        val title = selectedProduct?.title ?: customProductName.trim()
        if (title.isBlank() || amount == null || amount < 0 || qty == null || qty <= 0) {
            notice = "Choisissez un produit et vérifiez le prix et la quantité."; return
        }
        val token = Clock.System.now().toEpochMilliseconds().toString() + "-" + (0..999_999).random().toString().padStart(6, '0')
        val event = PosEvent(
            eventId = "pos-$shopId-$token", eventType = "sale", shopId = shopId,
            productId = selectedProduct?.id, productName = title, quantity = qty,
            unitPrice = amount, customerName = customer.trim(), paymentMethod = payment,
            receiptNumber = "TIK-$shopId-${token.takeLast(8)}"
        )
        events.add(event)
        selectedProduct?.let { p ->
            val index = products.indexOfFirst { it.id == p.id }
            if (index >= 0) products[index] = p.copy(stock = (p.stock - qty).coerceAtLeast(0))
        }
        persist()
        quantity = "1"
        customer = ""
        voiceText = ""
        notice = if (online) "Vente enregistrée ; synchronisation en cours." else "Vente enregistrée hors ligne. Elle sera synchronisée au retour du réseau."
        scope.launch { syncPending() }
    }

    fun adjustStock() {
        val p = selectedProduct
        val amount = stockQty.toIntOrNull()
        if (p == null || amount == null || amount <= 0) { notice = "Choisissez un produit et une quantité valide."; return }
        if (stockDirection == "out" && amount > p.stock) { notice = "La quantité à retirer dépasse le stock disponible."; return }
        val token = Clock.System.now().toEpochMilliseconds().toString() + "-" + (0..999_999).random().toString().padStart(6, '0')
        events.add(PosEvent(
            eventId = "pos-$shopId-$token", eventType = "stock", shopId = shopId,
            productId = p.id, productName = p.title, quantity = amount,
            stockDirection = stockDirection, receiptNumber = ""
        ))
        val index = products.indexOfFirst { it.id == p.id }
        if (index >= 0) products[index] = p.copy(stock = (p.stock + if (stockDirection == "in") amount else -amount).coerceAtLeast(0))
        persist()
        notice = if (online) "Mouvement de stock enregistré." else "Mouvement enregistré hors ligne et mis en attente de synchronisation."
        scope.launch { syncPending() }
    }

    fun recordCashEvent(type: String, amountText: String, label: String = "") {
        val amount = amountText.toIntOrNull()
        if (amount == null || amount < 0) { notice = "Saisissez un montant valide."; return }
        val token = Clock.System.now().toEpochMilliseconds().toString() + "-" + (0..999_999).random().toString().padStart(6, '0')
        events.add(PosEvent(
            eventId = "pos-$shopId-$token", eventType = type, shopId = shopId,
            productName = label.ifBlank { if (type == "cash_open") "Fond de caisse" else "Comptage de caisse" },
            quantity = 1, unitPrice = amount, paymentMethod = "cash", receiptNumber = ""
        ))
        persist()
        notice = if (online) "Opération de caisse enregistrée." else "Opération enregistrée hors ligne et mise en attente."
        scope.launch { syncPending() }
    }

    fun recordExpense() {
        val amount = expenseAmount.toIntOrNull()
        if (expenseLabel.isBlank() || amount == null || amount <= 0) { notice = "Indiquez le motif et le montant de la dépense."; return }
        val token = Clock.System.now().toEpochMilliseconds().toString() + "-" + (0..999_999).random().toString().padStart(6, '0')
        events.add(PosEvent(
            eventId = "pos-$shopId-$token", eventType = "expense", shopId = shopId,
            productName = expenseLabel.trim(), quantity = 1, unitPrice = amount,
            paymentMethod = payment, receiptNumber = ""
        ))
        persist()
        notice = "Dépense enregistrée${if (online) "." else " hors ligne, synchronisation en attente."}"
        expenseLabel = ""; expenseAmount = ""
        scope.launch { syncPending() }
    }

    val printReceipt: (PosEvent) -> Unit = { e ->
        val safe = { value: String -> value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;") }
        val html = """<html><meta charset="utf-8"><body style="font-family:Arial;padding:24px"><h2>TiK-Market — Reçu de vente</h2><p>Boutique : ${safe(shopName)}</p><p>N° ${safe(e.receiptNumber)}</p><hr><p>Produit : ${safe(e.productName)}</p><p>Quantité : ${e.quantity}</p><p>Prix unitaire : ${e.unitPrice} FCFA</p><p><b>Total : ${e.total} FCFA</b></p><p>Client : ${safe(e.customerName.ifBlank { "Client comptoir" })}</p><p>Paiement : ${safe(e.paymentMethod)}</p><p>Statut : ${if (e.synced) "Synchronisé" else "Ticket provisoire — en attente de synchronisation"}</p><small>Ce reçu de caisse n'est pas présenté comme une facture normalisée DGI.</small></body></html>"""
        printer(html, e.receiptNumber)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Column { Text("Caisse & Stock", fontWeight = FontWeight.Bold); if (shopName.isNotBlank()) Text(shopName, fontSize = 12.sp) } },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null) } },
                actions = { IconButton(onClick = { scope.launch { syncPending() } }, enabled = online && pendingCount > 0) { Icon(Icons.Default.Refresh, "Synchroniser") } }
            )
        },
        containerColor = PosBackground
    ) { padding ->
        if (loading) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = PosGreen) }
        } else if (shopId <= 0) {
            Column(Modifier.fillMaxSize().padding(padding).padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Default.Warning, null, tint = Color(0xFFE68A00), modifier = Modifier.size(42.dp))
                Spacer(Modifier.height(12.dp)); Text("Caisse indisponible", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text("Connectez-vous une première fois pour charger votre boutique et son catalogue. Ensuite, la caisse fonctionnera hors ligne.", modifier = Modifier.padding(top = 8.dp))
            }
        } else {
            LazyColumn(Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(vertical = 14.dp)) {
                item {
                    Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = if (online) Color(0xFFE6F5EC) else Color(0xFFFFF3E0))) {
                        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(if (online) Icons.Default.Sync else Icons.Default.Warning, null, tint = if (online) PosGreen else Color(0xFFE68A00))
                            Column(Modifier.weight(1f).padding(start = 10.dp)) {
                                Text(if (online) "Connecté" else "Mode hors ligne", fontWeight = FontWeight.Bold)
                                Text(if (pendingCount == 0) "Ventes et stock synchronisés" else "$pendingCount opération(s) en attente", fontSize = 12.sp)
                            }
                            Text("${todayTotal} FCFA\nAujourd'hui", textAlign = androidx.compose.ui.text.style.TextAlign.End, fontWeight = FontWeight.Bold, color = PosGreen)
                        }
                    }
                }
                item {
                    Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Nouvelle vente", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            OutlinedButton(onClick = {
                                PosSpeechRouter.callback = { recognized -> applyVoiceRecognition(recognized) }
                                launchPosSpeechInput()
                            }, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Default.Mic, null); Spacer(Modifier.width(8.dp)); Text("Décrire la vente à voix haute") }
                            if (voiceText.isNotBlank()) Text("Reconnu : $voiceText", fontSize = 12.sp, color = Color.Gray)
                            Box {
                                OutlinedButton(onClick = { expandedProductMenu = true }, modifier = Modifier.fillMaxWidth()) {
                                    Text(selectedProduct?.let { "${it.title} — ${it.stock} en stock" } ?: "Choisir un produit du catalogue", modifier = Modifier.weight(1f))
                                }
                                DropdownMenu(expanded = expandedProductMenu, onDismissRequest = { expandedProductMenu = false }) {
                                    products.forEach { product -> DropdownMenuItem(text = { Text("${product.title} · ${product.stock} ${product.unit}") }, onClick = {
                                        selectedProductId = product.id; customProductName = ""; if (unitPrice.isBlank()) unitPrice = product.price.toString(); expandedProductMenu = false
                                    }) }
                                }
                            }
                            OutlinedTextField(value = customProductName, onValueChange = { customProductName = it; if (it.isNotBlank()) selectedProductId = 0 }, label = { Text("Ou saisir un article hors catalogue") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(value = quantity, onValueChange = { quantity = it.filter(Char::isDigit) }, label = { Text("Quantité") }, modifier = Modifier.weight(1f), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                                OutlinedTextField(value = unitPrice, onValueChange = { unitPrice = it.filter(Char::isDigit) }, label = { Text("Prix unitaire (FCFA)") }, modifier = Modifier.weight(2f), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                            }
                            OutlinedTextField(value = customer, onValueChange = { customer = it }, label = { Text("Nom du client (facultatif)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("cash" to "Espèces", "momo" to "MTN MoMo", "orange" to "Orange Money", "other" to "Autre").forEach { (key, label) ->
                                    FilterChip(selected = payment == key, onClick = { payment = key }, label = { Text(label, fontSize = 11.sp) })
                                }
                            }
                            val total = (quantity.toIntOrNull() ?: 0) * (unitPrice.toIntOrNull() ?: 0)
                            Text("Total : $total FCFA", fontWeight = FontWeight.Bold, color = PosGreen)
                            Button(onClick = { saveSale() }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = PosGreen), shape = RoundedCornerShape(12.dp)) {
                                Icon(Icons.Default.ShoppingCart, null); Spacer(Modifier.width(8.dp)); Text("Enregistrer la vente", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                if (notice.isNotBlank()) item { Text(notice, color = PosGreen, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 4.dp)) }
                item {
                    Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Mouvement de stock", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            Text(selectedProduct?.let { "${it.title} · stock local : ${it.stock}" } ?: "Choisissez d'abord un produit dans la caisse.", color = Color.Gray, fontSize = 13.sp)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                FilterChip(selected = stockDirection == "in", onClick = { stockDirection = "in" }, label = { Text("Entrée / réapprovisionnement") })
                                Spacer(Modifier.width(8.dp)); FilterChip(selected = stockDirection == "out", onClick = { stockDirection = "out" }, label = { Text("Retrait / perte") })
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(value = stockQty, onValueChange = { stockQty = it.filter(Char::isDigit) }, label = { Text("Quantité") }, modifier = Modifier.weight(1f), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                                Button(onClick = { adjustStock() }, enabled = selectedProduct != null, colors = ButtonDefaults.buttonColors(containerColor = PosGreen)) { Text("Enregistrer") }
                            }
                        }
                    }
                }
                item {
                    Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Caisse du jour", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            Text("Espèces attendues : $expectedCash FCFA", color = PosGreen, fontWeight = FontWeight.SemiBold)
                            Text("Ventes espèces : ${todaySales.filter { it.paymentMethod == "cash" }.sumOf { it.total }} FCFA · Dépenses espèces : ${todayEvents.filter { it.eventType == "expense" && it.paymentMethod == "cash" }.sumOf { it.cashAmount }} FCFA", fontSize = 12.sp, color = Color.Gray)
                            lastClose?.let { Text("Dernière clôture : ${it.unitPrice} FCFA · écart ${it.unitPrice - expectedCash} FCFA", fontSize = 12.sp, color = if (it.unitPrice == expectedCash) PosGreen else Color(0xFFE68A00)) }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(value = openingAmount, onValueChange = { openingAmount = it.filter(Char::isDigit) }, label = { Text("Fond de caisse") }, modifier = Modifier.weight(1f), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                                Button(onClick = { recordCashEvent("cash_open", openingAmount); openingAmount = "" }, colors = ButtonDefaults.buttonColors(containerColor = PosGreen)) { Text("Ouvrir") }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(value = closingAmount, onValueChange = { closingAmount = it.filter(Char::isDigit) }, label = { Text("Espèces comptées") }, modifier = Modifier.weight(1f), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                                Button(onClick = { recordCashEvent("cash_close", closingAmount); closingAmount = "" }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF315A9B))) { Text("Clôturer") }
                            }
                            closingAmount.toIntOrNull()?.let { counted -> Text("Écart au prévisionnel : ${counted - expectedCash} FCFA", color = if (counted == expectedCash) PosGreen else Color(0xFFE68A00), fontSize = 13.sp) }
                        }
                    }
                }
                item {
                    Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Dépense", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            OutlinedTextField(value = expenseLabel, onValueChange = { expenseLabel = it }, label = { Text("Motif, ex. transport") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(value = expenseAmount, onValueChange = { expenseAmount = it.filter(Char::isDigit) }, label = { Text("Montant FCFA") }, modifier = Modifier.weight(1f), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                                Button(onClick = { recordExpense() }, colors = ButtonDefaults.buttonColors(containerColor = PosGreen)) { Text("Enregistrer") }
                            }
                        }
                    }
                }
                item {
                    Text("Suggestions de réapprovisionnement", fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp))
                    Text("Estimation simple sur les 30 derniers jours de ventes enregistrées.", fontSize = 12.sp, color = Color.Gray)
                }
                val since = Clock.System.now().toEpochMilliseconds() - 30L * 86_400_000L
                val sold = events.filter { it.eventType == "sale" && it.productId != null && it.occurredAt >= since }.groupBy { it.productId }
                val suggestions = products.mapNotNull { p ->
                    val history = sold[p.id].orEmpty()
                    if (history.size < 3) null else {
                        val suggested = (ceil(history.sumOf { it.quantity } / 30.0 * 7).toInt() - p.stock).coerceAtLeast(0)
                        if (suggested > 0) p to suggested else null
                    }
                }
                if (suggestions.isEmpty()) item { Text("Les suggestions apparaîtront après quelques ventes enregistrées.", color = Color.Gray, fontSize = 13.sp) }
                items(suggestions) { (product, amount) ->
                    Card(shape = RoundedCornerShape(12.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFFEFF7F1))) {
                        Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column { Text(product.title, fontWeight = FontWeight.SemiBold); Text("Stock restant : ${product.stock}", fontSize = 12.sp, color = Color.Gray) }
                            Text("Réapprovisionner ~${amount}", color = PosGreen, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                item { Text("Dernières ventes", fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp)) }
                val recentSales = events.filter { it.eventType == "sale" }.asReversed().take(20)
                if (recentSales.isEmpty()) item { Text("Aucune vente enregistrée.", color = Color.Gray) }
                items(recentSales, key = { it.eventId }) { event ->
                    Card(shape = RoundedCornerShape(12.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                        Column(Modifier.fillMaxWidth().padding(14.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(event.productName, fontWeight = FontWeight.SemiBold); Text("${event.total} FCFA", color = PosGreen, fontWeight = FontWeight.Bold)
                            }
                            Text("${event.quantity} × ${event.unitPrice} FCFA · ${event.customerName.ifBlank { "Client comptoir" }}", fontSize = 12.sp, color = Color.Gray)
                            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
                                Text(if (event.synced) "Synchronisé" else "En attente · ${event.receiptNumber}", fontSize = 11.sp, color = if (event.synced) PosGreen else Color(0xFFE68A00), modifier = Modifier.weight(1f))
                                TextButton(onClick = { shareText("TiK-Market — reçu ${event.receiptNumber}\n${event.productName} × ${event.quantity}\nTotal : ${event.total} FCFA\nClient : ${event.customerName.ifBlank { "Client comptoir" }}\nPaiement : ${event.paymentMethod}\n${if (event.synced) "Synchronisé" else "Ticket provisoire"}", "Reçu de vente") }) { Icon(Icons.Default.Share, null); Text("Partager") }
                                IconButton(onClick = { printReceipt(event) }) { Icon(Icons.Default.Print, "Imprimer le reçu") }
                            }
                            if (event.stockConflict) Text("Vérifiez le stock : une vente TiK-Market concurrente a été enregistrée pendant le mode hors ligne.", color = Color(0xFFB45309), fontSize = 11.sp)
                        }
                    }
                }
            }
        }
    }
}
