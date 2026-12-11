package com.tik_market.ui.home

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tik_market.api.*
import com.tik_market.api.dto.*
import com.tik_market.data.models.Product
import com.tik_market.theme.*
import com.tik_market.ui.components.*
import com.tik_market.ui.home.components.*
import com.tik_market.ui.home.components.HomeLiveShopping
import com.tik_market.ui.story.StoryItem
import com.tik_market.utils.LocalAppStrings
import com.tik_market.utils.format
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    onProductClick: (Product) -> Unit,
    onAddToCart: (Product) -> Unit,
    onCartClick: () -> Unit,
    onVendorClick: () -> Unit,
    onShopsClick: () -> Unit,
    onNotificationsClick: () -> Unit = {},
    onLiveClick: (Int) -> Unit = {},
    onImageSearchClick: () -> Unit = {},
    cartCount: Int,
    notificationCount: Int = 0,
    selectedShopName: String? = null,
    onClearShopFilter: () -> Unit = {},
    onError: (String) -> Unit = {},
    comparisonCount: Int = 0,
    onCompareClick: () -> Unit = {},
    searchHistory: List<String> = emptyList(),
    onSearchQuerySubmit: (String) -> Unit = {},
    isLoggedIn: Boolean = false,
    userRole: String = "buyer",
    onStoryClick: (List<StoryItem>, Int) -> Unit = { _, _ -> },
    onAddStory: (String, String, String?) -> Unit = { _, _, _ -> },
    refreshSignal: Int = 0,
    cachedProducts: List<Product> = emptyList(),
    cachedCategories: List<String> = emptyList(),
    wishlistProductIds: Set<Int> = emptySet(),
    onCacheData: (products: List<Product>, categories: List<String>, wishlist: Set<Int>) -> Unit = { _, _, _ -> },
    overrideCity: String? = null
) {
    val scope = rememberCoroutineScope()
    val viewModel = remember {
        HomeViewModel(
            scope = scope,
            initialProducts = cachedProducts,
            initialCategories = cachedCategories,
            initialWishlist = wishlistProductIds,
            onCacheData = onCacheData
        )
    }
    
    val state = viewModel.state
    val s = LocalAppStrings.current
    val cityColors = LocalCityColors.current
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary

    var isSearchFocused by remember { mutableStateOf(false) }
    var showFilters by remember { mutableStateOf(false) }
    var viewedStoryIds by remember { mutableStateOf<Set<Int>>(emptySet()) }

    // Navigation & Story creation states
    var showStoryTypeDialog by remember { mutableStateOf(false) }
    var pendingStoryDataUrl by remember { mutableStateOf<String?>(null) }
    var pendingStoryFileName by remember { mutableStateOf<String?>(null) }
    var showCaptionDialog by remember { mutableStateOf(false) }
    var storyCaption by remember { mutableStateOf("") }
    var showTextStoryDialog by remember { mutableStateOf(false) }
    var textStoryContent by remember { mutableStateOf("") }
    var textStoryColor by remember { mutableStateOf(primary) }
    var textStoryTextColor by remember { mutableStateOf(Color.White) }
    var selectedTrendingSound by remember { mutableStateOf<String?>(null) }
    var showVoiceStoryDialog by remember { mutableStateOf(false) }
    var voiceStoryMessage by remember { mutableStateOf("") }

    val pickPhoto = rememberMediaPickerLauncher(allowVideo = false) { result ->
        if (result != null) {
            pendingStoryDataUrl = result.dataUrl
            pendingStoryFileName = result.fileName
            showCaptionDialog = true
        }
    }
    val pickVideo = rememberMediaPickerLauncher(allowVideo = true, videoOnly = true) { result ->
        if (result != null) {
            pendingStoryDataUrl = result.dataUrl
            pendingStoryFileName = result.fileName
            showCaptionDialog = true
        }
    }
    val pickAudio = rememberAudioPickerLauncher { result ->
        if (result != null) {
            pendingStoryDataUrl = result.dataUrl
            pendingStoryFileName = result.fileName
            showCaptionDialog = true
        }
    }

    // Effects
    LaunchedEffect(overrideCity, isLoggedIn) {
        if (!isLoggedIn) {
            viewModel.setLocation(null)
            return@LaunchedEffect
        }
        if (!overrideCity.isNullOrBlank()) {
            viewModel.setLocation(overrideCity)
            return@LaunchedEffect
        }
        com.tik_market.utils.getCurrentLocationName { city ->
            viewModel.setLocation(city)
        }
    }

    LaunchedEffect(refreshSignal) {
        viewModel.loadAll(isLoggedIn, force = true)
    }

    LaunchedEffect(viewModel.searchQuery, viewModel.selectedCategory, viewModel.minPrice, viewModel.maxPrice, viewModel.sortBy) {
        if (viewModel.searchQuery.isNotEmpty()) delay(300)
        viewModel.loadProducts(isLoggedIn)
    }

    LaunchedEffect(state.error) {
        state.error?.let {
            onError(it)
            viewModel.clearError()
        }
    }

    val filteredProducts = state.products.filter { p ->
        (selectedShopName == null || p.shopName == selectedShopName)
    }

    val searchPlaceholders = listOf("HG shop le meilleur...", "Rechercher un produit...", "Pagne Wax élégant...", "Smartphone Samsung...", "Boutique de Will...")
    var placeholderIndex by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) { while(true) { delay(3500); placeholderIndex = (placeholderIndex + 1) % searchPlaceholders.size } }

    BoxWithConstraints {
        val screenWidth = maxWidth
        Scaffold(
            floatingActionButton = {
                if (comparisonCount > 0) {
                    ExtendedFloatingActionButton(
                        onClick = onCompareClick,
                        icon = { Icon(Icons.Default.CompareArrows, null) },
                        text = { Text(s.compareCta.format(comparisonCount)) },
                        containerColor = MaterialTheme.colorScheme.secondary,
                        contentColor = Color.White
                    )
                }
            },
            topBar = {
                HomeTopBar(
                    marketName = viewModel.marketName,
                    isLoggedIn = isLoggedIn,
                    userRole = userRole,
                    notificationCount = notificationCount,
                    cartCount = cartCount,
                    selectedShopName = selectedShopName,
                    cityColors = cityColors,
                    onVendorClick = onVendorClick,
                    onNotificationsClick = onNotificationsClick,
                    onCartClick = onCartClick,
                    onShopsClick = onShopsClick,
                    onClearShopFilter = onClearShopFilter,
                    onRefresh = { viewModel.refresh(isLoggedIn) },
                    isRefreshing = state.isRefreshing
                )
            }
        ) { padding ->
            val pullRefreshState = rememberPullToRefreshState()
            PullToRefreshBox(
                isRefreshing = state.isRefreshing,
                onRefresh = { viewModel.refresh(isLoggedIn) },
                state = pullRefreshState,
                modifier = Modifier.fillMaxSize().padding(padding),
                indicator = {
                    PullToRefreshDefaults.Indicator(
                        state = pullRefreshState,
                        isRefreshing = state.isRefreshing,
                        modifier = Modifier.align(Alignment.TopCenter)
                    )
                }
            ) {
                LazyColumn(Modifier.fillMaxSize().background(BackgroundViolet)) {
                    item {
                        SearchBarSection(
                            query = viewModel.searchQuery,
                            onQueryChange = { viewModel.onSearchQueryChange(it); if (it.isNotEmpty()) onSearchQuerySubmit(it) },
                            placeholder = searchPlaceholders[placeholderIndex % searchPlaceholders.size],
                            primary = primary,
                            onFocusChanged = { isSearchFocused = it },
                            onImageSearchClick = onImageSearchClick
                        )
                    }

                    if (com.tik_market.utils.isWebPlatform()) {
                        item {
                            Surface(
                                color = Color(0xFF1B5E20),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                        Icon(Icons.Default.Android, null, tint = Color.White, modifier = Modifier.size(22.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Column {
                                            Text("Application Android TiK-Market", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                            Text("Téléchargez l'APK officiel pour votre téléphone", color = Color.White.copy(alpha = 0.8f), fontSize = 10.sp)
                                        }
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Button(
                                        onClick = {
                                            com.tik_market.utils.downloadFile(
                                                "https://github.com/GHISLAINANDREW/TiK-Market/releases/latest/download/TiK-Market_latest.apk",
                                                "TiK-Market_latest.apk"
                                            )
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF1B5E20)),
                                        shape = RoundedCornerShape(20.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)
                                    ) {
                                        Icon(Icons.Default.Download, null, modifier = Modifier.size(12.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Télécharger APK", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }

                    item {
                        HomeStories(
                            stories = state.stories,
                            userRole = userRole,
                            viewedStoryIds = viewedStoryIds,
                            isLoading = state.isLoading,
                            onStoryClick = { groupItems, index ->
                                viewedStoryIds = viewedStoryIds + groupItems.map { g -> g.storyId }
                                onStoryClick(groupItems, index)
                            },
                            onAddStoryClick = { showStoryTypeDialog = true }
                        )
                    }

                    // item {
                    //     HomeLiveShopping(
                    //         streams = state.liveStreams,
                    //         onStreamClick = onLiveClick
                    //     )
                    // }

                    item {
                        HomeHero(
                            heroItems = state.heroItems,
                            screenWidth = screenWidth,
                            cityName = viewModel.userLocationName
                        )
                    }

                    item {
                        SectionTitle(
                            title = "Découvrir",
                            count = filteredProducts.size,
                            articlesText = s.articlesCount
                        )
                    }

                    item {
                        HomeCategories(
                            categories = state.categories,
                            selectedCategory = viewModel.selectedCategory,
                            onCategoryClick = { viewModel.onCategoryChange(it) }
                        )
                    }

                    item {
                        FiltersSection(
                            showFilters = showFilters,
                            minPrice = viewModel.minPrice,
                            maxPrice = viewModel.maxPrice,
                            sortBy = viewModel.sortBy,
                            onToggleFilters = { showFilters = !showFilters },
                            onMinPriceChange = { viewModel.minPrice = it.filter { c -> c.isDigit() } },
                            onMaxPriceChange = { viewModel.maxPrice = it.filter { c -> c.isDigit() } },
                            onSortByChange = { viewModel.sortBy = it },
                            onReset = { viewModel.minPrice = ""; viewModel.maxPrice = ""; viewModel.sortBy = "newest" },
                            primary = primary
                        )
                    }

                    FlashSalesSection(
                        products = state.products,
                        wishlistIds = state.wishlistIds,
                        onProductClick = onProductClick,
                        onAddToCart = onAddToCart,
                        onToggleFavorite = { viewModel.toggleFavorite(it) }
                    )

                    if (state.isLoading && state.products.isEmpty()) {
                        item {
                            FlowRow(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                repeat(6) { ProductShimmer() }
                            }
                        }
                    } else if (filteredProducts.isEmpty()) {
                        item { EmptyState(Icons.Default.Inventory, "Aucun produit trouvé") }
                    } else {
                        val columns = if (screenWidth < 600.dp) 2 else if (screenWidth < 900.dp) 3 else 4
                        item {
                            HomeProductGrid(
                                products = filteredProducts,
                                columns = columns,
                                wishlistIds = state.wishlistIds,
                                onProductClick = onProductClick,
                                onAddToCart = onAddToCart,
                                onToggleFavorite = { viewModel.toggleFavorite(it) }
                            )
                        }
                    }
                    item { Spacer(Modifier.height(80.dp)) }
                }
            }
        }

        // Dialogs
        HomeDialogs(
            showStoryTypeDialog = showStoryTypeDialog,
            onDismissStoryType = { showStoryTypeDialog = false },
            onPickPhoto = { showStoryTypeDialog = false; pickPhoto() },
            onPickVideo = { showStoryTypeDialog = false; pickVideo() },
            onPickAudio = { showStoryTypeDialog = false; pickAudio() },
            onTextStory = { showStoryTypeDialog = false; showTextStoryDialog = true },
            onVoiceStory = { showStoryTypeDialog = false; showVoiceStoryDialog = true },
            showCaptionDialog = showCaptionDialog,
            onDismissCaption = { showCaptionDialog = false },
            storyCaption = storyCaption,
            onCaptionChange = { storyCaption = it },
            selectedTrendingSound = selectedTrendingSound,
            onTrendingSoundChange = { selectedTrendingSound = it },
            onPublishMediaStory = { 
                showCaptionDialog = false
                val dataUrl = pendingStoryDataUrl
                val fileName = pendingStoryFileName
                if (dataUrl != null && fileName != null) {
                    val finalCaption = (storyCaption.trim()) + if (!selectedTrendingSound.isNullOrBlank()) "||AUDIO:$selectedTrendingSound" else ""
                    onAddStory(dataUrl, fileName, finalCaption.ifBlank { null })
                }
                storyCaption = ""
                selectedTrendingSound = null
            },
            showTextStoryDialog = showTextStoryDialog,
            onDismissTextStory = { showTextStoryDialog = false },
            textStoryContent = textStoryContent,
            onTextStoryContentChange = { textStoryContent = it },
            textStoryBgColor = textStoryColor,
            onTextStoryBgColorChange = { textStoryColor = it },
            textStoryTextColor = textStoryTextColor,
            onTextStoryTextColorChange = { textStoryTextColor = it },
            onPublishTextStory = {
                showTextStoryDialog = false
                val bgHex = colorToHex(textStoryColor)
                val textHex = colorToHex(textStoryTextColor)
                val colorPayload = "$bgHex|$textHex${if (!selectedTrendingSound.isNullOrBlank()) "|$selectedTrendingSound" else ""}"
                onAddStory(colorPayload, "text", textStoryContent)
                textStoryContent = ""
                selectedTrendingSound = null
            },
            showVoiceStoryDialog = showVoiceStoryDialog,
            onDismissVoiceStory = { showVoiceStoryDialog = false },
            voiceStoryMessage = voiceStoryMessage,
            onVoiceStoryMessageChange = { voiceStoryMessage = it },
            onPublishVoiceStory = { recordedAudioDataUrl ->
                showVoiceStoryDialog = false
                val audioUrl = recordedAudioDataUrl
                    ?: selectedTrendingSound
                    ?: "https://assets.mixkit.co/music/preview/mixkit-feeling-happy-5.mp3"
                onAddStory(audioUrl, "voice", voiceStoryMessage.ifBlank { "Message vocal 🎙️" })
                voiceStoryMessage = ""
                selectedTrendingSound = null
            }
        )
    }
}

@Composable
private fun HomeTopBar(
    marketName: String,
    isLoggedIn: Boolean,
    userRole: String,
    notificationCount: Int,
    cartCount: Int,
    selectedShopName: String?,
    cityColors: CityColors,
    onVendorClick: () -> Unit,
    onNotificationsClick: () -> Unit,
    onCartClick: () -> Unit,
    onShopsClick: () -> Unit,
    onClearShopFilter: () -> Unit,
    onRefresh: () -> Unit,
    isRefreshing: Boolean
) {
    val s = LocalAppStrings.current
    
    Box(Modifier.background(cityColors.gradient).shadow(2.dp).statusBarsPadding()) {
        Column(Modifier.fillMaxWidth()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(marketName, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = Color.White)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!isLoggedIn) {
                        Button(
                            onClick = onVendorClick,
                            colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.2f)),
                            shape = RoundedCornerShape(18.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 2.dp),
                            modifier = Modifier.height(30.dp)
                        ) {
                            Text(s.registerShort, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    } else if (userRole == "vendor") {
                        Button(
                            onClick = onVendorClick,
                            colors = ButtonDefaults.buttonColors(containerColor = Amber.copy(alpha = 0.25f)),
                            shape = RoundedCornerShape(18.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                            modifier = Modifier.height(30.dp)
                        ) {
                            Icon(Icons.Default.Storefront, null, modifier = Modifier.size(14.dp), tint = Amber)
                            Spacer(Modifier.width(4.dp))
                            Text(s.shop, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    
                    Spacer(Modifier.width(6.dp))
                    
                    BadgedBox(badge = { if (notificationCount > 0) Badge { Text("$notificationCount", fontSize = 9.sp) } }) {
                        IconButton(onClick = onNotificationsClick, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Default.Notifications, "Notifications", tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                    }
                    
                    BadgedBox(badge = { if (cartCount > 0) Badge { Text("$cartCount", fontSize = 9.sp) } }) {
                        IconButton(onClick = onCartClick, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Default.ShoppingCart, "Panier", tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }

            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(24.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf(s.products, s.shop).forEach { tab ->
                    val isSelected = (tab == s.products && selectedShopName == null) || (tab == s.shop && selectedShopName != null)
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.clickable {
                            if (tab == s.shop) onShopsClick()
                            else onClearShopFilter()
                        }
                    ) {
                        Text(tab, fontSize = 13.sp, fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal, color = Color.White)
                        if (isSelected) {
                            Box(Modifier.width(16.dp).height(2.dp).background(cityColors.secondary, RoundedCornerShape(1.dp)))
                        } else {
                            Spacer(Modifier.height(2.dp))
                        }
                    }
                }
                Spacer(Modifier.weight(1f))
                Icon(Icons.Default.Search, null, tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.height(2.dp))
        }
    }
}

@Composable
private fun SearchBarSection(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    primary: Color,
    onFocusChanged: (Boolean) -> Unit,
    onImageSearchClick: () -> Unit
) {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = { Text(placeholder, style = MaterialTheme.typography.bodySmall) },
            leadingIcon = { Icon(Icons.Default.Search, null, tint = TextSecondary, modifier = Modifier.size(18.dp)) },
            trailingIcon = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(Icons.Default.Clear, null, tint = TextSecondary, modifier = Modifier.size(18.dp))
                        }
                    }
                    IconButton(onClick = { com.tik_market.ui.chat.startSpeechToText { text -> if (text.isNotBlank()) onQueryChange(text) } }) {
                        Icon(Icons.Default.Mic, "Recherche vocale", tint = primary, modifier = Modifier.size(20.dp))
                    }
                    IconButton(onClick = onImageSearchClick) {
                        Icon(Icons.Default.CameraAlt, "Recherche par image", tint = Orange, modifier = Modifier.size(22.dp))
                    }
                }
            },
            modifier = Modifier.fillMaxWidth().onFocusChanged { onFocusChanged(it.isFocused) },
            shape = RoundedCornerShape(28.dp),
            colors = OutlinedTextFieldDefaults.colors(
                unfocusedBorderColor = Color.Transparent,
                focusedBorderColor = primary,
                unfocusedContainerColor = CardWhite,
                focusedContainerColor = CardWhite
            ),
            singleLine = true,
            textStyle = TextStyle(fontSize = 13.sp)
        )
    }
}

@Composable
private fun SectionTitle(title: String, count: Int, articlesText: String) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = TextPrimary)
        Text(articlesText.format(count), style = MaterialTheme.typography.bodySmall, color = TextSecondary)
    }
}

@Composable
private fun FiltersSection(
    showFilters: Boolean,
    minPrice: String,
    maxPrice: String,
    sortBy: String,
    onToggleFilters: () -> Unit,
    onMinPriceChange: (String) -> Unit,
    onMaxPriceChange: (String) -> Unit,
    onSortByChange: (String) -> Unit,
    onReset: () -> Unit,
    primary: Color
) {
    val s = LocalAppStrings.current
    
    Surface(
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        color = CardWhite,
        shape = RoundedCornerShape(12.dp),
        tonalElevation = 0.5.dp
    ) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(s.filters, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = TextPrimary)
                Spacer(Modifier.weight(1f))
                if (showFilters) {
                    TextButton(onClick = onReset) {
                        Text(s.reset, fontSize = 12.sp, color = MaterialTheme.colorScheme.secondary)
                    }
                }
                IconButton(onClick = onToggleFilters) {
                    Icon(Icons.Outlined.FilterList, null, tint = if (showFilters) MaterialTheme.colorScheme.secondary else TextSecondary)
                }
            }
            AnimatedVisibility(visible = showFilters) {
                Column {
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = minPrice,
                            onValueChange = onMinPriceChange,
                            placeholder = { Text("Min CFA", fontSize = 12.sp) },
                            modifier = Modifier.weight(1f).height(52.dp),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            textStyle = TextStyle(fontSize = 13.sp),
                            colors = OutlinedTextFieldDefaults.colors(
                                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                                focusedContainerColor = MaterialTheme.colorScheme.surface
                            )
                        )
                        OutlinedTextField(
                            value = maxPrice,
                            onValueChange = onMaxPriceChange,
                            placeholder = { Text("Max CFA", fontSize = 12.sp) },
                            modifier = Modifier.weight(1f).height(52.dp),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            textStyle = TextStyle(fontSize = 13.sp),
                            colors = OutlinedTextFieldDefaults.colors(
                                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                                focusedContainerColor = MaterialTheme.colorScheme.surface
                            )
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(s.sortBy, fontSize = 12.sp, color = TextSecondary)
                        Spacer(Modifier.width(8.dp))
                        Row(Modifier.horizontalScroll(rememberScrollState())) {
                            listOf("newest" to s.newest, "price_asc" to s.priceAsc, "price_desc" to s.priceDesc).forEach { (key, label) ->
                                FilterChip(
                                    selected = sortBy == key,
                                    onClick = { onSortByChange(key) },
                                    label = { Text(label, fontSize = 11.sp) },
                                    shape = RoundedCornerShape(16.dp),
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = primary,
                                        selectedLabelColor = Color.White,
                                        containerColor = MaterialTheme.colorScheme.surface,
                                        labelColor = TextSecondary
                                    ),
                                    modifier = Modifier.height(30.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun colorToHex(color: Color): String {
    fun channel(value: Float): String =
        (value.coerceIn(0f, 1f) * 255f).toInt().toString(16).uppercase().padStart(2, '0')

    return "#${channel(color.red)}${channel(color.green)}${channel(color.blue)}"
}

private data class StoryMusicTrack(
    val title: String,
    val artist: String,
    val category: String,
    val audioUrl: String
)

@Composable
private fun TrendingSoundPicker(
    selectedSound: String?,
    onSoundSelected: (String?) -> Unit
) {
    val categories = listOf("Afrobeats", "Makossa", "Amapiano", "Gospel", "TikTok", "Chill")
    var selectedCategory by remember { mutableStateOf("Afrobeats") }
    var previewingUrl by remember { mutableStateOf<String?>(null) }
    var phoneSongName by remember { mutableStateOf<String?>(null) }

    val pickAudioFromPhone = com.tik_market.ui.components.rememberPickFileLauncher { dataUrl ->
        if (!dataUrl.isNullOrBlank()) {
            phoneSongName = "Musique sélectionnée depuis le téléphone 🎵"
            onSoundSelected(dataUrl)
        }
    }

    val allTracks = remember {
        listOf(
            StoryMusicTrack("Afro Party Hit", "Naija Vibe", "Afrobeats", "https://assets.mixkit.co/music/preview/mixkit-tech-house-vibes-130.mp3"),
            StoryMusicTrack("Coupé Décalé Heat", "Abidjan Sound", "Afrobeats", "https://assets.mixkit.co/music/preview/mixkit-funky-one-384.mp3"),
            StoryMusicTrack("Makossa Classic", "Douala Grooves", "Makossa", "https://assets.mixkit.co/music/preview/mixkit-hip-hop-02-738.mp3"),
            StoryMusicTrack("Bikutsi Rhythm", "Yaoundé Beats", "Makossa", "https://assets.mixkit.co/music/preview/mixkit-game-level-music-689.mp3"),
            StoryMusicTrack("Amapiano Log Drum", "Joburg House", "Amapiano", "https://assets.mixkit.co/music/preview/mixkit-driving-ambition-32.mp3"),
            StoryMusicTrack("Deep SA Amapiano", "Pretoria Vibes", "Amapiano", "https://assets.mixkit.co/music/preview/mixkit-deep-urban-623.mp3"),
            StoryMusicTrack("Gospel Praise Afro", "Urban Worship", "Gospel", "https://assets.mixkit.co/music/preview/mixkit-raising-me-higher-34.mp3"),
            StoryMusicTrack("Victory Praise", "Joyful Sound", "Gospel", "https://assets.mixkit.co/music/preview/mixkit-feeling-happy-5.mp3"),
            StoryMusicTrack("Snapchat Viral Hit", "TikTok Trend", "TikTok", "https://assets.mixkit.co/music/preview/mixkit-haughty-about-it-857.mp3"),
            StoryMusicTrack("Catwalk Afro Pop", "Viral Challenge", "TikTok", "https://assets.mixkit.co/music/preview/mixkit-cat-walk-371.mp3"),
            StoryMusicTrack("Lofi Sunset Chill", "Relax Beats", "Chill", "https://assets.mixkit.co/music/preview/mixkit-smooth-jazz-374.mp3"),
            StoryMusicTrack("Night Jazz Lofi", "Midnight Vibe", "Chill", "https://assets.mixkit.co/music/preview/mixkit-lo-fi-night-120.mp3")
        )
    }

    // Audio player for previewing track
    if (!previewingUrl.isNullOrBlank()) {
        VideoPlayer(
            url = previewingUrl!!,
            modifier = Modifier.size(1.dp),
            isPlaying = true,
            audioOnly = true,
            isMuted = false
        )
    }

    Column(Modifier.padding(vertical = 6.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("🎵 Musique de Story", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            if (selectedSound != null) {
                TextButton(
                    onClick = { onSoundSelected(null); previewingUrl = null; phoneSongName = null },
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Text("Retirer la musique", fontSize = 11.sp, color = MaterialTheme.colorScheme.error)
                }
            }
        }

        Spacer(Modifier.height(4.dp))

        // Phone audio picker button
        OutlinedButton(
            onClick = { pickAudioFromPhone() },
            modifier = Modifier.fillMaxWidth().height(38.dp),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
        ) {
            Icon(Icons.Default.AudioFile, null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                phoneSongName ?: "📂 Choisir une chanson sur mon téléphone",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(Modifier.height(8.dp))

        // Category Tabs
        Row(
            Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            categories.forEach { cat ->
                val isSelected = selectedCategory == cat
                FilterChip(
                    selected = isSelected,
                    onClick = { selectedCategory = cat },
                    label = { Text(cat, fontSize = 11.sp, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal) },
                    shape = RoundedCornerShape(14.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = Color.White
                    )
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        // Track List for selected category
        val categoryTracks = remember(selectedCategory) { allTracks.filter { it.category == selectedCategory } }
        Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.heightIn(max = 150.dp).verticalScroll(rememberScrollState())
        ) {
            categoryTracks.forEach { track ->
                val isSelected = selectedSound == track.audioUrl
                val isPreviewing = previewingUrl == track.audioUrl

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    border = if (isSelected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(track.title, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1)
                            Text(track.artist, fontSize = 10.sp, color = TextSecondary, maxLines = 1)
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            // Listen / Preview button
                            IconButton(
                                onClick = {
                                    previewingUrl = if (isPreviewing) null else track.audioUrl
                                },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    if (isPreviewing) Icons.Default.PauseCircle else Icons.Default.PlayCircle,
                                    "Écouter",
                                    tint = if (isPreviewing) MaterialTheme.colorScheme.primary else TextSecondary,
                                    modifier = Modifier.size(24.dp)
                                )
                            }

                            Spacer(Modifier.width(4.dp))

                            // Select button
                            Button(
                                onClick = {
                                    onSoundSelected(if (isSelected) null else track.audioUrl)
                                },
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                modifier = Modifier.height(28.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isSelected) MaterialTheme.colorScheme.primary else Color.Gray.copy(alpha = 0.2f),
                                    contentColor = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface
                                )
                            ) {
                                Text(if (isSelected) "✓ Choisi" else "Choisir", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeDialogs(
    showStoryTypeDialog: Boolean,
    onDismissStoryType: () -> Unit,
    onPickPhoto: () -> Unit,
    onPickVideo: () -> Unit,
    onPickAudio: () -> Unit,
    onTextStory: () -> Unit,
    onVoiceStory: () -> Unit,
    showCaptionDialog: Boolean,
    onDismissCaption: () -> Unit,
    storyCaption: String,
    onCaptionChange: (String) -> Unit,
    selectedTrendingSound: String?,
    onTrendingSoundChange: (String?) -> Unit,
    onPublishMediaStory: () -> Unit,
    showTextStoryDialog: Boolean,
    onDismissTextStory: () -> Unit,
    textStoryContent: String,
    onTextStoryContentChange: (String) -> Unit,
    textStoryBgColor: Color,
    onTextStoryBgColorChange: (Color) -> Unit,
    textStoryTextColor: Color,
    onTextStoryTextColorChange: (Color) -> Unit,
    onPublishTextStory: () -> Unit,
    showVoiceStoryDialog: Boolean,
    onDismissVoiceStory: () -> Unit,
    voiceStoryMessage: String,
    onVoiceStoryMessageChange: (String) -> Unit,
    onPublishVoiceStory: (String?) -> Unit
) {
    val s = LocalAppStrings.current

    if (showStoryTypeDialog) {
        ModernStoryTypeDialog(
            onDismiss = onDismissStoryType,
            onPickPhoto = onPickPhoto,
            onPickVideo = onPickVideo,
            onPickAudio = onPickAudio,
            onTextStory = onTextStory,
            onVoiceStory = onVoiceStory
        )
    }

    if (showCaptionDialog) {
        var cropFormat by remember { mutableStateOf("9:16") }

        AlertDialog(
            onDismissRequest = onDismissCaption,
            title = { Text("✂️ Recadrage & Légende de la Story", fontWeight = FontWeight.Bold) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text("📐 Choisissez le format d'affichage :", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                    ) {
                        listOf("9:16" to "📱 Plein Écran (9:16)", "1:1" to "📐 Carré (1:1)", "4:3" to "🖼️ Paysage (4:3)").forEach { (aspect, label) ->
                            val isSelected = cropFormat == aspect
                            FilterChip(
                                selected = isSelected,
                                onClick = { cropFormat = aspect },
                                label = { Text(label, fontSize = 11.sp) },
                                shape = RoundedCornerShape(12.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    Text(s.addCaptionHint, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = storyCaption,
                        onValueChange = onCaptionChange,
                        placeholder = { Text(s.yourMessage) },
                        modifier = Modifier.fillMaxWidth(),
                        maxLines = 3,
                        shape = RoundedCornerShape(14.dp)
                    )
                    Spacer(Modifier.height(12.dp))
                    TrendingSoundPicker(
                        selectedSound = selectedTrendingSound,
                        onSoundSelected = onTrendingSoundChange
                    )
                }
            },
            confirmButton = {
                Button(onClick = onPublishMediaStory, shape = RoundedCornerShape(20.dp)) {
                    Text(s.publish)
                }
            },
            dismissButton = {
                TextButton(onClick = onPublishMediaStory) {
                    Text(s.skip)
                }
            },
            shape = RoundedCornerShape(20.dp)
        )
    }

    if (showTextStoryDialog) {
        AlertDialog(
            onDismissRequest = onDismissTextStory,
            title = { Text(s.textStory, fontWeight = FontWeight.Bold) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    OutlinedTextField(
                        value = textStoryContent,
                        onValueChange = onTextStoryContentChange,
                        placeholder = { Text(s.whatDoYouWantToSay) },
                        modifier = Modifier.fillMaxWidth().height(100.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = textStoryBgColor.copy(alpha = 0.15f),
                            focusedTextColor = textStoryTextColor
                        )
                    )
                    Spacer(Modifier.height(10.dp))
                    Text("🎨 Couleur de Fond", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(top = 4.dp).horizontalScroll(rememberScrollState())
                    ) {
                        val bgColors = listOf(
                            Color(0xFF075E54), Color(0xFF8B5CF6), Color(0xFFEC4899),
                            Color(0xFFF97316), Color(0xFF18181B), Color(0xFF2196F3),
                            Color(0xFFF44336), Color(0xFFFACC15), Color(0xFF10B981)
                        )
                        bgColors.forEach { color ->
                            Box(
                                Modifier.size(32.dp)
                                    .clip(CircleShape)
                                    .background(color)
                                    .border(if (textStoryBgColor == color) 2.5.dp else 0.dp, Color.White, CircleShape)
                                    .clickable { onTextStoryBgColorChange(color) }
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Text("✏️ Couleur du Texte", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(top = 4.dp).horizontalScroll(rememberScrollState())
                    ) {
                        val textColors = listOf(
                            Color(0xFFFFFFFF), Color(0xFF111827), Color(0xFFFACC15),
                            Color(0xFFF59E0B), Color(0xFFEF4444), Color(0xFF06B6D4), Color(0xFF10B981)
                        )
                        textColors.forEach { color ->
                            Box(
                                Modifier.size(32.dp)
                                    .clip(CircleShape)
                                    .background(color)
                                    .border(if (textStoryTextColor == color) 2.5.dp else 1.dp, Color.Gray, CircleShape)
                                    .clickable { onTextStoryTextColorChange(color) }
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    TrendingSoundPicker(
                        selectedSound = selectedTrendingSound,
                        onSoundSelected = onTrendingSoundChange
                    )
                }
            },
            confirmButton = {
                Button(onClick = onPublishTextStory, enabled = textStoryContent.isNotBlank(), shape = RoundedCornerShape(20.dp)) {
                    Text(s.publish)
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissTextStory) {
                    Text(s.cancel)
                }
            },
            shape = RoundedCornerShape(20.dp)
        )
    }

    if (showVoiceStoryDialog) {
        VoiceStoryDialog(
            onDismiss = onDismissVoiceStory,
            voiceMessage = voiceStoryMessage,
            onVoiceMessageChange = onVoiceStoryMessageChange,
            selectedTrendingSound = selectedTrendingSound,
            onTrendingSoundChange = onTrendingSoundChange,
            onPublish = onPublishVoiceStory
        )
    }
}

@Composable
private fun ModernStoryTypeDialog(
    onDismiss: () -> Unit,
    onPickPhoto: () -> Unit,
    onPickVideo: () -> Unit,
    onPickAudio: () -> Unit,
    onTextStory: () -> Unit,
    onVoiceStory: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = null,
        text = {
            Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            "Créer une Story 🚀",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            "Choisissez le format de votre publication",
                            fontSize = 12.sp,
                            color = TextSecondary
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Default.Close, null, tint = TextSecondary)
                    }
                }

                Spacer(Modifier.height(16.dp))

                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    StoryTypeCard(
                        title = "Photo",
                        subtitle = "Musique & Filtre",
                        icon = Icons.Default.PhotoCamera,
                        gradient = androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color(0xFFFF512F), Color(0xFFDD2476))),
                        modifier = Modifier.weight(1f),
                        onClick = onPickPhoto
                    )
                    StoryTypeCard(
                        title = "Vidéo HD",
                        subtitle = "Jusqu'à 60 sec",
                        icon = Icons.Default.PlayArrow,
                        gradient = androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color(0xFF8E2DE2), Color(0xFF4A00E0))),
                        modifier = Modifier.weight(1f),
                        onClick = onPickVideo
                    )
                }

                Spacer(Modifier.height(12.dp))

                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    StoryTypeCard(
                        title = "Texte",
                        subtitle = "Couleurs & Styles",
                        icon = Icons.Default.TextSnippet,
                        gradient = androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color(0xFF11998E), Color(0xFF38EF7D))),
                        modifier = Modifier.weight(1f),
                        onClick = onTextStory
                    )
                    StoryTypeCard(
                        title = "Vocal 🎙️",
                        subtitle = "Enregistrement direct",
                        icon = Icons.Default.Mic,
                        gradient = androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color(0xFFFF9900), Color(0xFFFF5E00))),
                        modifier = Modifier.weight(1f),
                        onClick = onVoiceStory
                    )
                }

                Spacer(Modifier.height(12.dp))

                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    StoryTypeCard(
                        title = "Audio",
                        subtitle = "Choisir un fichier",
                        icon = Icons.Default.AudioFile,
                        gradient = androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color(0xFF4776E6), Color(0xFF8E54E9))),
                        modifier = Modifier.weight(1f),
                        onClick = onPickAudio
                    )
                    Spacer(Modifier.weight(1f))
                }
            }
        },
        confirmButton = {},
        shape = RoundedCornerShape(24.dp),
        containerColor = MaterialTheme.colorScheme.surface
    )
}

@Composable
private fun StoryTypeCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    gradient: androidx.compose.ui.graphics.Brush,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .height(105.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable { onClick() },
        shape = RoundedCornerShape(18.dp),
        shadowElevation = 4.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(gradient)
                .padding(12.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.25f),
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(icon, null, tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                }
                Column {
                    Text(title, fontWeight = FontWeight.Bold, color = Color.White, fontSize = 15.sp)
                    Text(subtitle, color = Color.White.copy(alpha = 0.85f), fontSize = 10.sp)
                }
            }
        }
    }
}

@Composable
private fun VoiceStoryDialog(
    onDismiss: () -> Unit,
    voiceMessage: String,
    onVoiceMessageChange: (String) -> Unit,
    selectedTrendingSound: String?,
    onTrendingSoundChange: (String?) -> Unit,
    onPublish: (String?) -> Unit
) {
    var isRecording by remember { mutableStateOf(false) }
    var recordingSec by remember { mutableStateOf(0) }
    var recordedVoiceDataUrl by remember { mutableStateOf<String?>(null) }
    var recordingError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(isRecording) {
        if (isRecording) {
            recordingSec = 0
            while (isRecording) {
                delay(1000)
                recordingSec++
            }
        }
    }

    AlertDialog(
        onDismissRequest = {
            if (isRecording) {
                com.tik_market.ui.chat.stopVoiceRecording { _, _ -> }
            }
            onDismiss()
        },
        title = { Text("🎙️ Enregistrer une Story Vocale", fontWeight = FontWeight.Bold) },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Text(
                    "Appuyez sur le micro pour enregistrer votre message vocal :",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )

                Spacer(Modifier.height(16.dp))

                // Big Interactive Microphone Button
                Box(contentAlignment = Alignment.Center) {
                    if (isRecording) {
                        Surface(
                            shape = CircleShape,
                            color = Color(0xFFEF4444).copy(alpha = 0.2f),
                            modifier = Modifier.size(90.dp)
                        ) {}
                    }

                    Surface(
                        shape = CircleShape,
                        color = if (isRecording) Color(0xFFEF4444) else MaterialTheme.colorScheme.primary,
                        shadowElevation = 6.dp,
                        modifier = Modifier
                            .size(72.dp)
                            .clickable {
                                if (!isRecording) {
                                    recordingError = null
                                    recordedVoiceDataUrl = null
                                    isRecording = true
                                    com.tik_market.ui.chat.startVoiceRecording()
                                } else {
                                    isRecording = false
                                    com.tik_market.ui.chat.stopVoiceRecording { dataUrl, _ ->
                                        recordedVoiceDataUrl = dataUrl
                                        if (dataUrl == null) {
                                            recordingError = "Enregistrement indisponible. Vérifiez l’accès au micro et réessayez."
                                        }
                                    }
                                }
                            }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                if (isRecording) Icons.Default.Stop else Icons.Default.Mic,
                                null,
                                tint = Color.White,
                                modifier = Modifier.size(36.dp)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                if (isRecording) {
                    Text(
                        "⏺️ Enregistrement en cours... 00:${if (recordingSec < 10) "0" else ""}$recordingSec",
                        color = Color(0xFFEF4444),
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                } else if (recordedVoiceDataUrl != null) {
                    Text(
                        "✅ Enregistrement audio prêt ! ($recordingSec sec)",
                        color = Color(0xFF10B981),
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                } else if (recordingError != null) {
                    Text(
                        recordingError!!,
                        color = MaterialTheme.colorScheme.error,
                        fontSize = 12.sp,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                } else {
                    Text(
                        "Cliquez pour démarrer l'enregistrement",
                        color = TextSecondary,
                        fontSize = 11.sp
                    )
                }

                Spacer(Modifier.height(16.dp))

                OutlinedTextField(
                    value = voiceMessage,
                    onValueChange = onVoiceMessageChange,
                    placeholder = { Text("Titre / Légende de votre statut vocal...") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                )

                Spacer(Modifier.height(12.dp))

                TrendingSoundPicker(
                    selectedSound = selectedTrendingSound,
                    onSoundSelected = onTrendingSoundChange
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onPublish(recordedVoiceDataUrl) },
                enabled = recordedVoiceDataUrl != null || voiceMessage.isNotBlank(),
                shape = RoundedCornerShape(20.dp)
            ) {
                Text("Publier la Voice Story")
            }
        },
        dismissButton = {
            TextButton(onClick = {
                if (isRecording) {
                    com.tik_market.ui.chat.stopVoiceRecording { _, _ -> }
                }
                onDismiss()
            }) {
                Text("Annuler")
            }
        },
        shape = RoundedCornerShape(24.dp)
    )
}
