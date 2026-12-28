package com.example.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CurrencyExchange
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.database.PriceCacheDao
import com.example.models.AppSettings
import com.example.models.CurrencyOption
import com.example.models.ScanMode
import com.example.network.NetworkModule
import com.example.ui.theme.AmberEstimate
import com.example.ui.theme.CharcoalElevated
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.CyanVerified
import com.example.ui.theme.DeepCharcoal
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldGlow
import com.example.ui.theme.EmeraldNeon
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.MistGray
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PureWhite
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settingsRepository: SettingsRepository,
    priceCacheDao: PriceCacheDao,
    onNavigateBack: () -> Unit
) {
    val settings by settingsRepository.settingsFlow.collectAsStateWithLifecycle(initialValue = AppSettings())
    val scope = rememberCoroutineScope()

    var proxyUrlDraft by remember { mutableStateOf(settings.shoppingProxyUrl) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(settings.shoppingProxyUrl) {
        if (proxyUrlDraft.isBlank() && settings.shoppingProxyUrl.isNotBlank()) {
            proxyUrlDraft = settings.shoppingProxyUrl
        }
    }

    val hasBuildConfigShoppingKey = remember { NetworkModule.getConfiguredShoppingApiKey().isNotBlank() }
    val hasActiveLiveProvider = settings.shoppingProxyUrl.isNotBlank() ||
        NetworkModule.getConfiguredShoppingProxyUrl().isNotBlank() ||
        hasBuildConfigShoppingKey

    Scaffold(
        containerColor = ObsidianBlack,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.settings_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = PureWhite
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("settings_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = PureWhite
                        )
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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp)
                .widthIn(max = 680.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Country & Market Currency Section (Default: Pakistan PKR)
            SettingsSectionCard(
                icon = Icons.Rounded.CurrencyExchange,
                title = "Country & Market Currency",
                subtitle = "Selected: ${settings.currency.countryName} (${settings.currency.code})"
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CurrencyOption.entries.forEach { option ->
                        val selected = option == settings.currency
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) EmeraldContainer else CharcoalElevated,
                            border = BorderStroke(1.dp, if (selected) EmeraldNeon else GlassBorder),
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    scope.launch { settingsRepository.setCurrency(option) }
                                }
                                .testTag("currency_${option.code}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "${option.code} • ${option.countryName}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) EmeraldGlow else PureWhite
                                )
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = "Selected",
                                        tint = EmeraldNeon,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 2. Default Scan Mode
            SettingsSectionCard(
                icon = Icons.Rounded.Tune,
                title = "Default Scan Mode",
                subtitle = "Tailor object detection & Gemini visual recognition focus"
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ScanMode.entries.forEach { mode ->
                        val selected = mode == settings.scanMode
                        FilterChip(
                            selected = selected,
                            onClick = { scope.launch { settingsRepository.setScanMode(mode) } },
                            label = { Text(mode.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = CharcoalElevated,
                                labelColor = MistGray,
                                selectedContainerColor = EmeraldContainer,
                                selectedLabelColor = EmeraldGlow
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = GlassBorder,
                                selectedBorderColor = EmeraldNeon
                            ),
                            modifier = Modifier.testTag("settings_mode_${mode.id}")
                        )
                    }
                }
            }

            // 3. Auto-AI Continuous Recognition Toggle
            SettingsSectionCard(
                icon = Icons.Rounded.AutoAwesome,
                title = "Live AI Recognition",
                subtitle = "Automatically send stabilized cropped objects to Gemini Vision"
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Auto-identify during live scan",
                            style = MaterialTheme.typography.titleSmall,
                            color = PureWhite
                        )
                        Text(
                            text = "Throttled automatically so only stabilized new objects trigger AI calls. Turn off to scan only when tapping objects or the shutter button.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MistGray
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Switch(
                        checked = settings.autoAiIdentification,
                        onCheckedChange = { enabled ->
                            scope.launch { settingsRepository.setAutoAiIdentification(enabled) }
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = ObsidianBlack,
                            checkedTrackColor = EmeraldNeon
                        ),
                        modifier = Modifier.testTag("auto_ai_switch")
                    )
                }
            }

            // 4. Price Discovery Provider & Backend Proxy Endpoint
            SettingsSectionCard(
                icon = Icons.Rounded.CloudDone,
                title = "Live Market Price Provider",
                subtitle = if (hasActiveLiveProvider) {
                    "Live Shopping Provider Active"
                } else {
                    "Gemini AI Estimate Mode + Direct Store Comparison Links"
                }
            ) {
                Text(
                    text = if (hasActiveLiveProvider) {
                        "Verified live retail listings are enabled. When matching listings are returned, SnapPrice computes live lowest, average, and highest market prices."
                    } else {
                        "No live shopping proxy or SerpApi key is configured yet. SnapPrice transparently labels prices as AI-Generated Estimates and provides one-tap links to Daraz.pk, PriceOye, Google Shopping, and Amazon."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (hasActiveLiveProvider) CyanVerified else AmberEstimate
                )

                Spacer(modifier = Modifier.height(6.dp))

                OutlinedTextField(
                    value = proxyUrlDraft,
                    onValueChange = { proxyUrlDraft = it },
                    singleLine = true,
                    label = { Text("Optional Backend Price Proxy URL") },
                    placeholder = { Text("https://your-proxy.example.com/api/prices") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = EmeraldNeon,
                        unfocusedBorderColor = GlassBorder,
                        focusedContainerColor = ObsidianBlack.copy(alpha = 0.5f),
                        unfocusedContainerColor = ObsidianBlack.copy(alpha = 0.5f),
                        focusedTextColor = PureWhite,
                        unfocusedTextColor = PureWhite
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("proxy_url_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            scope.launch {
                                settingsRepository.setShoppingProxyUrl(proxyUrlDraft)
                                statusMessage = if (proxyUrlDraft.isBlank()) {
                                    "Custom proxy cleared. Using AI Market Estimates."
                                } else {
                                    "Price proxy endpoint saved."
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EmeraldNeon,
                            contentColor = ObsidianBlack
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("save_proxy_button")
                    ) {
                        Text("Save Endpoint", fontWeight = FontWeight.SemiBold)
                    }

                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                priceCacheDao.clearAll()
                                statusMessage = "Local price cache cleared."
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, GlassBorder),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("clear_cache_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CleaningServices,
                            contentDescription = null,
                            tint = PureWhite,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Clear Cache", color = PureWhite)
                    }
                }

                statusMessage?.let { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = EmeraldGlow
                    )
                }
            }

            // 5. Privacy & Data Transparency Card
            SettingsSectionCard(
                icon = Icons.Rounded.PrivacyTip,
                title = "Privacy & Camera Safeguards",
                subtitle = "On-device detection first, zero video streaming"
            ) {
                Text(
                    text = "• Rear camera scanning runs only while the Scanner screen is active.\n" +
                        "• Google ML Kit tracks objects completely on-device.\n" +
                        "• Only cropped object images (or explicit Scan Frame / Gallery photos) are sent to Gemini via Firebase AI Logic.\n" +
                        "• Scan history and saved items stay locally on your device in Room SQLite storage.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MistGray
                )
            }
        }
    }
}

@Composable
private fun SettingsSectionCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = CharcoalSurface,
        border = BorderStroke(1.dp, GlassBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = EmeraldNeon,
                    modifier = Modifier.size(22.dp)
                )
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = PureWhite
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MistGray
                    )
                }
            }
            content()
        }
    }
}
