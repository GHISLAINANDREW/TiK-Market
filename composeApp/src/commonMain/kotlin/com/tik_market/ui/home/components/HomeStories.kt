package com.tik_market.ui.home.components

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
    onStoryClick: (Int) -> Unit,
    onAddStoryClick: () -> Unit
) {
    val s = LocalAppStrings.current
    val primary = MaterialTheme.colorScheme.primary

    if (!isLoading && stories.isEmpty() && userRole != "vendor" && userRole != "admin" && userRole != "super_admin") return

    // Group stories by author/shop so each vendor appears EXACTLY ONCE
    val authorGroups = remember(stories) {
        val list = mutableListOf<Pair<String, List<StoryItem>>>()
        val seen = mutableSetOf<String>()
        for (item in stories) {
            val key = if (item.shopId > 0) "shop_${item.shopId}" else item.title
            if (key !in seen) {
                seen.add(key)
                val itemsForAuthor = stories.filter {
                    (it.shopId > 0 && it.shopId == item.shopId) || (it.shopId <= 0 && it.title == item.title)
                }
                list.add(item.title to itemsForAuthor)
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
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (userRole == "vendor" || userRole == "admin" || userRole == "super_admin") {
                AddWhatsAppStoryButton(onClick = onAddStoryClick, primary = primary)
            }
            
            if (isLoading && stories.isEmpty()) {
                repeat(5) {
                    com.tik_market.ui.components.StoryShimmer()
                }
            } else {
                authorGroups.forEach { (authorName, groupItems) ->
                    val firstUnviewedIndex = stories.indexOfFirst { it.storyId in groupItems.map { g -> g.storyId } && it.storyId !in viewedStoryIds }
                    val targetIndex = if (firstUnviewedIndex >= 0) firstUnviewedIndex else stories.indexOf(groupItems.first())

                    val isAllViewed = groupItems.all { it.storyId in viewedStoryIds }
                    val avatarUrl = groupItems.firstOrNull()?.imageUrl ?: ""

                    WhatsAppStyleStatusAvatar(
                        authorName = authorName,
                        avatarUrl = avatarUrl,
                        statusCount = groupItems.size,
                        isAllViewed = isAllViewed,
                        primary = primary,
                        onClick = {
                            if (targetIndex >= 0) onStoryClick(targetIndex)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun AddWhatsAppStoryButton(onClick: () -> Unit, primary: Color) {
    val s = LocalAppStrings.current
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable { onClick() }) {
        Box(
            modifier = Modifier.size(64.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFE8F5E9)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Add, null, tint = Color(0xFF1B5E20), modifier = Modifier.size(28.dp))
            }
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .align(Alignment.BottomEnd)
                    .clip(CircleShape)
                    .background(Color(0xFF22C55E)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Add, null, tint = Color.White, modifier = Modifier.size(14.dp))
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(s.add, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1B5E20))
    }
}

@Composable
private fun WhatsAppStyleStatusAvatar(
    authorName: String,
    avatarUrl: String,
    statusCount: Int,
    isAllViewed: Boolean,
    primary: Color,
    onClick: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable { onClick() }) {
        Box(
            modifier = Modifier.size(64.dp),
            contentAlignment = Alignment.Center
        ) {
            // Draw WhatsApp segmented status ring
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokeWidth = 3.dp.toPx()
                val count = statusCount.coerceAtLeast(1)
                val gapDegree = if (count > 1) 8f else 0f
                val sweepDegree = (360f - (count * gapDegree)) / count
                val ringColor = if (isAllViewed) Color.LightGray else Color(0xFF22C55E)

                for (i in 0 until count) {
                    val startAngle = -90f + i * (sweepDegree + gapDegree)
                    drawArc(
                        color = ringColor,
                        startAngle = startAngle,
                        sweepAngle = sweepDegree,
                        useCenter = false,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    )
                }
            }

            // Inner Avatar
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFF0F0F0)),
                contentAlignment = Alignment.Center
            ) {
                var bitmap by remember { mutableStateOf<ImageBitmap?>(null) }
                LaunchedEffect(avatarUrl) {
                    if (avatarUrl.isNotBlank()) bitmap = loadImageFromUrl(avatarUrl)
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
                            fontSize = 20.sp
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            authorName,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.width(64.dp),
            textAlign = TextAlign.Center
        )
    }
}
