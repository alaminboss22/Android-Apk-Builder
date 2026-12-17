package com.example.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.AiProviderType
import com.example.domain.model.ModelPricingTier
import com.example.domain.model.ModelSpec

@Composable
fun PricingBadge(
    tier: ModelPricingTier,
    isBn: Boolean,
    modifier: Modifier = Modifier
) {
    val (label, color) = when (tier) {
        ModelPricingTier.FREE -> (if (isBn) "ফ্রি (Free)" else "Free") to MatrixTheme.colors.success
        ModelPricingTier.PAID -> (if (isBn) "পেইড (Paid)" else "Paid") to MatrixTheme.colors.primary
        ModelPricingTier.UNKNOWN -> (if (isBn) "মূল্য অজানা" else "Unknown Pricing") to MatrixTheme.colors.textSecondary
    }
    MatrixBadge(text = label, color = color, modifier = modifier)
}

@Composable
fun MarkdownCodeText(
    markdown: String,
    isBn: Boolean,
    onCopyCode: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val blocks = remember(markdown) { parseMarkdownBlocks(markdown) }
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        blocks.forEach { block ->
            when (block) {
                is MdBlock.Code -> {
                    CodeHighlightBlock(
                        language = block.language,
                        code = block.code,
                        isBn = isBn,
                        onCopy = { onCopyCode(block.code) }
                    )
                }
                is MdBlock.TextBlock -> {
                    val annotated = renderInlineMarkdown(
                        text = block.text,
                        primaryColor = MatrixTheme.colors.textPrimary,
                        accentColor = MatrixTheme.colors.accent,
                        codeBg = MatrixTheme.colors.surfaceElevated
                    )
                    Text(
                        text = annotated,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MatrixTheme.colors.textPrimary
                    )
                }
            }
        }
    }
}

@Composable
private fun CodeHighlightBlock(
    language: String,
    code: String,
    isBn: Boolean,
    onCopy: () -> Unit
) {
    val isDark = MatrixTheme.colors.isDark
    val codeSurface = if (isDark) Color(0xFF060A14) else Color(0xFFF1F5F9)
    val highlighted = remember(code, isDark) { highlightCode(code, isDark) }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = codeSurface,
        border = BorderStroke(0.5.dp, MatrixTheme.colors.border)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = language.ifBlank { "code" }.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MatrixTheme.colors.accent
                )
                IconButton(onClick = onCopy) {
                    Icon(
                        imageVector = Icons.Outlined.ContentCopy,
                        contentDescription = if (isBn) "কোড কপি" else "Copy code",
                        tint = MatrixTheme.colors.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Text(
                text = highlighted,
                fontFamily = FontFamily.Monospace,
                fontSize = 13.sp,
                lineHeight = 19.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(start = 12.dp, end = 12.dp, bottom = 12.dp)
            )
        }
    }
}

private sealed interface MdBlock {
    data class TextBlock(val text: String) : MdBlock
    data class Code(val language: String, val code: String) : MdBlock
}

private fun parseMarkdownBlocks(input: String): List<MdBlock> {
    val result = mutableListOf<MdBlock>()
    val lines = input.lines()
    val textBuf = StringBuilder()
    val codeBuf = StringBuilder()
    var inCode = false
    var codeLang = ""

    fun flushText() {
        val t = textBuf.toString().trim()
        if (t.isNotEmpty()) result.add(MdBlock.TextBlock(t))
        textBuf.clear()
    }

    for (line in lines) {
        val trimmed = line.trimStart()
        if (trimmed.startsWith("```")) {
            if (!inCode) {
                flushText()
                inCode = true
                codeLang = trimmed.removePrefix("```").trim()
                codeBuf.clear()
            } else {
                result.add(MdBlock.Code(codeLang, codeBuf.toString().trimEnd()))
                inCode = false
                codeLang = ""
                codeBuf.clear()
            }
        } else if (inCode) {
            codeBuf.appendLine(line)
        } else {
            textBuf.appendLine(line)
        }
    }
    if (inCode && codeBuf.isNotEmpty()) {
        result.add(MdBlock.Code(codeLang, codeBuf.toString().trimEnd()))
    } else {
        flushText()
    }
    return result.ifEmpty { listOf(MdBlock.TextBlock(input)) }
}

private fun renderInlineMarkdown(
    text: String,
    primaryColor: Color,
    accentColor: Color,
    codeBg: Color
): AnnotatedString = buildAnnotatedString {
    val lines = text.lines()
    lines.forEachIndexed { idx, rawLine ->
        val line = rawLine.trimEnd()
        when {
            line.startsWith("### ") -> {
                withStyle(SpanStyle(fontWeight = FontWeight.Medium, fontSize = 16.sp, color = accentColor)) {
                    appendInlineSpans(line.removePrefix("### "), primaryColor, accentColor, codeBg)
                }
            }
            line.startsWith("## ") -> {
                withStyle(SpanStyle(fontWeight = FontWeight.Medium, fontSize = 18.sp, color = accentColor)) {
                    appendInlineSpans(line.removePrefix("## "), primaryColor, accentColor, codeBg)
                }
            }
            line.startsWith("# ") -> {
                withStyle(SpanStyle(fontWeight = FontWeight.Medium, fontSize = 20.sp, color = accentColor)) {
                    appendInlineSpans(line.removePrefix("# "), primaryColor, accentColor, codeBg)
                }
            }
            line.trimStart().startsWith("- ") || line.trimStart().startsWith("* ") -> {
                val content = line.trimStart().drop(2)
                withStyle(SpanStyle(color = accentColor, fontWeight = FontWeight.Medium)) {
                    append("• ")
                }
                appendInlineSpans(content, primaryColor, accentColor, codeBg)
            }
            else -> appendInlineSpans(line, primaryColor, accentColor, codeBg)
        }
        if (idx < lines.lastIndex) append("\n")
    }
}

private fun AnnotatedString.Builder.appendInlineSpans(
    line: String,
    primaryColor: Color,
    accentColor: Color,
    codeBg: Color
) {
    var i = 0
    while (i < line.length) {
        when {
            line.startsWith("**", i) -> {
                val end = line.indexOf("**", i + 2)
                if (end != -1) {
                    withStyle(SpanStyle(fontWeight = FontWeight.Medium, color = primaryColor)) {
                        append(line.substring(i + 2, end))
                    }
                    i = end + 2
                } else {
                    append(line[i])
                    i++
                }
            }
            line[i] == '`' -> {
                val end = line.indexOf('`', i + 1)
                if (end != -1) {
                    withStyle(
                        SpanStyle(
                            fontFamily = FontFamily.Monospace,
                            background = codeBg,
                            color = accentColor,
                            fontSize = 14.sp
                        )
                    ) {
                        append(" ${line.substring(i + 1, end)} ")
                    }
                    i = end + 1
                } else {
                    append(line[i])
                    i++
                }
            }
            else -> {
                append(line[i])
                i++
            }
        }
    }
}

private val CODE_KEYWORDS = setOf(
    "fun", "val", "var", "class", "object", "interface", "sealed", "data", "return", "if", "else",
    "when", "for", "while", "import", "package", "suspend", "private", "public", "override",
    "def", "async", "await", "const", "let", "function", "export", "from", "try", "catch",
    "true", "false", "null", "None", "SELECT", "FROM", "WHERE", "INSERT", "UPDATE"
)

private fun highlightCode(code: String, isDark: Boolean): AnnotatedString {
    val baseColor = if (isDark) Color(0xFFE2E8F0) else Color(0xFF0F172A)
    val kwColor = if (isDark) Color(0xFFC084FC) else Color(0xFF7C3AED)
    val strColor = if (isDark) Color(0xFF22D3EE) else Color(0xFF0891B2)
    val commentColor = if (isDark) Color(0xFF64748B) else Color(0xFF94A3B8)

    return buildAnnotatedString {
        var i = 0
        while (i < code.length) {
            val ch = code[i]
            when {
                code.startsWith("//", i) || (ch == '#' && (i == 0 || code[i - 1] == '\n')) -> {
                    val end = code.indexOf('\n', i).let { if (it == -1) code.length else it }
                    withStyle(SpanStyle(color = commentColor)) { append(code.substring(i, end)) }
                    i = end
                }
                ch == '"' || ch == '\'' -> {
                    var j = i + 1
                    while (j < code.length && code[j] != ch && code[j] != '\n') {
                        if (code[j] == '\\' && j + 1 < code.length) j += 2 else j++
                    }
                    val end = if (j < code.length && code[j] == ch) j + 1 else j
                    withStyle(SpanStyle(color = strColor)) { append(code.substring(i, end)) }
                    i = end
                }
                ch.isLetter() || ch == '_' -> {
                    var j = i + 1
                    while (j < code.length && (code[j].isLetterOrDigit() || code[j] == '_')) j++
                    val word = code.substring(i, j)
                    if (word in CODE_KEYWORDS) {
                        withStyle(SpanStyle(color = kwColor, fontWeight = FontWeight.Medium)) { append(word) }
                    } else {
                        withStyle(SpanStyle(color = baseColor)) { append(word) }
                    }
                    i = j
                }
                else -> {
                    withStyle(SpanStyle(color = baseColor)) { append(ch) }
                    i++
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchableModelPickerSheet(
    models: List<ModelSpec>,
    selectedModelId: String,
    multiSelect: Boolean = false,
    selectedMultiIds: Set<String> = emptySet(),
    isBn: Boolean,
    isRefreshing: Boolean = false,
    onRefreshModels: (() -> Unit)? = null,
    onSelectModel: (ModelSpec) -> Unit,
    onToggleMultiModel: ((ModelSpec) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var providerFilter by remember { mutableStateOf<AiProviderType?>(null) }

    val availableProviders = remember(models) {
        models.map { it.providerType }.distinct()
    }
    val filtered = remember(models, searchQuery, providerFilter) {
        models.filter { spec ->
            val matchProvider = providerFilter == null || spec.providerType == providerFilter
            val matchQuery = searchQuery.isBlank() ||
                spec.displayName.contains(searchQuery, ignoreCase = true) ||
                spec.rawModelId.contains(searchQuery, ignoreCase = true) ||
                spec.providerType.displayName.contains(searchQuery, ignoreCase = true) ||
                (spec.customProviderLabel?.contains(searchQuery, ignoreCase = true) == true)
            matchProvider && matchQuery
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MatrixTheme.colors.glassSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (multiSelect) {
                        if (isBn) "মাল্টি-মডেল বাছাই (সর্বোচ্চ ৩টি)" else "Select up to 3 Models"
                    } else {
                        if (isBn) "মডেল ও প্রোভাইডার খুঁজুন" else "Search Models & Providers"
                    },
                    style = MaterialTheme.typography.titleLarge,
                    color = MatrixTheme.colors.textPrimary,
                    modifier = Modifier.weight(1f)
                )
                if (onRefreshModels != null) {
                    OutlinedButton(
                        onClick = onRefreshModels,
                        enabled = !isRefreshing,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("refresh_models_sheet_btn")
                    ) {
                        if (isRefreshing) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Outlined.Refresh, contentDescription = "Refresh Models", modifier = Modifier.size(18.dp))
                        }
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(if (isBn) "রিফ্রেশ" else "Refresh")
                    }
                }
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Outlined.Close, contentDescription = "Clear search")
                        }
                    }
                },
                placeholder = {
                    Text(if (isBn) "মডেল আইডি বা প্রোভাইডার লিখুন..." else "Search model ID or provider...")
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("model_picker_search")
            )

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = providerFilter == null,
                        onClick = { providerFilter = null },
                        label = { Text(if (isBn) "সব (${models.size})" else "All (${models.size})") },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
                items(availableProviders, key = { it.name }) { pType ->
                    FilterChip(
                        selected = providerFilter == pType,
                        onClick = { providerFilter = pType },
                        label = { Text(pType.displayName) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (filtered.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Outlined.Search,
                            title = if (isBn) "কোনো মডেল পাওয়া যায়নি" else "No matching models",
                            subtitle = if (isBn) "সার্চ পরিবর্তন করুন বা প্রোভাইডার থেকে মডেল রিফ্রেশ করুন।" else "Adjust your search or refresh custom provider models."
                        )
                    }
                } else {
                    items(filtered, key = { it.id }) { spec ->
                        val isSelected = if (multiSelect) spec.id in selectedMultiIds else spec.id == selectedModelId
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            borderColor = if (isSelected) MatrixTheme.colors.accent else MatrixTheme.colors.border,
                            onClick = {
                                if (multiSelect) {
                                    onToggleMultiModel?.invoke(spec)
                                } else {
                                    onSelectModel(spec)
                                    onDismiss()
                                }
                            }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = spec.displayName,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MatrixTheme.colors.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${spec.customProviderLabel ?: spec.providerType.displayName} • ${spec.rawModelId}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MatrixTheme.colors.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        PricingBadge(tier = spec.pricingTier, isBn = isBn)
                                        if (isSelected && !multiSelect) {
                                            MatrixBadge(text = if (isBn) "নির্বাচিত" else "Selected")
                                        }
                                    }
                                }
                                if (multiSelect) {
                                    Checkbox(
                                        checked = isSelected,
                                        onCheckedChange = { onToggleMultiModel?.invoke(spec) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
