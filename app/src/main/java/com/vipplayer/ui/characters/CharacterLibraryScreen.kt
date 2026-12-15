package com.vipplayer.ui.characters

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.Color
import com.vipplayer.ui.components.GlassCard
import com.vipplayer.ui.theme.*

@Composable
fun CharacterLibraryScreen(onCharacterSelected: (CharacterPreset) -> Unit = {}) {
    var query by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("All") }
    var selected by remember { mutableStateOf<CharacterPreset?>(null) }
    val categories = listOf("All") + characterPresets.map { it.category }.distinct()
    val filtered = remember(query, category) { characterPresets.filter { (category == "All" || it.category == category) && (query.isBlank() || it.name.contains(query, true) || it.description.contains(query, true)) } }
    Column(Modifier.fillMaxSize().background(VipBlack).padding(horizontal = 14.dp)) {
        Text("CHARACTER LIBRARY", color = VipGold, fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 1.5.sp, modifier = Modifier.padding(top = 12.dp))
        Text("200 original profiles • individual avatar art", color = VipMuted, fontSize = 12.sp, modifier = Modifier.padding(vertical = 8.dp))
        OutlinedTextField(query, { query = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("Search characters") })
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) { categories.forEach { item -> FilterChip(selected = category == item, onClick = { category = item }, label = { Text(item, fontSize = 10.sp) }) } }
        selected?.let { preset -> GlassCard(Modifier.fillMaxWidth().padding(vertical = 6.dp)) { Row(verticalAlignment = Alignment.CenterVertically) { Text(preset.avatar, fontSize = 54.sp); Column(Modifier.weight(1f).padding(horizontal = 10.dp)) { Text(preset.name, color = VipGold, fontWeight = FontWeight.Bold); Text(preset.description, color = VipMuted, fontSize = 11.sp); Text("Pitch ${preset.pitch} • Tone ${preset.tone} • Speed ${preset.speed}", color = VipCyan, fontSize = 10.sp) }; Button(onClick = { onCharacterSelected(preset) }) { Text("Apply") } } } }
        Text("${filtered.size} profiles", color = VipMuted, fontSize = 11.sp, modifier = Modifier.padding(vertical = 4.dp))
        LazyVerticalGrid(columns = GridCells.Adaptive(158.dp), modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 20.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(filtered, key = { it.id }) { preset -> GlassCard(Modifier.fillMaxWidth().height(178.dp).clickable { selected = preset }) { Column(Modifier.fillMaxSize().padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) { Box(Modifier.size(104.dp).clip(RoundedCornerShape(24.dp)).background(Color.hsv((preset.id * 137.5f) % 360f, 0.34f, 0.94f)), contentAlignment = Alignment.Center) { Text(preset.avatar, fontSize = 66.sp) }; Spacer(Modifier.height(8.dp)); Text(preset.name, color = if (selected?.id == preset.id) VipGold else VipText, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1); Text(preset.category, color = VipMuted, fontSize = 10.sp) } } }
        }
    }
}