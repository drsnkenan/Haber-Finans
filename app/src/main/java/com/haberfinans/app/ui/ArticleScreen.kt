package com.haberfinans.app.ui

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haberfinans.app.data.plainText
import com.haberfinans.core.Block
import com.haberfinans.core.TextOrigin

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArticleScreen(back: () -> Unit, vm: ArticleViewModel = hiltViewModel()) {
    val st by vm.state.collectAsStateWithLifecycle()
    val s by vm.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var menu by remember { mutableStateOf(false) }
    val fs = s.fontSize
    val lh = (fs * s.lineSpacing).sp

    Scaffold(topBar = {
        TopAppBar(
            title = {},
            navigationIcon = { IconButton(onClick = back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Geri") } },
            actions = {
                TextButton(onClick = { vm.fontSize(-1f) }) { Text("A−") }
                TextButton(onClick = { vm.fontSize(1f) }) { Text("A+") }
                Box {
                    TextButton(onClick = { menu = true }) { Text("Satır") }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        listOf(1.3f to "Dar", 1.6f to "Normal", 1.9f to "Geniş").forEach { (v, label) ->
                            DropdownMenuItem(text = { Text(label + if (s.lineSpacing == v) " ✓" else "") }, onClick = { vm.lineSpacing(v); menu = false })
                        }
                    }
                }
                IconButton(onClick = { vm.toggleBookmark() }) {
                    Icon(if (st.bookmarked) Icons.Filled.Star else Icons.Outlined.Star, if (st.bookmarked) "Yer iminden çıkar" else "Yer imi ekle")
                }
                IconButton(onClick = {
                    // Share as plain text only: no links.
                    val body = buildString {
                        append(st.title).append("\n\n")
                        st.text?.let { append(it.plainText().trim()).append("\n\n") }
                        append("Kaynak: ").append(st.source)
                    }
                    context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, body), "Paylaş"))
                }) { Icon(Icons.Filled.Share, "Metin olarak paylaş") }
            },
        )
    }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            if (st.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
            SelectionContainer {
                Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp)) {
                    val text = st.text
                    Text(text?.title?.takeIf { it.isNotBlank() } ?: st.title, fontSize = (fs + 7).sp, lineHeight = ((fs + 7) * 1.25f).sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(10.dp))
                    val meta = listOfNotNull(
                        st.source,
                        text?.author,
                        fullDate(text?.publishedAt ?: st.publishedAt).takeIf { st.publishedAt > 0 },
                        text?.let { "${it.readingMinutes} dk okuma" },
                    ).joinToString(" · ")
                    Text(meta, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(16.dp))
                    if (st.origin == TextOrigin.FALLBACK) {
                        Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(8.dp)) {
                            Text("Tam metin alınamadı. Haber akışındaki metin gösteriliyor.", Modifier.padding(12.dp), style = MaterialTheme.typography.bodyMedium)
                        }
                        Spacer(Modifier.height(16.dp))
                    }
                    text?.spot?.let {
                        Text(it, fontSize = (fs + 1).sp, lineHeight = lh, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(14.dp))
                    }
                    text?.blocks?.forEach { b -> BlockView(b, fs, lh) }
                    if (text == null && !st.loading) Text(st.error ?: "Metin yüklenemedi. İnternete bağlanınca tekrar deneyin.", color = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.height(20.dp))
                    Text("Kaynak: ${st.source}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(40.dp))
                }
            }
        }
    }
}

@Composable
private fun BlockView(b: Block, fs: Float, lh: androidx.compose.ui.unit.TextUnit) {
    when (b) {
        is Block.Paragraph -> Text(b.text, fontSize = fs.sp, lineHeight = lh, modifier = Modifier.padding(bottom = 14.dp))
        is Block.Heading -> Text(b.text, fontSize = (fs + 3).sp, lineHeight = ((fs + 3) * 1.3f).sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp, bottom = 10.dp))
        is Block.Quote -> Row(Modifier.padding(bottom = 14.dp).height(IntrinsicSize.Min)) {
            Box(Modifier.width(3.dp).fillMaxHeight().clip(RoundedCornerShape(2.dp)).background(MaterialTheme.colorScheme.primary))
            Spacer(Modifier.width(12.dp))
            Text(b.text, fontSize = fs.sp, lineHeight = lh, fontStyle = FontStyle.Italic)
        }
        is Block.ListItem -> Row(Modifier.padding(bottom = 8.dp)) {
            Text(if (b.ordered) "${b.index}." else "•", fontSize = fs.sp, lineHeight = lh, modifier = Modifier.width(28.dp))
            Text(b.text, fontSize = fs.sp, lineHeight = lh)
        }
        is Block.Table -> TableView(b.rows, fs)
    }
}

/** Tables as plain monospaced text so figures and rates line up. */
@Composable
private fun TableView(rows: List<List<String>>, fs: Float) {
    val cols = rows.maxOf { it.size }
    val widths = (0 until cols).map { c -> rows.maxOf { it.getOrNull(c)?.length ?: 0 }.coerceAtMost(28) }
    val lines = rows.mapIndexed { i, r ->
        val line = (0 until cols).joinToString("  ") { c -> (r.getOrNull(c) ?: "").take(28).padEnd(widths[c]) }.trimEnd()
        if (i == 0 && rows.size > 1) line + "\n" + widths.joinToString("  ") { "─".repeat(it) } else line
    }
    Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp)) {
        Text(
            lines.joinToString("\n"), fontFamily = FontFamily.Monospace, fontSize = (fs - 4).coerceAtLeast(12f).sp,
            modifier = Modifier.horizontalScroll(rememberScrollState()).padding(12.dp), softWrap = false,
        )
    }
}
