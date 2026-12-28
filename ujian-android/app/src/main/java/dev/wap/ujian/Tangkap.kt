package dev.wap.ujian

import android.app.Activity
import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.service.quicksettings.TileService
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView

const val SALURAN_KAD = "kad"
private const val ID_KAD = 1

fun niatTangkap(c: Context, dari: String): Intent =
    Intent(c, TangkapActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra("dari", dari)

private fun niatTunda(c: Context, dari: String, kod: Int) =
    PendingIntent.getActivity(c, kod, niatTangkap(c, dari), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

fun tunjukKad(c: Context, on: Boolean) {
    val nm = c.getSystemService(NotificationManager::class.java)
    if (!on) return nm.cancel(ID_KAD)
    // DEFAULT, bukan LOW: ramai phone sembunyikan notification senyap dari lock screen
    nm.createNotificationChannel(NotificationChannel(SALURAN_KAD, "Kad lock screen", NotificationManager.IMPORTANCE_DEFAULT).apply {
        setSound(null, null); enableVibration(false); lockscreenVisibility = Notification.VISIBILITY_PUBLIC
    })
    nm.notify(ID_KAD, Notification.Builder(c, SALURAN_KAD).setSmallIcon(R.drawable.ic_tulis).setColor(Color.rgb(242, 131, 74))
        .setContentTitle("Ada idea? Tulis sini").setContentText("Tap untuk terus tulis")
        .setVisibility(Notification.VISIBILITY_PUBLIC).setCategory(Notification.CATEGORY_REMINDER)
        .setGroup("kad").setOngoing(true).setOnlyAlertOnce(true).setContentIntent(niatTunda(c, "kad", 1)).build())
}

class TangkapTile : TileService() {
    @Suppress("DEPRECATION", "StartActivityAndCollapseDeprecated")
    override fun onClick() {
        when {
            isLocked -> startActivity(niatTangkap(this, "Quick Settings"))
            Build.VERSION.SDK_INT >= 34 -> startActivityAndCollapse(niatTunda(this, "Quick Settings", 2))
            else -> startActivityAndCollapse(niatTangkap(this, "Quick Settings"))
        }
    }
}

/** Keluar atas lock screen. Sengaja tak tunjuk idea lama, sebab phone mungkin masih berkunci. */
class TangkapActivity : Activity() {
    private lateinit var simpan: Simpan
    private lateinit var teks: EditText
    private var ideaId = 0L
    private var dahLog = false

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        simpan = Simpan(this)
        ideaId = b?.getLong("id") ?: System.currentTimeMillis()
        dahLog = b?.getBoolean("log") ?: false
        teks = EditText(this).apply {
            hint = "Apa yang ada dalam kepala?"; textSize = 26f; gravity = Gravity.TOP; background = null; setTextColor(HIJAU)
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) = Unit
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) = Unit
                override fun afterTextChanged(s: Editable) = simpan.idea(ideaId, s.toString())
            })
        }
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setBackgroundColor(KABUS); setPadding(dp(20), dp(20), dp(20), dp(20)); fitsSystemWindows = true
            addView(TextView(context).apply { text = "Tangkap"; textSize = 28f; setTextColor(HIJAU) })
            addView(teks, LinearLayout.LayoutParams(-1, 0, 1f))
            addView(Button(context).apply { text = "Simpan"; isAllCaps = false; textSize = 18f; setOnClickListener { finish() } }, LinearLayout.LayoutParams(-1, dp(60)))
        })
        teks.requestFocus()
    }

    override fun onNewIntent(i: Intent) {
        super.onNewIntent(i)
        setIntent(i); ideaId = System.currentTimeMillis(); dahLog = false; teks.setText("")
    }

    override fun onWindowFocusChanged(ada: Boolean) {
        super.onWindowFocusChanged(ada)
        if (!ada || dahLog) return
        dahLog = true
        val km = getSystemService(KeyguardManager::class.java)
        val pin = if (km.isDeviceSecure) "ada PIN" else "tiada PIN"
        simpan.log("${intent.getStringExtra("dari")}: " + if (km.isKeyguardLocked) "LULUS, terbuka atas lock screen ($pin)" else "terbuka selepas unlock ($pin)")
    }

    override fun onSaveInstanceState(b: Bundle) { super.onSaveInstanceState(b); b.putLong("id", ideaId); b.putBoolean("log", dahLog) }
}
