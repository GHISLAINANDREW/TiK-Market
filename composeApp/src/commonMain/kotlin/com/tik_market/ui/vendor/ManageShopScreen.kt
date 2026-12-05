package com.tik_market.ui.vendor

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tik_market.api.ApiClient
import com.tik_market.api.*
import com.tik_market.api.dto.*
import com.tik_market.theme.*
import com.tik_market.utils.LocalAppStrings
import com.tik_market.ui.components.rememberImagePickerLauncher
import com.tik_market.ui.components.decodeDataUrlToImageBitmap
import com.tik_market.ui.components.loadImageFromUrl
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.shape.CircleShape
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ManageShopScreen(
    onBack: () -> Unit,
    shopName: String,
    onSaveShop: (name: String, description: String, phone: String, location: String, category: String) -> Unit,
    onEditProduct: (productId: Int, title: String, description: String, price: String, comparePrice: String, category: String, stock: String, unit: String, imageUrl: String) -> Unit = { _, _, _, _, _, _, _, _, _ -> },
    onAddProductClick: () -> Unit = {},
    onPublishReel: () -> Unit = {},
    refreshSignal: Int = 0
) {
    BoxWithConstraints {
        val isCompact = maxWidth < 480.dp
        val ts = LocalAppStrings.current

    var products by remember { mutableStateOf<List<ApiProduct>>(emptyList()) }
    var myReels by remember { mutableStateOf<List<ApiReel>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var showEditForm by remember { mutableStateOf(false) }
    var deleteConfirm by remember { mutableStateOf<Int?>(null) }
    var deleteReelConfirm by remember { mutableStateOf<Int?>(null) }
    var shopId by remember { mutableStateOf(0) }
    var editName by remember { mutableStateOf("") }
    var editDescription by remember { mutableStateOf("") }
    var editPhone by remember { mutableStateOf("") }
    var editLocation by remember { mutableStateOf("") }
    var editCategory by remember { mutableStateOf("") }
    var editLogoUrl by remember { mutableStateOf<String?>(null) }
    var existingLogoBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    var editSaving by remember { mutableStateOf(false) }
    var editSuccess by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    var newImageBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    var newImageBase64 by remember { mutableStateOf<String?>(null) }
    var newImageFileName by remember { mutableStateOf("") }

    val imagePicker = rememberImagePickerLauncher { result ->
        if (result != null) {
            newImageBase64 = result.dataUrl
            newImageFileName = result.fileName
            newImageBitmap = decodeDataUrlToImageBitmap(result.dataUrl)
        }
    }

    // Product interaction dialog (likes, reviews, subscribers)
    var showInteractionDialog by remember { mutableStateOf(false) }
    var selectedProductForInteractions by remember { mutableStateOf<ApiProduct?>(null) }
    var interactionData by remember { mutableStateOf<ApiVendorInteractionsResponse?>(null) }
    var interactionLoading by remember { mutableStateOf(false) }
    var interactionTab by remember { mutableStateOf(0) }

    var isVerifiedShop by remember { mutableStateOf(false) }
    var kycStatusShop by remember { mutableStateOf("pending") }
    var cniFrontBase64 by remember { mutableStateOf<String?>(null) }
    var cniBackBase64 by remember { mutableStateOf<String?>(null) }
    var interiorBase64 by remember { mutableStateOf<String?>(null) }
    var exteriorBase64 by remember { mutableStateOf<String?>(null) }
    var signBase64 by remember { mutableStateOf<String?>(null) }
    var kycResubmitting by remember { mutableStateOf(false) }
    var kycResubmitMsg by remember { mutableStateOf<String?>(null) }

    // Load shop products and details
    LaunchedEffect(refreshSignal) {
        isLoading = true
        try {
            val shop = ApiClient.fetchShopByVendor()
            if (shop != null) {
                shopId = shop.id
                editName = shop.name
                editDescription = shop.description
                editPhone = shop.phone
                editLocation = shop.location
                editCategory = shop.category
                editLogoUrl = shop.logo
                isVerifiedShop = shop.isVerified
                kycStatusShop = shop.kycStatus ?: "pending"
                
                // Load logo bitmap if exists
                if (!shop.logo.isNullOrBlank()) {
                    existingLogoBitmap = loadImageFromUrl(shop.logo)
                }

                val allProducts = ApiClient.fetchProducts(includeInactive = true)
                products = allProducts.filter { it.shopId == shop.id }

                try {
                    myReels = ApiClient.fetchReels().filter { it.shopId == shop.id || it.isOwner }
                } catch (_: Exception) {}
            }
        } catch (_: Exception) { }
        isLoading = false
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(ts.manageShopTitle, fontWeight = FontWeight.SemiBold, fontSize = 18.sp) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = Color.White) } },
                actions = {
                    TextButton(onClick = { showEditForm = !showEditForm }) {
                        Text(
                            if (showEditForm) ts.done else ts.edit,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Green,
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White
                )
            )
        }
    ) { padding ->
        LazyColumn(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .background(Color(0xFFF5F5F5))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Shop info header
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White)
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.Store,
                                null,
                                Modifier.size(32.dp),
                                tint = Green
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(shopName, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                                Text(
                                    ts.productsCountLabel.replace("%d", products.size.toString()),
                                    fontSize = 13.sp,
                                    color = Color.Gray
                                )
                            }
                            if (!showEditForm) {
                                TextButton(onClick = { showEditForm = true }) {
                                    Text(ts.edit, color = Green, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        // Edit shop form
                        if (showEditForm) {
                            Spacer(Modifier.height(16.dp))
                            
                            // Shop Logo Edit
                            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                Box(
                                    modifier = Modifier
                                        .size(80.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFFF0F0F0))
                                        .border(1.dp, Green.copy(alpha = 0.5f), CircleShape)
                                        .clickable { imagePicker() },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (newImageBitmap != null) {
                                        Image(bitmap = newImageBitmap!!, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                                    } else if (existingLogoBitmap != null) {
                                        Image(bitmap = existingLogoBitmap!!, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                                    } else if (!editLogoUrl.isNullOrBlank()) {
                                        // Still loading or failed to load
                                        Box(Modifier.fillMaxSize().background(Color.LightGray), contentAlignment = Alignment.Center) {
                                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = Green)
                                        }
                                    } else {
                                        Icon(Icons.Default.AddPhotoAlternate, null, tint = Color.Gray)
                                    }
                                    
                                    // Camera Overlay
                                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomEnd) {
                                        Surface(Modifier.size(24.dp), shape = CircleShape, color = Green, shadowElevation = 2.dp) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(Icons.Default.CameraAlt, null, tint = Color.White, modifier = Modifier.size(14.dp))
                                            }
                                        }
                                    }
                                }
                            }
                            
                            Spacer(Modifier.height(16.dp))

                            OutlinedTextField(value = editName, onValueChange = { editName = it },
                                label = { Text(ts.editShopName) },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true, shape = RoundedCornerShape(12.dp),
                                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Green, focusedLabelColor = Green))
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(value = editDescription, onValueChange = { editDescription = it },
                                label = { Text(ts.description) },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 80.dp),
                                shape = RoundedCornerShape(12.dp),
                                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Green, focusedLabelColor = Green))
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(value = editPhone, onValueChange = { editPhone = it },
                                label = { Text(ts.phone) },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true, shape = RoundedCornerShape(12.dp),
                                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Green, focusedLabelColor = Green))
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(value = editLocation, onValueChange = { editLocation = it },
                                label = { Text(ts.editShopLocation) },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true, shape = RoundedCornerShape(12.dp),
                                trailingIcon = {
                                    val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current
                                    IconButton(onClick = { 
                                        if (editLocation.isNotBlank()) {
                                            val encoded = editLocation.replace(" ", "+")
                                            uriHandler.openUri("https://www.google.com/maps/search/?api=1&query=$encoded+Dschang+Cameroun")
                                        }
                                    }) {
                                        Icon(Icons.Default.LocationOn, null, tint = Green)
                                    }
                                },
                                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Green, focusedLabelColor = Green))
                            
                            // Suggestions de quartiers de Dschang
                            FlowRow(
                                modifier = Modifier.padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf("Centre-ville", "Campus A", "Campus B", "Foto", "Foréké", "Keleng").forEach { quartier ->
                                    FilterChip(
                                        selected = editLocation == quartier,
                                        onClick = { editLocation = quartier },
                                        label = { Text(quartier, fontSize = 11.sp) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = GreenSurface,
                                            selectedLabelColor = Green
                                        )
                                    )
                                }
                            }
                            Spacer(Modifier.height(12.dp))

                            if (editSuccess != null) {
                                Surface(
                                    Modifier.fillMaxWidth(),
                                    color = GreenSurface,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(editSuccess!!, color = Green, fontSize = 13.sp,
                                        modifier = Modifier.padding(12.dp))
                                }
                                Spacer(Modifier.height(8.dp))
                            }

                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        showEditForm = false
                                        editSuccess = null
                                        // Reload shop data
                                        scope.launch {
                                            try {
                                                val s = ApiClient.fetchShopByVendor()
                                                if (s != null) {
                                                    editName = s.name; editDescription = s.description
                                                    editPhone = s.phone; editLocation = s.location; editCategory = s.category
                                                }
                                            } catch (_: Exception) {}
                                        }
                                    },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp)
                                ) { Text(ts.cancel) }
                                Button(
                                    onClick = {
                                        scope.launch {
                                            editSaving = true
                                            editSuccess = null
                                            try {
                                                var finalLogoUrl = editLogoUrl
                                                if (newImageBase64 != null) {
                                                    finalLogoUrl = ApiClient.uploadImage(newImageBase64!!, newImageFileName)
                                                }
                                                
                                                ApiClient.updateShop(
                                                    shopId = shopId,
                                                    name = editName,
                                                    description = editDescription,
                                                    phone = editPhone,
                                                    location = editLocation,
                                                    category = editCategory,
                                                    imageUrl = finalLogoUrl
                                                )
                                                editSuccess = ts.shopUpdated
                                                editLogoUrl = finalLogoUrl
                                                newImageBase64 = null
                                                newImageBitmap = null
                                            } catch (e: Exception) {
                                                editSuccess = ts.shopUpdateError.replace("%s", e.message ?: "")
                                            }
                                            editSaving = false
                                        }
                                    },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = Green),
                                    enabled = !editSaving && editName.isNotBlank()
                                ) {
                                    if (editSaving) {
                                        CircularProgressIndicator(color = Color.White, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                    } else {
                                        Text(ts.save, color = Color.White, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // KYC Status & Re-upload Card for Vendor
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White)
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text("État du KYC & Validation Boutique", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                color = if (isVerifiedShop) Green.copy(alpha = 0.15f) else Orange.copy(alpha = 0.15f),
                                shape = RoundedCornerShape(4.dp)
                            ) {
                                Text(
                                    if (isVerifiedShop) "✅ Boutique Validée & Certifiée" else "⏳ KYC en attente de validation admin",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isVerifiedShop) Green else Orange,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        if (!isVerifiedShop) {
                            Spacer(Modifier.height(12.dp))
                            Text("Si votre KYC a été rejeté ou si vous souhaitez mettre à jour vos 5 photos justificatives (CNI Recto/Verso, Intérieur, Extérieur, Pancarte), vous pouvez les renvoyer ci-dessous :", fontSize = 12.sp, color = Color.Gray)
                            Spacer(Modifier.height(12.dp))

                            var cniFrontBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
                            var cniBackBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
                            var interiorBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
                            var exteriorBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
                            var signBitmap by remember { mutableStateOf<ImageBitmap?>(null) }

                            val pk1 = rememberImagePickerLauncher { if (it != null) { cniFrontBase64 = it.dataUrl; cniFrontBitmap = decodeDataUrlToImageBitmap(it.dataUrl) } }
                            val pk2 = rememberImagePickerLauncher { if (it != null) { cniBackBase64 = it.dataUrl; cniBackBitmap = decodeDataUrlToImageBitmap(it.dataUrl) } }
                            val pk3 = rememberImagePickerLauncher { if (it != null) { interiorBase64 = it.dataUrl; interiorBitmap = decodeDataUrlToImageBitmap(it.dataUrl) } }
                            val pk4 = rememberImagePickerLauncher { if (it != null) { exteriorBase64 = it.dataUrl; exteriorBitmap = decodeDataUrlToImageBitmap(it.dataUrl) } }
                            val pk5 = rememberImagePickerLauncher { if (it != null) { signBase64 = it.dataUrl; signBitmap = decodeDataUrlToImageBitmap(it.dataUrl) } }

                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Box(Modifier.weight(1f)) { VendorPhotoPreviewBox("1. CNI Recto", cniFrontBitmap) { pk1() } }
                                Box(Modifier.weight(1f)) { VendorPhotoPreviewBox("2. CNI Verso", cniBackBitmap) { pk2() } }
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Box(Modifier.weight(1f)) { VendorPhotoPreviewBox("3. Intérieur", interiorBitmap) { pk3() } }
                                Box(Modifier.weight(1f)) { VendorPhotoPreviewBox("4. Extérieur", exteriorBitmap) { pk4() } }
                            }
                            Spacer(Modifier.height(8.dp))
                            VendorPhotoPreviewBox("5. Pancarte / Enseigne", signBitmap) { pk5() }

                            Spacer(Modifier.height(12.dp))
                            if (kycResubmitMsg != null) {
                                Text(kycResubmitMsg!!, color = if (kycResubmitMsg!!.startsWith("✅")) Green else Color.Red, fontSize = 12.sp)
                                Spacer(Modifier.height(6.dp))
                            }
                            Button(
                                onClick = {
                                    scope.launch {
                                        kycResubmitting = true
                                        kycResubmitMsg = null
                                        try {
                                            val shopInfo = ApiClient.fetchShopByVendor()
                                            var fUrl = shopInfo?.cniFront
                                            var bUrl = shopInfo?.cniBack
                                            var iUrl = shopInfo?.interiorPhoto
                                            var eUrl = shopInfo?.exteriorPhoto
                                            var sUrl = shopInfo?.signPhoto

                                            if (cniFrontBase64 != null) fUrl = ApiClient.uploadImage(cniFrontBase64!!, "cni_front.jpg")
                                            if (cniBackBase64 != null) bUrl = ApiClient.uploadImage(cniBackBase64!!, "cni_back.jpg")
                                            if (interiorBase64 != null) iUrl = ApiClient.uploadImage(interiorBase64!!, "interior.jpg")
                                            if (exteriorBase64 != null) eUrl = ApiClient.uploadImage(exteriorBase64!!, "exterior.jpg")
                                            if (signBase64 != null) sUrl = ApiClient.uploadImage(signBase64!!, "sign.jpg")

                                            ApiClient.updateShop(
                                                shopId = shopId,
                                                cniFront = fUrl,
                                                cniBack = bUrl,
                                                interiorPhoto = iUrl,
                                                exteriorPhoto = eUrl,
                                                signPhoto = sUrl,
                                                kycStatus = "pending"
                                            )
                                            kycResubmitMsg = "✅ Photos renvoyées avec succès pour validation !"
                                        } catch (e: Exception) {
                                            kycResubmitMsg = "❌ Erreur: ${e.message}"
                                        }
                                        kycResubmitting = false
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().height(44.dp),
                                enabled = !kycResubmitting,
                                colors = ButtonDefaults.buttonColors(containerColor = Orange)
                            ) {
                                if (kycResubmitting) CircularProgressIndicator(color = Color.White, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                else Text("Renvoyer les photos pour validation", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                        }
                    }
                }
            }

            // Products header + Add Product Button
            item {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            ts.products,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            ts.articlesCount.replace("%d", products.size.toString()),
                            fontSize = 12.sp,
                            color = Color.Gray
                        )
                    }

                    Button(
                        onClick = onAddProductClick,
                        colors = ButtonDefaults.buttonColors(containerColor = Green),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Add, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Ajouter un nouveau produit", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            if (isLoading) {
                item {
                    Box(
                        Modifier.fillMaxWidth().height(100.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = Green)
                    }
                }
            } else if (products.isEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White)
                    ) {
                        Column(
                            Modifier.fillMaxWidth().padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                Icons.Default.Store,
                                null,
                                Modifier.size(48.dp),
                                tint = Color.LightGray
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                ts.noProducts,
                                fontSize = 16.sp,
                                color = Color.Gray
                            )
                            Text(
                                ts.addFirstProductHint,
                                fontSize = 13.sp,
                                color = Color.LightGray
                            )
                        }
                    }
                }
            } else {
                // List products with delete buttons
                items(products) { prod ->
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        modifier = Modifier.clickable {
                            selectedProductForInteractions = prod
                            interactionLoading = true
                            showInteractionDialog = true
                            scope.launch {
                                try {
                                    interactionData = ApiClient.fetchVendorInteractions(prod.id)
                                } catch (_: Exception) {
                                    interactionData = null
                                }
                                interactionLoading = false
                            }
                        }
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Icon placeholder
                            Box(
                                Modifier
                                    .size(48.dp)
                                    .background(GreenSurface, RoundedCornerShape(8.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    prod.title.take(2).uppercase(),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                    color = Green
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    prod.title,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 14.sp
                                )
                                Text(
                                    "${prod.price} FCFA • ${prod.stock} ${ts.inStockShort}",
                                    fontSize = 12.sp,
                                    color = Color.Gray
                                )
                                // Vente Flash toggle
                                val isFlash = prod.comparePrice != null && prod.comparePrice > prod.price
                                FilterChip(
                                    selected = isFlash,
                                    onClick = {
                                        scope.launch {
                                            try {
                                                val newComparePrice = if (isFlash) null else (prod.price * 1.25).toInt()
                                                ApiClient.updateProduct(
                                                    productId = prod.id,
                                                    title = prod.title,
                                                    description = prod.description,
                                                    price = prod.price.toDouble(),
                                                    comparePrice = newComparePrice?.toDouble(),
                                                    category = prod.category,
                                                    stock = prod.stock,
                                                    unit = prod.unit,
                                                    imageUrl = prod.imageUrl,
                                                    isStory = prod.isStory
                                                )
                                                val shop = ApiClient.fetchShopByVendor()
                                                if (shop != null) {
                                                    products = ApiClient.fetchProducts(includeInactive = true).filter { it.shopId == shop.id }
                                                }
                                            } catch (_: Exception) {}
                                        }
                                    },
                                    label = { Text(if (isFlash) "⚡ Vente Flash (ON)" else "⚡ Vente Flash", fontSize = 10.sp, fontWeight = FontWeight.Bold) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = Orange,
                                        selectedLabelColor = Color.White
                                    ),
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                            }
                            // Delete button
                            if (deleteConfirm == prod.id) {
                                Row {
                                    TextButton(onClick = { deleteConfirm = null }) {
                                        Text(ts.cancel, color = Color.Gray, fontSize = 12.sp)
                                    }
                                    TextButton(onClick = {
                                        scope.launch {
                                            try {
                                                ApiClient.deleteProduct(prod.id)
                                                products = products.filter { it.id != prod.id }
                                            } catch (_: Exception) { }
                                            deleteConfirm = null
                                        }
                                    }) {
                                        Text(ts.confirm, color = RedAccent, fontSize = 12.sp)
                                    }
                                }
                            } else {
                                Row {
                                    // Edit button
                                    IconButton(onClick = {
                                        onEditProduct(
                                            prod.id, prod.title, prod.description,
                                            prod.price.toString(), (prod.comparePrice ?: 0).toString(),
                                            prod.category, prod.stock.toString(), prod.unit, prod.imageUrl
                                        )
                                    }) {
                                        Icon(Icons.Default.Edit, null, Modifier.size(20.dp), tint = Green)
                                    }
                                    // Delete button
                                    IconButton(onClick = { deleteConfirm = prod.id }) {
                                        Icon(
                                            Icons.Default.Delete,
                                            null,
                                            Modifier.size(20.dp),
                                            tint = RedAccent.copy(alpha = 0.7f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // ─── Reels & Vidéos Section ───
            item {
                Spacer(Modifier.height(16.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("🎬 Mes Reels & Vidéos", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text("${myReels.size} vidéos publiées", fontSize = 12.sp, color = Color.Gray)
                    }
                    Button(
                        onClick = onPublishReel,
                        colors = ButtonDefaults.buttonColors(containerColor = Green),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Movie, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Publier un Reel", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            if (myReels.isEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White)
                    ) {
                        Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                            Text("Aucun reel publié. Publiez une courte vidéo pour booster vos ventes !", color = Color.Gray, fontSize = 13.sp)
                        }
                    }
                }
            } else {
                items(myReels) { reel ->
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White)
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Movie, null, Modifier.size(36.dp), tint = Green)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(reel.description.ifBlank { "Reel vidéo" }, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1)
                                Text("❤️ ${reel.likeCount} J'aime", fontSize = 12.sp, color = Color.Gray)
                            }
                            IconButton(onClick = {
                                scope.launch {
                                    try {
                                        ApiClient.deleteReel(reel.id)
                                        myReels = myReels.filter { it.id != reel.id }
                                    } catch (_: Exception) {}
                                }
                            }) {
                                Icon(Icons.Default.Delete, null, tint = RedAccent)
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }

    // ─── Product Interaction Dialog (Likes, Avis, Abonnés) ───
    if (showInteractionDialog && selectedProductForInteractions != null) {
        AlertDialog(
            onDismissRequest = { showInteractionDialog = false },
            title = {
                Column {
                    Text(selectedProductForInteractions!!.title, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text(ts.interactionsCustomers, fontSize = 12.sp, color = Color.Gray)
                }
            },
            text = {
                Column(modifier = Modifier.width(350.dp).heightIn(max = 400.dp)) {
                    if (interactionLoading) {
                        Box(Modifier.fillMaxWidth().height(100.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = Green, modifier = Modifier.size(24.dp))
                        }
                    } else {
                        // Tabs: Likes | Avis | Abonnés
                        TabRow(selectedTabIndex = interactionTab, containerColor = Color.White, contentColor = Green) {
                            val likesCount = interactionData?.likes?.size ?: 0
                            val reviewsCount = interactionData?.reviews?.size ?: 0
                            val subsCount = interactionData?.subscribers?.size ?: 0
                            Tab(selected = interactionTab == 0, onClick = { interactionTab = 0 }, text = { Text("❤️ $likesCount", fontSize = 12.sp) })
                            Tab(selected = interactionTab == 1, onClick = { interactionTab = 1 }, text = { Text("⭐ $reviewsCount", fontSize = 12.sp) })
                            Tab(selected = interactionTab == 2, onClick = { interactionTab = 2 }, text = { Text("👥 $subsCount", fontSize = 12.sp) })
                        }
                        Spacer(Modifier.height(8.dp))

                        when (interactionTab) {
                            0 -> { // Likes
                                val likes = interactionData?.likes ?: emptyList()
                                if (likes.isEmpty()) {
                                    Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Icon(Icons.Default.FavoriteBorder, null, tint = Color.LightGray, modifier = Modifier.size(32.dp))
                                            Spacer(Modifier.height(4.dp))
                                            Text(ts.noLikes, color = Color.Gray, fontSize = 13.sp)
                                        }
                                    }
                                } else {
                                    LazyColumn(modifier = Modifier.heightIn(max = 300.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        items(likes) { like ->
                                            Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(8.dp), color = Color(0xFFF5F5F5)) {
                                                Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                                    Icon(Icons.Default.Person, null, modifier = Modifier.size(24.dp), tint = Green)
                                                    Spacer(Modifier.width(8.dp))
                                                    Column(Modifier.weight(1f)) {
                                                        Text(like.name, fontWeight = FontWeight.Medium, fontSize = 13.sp)
                                                        Text(like.email, fontSize = 11.sp, color = Color.Gray)
                                                    }
                                                    Text(like.likedAt.take(10), fontSize = 10.sp, color = Color.Gray)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            1 -> { // Reviews / Avis
                                val reviews = interactionData?.reviews ?: emptyList()
                                if (reviews.isEmpty()) {
                                    Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Icon(Icons.Default.StarBorder, null, tint = Color.LightGray, modifier = Modifier.size(32.dp))
                                            Spacer(Modifier.height(4.dp))
                                            Text(ts.noReviews, color = Color.Gray, fontSize = 13.sp)
                                        }
                                    }
                                } else {
                                    LazyColumn(modifier = Modifier.heightIn(max = 300.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        items(reviews) { review ->
                                            Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(8.dp), color = Color(0xFFF5F5F5)) {
                                                Column(Modifier.padding(8.dp)) {
                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        Icon(Icons.Default.Person, null, modifier = Modifier.size(20.dp), tint = Green)
                                                        Spacer(Modifier.width(6.dp))
                                                        Text(review.userName, fontWeight = FontWeight.Medium, fontSize = 13.sp, modifier = Modifier.weight(1f))
                                                        Text("${review.rating}/5", fontSize = 12.sp, color = Color(0xFFFF9800), fontWeight = FontWeight.Bold)
                                                    }
                                                    if (review.comment.isNotBlank()) {
                                                        Spacer(Modifier.height(4.dp))
                                                        Text(review.comment, fontSize = 12.sp, color = Color.DarkGray)
                                                    }
                                                    Spacer(Modifier.height(2.dp))
                                                    Text(review.createdAt.take(10), fontSize = 10.sp, color = Color.Gray)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            2 -> { // Abonnés (subscribers)
                                val subs = interactionData?.subscribers ?: emptyList()
                                if (subs.isEmpty()) {
                                    Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Icon(Icons.Default.PeopleOutline, null, tint = Color.LightGray, modifier = Modifier.size(32.dp))
                                            Spacer(Modifier.height(4.dp))
                                            Text(ts.noSubscribers, color = Color.Gray, fontSize = 13.sp)
                                        }
                                    }
                                } else {
                                    LazyColumn(modifier = Modifier.heightIn(max = 300.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        items(subs) { sub ->
                                            Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(8.dp), color = Color(0xFFF5F5F5)) {
                                                Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                                    Icon(Icons.Default.Person, null, modifier = Modifier.size(24.dp), tint = Green)
                                                    Spacer(Modifier.width(8.dp))
                                                    Column(Modifier.weight(1f)) {
                                                        Text(sub.name, fontWeight = FontWeight.Medium, fontSize = 13.sp)
                                                        Text(sub.email, fontSize = 11.sp, color = Color.Gray)
                                                    }
                                                    Text(sub.subscribedAt.take(10), fontSize = 10.sp, color = Color.Gray)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showInteractionDialog = false }) { Text(ts.close) }
            }
        )
    }
    } // BoxWithConstraints
}

@Composable
fun VendorPhotoPreviewBox(title: String, bitmap: ImageBitmap?, onPick: () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(title, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Color.DarkGray)
        Spacer(Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(90.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFFEFEFEF))
                .border(1.dp, if (bitmap != null) Green else Color.LightGray, RoundedCornerShape(8.dp))
                .clickable { onPick() },
            contentAlignment = Alignment.Center
        ) {
            if (bitmap != null) {
                Image(bitmap = bitmap, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.AddPhotoAlternate, null, tint = Green, modifier = Modifier.size(24.dp))
                    Text("Appuyer pour changer", fontSize = 9.sp, color = Green)
                }
            }
        }
    }
}
