package com.example.live

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.ScrimVaultApp
import com.example.data.DynamicIslandSettings
import com.example.data.IslandPreset
import com.example.data.LiveSessionState
import com.example.data.ScoringConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlin.math.abs

class DynamicIslandOverlayService : Service() {

    private var windowManager: WindowManager? = null
    private var rootContainer: LinearLayout? = null
    private var collapsedView: LinearLayout? = null
    private var expandedView: LinearLayout? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var isExpanded = false
    private var isDragging = false
    private var lastTapMillis = 0L
    private var lastWidthDp = -1f
    private var lastHeightDp = -1f
    private var lastCornerDp = -1f
    private var lastParamsX = Int.MIN_VALUE
    private var lastParamsY = Int.MIN_VALUE
    private var lastOpacity = -1f
    private var lastScheduledHideUntil = 0L
    private var cachedLogoBitmap: Bitmap? = null

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var observerJob: Job? = null
    private var autoHideJob: Job? = null

    private var pillStatusDot: View? = null
    private var pillLabelText: TextView? = null
    private var expTitleText: TextView? = null
    private var expSubtitleText: TextView? = null
    private var expRankValue: TextView? = null
    private var expKillsValue: TextView? = null
    private var expMapBtn: TextView? = null
    private var expCalcText: TextView? = null
    private var expSaveBtn: TextView? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
        cachedLogoBitmap = runCatching {
            BitmapFactory.decodeResource(resources, com.example.R.drawable.ff_scrimlog_logo)
        }.getOrNull()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }

        val notif = buildMinimalNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(NOTIFICATION_ID, notif)
        }

        val app = application as ScrimVaultApp
        if (rootContainer == null) {
            attachOverlay(app)
        }

        if (observerJob == null) {
            observerJob = serviceScope.launch {
                combine(
                    app.repository.liveSession,
                    app.repository.settings
                ) { live, settings -> Triple(live, settings.islandSettings, settings.scoring) }
                    .distinctUntilChanged()
                    .collect { (live, islandSettings, scoring) ->
                        renderState(live, islandSettings, scoring)
                        scheduleAutoHideIfNeeded(live.islandHiddenUntilMillis)
                    }
            }
        }

        return START_STICKY
    }

    private fun scheduleAutoHideIfNeeded(hideUntilMillis: Long) {
        if (hideUntilMillis == lastScheduledHideUntil) return
        lastScheduledHideUntil = hideUntilMillis
        autoHideJob?.cancel()
        val remaining = hideUntilMillis - System.currentTimeMillis()
        if (remaining > 0L) {
            rootContainer?.visibility = View.GONE
            autoHideJob = serviceScope.launch {
                delay(remaining)
                rootContainer?.visibility = View.VISIBLE
            }
        } else {
            rootContainer?.visibility = View.VISIBLE
        }
    }

    override fun onDestroy() {
        observerJob?.cancel()
        autoHideJob?.cancel()
        serviceScope.cancel()
        runCatching {
            rootContainer?.let { windowManager?.removeView(it) }
        }
        rootContainer = null
        cachedLogoBitmap?.recycle()
        cachedLogoBitmap = null
        (application as ScrimVaultApp).repository.setIslandActiveFlag(false)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Dynamic Island Overlay",
                NotificationManager.IMPORTANCE_MIN
            ).apply {
                description = "Floating live pill overlay for Free Fire scrims"
                setShowBadge(false)
            }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun buildMinimalNotification(): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .setLargeIcon(cachedLogoBitmap)
            .setContentTitle("FF ScrimLog Pill Active")
            .setContentText("Tap pill near camera cutout to quick-log")
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setOngoing(true)
            .build()
    }

    private fun dp(value: Float): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value,
            resources.displayMetrics
        ).toInt()
    }

    private fun attachOverlay(app: ScrimVaultApp) {
        windowManager = getSystemService(WindowManager::class.java)
        val islandCfg = app.repository.settings.value.islandSettings

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            clipToPadding = false
        }

        // ---- Collapsed Pill ----
        val pill = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(12f), dp(4f), dp(12f), dp(4f))
            minimumWidth = dp(islandCfg.pillWidthDp)
            minimumHeight = dp(islandCfg.pillHeightDp)
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(islandCfg.cornerRadiusDp).toFloat()
                setColor(Color.parseColor("#0F0E0D"))
                setStroke(dp(1f), Color.parseColor("#3D352E"))
            }
            elevation = dp(8f).toFloat()
        }

        val logoView = android.widget.ImageView(this).apply {
            val size = dp(16f)
            layoutParams = LinearLayout.LayoutParams(size, size).apply {
                marginEnd = dp(6f)
            }
            setImageResource(com.example.R.drawable.ff_scrimlog_logo)
            scaleType = android.widget.ImageView.ScaleType.FIT_CENTER
            clipToOutline = true
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#F2E5D2"))
            }
        }
        val label = TextView(this).apply {
            text = "LIVE • M1 • 0 pts"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            typeface = Typeface.DEFAULT_BOLD
            isSingleLine = true
        }
        pill.addView(logoView)
        pill.addView(label)

        // ---- Expanded Material 3 Floating Card ----
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            setPadding(dp(14f), dp(12f), dp(14f), dp(12f))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(24f).toFloat()
                setColor(Color.parseColor("#181512"))
                setStroke(dp(1f), Color.parseColor("#473C33"))
            }
            elevation = dp(12f).toFloat()
            layoutParams = LinearLayout.LayoutParams(dp(278f), LinearLayout.LayoutParams.WRAP_CONTENT)
        }

        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val titleCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val titleTv = TextView(this).apply {
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            typeface = Typeface.DEFAULT_BOLD
            isSingleLine = true
        }
        val subTv = TextView(this).apply {
            setTextColor(Color.parseColor("#FFB74D"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            isSingleLine = true
        }
        titleCol.addView(titleTv)
        titleCol.addView(subTv)

        val collapseBtn = makeMiniChip("Hide", "#2A2521", "#E0DAD4") {
            isExpanded = false
            collapsedView?.visibility = View.VISIBLE
            expandedView?.visibility = View.GONE
        }
        headerRow.addView(titleCol)
        headerRow.addView(collapseBtn)
        card.addView(headerRow)

        // Steppers row: Rank & Kills
        val controlsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(10f), 0, dp(6f))
        }

        val rankLabelVal = TextView(this).apply {
            text = "#1"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            minWidth = dp(34f)
        }
        controlsRow.addView(buildStepperGroup("Rank", rankLabelVal,
            onMinus = { app.repository.updateDraftRank(-1) },
            onPlus = { app.repository.updateDraftRank(1) }
        ))

        val spacer = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(10f), dp(1f))
        }
        controlsRow.addView(spacer)

        val killsLabelVal = TextView(this).apply {
            text = "0"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            minWidth = dp(30f)
        }
        controlsRow.addView(buildStepperGroup("Kills", killsLabelVal,
            onMinus = { app.repository.updateDraftKills(-1) },
            onPlus = { app.repository.updateDraftKills(1) }
        ))
        card.addView(controlsRow)

        // Map & Calculated Points Row
        val metaRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(2f), 0, dp(8f))
        }
        val mapChip = makeMiniChip("Bermuda", "#2A2521", "#FFCC80") {
            app.repository.cycleDraftMap()
        }
        val calcTv = TextView(this).apply {
            setTextColor(Color.parseColor("#80CBC4"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.END
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        metaRow.addView(mapChip)
        metaRow.addView(calcTv)
        card.addView(metaRow)

        // Bottom Action Row
        val bottomRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val saveBtn = makeMiniChip("Save Match", "#FF6D00", "#14100C") { v ->
            v.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
            serviceScope.launch {
                app.repository.saveDraftMatchFromLiveControl()
                delay(280L)
                isExpanded = false
                collapsedView?.visibility = View.VISIBLE
                expandedView?.visibility = View.GONE
            }
        }.apply {
            layoutParams = LinearLayout.LayoutParams(0, dp(36f), 1f).apply { marginEnd = dp(6f) }
        }
        val openBtn = makeMiniChip("App", "#2A2521", "#FFFFFF") {
            val openIntent = Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(LiveSessionCoordinator.EXTRA_LOBBY_ID, app.repository.liveSession.value.activeLobbyId)
            }
            startActivity(openIntent)
            isExpanded = false
            collapsedView?.visibility = View.VISIBLE
            expandedView?.visibility = View.GONE
        }.apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(36f)).apply { marginEnd = dp(6f) }
        }
        val endBtn = makeMiniChip("×", "#3B2323", "#FF8A80") {
            LiveSessionCoordinator.stopAll(this)
        }.apply {
            layoutParams = LinearLayout.LayoutParams(dp(36f), dp(36f))
        }
        bottomRow.addView(saveBtn)
        bottomRow.addView(openBtn)
        bottomRow.addView(endBtn)
        card.addView(bottomRow)

        root.addView(pill)
        root.addView(card)

        // WindowManager layout params
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val dm = resources.displayMetrics
        val initHalfScreen = (dm.widthPixels / 2) - (dp(islandCfg.pillWidthDp) / 2)
        val initMaxX = initHalfScreen.coerceAtLeast(0)
        val initMaxY = (dm.heightPixels - dp(islandCfg.pillHeightDp) - dp(24f)).coerceAtLeast(0)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            x = dp(islandCfg.offsetX).coerceIn(-initMaxX, initMaxX)
            y = dp(islandCfg.offsetY).coerceIn(0, initMaxY)
        }
        lastParamsX = params.x
        lastParamsY = params.y

        // Drag / Tap / Double-Tap gesture listener on collapsed pill
        var startX = 0
        var startY = 0
        var touchX = 0f
        var touchY = 0f
        var moved = false
        pill.setOnTouchListener { view, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    startX = params.x
                    startY = params.y
                    touchX = event.rawX
                    touchY = event.rawY
                    moved = false
                    isDragging = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - touchX).toInt()
                    val dy = (event.rawY - touchY).toInt()
                    if (abs(dx) > dp(4f) || abs(dy) > dp(4f)) {
                        moved = true
                        isDragging = true
                        val metrics = resources.displayMetrics
                        val curMaxX = ((metrics.widthPixels - pill.width.coerceAtLeast(dp(80f))) / 2).coerceAtLeast(0)
                        val curMaxY = (metrics.heightPixels - pill.height.coerceAtLeast(dp(28f)) - dp(12f)).coerceAtLeast(0)
                        val nextX = (startX + dx).coerceIn(-curMaxX, curMaxX)
                        val nextY = (startY + dy).coerceIn(0, curMaxY)
                        if (nextX != params.x || nextY != params.y) {
                            params.x = nextX
                            params.y = nextY
                            lastParamsX = nextX
                            lastParamsY = nextY
                            if (root.isAttachedToWindow) {
                                runCatching { windowManager?.updateViewLayout(root, params) }
                            }
                        }
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (moved) {
                        val density = resources.displayMetrics.density.coerceAtLeast(1f)
                        val savedOffsetX = (params.x / density).coerceIn(-160f, 160f)
                        val savedOffsetY = (params.y / density).coerceIn(0f, 200f)
                        val updatedIsland = app.repository.settings.value.islandSettings.copy(
                            preset = IslandPreset.CUSTOM,
                            offsetX = savedOffsetX,
                            offsetY = savedOffsetY
                        )
                        app.repository.updateIslandSettingsLive(updatedIsland)
                        serviceScope.launch {
                            app.repository.commitIslandSettings(updatedIsland)
                        }
                        isDragging = false
                    } else if (event.action == MotionEvent.ACTION_UP) {
                        val now = SystemClock.uptimeMillis()
                        if (now - lastTapMillis < 300L) {
                            // Double-tap temporarily hides pill for 60 seconds
                            app.repository.temporarilyHideIsland(60)
                            root.visibility = View.GONE
                            lastTapMillis = 0L
                        } else {
                            lastTapMillis = now
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            isExpanded = true
                            pill.visibility = View.GONE
                            card.visibility = View.VISIBLE
                        }
                    }
                    true
                }
                else -> false
            }
        }

        rootContainer = root
        collapsedView = pill
        expandedView = card
        layoutParams = params
        pillStatusDot = null
        pillLabelText = label
        expTitleText = titleTv
        expSubtitleText = subTv
        expRankValue = rankLabelVal
        expKillsValue = killsLabelVal
        expMapBtn = mapChip
        expCalcText = calcTv
        expSaveBtn = saveBtn

        runCatching { windowManager?.addView(root, params) }
    }

    private fun buildStepperGroup(
        title: String,
        valueTv: TextView,
        onMinus: () -> Unit,
        onPlus: () -> Unit
    ): LinearLayout {
        val group = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(6f), dp(4f), dp(6f), dp(4f))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(14f).toFloat()
                setColor(Color.parseColor("#24201C"))
            }
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val titleTv = TextView(this).apply {
            text = title
            setTextColor(Color.parseColor("#B5AEA7"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
            setPadding(dp(2f), 0, dp(4f), 0)
        }
        val minusBtn = TextView(this).apply {
            text = "−"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            minWidth = dp(26f)
            minHeight = dp(28f)
            setOnClickListener {
                it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                onMinus()
            }
        }
        val plusBtn = TextView(this).apply {
            text = "+"
            setTextColor(Color.parseColor("#FFB74D"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            minWidth = dp(26f)
            minHeight = dp(28f)
            setOnClickListener {
                it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                onPlus()
            }
        }
        group.addView(titleTv)
        group.addView(minusBtn)
        group.addView(valueTv)
        group.addView(plusBtn)
        return group
    }

    private fun makeMiniChip(
        text: String,
        bgHex: String,
        fgHex: String,
        onClick: (View) -> Unit
    ): TextView {
        return TextView(this).apply {
            this.text = text
            setTextColor(Color.parseColor(fgHex))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(dp(10f), dp(6f), dp(10f), dp(6f))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(16f).toFloat()
                setColor(Color.parseColor(bgHex))
            }
            setOnClickListener(onClick)
        }
    }

    private fun renderState(
        live: LiveSessionState,
        cfg: DynamicIslandSettings,
        scoring: ScoringConfig
    ) {
        val root = rootContainer ?: return
        val params = layoutParams ?: return
        val pill = collapsedView ?: return

        val shortTime = live.activeTimeLabel.replace(" ", "").take(5).ifBlank { "LIVE" }
        val nextMatch = live.matchCount + 1
        pillLabelText?.text = "$shortTime • M$nextMatch • ${live.totalPoints} pts"
        expTitleText?.text = live.activeLobbyName.ifBlank { "Live Scrim Lobby" }
        expSubtitleText?.text = "${live.activeTeamName.ifBlank { "Team" }} • Total ${live.totalPoints} pts (${live.totalKills}K)"
        expRankValue?.text = "#${live.draftRank}"
        expKillsValue?.text = "${live.draftKills}"
        expMapBtn?.text = live.draftMap
        val draftPts = live.draftCustomTotalOverride ?: scoring.totalPoints(live.draftRank, live.draftKills)
        expCalcText?.text = "+$draftPts pts"
        expSaveBtn?.text = "Save M$nextMatch"

        if (lastWidthDp != cfg.pillWidthDp || lastHeightDp != cfg.pillHeightDp) {
            lastWidthDp = cfg.pillWidthDp
            lastHeightDp = cfg.pillHeightDp
            pill.minimumWidth = dp(cfg.pillWidthDp.coerceIn(100f, 320f))
            pill.minimumHeight = dp(cfg.pillHeightDp.coerceIn(24f, 64f))
            pill.requestLayout()
        }
        val targetAlpha = if (cfg.autoDimInGame && !isExpanded) {
            (cfg.opacity * 0.85f).coerceIn(0.45f, 1f)
        } else {
            cfg.opacity.coerceIn(0.4f, 1f)
        }
        if (abs(targetAlpha - lastOpacity) > 0.005f) {
            lastOpacity = targetAlpha
            pill.alpha = targetAlpha
        }
        if (lastCornerDp != cfg.cornerRadiusDp) {
            lastCornerDp = cfg.cornerRadiusDp
            (pill.background as? GradientDrawable)?.cornerRadius = dp(cfg.cornerRadiusDp.coerceIn(8f, 32f)).toFloat()
        }

        if (!isDragging) {
            val metrics = resources.displayMetrics
            val safePillW = dp(cfg.pillWidthDp.coerceIn(100f, 320f))
            val safePillH = dp(cfg.pillHeightDp.coerceIn(24f, 64f))
            val maxX = ((metrics.widthPixels - safePillW) / 2).coerceAtLeast(0)
            val maxY = (metrics.heightPixels - safePillH - dp(12f)).coerceAtLeast(0)
            val nextX = dp(cfg.offsetX).coerceIn(-maxX, maxX)
            val nextY = dp(cfg.offsetY).coerceIn(0, maxY)
            if (nextX != lastParamsX || nextY != lastParamsY) {
                params.x = nextX
                params.y = nextY
                lastParamsX = nextX
                lastParamsY = nextY
                if (root.isAttachedToWindow) {
                    runCatching { windowManager?.updateViewLayout(root, params) }
                }
            }
        }
    }

    companion object {
        const val CHANNEL_ID = "scrimvault_dynamic_island"
        const val NOTIFICATION_ID = 4102
    }
}
