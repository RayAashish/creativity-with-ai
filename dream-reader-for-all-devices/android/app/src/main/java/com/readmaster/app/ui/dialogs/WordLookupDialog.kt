package com.readmaster.app.ui.dialogs

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.readmaster.app.data.dictionary.VocabEntry

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WordLookupDialog(
    vocabEntry: VocabEntry,
    isLoading: Boolean = false,
    onSpeak: (String) -> Unit,
    onSaveWord: (VocabEntry) -> Unit,
    onDismiss: () -> Unit
) {
    val isSentence = vocabEntry.senses.firstOrNull()?.partOfSpeech == "sentence" ||
        vocabEntry.word.trim().contains(' ')
    // 0: English, 1: Hindi, 2: Nepali, 3: All (Sentences default to All so translations appear immediately)
    var selectedTab by remember(vocabEntry.word, isSentence) { mutableIntStateOf(if (isSentence) 3 else 0) }
    var isSaved by remember(vocabEntry.word) { mutableStateOf(false) }
    val clipboardManager = LocalClipboardManager.current
    val context = LocalContext.current

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = Color(0xFF161A23),
            border = BorderStroke(1.dp, Color(0xFF2B3445)),
            tonalElevation = 12.dp,
            shadowElevation = 24.dp,
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 520.dp)
                .heightIn(max = 680.dp)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp)
            ) {
                // Balanced Header: Word + Phonetics on left, Cleanly spaced action icons on right
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 12.dp)
                    ) {
                        Text(
                            text = vocabEntry.word,
                            fontSize = if (isSentence || vocabEntry.word.length > 26) 17.sp else 23.sp,
                            lineHeight = if (isSentence) 23.sp else 29.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFF8FAFC),
                            maxLines = if (isSentence) 8 else 3,
                            overflow = TextOverflow.Ellipsis
                        )

                        if (vocabEntry.phonetic.isNotBlank() || vocabEntry.devanagariPhonetic.isNotBlank()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (vocabEntry.phonetic.isNotBlank()) {
                                    Text(
                                        text = vocabEntry.phonetic,
                                        fontSize = 13.5.sp,
                                        fontFamily = FontFamily.Monospace,
                                        color = Color(0xFF94A3B8)
                                    )
                                }
                                if (vocabEntry.devanagariPhonetic.isNotBlank()) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(Color(0xFF2E2A6E))
                                            .border(1.dp, Color(0xFF4F46E5), RoundedCornerShape(6.dp))
                                            .padding(horizontal = 8.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = vocabEntry.devanagariPhonetic,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color(0xFFC7D2FE)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        IconButton(
                            onClick = { onSpeak(vocabEntry.word) },
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF4F46E5))
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = "Pronounce",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        IconButton(
                            onClick = {
                                val hindi = vocabEntry.senses.firstOrNull()?.hindi?.joinToString(", ") ?: ""
                                val nepali = vocabEntry.senses.firstOrNull()?.nepali?.joinToString(", ") ?: ""
                                val textToCopy = "${vocabEntry.word}\nHindi: $hindi\nNepali: $nepali"
                                clipboardManager.setText(AnnotatedString(textToCopy))
                                android.widget.Toast.makeText(context, "Translation copied", android.widget.Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF242B38))
                        ) {
                            Icon(
                                imageVector = Icons.Default.ContentCopy,
                                contentDescription = "Copy Translation",
                                tint = Color(0xFFE2E8F0),
                                modifier = Modifier.size(16.dp)
                            )
                        }

                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF242B38))
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Close",
                                tint = Color(0xFF94A3B8),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                if (isLoading) {
                    Spacer(modifier = Modifier.height(10.dp))
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(4.dp)),
                        color = Color(0xFF818CF8),
                        trackColor = Color(0xFF242A38)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (isSentence) "Translating complete sentence..." else "Fetching live dictionary & translation...",
                        fontSize = 11.5.sp,
                        color = Color(0xFF94A3B8)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Crisp Segmented Pill Tabs (Consistent rendering across all Android fonts)
                val tabTitles = listOf("English", "Hindi", "Nepali", "All")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF0E1117))
                        .border(1.dp, Color(0xFF262E3E), RoundedCornerShape(12.dp))
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    tabTitles.forEachIndexed { index, title ->
                        val active = selectedTab == index
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(9.dp))
                                .background(if (active) Color(0xFF4F46E5) else Color.Transparent)
                                .clickable { selectedTab = index }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = title,
                                fontSize = 12.5.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                color = if (active) Color.White else Color(0xFF94A3B8),
                                maxLines = 1
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Scrollable Senses Content
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                ) {
                    vocabEntry.senses.forEach { sense ->
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF11151E)),
                            border = BorderStroke(1.dp, Color(0xFF242B3A)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                        ) {
                            Column(modifier = Modifier.padding(15.dp)) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(Color(0xFF2E2A6E))
                                        .border(1.dp, Color(0xFF4338CA), RoundedCornerShape(6.dp))
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = sense.partOfSpeech.uppercase(),
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFC7D2FE)
                                    )
                                }

                                Spacer(modifier = Modifier.height(10.dp))

                                if (selectedTab == 0 || selectedTab == 3) {
                                    Text(
                                        text = "DEFINITION",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF94A3B8)
                                    )
                                    Text(
                                        text = sense.englishDefinition,
                                        fontSize = 14.5.sp,
                                        lineHeight = 20.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = Color(0xFFF1F5F9),
                                        modifier = Modifier.padding(top = 3.dp, bottom = 10.dp)
                                    )

                                    if (sense.synonyms.isNotEmpty()) {
                                        Text(
                                            text = "SYNONYMS",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF38BDF8)
                                        )
                                        Spacer(modifier = Modifier.height(5.dp))
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)
                                        ) {
                                            sense.synonyms.distinct().forEach { syn ->
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(16.dp))
                                                        .background(Color(0xFF0C4A6E))
                                                        .border(1.dp, Color(0xFF0284C7), RoundedCornerShape(16.dp))
                                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                                ) {
                                                    Text(
                                                        text = syn,
                                                        fontSize = 12.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = Color(0xFFBAE6FD)
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    if (sense.antonyms.isNotEmpty()) {
                                        Text(
                                            text = "ANTONYMS",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFFF87171)
                                        )
                                        Spacer(modifier = Modifier.height(5.dp))
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)
                                        ) {
                                            sense.antonyms.distinct().forEach { ant ->
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(16.dp))
                                                        .background(Color(0xFF450A0A))
                                                        .border(1.dp, Color(0xFFDC2626), RoundedCornerShape(16.dp))
                                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                                ) {
                                                    Text(
                                                        text = ant,
                                                        fontSize = 12.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = Color(0xFFFECACA)
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    // Deduplicated usage examples
                                    val uniqueExamples = buildList {
                                        if (sense.exampleSentence.isNotBlank() &&
                                            sense.exampleSentence.trim() != vocabEntry.word.trim()
                                        ) {
                                            add(sense.exampleSentence.trim())
                                        }
                                        for (ex in sense.additionalExamples) {
                                            val clean = ex.trim()
                                            if (clean.isNotBlank() && clean != vocabEntry.word.trim()) {
                                                add(clean)
                                            }
                                        }
                                    }.distinctBy { it.lowercase() }

                                    if (uniqueExamples.isNotEmpty()) {
                                        Text(
                                            text = "EXAMPLES",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF94A3B8)
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        uniqueExamples.forEach { ex ->
                                            Row(
                                                modifier = Modifier.padding(bottom = 4.dp),
                                                verticalAlignment = Alignment.Top
                                            ) {
                                                Text(
                                                    text = "• ",
                                                    fontSize = 13.sp,
                                                    color = Color(0xFF818CF8),
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = "“$ex”",
                                                    fontSize = 13.sp,
                                                    lineHeight = 18.sp,
                                                    fontStyle = FontStyle.Italic,
                                                    color = Color(0xFFCBD5E1)
                                                )
                                            }
                                        }
                                    }
                                }

                                if (selectedTab == 1 || selectedTab == 3) {
                                    if (selectedTab == 3) {
                                        Spacer(modifier = Modifier.height(8.dp))
                                        HorizontalDivider(color = Color(0xFF242A38))
                                        Spacer(modifier = Modifier.height(10.dp))
                                    }
                                    val hindiVal = sense.hindi.joinToString(", ")
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "HINDI TRANSLATION · हिन्दी",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFFFB923C)
                                        )
                                        Text(
                                            text = "Copy",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color(0xFF93C5FD),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(Color(0xFF1E293B))
                                                .clickable {
                                                    clipboardManager.setText(AnnotatedString(hindiVal))
                                                    android.widget.Toast.makeText(context, "Hindi translation copied", android.widget.Toast.LENGTH_SHORT).show()
                                                }
                                                .padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                    Text(
                                        text = hindiVal,
                                        fontSize = 16.sp,
                                        lineHeight = 22.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFFED7AA),
                                        modifier = Modifier.padding(top = 4.dp, bottom = 4.dp)
                                    )
                                }

                                if (selectedTab == 2 || selectedTab == 3) {
                                    if (selectedTab == 3) {
                                        Spacer(modifier = Modifier.height(8.dp))
                                        HorizontalDivider(color = Color(0xFF242A38))
                                        Spacer(modifier = Modifier.height(10.dp))
                                    }
                                    val nepaliVal = sense.nepali.joinToString(", ")
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "NEPALI TRANSLATION · नेपाली",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFFA78BFA)
                                        )
                                        Text(
                                            text = "Copy",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color(0xFF93C5FD),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(Color(0xFF1E293B))
                                                .clickable {
                                                    clipboardManager.setText(AnnotatedString(nepaliVal))
                                                    android.widget.Toast.makeText(context, "Nepali translation copied", android.widget.Toast.LENGTH_SHORT).show()
                                                }
                                                .padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                    Text(
                                        text = nepaliVal,
                                        fontSize = 16.sp,
                                        lineHeight = 22.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFDDD6FE),
                                        modifier = Modifier.padding(top = 4.dp, bottom = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(color = Color(0xFF242B3A))
                Spacer(modifier = Modifier.height(12.dp))

                // Bottom CTA: Save to Notebook
                Button(
                    onClick = {
                        onSaveWord(vocabEntry)
                        isSaved = true
                    },
                    enabled = !isSaved,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isSaved) Color(0xFF059669) else Color(0xFF4F46E5),
                        disabledContainerColor = Color(0xFF059669)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                ) {
                    Icon(
                        imageVector = if (isSaved) Icons.Default.Check else Icons.Default.BookmarkAdd,
                        contentDescription = "Save",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isSaved) "Saved to Notebook" else if (isSentence) "Save Sentence to Notebook" else "Save Word to Notebook",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }
            }
        }
    }
}
