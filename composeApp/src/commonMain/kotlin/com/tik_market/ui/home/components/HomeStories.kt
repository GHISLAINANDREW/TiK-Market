package com.tik_market.ui.home.components

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tik_market.ui.components.loadImageFromUrl
import com.tik_market.ui.story.StoryItem
import com.tik_market.utils.LocalAppStrings

@Composable
fun HomeStories(
    stories: List<StoryItem>,
    userRole: String,
    viewedStoryIds: Set<Int>,
    isLoading: Boolean = false,
    onStoryClick: (List<StoryItem>, Int) -> Unit,
    onAddStoryClick: () -> Unit
) {
    val s = LocalAppStrings.current
    val primary = MaterialTheme.colorScheme.primary

    if (!isLoading && stories.isEmpty() && userRole != "vendor" && userRole != "admin" && userRole != "super_admin") return

    // Group stories by author/shop so each vendor appears EXACTLY ONCE on their own card
    val authorGroups = remember(stories) {
        val list = mutableListOf<Pair<String, List<StoryItem>>>()
        val seen = mutableSetOf<String>()
        for (item in stories) {
            val key = when {
                item.shopId > 0 -> "shop_${item.shopId}"
                item.userId > 0 -> "user_${item.userId}"
                item.title.isNotBlank() -> "title_${item.title}_${item.storyId}"
                else -> "story_${item.storyId}"
            }
            if (key !in seen) {
                seen.add(key)
                val itemsForAuthor = stories.filter { candidate ->
                    when {
                        item.shopId > 0 && candidate.shopId > 0 -> candidate.shopId == item.shopId
                        item.userId > 0 && candidate.userId > 0 -> candidate.userId == item.userId
                        else -> candidate.storyId == item.storyId
                    }
                }
                val name = item.title.ifBlank { "Boutique" }
                list.add(name to itemsForAuthor)
            }
        }
        list
    }

    Column(Modifier.padding(vertical = 6.dp)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(s.arrivalsToday, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
            Spacer(Modifier.width(6.dp))
            Text("🔥", fontSize = 14.sp)
        }
        
        Spacer(Modifier.height(6.dp))
        
        Row(
            Modifier.fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (userRole == "vendor" || userRole == "admin" || userRole == "super_admin") {
                AddRectangularStoryButton(onClick = onAddStoryClick, primary = primary)
            }
            
            if (isLoading && stories.isEmpty()) {
                repeat(5) {
                    com.tik_market.ui.components.StoryShimmer()
                }
            } else {
                authorGroups.forEach { (authorName, groupItems) ->
                    val unviewedIdx = groupItems.indexOfFirst { it.storyId !in viewedStoryIds }
                    val targetIndexInGroup = if (unviewedIdx >= 0) unviewedIdx else 0

                    val isAllViewed = groupItems.all { it.storyId in viewedStoryIds }
                    // Preview image is the LATEST story posted by this vendor
                    val latestStoryImage = groupItems.lastOrNull { it.imageUrl.isNotBlank() }?.imageUrl 
                        ?: groupItems.lastOrNull()?.imageUrl 
                        ?: ""

                    RectangularVendorStoryCard(
                        authorName = authorName,
                        imageUrl = latestStoryImage,
                        statusCount = groupItems.size,
                        isAllViewed = isAllViewed,
                        primary = primary,
                        onClick = {
                            val targetStory = groupItems.getOrNull(targetIndexInGroup) ?: groupItems.firstOrNull()
                            val globalIndex = if (targetStory != null) stories.indexOf(targetStory).coerceAtLeast(0) else 0
                            onStoryClick(stories, globalIndex)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun AddRectangularStoryButton(onClick: () -> Unit, primary: Color) {
    val s = LocalAppStrings.current
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable { onClick() }) {
        Box(
            modifier = Modifier
                .width(72.dp)
                .height(100.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFFE8F5E9))
                .border(1.5.dp, Color(0xFF22C55E), RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color(0xFF22C55E),
                    modifier = Modifier.padding(bottom = 4.dp)
                ) {
                    Icon(Icons.Default.Add, null, tint = Color.White, modifier = Modifier.padding(4.dp).size(20.dp))
                }
                Text(s.add, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1B5E20))
            }
        }
    }
}

@Composable
private fun RectangularVendorStoryCard(
    authorName: String,
    imageUrl: String,
    statusCount: Int,
    isAllViewed: Boolean,
    primary: Color,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clickable { onClick() }
    ) {
        Box(
            modifier = Modifier
                .width(72.dp)
                .height(100.dp)
                .clip(RoundedCornerShape(12.dp))
                .border(
                    width = if (isAllViewed) 1.5.dp else 2.5.dp,
                    brush = if (isAllViewed) Brush.linearGradient(listOf(Color.LightGray, Color.LightGray))
                            else Brush.linearGradient(listOf(Color(0xFF22C55E), Color(0xFFF97316))),
                    shape = RoundedCornerShape(12.dp)
                )
                .padding(2.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(if (imageUrl.isEmpty()) primary else Color(0xFFF0F0F0))
        ) {
            var bitmap by remember { mutableStateOf<ImageBitmap?>(null) }
            LaunchedEffect(imageUrl) {
                if (imageUrl.isNotBlank()) bitmap = loadImageFromUrl(imageUrl)
            }

            if (bitmap != null) {
                Image(
                    bitmap = bitmap!!,
                    contentDescription = authorName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(
                    Modifier.fillMaxSize().background(primary),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        authorName.take(1).uppercase(),
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        fontSize = 24.sp
                    )
                }
            }

            // Dark gradient overlay at bottom for author name
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.75f)),
                            startY = 120f
                        )
                    )
            )

            // Status count badge if multiple
            if (statusCount > 1) {
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = Color.Black.copy(alpha = 0.6f),
                    modifier = Modifier.align(Alignment.TopEnd).padding(4.dp)
                ) {
                    Text(
                        "$statusCount",
                        color = Color.White,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                    )
                }
            }

            // Author name inside bottom of card
            Text(
                authorName,
                color = Color.White,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(4.dp)
            )
        }
    }
}
