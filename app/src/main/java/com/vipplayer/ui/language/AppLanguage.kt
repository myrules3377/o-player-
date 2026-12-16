package com.vipplayer.ui.language

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection

data class AppLanguage(val code: String, val label: String, val nativeName: String)

val supportedAppLanguages = listOf(
    AppLanguage("en", "English", "English")
)

fun translateAppText(text: String, languageCode: String): String = text

val LocalAppLanguage = compositionLocalOf { "en" }

@Composable
fun appText(text: String): String = text

@Composable
fun ProvideAppLanguage(languageCode: String, content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalAppLanguage provides "en",
        LocalLayoutDirection provides LayoutDirection.Ltr,
        content = content
    )
}
