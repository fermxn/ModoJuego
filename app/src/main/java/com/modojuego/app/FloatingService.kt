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

    private class FilaSwitch(
        val vista: LinearLayout,
        val estado: TextView,
        val indicador: TextView
    )

    private data class ColorMacro(val nombre: String, val borde: Int, val relleno: Int)

    private lateinit var wm: WindowManager
    private lateinit var burbuja: ImageView
    private lateinit var panel: LinearLayout
    private lateinit var hud: TextView
    private lateinit var tabModosHud: LinearLayout
    private lateinit var tabMira: LinearLayout
    private lateinit var tabMacro: LinearLayout
    private lateinit var tabOptimizar: LinearLayout
    private lateinit var tabRapido: LinearLayout
    private val botonesSidebar = mutableListOf<LinearLayout>()
    private val iconosSidebar = mutableListOf<TextView>()
    private lateinit var chipFps: TextView
    private lateinit var chipRam: TextView
    private lateinit var chipTemp: TextView

    private lateinit var filaModoLow: FilaSwitch
    private lateinit var filaModoBal: FilaSwitch
    private lateinit var filaModoPerf: FilaSwitch
    private lateinit var filaModoExt: FilaSwitch
    private lateinit var filaHud: FilaSwitch
    private lateinit var filaStretch: FilaSwitch

    private lateinit var filaMiraOn: FilaSwitch
    private lateinit var filaMiraDiseno: FilaSwitch
    private lateinit var filaMiraColor: FilaSwitch

    private lateinit var filaMacroOn: FilaSwitch
    private lateinit var filaBolitaCtrl: FilaSwitch
    private lateinit var filaMacroColor: FilaSwitch

    private lateinit var filaRam: FilaSwitch
    private lateinit var filaDnd: FilaSwitch
    private lateinit var filaTouch: FilaSwitch

    private lateinit var filaPerfil: FilaSwitch
    private lateinit var filaPing: FilaSwitch
    private lateinit var filaBateria: FilaSwitch
    private lateinit var filaBrillo: FilaSwitch
    private lateinit var filaFreezeUdp: FilaSwitch
    private lateinit var lblFreezeMs: TextView

    private lateinit var mira: MiraView
    private lateinit var bolitaMacro: View
    private lateinit var fondoBolitaMacro: GradientDrawable
    private lateinit var pBurbuja: WindowManager.LayoutParams
    private lateinit var pPanel: WindowManager.LayoutParams
    private lateinit var pMira: WindowManager.LayoutParams
    private lateinit var pMacro: WindowManager.LayoutParams
    private lateinit var pHud: WindowManager.LayoutParams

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
    private var freezeUdpActivo = false
    private var ciclo = 0
    private var ultimoPing = -1

    // Aquí puedes dejar un comando shell propio si deseas dispararlo al alternar FREEZE (UDP)
    private val comandoFreezeUdp: String = ""

    @Volatile
    private var corriendo = false

    private val MATCH = LinearLayout.LayoutParams.MATCH_PARENT
    private val WRAP = LinearLayout.LayoutParams.WRAP_CONTENT

    // Paleta tipo panel flotante translúcido gris
    private val fondoPanel = Color.parseColor("#C66D727B")
    private val bordePanel = Color.parseColor("#B8B8BEC8")
    private val fondoSidebar = Color.parseColor("#8A5B6068")
    private val sidebarActivo = Color.parseColor("#9C8B929E")
    private val fondoFilaOff = Color.parseColor("#5C525760")
    private val fondoFilaOn = Color.parseColor("#784E5D6E")
    private val bordeFilaOff = Color.parseColor("#8CA6AEB8")
    private val bordeFilaOn = Color.parseColor("#E6FFFFFF")
    private val acentoCheck = Color.parseColor("#7C8898")
    private val textoSecundario = Color.parseColor("#DCE2EA")
    private val cian = Color.parseColor("#19C6F0")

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
        try { if (panelAbierto) wm.removeView(panel) } catch (_: Throwable) { }
        try { if (miraVisible) wm.removeView(mira) } catch (_: Throwable) { }
        try { if (macroVisible) wm.removeView(bolitaMacro) } catch (_: Throwable) { }
        try { wm.removeView(hud) } catch (_: Throwable) { }
        try { wm.removeView(burbuja) } catch (_: Throwable) { }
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

    private fun obtenerFreezeMs(): Int =
        prefs.getInt("freeze_udp_ms", 1500).coerceIn(100, 10000)

    private fun guardarFreezeMs(ms: Int) {
        prefs.edit().putInt("freeze_udp_ms", ms.coerceIn(100, 10000)).apply()
    }

    private fun alternarFreezeUdp() {
        freezeUdpActivo = !freezeUdpActivo
        val ms = obtenerFreezeMs()
        marcarFila(
            filaFreezeUdp,
            freezeUdpActivo,
            if (freezeUdpActivo) "UDP ${ms}ms" else "OFF"
        )
        if (comandoFreezeUdp.isNotBlank()) {
            segundoPlano {
                Herramientas.sh(comandoFreezeUdp)
                aviso(
                    if (freezeUdpActivo) "FREEZE (UDP) activo (${ms}ms)"
                    else "FREEZE (UDP) desactivado"
                )
            }
        } else {
            aviso(
                if (freezeUdpActivo) "FREEZE (UDP) activo (${ms}ms)"
                else "FREEZE (UDP) desactivado"
            )
        }
    }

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
                marcarFila(filaStretch, activar, if (activar) "ON" else "OFF")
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
                ui.post { marcarFila(filaDnd, true, "ON") }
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
        val filas = listOf(filaModoLow, filaModoBal, filaModoPerf, filaModoExt)
        for (i in filas.indices) {
            val activo = (i == sel)
            marcarFila(filas[i], activo, if (activo) "ACTIVO" else "")
        }
    }

    // ---------- Burbuja ----------

    private fun crearBurbuja() {
        burbuja = ImageView(this)
        burbuja.setImageResource(R.mipmap.burbuja_fermxn)
        burbuja.scaleType = ImageView.ScaleType.CENTER_CROP
        burbuja.clipToOutline = true

        val tam = dp(48)
        burbuja.outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                outline.setOval(0, 0, view.width, view.height)
            }
        }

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
        if (!::filaBolitaCtrl.isInitialized) return
        if (!macroActiva) {
            filaBolitaCtrl.vista.alpha = 0.45f
            marcarFila(filaBolitaCtrl, false, "OFF")
            return
        }
        filaBolitaCtrl.vista.alpha = 1f
        when {
            !macroVisible -> marcarFila(filaBolitaCtrl, false, "HIDE")
            macroBloqueada -> marcarFila(filaBolitaCtrl, true, "PASS")
            else -> marcarFila(filaBolitaCtrl, true, "MOVE")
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
        g.setStroke(dp(1), bordeFilaOff)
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
        marcarFila(filaHud, hudActivo, if (hudActivo) "ON" else "OFF")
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
                        chipFps.text = "$fpsTxt FPS"
                        chipRam.text = "$ram% RAM"
                        chipTemp.text = tempTxt
                    }
                    if (::filaPing.isInitialized) {
                        filaPing.estado.text = pingTxt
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

    // ---------- Panel y pestañas (diseño cápsula + barra lateral) ----------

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
        } catch (_: Throwable) { }
    }

    private fun seleccionarPestana(idx: Int) {
        pestanaActiva = idx
        tabModosHud.visibility = if (idx == 0) View.VISIBLE else View.GONE
        tabMira.visibility = if (idx == 1) View.VISIBLE else View.GONE
        tabMacro.visibility = if (idx == 2) View.VISIBLE else View.GONE
        tabOptimizar.visibility = if (idx == 3) View.VISIBLE else View.GONE
        tabRapido.visibility = if (idx == 4) View.VISIBLE else View.GONE

        for (i in botonesSidebar.indices) {
            val activo = (i == idx)
            val bg = GradientDrawable()
            bg.shape = GradientDrawable.OVAL
            bg.setColor(if (activo) sidebarActivo else Color.TRANSPARENT)
            if (activo) bg.setStroke(dp(1), Color.WHITE)
            botonesSidebar[i].background = bg
            iconosSidebar[i].setTextColor(if (activo) Color.WHITE else textoSecundario)
        }
    }

    private fun marcarFila(fila: FilaSwitch, activo: Boolean, textoEstado: String? = null) {
        val g = GradientDrawable()
        g.cornerRadius = dp(22).toFloat()
        g.setColor(if (activo) fondoFilaOn else fondoFilaOff)
        g.setStroke(dp(1), if (activo) bordeFilaOn else bordeFilaOff)
        fila.vista.background = g

        if (textoEstado != null) {
            fila.estado.text = textoEstado
            fila.estado.setTextColor(if (activo) Color.WHITE else textoSecundario)
        }

        val ind = GradientDrawable()
        ind.shape = GradientDrawable.OVAL
        if (activo) {
            ind.setColor(acentoCheck)
            ind.setStroke(dp(1), Color.WHITE)
            fila.indicador.text = "✓"
            fila.indicador.setTextColor(Color.WHITE)
        } else {
            ind.setColor(Color.TRANSPARENT)
            ind.setStroke(dp(1), bordeFilaOff)
            fila.indicador.text = ""
        }
        fila.indicador.background = ind
    }

    private fun crearSeccionTitulo(titulo: String): TextView {
        val tv = TextView(this)
        tv.text = titulo
        tv.textSize = 10f
        tv.typeface = Typeface.DEFAULT_BOLD
        tv.setTextColor(textoSecundario)
        tv.setPadding(dp(8), dp(8), dp(8), dp(4))
        return tv
    }

    private fun crearFila(titulo: String, subtitulo: String, onClick: () -> Unit): FilaSwitch {
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL
        row.setPadding(dp(14), dp(9), dp(10), dp(9))
        val lp = LinearLayout.LayoutParams(MATCH, WRAP)
        lp.setMargins(dp(4), dp(4), dp(4), dp(4))
        row.layoutParams = lp

        val g = GradientDrawable()
        g.cornerRadius = dp(22).toFloat()
        g.setColor(fondoFilaOff)
        g.setStroke(dp(1), bordeFilaOff)
        row.background = g

        val tvTitulo = TextView(this)
        tvTitulo.text = titulo
        tvTitulo.textSize = 12f
        tvTitulo.typeface = Typeface.DEFAULT_BOLD
        tvTitulo.setTextColor(Color.WHITE)
        tvTitulo.layoutParams = LinearLayout.LayoutParams(0, WRAP, 1f)

        val tvEstado = TextView(this)
        tvEstado.text = subtitulo
        tvEstado.textSize = 10f
        tvEstado.setTextColor(textoSecundario)
        val estLp = LinearLayout.LayoutParams(WRAP, WRAP)
        estLp.rightMargin = dp(8)
        tvEstado.layoutParams = estLp

        val circulo = TextView(this)
        circulo.textSize = 11f
        circulo.typeface = Typeface.DEFAULT_BOLD
        circulo.gravity = Gravity.CENTER
        val circLp = LinearLayout.LayoutParams(dp(24), dp(24))
        circulo.layoutParams = circLp
        val ind = GradientDrawable()
        ind.shape = GradientDrawable.OVAL
        ind.setColor(Color.TRANSPARENT)
        ind.setStroke(dp(1), bordeFilaOff)
        circulo.background = ind

        row.addView(tvTitulo)
        row.addView(tvEstado)
        row.addView(circulo)

        val fila = FilaSwitch(row, tvEstado, circulo)
        row.setOnClickListener { onClick() }
        return fila
    }

    private fun crearPanel() {
        val dm = DisplayMetrics()
        @Suppress("DEPRECATION")
        wm.defaultDisplay.getMetrics(dm)

        panel = LinearLayout(this)
        panel.orientation = LinearLayout.VERTICAL
        panel.setPadding(dp(8), dp(8), dp(10), dp(10))
        val fondo = GradientDrawable()
        fondo.cornerRadius = dp(24).toFloat()
        fondo.setColor(fondoPanel)
        fondo.setStroke(dp(1), bordePanel)
        panel.background = fondo

        // Fila superior compacta: telemetría + cerrar
        val topBar = LinearLayout(this)
        topBar.orientation = LinearLayout.HORIZONTAL
        topBar.gravity = Gravity.CENTER_VERTICAL
        topBar.setPadding(dp(6), dp(2), dp(4), dp(6))
        topBar.layoutParams = LinearLayout.LayoutParams(MATCH, WRAP)

        fun hacerPill(texto: String): TextView {
            val tv = TextView(this)
            tv.text = texto
            tv.textSize = 10f
            tv.typeface = Typeface.MONOSPACE
            tv.setTextColor(Color.WHITE)
            tv.setPadding(dp(8), dp(3), dp(8), dp(3))
            val pill = GradientDrawable()
            pill.cornerRadius = dp(12).toFloat()
            pill.setColor(fondoSidebar)
            pill.setStroke(dp(1), bordeFilaOff)
            tv.background = pill
            val lp = LinearLayout.LayoutParams(WRAP, WRAP)
            lp.rightMargin = dp(5)
            tv.layoutParams = lp
            return tv
        }

        chipFps = hacerPill("-- FPS")
        chipRam = hacerPill("--% RAM")
        chipTemp = hacerPill("--°C")

        val espaciador = View(this)
        espaciador.layoutParams = LinearLayout.LayoutParams(0, 1, 1f)

        val btnCerrar = TextView(this)
        btnCerrar.text = "✕"
        btnCerrar.textSize = 14f
        btnCerrar.typeface = Typeface.DEFAULT_BOLD
        btnCerrar.setTextColor(Color.WHITE)
        btnCerrar.gravity = Gravity.CENTER
        val closeLp = LinearLayout.LayoutParams(dp(26), dp(26))
        btnCerrar.layoutParams = closeLp
        val closeBg = GradientDrawable()
        closeBg.shape = GradientDrawable.OVAL
        closeBg.setColor(fondoSidebar)
        closeBg.setStroke(dp(1), bordeFilaOff)
        btnCerrar.background = closeBg
        btnCerrar.setOnClickListener { cerrarPanel() }

        topBar.addView(chipFps)
        topBar.addView(chipRam)
        topBar.addView(chipTemp)
        topBar.addView(espaciador)
        topBar.addView(btnCerrar)
        panel.addView(topBar)

        // Cuerpo principal: barra lateral izquierda de íconos + contenido desplazable
        val body = LinearLayout(this)
        body.orientation = LinearLayout.HORIZONTAL
        body.layoutParams = LinearLayout.LayoutParams(MATCH, dp(265))

        val sidebar = LinearLayout(this)
        sidebar.orientation = LinearLayout.VERTICAL
        sidebar.gravity = Gravity.CENTER_HORIZONTAL
        sidebar.setPadding(dp(4), dp(6), dp(4), dp(6))
        val sideLp = LinearLayout.LayoutParams(dp(46), MATCH)
        sideLp.rightMargin = dp(6)
        sidebar.layoutParams = sideLp
        val sideBg = GradientDrawable()
        sideBg.cornerRadius = dp(20).toFloat()
        sideBg.setColor(fondoSidebar)
        sideBg.setStroke(dp(1), bordeFilaOff)
        sidebar.background = sideBg

        val iconos = listOf("◉", "⌖", "❖", "⚙", "⚡")
        botonesSidebar.clear()
        iconosSidebar.clear()
        for (i in iconos.indices) {
            val item = LinearLayout(this)
            item.gravity = Gravity.CENTER
            val itemLp = LinearLayout.LayoutParams(dp(36), dp(36))
            itemLp.setMargins(0, dp(3), 0, dp(3))
            item.layoutParams = itemLp

            val tvIcon = TextView(this)
            tvIcon.text = iconos[i]
            tvIcon.textSize = 15f
            tvIcon.gravity = Gravity.CENTER
            tvIcon.setTextColor(textoSecundario)

            item.addView(tvIcon)
            item.setOnClickListener { seleccionarPestana(i) }
            botonesSidebar.add(item)
            iconosSidebar.add(tvIcon)
            sidebar.addView(item)
        }
        body.addView(sidebar)

        val scroll = ScrollView(this)
        scroll.layoutParams = LinearLayout.LayoutParams(0, MATCH, 1f)

        val contenedor = LinearLayout(this)
        contenedor.orientation = LinearLayout.VERTICAL
        contenedor.layoutParams = LinearLayout.LayoutParams(MATCH, WRAP)

        // --- Pestaña 0: MODOS & PANTALLA ---
        tabModosHud = LinearLayout(this)
        tabModosHud.orientation = LinearLayout.VERTICAL
        tabModosHud.layoutParams = LinearLayout.LayoutParams(MATCH, WRAP)

        tabModosHud.addView(crearSeccionTitulo("MODOS"))
        filaModoLow = crearFila(nombresModo[0], "") { aplicarModo(0) }
        filaModoBal = crearFila(nombresModo[1], "") { aplicarModo(1) }
        filaModoPerf = crearFila(nombresModo[2], "") { aplicarModo(2) }
        filaModoExt = crearFila(nombresModo[3], "") { aplicarModo(3) }
        tabModosHud.addView(filaModoLow.vista)
        tabModosHud.addView(filaModoBal.vista)
        tabModosHud.addView(filaModoPerf.vista)
        tabModosHud.addView(filaModoExt.vista)
        pintarModos(prefs.getInt("modo", 1).coerceIn(0, 3))

        tabModosHud.addView(crearSeccionTitulo("PANTALLA"))
        filaHud = crearFila("HUD TELEMETRÍA", if (hudActivo) "ON" else "OFF") { alternarHud() }
        filaStretch = crearFila("STRETCH", if (pantallaEstirada) "ON" else "OFF") {
            aplicarEstirado(!pantallaEstirada)
        }
        marcarFila(filaHud, hudActivo, if (hudActivo) "ON" else "OFF")
        marcarFila(filaStretch, pantallaEstirada, if (pantallaEstirada) "ON" else "OFF")
        tabModosHud.addView(filaHud.vista)
        tabModosHud.addView(filaStretch.vista)
        contenedor.addView(tabModosHud)

        // --- Pestaña 1: MIRA ---
        tabMira = LinearLayout(this)
        tabMira.orientation = LinearLayout.VERTICAL
        tabMira.layoutParams = LinearLayout.LayoutParams(MATCH, WRAP)

        tabMira.addView(crearSeccionTitulo("MIRA"))
        filaMiraOn = crearFila("MIRA EN PANTALLA", if (miraVisible) "ON" else "OFF") {
            mostrarMira(!miraVisible)
            marcarFila(filaMiraOn, miraVisible, if (miraVisible) "ON" else "OFF")
        }
        filaMiraDiseno = crearFila("DISEÑO", "#${mira.diseno + 1}") {
            mira.diseno = (mira.diseno + 1) % 4
            prefs.edit().putInt("mira_diseno", mira.diseno).apply()
            mira.invalidate()
            marcarFila(filaMiraDiseno, miraVisible, "#${mira.diseno + 1}")
        }
        filaMiraColor = crearFila("COLOR", nombreColor()) {
            mira.colorIndice = (mira.colorIndice + 1) % MiraView.COLORES_NOMBRES.size
            prefs.edit().putInt("mira_color", mira.colorIndice).apply()
            mira.invalidate()
            marcarFila(filaMiraColor, miraVisible, nombreColor())
        }
        marcarFila(filaMiraOn, miraVisible, if (miraVisible) "ON" else "OFF")
        marcarFila(filaMiraDiseno, miraVisible, "#${mira.diseno + 1}")
        marcarFila(filaMiraColor, miraVisible, nombreColor())

        tabMira.addView(filaMiraOn.vista)
        tabMira.addView(filaMiraDiseno.vista)
        tabMira.addView(filaMiraColor.vista)

        val lblTamMira = crearSeccionTitulo("TAMAÑO MIRA (${prefs.getInt("mira_tam", 80)} dp)")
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

        tabMacro.addView(crearSeccionTitulo("MACRO"))
        filaMacroOn = crearFila("MACRO", if (macroActiva) "ON" else "OFF") {
            macroActiva = !macroActiva
            mostrarBolitaMacro(macroActiva)
            marcarFila(filaMacroOn, macroActiva, if (macroActiva) "ON" else "OFF")
            actualizarBotonIndependienteBolita()
        }
        filaBolitaCtrl = crearFila("BOLITA", "OFF") {
            if (!macroActiva) {
                aviso("Activá MACRO primero")
                return@crearFila
            }
            if (!macroVisible) {
                mostrarBolitaMacro(true)
                aplicarBloqueoMacro(false)
            } else {
                aplicarBloqueoMacro(!macroBloqueada)
            }
        }
        filaMacroColor = crearFila("COLOR BOLITA", colorMacroActual().nombre) {
            val siguiente = (prefs.getInt("macro_color", 0) + 1) % coloresMacro.size
            prefs.edit().putInt("macro_color", siguiente).apply()
            aplicarEstiloBolitaMacro()
            marcarFila(filaMacroColor, macroActiva, colorMacroActual().nombre)
        }
        marcarFila(filaMacroOn, macroActiva, if (macroActiva) "ON" else "OFF")
        marcarFila(filaMacroColor, macroActiva, colorMacroActual().nombre)
        actualizarBotonIndependienteBolita()

        tabMacro.addView(filaMacroOn.vista)
        tabMacro.addView(filaBolitaCtrl.vista)
        tabMacro.addView(filaMacroColor.vista)

        val lblTamMacro = crearSeccionTitulo("TAMAÑO BOLITA (${prefs.getInt("macro_tam", 72)} dp)")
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

        tabOptimizar.addView(crearSeccionTitulo("OPTIMIZAR"))
        filaRam = crearFila("LIMPIAR RAM", "EJECUTAR") {
            segundoPlano {
                Herramientas.limpiarRam()
                aviso("RAM optimizada")
            }
        }
        filaDnd = crearFila("NO MOLESTAR", "OFF") {
            val dnd = Herramientas.opciones.first { it.id == "dnd" }
            val nuevo = filaDnd.estado.text.toString() != "ON"
            segundoPlano {
                Herramientas.poner(this, dnd, nuevo)
                ui.post { marcarFila(filaDnd, nuevo, if (nuevo) "ON" else "OFF") }
            }
        }
        filaTouch = crearFila("TOQUES", "OFF") {
            val nuevo = filaTouch.estado.text.toString() != "ON"
            segundoPlano {
                Herramientas.poner(this, opTouch, nuevo)
                ui.post { marcarFila(filaTouch, nuevo, if (nuevo) "ON" else "OFF") }
            }
        }
        marcarFila(filaRam, false, "EJECUTAR")
        marcarFila(filaDnd, false, "OFF")
        marcarFila(filaTouch, false, "OFF")

        tabOptimizar.addView(filaRam.vista)
        tabOptimizar.addView(filaDnd.vista)
        tabOptimizar.addView(filaTouch.vista)
        contenedor.addView(tabOptimizar)

        // --- Pestaña 4: RÁPIDO ---
        tabRapido = LinearLayout(this)
        tabRapido.orientation = LinearLayout.VERTICAL
        tabRapido.layoutParams = LinearLayout.LayoutParams(MATCH, WRAP)

        tabRapido.addView(crearSeccionTitulo("ACCESO RÁPIDO"))
        filaPerfil = crearFila("PERFIL JUEGO", nombrePerfil()) {
            val actual = Herramientas.juego(this)
            val sig = if (actual == Herramientas.FF_MAX) Herramientas.FF_NORMAL else Herramientas.FF_MAX
            Herramientas.elegirJuego(this, sig)
            marcarFila(filaPerfil, true, nombrePerfil())
            aviso("Perfil cambiado a ${nombrePerfil()}")
        }
        filaPing = crearFila("PING", "--") {
            segundoPlano {
                val p = medirPing()
                if (p >= 0) ultimoPing = p
                ui.post {
                    filaPing.estado.text = if (ultimoPing >= 0) "${ultimoPing}ms" else "ERR"
                }
            }
        }
        filaBateria = crearFila("BATERÍA", "VER") { resumenBateria() }
        filaBrillo = crearFila("BRILLO AUTO", "OFF") {
            val nuevo = filaBrillo.estado.text.toString() != "ON"
            segundoPlano {
                Herramientas.sh(
                    if (nuevo) "settings put system screen_brightness_mode 1"
                    else "settings put system screen_brightness_mode 0"
                )
                ui.post { marcarFila(filaBrillo, nuevo, if (nuevo) "ON" else "OFF") }
            }
        }

        val msInicial = obtenerFreezeMs()
        filaFreezeUdp = crearFila("FREEZE (UDP)", "OFF") { alternarFreezeUdp() }
        marcarFila(filaPerfil, true, nombrePerfil())
        marcarFila(filaPing, false, "--")
        marcarFila(filaBateria, false, "VER")
        marcarFila(filaBrillo, false, "OFF")
        marcarFila(filaFreezeUdp, false, "OFF")

        tabRapido.addView(filaPerfil.vista)
        tabRapido.addView(filaPing.vista)
        tabRapido.addView(filaBateria.vista)
        tabRapido.addView(filaBrillo.vista)
        tabRapido.addView(filaFreezeUdp.vista)

        lblFreezeMs = crearSeccionTitulo("TIEMPO FREEZE UDP ($msInicial ms)")
        tabRapido.addView(lblFreezeMs)

        val seekFreeze = SeekBar(this)
        seekFreeze.max = 9900
        seekFreeze.progress = (msInicial - 100).coerceIn(0, 9900)
        seekFreeze.progressTintList = ColorStateList.valueOf(cian)
        seekFreeze.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                val ms = ((progress + 100) / 100) * 100
                guardarFreezeMs(ms)
                lblFreezeMs.text = "TIEMPO FREEZE UDP ($ms ms)"
                if (freezeUdpActivo) {
                    marcarFila(filaFreezeUdp, true, "UDP ${ms}ms")
                }
            }
            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {}
        })
        tabRapido.addView(seekFreeze)
        contenedor.addView(tabRapido)

        scroll.addView(contenedor)
        body.addView(scroll)
        panel.addView(body)

        val anchoPanel = (dm.widthPixels * 0.88f).toInt().coerceAtLeast(dp(270))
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
