package com.modojuego.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Outline
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewOutlineProvider
import android.view.WindowManager
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import java.util.Locale

class FloatingService : Service() {

    private class Tile(val vista: LinearLayout, val estado: TextView)

    private data class ColorMacro(val nombre: String, val borde: Int, val relleno: Int)

    private lateinit var wm: WindowManager
    private lateinit var burbuja: ImageView
    private lateinit var panel: LinearLayout
    private lateinit var hud: TextView
    private lateinit var seccionMira: LinearLayout
    private lateinit var seccionMacro: LinearLayout
    private lateinit var tabModosHud: LinearLayout
    private lateinit var tabMira: LinearLayout
    private lateinit var tabMacro: LinearLayout
    private lateinit var tabOptimizar: LinearLayout
    private lateinit var tabRapido: LinearLayout
    private val iconosPestanas = mutableListOf<TextView>()
    private lateinit var chipFps: TextView
    private lateinit var chipRam: TextView
    private lateinit var chipTemp: TextView
    private lateinit var tileDnd: Tile
    private lateinit var tileHud: Tile
    private lateinit var tileGuide: Tile
    private lateinit var tileMiraSet: Tile
    private lateinit var tileDiseno: Tile
    private lateinit var tileColorMira: Tile
    private lateinit var tileMacro: Tile
    private lateinit var tileBolitaCtrl: Tile
    private lateinit var tileColorMacro: Tile
    private lateinit var tileTouch: Tile
    private lateinit var tilePerfil: Tile
    private lateinit var tilePing: Tile
    private lateinit var tileHealth: Tile
    private lateinit var tileStretch: Tile
    private lateinit var mira: MiraView
    private lateinit var bolitaMacro: View
    private lateinit var fondoBolitaMacro: GradientDrawable
    private lateinit var pBurbuja: WindowManager.LayoutParams
    private lateinit var pPanel: WindowManager.LayoutParams
    private lateinit var pMira: WindowManager.LayoutParams
    private lateinit var pMacro: WindowManager.LayoutParams
    private lateinit var pHud: WindowManager.LayoutParams

    private val botonesModo = mutableListOf<LinearLayout>()
    private val nombresModo = listOf("LOW POWER", "BALANCE", "PERFORMANCE", "EXTREME")

    private val coloresMacro = listOf(
        ColorMacro("CIAN", Color.parseColor("#19C6F0"), Color.parseColor("#3319C6F0")),
        ColorMacro("AZUL", Color.parseColor("#2196F3"), Color.parseColor("#332196F3")),
        ColorMacro("VERDE", Color.parseColor("#5CF2A0"), Color.parseColor("#335CF2A0")),
        ColorMacro("ROJO", Color.parseColor("#FF4D5E"), Color.parseColor("#33FF4D5E")),
        ColorMacro("MORADO", Color.parseColor("#B366FF"), Color.parseColor("#33B366FF")),
        ColorMacro("AMARILLO", Color.parseColor("#FFD54F"), Color.parseColor("#33FFD54F")),
        ColorMacro("NARANJA", Color.parseColor("#FF8A3D"), Color.parseColor("#33FF8A3D")),
        ColorMacro("BLANCO", Color.parseColor("#FFFFFF"), Color.parseColor("#33FFFFFF"))
    )

    private val ui = Handler(Looper.getMainLooper())
    private val prefs by lazy { getSharedPreferences("modojuego", MODE_PRIVATE) }
    private var creado = false
    private var panelAbierto = false
    private var pestanaActiva = 0
    private var miraVisible = false
    private var macroActiva = false
    private var macroVisible = false
    private var macroBloqueada = false
    private var hudActivo = false
    private var pantallaEstirada = false
    private var ciclo = 0
    private var ultimoPing = -1

    @Volatile
    private var corriendo = false

    private val MATCH = LinearLayout.LayoutParams.MATCH_PARENT
    private val WRAP = LinearLayout.LayoutParams.WRAP_CONTENT
    private val cian = Color.parseColor("#19C6F0")
    private val verde = Color.parseColor("#5CF2A0")
    private val rojo = Color.parseColor("#FF4D5E")
    private val fondoTile = Color.parseColor("#663A3E44")
    private val grisPanel = Color.parseColor("#CC5A5E65")
    private val grisRail = Color.parseColor("#B84A4E54")
    private val grisCapsula = Color.parseColor("#66484C52")
    private val bordeSuave = Color.parseColor("#99A5ACB5")

    private val opTouch = Herramientas.Opcion(
        "show_touches",
        "TOUCH",
        "settings put system show_touches 1",
        "settings put system show_touches 0"
    )

    private val tipo = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
    private val banderas = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(1, notificacion(), ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(1, notificacion())
        }
        if (!creado) {
            creado = true
            wm = getSystemService(WINDOW_SERVICE) as WindowManager
            crearBurbuja()
            crearMira()
            crearBolitaMacro()
            crearHud()
            crearPanel()
            iniciarTelemetria()
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        corriendo = false
        hudActivo = false
        try { if (panelAbierto) wm.removeView(panel) } catch (e: Throwable) { }
        try { if (miraVisible) wm.removeView(mira) } catch (e: Throwable) { }
        try { if (macroVisible) wm.removeView(bolitaMacro) } catch (e: Throwable) { }
        try { wm.removeView(hud) } catch (e: Throwable) { }
        try { wm.removeView(burbuja) } catch (e: Throwable) { }
        super.onDestroy()
    }

    private fun notificacion(): Notification {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel("modojuego", "Botón flotante", NotificationManager.IMPORTANCE_LOW)
        )
        return Notification.Builder(this, "modojuego")
            .setContentTitle("Modo Juego activo")
            .setContentText("Botón flotante en pantalla")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .build()
    }

    // ---------- Utilidades ----------

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun aviso(t: String) {
        ui.post { Toast.makeText(this, t, Toast.LENGTH_SHORT).show() }
    }

    private fun segundoPlano(accion: () -> Unit) {
        if (!Herramientas.listo()) {
            aviso("Conectá Shizuku primero")
            return
        }
        Thread { accion() }.start()
    }

    private fun nombreColor(): String =
        MiraView.COLORES_NOMBRES[mira.colorIndice.coerceIn(0, MiraView.COLORES_NOMBRES.size - 1)]

    private fun colorMacroActual(): ColorMacro {
        val idx = prefs.getInt("macro_color", 0).coerceIn(0, coloresMacro.lastIndex)
        return coloresMacro[idx]
    }

    private fun nombrePerfil(): String =
        if (Herramientas.juego(this) == Herramientas.FF_MAX) "MAX" else "FF"

    @Suppress("DEPRECATION")
    private fun hzMaximo(): Float {
        var m = 60f
        for (modo in wm.defaultDisplay.supportedModes) {
            if (modo.refreshRate > m) m = modo.refreshRate
        }
        return m
    }

    @Suppress("DEPRECATION")
    private fun hzActual(): Float = wm.defaultDisplay.refreshRate

    private fun bateria(): Intent? =
        registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))

    private fun tempBateria(): Float {
        val t = bateria()?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1) ?: -1
        return if (t > 0) t / 10f else -1f
    }

    private fun medirPing(): Int {
        val salida = Herramientas.sh("ping -c 1 -W 1 8.8.8.8")
        val m = Regex("time=([0-9.]+)").find(salida) ?: return -1
        return m.groupValues[1].toFloatOrNull()?.toInt() ?: -1
    }

    private fun resumenBateria() {
        val i = bateria()
        if (i == null) {
            aviso("No pude leer la batería")
            return
        }
        val nivel = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val escala = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
        val pct = if (nivel >= 0 && escala > 0) nivel * 100 / escala else -1
        val salud = when (i.getIntExtra(BatteryManager.EXTRA_HEALTH, 1)) {
            BatteryManager.BATTERY_HEALTH_GOOD -> "buena"
            BatteryManager.BATTERY_HEALTH_OVERHEAT -> "sobrecalentada"
            BatteryManager.BATTERY_HEALTH_COLD -> "fría"
            BatteryManager.BATTERY_HEALTH_DEAD -> "dañada"
            BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "sobretensión"
            else -> "desconocida"
        }
        val t = tempBateria()
        val tTxt = if (t > 0) String.format(Locale.US, "%.1f°C", t) else "--"
        aviso("Batería $pct% · $tTxt · salud $salud")
    }

    // ---------- Estirar pantalla (vía Shizuku) ----------

    private fun aplicarEstirado(activar: Boolean) {
        if (!Herramientas.listo()) {
            aviso("Conectá Shizuku primero")
            return
        }
        Thread {
            if (activar) {
                Herramientas.sh("wm density 320; settings put global policy_control immersive.full=*")
            } else {
                Herramientas.sh("wm density reset; wm size reset; settings delete global policy_control")
            }
            ui.post {
                pantallaEstirada = activar
                marcar(tileStretch, activar, if (activar) "ON" else "OFF")
                aviso(if (activar) "Pantalla estirada ✔" else "Pantalla normal ✔")
            }
        }.start()
    }

    // ---------- Modos (frecuencia de pantalla) ----------

    private fun aplicarModo(modo: Int) {
        if (!Herramientas.listo()) {
            aviso("Conectá Shizuku primero")
            return
        }
        prefs.edit().putInt("modo", modo).apply()
        pintarModos(modo)
        Thread {
            val maxHz = hzMaximo()
            val max = String.format(Locale.US, "%.1f", maxHz)
            val comando = when (modo) {
                0 -> "settings put system min_refresh_rate 60.0; " +
                    "settings put system peak_refresh_rate 60.0"
                1 -> "settings delete system min_refresh_rate; " +
                    "settings delete system peak_refresh_rate"
                else -> "settings put system min_refresh_rate $max; " +
                    "settings put system peak_refresh_rate $max"
            }
            Herramientas.sh(comando)
            if (modo == 3) {
                Herramientas.limpiarRam()
                val dnd = Herramientas.opciones.first { it.id == "dnd" }
                Herramientas.poner(this, dnd, true)
                ui.post { marcar(tileDnd, true, "ON") }
            }
            Thread.sleep(1500)
            val ahora = hzActual()
            val ahoraTxt = String.format(Locale.US, "%.0f Hz", ahora)
            val ignorado = (modo >= 2 && ahora < maxHz - 1f) || (modo == 0 && ahora > 61f)
            if (ignorado) {
                aviso("Tu celular ignoró el ajuste: la pantalla sigue en $ahoraTxt")
            } else {
                aviso(nombresModo[modo] + " ✔ (pantalla en " + ahoraTxt + ")")
            }
        }.start()
    }

    private fun pintarModos(sel: Int) {
        for (k in botonesModo.indices) {
            val g = GradientDrawable()
            g.cornerRadius = dp(16).toFloat()
            if (k == sel) {
                g.setColor(Color.parseColor("#887E8692"))
                g.setStroke(dp(2), Color.WHITE)
            } else {
                g.setColor(grisCapsula)
                g.setStroke(dp(1), bordeSuave)
            }
            botonesModo[k].background = g
        }
    }

    // ---------- Burbuja ----------

    private fun crearBurbuja() {
        burbuja = ImageView(this)
        burbuja.setImageResource(R.mipmap.burbuja_fermxn)
        burbuja.scaleType = ImageView.ScaleType.CENTER_CROP
        burbuja.clipToOutline = true

        val tam = dp(40)
        burbuja.outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                outline.setOval(0, 0, view.width, view.height)
            }
        }

        val aro = GradientDrawable()
        aro.shape = GradientDrawable.OVAL
        aro.setColor(Color.TRANSPARENT)
        aro.setStroke(dp(2), Color.WHITE)
        burbuja.foreground = aro

        pBurbuja = WindowManager.LayoutParams(tam, tam, tipo, banderas, PixelFormat.TRANSLUCENT)
        pBurbuja.gravity = Gravity.TOP or Gravity.START
        pBurbuja.x = dp(8)
        pBurbuja.y = dp(120)

        burbuja.setOnTouchListener(object : View.OnTouchListener {
            var x0 = 0
            var y0 = 0
            var tx = 0f
            var ty = 0f
            var movio = false

            override fun onTouch(v: View, e: MotionEvent): Boolean {
                when (e.action) {
                    MotionEvent.ACTION_DOWN -> {
                        x0 = pBurbuja.x
                        y0 = pBurbuja.y
                        tx = e.rawX
                        ty = e.rawY
                        movio = false
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val dx = (e.rawX - tx).toInt()
                        val dy = (e.rawY - ty).toInt()
                        if (!movio && (Math.abs(dx) > dp(6) || Math.abs(dy) > dp(6))) {
                            movio = true
                            if (panelAbierto) cerrarPanel()
                        }
                        if (movio) {
                            pBurbuja.x = x0 + dx
                            pBurbuja.y = y0 + dy
                            wm.updateViewLayout(burbuja, pBurbuja)
                        }
                    }
                    MotionEvent.ACTION_UP -> {
                        if (!movio) alternarPanel()
                    }
                }
                return true
            }
        })

        wm.addView(burbuja, pBurbuja)
    }

    // ---------- Mira ----------

    private fun crearMira() {
        mira = MiraView(this)
        mira.diseno = prefs.getInt("mira_diseno", 0)
        mira.colorIndice = prefs.getInt("mira_color", 0)
        val px = dp(prefs.getInt("mira_tam", 80))
        val banderasMira = banderas or
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
        pMira = WindowManager.LayoutParams(px, px, tipo, banderasMira, PixelFormat.TRANSLUCENT)
        pMira.gravity = Gravity.CENTER
    }

    private fun aplicarTamanoMira() {
        val px = dp(prefs.getInt("mira_tam", 80))
        pMira.width = px
        pMira.height = px
        if (miraVisible) wm.updateViewLayout(mira, pMira)
    }

    private fun mostrarMira(mostrar: Boolean) {
        if (mostrar == miraVisible) return
        if (mostrar) {
            aplicarTamanoMira()
            wm.addView(mira, pMira)
        } else {
            wm.removeView(mira)
        }
        miraVisible = mostrar
    }

    // ---------- Bolita Macro ----------

    private fun crearBolitaMacro() {
        macroBloqueada = prefs.getBoolean("macro_bloqueada", true)
        val colorActual = colorMacroActual()
        val tamDp = prefs.getInt("macro_tam", 72).coerceIn(24, 1000)
        val grosorDp = prefs.getInt("macro_grosor", 3).coerceIn(1, 20)
        val alphaPct = prefs.getInt("macro_alpha", 70).coerceIn(10, 100)

        bolitaMacro = View(this)
        fondoBolitaMacro = GradientDrawable()
        fondoBolitaMacro.shape = GradientDrawable.OVAL
        fondoBolitaMacro.setColor(colorActual.relleno)
        fondoBolitaMacro.setStroke(dp(grosorDp), colorActual.borde)
        bolitaMacro.background = fondoBolitaMacro
        bolitaMacro.alpha = alphaPct / 100f

        val px = dp(tamDp)
        var flagsMacro = banderas or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
        if (macroBloqueada) {
            flagsMacro = flagsMacro or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        }

        pMacro = WindowManager.LayoutParams(px, px, tipo, flagsMacro, PixelFormat.TRANSLUCENT)
        pMacro.gravity = Gravity.TOP or Gravity.START
        pMacro.x = prefs.getInt("macro_x", dp(160))
        pMacro.y = prefs.getInt("macro_y", dp(160))

        bolitaMacro.setOnTouchListener(object : View.OnTouchListener {
            var x0 = 0
            var y0 = 0
            var tx = 0f
            var ty = 0f

            override fun onTouch(v: View, e: MotionEvent): Boolean {
                if (macroBloqueada) return false
                when (e.action) {
                    MotionEvent.ACTION_DOWN -> {
                        x0 = pMacro.x
                        y0 = pMacro.y
                        tx = e.rawX
                        ty = e.rawY
                        return true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        pMacro.x = x0 + (e.rawX - tx).toInt()
                        pMacro.y = y0 + (e.rawY - ty).toInt()
                        wm.updateViewLayout(bolitaMacro, pMacro)
                        return true
                    }
                    MotionEvent.ACTION_UP -> {
                        prefs.edit()
                            .putInt("macro_x", pMacro.x)
                            .putInt("macro_y", pMacro.y)
                            .apply()
                        return true
                    }
                }
                return false
            }
        })
    }

    private fun mostrarBolitaMacro(mostrar: Boolean) {
        if (mostrar == macroVisible) return
        if (mostrar) {
            aplicarEstiloBolitaMacro()
            wm.addView(bolitaMacro, pMacro)
        } else {
            wm.removeView(bolitaMacro)
        }
        macroVisible = mostrar
    }

    private fun actualizarBotonIndependienteBolita() {
        if (!::tileBolitaCtrl.isInitialized) return
        if (!macroActiva) {
            tileBolitaCtrl.vista.alpha = 0.45f
            marcar(tileBolitaCtrl, false, "OFF")
            return
        }
        tileBolitaCtrl.vista.alpha = 1f
        when {
            !macroVisible -> marcar(tileBolitaCtrl, false, "HIDE")
            macroBloqueada -> marcar(tileBolitaCtrl, true, "PASS")
            else -> marcar(tileBolitaCtrl, true, "MOVE")
        }
    }

    private fun aplicarBloqueoMacro(bloqueada: Boolean) {
        macroBloqueada = bloqueada
        prefs.edit().putBoolean("macro_bloqueada", bloqueada).apply()
        if (bloqueada) {
            pMacro.flags = pMacro.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        } else {
            pMacro.flags = pMacro.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
        }
        if (macroVisible) {
            wm.updateViewLayout(bolitaMacro, pMacro)
        }
        actualizarBotonIndependienteBolita()
    }

    private fun aplicarEstiloBolitaMacro() {
        val colorActual = colorMacroActual()
        val tamDp = prefs.getInt("macro_tam", 72).coerceIn(24, 1000)
        val grosorDp = prefs.getInt("macro_grosor", 3).coerceIn(1, 20)
        val alphaPct = prefs.getInt("macro_alpha", 70).coerceIn(10, 100)

        val px = dp(tamDp)
        pMacro.width = px
        pMacro.height = px
        fondoBolitaMacro.setColor(colorActual.relleno)
        fondoBolitaMacro.setStroke(dp(grosorDp), colorActual.borde)
        bolitaMacro.alpha = alphaPct / 100f
        if (macroVisible) {
            wm.updateViewLayout(bolitaMacro, pMacro)
        }
    }

    // ---------- HUD ----------

    private fun crearHud() {
        hud = TextView(this)
        hud.text = "FPS -- | RAM --% | --°C"
        hud.textSize = 11f
        hud.typeface = Typeface.MONOSPACE
        hud.setTextColor(Color.WHITE)
        hud.setPadding(dp(10), dp(4), dp(10), dp(4))
        val g = GradientDrawable()
        g.cornerRadius = dp(10).toFloat()
        g.setColor(Color.parseColor("#B82B2E33"))
        g.setStroke(dp(1), bordeSuave)
        hud.background = g
        hud.visibility = View.GONE

        val banderasHud = banderas or
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
        pHud = WindowManager.LayoutParams(WRAP, WRAP, tipo, banderasHud, PixelFormat.TRANSLUCENT)
        pHud.gravity = Gravity.TOP or Gravity.START
        pHud.x = dp(64)
        pHud.y = dp(12)
        wm.addView(hud, pHud)
    }

    private fun alternarHud() {
        hudActivo = !hudActivo
        hud.visibility = if (hudActivo) View.VISIBLE else View.GONE
        marcar(tileHud, hudActivo, if (hudActivo) "ON" else "OFF")
    }

    // ---------- Telemetría ----------

    private fun iniciarTelemetria() {
        corriendo = true
        Thread {
            while (corriendo) {
                val ram = Herramientas.ramUso(this).first
                val temp = tempBateria()
                val tempTxt = if (temp > 0) String.format(Locale.US, "%.0f°C", temp) else "--°C"
                val fps = if (Herramientas.listo()) Herramientas.fps(Herramientas.juego(this)) else -1
                val fpsTxt = if (fps > 0) "$fps" else "--"
                val pingTxt = if (ciclo % 3 == 0 && Herramientas.listo()) {
                    val p = medirPing()
                    if (p >= 0) ultimoPing = p
                    if (ultimoPing >= 0) "${ultimoPing}ms" else "--"
                } else if (ultimoPing >= 0) {
                    "${ultimoPing}ms"
                } else {
                    "--"
                }
                ciclo++
                ui.post {
                    if (::chipFps.isInitialized) {
                        chipFps.text = "FPS: $fpsTxt"
                        chipRam.text = "RAM: $ram%"
                        chipTemp.text = "TEMP: $tempTxt"
                    }
                    if (::tilePing.isInitialized) {
                        tilePing.estado.text = pingTxt
                    }
                    if (hudActivo) {
                        hud.text = "FPS $fpsTxt | RAM $ram% | $tempTxt | PING $pingTxt"
                    }
                }
                try {
                    Thread.sleep(1500)
                } catch (_: InterruptedException) {
                    break
                }
            }
        }.start()
    }

    // ---------- Panel y pestañas ----------

    private fun alternarPanel() {
        if (panelAbierto) cerrarPanel() else abrirPanel()
    }

    private fun abrirPanel() {
        if (panelAbierto) return
        panelAbierto = true
        wm.addView(panel, pPanel)
    }

    private fun cerrarPanel() {
        if (!panelAbierto) return
        panelAbierto = false
        try {
            wm.removeView(panel)
        } catch (e: Throwable) { }
    }

    private fun seleccionarPestana(idx: Int) {
        pestanaActiva = idx
        tabModosHud.visibility = if (idx == 0) View.VISIBLE else View.GONE
        tabMira.visibility = if (idx == 1) View.VISIBLE else View.GONE
        tabMacro.visibility = if (idx == 2) View.VISIBLE else View.GONE
        tabOptimizar.visibility = if (idx == 3) View.VISIBLE else View.GONE
        tabRapido.visibility = if (idx == 4) View.VISIBLE else View.GONE

        for (i in iconosPestanas.indices) {
            val tv = iconosPestanas[i]
            val activo = (i == idx)
            tv.setTextColor(if (activo) Color.WHITE else Color.parseColor("#C5CCD4"))
            tv.background = if (activo) {
                val g = GradientDrawable()
                g.cornerRadius = dp(12).toFloat()
                g.setColor(Color.parseColor("#668A929E"))
                g
            } else {
                null
            }
        }
    }

    private fun marcar(tile: Tile, activo: Boolean, textoEstado: String? = null) {
        val g = GradientDrawable()
        g.cornerRadius = dp(14).toFloat()
        g.setColor(if (activo) Color.parseColor("#66384B59") else fondoTile)
        g.setStroke(dp(1), if (activo) cian else bordeSuave)
        tile.vista.background = g
        if (textoEstado != null) {
            tile.estado.text = textoEstado
            tile.estado.setTextColor(if (activo) verde else Color.parseColor("#D0D6DE"))
        }
    }

    private fun crearTile(titulo: String, subtituloInicial: String, onClick: () -> Unit): Tile {
        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        box.gravity = Gravity.CENTER
        box.setPadding(dp(8), dp(10), dp(8), dp(10))
        val lp = LinearLayout.LayoutParams(0, WRAP, 1f)
        lp.setMargins(dp(4), dp(4), dp(4), dp(4))
        box.layoutParams = lp

        val g = GradientDrawable()
        g.cornerRadius = dp(14).toFloat()
        g.setColor(fondoTile)
        g.setStroke(dp(1), bordeSuave)
        box.background = g

        val tvTitulo = TextView(this)
        tvTitulo.text = titulo
        tvTitulo.textSize = 11f
        tvTitulo.typeface = Typeface.DEFAULT_BOLD
        tvTitulo.setTextColor(Color.WHITE)
        tvTitulo.gravity = Gravity.CENTER

        val tvEstado = TextView(this)
        tvEstado.text = subtituloInicial
        tvEstado.textSize = 10f
        tvEstado.setTextColor(Color.parseColor("#D0D6DE"))
        tvEstado.gravity = Gravity.CENTER

        box.addView(tvTitulo)
        box.addView(tvEstado)
        box.setOnClickListener { onClick() }
        return Tile(box, tvEstado)
    }

    private fun crearFilaTiles(vararg tiles: Tile): LinearLayout {
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        row.layoutParams = LinearLayout.LayoutParams(MATCH, WRAP)
        for (t in tiles) row.addView(t.vista)
        return row
    }

    private fun crearPanel() {
        val dm = DisplayMetrics()
        @Suppress("DEPRECATION")
        wm.defaultDisplay.getMetrics(dm)

        panel = LinearLayout(this)
        panel.orientation = LinearLayout.VERTICAL
        panel.setPadding(dp(12), dp(12), dp(12), dp(12))
        val fondo = GradientDrawable()
        fondo.cornerRadius = dp(20).toFloat()
        fondo.setColor(grisPanel)
        fondo.setStroke(dp(1), bordeSuave)
        panel.background = fondo

        // Barra superior con chips de telemetría y botón cerrar
        val topBar = LinearLayout(this)
        topBar.orientation = LinearLayout.HORIZONTAL
        topBar.gravity = Gravity.CENTER_VERTICAL
        topBar.layoutParams = LinearLayout.LayoutParams(MATCH, WRAP)

        fun hacerChip(): TextView {
            val c = TextView(this)
            c.textSize = 10f
            c.typeface = Typeface.MONOSPACE
            c.setTextColor(Color.WHITE)
            c.setPadding(dp(8), dp(4), dp(8), dp(4))
            val cg = GradientDrawable()
            cg.cornerRadius = dp(10).toFloat()
            cg.setColor(grisCapsula)
            cg.setStroke(dp(1), bordeSuave)
            c.background = cg
            val clp = LinearLayout.LayoutParams(WRAP, WRAP)
            clp.setMargins(0, 0, dp(6), 0)
            c.layoutParams = clp
            return c
        }

        chipFps = hacerChip().apply { text = "FPS: --" }
        chipRam = hacerChip().apply { text = "RAM: --%" }
        chipTemp = hacerChip().apply { text = "TEMP: --°C" }

        val btnCerrar = TextView(this)
        btnCerrar.text = "✕"
        btnCerrar.textSize = 14f
        btnCerrar.setTextColor(Color.WHITE)
        btnCerrar.gravity = Gravity.CENTER
        val closeLp = LinearLayout.LayoutParams(dp(28), dp(28))
        btnCerrar.layoutParams = closeLp
        btnCerrar.setOnClickListener { cerrarPanel() }

        val espaciador = View(this)
        espaciador.layoutParams = LinearLayout.LayoutParams(0, 1, 1f)

        topBar.addView(chipFps)
        topBar.addView(chipRam)
        topBar.addView(chipTemp)
        topBar.addView(espaciador)
        topBar.addView(btnCerrar)
        panel.addView(topBar)

        // Barra de pestañas
        val barraTabs = LinearLayout(this)
        barraTabs.orientation = LinearLayout.HORIZONTAL
        barraTabs.setPadding(dp(4), dp(4), dp(4), dp(4))
        val tabLp = LinearLayout.LayoutParams(MATCH, WRAP)
        tabLp.setMargins(0, dp(8), 0, dp(8))
        barraTabs.layoutParams = tabLp
        val railBg = GradientDrawable()
        railBg.cornerRadius = dp(14).toFloat()
        railBg.setColor(grisRail)
        barraTabs.background = railBg

        val titulosTabs = listOf("MODOS", "MIRA", "MACRO", "OPT", "RÁPIDO")
        iconosPestanas.clear()
        for (i in titulosTabs.indices) {
            val tv = TextView(this)
            tv.text = titulosTabs[i]
            tv.textSize = 10f
            tv.typeface = Typeface.DEFAULT_BOLD
            tv.gravity = Gravity.CENTER
            tv.setPadding(dp(4), dp(7), dp(4), dp(7))
            tv.layoutParams = LinearLayout.LayoutParams(0, WRAP, 1f)
            tv.setOnClickListener { seleccionarPestana(i) }
            iconosPestanas.add(tv)
            barraTabs.addView(tv)
        }
        panel.addView(barraTabs)

        // Contenedor desplazable para pestañas
        val scroll = ScrollView(this)
        val scrollLp = LinearLayout.LayoutParams(MATCH, dp(260))
        scroll.layoutParams = scrollLp

        val contenedor = LinearLayout(this)
        contenedor.orientation = LinearLayout.VERTICAL
        contenedor.layoutParams = LinearLayout.LayoutParams(MATCH, WRAP)

        // --- Pestaña 0: MODOS & HUD ---
        tabModosHud = LinearLayout(this)
        tabModosHud.orientation = LinearLayout.VERTICAL
        tabModosHud.layoutParams = LinearLayout.LayoutParams(MATCH, WRAP)

        val lblModos = TextView(this)
        lblModos.text = "FRECUENCIA Y RENDIMIENTO"
        lblModos.textSize = 10f
        lblModos.typeface = Typeface.DEFAULT_BOLD
        lblModos.setTextColor(Color.parseColor("#E2E6EC"))
        lblModos.setPadding(dp(4), 0, 0, dp(4))
        tabModosHud.addView(lblModos)

        botonesModo.clear()
        val modoGuardado = prefs.getInt("modo", 1).coerceIn(0, 3)
        for (rowIdx in 0..1) {
            val fila = LinearLayout(this)
            fila.orientation = LinearLayout.HORIZONTAL
            fila.layoutParams = LinearLayout.LayoutParams(MATCH, WRAP)
            for (colIdx in 0..1) {
                val mIdx = rowIdx * 2 + colIdx
                val card = LinearLayout(this)
                card.orientation = LinearLayout.VERTICAL
                card.gravity = Gravity.CENTER
                card.setPadding(dp(6), dp(10), dp(6), dp(10))
                val clp = LinearLayout.LayoutParams(0, WRAP, 1f)
                clp.setMargins(dp(4), dp(4), dp(4), dp(4))
                card.layoutParams = clp

                val tvNombre = TextView(this)
                tvNombre.text = nombresModo[mIdx]
                tvNombre.textSize = 11f
                tvNombre.typeface = Typeface.DEFAULT_BOLD
                tvNombre.setTextColor(Color.WHITE)
                tvNombre.gravity = Gravity.CENTER

                card.addView(tvNombre)
                card.setOnClickListener { aplicarModo(mIdx) }
                botonesModo.add(card)
                fila.addView(card)
            }
            tabModosHud.addView(fila)
        }
        pintarModos(modoGuardado)

        tileHud = crearTile("HUD", if (hudActivo) "ON" else "OFF") { alternarHud() }
        tileStretch = crearTile("STRETCH", if (pantallaEstirada) "ON" else "OFF") {
            aplicarEstirado(!pantallaEstirada)
        }
        tabModosHud.addView(crearFilaTiles(tileHud, tileStretch))
        contenedor.addView(tabModosHud)

        // --- Pestaña 1: MIRA ---
        tabMira = LinearLayout(this)
        tabMira.orientation = LinearLayout.VERTICAL
        tabMira.layoutParams = LinearLayout.LayoutParams(MATCH, WRAP)
        seccionMira = tabMira

        tileMiraSet = crearTile("MIRA", if (miraVisible) "ON" else "OFF") {
            mostrarMira(!miraVisible)
            marcar(tileMiraSet, miraVisible, if (miraVisible) "ON" else "OFF")
        }
        tileDiseno = crearTile("DISEÑO", "#${mira.diseno + 1}") {
            mira.diseno = (mira.diseno + 1) % 4
            prefs.edit().putInt("mira_diseno", mira.diseno).apply()
            mira.invalidate()
            marcar(tileDiseno, miraVisible, "#${mira.diseno + 1}")
        }
        tileColorMira = crearTile("COLOR", nombreColor()) {
            mira.colorIndice = (mira.colorIndice + 1) % MiraView.COLORES_NOMBRES.size
            prefs.edit().putInt("mira_color", mira.colorIndice).apply()
            mira.invalidate()
            marcar(tileColorMira, miraVisible, nombreColor())
        }
        tabMira.addView(crearFilaTiles(tileMiraSet, tileDiseno, tileColorMira))

        val lblTamMira = TextView(this)
        lblTamMira.text = "TAMAÑO MIRA (${prefs.getInt("mira_tam", 80)} dp)"
        lblTamMira.textSize = 10f
        lblTamMira.setTextColor(Color.WHITE)
        lblTamMira.setPadding(dp(4), dp(8), dp(4), dp(2))
        tabMira.addView(lblTamMira)

        val seekMira = SeekBar(this)
        seekMira.max = 120
        seekMira.progress = (prefs.getInt("mira_tam", 80) - 24).coerceIn(0, 120)
        seekMira.progressTintList = ColorStateList.valueOf(cian)
        seekMira.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                val tam = progress + 24
                prefs.edit().putInt("mira_tam", tam).apply()
                lblTamMira.text = "TAMAÑO MIRA ($tam dp)"
                aplicarTamanoMira()
            }
            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {}
        })
        tabMira.addView(seekMira)
        contenedor.addView(tabMira)

        // --- Pestaña 2: MACRO ---
        tabMacro = LinearLayout(this)
        tabMacro.orientation = LinearLayout.VERTICAL
        tabMacro.layoutParams = LinearLayout.LayoutParams(MATCH, WRAP)
        seccionMacro = tabMacro

        tileMacro = crearTile("MACRO", if (macroActiva) "ON" else "OFF") {
            macroActiva = !macroActiva
            mostrarBolitaMacro(macroActiva)
            marcar(tileMacro, macroActiva, if (macroActiva) "ON" else "OFF")
            actualizarBotonIndependienteBolita()
        }
        tileBolitaCtrl = crearTile("BOLITA", "OFF") {
            if (!macroActiva) {
                aviso("Activá MACRO primero")
                return@crearTile
            }
            if (!macroVisible) {
                mostrarBolitaMacro(true)
                aplicarBloqueoMacro(false)
            } else {
                aplicarBloqueoMacro(!macroBloqueada)
            }
        }
        tileColorMacro = crearTile("COLOR", colorMacroActual().nombre) {
            val siguiente = (prefs.getInt("macro_color", 0) + 1) % coloresMacro.size
            prefs.edit().putInt("macro_color", siguiente).apply()
            aplicarEstiloBolitaMacro()
            marcar(tileColorMacro, macroActiva, colorMacroActual().nombre)
        }
        tabMacro.addView(crearFilaTiles(tileMacro, tileBolitaCtrl, tileColorMacro))
        actualizarBotonIndependienteBolita()

        val lblTamMacro = TextView(this)
        lblTamMacro.text = "TAMAÑO BOLITA (${prefs.getInt("macro_tam", 72)} dp)"
        lblTamMacro.textSize = 10f
        lblTamMacro.setTextColor(Color.WHITE)
        lblTamMacro.setPadding(dp(4), dp(8), dp(4), dp(2))
        tabMacro.addView(lblTamMacro)

        val seekMacro = SeekBar(this)
        seekMacro.max = 220
        seekMacro.progress = (prefs.getInt("macro_tam", 72) - 24).coerceIn(0, 220)
        seekMacro.progressTintList = ColorStateList.valueOf(cian)
        seekMacro.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                val tam = progress + 24
                prefs.edit().putInt("macro_tam", tam).apply()
                lblTamMacro.text = "TAMAÑO BOLITA ($tam dp)"
                aplicarEstiloBolitaMacro()
            }
            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {}
        })
        tabMacro.addView(seekMacro)
        contenedor.addView(tabMacro)

        // --- Pestaña 3: OPTIMIZAR ---
        tabOptimizar = LinearLayout(this)
        tabOptimizar.orientation = LinearLayout.VERTICAL
        tabOptimizar.layoutParams = LinearLayout.LayoutParams(MATCH, WRAP)

        val tileRam = crearTile("LIMPIAR RAM", "EJECUTAR") {
            segundoPlano {
                Herramientas.limpiarRam()
                aviso("RAM optimizada")
            }
        }
        tileDnd = crearTile("NO MOLESTAR", "OFF") {
            val dnd = Herramientas.opciones.first { it.id == "dnd" }
            val nuevo = tileDnd.estado.text.toString() != "ON"
            segundoPlano {
                Herramientas.poner(this, dnd, nuevo)
                ui.post { marcar(tileDnd, nuevo, if (nuevo) "ON" else "OFF") }
            }
        }
        tileTouch = crearTile("TOQUES", "OFF") {
            val nuevo = tileTouch.estado.text.toString() != "ON"
            segundoPlano {
                Herramientas.poner(this, opTouch, nuevo)
                ui.post { marcar(tileTouch, nuevo, if (nuevo) "ON" else "OFF") }
            }
        }
        tabOptimizar.addView(crearFilaTiles(tileRam, tileDnd, tileTouch))
        contenedor.addView(tabOptimizar)

        // --- Pestaña 4: RÁPIDO ---
        tabRapido = LinearLayout(this)
        tabRapido.orientation = LinearLayout.VERTICAL
        tabRapido.layoutParams = LinearLayout.LayoutParams(MATCH, WRAP)

        tilePerfil = crearTile("PERFIL", nombrePerfil()) {
            val actual = Herramientas.juego(this)
            val sig = if (actual == Herramientas.FF_MAX) Herramientas.FF_NORMAL else Herramientas.FF_MAX
            Herramientas.elegirJuego(this, sig)
            marcar(tilePerfil, true, nombrePerfil())
            aviso("Perfil cambiado a ${nombrePerfil()}")
        }
        tilePing = crearTile("PING", "--") {
            segundoPlano {
                val p = medirPing()
                if (p >= 0) ultimoPing = p
                ui.post {
                    tilePing.estado.text = if (ultimoPing >= 0) "${ultimoPing}ms" else "ERR"
                }
            }
        }
        tileHealth = crearTile("BATERÍA", "VER") { resumenBateria() }
        tileGuide = crearTile("BRILLO AUTO", "OFF") {
            val nuevo = tileGuide.estado.text.toString() != "ON"
            segundoPlano {
                Herramientas.sh(
                    if (nuevo) "settings put system screen_brightness_mode 1"
                    else "settings put system screen_brightness_mode 0"
                )
                ui.post { marcar(tileGuide, nuevo, if (nuevo) "ON" else "OFF") }
            }
        }
        tabRapido.addView(crearFilaTiles(tilePerfil, tilePing, tileHealth, tileGuide))
        contenedor.addView(tabRapido)

        scroll.addView(contenedor)
        panel.addView(scroll)

        val anchoPanel = (dm.widthPixels * 0.9f).toInt().coerceAtLeast(dp(280))
        pPanel = WindowManager.LayoutParams(
            anchoPanel,
            WRAP,
            tipo,
            banderas,
            PixelFormat.TRANSLUCENT
        )
        pPanel.gravity = Gravity.CENTER
        seleccionarPestana(0)
    }
}
