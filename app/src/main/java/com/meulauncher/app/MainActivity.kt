package com.meulauncher.app

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.nio.ByteBuffer
import java.nio.ByteOrder

// ====== EDITE AQUI ======
const val APP_NAME = "MEU LAUNCHER"
const val GAME_PACKAGE = "com.samp.mobile"
const val DISCORD_URL = "https://discord.gg/SEU_CONVITE"
const val SITE_URL = "https://seusite.com"
val ACCENT: Int = Color.parseColor("#F5B50A")
// ========================

val BG: Int = Color.parseColor("#1E2126")
val CARD: Int = Color.parseColor("#2A2E35")
val SUB: Int = Color.parseColor("#9AA0A8")
const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT

data class Info(val name: String, val players: Int, val max: Int, val locked: Boolean, val ping: Int)

fun queryServer(host: String, port: Int): Info? = try {
    DatagramSocket().use { s ->
        s.soTimeout = 2000
        val addr = InetAddress.getByName(host)
        val pkt = ByteArray(11)
        "SAMP".toByteArray().copyInto(pkt)
        addr.address.copyInto(pkt, 4)
        pkt[8] = (port and 0xFF).toByte()
        pkt[9] = ((port shr 8) and 0xFF).toByte()
        pkt[10] = 'i'.code.toByte()
        val t0 = System.currentTimeMillis()
        s.send(DatagramPacket(pkt, pkt.size, addr, port))
        val buf = ByteArray(1024)
        val r = DatagramPacket(buf, buf.size)
        s.receive(r)
        val ping = (System.currentTimeMillis() - t0).toInt()
        val bb = ByteBuffer.wrap(buf, 11, r.length - 11).order(ByteOrder.LITTLE_ENDIAN)
        val locked = bb.get().toInt() == 1
        val players = bb.short.toInt()
        val max = bb.short.toInt()
        val len = bb.int
        val nameBytes = ByteArray(len)
        bb.get(nameBytes)
        Info(String(nameBytes, Charsets.ISO_8859_1), players, max, locked, ping)
    }
} catch (e: Exception) {
    null
}

class MainActivity : Activity() {
    private lateinit var prefs: SharedPreferences
    private lateinit var content: FrameLayout
    private lateinit var navButtons: List<Button>

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun bg(c: Int, r: Int = 16) = GradientDrawable().apply {
        setColor(c)
        cornerRadius = dp(r).toFloat()
    }

    private fun tv(t: String, size: Float = 16f, color: Int = Color.WHITE, bold: Boolean = false) =
        TextView(this).apply {
            text = t
            textSize = size
            setTextColor(color)
            if (bold) setTypeface(typeface, Typeface.BOLD)
        }

    private fun button(t: String, accent: Boolean = true, f: () -> Unit) = Button(this).apply {
        text = t
        isAllCaps = false
        setTextColor(if (accent) Color.BLACK else Color.WHITE)
        background = bg(if (accent) ACCENT else CARD)
        setOnClickListener { f() }
    }

    private fun input(hint: String, value: String = "") = EditText(this).apply {
        setText(value)
        this.hint = hint
        setTextColor(Color.WHITE)
        setHintTextColor(SUB)
        background = bg(CARD)
        setPadding(dp(14), dp(12), dp(14), dp(12))
        setSingleLine()
    }

    private fun column() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(16), dp(16), dp(16), dp(16))
    }

    private fun <T : View> LinearLayout.add(v: T, top: Int = 10): T {
        addView(v, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(top) })
        return v
    }

    private fun servers(): List<String> =
        (prefs.getString("servers", "") ?: "").split("\n").filter { it.isNotBlank() }

    private fun saveServers(l: List<String>) =
        prefs.edit().putString("servers", l.joinToString("\n")).apply()

    private fun parse(s: String): Pair<String, Int> {
        val p = s.trim().split(":")
        return Pair(p[0], p.getOrNull(1)?.toIntOrNull() ?: 7777)
    }

    private fun openUrl(u: String) =
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u)))

    private fun play(hostPort: String) {
        prefs.edit().putString("last", hostPort).apply()
        val (h, p) = parse(hostPort)
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("server", "$h:$p"))
        val i = packageManager.getLaunchIntentForPackage(GAME_PACKAGE)
        if (i == null) {
            Toast.makeText(this, "Jogo não instalado ($GAME_PACKAGE)", Toast.LENGTH_LONG).show()
        } else {
            i.putExtra("ip", h)
            i.putExtra("port", p)
            i.putExtra("nick", prefs.getString("nick", ""))
            startActivity(i)
            Toast.makeText(this, "IP $h:$p copiado", Toast.LENGTH_LONG).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = getSharedPreferences("launcher", MODE_PRIVATE)
        window.statusBarColor = BG
        window.navigationBarColor = BG

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(BG)
        }
        content = FrameLayout(this)
        root.addView(content, LinearLayout.LayoutParams(MATCH, 0, 1f))

        val nav = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(8), dp(8), dp(8), dp(8))
        }
        val names = listOf("Jogar", "Servidores", "Ajustes")
        navButtons = names.mapIndexed { i, n ->
            button(n, false) { show(i) }.also {
                nav.addView(it, LinearLayout.LayoutParams(0, WRAP, 1f).apply { setMargins(dp(4), 0, dp(4), 0) })
            }
        }
        root.addView(nav, LinearLayout.LayoutParams(MATCH, WRAP))
        setContentView(root)
        show(0)
    }

    private fun show(tab: Int) {
        navButtons.forEachIndexed { i, b ->
            b.background = bg(if (i == tab) ACCENT else CARD)
            b.setTextColor(if (i == tab) Color.BLACK else Color.WHITE)
        }
        content.removeAllViews()
        content.addView(
            when (tab) {
                0 -> screenPlay()
                1 -> screenServers()
                else -> screenSettings()
            }
        )
    }

    private fun screenPlay(): View {
        val col = column()
        col.add(tv(APP_NAME, 28f, ACCENT, true))

        val nick = col.add(input("Seu nick", prefs.getString("nick", "") ?: ""), 20)
        nick.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) {
                prefs.edit().putString("nick", s.toString()).apply()
            }
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        })

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = bg(CARD)
            setPadding(dp(16), dp(16), dp(16), dp(16))
        }
        col.add(card, 16)
        val last = prefs.getString("last", "") ?: ""
        if (last.isEmpty()) {
            card.addView(tv("Nenhum servidor escolhido", 16f, SUB))
            card.addView(tv("Vá em Servidores e toque em Jogar", 13f, SUB))
        } else {
            card.addView(tv("ÚLTIMO SERVIDOR", 12f, ACCENT, true))
            val name = tv(last, 18f, Color.WHITE, true)
            val info = tv("consultando...", 14f, SUB)
            card.addView(name)
            card.addView(info)
            val (h, p) = parse(last)
            Thread {
                val r = queryServer(h, p)
                runOnUiThread {
                    if (r == null) info.text = "offline"
                    else {
                        name.text = r.name
                        info.text = "${r.players}/${r.max} jogadores · ${r.ping} ms"
                    }
                }
            }.start()
            card.addView(button("JOGAR ONLINE") { play(last) }, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(12) })
        }

        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        row.addView(button("Discord", false) { openUrl(DISCORD_URL) }, LinearLayout.LayoutParams(0, WRAP, 1f))
        row.addView(button("Site", false) { openUrl(SITE_URL) }, LinearLayout.LayoutParams(0, WRAP, 1f))
        col.add(row, 16)
        return ScrollView(this).apply { addView(col) }
    }

    private fun screenServers(): View {
        val col = column()
        col.add(tv("Servidores", 24f, Color.WHITE, true))

        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val et = input("IP:porta (ex: 1.2.3.4:7777)")
        row.addView(et, LinearLayout.LayoutParams(0, WRAP, 1f))
        row.addView(button("+") {
            val v = et.text.toString().trim()
            if (v.isNotEmpty()) {
                saveServers((servers() + v).distinct())
                show(1)
            }
        })
        col.add(row, 12)

        servers().forEach { col.add(serverRow(it)) }
        return ScrollView(this).apply { addView(col) }
    }

    private fun serverRow(s: String): View {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = bg(CARD)
            setPadding(dp(14), dp(12), dp(8), dp(12))
        }
        val left = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val name = tv(s, 16f, Color.WHITE, true).apply { maxLines = 1 }
        val info = tv("consultando...", 13f, SUB)
        left.addView(name)
        left.addView(info)
        card.addView(left, LinearLayout.LayoutParams(0, WRAP, 1f))
        card.addView(button("Jogar") { play(s) })
        card.addView(button("✕", false) {
            saveServers(servers() - s)
            show(1)
        })
        val (h, p) = parse(s)
        Thread {
            val r = queryServer(h, p)
            runOnUiThread {
                if (r == null) info.text = "offline · $s"
                else {
                    name.text = r.name
                    info.text = "${r.players}/${r.max} · ${r.ping} ms" + if (r.locked) " · 🔒" else ""
                }
            }
        }.start()
        return card
    }

    private fun screenSettings(): View {
        val col = column()
        col.add(tv("Ajustes", 24f, Color.WHITE, true))
        val installed = packageManager.getLaunchIntentForPackage(GAME_PACKAGE) != null
        col.add(tv("Jogo: $GAME_PACKAGE", 15f, SUB), 16)
        col.add(tv(if (installed) "✔ Instalado" else "✘ Não encontrado", 15f, if (installed) ACCENT else Color.RED))
        col.add(button("Abrir Discord", false) { openUrl(DISCORD_URL) }, 20)
        col.add(button("Abrir Site", false) { openUrl(SITE_URL) })
        return ScrollView(this).apply { addView(col) }
    }
}
