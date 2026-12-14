package com.vipplayer.ui.language

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Language
import androidx.compose.material3.Icon
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vipplayer.ui.theme.VipBlack
import com.vipplayer.ui.theme.VipBorder
import com.vipplayer.ui.theme.VipCyan
import com.vipplayer.ui.theme.VipGold
import com.vipplayer.ui.theme.VipMuted
import com.vipplayer.ui.theme.VipSurfaceRaised
import com.vipplayer.ui.theme.VipText

@Composable
fun LanguageSettingsScreen(selectedCode: String, onSelect: (String) -> Unit) {
    Column(Modifier.fillMaxSize().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Language, contentDescription = null, tint = VipGold)
            Column(Modifier.padding(start = 10.dp)) {
                Text(appText("Language"), color = VipText, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                Text(appText("Choose your app language"), color = VipMuted, fontSize = 12.sp)
            }
        }
        supportedAppLanguages.forEach { language ->
            val selected = selectedCode == language.code
            Surface(
                modifier = Modifier.fillMaxWidth().clickable { onSelect(language.code) },
                shape = RoundedCornerShape(16.dp),
                color = VipSurfaceRaised,
                border = androidx.compose.foundation.BorderStroke(1.dp, if (selected) VipGold else VipBorder)
            ) {
                Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(language.nativeName, color = VipText, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Text(language.label, color = VipMuted, fontSize = 11.sp)
                    }
                    if (selected) Icon(Icons.Default.CheckCircle, contentDescription = "Selected", tint = VipCyan)
                    else RadioButton(selected = false, onClick = { onSelect(language.code) })
                }
            }
        }
    }
}