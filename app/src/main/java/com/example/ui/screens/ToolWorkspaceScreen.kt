package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.registry.ToolDefinition
import com.example.registry.ToolRegistry
import com.example.registry.ToolWorkspaceType
import com.example.ui.components.AvailabilityBadge
import com.example.ui.components.Icon3DBadge
import com.example.ui.components.SectionHeader
import com.example.ui.components.ToolListRow
import com.example.ui.components.toolIconVector
import com.example.ui.theme.TvLightActiveBorder
import com.example.ui.theme.TvPrimary
import com.example.ui.workspaces.AhrefsCrawlerIpsWorkspace
import com.example.ui.workspaces.AiToolRunnerWorkspace
import com.example.ui.workspaces.ApiInspectorWorkspace
import com.example.ui.workspaces.AudioStudioWorkspace
import com.example.ui.workspaces.BackendRequiredWorkspace
import com.example.ui.workspaces.BackgroundRemoverWorkspace
import com.example.ui.workspaces.BmiCalculatorWorkspace
import com.example.ui.workspaces.BreachLookupWorkspace
import com.example.ui.workspaces.CurrencyConverterWorkspace
import com.example.ui.workspaces.DateTimeCalcWorkspace
import com.example.ui.workspaces.DeveloperUtilityWorkspace
import com.example.ui.workspaces.DnsLookupWorkspace
import com.example.ui.workspaces.ExifViewerWorkspace
import com.example.ui.workspaces.FaviconBuilderWorkspace
import com.example.ui.workspaces.GenericCalculatorWorkspace
import com.example.ui.workspaces.IcsGeneratorWorkspace
import com.example.ui.workspaces.ImageFilterStudioWorkspace
import com.example.ui.workspaces.ImageResizerWorkspace
import com.example.ui.workspaces.ImageToPdfWorkspace
import com.example.ui.workspaces.ImageUpscalerWorkspace
import com.example.ui.workspaces.IpGeolocationWorkspace
import com.example.ui.workspaces.JsonFormatterWorkspace
import com.example.ui.workspaces.LoanCalculatorWorkspace
import com.example.ui.workspaces.MortgageCalculatorWorkspace
import com.example.ui.workspaces.OfficeConversionWorkspace
import com.example.ui.workspaces.PageSpeedWorkspace
import com.example.ui.workspaces.PdfCompressorWorkspace
import com.example.ui.workspaces.PdfESignWorkspace
import com.example.ui.workspaces.PdfMergerWorkspace
import com.example.ui.workspaces.PdfPasswordProtectWorkspace
import com.example.ui.workspaces.PdfRedactorWorkspace
import com.example.ui.workspaces.PdfToJpgWorkspace
import com.example.ui.workspaces.PdfTransformWorkspace
import com.example.ui.workspaces.PdfUnlockWorkspace
import com.example.ui.workspaces.QrGeneratorWorkspace
import com.example.ui.workspaces.ReminderSchedulerWorkspace
import com.example.ui.workspaces.ScientificCalculatorWorkspace
import com.example.ui.workspaces.ScreenshotBeautifierWorkspace
import com.example.ui.workspaces.SecurityGeneratorWorkspace
import com.example.ui.workspaces.SitemapAuditWorkspace
import com.example.ui.workspaces.SslCheckerWorkspace
import com.example.ui.workspaces.SubtitleGeneratorWorkspace
import com.example.ui.workspaces.SvgRasterizerWorkspace
import com.example.ui.workspaces.TextProcessorWorkspace
import com.example.ui.workspaces.UnitConverterWorkspace
import com.example.ui.workspaces.UsTaxCalculatorWorkspace
import com.example.ui.workspaces.VideoStudioWorkspace
import com.example.ui.workspaces.WhoisLookupWorkspace
import com.example.viewmodel.AiTextUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToolWorkspaceScreen(
    tool: ToolDefinition,
    favoriteIds: Set<String>,
    aiState: AiTextUiState,
    onBack: () -> Unit,
    onToggleFavorite: (ToolDefinition) -> Unit,
    onOpenTool: (ToolDefinition) -> Unit,
    onOpenProductivity: (Int) -> Unit,
    onRunAiTool: (toolName: String, instruction: String, userInput: String) -> Unit,
    onResetAiTool: () -> Unit,
    onSaveReport: (title: String, summary: String, payloadText: String) -> Unit,
    onToast: (String) -> Unit
) {
    BackHandler(onBack = onBack)
    DisposableEffect(tool.id) { onDispose { onResetAiTool() } }

    val category = remember(tool.categoryId) { ToolRegistry.getCategoryById(tool.categoryId) }
    val related = remember(tool.id) { ToolRegistry.relatedTools(tool, 4) }
    val isFavorite = tool.id in favoriteIds
    val accent = category?.accentColor ?: TvPrimary

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 4.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                    title = {
                        Column {
                            Text(
                                text = category?.shortName ?: "Tool",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = accent,
                                maxLines = 1
                            )
                            Text(
                                text = tool.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("workspace_back_btn")) {
                            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                        }
                    },
                    actions = {
                        IconButton(onClick = { onToggleFavorite(tool) }, modifier = Modifier.testTag("workspace_fav_btn")) {
                            Icon(
                                imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                contentDescription = if (isFavorite) "Remove favorite" else "Add favorite",
                                tint = if (isFavorite) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                )
            }
        }
    ) { pad ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(pad),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Breadcrumb row
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text("Home", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(category?.shortName ?: "Tools", style = MaterialTheme.typography.labelSmall, color = accent, fontWeight = FontWeight.SemiBold)
                    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        tool.name,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // 3D Header summary card
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    shadowElevation = 2.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon3DBadge(
                            icon = toolIconVector(tool.iconKey),
                            contentDescription = tool.name,
                            accentColor = accent,
                            size = 52.dp,
                            iconSize = 26.dp,
                            cornerRadius = 16.dp
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                AvailabilityBadge(tool.availability)
                                Text(
                                    tool.processingType.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                tool.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Interactive Workspace
            item {
                when (tool.workspaceType) {
                    ToolWorkspaceType.PDF_COMPRESSOR -> PdfCompressorWorkspace(onToast)
                    ToolWorkspaceType.PDF_MERGER -> PdfMergerWorkspace(onToast)
                    ToolWorkspaceType.PDF_SPLITTER,
                    ToolWorkspaceType.PDF_ROTATOR,
                    ToolWorkspaceType.PDF_WATERMARK,
                    ToolWorkspaceType.PDF_METADATA_CLEANER,
                    ToolWorkspaceType.PDF_PAGE_NUMBERER -> PdfTransformWorkspace(tool.workspaceType, onToast)
                    ToolWorkspaceType.IMAGE_TO_PDF -> ImageToPdfWorkspace(onToast)
                    ToolWorkspaceType.PDF_TO_JPG -> PdfToJpgWorkspace(onToast)
                    ToolWorkspaceType.IMAGE_RESIZER -> ImageResizerWorkspace(onToast)
                    ToolWorkspaceType.IMAGE_FILTER_STUDIO -> ImageFilterStudioWorkspace(onToast)
                    ToolWorkspaceType.EXIF_VIEWER -> ExifViewerWorkspace(onToast)
                    ToolWorkspaceType.FAVICON_BUILDER -> FaviconBuilderWorkspace(onToast)
                    ToolWorkspaceType.SCREENSHOT_BEAUTIFIER -> ScreenshotBeautifierWorkspace(onToast)
                    ToolWorkspaceType.QR_GENERATOR -> QrGeneratorWorkspace(onToast)
                    ToolWorkspaceType.JSON_FORMATTER -> JsonFormatterWorkspace(onSaveReport, onToast)
                    ToolWorkspaceType.SCIENTIFIC_CALC -> ScientificCalculatorWorkspace(onSaveReport, onToast)
                    ToolWorkspaceType.MORTGAGE_CALC -> MortgageCalculatorWorkspace(onSaveReport, onToast)
                    ToolWorkspaceType.LOAN_CALC -> LoanCalculatorWorkspace(onSaveReport, onToast)
                    ToolWorkspaceType.US_TAX_CALC -> UsTaxCalculatorWorkspace(onSaveReport, onToast)
                    ToolWorkspaceType.BMI_CALC -> BmiCalculatorWorkspace(onSaveReport, onToast)
                    ToolWorkspaceType.UNIT_CONVERTER -> UnitConverterWorkspace(onToast)
                    ToolWorkspaceType.CURRENCY_CONVERTER -> CurrencyConverterWorkspace(onToast)
                    ToolWorkspaceType.FINANCIAL_GENERIC_CALC,
                    ToolWorkspaceType.HEALTH_GENERIC_CALC,
                    ToolWorkspaceType.BUSINESS_CREATOR_CALC -> GenericCalculatorWorkspace(tool, onSaveReport, onToast)
                    ToolWorkspaceType.DATE_TIME_CALC -> DateTimeCalcWorkspace(onToast)
                    ToolWorkspaceType.TEXT_PROCESSOR -> TextProcessorWorkspace(onToast)
                    ToolWorkspaceType.DEVELOPER_UTILITY -> DeveloperUtilityWorkspace(tool, onToast)
                    ToolWorkspaceType.SECURITY_GENERATOR -> SecurityGeneratorWorkspace(onToast)
                    ToolWorkspaceType.SSL_CHECKER -> SslCheckerWorkspace(onToast)
                    ToolWorkspaceType.ICS_GENERATOR -> IcsGeneratorWorkspace(onToast)
                    ToolWorkspaceType.AI_TOOL_RUNNER -> AiToolRunnerWorkspace(tool, aiState, onRunAiTool, onSaveReport, onToast)
                    ToolWorkspaceType.PRODUCTIVITY_HUB -> {
                        val targetTab = remember(tool.id) {
                            val name = tool.name.lowercase()
                            when {
                                "task" in name || "to-do" in name || "todo" in name -> 1
                                "habit" in name || "streak" in name -> 2
                                "pomodoro" in name || "focus" in name || "timer" in name -> 3
                                "report" in name || "saved" in name -> 4
                                else -> 0
                            }
                        }
                        LaunchedEffect(tool.id) { onOpenProductivity(targetTab) }
                        Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface) {
                            Text("Opening Productivity Hub...", modifier = Modifier.padding(16.dp))
                        }
                    }
                    ToolWorkspaceType.PDF_TO_WORD,
                    ToolWorkspaceType.WORD_TO_PDF,
                    ToolWorkspaceType.PDF_TO_EXCEL,
                    ToolWorkspaceType.PDF_TO_PPTX,
                    ToolWorkspaceType.PDF_OCR -> OfficeConversionWorkspace(tool.workspaceType, onToast)
                    ToolWorkspaceType.PDF_ESIGN -> PdfESignWorkspace(onToast)
                    ToolWorkspaceType.PDF_REDACTOR -> PdfRedactorWorkspace(onToast)
                    ToolWorkspaceType.BG_REMOVER -> BackgroundRemoverWorkspace(onToast)
                    ToolWorkspaceType.IMAGE_UPSCALER -> ImageUpscalerWorkspace(onToast)
                    ToolWorkspaceType.SVG_RASTERIZER -> SvgRasterizerWorkspace(onToast)
                    ToolWorkspaceType.VIDEO_COMPRESSOR,
                    ToolWorkspaceType.VIDEO_TO_AUDIO,
                    ToolWorkspaceType.VIDEO_TRIMMER,
                    ToolWorkspaceType.VIDEO_TO_GIF,
                    ToolWorkspaceType.VIDEO_ASPECT_RESIZER,
                    ToolWorkspaceType.VIDEO_CONVERTER -> VideoStudioWorkspace(tool.workspaceType, onToast)
                    ToolWorkspaceType.AUDIO_COMPRESSOR,
                    ToolWorkspaceType.WAV_TO_AAC,
                    ToolWorkspaceType.AUDIO_CLEANER,
                    ToolWorkspaceType.AUDIO_TRIMMER,
                    ToolWorkspaceType.AUDIO_NORMALIZER,
                    ToolWorkspaceType.AUDIO_SPEED,
                    ToolWorkspaceType.SILENCE_REMOVER -> AudioStudioWorkspace(tool.workspaceType, onToast)
                    ToolWorkspaceType.SUBTITLE_GENERATOR -> SubtitleGeneratorWorkspace(onToast)
                    ToolWorkspaceType.API_INSPECTOR -> ApiInspectorWorkspace(onToast)
                    ToolWorkspaceType.BREACH_LOOKUP -> BreachLookupWorkspace(onToast)
                    ToolWorkspaceType.DNS_LOOKUP -> DnsLookupWorkspace(onToast)
                    ToolWorkspaceType.IP_GEOLOCATION -> IpGeolocationWorkspace(onToast)
                    ToolWorkspaceType.REMINDER_SCHEDULER -> ReminderSchedulerWorkspace(onToast)
                    ToolWorkspaceType.SITEMAP_AUDIT -> SitemapAuditWorkspace(onToast)
                    ToolWorkspaceType.PAGESPEED_RUNNER -> PageSpeedWorkspace(onToast)
                    ToolWorkspaceType.WHOIS_LOOKUP -> WhoisLookupWorkspace(onToast)
                    ToolWorkspaceType.AHREFS_CRAWLER_IPS -> AhrefsCrawlerIpsWorkspace(onToast)
                    ToolWorkspaceType.PDF_PASSWORD_PROTECT -> PdfPasswordProtectWorkspace(onToast)
                    ToolWorkspaceType.PDF_UNLOCK -> PdfUnlockWorkspace(onToast)
                    ToolWorkspaceType.BACKEND_PLACEHOLDER -> BackendRequiredWorkspace(tool)
                }
            }

            // Privacy Notice Pill
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, TvLightActiveBorder.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Outlined.VerifiedUser,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            tool.privacyNote,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Related Tools
            if (related.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionHeader(title = "Related Tools", subtitle = "More from ${category?.name ?: "this category"}")
                        related.forEach { rel ->
                            ToolListRow(
                                tool = rel,
                                isFavorite = rel.id in favoriteIds,
                                onClick = { onOpenTool(rel) },
                                onToggleFavorite = { onToggleFavorite(rel) }
                            )
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}
