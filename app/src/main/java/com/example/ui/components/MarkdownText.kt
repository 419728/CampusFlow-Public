package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Announcement
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Report
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Lightweight, zero-dependency, R8-safe Markdown block AST for Jetpack Compose.
 * Designed for GitHub Release notes and README.md rendering without adding APK bloat.
 */
enum class MarkdownAlertType(
    val tag: String,
    val displayTitle: String
) {
    NOTE("NOTE", "備註"),
    TIP("TIP", "提示"),
    IMPORTANT("IMPORTANT", "重要"),
    WARNING("WARNING", "警告"),
    CAUTION("CAUTION", "注意");

    companion object {
        fun fromTag(rawTag: String): MarkdownAlertType? =
            entries.firstOrNull { it.tag.equals(rawTag.trim(), ignoreCase = true) }
    }
}

sealed class MarkdownBlock {
    data class Heading(val level: Int, val text: String) : MarkdownBlock()
    data class Paragraph(val text: String) : MarkdownBlock()
    data class Blockquote(val lines: List<String>) : MarkdownBlock()
    data class Alert(val type: MarkdownAlertType, val lines: List<String>) : MarkdownBlock()
    data class UnorderedListItem(val text: String, val indentLevel: Int = 0) : MarkdownBlock()
    data class OrderedListItem(val marker: String, val text: String, val indentLevel: Int = 0) : MarkdownBlock()
    data class CodeBlock(val language: String, val code: String) : MarkdownBlock()
    data class Table(val headers: List<String>, val rows: List<List<String>>) : MarkdownBlock()
    data object HorizontalRule : MarkdownBlock()
}

object MarkdownParser {
    private val headingRegex = Regex("""^(#{1,6})\s+(.*)$""")
    private val hrRegex = Regex("""^\s*([-*_])(?:\s*\1){2,}\s*$""")
    private val ulRegex = Regex("""^(\s*)[*+-]\s+(.*)$""")
    private val olRegex = Regex("""^(\s*)(\d+\.)\s+(.*)$""")
    private val tableSepRegex = Regex("""^\s*\|?(?:\s*:?-{2,}:?\s*\|)+\s*:?-{2,}:?\s*\|?\s*$""")
    private val githubAlertHeaderRegex = Regex("""^\[!(NOTE|TIP|IMPORTANT|WARNING|CAUTION)\]$""", RegexOption.IGNORE_CASE)

    fun isSafeUrl(rawUrl: String): Boolean {
        val trimmed = rawUrl.trim().lowercase()
        return trimmed.startsWith("https://") ||
            trimmed.startsWith("http://") ||
            trimmed.startsWith("mailto:")
    }

    fun parseBlocks(rawMarkdown: String): List<MarkdownBlock> {
        val normalized = rawMarkdown
            .replace("\r\n", "\n")
            .replace("\r", "\n")
        val lines = normalized.split("\n")
        val blocks = mutableListOf<MarkdownBlock>()
        var i = 0

        while (i < lines.size) {
            val line = lines[i]
            val trimmed = line.trim()

            if (trimmed.isEmpty()) {
                i++
                continue
            }

            // Fenced code block
            if (trimmed.startsWith("```")) {
                val lang = trimmed.removePrefix("```").trim()
                val codeLines = mutableListOf<String>()
                i++
                while (i < lines.size && !lines[i].trim().startsWith("```")) {
                    codeLines.add(lines[i])
                    i++
                }
                if (i < lines.size) i++ // consume closing fence
                blocks.add(MarkdownBlock.CodeBlock(language = lang, code = codeLines.joinToString("\n")))
                continue
            }

            // Horizontal rule
            if (hrRegex.matches(line)) {
                blocks.add(MarkdownBlock.HorizontalRule)
                i++
                continue
            }

            // Heading
            val headingMatch = headingRegex.matchEntire(trimmed)
            if (headingMatch != null) {
                val level = headingMatch.groupValues[1].length.coerceIn(1, 6)
                val text = headingMatch.groupValues[2].trim().trimEnd('#').trim()
                blocks.add(MarkdownBlock.Heading(level = level, text = text))
                i++
                continue
            }

            // Blockquote or GitHub Flavored Markdown Alert (> [!NOTE], [!TIP], [!IMPORTANT], [!WARNING], [!CAUTION])
            if (trimmed.startsWith(">")) {
                val quoteLines = mutableListOf<String>()
                while (i < lines.size && lines[i].trim().startsWith(">")) {
                    val content = lines[i].trim().removePrefix(">").removePrefix(" ")
                    quoteLines.add(content)
                    i++
                }
                val firstLine = quoteLines.firstOrNull()?.trim().orEmpty()
                val alertMatch = githubAlertHeaderRegex.matchEntire(firstLine)
                val alertType = alertMatch?.groupValues?.getOrNull(1)?.let { MarkdownAlertType.fromTag(it) }
                if (alertType != null) {
                    val bodyLines = quoteLines
                        .drop(1)
                        .dropWhile { it.isBlank() }
                        .dropLastWhile { it.isBlank() }
                    blocks.add(MarkdownBlock.Alert(type = alertType, lines = bodyLines))
                } else {
                    blocks.add(MarkdownBlock.Blockquote(lines = quoteLines))
                }
                continue
            }

            // Simple GFM table (header line with | followed by separator line)
            if (trimmed.contains("|") && i + 1 < lines.size && tableSepRegex.matches(lines[i + 1])) {
                val headers = splitTableRow(line)
                i += 2
                val rows = mutableListOf<List<String>>()
                while (i < lines.size) {
                    val rowLine = lines[i].trim()
                    if (rowLine.isEmpty() || !rowLine.contains("|")) break
                    rows.add(splitTableRow(rowLine))
                    i++
                }
                blocks.add(MarkdownBlock.Table(headers = headers, rows = rows))
                continue
            }

            // Unordered list item
            val ulMatch = ulRegex.matchEntire(line)
            if (ulMatch != null) {
                val indent = (ulMatch.groupValues[1].replace("\t", "  ").length / 2).coerceAtMost(4)
                val content = ulMatch.groupValues[2].trim()
                blocks.add(MarkdownBlock.UnorderedListItem(text = content, indentLevel = indent))
                i++
                continue
            }

            // Ordered list item
            val olMatch = olRegex.matchEntire(line)
            if (olMatch != null) {
                val indent = (olMatch.groupValues[1].replace("\t", "  ").length / 2).coerceAtMost(4)
                val marker = olMatch.groupValues[2]
                val content = olMatch.groupValues[3].trim()
                blocks.add(MarkdownBlock.OrderedListItem(marker = marker, text = content, indentLevel = indent))
                i++
                continue
            }

            // Paragraph (accumulate consecutive plain lines)
            val paraLines = mutableListOf<String>()
            while (i < lines.size) {
                val cur = lines[i]
                val curTrim = cur.trim()
                if (curTrim.isEmpty() ||
                    curTrim.startsWith("```") ||
                    hrRegex.matches(cur) ||
                    headingRegex.matches(curTrim) ||
                    curTrim.startsWith(">") ||
                    ulRegex.matches(cur) ||
                    olRegex.matches(cur) ||
                    (curTrim.contains("|") && i + 1 < lines.size && tableSepRegex.matches(lines[i + 1]))
                ) {
                    break
                }
                paraLines.add(curTrim)
                i++
            }
            if (paraLines.isNotEmpty()) {
                blocks.add(MarkdownBlock.Paragraph(text = paraLines.joinToString("\n")))
            } else {
                i++
            }
        }
        return blocks
    }

    private fun splitTableRow(line: String): List<String> {
        var s = line.trim()
        if (s.startsWith("|")) s = s.drop(1)
        if (s.endsWith("|")) s = s.dropLast(1)
        return s.split("|").map { it.trim() }
    }

    /**
     * Parses inline Markdown syntax (**bold**, __bold__, *italic*, _italic_, ~~strike~~,
     * `inline code`, [label](safeUrl), and strips harmless <br> tags into newlines).
     * Never injects raw HTML.
     */
    fun buildInlineAnnotatedString(
        raw: String,
        linkColor: Color,
        codeBgColor: Color,
        codeTextColor: Color
    ): AnnotatedString {
        val text = raw
            .replace("<br/>", "\n", ignoreCase = true)
            .replace("<br />", "\n", ignoreCase = true)
            .replace("<br>", "\n", ignoreCase = true)

        return buildAnnotatedString {
            var i = 0
            val len = text.length
            while (i < len) {
                // Escape backslash
                if (text[i] == '\\' && i + 1 < len && text[i + 1] in "\\`*_{}[]()#+-.!~|") {
                    append(text[i + 1])
                    i += 2
                    continue
                }

                // Inline code: `code`
                if (text[i] == '`') {
                    val end = text.indexOf('`', i + 1)
                    if (end > i + 1) {
                        val code = text.substring(i + 1, end)
                        pushStyle(
                            SpanStyle(
                                fontFamily = FontFamily.Monospace,
                                background = codeBgColor,
                                color = codeTextColor,
                                fontSize = 12.5.sp
                            )
                        )
                        append(" $code ")
                        pop()
                        i = end + 1
                        continue
                    }
                }

                // Markdown link: [label](url)
                if (text[i] == '[') {
                    val closeBracket = text.indexOf(']', i + 1)
                    if (closeBracket > i + 1 && closeBracket + 1 < len && text[closeBracket + 1] == '(') {
                        val closeParen = text.indexOf(')', closeBracket + 2)
                        if (closeParen > closeBracket + 2) {
                            val label = text.substring(i + 1, closeBracket)
                            val url = text.substring(closeBracket + 2, closeParen).trim()
                            if (isSafeUrl(url)) {
                                pushLink(
                                    LinkAnnotation.Url(
                                        url = url,
                                        styles = TextLinkStyles(
                                            style = SpanStyle(
                                                color = linkColor,
                                                textDecoration = TextDecoration.Underline,
                                                fontWeight = FontWeight.Medium
                                            )
                                        )
                                    )
                                )
                                append(label)
                                pop()
                            } else {
                                append(label)
                            }
                            i = closeParen + 1
                            continue
                        }
                    }
                }

                // Bold: **text** or __text__
                if ((text.startsWith("**", i) || text.startsWith("__", i)) && i + 2 < len) {
                    val delim = text.substring(i, i + 2)
                    val end = text.indexOf(delim, i + 2)
                    if (end > i + 2) {
                        val inner = text.substring(i + 2, end)
                        pushStyle(SpanStyle(fontWeight = FontWeight.Bold))
                        append(buildInlineAnnotatedString(inner, linkColor, codeBgColor, codeTextColor))
                        pop()
                        i = end + 2
                        continue
                    }
                }

                // Strikethrough: ~~text~~
                if (text.startsWith("~~", i) && i + 2 < len) {
                    val end = text.indexOf("~~", i + 2)
                    if (end > i + 2) {
                        val inner = text.substring(i + 2, end)
                        pushStyle(SpanStyle(textDecoration = TextDecoration.LineThrough))
                        append(buildInlineAnnotatedString(inner, linkColor, codeBgColor, codeTextColor))
                        pop()
                        i = end + 2
                        continue
                    }
                }

                // Italic: *text* (avoid matching stray spaces like "* ")
                if (text[i] == '*' && i + 1 < len && !text[i + 1].isWhitespace()) {
                    val end = text.indexOf('*', i + 1)
                    if (end > i + 1 && !text[end - 1].isWhitespace()) {
                        val inner = text.substring(i + 1, end)
                        pushStyle(SpanStyle(fontStyle = FontStyle.Italic))
                        append(buildInlineAnnotatedString(inner, linkColor, codeBgColor, codeTextColor))
                        pop()
                        i = end + 1
                        continue
                    }
                }

                append(text[i])
                i++
            }
        }
    }
}

/**
 * Renders Markdown text using native Material 3 Jetpack Compose components.
 */
@Composable
fun MarkdownText(
    markdown: String,
    modifier: Modifier = Modifier,
    baseTextStyle: TextStyle = MaterialTheme.typography.bodyMedium,
    textColor: Color = MaterialTheme.colorScheme.onSurface,
    blockSpacing: Dp = 8.dp,
    selectable: Boolean = true
) {
    val blocks = remember(markdown) { MarkdownParser.parseBlocks(markdown) }
    val linkColor = MaterialTheme.colorScheme.primary
    val codeBgColor = MaterialTheme.colorScheme.surfaceVariant
    val codeTextColor = MaterialTheme.colorScheme.onSurfaceVariant

    val content: @Composable () -> Unit = {
        Column(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(blockSpacing)
        ) {
            blocks.forEach { block ->
                when (block) {
                    is MarkdownBlock.Heading -> {
                        val headingStyle = when (block.level) {
                            1 -> MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                            2 -> MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                            3 -> MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            4 -> MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            else -> baseTextStyle.copy(fontWeight = FontWeight.Bold)
                        }
                        val topPad = if (block.level <= 2) 6.dp else 2.dp
                        Column(modifier = Modifier.padding(top = topPad)) {
                            Text(
                                text = remember(block.text, linkColor, codeBgColor, codeTextColor) {
                                    MarkdownParser.buildInlineAnnotatedString(block.text, linkColor, codeBgColor, codeTextColor)
                                },
                                style = headingStyle,
                                color = if (block.level <= 2) MaterialTheme.colorScheme.primary else textColor
                            )
                            if (block.level <= 2) {
                                Spacer(modifier = Modifier.height(4.dp))
                                HorizontalDivider(
                                    thickness = if (block.level == 1) 1.5.dp else 1.dp,
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                                )
                            }
                        }
                    }

                    is MarkdownBlock.Paragraph -> {
                        Text(
                            text = remember(block.text, linkColor, codeBgColor, codeTextColor) {
                                MarkdownParser.buildInlineAnnotatedString(block.text, linkColor, codeBgColor, codeTextColor)
                            },
                            style = baseTextStyle.copy(lineHeight = (baseTextStyle.fontSize.value * 1.5f).sp),
                            color = textColor
                        )
                    }

                    is MarkdownBlock.Blockquote -> {
                        val joined = block.lines.joinToString("\n")
                        Surface(
                            shape = RoundedCornerShape(topEnd = 10.dp, bottomEnd = 10.dp, topStart = 4.dp, bottomStart = 4.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(modifier = Modifier.height(IntrinsicSize.Min)) {
                                Box(
                                    modifier = Modifier
                                        .width(3.5.dp)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(MaterialTheme.colorScheme.primary)
                                )
                                Text(
                                    text = remember(joined, linkColor, codeBgColor, codeTextColor) {
                                        MarkdownParser.buildInlineAnnotatedString(joined, linkColor, codeBgColor, codeTextColor)
                                    },
                                    style = baseTextStyle.copy(lineHeight = (baseTextStyle.fontSize.value * 1.48f).sp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }

                    is MarkdownBlock.Alert -> {
                        val isDarkSurface = MaterialTheme.colorScheme.surface.luminance() < 0.5f
                        val (accentColor, alertIcon) = alertStyleFor(block.type, isDarkSurface)
                        val bodyJoined = block.lines.joinToString("\n")
                        Surface(
                            shape = RoundedCornerShape(topEnd = 12.dp, bottomEnd = 12.dp, topStart = 4.dp, bottomStart = 4.dp),
                            color = accentColor.copy(alpha = if (isDarkSurface) 0.14f else 0.08f),
                            border = BorderStroke(0.8.dp, accentColor.copy(alpha = 0.28f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(modifier = Modifier.height(IntrinsicSize.Min)) {
                                Box(
                                    modifier = Modifier
                                        .width(4.dp)
                                        .fillMaxHeight()
                                        .background(accentColor)
                                )
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = alertIcon,
                                            contentDescription = block.type.displayTitle,
                                            tint = accentColor,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = block.type.displayTitle,
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                            color = accentColor
                                        )
                                    }
                                    if (bodyJoined.isNotBlank()) {
                                        Text(
                                            text = remember(bodyJoined, linkColor, codeBgColor, codeTextColor) {
                                                MarkdownParser.buildInlineAnnotatedString(
                                                    bodyJoined,
                                                    linkColor,
                                                    codeBgColor,
                                                    codeTextColor
                                                )
                                            },
                                            style = baseTextStyle.copy(lineHeight = (baseTextStyle.fontSize.value * 1.48f).sp),
                                            color = textColor
                                        )
                                    }
                                }
                            }
                        }
                    }

                    is MarkdownBlock.UnorderedListItem -> {
                        val startIndent = (block.indentLevel * 14).dp
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = startIndent),
                            verticalAlignment = Alignment.Top
                        ) {
                            Text(
                                text = if (block.indentLevel % 2 == 0) "•" else "◦",
                                style = baseTextStyle.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.width(16.dp)
                            )
                            Text(
                                text = remember(block.text, linkColor, codeBgColor, codeTextColor) {
                                    MarkdownParser.buildInlineAnnotatedString(block.text, linkColor, codeBgColor, codeTextColor)
                                },
                                style = baseTextStyle.copy(lineHeight = (baseTextStyle.fontSize.value * 1.48f).sp),
                                color = textColor,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    is MarkdownBlock.OrderedListItem -> {
                        val startIndent = (block.indentLevel * 14).dp
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = startIndent),
                            verticalAlignment = Alignment.Top
                        ) {
                            Text(
                                text = block.marker,
                                style = baseTextStyle.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.widthIn(min = 22.dp).padding(end = 4.dp)
                            )
                            Text(
                                text = remember(block.text, linkColor, codeBgColor, codeTextColor) {
                                    MarkdownParser.buildInlineAnnotatedString(block.text, linkColor, codeBgColor, codeTextColor)
                                },
                                style = baseTextStyle.copy(lineHeight = (baseTextStyle.fontSize.value * 1.48f).sp),
                                color = textColor,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    is MarkdownBlock.CodeBlock -> {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f),
                            border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                if (block.language.isNotBlank()) {
                                    Text(
                                        text = block.language,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = FontFamily.Monospace,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(bottom = 4.dp)
                                    )
                                }
                                Text(
                                    text = block.code,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFamily = FontFamily.Monospace,
                                        lineHeight = 18.sp
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.horizontalScroll(rememberScrollState())
                                )
                            }
                        }
                    }

                    is MarkdownBlock.Table -> {
                        val colCount = maxOf(
                            block.headers.size,
                            block.rows.maxOfOrNull { it.size } ?: 0
                        ).coerceAtLeast(1)
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                        ) {
                            Column {
                                // Header row
                                Row(
                                    modifier = Modifier.background(
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                    )
                                ) {
                                    for (c in 0 until colCount) {
                                        val cell = block.headers.getOrNull(c).orEmpty()
                                        Text(
                                            text = remember(cell, linkColor, codeBgColor, codeTextColor) {
                                                MarkdownParser.buildInlineAnnotatedString(cell, linkColor, codeBgColor, codeTextColor)
                                            },
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier
                                                .widthIn(min = 96.dp, max = 200.dp)
                                                .padding(horizontal = 10.dp, vertical = 8.dp)
                                        )
                                    }
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                block.rows.forEachIndexed { rIdx, row ->
                                    if (rIdx > 0) {
                                        HorizontalDivider(
                                            thickness = 0.6.dp,
                                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                                        )
                                    }
                                    Row {
                                        for (c in 0 until colCount) {
                                            val cell = row.getOrNull(c).orEmpty()
                                            Text(
                                                text = remember(cell, linkColor, codeBgColor, codeTextColor) {
                                                    MarkdownParser.buildInlineAnnotatedString(cell, linkColor, codeBgColor, codeTextColor)
                                                },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = textColor,
                                                modifier = Modifier
                                                    .widthIn(min = 96.dp, max = 200.dp)
                                                    .padding(horizontal = 10.dp, vertical = 7.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    MarkdownBlock.HorizontalRule -> {
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 4.dp),
                            color = MaterialTheme.colorScheme.outlineVariant
                        )
                    }
                }
            }
        }
    }

    if (selectable) {
        SelectionContainer { content() }
    } else {
        content()
    }
}

private fun alertStyleFor(type: MarkdownAlertType, isDark: Boolean): Pair<Color, ImageVector> = when (type) {
    MarkdownAlertType.NOTE -> (if (isDark) Color(0xFF58A6FF) else Color(0xFF0969DA)) to Icons.Outlined.Info
    MarkdownAlertType.TIP -> (if (isDark) Color(0xFF3FB950) else Color(0xFF1A7F37)) to Icons.Outlined.Lightbulb
    MarkdownAlertType.IMPORTANT -> (if (isDark) Color(0xFFA371F7) else Color(0xFF8250DF)) to Icons.Outlined.Announcement
    MarkdownAlertType.WARNING -> (if (isDark) Color(0xFFD29922) else Color(0xFF9A6700)) to Icons.Outlined.WarningAmber
    MarkdownAlertType.CAUTION -> (if (isDark) Color(0xFFF85149) else Color(0xFFCF222E)) to Icons.Outlined.Report
}
