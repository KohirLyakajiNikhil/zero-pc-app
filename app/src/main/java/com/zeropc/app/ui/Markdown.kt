package com.zeropc.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

private sealed interface MdSegment {
    data class Text(val text: String) : MdSegment
    data class Code(val lang: String, val code: String) : MdSegment
}

private sealed interface MdBlock {
    data class Heading(val level: Int, val text: String) : MdBlock
    data class Bullet(val marker: String, val text: String) : MdBlock
    data class Para(val text: String) : MdBlock
    data class Table(
        val header: List<String>,
        val rows: List<List<String>>,
        val alignments: List<Int>,
    ) : MdBlock
}

private fun parseFenced(input: String): List<MdSegment> {
    val out = ArrayList<MdSegment>()
    var idx = 0
    while (idx < input.length) {
        val start = input.indexOf("```", idx)
        if (start == -1) {
            if (idx < input.length) out.add(MdSegment.Text(input.substring(idx)))
            break
        }
        if (start > idx) out.add(MdSegment.Text(input.substring(idx, start)))
        val lineEnd = input.indexOf('\n', start)
        val end = input.indexOf("```", start + 3)
        if (lineEnd == -1) {
            if (end == -1) {
                out.add(MdSegment.Code("", input.substring(start + 3)))
                break
            }
            out.add(MdSegment.Code("", input.substring(start + 3, end)))
            idx = end + 3
            continue
        }
        if (end != -1 && end < lineEnd) {
            out.add(MdSegment.Code("", input.substring(start + 3, end)))
            idx = end + 3
            continue
        }
        val header = input.substring(start + 3, lineEnd).trim()
        if (end == -1) {
            out.add(MdSegment.Code(header, input.substring(lineEnd + 1)))
            break
        }
        out.add(MdSegment.Code(header, input.substring(lineEnd + 1, end)))
        idx = end + 3
    }
    return out
}

private val NUMBERED_LINE = Regex("^(\\d+)[.)]\\s+(.*)$")
private val TABLE_SEPARATOR_LINE = Regex("^\\s*\\|?\\s*:?-{2,}:?\\s*(\\|\\s*:?-{2,}:?\\s*)+\\|?\\s*$")
private val TABLE_SEPARATOR_SINGLE = Regex("^\\s*\\|\\s*:?-{2,}:?\\s*\\|\\s*$")

private fun splitTableRow(line: String): List<String> {
    var s = line.trim()
    if (s.startsWith("|")) s = s.substring(1)
    if (s.endsWith("|") && !s.endsWith("\\|")) s = s.dropLast(1)
    val cells = ArrayList<String>()
    val cur = StringBuilder()
    var i = 0
    while (i < s.length) {
        val c = s[i]
        if (c == '\\' && i + 1 < s.length && s[i + 1] == '|') {
            cur.append('|')
            i += 2
            continue
        }
        if (c == '|') {
            cells.add(cur.toString().trim())
            cur.setLength(0)
        } else {
            cur.append(c)
        }
        i++
    }
    cells.add(cur.toString().trim())
    return cells
}

private fun isTableSeparator(line: String): Boolean {
    val t = line.trim()
    if (t.isEmpty() || t.length > 240) return false
    return TABLE_SEPARATOR_LINE.matches(t) || TABLE_SEPARATOR_SINGLE.matches(t)
}

private fun isTableDataLine(line: String): Boolean {
    val t = line.trim()
    if (t.isEmpty() || t.startsWith("```")) return false
    if (!t.contains('|')) return false
    if (t.startsWith(">")) return false
    return true
}

private fun parseTableAlignments(separator: String): List<Int> =
    splitTableRow(separator).map { cell ->
        val c = cell.trim()
        when {
            c.startsWith(":") && c.endsWith(":") -> 1
            c.endsWith(":") -> 2
            else -> 0
        }
    }

private fun parseBlocks(src: String): List<MdBlock> {
    val out = ArrayList<MdBlock>()
    val para = StringBuilder()
    fun flush() {
        if (para.isNotBlank()) {
            out.add(MdBlock.Para(para.toString().trim()))
            para.setLength(0)
        }
    }
    val lines = src.lines()
    var index = 0
    while (index < lines.size) {
        val trimmed = lines[index].trim()
        // GitHub-flavoured table: header row containing pipes followed by a --- | --- separator.
        if (trimmed.contains('|') && index + 1 < lines.size && isTableSeparator(lines[index + 1])) {
            val header = splitTableRow(trimmed)
            val alignments = parseTableAlignments(lines[index + 1])
            if (header.isNotEmpty()) {
                flush()
                val rows = ArrayList<List<String>>()
                var next = index + 2
                while (next < lines.size && isTableDataLine(lines[next]) && !isTableSeparator(lines[next])) {
                    val cells = splitTableRow(lines[next].trim())
                    val normalized = ArrayList<String>(header.size)
                    for (c in 0 until header.size) normalized.add(cells.getOrElse(c) { "" })
                    rows.add(normalized)
                    next++
                }
                out.add(MdBlock.Table(header, rows, alignments))
                index = next
                continue
            }
        }
        when {
            trimmed.isEmpty() -> flush()
            trimmed.startsWith("### ") -> {
                flush()
                out.add(MdBlock.Heading(3, trimmed.removePrefix("### ").trim()))
            }
            trimmed.startsWith("## ") -> {
                flush()
                out.add(MdBlock.Heading(2, trimmed.removePrefix("## ").trim()))
            }
            trimmed.startsWith("# ") -> {
                flush()
                out.add(MdBlock.Heading(1, trimmed.removePrefix("# ").trim()))
            }
            trimmed.startsWith("- ") || trimmed.startsWith("* ") || trimmed.startsWith("• ") -> {
                flush()
                val body = trimmed.substring(2).trim()
                if (body.isNotEmpty()) out.add(MdBlock.Bullet("•", body))
            }
            NUMBERED_LINE.matches(trimmed) -> {
                flush()
                val m = NUMBERED_LINE.find(trimmed)
                if (m != null) {
                    out.add(MdBlock.Bullet(m.groupValues[1] + ".", m.groupValues[2]))
                }
            }
            trimmed.startsWith("> ") -> {
                flush()
                out.add(MdBlock.Para("▎ " + trimmed.removePrefix("> ").trim()))
            }
            else -> {
                if (para.isNotEmpty()) para.append(' ')
                para.append(trimmed)
            }
        }
        index++
    }
    flush()
    return out
}

@Composable
private fun inlineMarkdown(text: String, baseColor: Color): AnnotatedString {
    val codeBg = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
    val codeFg = MaterialTheme.colorScheme.primary
    val linkColor = MaterialTheme.colorScheme.secondary
    return remember(text, baseColor, codeBg, codeFg, linkColor) {
        buildAnnotatedString {
            var i = 0
            while (i < text.length) {
                when {
                    text.startsWith("**", i) -> {
                        val end = text.indexOf("**", i + 2)
                        if (end > i + 2) {
                            withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = baseColor)) {
                                append(text.substring(i + 2, end))
                            }
                            i = end + 2
                        } else {
                            append("**")
                            i += 2
                        }
                    }
                    text[i] == '`' -> {
                        val end = text.indexOf('`', i + 1)
                        if (end > i + 1) {
                            withStyle(
                                SpanStyle(
                                    fontFamily = FontFamily.Monospace,
                                    background = codeBg,
                                    color = codeFg,
                                    fontSize = 13.5.sp,
                                )
                            ) {
                                append(text.substring(i + 1, end))
                            }
                            i = end + 1
                        } else {
                            append('`')
                            i++
                        }
                    }
                    text[i] == '[' -> {
                        val close = text.indexOf("](", i + 1)
                        val end = if (close > i) text.indexOf(')', close + 2) else -1
                        if (close > i && end > close) {
                            val label = text.substring(i + 1, close)
                            withStyle(SpanStyle(color = linkColor, fontWeight = FontWeight.SemiBold)) {
                                append(label)
                            }
                            i = end + 1
                        } else {
                            append('[')
                            i++
                        }
                    }
                    else -> {
                        append(text[i])
                        i++
                    }
                }
            }
        }
    }
}

@Composable
fun MarkdownText(
    text: String,
    modifier: Modifier = Modifier,
    textColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    val segments = remember(text) { parseFenced(text) }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        segments.forEach { seg ->
            when (seg) {
                is MdSegment.Code -> CodeBlock(seg)
                is MdSegment.Text -> if (seg.text.isNotBlank()) PlainMarkdown(seg.text, textColor)
            }
        }
    }
}

@Composable
private fun CodeBlock(seg: MdSegment.Code) {
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            delay(1500)
            copied = false
        }
    }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color(0xFF070C18),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 4.dp, top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = (if (seg.lang.isBlank()) "code" else seg.lang).uppercase(),
                    color = Color(0xFF7DD3FC),
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                )
                IconButton(
                    onClick = {
                        clipboard.setText(AnnotatedString(seg.code))
                        copied = true
                    },
                    modifier = Modifier.size(34.dp),
                ) {
                    Icon(
                        imageVector = if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                        contentDescription = "Copy code",
                        tint = if (copied) SuccessColor else Color(0xFF94A3B8),
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
            Box(
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(start = 12.dp, end = 12.dp, bottom = 12.dp, top = 2.dp)
            ) {
                Text(
                    text = seg.code,
                    color = Color(0xFFE2E8F0),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.5.sp,
                    lineHeight = 18.sp,
                )
            }
        }
    }
}

@Composable
private fun TableBlock(table: MdBlock.Table, textColor: Color) {
    val cols = table.header.size
    val widths = remember(table) {
        val maxChars = IntArray(cols) { 5 }
        fun measure(cells: List<String>) {
            cells.forEachIndexed { idx, raw ->
                if (idx < cols) {
                    val clean = raw.replace("**", "").replace("__", "").replace("`", "")
                    val longest = clean.split('\n').maxOfOrNull { it.trim().length } ?: 0
                    if (longest > maxChars[idx]) maxChars[idx] = longest
                }
            }
        }
        measure(table.header)
        table.rows.forEach { measure(it) }
        maxChars.map { n -> (n.coerceIn(5, 26) * 7.1f + 22f).dp }
    }
    val totalWidth = widths.fold(0.dp) { acc, w -> acc + w }
    val borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f)
    val headerBg = MaterialTheme.colorScheme.primary.copy(alpha = 0.13f)
    val stripeBg = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.035f)
    val accent = MaterialTheme.colorScheme.primary
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f),
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
        ) {
            Row(Modifier.background(headerBg)) {
                table.header.forEachIndexed { idx, cell ->
                    TableCell(
                        text = cell,
                        width = widths.getOrElse(idx) { 90.dp },
                        header = true,
                        alignment = table.alignments.getOrElse(idx) { 0 },
                        textColor = textColor,
                        accent = accent,
                    )
                }
            }
            table.rows.forEachIndexed { rowIdx, row ->
                Box(
                    Modifier
                        .width(totalWidth)
                        .height(1.dp)
                        .background(borderColor.copy(alpha = 0.55f))
                )
                Row(Modifier.background(if (rowIdx % 2 == 1) stripeBg else Color.Transparent)) {
                    for (c in 0 until cols) {
                        TableCell(
                            text = row.getOrElse(c) { "" },
                            width = widths.getOrElse(c) { 90.dp },
                            header = false,
                            alignment = table.alignments.getOrElse(c) { 0 },
                            textColor = textColor,
                            accent = accent,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TableCell(
    text: String,
    width: Dp,
    header: Boolean,
    alignment: Int,
    textColor: Color,
    accent: Color,
) {
    val textAlign = when (alignment) {
        1 -> TextAlign.Center
        2 -> TextAlign.End
        else -> TextAlign.Start
    }
    val boxAlign = when (alignment) {
        1 -> Alignment.Center
        2 -> Alignment.CenterEnd
        else -> Alignment.CenterStart
    }
    val rendered: AnnotatedString = if (text.isBlank()) AnnotatedString(" ") else inlineMarkdown(text, textColor)
    Box(
        modifier = Modifier
            .width(width)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        contentAlignment = boxAlign,
    ) {
        Text(
            text = rendered,
            color = if (header) accent else textColor,
            fontSize = 12.5.sp,
            lineHeight = 17.5.sp,
            fontWeight = if (header) FontWeight.Bold else FontWeight.Normal,
            textAlign = textAlign,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun PlainMarkdown(text: String, textColor: Color) {
    val blocks = remember(text) { parseBlocks(text) }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        blocks.forEach { block ->
            when (block) {
                is MdBlock.Table -> TableBlock(table = block, textColor = textColor)
                is MdBlock.Heading -> Text(
                    text = inlineMarkdown(block.text, textColor),
                    color = textColor,
                    fontWeight = FontWeight.Bold,
                    fontSize = when (block.level) {
                        1 -> 19.sp
                        2 -> 17.sp
                        else -> 15.5.sp
                    },
                    lineHeight = when (block.level) {
                        1 -> 25.sp
                        2 -> 23.sp
                        else -> 22.sp
                    },
                    modifier = Modifier.padding(top = 2.dp),
                )
                is MdBlock.Bullet -> Row(verticalAlignment = Alignment.Top) {
                    Text(
                        text = block.marker,
                        color = MaterialTheme.colorScheme.primary,
                        fontSize = 14.5.sp,
                        lineHeight = 22.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.widthIn(min = 18.dp),
                    )
                    Text(
                        text = inlineMarkdown(block.text, textColor),
                        color = textColor,
                        fontSize = 15.sp,
                        lineHeight = 22.sp,
                        modifier = Modifier.weight(1f),
                    )
                }
                is MdBlock.Para -> Text(
                    text = inlineMarkdown(block.text, textColor),
                    color = textColor,
                    fontSize = 15.sp,
                    lineHeight = 22.5.sp,
                )
            }
        }
    }
}
