package com.haberfinans.app.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haberfinans.app.data.ThemeMode

@Composable
private fun Section(title: String) = Text(
    title.uppercase(), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold,
    color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 8.dp),
)

@Composable
private fun SwitchRow(title: String, subtitle: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            subtitle?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun LinkRow(title: String, subtitle: String?, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp)) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        subtitle?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

@Composable
private fun Chips(options: List<Pair<String, Boolean>>, onPick: (Int) -> Unit) {
    Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEachIndexed { i, (label, on) -> FilterChip(selected = on, onClick = { onPick(i) }, label = { Text(label) }) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(back: () -> Unit, categories: () -> Unit, sources: () -> Unit, vm: SettingsViewModel = hiltViewModel()) {
    val s by vm.settings.collectAsStateWithLifecycle()
    val usage by vm.usage.collectAsStateWithLifecycle()
    val count by vm.articleCount.collectAsStateWithLifecycle()
    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        vm.update { it.copy(rateNotifications = granted) }
    }

    Scaffold(topBar = {
        TopAppBar(title = { Text("Ayarlar") }, navigationIcon = { IconButton(onClick = back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Geri") } })
    }) { pad ->
        LazyColumn(Modifier.padding(pad).fillMaxSize()) {
            item {
                Section("Veri kullanımı")
                Text("Bugün ${mb(usage.todayBytes)} · Bu ay ${mb(usage.monthBytes)}", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(horizontal = 16.dp))
                TextButton(onClick = { vm.resetUsage() }, modifier = Modifier.padding(horizontal = 8.dp)) { Text("Sayacı sıfırla") }
                SwitchRow("Görselleri göster", "Yalnız Wi-Fi'da, küçük boyutta. Kapalıyken Metin Modu: hiç görsel yüklenmez.", s.imagesOnWifi) { v -> vm.update { it.copy(imagesOnWifi = v) } }
                SwitchRow("Wi-Fi'da tam metni önceden indir", "Yeni haberlerin metni Wi-Fi'da hazırlanır, çevrimdışı okunur.", s.prefetchOnWifi) { v -> vm.update { it.copy(prefetchOnWifi = v) } }
                Text("Android Veri Tasarrufu açıksa otomatik yenileme ve ön yükleme durur.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 16.dp))
            }
            item {
                Section("Otomatik yenileme")
                Chips(listOf("15 dk" to (s.refreshMinutes == 15), "30 dk" to (s.refreshMinutes == 30), "1 sa" to (s.refreshMinutes == 60), "Manuel" to (s.refreshMinutes == 0))) { i ->
                    vm.update { it.copy(refreshMinutes = listOf(15, 30, 60, 0)[i]) }
                }
                SwitchRow("Mobil veride de yenile", "Kapalıyken otomatik yenileme yalnız Wi-Fi'da çalışır.", s.refreshOnMobile) { v -> vm.update { it.copy(refreshOnMobile = v) } }
            }
            item {
                Section("Bildirimler")
                SwitchRow("Faiz kararı bildirimi", "Yalnız Merkez Bankası faiz kararları. Ek veri harcamaz, otomatik yenilemeyle kontrol edilir.", s.rateNotifications) { v ->
                    if (v && Build.VERSION.SDK_INT >= 33) notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    else vm.update { it.copy(rateNotifications = v) }
                }
            }
            item {
                Section("Görünüm")
                Chips(listOf("Sistem" to (s.theme == ThemeMode.SYSTEM), "Açık" to (s.theme == ThemeMode.LIGHT), "Koyu" to (s.theme == ThemeMode.DARK))) { i ->
                    vm.update { it.copy(theme = ThemeMode.entries[i]) }
                }
                Text("Okuma ekranındaki A− / A+ ve Satır düğmeleriyle yazı boyutu ve satır aralığı değişir.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(16.dp))
            }
            item {
                Section("İçerik")
                LinkRow("Kategoriler", "Sırasını ve görünürlüğünü düzenleyin", categories)
                LinkRow("Kaynaklar", "RSS kaynağı ekleyin, çıkarın, durumlarını görün", sources)
                LinkRow("Önbelleği temizle", "$count haber kayıtlı (son 500, en fazla 3 gün; yer imleri kalır)") { vm.clearCache() }
                Text("Reklam, analitik veya takip yok. Haber metinlerinin hakları kaynaklarına aittir.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(16.dp))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoriesScreen(back: () -> Unit, vm: SettingsViewModel = hiltViewModel()) {
    val s by vm.settings.collectAsStateWithLifecycle()
    vm.config.collectAsStateWithLifecycle().value
    val list = vm.allCategories()
    Scaffold(topBar = {
        TopAppBar(title = { Text("Kategoriler") }, navigationIcon = { IconButton(onClick = back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Geri") } })
    }) { pad ->
        LazyColumn(Modifier.padding(pad).fillMaxSize()) {
            item { Text("Yalnız görünen kategorilerin akışları indirilir.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(16.dp)) }
            items(list, key = { it.id }) { c ->
                Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { vm.move(c.id, -1) }) { Icon(Icons.Filled.KeyboardArrowUp, "Yukarı taşı") }
                    IconButton(onClick = { vm.move(c.id, 1) }) { Icon(Icons.Filled.KeyboardArrowDown, "Aşağı taşı") }
                    Text(c.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    Switch(checked = c.id !in s.hiddenCategories, onCheckedChange = { vm.toggleVisible(c.id) })
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SourcesScreen(back: () -> Unit, vm: SettingsViewModel = hiltViewModel()) {
    val cfg by vm.config.collectAsStateWithLifecycle()
    val states by vm.sourceStates.collectAsStateWithLifecycle()
    var addTo by remember { mutableStateOf<String?>(null) }
    var confirmReset by remember { mutableStateOf(false) }

    Scaffold(topBar = {
        TopAppBar(
            title = { Text("Kaynaklar") },
            navigationIcon = { IconButton(onClick = back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Geri") } },
            actions = { TextButton(onClick = { vm.checkSources() }) { Text("Denetle") }; TextButton(onClick = { confirmReset = true }) { Text("Sıfırla") } },
        )
    }) { pad ->
        LazyColumn(Modifier.padding(pad).fillMaxSize()) {
            cfg.categories.forEach { c ->
                item(key = "h_" + c.id) {
                    Row(Modifier.fillMaxWidth().padding(start = 16.dp, top = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(c.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            if (c.keywords.isNotEmpty() && c.filterFrom.isNotEmpty()) {
                                val from = c.filterFrom.mapNotNull { id -> cfg.category(id)?.name }.joinToString(", ")
                                Text("Anahtar kelimeyle süzülür ($from): ${c.keywords.take(5).joinToString(", ")}…", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        IconButton(onClick = { addTo = c.id }) { Icon(Icons.Filled.Add, "${c.name} için kaynak ekle") }
                    }
                }
                items(c.sources, key = { c.id + "_" + it.url }) { src ->
                    val st = states.firstOrNull { it.url == src.url }
                    val status = when {
                        !src.enabled -> "Kapalı" + (src.note?.let { " · $it" } ?: "")
                        st == null -> "Henüz denetlenmedi"
                        st.status == "OK" -> "Çalışıyor · ${st.lastItemCount} haber · ${relativeTime(st.lastCheckedAt)}"
                        st.status == "FAILED" -> "ÇALIŞMIYOR: ${st.lastError ?: "hata"} · ${relativeTime(st.lastCheckedAt)}"
                        else -> "Bilinmiyor"
                    }
                    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(src.name, style = MaterialTheme.typography.bodyLarge)
                            Text(src.url, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(status, style = MaterialTheme.typography.bodySmall,
                                color = if (st?.status == "FAILED" && src.enabled) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = src.enabled, onCheckedChange = { vm.setSourceEnabled(c.id, src.url, it) })
                        IconButton(onClick = { vm.removeSource(c.id, src.url) }) { Icon(Icons.Filled.Delete, "Kaynağı sil") }
                    }
                }
                item(key = "d_" + c.id) { HorizontalDivider(Modifier.padding(top = 8.dp), color = MaterialTheme.colorScheme.outlineVariant) }
            }
        }
    }

    addTo?.let { cat ->
        var name by remember { mutableStateOf("") }
        var url by remember { mutableStateOf("https://") }
        AlertDialog(
            onDismissRequest = { addTo = null },
            title = { Text("Kaynak ekle: ${cfg.category(cat)?.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(name, { name = it }, label = { Text("Ad (ör. AA)") }, singleLine = true)
                    OutlinedTextField(url, { url = it }, label = { Text("RSS / Atom adresi") }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(enabled = name.isNotBlank() && url.startsWith("http") && url.length > 10, onClick = { vm.addSource(cat, name, url); addTo = null; vm.checkSources() }) { Text("Ekle") }
            },
            dismissButton = { TextButton(onClick = { addTo = null }) { Text("Vazgeç") } },
        )
    }
    if (confirmReset) AlertDialog(
        onDismissRequest = { confirmReset = false },
        title = { Text("Kaynakları sıfırla") },
        text = { Text("Eklediğiniz kaynaklar silinir, varsayılan liste geri gelir.") },
        confirmButton = { TextButton(onClick = { vm.resetSources(); confirmReset = false }) { Text("Sıfırla") } },
        dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Vazgeç") } },
    )
}

