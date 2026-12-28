package dev.wap

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Mentol temankan page yang kosong. */
@Composable
fun Kosong(muka: Muka, tajuk: String, teks: String? = null, butang: (@Composable () -> Unit)? = null) {
    val w = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(vertical = 32.dp), Arrangement.spacedBy(10.dp), Alignment.CenterHorizontally) {
        Image(painterResource(muka.gambar), null, Modifier.size(150.dp))
        Text(tajuk, color = w.onSurface, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        teks?.let { Text(it, Modifier.widthIn(max = 280.dp), w.onSurfaceVariant, textAlign = TextAlign.Center) }
        butang?.invoke()
    }
}

/** Berapa to-do hari ini dah siap. Setiap kali bilangan naik, mentol buka mata, melompat, dan kenyit. */
@Composable
fun Kemajuan(siap: Int, jumlah: Int) {
    val w = MaterialTheme.colorScheme
    var lama by remember { mutableIntStateOf(siap) }
    var celik by remember { mutableStateOf(false) }
    val lompat = remember { Animatable(0f) }
    LaunchedEffect(siap) {
        val naik = siap > lama
        lama = siap; celik = naik
        if (!naik) return@LaunchedEffect
        launch { lompat.animateTo(1f, tween(150)); lompat.animateTo(0f, spring(.35f, 350f)) }
        delay(260); celik = false
    }
    val penuh by animateFloatAsState(siap.toFloat() / jumlah, tween(400))
    val habis = siap == jumlah
    Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
        Image(painterResource(if (celik) R.drawable.muka_celik else if (habis) Muka.Gembira.gambar else Muka.Kenyit.gambar), null,
            Modifier.size(56.dp).graphicsLayer { translationY = -8.dp.toPx() * lompat.value; scaleX = 1 + .12f * lompat.value; scaleY = scaleX })
        Column(Modifier.weight(1f), Arrangement.spacedBy(6.dp)) {
            Text(if (habis) t("Semua dah siap", "All done") else t("$siap daripada $jumlah siap", "$siap of $jumlah done"), color = w.onSurface, style = MaterialTheme.typography.titleMedium)
            Box(Modifier.fillMaxWidth().height(10.dp).clip(CircleShape).background(w.surface)) {
                Box(Modifier.fillMaxWidth(penuh.coerceIn(0f, 1f)).fillMaxHeight().clip(CircleShape).background(w.primary))
            }
        }
    }
}
