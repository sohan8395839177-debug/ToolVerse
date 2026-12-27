package com.example.registry

enum class ToolFilterMode(val label: String) {
    ALL("All"),
    READY("Ready Now"),
    AI("Gemini AI"),
    FAVORITES("Favorites"),
    POPULAR("Popular")
}

enum class ToolSortMode(val label: String) {
    POPULARITY("Popular"),
    NAME_ASC("A–Z"),
    CATEGORY("Category")
}

object ToolRegistry {
    val categories: List<ToolCategory> = listOf(
        ToolCategory("pdf-docs", "A", "PDF & Document Tools", "PDF & Docs", "Compress, inspect, and convert PDFs", 0xFF6C4DFF, "picture_as_pdf"),
        ToolCategory("image-photo", "B", "Image & Photo Studio", "Images", "Resize, compress, filter & palettes", 0xFF805CFF, "image"),
        ToolCategory("video-audio", "C", "Video & Audio Suite", "Media", "Server-side transcoding & editing", 0xFFEC4899, "videocam"),
        ToolCategory("basic-calc", "D", "Math & Scientific Calculators", "Math", "Scientific parser, stats & percentages", 0xFF3B82F6, "calculate"),
        ToolCategory("financial", "E", "Financial Calculators", "Finance", "Mortgage, loan, 401(k) & ROI", 0xFF22C55E, "account_balance"),
        ToolCategory("us-tax", "F", "US Tax & Income (2025)", "US Tax", "IRS brackets, FICA & all 50 states", 0xFF0EA5E9, "receipt_long"),
        ToolCategory("business", "G", "Business & Creator Fees", "Business", "Etsy, eBay, Amazon, YouTube & NOI", 0xFFF59E0B, "store"),
        ToolCategory("health", "H", "Health & Wellness", "Health", "BMI, BMR, TDEE, water & HR zones", 0xFF14B8A6, "favorite"),
        ToolCategory("date-time", "I", "Date, Time & Timestamps", "Date/Time", "Offsets, epochs, deadlines & focus", 0xFF3B82F6, "schedule"),
        ToolCategory("units", "J", "Unit Converters", "Units", "10 physical measurement categories", 0xFF6C4DFF, "swap_horiz"),
        ToolCategory("text-writing", "K", "Text & Writing Tools", "Text", "Word counts, cases & AI polish", 0xFF8B5CF6, "text_fields"),
        ToolCategory("dev-tools", "L", "Developer Utilities", "Dev Tools", "JSON, Base64, JWT, Regex & SQL", 0xFF2563EB, "code"),
        ToolCategory("security-qr", "M", "Security & QR Studio", "Security", "QR PNGs, CSPRNG passwords & entropy", 0xFF10B981, "security"),
        ToolCategory("productivity", "N", "Productivity Hub", "Tasks", "Cloud notes, to-dos, habits & focus", 0xFF7C3AED, "check_box"),
        ToolCategory("ai-studio", "O", "AI Studio & Assistants", "AI Studio", "Live Gemini streaming & prompts", 0xFF6C4DFF, "auto_awesome"),
        ToolCategory("seo-web", "P", "SEO, Web & Marketing", "SEO & Web", "UTM links, meta tags & copy labs", 0xFF0284C7, "public")
    )

    val allTools: List<ToolDefinition> by lazy { buildToolsPartA() + buildToolsPartB() }

    private val toolsById by lazy { allTools.associateBy { it.id } }
    private val categoriesById by lazy { categories.associateBy { it.id } }

    val functionalCount: Int by lazy { allTools.count { it.availability == ToolAvailability.FUNCTIONAL } }
    val aiPoweredCount: Int by lazy { allTools.count { it.availability == ToolAvailability.AI_POWERED } }

    val popularTools: List<ToolDefinition> by lazy { allTools.filter { it.popular }.sortedByDescending { it.popularityScore } }
    val trendingTools: List<ToolDefinition> by lazy { allTools.filter { it.trending }.sortedByDescending { it.popularityScore } }
    val newTools: List<ToolDefinition> by lazy { allTools.filter { it.newlyAdded } }
    val recommendedTools: List<ToolDefinition> by lazy {
        listOf("tv_067", "tv_087", "tv_051", "tv_179", "tv_189", "tv_221").mapNotNull { toolsById[it] }
    }

    fun getToolById(id: String): ToolDefinition? = toolsById[id]
    fun getCategoryById(id: String): ToolCategory? = categoriesById[id]
    fun countInCategory(categoryId: String): Int = allTools.count { it.categoryId == categoryId }

    fun relatedTools(tool: ToolDefinition, limit: Int = 4): List<ToolDefinition> =
        allTools.filter { it.categoryId == tool.categoryId && it.id != tool.id }
            .sortedByDescending { it.popularityScore }
            .take(limit)

    fun search(
        query: String,
        categoryId: String?,
        filterMode: ToolFilterMode,
        sortMode: ToolSortMode,
        favoriteIds: Set<String>,
        disabledIds: Set<String> = emptySet()
    ): List<ToolDefinition> {
        val q = query.trim().lowercase()
        val filtered = allTools.filter { tool ->
            if (tool.id in disabledIds && filterMode != ToolFilterMode.ALL) return@filter false
            if (categoryId != null && tool.categoryId != categoryId) return@filter false
            val matchesMode = when (filterMode) {
                ToolFilterMode.ALL -> true
                ToolFilterMode.READY -> tool.availability == ToolAvailability.FUNCTIONAL
                ToolFilterMode.AI -> tool.availability == ToolAvailability.AI_POWERED
                ToolFilterMode.FAVORITES -> tool.id in favoriteIds
                ToolFilterMode.POPULAR -> tool.popular
            }
            if (!matchesMode) return@filter false
            if (q.isEmpty()) return@filter true
            val catName = categoriesById[tool.categoryId]?.name.orEmpty().lowercase()
            tool.name.lowercase().contains(q) || tool.description.lowercase().contains(q) || catName.contains(q)
        }
        return when (sortMode) {
            ToolSortMode.POPULARITY -> filtered.sortedByDescending { it.popularityScore }
            ToolSortMode.NAME_ASC -> filtered.sortedBy { it.name.lowercase() }
            ToolSortMode.CATEGORY -> filtered.sortedWith(compareBy({ it.categoryId }, { it.name }))
        }
    }
}
