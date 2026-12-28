package com.example.history

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.models.CurrencyOption
import com.example.models.DetectedObjectUiModel
import com.example.models.PriceSourceType
import com.example.pricing.CurrencyFormatter
import com.example.ui.detail.ObjectDetailSheet
import com.example.ui.scanner.resolveObjectIcon
import com.example.ui.theme.AmberEstimate
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.CyanVerified
import com.example.ui.theme.DeepCharcoal
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldNeon
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.MistGray
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PureWhite
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
    historyRepository: ScanHistoryRepository,
    currency: CurrencyOption,
    onNavigateBack: () -> Unit,
    onSearchSimilar: (String) -> Unit
) {
    val allScans by historyRepository.allScans.collectAsStateWithLifecycle(initialValue = emptyList())
    val savedScans by historyRepository.savedScans.collectAsStateWithLifecycle(initialValue = emptyList())
    val scope = rememberCoroutineScope()

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var filterQuery by rememberSaveable { mutableStateOf("") }
    var selectedItem by remember { mutableStateOf<DetectedObjectUiModel?>(null) }

    val baseList = if (selectedTab == 0) allScans else savedScans
    val filteredList = remember(baseList, filterQuery) {
        val q = filterQuery.trim().lowercase()
        if (q.isEmpty()) baseList else baseList.filter { item ->
            item.identification.name.lowercase().contains(q) ||
                item.identification.brand.orEmpty().lowercase().contains(q) ||
                item.identification.category.displayName.lowercase().contains(q)
        }
    }

    Scaffold(
        containerColor = ObsidianBlack,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.action_history),
                        style = MaterialTheme.typography.titleLarge,
                        color = PureWhite
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("history_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = PureWhite
                        )
                    }
                },
                actions = {
                    if (allScans.any { !it.isSaved }) {
                        IconButton(
                            onClick = { scope.launch { historyRepository.clearUnsavedHistory() } },
                            modifier = Modifier.testTag("history_clear_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteSweep,
                                contentDescription = "Clear unsaved history",
                                tint = MistGray
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = DeepCharcoal)
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .widthIn(max = 680.dp)
        ) {
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = DeepCharcoal,
                contentColor = EmeraldNeon,
                indicator = { tabPositions ->
                    TabRowDefaults.SecondaryIndicator(
                        modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                        color = EmeraldNeon
                    )
                }
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = {
                        Text(
                            text = "${stringResource(R.string.tab_all_scans)} (${allScans.size})",
                            color = if (selectedTab == 0) EmeraldNeon else MistGray
                        )
                    },
                    modifier = Modifier.testTag("history_tab_all")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = {
                        Text(
                            text = "${stringResource(R.string.tab_saved_items)} (${savedScans.size})",
                            color = if (selectedTab == 1) EmeraldNeon else MistGray
                        )
                    },
                    modifier = Modifier.testTag("history_tab_saved")
                )
            }

            if (baseList.isNotEmpty()) {
                OutlinedTextField(
                    value = filterQuery,
                    onValueChange = { filterQuery = it },
                    singleLine = true,
                    placeholder = { Text("Filter scanned objects…", color = MistGray) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = EmeraldNeon
                        )
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = EmeraldNeon,
                        unfocusedBorderColor = GlassBorder,
                        focusedContainerColor = CharcoalSurface,
                        unfocusedContainerColor = CharcoalSurface,
                        focusedTextColor = PureWhite,
                        unfocusedTextColor = PureWhite
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .testTag("history_filter_input")
                )
            }

            if (filteredList.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(EmeraldContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (selectedTab == 0) Icons.Rounded.History else Icons.Rounded.BookmarkBorder,
                                contentDescription = null,
                                tint = EmeraldNeon,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                        Text(
                            text = if (selectedTab == 0) {
                                stringResource(R.string.history_empty_title)
                            } else {
                                stringResource(R.string.saved_empty_title)
                            },
                            style = MaterialTheme.typography.titleLarge,
                            color = PureWhite,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = if (selectedTab == 0) {
                                stringResource(R.string.history_empty_subtitle)
                            } else {
                                stringResource(R.string.saved_empty_subtitle)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MistGray,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filteredList, key = { it.id }) { item ->
                        HistoryItemCard(
                            item = item,
                            onClick = { selectedItem = item },
                            onToggleSave = {
                                val id = item.historyId ?: return@HistoryItemCard
                                scope.launch { historyRepository.setSaved(id, !item.isSaved) }
                            },
                            onDelete = {
                                scope.launch { historyRepository.deleteScan(item) }
                            }
                        )
                    }
                }
            }
        }
    }

    selectedItem?.let { item ->
        val freshItem = allScans.firstOrNull { it.id == item.id } ?: item
        ObjectDetailSheet(
            item = freshItem,
            currency = currency,
            onDismiss = { selectedItem = null },
            onToggleSave = {
                val id = freshItem.historyId ?: return@ObjectDetailSheet
                scope.launch { historyRepository.setSaved(id, !freshItem.isSaved) }
            },
            onRefreshPrice = {
                selectedItem = null
                onSearchSimilar(freshItem.identification.name)
            },
            onSearchSimilar = { similar ->
                selectedItem = null
                onSearchSimilar(similar)
            }
        )
    }
}

@Composable
private fun HistoryItemCard(
    item: DetectedObjectUiModel,
    onClick: () -> Unit,
    onToggleSave: () -> Unit,
    onDelete: () -> Unit
) {
    val price = item.priceResult
    val idInfo = item.identification

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("history_card_${item.historyId}"),
        shape = RoundedCornerShape(18.dp),
        color = CharcoalSurface,
        border = BorderStroke(1.dp, GlassBorder)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(ObsidianBlack),
                contentAlignment = Alignment.Center
            ) {
                if (!item.cropImagePath.isNullOrBlank() && File(item.cropImagePath).exists()) {
                    AsyncImage(
                        model = File(item.cropImagePath),
                        contentDescription = idInfo.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.matchParentSize()
                    )
                } else {
                    Icon(
                        imageVector = resolveObjectIcon(idInfo.name, idInfo.category),
                        contentDescription = idInfo.name,
                        tint = EmeraldNeon,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = idInfo.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = PureWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = idInfo.category.displayName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MistGray,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                if (price != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = CurrencyFormatter.format(price.estimatedPrice, price.currency),
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = EmeraldNeon
                        )
                        val isVerified = price.sourceType == PriceSourceType.VERIFIED_LISTING
                        val chipColor = if (isVerified) CyanVerified else AmberEstimate
                        Text(
                            text = if (isVerified) "LIVE" else "AI EST",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                            color = chipColor,
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(chipColor.copy(alpha = 0.16f))
                                .padding(horizontal = 5.dp, vertical = 2.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = CurrencyFormatter.formatTimestamp(item.lastSeenMillis),
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                    color = MistGray.copy(alpha = 0.75f)
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onToggleSave) {
                    Icon(
                        imageVector = if (item.isSaved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                        contentDescription = if (item.isSaved) "Remove bookmark" else "Save item",
                        tint = if (item.isSaved) EmeraldNeon else MistGray
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete scan",
                        tint = MistGray
                    )
                }
            }
        }
    }
}
