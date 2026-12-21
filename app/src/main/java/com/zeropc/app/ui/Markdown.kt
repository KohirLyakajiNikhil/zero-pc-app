package com.zeropc.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.text.withStyle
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

private fun parseBlocks(src: String): List<MdBlock> {
    val out = ArrayList<MdBlock>()
    val para = StringBuilder()
    fun flush() {
        if (para.isNotBlank()) {
            out.add(MdBlock.Para(para.toString().trim()))
            para.setLength(0)
        }
    }
    for (raw in src.lines()) {
        val trimmed = raw.trim()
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
private fun PlainMarkdown(text: String, textColor: Color) {
    val blocks = remember(text) { parseBlocks(text) }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        blocks.forEach { block ->
            when (block) {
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
