package com.example.jatrilrun.ui.challenge.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import com.example.jatrilrun.ui.theme.*
import com.example.jatrilrun.ui.challenge.components.*
import com.example.jatrilrun.ui.challenge.model.*

/** Render inside your existing Scaffold(content), so existing bottom navigation is preserved. */
@Composable
private fun ChallengePage(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxSize().background(JrSurface).verticalScroll(rememberScrollState()).padding(JrDimens.ScreenMargin), verticalArrangement = Arrangement.spacedBy(JrSpacing.S16), content = content)
}

@Composable
fun ChallengeHomeScreen(onSearch: () -> Unit, onExplore: () -> Unit, onEventClick: (RunEvent) -> Unit, modifier: Modifier = Modifier) {
    // Figma: 12:8 — top app bar belongs to your existing navigation / scaffold.
    ChallengePage(modifier) {
        Text("Langkah baru,\ncerita baru.", style = JatrilrunTheme.typography.title, color = JrBlack)
        ChallengeSearchField("", {}, Modifier.fillMaxWidth(), readOnly = true, onClick = onSearch)
        ChallengeSectionHeading("Pilihan komunitas")
        ChallengeEventCard(SampleRunEvents.bali.copy(dateLocation = "15 Nov · Kintamani, Bali"), onEventClick, mediaHeight = 104.dp, showBadge = false)
        ChallengeSectionHeading("Dekat Yogyakarta", "Lihat semua", onExplore)
        ChallengeEventCard(SampleRunEvents.merapi.copy(dateLocation = "8 Nov · Kaliurang, Yogyakarta"), onEventClick, featured = false)
        Text("Event sekitar Yogyakarta. Ubah lokasi melalui filter.", style = JatrilrunTheme.typography.caption, color = JrTextSecondary)
    }
}

@Composable
fun ChallengeExploreScreen(onBack: () -> Unit, onSearch: () -> Unit, onFilter: () -> Unit, onEventClick: (RunEvent) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().background(JrSurface)) {
        ChallengeHeader("Jelajahi event", onBack)
        ChallengePage(Modifier.weight(1f)) {
            Text("Temukan garis\nstart berikutnya.", style = JatrilrunTheme.typography.title, color = JrBlack)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(JrSpacing.S12)) {
                ChallengeSearchField("", {}, Modifier.weight(1f), readOnly = true, onClick = onSearch)
                Box(Modifier.size(44.dp).background(JrSand, JrShapes.Pill).clickable(onClick = onFilter), contentAlignment = Alignment.Center) {
                    // Replace with your project's filter icon.
                    Text("☷", style = JatrilrunTheme.typography.heading, color = JrBlack)
                }
            }
            var selected by remember { mutableStateOf("Trail run") }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(JrSpacing.S12)) {
                listOf("Trail run", "Road run", "Semua").forEach { choice ->
                    ChallengeFilterChip(choice, selected == choice, { selected = choice }, Modifier.weight(1f))
                }
            }
            val events = when (selected) {
                "Trail run" -> SampleRunEvents.all.filter { it.id != "jogja" }
                "Road run" -> SampleRunEvents.all.filter { it.id == "jogja" }
                else -> SampleRunEvents.all
            }
            Text("${events.size} event mendatang", style = JatrilrunTheme.typography.caption, color = JrTextSecondary)
            events.forEachIndexed { index, event -> ChallengeEventCard(event, onEventClick, featured = index == 0) }
        }
    }
}

@Composable
fun ChallengeSearchScreen(onBack: () -> Unit, onSubmit: (String) -> Unit, modifier: Modifier = Modifier) {
    var query by remember { mutableStateOf("Trail run di Bali") }
    var distance by remember { mutableStateOf("30K") }
    Column(modifier.fillMaxSize().background(JrSurface)) {
        ChallengeHeader("Cari event", onBack)
        ChallengePage(Modifier.weight(1f)) {
            ChallengeSearchField(query, { query = it }, Modifier.fillMaxWidth())
            ChallengeSurfaceCard {
                Text("Pencarian terakhir", style = JatrilrunTheme.typography.subheading, color = JrBlack)
                listOf("Bali Trail Run", "Merapi", "Trail 30K").forEach { recent ->
                    Row(Modifier.fillMaxWidth().height(52.dp).clickable { query = recent; onSubmit(recent) }.padding(JrSpacing.S12), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(JrSpacing.S12)) {
                        Text("◷", style = JatrilrunTheme.typography.subheading, color = JrTextSecondary)
                        Text(recent, style = JatrilrunTheme.typography.body, color = JrBlack)
                    }
                }
            }
            ChallengeSurfaceCard {
                Text("Jelajahi berdasarkan jarak", style = JatrilrunTheme.typography.subheading, color = JrBlack)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(JrSpacing.S12)) {
                    listOf("10K", "30K", "50K").forEach { value -> ChallengeFilterChip(value, distance == value, { distance = value }, Modifier.weight(1f)) }
                }
                Text("Cari nama event atau kota. Filter membantu memilih tanggal dan anggaran.", style = JatrilrunTheme.typography.bodySmall, color = JrTextSecondary)
            }
            ChallengeActionButton("Cari event", { onSubmit(query) })
        }
    }
}

@Composable
fun ChallengeFilterScreen(onBack: () -> Unit, onApply: (EventFilter) -> Unit, modifier: Modifier = Modifier) {
    var eventType by remember { mutableStateOf("Trail run") }
    var distance by remember { mutableStateOf("30K") }
    var city by remember { mutableStateOf("Bali") }
    var price by remember { mutableStateOf("Semua harga") }
    var onlyOpen by remember { mutableStateOf(true) }
    Column(modifier.fillMaxSize().background(JrSurface)) {
        ChallengeHeader("Filter event", onBack)
        Box(Modifier.weight(1f)) {
            ChallengePage {
                Text("Lari sesuai rencanamu.", style = JatrilrunTheme.typography.title, color = JrBlack)
                ChallengeSurfaceCard {
                    Text("Lokasi", style = JatrilrunTheme.typography.subheading, color = JrBlack)
                    FilterDropdown(city, listOf("Bali", "Yogyakarta", "Semua lokasi")) { city = it }
                }
                ChallengeSurfaceCard {
                    Text("Jenis event", style = JatrilrunTheme.typography.subheading, color = JrBlack)
                    Row(horizontalArrangement = Arrangement.spacedBy(JrSpacing.S12)) {
                        listOf("Trail run", "Road run", "Semua").forEach { item -> ChallengeFilterChip(item, eventType == item, { eventType = item }, Modifier.weight(1f)) }
                    }
                }
                ChallengeSurfaceCard {
                    Text("Jarak lomba", style = JatrilrunTheme.typography.subheading, color = JrBlack)
                    Row(horizontalArrangement = Arrangement.spacedBy(JrSpacing.S12)) {
                        listOf("10K", "30K", "50K").forEach { item -> ChallengeFilterChip(item, distance == item, { distance = item }, Modifier.weight(1f)) }
                    }
                    FilterDropdown(distance, listOf("5K", "10K", "25K", "30K", "50K", "100K")) { distance = it }
                }
                ChallengeSurfaceCard {
                    Text("Harga pendaftaran", style = JatrilrunTheme.typography.subheading, color = JrBlack)
                    Row(horizontalArrangement = Arrangement.spacedBy(JrSpacing.S12)) {
                        listOf("Semua harga", "< Rp500rb").forEach { item -> ChallengeFilterChip(item, price == item, { price = item }, Modifier.weight(1f)) }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(onlyOpen, { onlyOpen = it }, colors = CheckboxDefaults.colors(checkedColor = JrOrange))
                        Text("Pendaftaran masih dibuka", style = JatrilrunTheme.typography.bodySmall, color = JrBlack)
                    }
                }
                ChallengeActionButton("Reset filter", { city = "Semua lokasi"; eventType = "Semua"; distance = "10K"; price = "Semua harga"; onlyOpen = false }, primary = false)
            }
        }
        Box(Modifier.fillMaxWidth().background(JrWhite).padding(horizontal = JrSpacing.S20, vertical = JrSpacing.S20)) {
            ChallengeActionButton("Tampilkan 1 event", { onApply(EventFilter(city, eventType, distance, price, onlyOpen)) })
        }
    }
}

data class EventFilter(val city: String, val type: String, val distance: String, val price: String, val onlyOpen: Boolean)

@Composable
private fun FilterDropdown(selected: String, options: List<String>, onSelect: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        Row(Modifier.fillMaxWidth().height(52.dp).background(JrSand, JrShapes.Medium).clickable { expanded = true }.padding(JrSpacing.S16), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(selected, style = JatrilrunTheme.typography.body, color = JrBlack)
            Text("⌄", style = JatrilrunTheme.typography.subheading, color = JrTextSecondary)
        }
        DropdownMenu(expanded, onDismissRequest = { expanded = false }) {
            options.forEach { item -> DropdownMenuItem(text = { Text(item) }, onClick = { onSelect(item); expanded = false }) }
        }
    }
}

@Composable
fun ChallengeResultsScreen(query: String, onBack: () -> Unit, onSearch: () -> Unit, onFilter: () -> Unit, onEventClick: (RunEvent) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().background(JrSurface)) {
        ChallengeHeader("Hasil pencarian", onBack)
        ChallengePage(Modifier.weight(1f)) {
            ChallengeSearchField(query, {}, Modifier.fillMaxWidth(), readOnly = true, onClick = onSearch)
            Row(horizontalArrangement = Arrangement.spacedBy(JrSpacing.S12)) {
                listOf("Bali", "30K", "Nov 2026").forEachIndexed { i, label -> ChallengeFilterChip(label, i == 0, onFilter, Modifier.weight(1f)) }
            }
            Text("1 event sesuai pilihanmu", style = JatrilrunTheme.typography.caption, color = JrTextSecondary)
            ChallengeEventCard(SampleRunEvents.bali.copy(dateLocation = "15 Nov · Kintamani, Bali"), onEventClick)
            ChallengeActionButton("Ubah filter", onFilter, primary = false)
        }
    }
}
