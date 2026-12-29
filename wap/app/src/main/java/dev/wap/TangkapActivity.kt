package dev.wap

import android.app.KeyguardManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import java.time.LocalDate

/** Keluar atas lock screen, jadi senarai dan nota hanya boleh dicapai selepas unlock. */
class TangkapActivity : ComponentActivity() {
    private var bukaBaru by mutableIntStateOf(0)
    private var hariIni by mutableStateOf(LocalDate.now())
    private var kunci by mutableStateOf(false)
    private var cakapTerus by mutableIntStateOf(0)
    private var pernahFokus = false

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val stor = (application as WapApp).stor
        kunci = getSystemService(KeyguardManager::class.java).isKeyguardLocked
        if (!stor.kad) setShowWhenLocked(false)
        setContent {
            CompositionLocalProvider(Bahasa provides stor.bahasa) {
                Tema {
                    var toast by remember { mutableStateOf<Toast?>(null) }
                    var lapKe by remember { mutableIntStateOf(0) }
                    LaunchedEffect(toast) { if (toast != null) { delay(6000); toast = null } }
                    Box(Modifier.kabus(lapKe).fillMaxSize().safeDrawingPadding()) {
                        Column {
                            Box(Modifier.weight(1f)) { Tangkap(stor, hariIni, bukaBaru, kunci, cakapTerus, { toast = it }, ::finish) { lapKe++ } }
                            Bar(0) { if (it != 0) pergi(it) }
                        }
                        toast?.let { Pesanan(it, Modifier.align(Alignment.TopCenter).padding(top = 58.dp)) { toast = null } }
                    }
                }
            }
        }
    }

    private fun pergi(skrin: Int) {
        val buka = { startActivity(niatBuka(this, skrin)); finish() }
        val km = getSystemService(KeyguardManager::class.java)
        if (!km.isKeyguardLocked) return buka()
        km.requestDismissKeyguard(this, object : KeyguardManager.KeyguardDismissCallback() { override fun onDismissSucceeded() = buka() })
    }

    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); setIntent(intent); bukaBaru++; if (hasWindowFocus()) mulaCakap() }
    override fun onStart() { super.onStart(); hariIni = LocalDate.now() }
    override fun onWindowFocusChanged(ada: Boolean) { super.onWindowFocusChanged(ada); if (ada) { pernahFokus = true; mulaCakap() } }

    // Butang Cakap pada kad. Tunggu fokus, sebab rakaman dihentikan kalau activity terhenti sekejap semasa skrin baru hidup.
    private fun mulaCakap() { if (intent.action == CAKAP) { intent.action = null; cakapTerus++ } }

    // Skrin tutup: jangan tinggalkan idea atas lock screen untuk orang lain baca. Draf dah ada dalam Belum susun.
    // Tunggu fokus dulu, sebab sesetengah phone hentikan activity sekejap semasa skrin baru hidup.
    override fun onStop() { super.onStop(); if (pernahFokus && !isChangingConfigurations) finish() }
}
