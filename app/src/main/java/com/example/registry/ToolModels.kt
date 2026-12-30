package com.example.registry

import androidx.compose.ui.graphics.Color

enum class ProcessingType(val label: String) {
    ON_DEVICE("On-Device"),
    AI_CLOUD("Gemini AI"),
    CLOUD_PENDING("Backend Required")
}

enum class AccessLevel(val label: String) {
    FREE("Free"),
    PRO("Pro"),
    BUSINESS("Business")
}

enum class ToolAvailability(val label: String) {
    FUNCTIONAL("Ready"),
    AI_POWERED("AI Powered"),
    REQUIRES_BACKEND("Server Setup Needed")
}

enum class ToolWorkspaceType {
    PDF_COMPRESSOR,
    PDF_MERGER,
    PDF_SPLITTER,
    IMAGE_TO_PDF,
    PDF_TO_JPG,
    PDF_ROTATOR,
    PDF_WATERMARK,
    PDF_METADATA_CLEANER,
    PDF_PAGE_NUMBERER,
    IMAGE_RESIZER,
    IMAGE_FILTER_STUDIO,
    EXIF_VIEWER,
    FAVICON_BUILDER,
    SCREENSHOT_BEAUTIFIER,
    QR_GENERATOR,
    JSON_FORMATTER,
    SCIENTIFIC_CALC,
    MORTGAGE_CALC,
    LOAN_CALC,
    US_TAX_CALC,
    BMI_CALC,
    UNIT_CONVERTER,
    CURRENCY_CONVERTER,
    FINANCIAL_GENERIC_CALC,
    HEALTH_GENERIC_CALC,
    DATE_TIME_CALC,
    TEXT_PROCESSOR,
    DEVELOPER_UTILITY,
    SECURITY_GENERATOR,
    SSL_CHECKER,
    ICS_GENERATOR,
    BUSINESS_CREATOR_CALC,
    AI_TOOL_RUNNER,
    PRODUCTIVITY_HUB,
    PDF_TO_WORD,
    WORD_TO_PDF,
    PDF_TO_EXCEL,
    PDF_TO_PPTX,
    PDF_OCR,
    PDF_ESIGN,
    PDF_REDACTOR,
    BG_REMOVER,
    IMAGE_UPSCALER,
    SVG_RASTERIZER,
    VIDEO_COMPRESSOR,
    VIDEO_TO_AUDIO,
    VIDEO_TRIMMER,
    VIDEO_TO_GIF,
    VIDEO_ASPECT_RESIZER,
    VIDEO_CONVERTER,
    AUDIO_COMPRESSOR,
    WAV_TO_AAC,
    AUDIO_CLEANER,
    AUDIO_TRIMMER,
    AUDIO_NORMALIZER,
    AUDIO_SPEED,
    SILENCE_REMOVER,
    SUBTITLE_GENERATOR,
    API_INSPECTOR,
    BREACH_LOOKUP,
    DNS_LOOKUP,
    IP_GEOLOCATION,
    REMINDER_SCHEDULER,
    SITEMAP_AUDIT,
    PAGESPEED_RUNNER,
    WHOIS_LOOKUP,
    AHREFS_CRAWLER_IPS,
    PDF_PASSWORD_PROTECT,
    PDF_UNLOCK,
    BACKEND_PLACEHOLDER
}

data class ToolCategory(
    val id: String,
    val code: String,
    val name: String,
    val shortName: String,
    val description: String,
    val accentHex: Long,
    val iconKey: String
) {
    val accentColor: Color get() = Color(accentHex)
}

data class ToolDefinition(
    val id: String,
    val slug: String,
    val name: String,
    val categoryId: String,
    val description: String,
    val iconKey: String,
    val processingType: ProcessingType,
    val accessLevel: AccessLevel,
    val availability: ToolAvailability,
    val workspaceType: ToolWorkspaceType,
    val handlerKey: String = id,
    val popular: Boolean = false,
    val trending: Boolean = false,
    val newlyAdded: Boolean = false,
    val version: String = "1.0.0",
    val popularityScore: Int = 50,
    val seoTitle: String = "$name — ToolVerse",
    val seoDescription: String = description,
    val privacyNote: String = when (processingType) {
        ProcessingType.ON_DEVICE -> "Processed locally on your device. Inputs never leave your phone unless you save a report."
        ProcessingType.AI_CLOUD -> "Sent securely via Firebase AI Logic with App Check attestation. Do not submit sensitive SSNs or passwords."
        ProcessingType.CLOUD_PENDING -> "Requires a configured server-side processing worker. Local fallback simulation is intentionally disabled."
    },
    val enabled: Boolean = true
)
