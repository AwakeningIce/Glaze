package com.snuff.glaze.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.shape.ContinuousRoundedRectangle

internal sealed interface MarkdownBlock {
    data class Heading(val level: Int, val text: String) : MarkdownBlock
    data class CodeBlock(val code: String) : MarkdownBlock
    data object Divider : MarkdownBlock
    data class Quote(val lines: List<String>) : MarkdownBlock
    data class BulletItem(
        val indentLevel: Int,
        val text: String,
        val checked: Boolean? = null,
    ) : MarkdownBlock

    data class OrderedItem(
        val indentLevel: Int,
        val number: String,
        val text: String,
    ) : MarkdownBlock

    data class Paragraph(val text: String) : MarkdownBlock
}

@Immutable
internal data class MarkdownInlineColors(
    val strongText: Color,
    val codeText: Color,
    val codeBackground: Color,
    val linkText: Color,
)

private val HEADING_REGEX = Regex("""^(#{1,6})\s+(.+?)(?:\s+#+\s*)?$""")
private val DIVIDER_REGEX = Regex("""^(-{3,}|\*{3,}|_{3,})$""")
private val QUOTE_REGEX = Regex("""^>\s?(.*)$""")
private val BULLET_REGEX = Regex("""^(\s*)[-*+•]\s+(.*)$""")
private val ORDERED_REGEX = Regex("""^(\s*)(\d+)\.\s+(.*)$""")
private val TASK_PREFIX_REGEX = Regex("""^\[([ xX])]\s+(.*)$""")
private val ESCAPABLE_CHARS = setOf('*', '_', '`', '[', ']', '(', ')', '~', '#', '>', '-', '+', '\\')

/** 将 Markdown 文本拆解为块级结构，零第三方依赖。 */
internal fun parseMarkdownBlocks(raw: String): List<MarkdownBlock> {
    if (raw.isBlank()) return emptyList()
    val lines = raw.replace("\r\n", "\n").replace('\r', '\n').split('\n')
    val blocks = mutableListOf<MarkdownBlock>()
    val paragraphLines = mutableListOf<String>()

    fun flushParagraph() {
        if (paragraphLines.isNotEmpty()) {
            blocks += MarkdownBlock.Paragraph(paragraphLines.joinToString("\n"))
            paragraphLines.clear()
        }
    }

    var i = 0
    while (i < lines.size) {
        val line = lines[i]
        val trimmed = line.trim()

        if (trimmed.isEmpty()) {
            flushParagraph()
            i++
            continue
        }

        // 围栏代码块
        if (trimmed.startsWith("```")) {
            flushParagraph()
            val codeLines = mutableListOf<String>()
            i++
            while (i < lines.size && !lines[i].trim().startsWith("```")) {
                codeLines += lines[i]
                i++
            }
            if (i < lines.size) i++
            blocks += MarkdownBlock.CodeBlock(codeLines.joinToString("\n"))
            continue
        }

        // 标题
        HEADING_REGEX.matchEntire(trimmed)?.let { match ->
            flushParagraph()
            blocks += MarkdownBlock.Heading(
                level = match.groupValues[1].length,
                text = match.groupValues[2].trim(),
            )
            i++
            continue
        }

        // 分割线
        if (DIVIDER_REGEX.matches(trimmed)) {
            flushParagraph()
            blocks += MarkdownBlock.Divider
            i++
            continue
        }

        // 引用块（连续多行合并）
        if (QUOTE_REGEX.matches(line.trimStart())) {
            flushParagraph()
            val quoteLines = mutableListOf<String>()
            while (i < lines.size) {
                val qMatch = QUOTE_REGEX.matchEntire(lines[i].trimStart()) ?: break
                quoteLines += qMatch.groupValues[1]
                i++
            }
            blocks += MarkdownBlock.Quote(quoteLines)
            continue
        }

        // 无序/任务列表项
        BULLET_REGEX.matchEntire(line)?.let { match ->
            flushParagraph()
            val indentLevel = (match.groupValues[1].length / 2).coerceAtMost(2)
            val rawItemText = match.groupValues[2].trim()
            val taskMatch = TASK_PREFIX_REGEX.matchEntire(rawItemText)
            if (taskMatch != null) {
                val checked = taskMatch.groupValues[1].equals("x", ignoreCase = true)
                blocks += MarkdownBlock.BulletItem(
                    indentLevel = indentLevel,
                    text = taskMatch.groupValues[2].trim(),
                    checked = checked,
                )
            } else {
                blocks += MarkdownBlock.BulletItem(
                    indentLevel = indentLevel,
                    text = rawItemText,
                    checked = null,
                )
            }
            i++
            continue
        }

        // 有序列表项
        ORDERED_REGEX.matchEntire(line)?.let { match ->
            flushParagraph()
            val indentLevel = (match.groupValues[1].length / 2).coerceAtMost(2)
            blocks += MarkdownBlock.OrderedItem(
                indentLevel = indentLevel,
                number = match.groupValues[2],
                text = match.groupValues[3].trim(),
            )
            i++
            continue
        }

        // 普通段落行
        paragraphLines += trimmed
        i++
    }

    flushParagraph()
    return blocks
}

/** 递归解析常见行内 Markdown 语法（支持嵌套，如加粗内嵌行内代码）。 */
internal fun parseMarkdownInline(
    text: String,
    colors: MarkdownInlineColors,
): AnnotatedString = buildAnnotatedString {
    appendInline(this, text, 0, text.length, colors)
}

private fun Char.isWordChar(): Boolean = isLetterOrDigit()

private fun findClosingMarker(
    text: String,
    marker: String,
    from: Int,
    end: Int,
    requireWordBoundary: Boolean = false,
): Int {
    var idx = from
    while (idx + marker.length <= end) {
        if (text[idx] == '\\' && idx + 1 < end) {
            idx += 2
            continue
        }
        // 跳过行内代码段，避免在代码内部误匹配定界符
        if (text[idx] == '`') {
            var tickLen = 1
            while (idx + tickLen < end && text[idx + tickLen] == '`') tickLen++
            val closeTick = findExactBackticks(text, tickLen, idx + tickLen, end)
            idx = if (closeTick != -1) closeTick + tickLen else idx + tickLen
            continue
        }
        if (text.regionMatches(idx, marker, 0, marker.length)) {
            val prevChar = if (idx > 0) text[idx - 1] else null
            val nextIdx = idx + marker.length
            val nextChar = if (nextIdx < end) text[nextIdx] else null
            val boundaryOk = !requireWordBoundary || nextChar == null || !nextChar.isWordChar()
            // 闭合标记前不应为空白字符
            val notEmptyOrTrailingSpace = idx > from && (prevChar == null || !prevChar.isWhitespace())
            if (boundaryOk && notEmptyOrTrailingSpace) {
                return idx
            }
        }
        idx++
    }
    return -1
}

private fun findExactBackticks(text: String, count: Int, from: Int, end: Int): Int {
    var idx = from
    while (idx + count <= end) {
        if (text[idx] == '`') {
            var run = 1
            while (idx + run < end && text[idx + run] == '`') run++
            if (run == count) return idx
            idx += run
        } else {
            idx++
        }
    }
    return -1
}

private fun appendInline(
    builder: AnnotatedString.Builder,
    text: String,
    start: Int,
    end: Int,
    colors: MarkdownInlineColors,
) {
    var i = start
    while (i < end) {
        val c = text[i]

        // 1. 反斜杠转义
        if (c == '\\' && i + 1 < end && text[i + 1] in ESCAPABLE_CHARS) {
            builder.append(text[i + 1])
            i += 2
            continue
        }

        // 2. 行内代码（支持 ``...`` 与 `...`）
        if (c == '`') {
            var tickLen = 1
            while (i + tickLen < end && text[i + tickLen] == '`') tickLen++
            val closeIdx = findExactBackticks(text, tickLen, i + tickLen, end)
            if (closeIdx != -1) {
                val rawCode = text.substring(i + tickLen, closeIdx)
                val codeContent = if (rawCode.length >= 2 && rawCode.startsWith(' ') && rawCode.endsWith(' ')) {
                    rawCode.substring(1, rawCode.length - 1)
                } else {
                    rawCode
                }
                builder.withStyle(
                    SpanStyle(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        color = colors.codeText,
                        background = colors.codeBackground,
                    ),
                ) {
                    append('\u2009')
                    append(codeContent)
                    append('\u2009')
                }
                i = closeIdx + tickLen
                continue
            }
            // 未闭合反引号原样输出，避免无限循环
            repeat(tickLen) { builder.append('`') }
            i += tickLen
            continue
        }

        // 3. 粗斜体 ***...*** / ___...___
        if ((text.startsWith("***", i) && i + 3 <= end) || (text.startsWith("___", i) && i + 3 <= end)) {
            val marker = text.substring(i, i + 3)
            val isUnderscore = marker[0] == '_'
            val prevChar = if (i > start) text[i - 1] else null
            val openBoundaryOk = !isUnderscore || prevChar == null || !prevChar.isWordChar()
            if (openBoundaryOk) {
                val closeIdx = findClosingMarker(text, marker, i + 3, end, requireWordBoundary = isUnderscore)
                if (closeIdx != -1 && closeIdx > i + 3) {
                    builder.withStyle(
                        SpanStyle(
                            fontWeight = FontWeight.SemiBold,
                            fontStyle = FontStyle.Italic,
                            color = colors.strongText,
                        ),
                    ) {
                        appendInline(this, text, i + 3, closeIdx, colors)
                    }
                    i = closeIdx + 3
                    continue
                }
            }
        }

        // 4. 粗体 **...** / __...__
        if ((text.startsWith("**", i) && i + 2 <= end) || (text.startsWith("__", i) && i + 2 <= end)) {
            val marker = text.substring(i, i + 2)
            val isUnderscore = marker[0] == '_'
            val prevChar = if (i > start) text[i - 1] else null
            val openBoundaryOk = !isUnderscore || prevChar == null || !prevChar.isWordChar()
            if (openBoundaryOk) {
                val closeIdx = findClosingMarker(text, marker, i + 2, end, requireWordBoundary = isUnderscore)
                if (closeIdx != -1 && closeIdx > i + 2) {
                    builder.withStyle(
                        SpanStyle(
                            fontWeight = FontWeight.SemiBold,
                            color = colors.strongText,
                        ),
                    ) {
                        appendInline(this, text, i + 2, closeIdx, colors)
                    }
                    i = closeIdx + 2
                    continue
                }
            }
        }

        // 5. 删除线 ~~...~~
        if (text.startsWith("~~", i) && i + 2 <= end) {
            val closeIdx = findClosingMarker(text, "~~", i + 2, end)
            if (closeIdx != -1 && closeIdx > i + 2) {
                builder.withStyle(SpanStyle(textDecoration = TextDecoration.LineThrough)) {
                    appendInline(this, text, i + 2, closeIdx, colors)
                }
                i = closeIdx + 2
                continue
            }
        }

        // 6. 斜体 *...* / _..._
        if ((c == '*' && !(i + 1 < end && text[i + 1] == '*')) ||
            (c == '_' && !(i + 1 < end && text[i + 1] == '_'))
        ) {
            val isUnderscore = c == '_'
            val prevChar = if (i > start) text[i - 1] else null
            val nextChar = if (i + 1 < end) text[i + 1] else null
            val openOk = nextChar != null && !nextChar.isWhitespace() &&
                (!isUnderscore || prevChar == null || !prevChar.isWordChar())
            if (openOk) {
                val closeIdx = findClosingMarker(text, c.toString(), i + 1, end, requireWordBoundary = isUnderscore)
                if (closeIdx != -1 && closeIdx > i + 1) {
                    builder.withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                        appendInline(this, text, i + 1, closeIdx, colors)
                    }
                    i = closeIdx + 1
                    continue
                }
            }
        }

        // 7. 链接 [label](url)
        if (c == '[') {
            val closeBracket = findMatchingBracket(text, i, end)
            if (closeBracket != -1 && closeBracket + 1 < end && text[closeBracket + 1] == '(') {
                val closeParen = text.indexOf(')', closeBracket + 2)
                if (closeParen != -1 && closeParen < end) {
                    val url = text.substring(closeBracket + 2, closeParen).trim()
                    if (url.isNotEmpty() && !url.any { it.isWhitespace() }) {
                        val linkStyle = TextLinkStyles(
                            style = SpanStyle(
                                color = colors.linkText,
                                textDecoration = TextDecoration.Underline,
                            ),
                        )
                        builder.withLink(LinkAnnotation.Url(url = url, styles = linkStyle)) {
                            appendInline(this, text, i + 1, closeBracket, colors)
                        }
                        i = closeParen + 1
                        continue
                    }
                }
            }
        }

        builder.append(c)
        i++
    }
}

private fun findMatchingBracket(text: String, openIdx: Int, end: Int): Int {
    var depth = 0
    var i = openIdx
    while (i < end) {
        when (text[i]) {
            '\\' -> i++
            '[' -> depth++
            ']' -> {
                depth--
                if (depth == 0) return i
            }
        }
        i++
    }
    return -1
}

/** 轻量原生 Compose Markdown 渲染组件，专为更新日志与说明卡片排版设计。 */
@Composable
fun GlazeMarkdownText(
    markdown: String,
    modifier: Modifier = Modifier,
) {
    val scheme = NexioTheme.colorScheme
    val inlineColors = remember(
        scheme.onSurface,
        scheme.onTertiaryContainer,
        scheme.tertiaryContainer,
        scheme.primary,
    ) {
        MarkdownInlineColors(
            strongText = scheme.onSurface,
            codeText = scheme.onTertiaryContainer,
            codeBackground = scheme.tertiaryContainer.copy(alpha = 0.85f),
            linkText = scheme.primary,
        )
    }
    val blocks = remember(markdown) { parseMarkdownBlocks(markdown) }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        blocks.forEachIndexed { index, block ->
            when (block) {
                is MarkdownBlock.Heading -> {
                    if (index > 0) Spacer(Modifier.height(4.dp))
                    val annotated = remember(block.text, inlineColors) {
                        parseMarkdownInline(block.text, inlineColors)
                    }
                    val (fontSize, color) = when {
                        block.level <= 2 -> 15.sp to scheme.onSurface
                        block.level == 3 -> 14.sp to scheme.onSurface
                        else -> 13.sp to scheme.primary
                    }
                    NexioText(
                        text = annotated,
                        fontSize = fontSize,
                        fontWeight = FontWeight.SemiBold,
                        lineHeight = (fontSize.value + 5f).sp,
                        color = color,
                    )
                }

                is MarkdownBlock.BulletItem -> {
                    val annotated = remember(block.text, inlineColors) {
                        parseMarkdownInline(block.text, inlineColors)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = (block.indentLevel * 12).dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (block.checked != null) {
                            NexioText(
                                text = if (block.checked) "☑" else "☐",
                                style = NexioTheme.textStyles.footnote1,
                                color = if (block.checked) scheme.primary else scheme.onSurfaceVariantActions,
                                modifier = Modifier.padding(top = 1.dp),
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .padding(top = 7.dp)
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(scheme.primary),
                            )
                        }
                        NexioText(
                            text = annotated,
                            style = NexioTheme.textStyles.footnote1,
                            lineHeight = 19.sp,
                            color = scheme.onSurfaceVariantSummary,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                is MarkdownBlock.OrderedItem -> {
                    val annotated = remember(block.text, inlineColors) {
                        parseMarkdownInline(block.text, inlineColors)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = (block.indentLevel * 12).dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        NexioText(
                            text = "${block.number}.",
                            style = NexioTheme.textStyles.footnote1,
                            fontWeight = FontWeight.SemiBold,
                            lineHeight = 19.sp,
                            color = scheme.primary,
                        )
                        NexioText(
                            text = annotated,
                            style = NexioTheme.textStyles.footnote1,
                            lineHeight = 19.sp,
                            color = scheme.onSurfaceVariantSummary,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                is MarkdownBlock.Quote -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(ContinuousRoundedRectangle(10.dp))
                            .background(scheme.primary.copy(alpha = 0.08f))
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Min),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .fillMaxHeight()
                                    .clip(ContinuousRoundedRectangle(2.dp))
                                    .background(scheme.primary),
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                block.lines.forEach { qLine ->
                                    if (qLine.isBlank()) {
                                        Spacer(Modifier.height(2.dp))
                                    } else {
                                        val annotated = remember(qLine, inlineColors) {
                                            parseMarkdownInline(qLine, inlineColors)
                                        }
                                        NexioText(
                                            text = annotated,
                                            style = NexioTheme.textStyles.footnote1,
                                            lineHeight = 18.sp,
                                            color = scheme.onSurfaceVariantSummary,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                is MarkdownBlock.CodeBlock -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(ContinuousRoundedRectangle(10.dp))
                            .background(scheme.surfaceContainerHighest.copy(alpha = 0.65f))
                            .padding(10.dp),
                    ) {
                        NexioText(
                            text = block.code,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            color = scheme.onSurface,
                        )
                    }
                }

                MarkdownBlock.Divider -> {
                    Spacer(Modifier.height(4.dp))
                }

                is MarkdownBlock.Paragraph -> {
                    val annotated = remember(block.text, inlineColors) {
                        parseMarkdownInline(block.text, inlineColors)
                    }
                    NexioText(
                        text = annotated,
                        style = NexioTheme.textStyles.footnote1,
                        lineHeight = 19.sp,
                        color = scheme.onSurfaceVariantSummary,
                    )
                }
            }
        }
    }
}
