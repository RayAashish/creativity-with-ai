package com.antigravity.note.ui.canvas

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.antigravity.note.library.db.PageEntity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class IndexedTopicPage(
    val displayNumber: Int,
    val page: PageEntity
)

data class TopicIndexGroup(
    val baseTitle: String,
    val entries: List<IndexedTopicPage>
)

private val TOPIC_CONTINUATION_SUFFIX = Regex(
    """\s*(?:\(\d+\)|\[\s*(?:cont\.?|part\s*\d+)\s*\]|-\s*(?:part\s*\d+|cont\.?)|part\s*\d+|cont\.?)\s*$""",
    RegexOption.IGNORE_CASE
)

fun extractBaseTopicTitle(rawTitle: String, fallbackPageNumber: Int = 1): String {
    val trimmed = rawTitle.trim()
    if (trimmed.isEmpty()) return "Untitled Topic ($fallbackPageNumber)"
    val cleaned = trimmed.replace(TOPIC_CONTINUATION_SUFFIX, "").trim()
    return if (cleaned.isNotEmpty()) cleaned else trimmed
}

fun formatPageRangeSummary(numbers: List<Int>): String {
    if (numbers.isEmpty()) return ""
    val sorted = numbers.distinct().sorted()
    val ranges = mutableListOf<String>()
    var start = sorted[0]
    var prev = sorted[0]
    for (i in 1 until sorted.size) {
        val cur = sorted[i]
        if (cur == prev + 1) {
            prev = cur
        } else {
            ranges += if (start == prev) String.format(Locale.US, "%02d", start)
            else "${String.format(Locale.US, "%02d", start)}–${String.format(Locale.US, "%02d", prev)}"
            start = cur
            prev = cur
        }
    }
    ranges += if (start == prev) String.format(Locale.US, "%02d", start)
    else "${String.format(Locale.US, "%02d", start)}–${String.format(Locale.US, "%02d", prev)}"
    return ranges.joinToString(", ")
}

fun groupPagesByTopic(sortedPages: List<PageEntity>): List<TopicIndexGroup> {
    if (sortedPages.isEmpty()) return emptyList()
    val buckets = LinkedHashMap<String, MutableList<IndexedTopicPage>>()
    val displayTitles = HashMap<String, String>()
    sortedPages.forEachIndexed { idx, page ->
        val displayNum = idx + 1
        val baseTitle = extractBaseTopicTitle(page.title, displayNum)
        val key = baseTitle.lowercase(Locale.ROOT)
        displayTitles.putIfAbsent(key, baseTitle)
        buckets.getOrPut(key) { mutableListOf() }.add(IndexedTopicPage(displayNum, page))
    }
    return buckets.entries.map { (key, list) ->
        TopicIndexGroup(
            baseTitle = displayTitles[key] ?: key,
            entries = list
        )
    }
}

/**
 * Physical A4 Notebook Cover / Auto-Generated Table of Contents (Index Page).
 *
 * Groups multi-page topics ("XYZ", "XYZ (2)", etc.) into unified Chapter rows with condensed
 * page ranges ("03–05"), direct per-page pills (P3, P4, P5), "+ Cont." quick continuation,
 * and 1-tap Book PDF export.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NotebookIndexPage(
    notebookTitle: String,
    subjectTitle: String?,
    isStarred: Boolean,
    pages: List<PageEntity>,
    activePageId: String?,
    isDarkMode: Boolean,
    onOpenPage: (pageId: String) -> Unit,
    onRenamePageTopic: (PageEntity) -> Unit,
    onCreateNewTopicPage: () -> Unit,
    onToggleStarNotebook: () -> Unit,
    onExportBookPdf: () -> Unit = {},
    onRenameTopicGroup: ((List<PageEntity>, String) -> Unit)? = null,
    onContinueTopic: ((baseTitle: String, templateName: String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }

    val sortedPages = remember(pages) {
        pages.sortedBy { it.pageIndex }
    }
    val topicGroups = remember(sortedPages) {
        groupPagesByTopic(sortedPages)
    }
    val filteredGroups = remember(topicGroups, searchQuery) {
        if (searchQuery.isBlank()) topicGroups
        else topicGroups.filter { group ->
            group.baseTitle.contains(searchQuery, ignoreCase = true) ||
                group.entries.any { (_, page) ->
                    page.title.contains(searchQuery, ignoreCase = true) ||
                        page.tags.contains(searchQuery, ignoreCase = true) ||
                        (page.difficulty?.contains(searchQuery, ignoreCase = true) == true)
                }
        }
    }

    val dsaPagesCount = remember(sortedPages) { sortedPages.count { it.isProblemPage || it.difficulty != null } }
    val solvedCount = remember(sortedPages) {
        sortedPages.count { it.problemStatus == "Solved" || it.problemStatus == "Mastered" }
    }
    val dateFormatter = remember { SimpleDateFormat("dd MMM", Locale.getDefault()) }

    val deskColor = if (isDarkMode) Color(0xFF0E1015) else Color(0xFFE7E2D8)
    val sheetBg = if (isDarkMode) Color(0xFF1D2027) else Color(0xFFFBF8F2)
    val sheetBorder = if (isDarkMode) Color(0xFF313542) else Color(0xFFDAD3C5)
    val textPrimary = if (isDarkMode) Color(0xFFF3F4F6) else Color(0xFF1A1D24)
    val textMuted = if (isDarkMode) Color(0xFF9CA3AF) else Color(0xFF6B7280)
    val ruleLineColor = if (isDarkMode) Color(0xFF2B2F3A) else Color(0xFFE6DFD1)
    val marginRuleColor = if (isDarkMode) Color(0x55F59E0B) else Color(0x55DC2626)
    val goldAccent = Color(0xFFF59E0B)
    val goldDeep = Color(0xFFD97706)
    val emeraldAccent = Color(0xFF10B981)
    val rowHoverBg = if (isDarkMode) Color(0xFF252933) else Color(0xFFF3EFE6)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(deskColor)
            .padding(start = 18.dp, end = 18.dp, top = 66.dp, bottom = 78.dp),
        contentAlignment = Alignment.Center
    ) {
        // Centered A4 Proportion Sheet
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .aspectRatio(2100f / 2970f, matchHeightConstraintsFirst = true)
                .widthIn(max = 760.dp)
                .shadow(
                    elevation = 16.dp,
                    shape = RoundedCornerShape(10.dp),
                    ambientColor = Color.Black.copy(alpha = 0.45f),
                    spotColor = Color.Black.copy(alpha = 0.5f)
                )
                .clip(RoundedCornerShape(10.dp))
                .background(sheetBg)
                .border(1.dp, sheetBorder, RoundedCornerShape(10.dp))
                .pointerInput(sortedPages) {
                    if (sortedPages.isNotEmpty()) {
                        var totalDrag = 0f
                        detectHorizontalDragGestures(
                            onDragStart = { totalDrag = 0f },
                            onHorizontalDrag = { _, dragAmount -> totalDrag += dragAmount },
                            onDragEnd = {
                                if (totalDrag < -110f) {
                                    onOpenPage(sortedPages.first().pageId)
                                }
                            }
                        )
                    }
                }
        ) {
            // Physical Notebook Left Spine Shading & Vertical Margin Rule
            Canvas(modifier = Modifier.fillMaxSize()) {
                val spineW = 18.dp.toPx()
                drawRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = if (isDarkMode) 0.34f else 0.12f),
                            Color.Transparent
                        ),
                        startX = 0f,
                        endX = spineW
                    ),
                    size = androidx.compose.ui.geometry.Size(spineW, size.height)
                )
                val marginX = 56.dp.toPx()
                drawLine(
                    color = marginRuleColor,
                    start = Offset(marginX, 0f),
                    end = Offset(marginX, size.height),
                    strokeWidth = 1.4.dp.toPx()
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 22.dp, end = 22.dp, top = 22.dp, bottom = 18.dp)
            ) {
                // Header Section (indented cleanly to align inside ruled sheet margin)
                Column(modifier = Modifier.padding(start = 44.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(goldAccent.copy(alpha = 0.16f))
                                    .border(1.dp, goldAccent.copy(alpha = 0.38f), RoundedCornerShape(6.dp))
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        Icons.Default.MenuBook,
                                        contentDescription = null,
                                        tint = goldAccent,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = "INDEX · TABLE OF CONTENTS",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.8.sp,
                                        color = goldAccent
                                    )
                                }
                            }
                            if (!subjectTitle.isNullOrBlank()) {
                                Text(
                                    text = subjectTitle,
                                    fontSize = 12.sp,
                                    color = textMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            IconButton(
                                onClick = onToggleStarNotebook,
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(
                                    imageVector = if (isStarred) Icons.Default.Star else Icons.Default.StarBorder,
                                    contentDescription = "Star Notebook",
                                    tint = if (isStarred) goldAccent else textMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            if (sortedPages.isNotEmpty()) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = rowHoverBg,
                                    modifier = Modifier
                                        .border(1.dp, goldAccent.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { onExportBookPdf() }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.PictureAsPdf,
                                            contentDescription = "Export Book PDF",
                                            tint = goldAccent,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = "Book PDF",
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = textPrimary
                                        )
                                    }
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = goldAccent,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onCreateNewTopicPage() }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Add,
                                        contentDescription = null,
                                        tint = Color(0xFF111318),
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = "New Topic",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF111318)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = notebookTitle,
                        fontSize = 24.sp,
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Bold,
                        color = textPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    // Stats & Filter Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(rowHoverBg)
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = "${sortedPages.size} ${if (sortedPages.size == 1) "Page" else "Pages"} · ${topicGroups.size} ${if (topicGroups.size == 1) "Topic" else "Topics"}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = textMuted
                            )
                        }
                        if (dsaPagesCount > 0) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(emeraldAccent.copy(alpha = 0.14f))
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = "$solvedCount/$dsaPagesCount Solved",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = emeraldAccent
                                )
                            }
                        }

                        if (sortedPages.size > 4) {
                            Spacer(modifier = Modifier.weight(1f))
                            Row(
                                modifier = Modifier
                                    .width(210.dp)
                                    .height(30.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(rowHoverBg)
                                    .border(1.dp, ruleLineColor, RoundedCornerShape(8.dp))
                                    .padding(horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Default.Search,
                                    contentDescription = null,
                                    tint = textMuted,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Box(modifier = Modifier.weight(1f)) {
                                    if (searchQuery.isEmpty()) {
                                        Text("Filter topics...", fontSize = 11.sp, color = textMuted)
                                    }
                                    BasicTextField(
                                        value = searchQuery,
                                        onValueChange = { searchQuery = it },
                                        singleLine = true,
                                        textStyle = TextStyle(color = textPrimary, fontSize = 11.sp),
                                        cursorBrush = SolidColor(goldAccent),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                if (searchQuery.isNotEmpty()) {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = "Clear filter",
                                        tint = textMuted,
                                        modifier = Modifier
                                            .size(14.dp)
                                            .clickable { searchQuery = "" }
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(color = goldAccent.copy(alpha = 0.55f), thickness = 1.5.dp)

                // Table Columns Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "PG",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        color = textMuted,
                        modifier = Modifier.width(66.dp)
                    )
                    Text(
                        text = "TOPIC / CHAPTER",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                        color = textMuted,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "DETAILS",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                        color = textMuted,
                        modifier = Modifier.padding(end = 42.dp)
                    )
                }
                HorizontalDivider(color = ruleLineColor, thickness = 1.dp)

                // Dynamic Ruled Grouped Topic Rows
                if (filteredGroups.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = if (sortedPages.isEmpty()) "This notebook has no topic pages yet." else "No matching topics found.",
                                fontSize = 14.sp,
                                color = textMuted
                            )
                            OutlinedButton(
                                onClick = onCreateNewTopicPage,
                                border = androidx.compose.foundation.BorderStroke(1.dp, goldAccent),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = goldAccent)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Add First Topic Page", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentPadding = PaddingValues(vertical = 4.dp)
                    ) {
                        itemsIndexed(
                            items = filteredGroups,
                            key = { _, grp -> grp.baseTitle.lowercase(Locale.ROOT) + "_" + grp.entries.first().page.pageId }
                        ) { _, group ->
                            val primaryEntry = group.entries.firstOrNull { it.page.pageId == activePageId }
                                ?: group.entries.first()
                            val isGroupActive = group.entries.any { it.page.pageId == activePageId }
                            val rangeText = formatPageRangeSummary(group.entries.map { it.displayNumber })
                            val latestMod = group.entries.maxOf { it.page.modifiedAt }
                            val totalStrokes = group.entries.sumOf { it.page.strokeCount }
                            val dateLabel = remember(latestMod) {
                                dateFormatter.format(Date(latestMod))
                            }
                            val firstPage = group.entries.first().page
                            val lastPage = group.entries.last().page
                            val diff = group.entries.firstNotNullOfOrNull { it.page.difficulty }

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (isGroupActive) goldAccent.copy(alpha = 0.08f) else Color.Transparent)
                                    .clickable { onOpenPage(primaryEntry.page.pageId) }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 10.dp, horizontal = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    // Margin Page / Range Number (e.g. "03–05" or "01")
                                    Box(
                                        modifier = Modifier.width(66.dp),
                                        contentAlignment = Alignment.CenterStart
                                    ) {
                                        Text(
                                            text = rangeText,
                                            fontSize = if (rangeText.length > 5) 11.sp else 12.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = FontFamily.Monospace,
                                            color = if (isGroupActive) goldAccent else goldDeep,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    // Grouped Topic Name, Multi-Page Sub-Pills & Optional Metadata
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(end = 8.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = group.baseTitle,
                                                fontSize = 14.sp,
                                                fontWeight = if (isGroupActive) FontWeight.Bold else FontWeight.SemiBold,
                                                color = if (isGroupActive) goldAccent else textPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            if (group.entries.size > 1) {
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(4.dp))
                                                        .background(goldAccent.copy(alpha = 0.16f))
                                                        .padding(horizontal = 5.dp, vertical = 1.dp)
                                                ) {
                                                    Text(
                                                        text = "${group.entries.size} pgs",
                                                        fontSize = 9.5.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = goldDeep
                                                    )
                                                }
                                            }
                                        }

                                        if (group.entries.size > 1 || onContinueTopic != null) {
                                            Spacer(modifier = Modifier.height(4.dp))
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                if (group.entries.size > 1) {
                                                    group.entries.forEach { entry ->
                                                        val isCurrent = entry.page.pageId == activePageId
                                                        Surface(
                                                            shape = RoundedCornerShape(5.dp),
                                                            color = if (isCurrent) goldAccent else rowHoverBg,
                                                            modifier = Modifier
                                                                .border(
                                                                    0.8.dp,
                                                                    if (isCurrent) goldAccent else ruleLineColor,
                                                                    RoundedCornerShape(5.dp)
                                                                )
                                                                .clip(RoundedCornerShape(5.dp))
                                                                .clickable { onOpenPage(entry.page.pageId) }
                                                        ) {
                                                            Text(
                                                                text = "P${entry.displayNumber}",
                                                                fontSize = 10.sp,
                                                                fontFamily = FontFamily.Monospace,
                                                                fontWeight = FontWeight.Bold,
                                                                color = if (isCurrent) Color(0xFF111318) else textPrimary,
                                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                            )
                                                        }
                                                    }
                                                }
                                                if (onContinueTopic != null) {
                                                    Surface(
                                                        shape = RoundedCornerShape(5.dp),
                                                        color = emeraldAccent.copy(alpha = 0.12f),
                                                        modifier = Modifier
                                                            .border(0.8.dp, emeraldAccent.copy(alpha = 0.35f), RoundedCornerShape(5.dp))
                                                            .clip(RoundedCornerShape(5.dp))
                                                            .clickable {
                                                                onContinueTopic(group.baseTitle, lastPage.template)
                                                            }
                                                    ) {
                                                        Text(
                                                            text = "+ Cont.",
                                                            fontSize = 10.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = emeraldAccent,
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }

                                        if (!diff.isNullOrBlank() || firstPage.tags.isNotBlank()) {
                                            Spacer(modifier = Modifier.height(3.dp))
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                diff?.let { d ->
                                                    val diffColor = when (d) {
                                                        "Easy" -> Color(0xFF10B981)
                                                        "Medium" -> Color(0xFFF59E0B)
                                                        "Hard" -> Color(0xFFEF4444)
                                                        else -> textMuted
                                                    }
                                                    Text(
                                                        text = d,
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = diffColor
                                                    )
                                                }
                                                if (firstPage.tags.isNotBlank()) {
                                                    Text(
                                                        text = firstPage.tags.split(",").take(2).joinToString(" · "),
                                                        fontSize = 10.sp,
                                                        color = textMuted,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    // Date + Total Strokes
                                    Column(
                                        horizontalAlignment = Alignment.End,
                                        modifier = Modifier.padding(end = 6.dp)
                                    ) {
                                        Text(
                                            text = dateLabel,
                                            fontSize = 11.sp,
                                            color = textMuted
                                        )
                                        if (totalStrokes > 0) {
                                            Text(
                                                text = "$totalStrokes strokes",
                                                fontSize = 9.sp,
                                                color = textMuted.copy(alpha = 0.78f)
                                            )
                                        }
                                    }

                                    // Inline Edit Topic Name Button (renames entire group cleanly when wired)
                                    IconButton(
                                        onClick = {
                                            if (onRenameTopicGroup != null) {
                                                onRenameTopicGroup(group.entries.map { it.page }, group.baseTitle)
                                            } else {
                                                onRenamePageTopic(firstPage)
                                            }
                                        },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Edit,
                                            contentDescription = "Rename Topic",
                                            tint = textMuted,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }

                                    // Open Arrow
                                    Box(
                                        modifier = Modifier
                                            .size(24.dp)
                                            .clip(CircleShape)
                                            .background(goldAccent.copy(alpha = 0.14f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.ArrowForward,
                                            contentDescription = "Go to topic",
                                            tint = goldAccent,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                }
                                HorizontalDivider(color = ruleLineColor.copy(alpha = 0.7f), thickness = 0.8.dp)
                            }
                        }
                    }
                }

                // Bottom A4 Footer with Page Curl Callout
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Tip: Name each page by Topic — updates Index automatically",
                        fontSize = 10.sp,
                        color = textMuted,
                        modifier = Modifier.padding(start = 44.dp)
                    )
                    if (sortedPages.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = rowHoverBg,
                            modifier = Modifier
                                .border(1.dp, ruleLineColor, RoundedCornerShape(8.dp))
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onOpenPage(sortedPages.first().pageId) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Text(
                                    text = "Turn to Page 1",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = goldAccent
                                )
                                Icon(
                                    Icons.Default.ArrowForward,
                                    contentDescription = null,
                                    tint = goldAccent,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Decorative Bottom-Right Corner Curl Peel Hint
            if (sortedPages.isNotEmpty()) {
                Canvas(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(26.dp)
                        .clickable { onOpenPage(sortedPages.first().pageId) }
                ) {
                    val fold = size.width
                    val path = Path().apply {
                        moveTo(size.width - fold, size.height)
                        lineTo(size.width, size.height - fold)
                        lineTo(size.width - fold, size.height - fold)
                        close()
                    }
                    drawPath(path, color = goldAccent.copy(alpha = 0.25f))
                }
            }
        }
    }
}
