package dev.wap

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

val Tuala = Color(0xFFF2834A)
val AtasTuala = Color(0xFF2B1206)
val Gelap = Color(0xFF0E3631)
val Jalur = Color(0xFFFFD9BD)

// satu fail setiap berat: Xiaomi abaikan berat dalam font berubah (variable font), jadi tajuk keluar nipis
val Onest = FontFamily(Font(R.font.onest_400, FontWeight.W400), Font(R.font.onest_500, FontWeight.W500), Font(R.font.onest_600, FontWeight.W600), Font(R.font.onest_700, FontWeight.W700), Font(R.font.onest_800, FontWeight.W800))
val Shantell = FontFamily(Font(R.font.shantell_600, FontWeight.W600))

/** Font yang boleh dipilih untuk ruang menulis. Saiz dilaras supaya semuanya nampak sama besar. */
class Tulisan(val kunci: String, val nama: String, keluarga: FontFamily, berat: FontWeight, saiz: Int) {
    val gaya = TextStyle(fontFamily = keluarga, fontWeight = berat, fontSize = saiz.sp, lineHeight = 1.45.em)
}
val TULISAN = listOf(
    Tulisan("onest", "Onest", Onest, FontWeight.W500, 20),
    Tulisan("nunito", "Nunito", FontFamily(Font(R.font.nunito_600, FontWeight.W600)), FontWeight.W600, 21),
    Tulisan("patrick", "Patrick Hand", FontFamily(Font(R.font.patrick_400, FontWeight.W400)), FontWeight.W400, 24),
    Tulisan("lora", "Lora", FontFamily(Font(R.font.lora_500, FontWeight.W500)), FontWeight.W500, 20),
    Tulisan("shantell", "Shantell Sans", Shantell, FontWeight.W600, 22),
)
fun tulisan(kunci: String) = TULISAN.find { it.kunci == kunci } ?: TULISAN[0]

val Bahasa = compositionLocalOf { "ms" }

@Composable
fun t(ms: String, en: String) = if (Bahasa.current == "en") en else ms

@Composable
fun Tema(isi: @Composable () -> Unit) {
    // surface = kabus, surfaceContainer = kaca, surfaceContainerHigh = kad
    val warna = if (isSystemInDarkTheme()) darkColorScheme(
        primary = Tuala, onPrimary = AtasTuala, background = Color(0xFF16302D), onBackground = Color(0xFFE2EEE8), surface = Color(0xFF2B4D48),
        onSurface = Color(0xFFE2EEE8), onSurfaceVariant = Color(0xFFA9C5BB), surfaceContainer = Color(0xFF16302D), surfaceContainerHigh = Color(0xFF20423E),
        outline = Color(0xFF7DA398), outlineVariant = Color(0xFF3A5F58), surfaceBright = Color(0xFF47706A),
    ) else lightColorScheme(
        primary = Tuala, onPrimary = AtasTuala, background = Color(0xFFF1F6F3), onBackground = Gelap, surface = Color(0xFFD9E6E0),
        onSurface = Gelap, onSurfaceVariant = Color(0xFF2F5750), surfaceContainer = Color(0xFFF1F6F3), surfaceContainerHigh = Color.White,
        outline = Color(0xFF5F847B), outlineVariant = Color(0xFFC3D5CD), surfaceBright = Color(0xFFF7FBF9),
    )
    val asas = TextStyle(fontFamily = Onest, fontSize = 16.sp, lineHeight = 1.45.em)
    MaterialTheme(warna, typography = Typography(
        headlineMedium = asas.copy(fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.02).em, lineHeight = 1.1.em),
        titleLarge = asas.copy(fontSize = 20.sp, fontWeight = FontWeight.Bold), titleMedium = asas.copy(fontWeight = FontWeight.SemiBold),
        bodyLarge = asas, bodyMedium = asas.copy(fontSize = 15.sp), bodySmall = asas.copy(fontSize = 13.sp),
        labelLarge = asas.copy(fontWeight = FontWeight.SemiBold), labelMedium = asas.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
    ), content = isi)
}
