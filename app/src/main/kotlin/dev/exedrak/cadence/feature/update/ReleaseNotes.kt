package dev.exedrak.cadence.feature.update

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle

/**
 * Turns the changelog's Markdown into plain styled text: headings in bold, list items with a bullet, and links
 * reduced to their text. Anything else is shown as written.
 */
internal fun releaseNotesText(markdown: String): AnnotatedString =
    buildAnnotatedString {
        val lines =
            markdown
                .lines()
                .map { it.trimEnd() }
                .dropWhile { it.isBlank() }
                .dropLastWhile { it.isBlank() }
        var previousBlank = false
        var previousHeading = false
        lines.forEachIndexed { index, raw ->
            val line = raw.replace(markdownLink, "$1").replace("**", "").replace("`", "")
            if (line.isBlank()) {
                previousBlank = true
                return@forEachIndexed
            }
            // A heading sits right above its list; other paragraphs keep their blank line.
            if (index > 0) append(if (previousBlank && !previousHeading) "\n\n" else "\n")
            previousBlank = false
            val heading = headingPrefix.find(line)
            previousHeading = heading != null
            val item = itemPrefix.find(line)
            when {
                heading != null -> {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                        append(
                            line.substring(heading.range.last + 1),
                        )
                    }
                }

                item != null -> {
                    append(" ".repeat(item.groupValues[1].length) + "• " + line.substring(item.range.last + 1))
                }

                else -> {
                    append(line.trim())
                }
            }
        }
    }

private val headingPrefix = Regex("""^#{1,6}\s+""")
private val itemPrefix = Regex("""^(\s*)[-*]\s+""")
private val markdownLink = Regex("""\[([^\]]+)]\([^)]+\)""")
