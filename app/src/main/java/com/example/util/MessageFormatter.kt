package com.example.util

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import com.example.ui.theme.JetBrainsMonoFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val TOKEN_REGEX = Regex(
    "(```[\\s\\S]+?```|`[^`\\n]+`|\\*\\*[^*\\n]+\\*\\*|__[^_\\n]+__|~~[^~\\n]+~~|(?<!\\*)\\*[^*\\n]+\\*(?!\\*)|https?://\\S+|@[A-Za-z0-9_]+|#[A-Za-z0-9_]+)"
)

fun formatMessageRichText(
    raw: String,
    accentColor: Color,
    codeBgColor: Color,
    linkColor: Color,
): AnnotatedString = buildAnnotatedString {
    var cursor = 0
    for (match in TOKEN_REGEX.findAll(raw)) {
        if (match.range.first > cursor) {
            append(raw.substring(cursor, match.range.first))
        }
        val token = match.value
        val start = length
        when {
            token.startsWith("```") && token.endsWith("```") && token.length >= 6 -> {
                append(token.removePrefix("```").removeSuffix("```").trim('\n'))
                addStyle(
                    SpanStyle(fontFamily = JetBrainsMonoFamily, background = codeBgColor),
                    start,
                    length,
                )
            }
            token.startsWith("`") && token.endsWith("`") && token.length >= 2 -> {
                append(token.removePrefix("`").removeSuffix("`"))
                addStyle(
                    SpanStyle(fontFamily = JetBrainsMonoFamily, background = codeBgColor),
                    start,
                    length,
                )
            }
            token.startsWith("**") && token.endsWith("**") && token.length >= 4 -> {
                append(token.removePrefix("**").removeSuffix("**"))
                addStyle(SpanStyle(fontWeight = FontWeight.Bold), start, length)
            }
            token.startsWith("__") && token.endsWith("__") && token.length >= 4 -> {
                append(token.removePrefix("__").removeSuffix("__"))
                addStyle(SpanStyle(textDecoration = TextDecoration.Underline), start, length)
            }
            token.startsWith("~~") && token.endsWith("~~") && token.length >= 4 -> {
                append(token.removePrefix("~~").removeSuffix("~~"))
                addStyle(SpanStyle(textDecoration = TextDecoration.LineThrough), start, length)
            }
            token.startsWith("*") && token.endsWith("*") && token.length >= 2 -> {
                append(token.removePrefix("*").removeSuffix("*"))
                addStyle(SpanStyle(fontStyle = FontStyle.Italic), start, length)
            }
            token.startsWith("http://") || token.startsWith("https://") -> {
                append(token)
                addStyle(SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline), start, length)
                addStringAnnotation("URL", token, start, length)
            }
            token.startsWith("@") || token.startsWith("#") -> {
                append(token)
                addStyle(SpanStyle(color = accentColor, fontWeight = FontWeight.Medium), start, length)
            }
            else -> append(token)
        }
        cursor = match.range.last + 1
    }
    if (cursor < raw.length) {
        append(raw.substring(cursor))
    }
}

fun formatShortTime(millis: Long): String {
    val now = System.currentTimeMillis()
    val diff = now - millis
    return when {
        diff < 60_000L -> "now"
        diff < 24 * 60 * 60 * 1000L -> SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(millis))
        diff < 7 * 24 * 60 * 60 * 1000L -> SimpleDateFormat("EEE", Locale.getDefault()).format(Date(millis))
        else -> SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(millis))
    }
}

fun formatClock(millis: Long): String =
    SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(millis))

fun formatDayHeader(millis: Long): String {
    val fmt = SimpleDateFormat("yyyyMMdd", Locale.getDefault())
    val today = fmt.format(Date())
    val target = fmt.format(Date(millis))
    return if (today == target) "Today" else SimpleDateFormat("EEEE, MMM d", Locale.getDefault()).format(Date(millis))
}

fun formatDuration(seconds: Long): String {
    val mins = seconds / 60
    val secs = seconds % 60
    return String.format(Locale.getDefault(), "%02d:%02d", mins, secs)
}

fun formatBytes(bytes: Long): String = when {
    bytes < 1024L -> "$bytes B"
    bytes < 1024L * 1024L -> "${bytes / 1024L} KB"
    else -> String.format(Locale.getDefault(), "%.1f MB", bytes / (1024.0 * 1024.0))
}

fun directConversationId(uidA: String, uidB: String): String {
    val sorted = listOf(uidA, uidB).sorted()
    val raw = "dm_${sorted[0]}_${sorted[1]}"
    return raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120)
}

fun sanitizeFirestoreId(raw: String): String =
    raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120).ifBlank { "id_${System.currentTimeMillis()}" }
