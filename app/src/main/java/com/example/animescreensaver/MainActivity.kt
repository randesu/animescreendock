package com.example.animescreensaver

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.graphics.Color
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.widget.*
import com.example.animescreensaver.notifications.NotificationItem
import com.example.animescreensaver.notifications.NotificationStore
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {

    private lateinit var root: FrameLayout
    private lateinit var background: ImageView
    private lateinit var clock: TextView
    private lateinit var date: TextView
    private lateinit var notificationScroll: ScrollView
    private lateinit var notificationLayer: LinearLayout
    private lateinit var settingsPanel: LinearLayout
    private lateinit var weatherText: TextView
    private lateinit var deviceText: TextView
    private val executor = java.util.concurrent.Executors.newSingleThreadExecutor()

    private val pickerRequest = 1001
    private val prefs by lazy { getSharedPreferences("screen_saver", MODE_PRIVATE) }

    private val notificationReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            refreshNotificationCards()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE

        buildUi()
        loadBackground()
        updateClock()
        updateDeviceStatus()
        refreshWeather()
        registerNotificationReceiver()
        refreshNotificationCards()
        hideSystemBarsSafely()
    }

    private fun hideSystemBarsSafely() {
        try {
            if (Build.VERSION.SDK_INT >= 30) {
                window.insetsController?.let {
                    it.hide(WindowInsets.Type.statusBars() or WindowInsets.Type.navigationBars())
                    it.systemBarsBehavior =
                        WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                }
            }
        } catch (_: Exception) {}
    }

    private fun registerNotificationReceiver() {
        val filter = IntentFilter(NotificationStore.action())
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(notificationReceiver, filter, RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            registerReceiver(notificationReceiver, filter)
        }
    }

    private fun buildUi() {
        root = FrameLayout(this)

        background = ImageView(this).apply {
            setBackgroundColor(Color.rgb(24, 24, 28))
            scaleType = ImageView.ScaleType.CENTER_CROP
        }
        root.addView(background, FrameLayout.LayoutParams(-1, -1))

        root.addView(
            View(this).apply { setBackgroundColor(0x22000000) },
            FrameLayout.LayoutParams(-1, -1)
        )

        val info = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(36, 24, 36, 24)
        }

        clock = TextView(this).apply {
            textSize = prefs.getFloat("clock_size", 60f)
            setTextColor(Color.WHITE)
            letterSpacing = -0.025f
            setShadowLayer(10f, 0f, 2f, 0x99000000.toInt())
        }

        date = TextView(this).apply {
            textSize = 16f
            setTextColor(0xE6FFFFFF.toInt())
            setPadding(2, dp(5), 0, 0)
            setShadowLayer(6f, 0f, 2f, 0x99000000.toInt())
            visibility = if (prefs.getBoolean("show_date", true)) View.VISIBLE else View.GONE
        }

        info.addView(clock)
        info.addView(date)

        root.addView(info, FrameLayout.LayoutParams(-2, -2).apply {
            gravity = Gravity.TOP or Gravity.START
        })

        // Center notification stack with scrolling.
        notificationLayer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
        }

        notificationScroll = ScrollView(this).apply {
            isFillViewport = false
            overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
            addView(notificationLayer, FrameLayout.LayoutParams(-1, -2))
        }

        // Keep notifications to the right of the clock and anchor the stack at the top.
        // The bottom margin leaves room for the status pills while keeping new cards on-screen.
        root.addView(notificationScroll, FrameLayout.LayoutParams(-1, -1).apply {
            gravity = Gravity.TOP
            setMargins(dp(180), dp(16), dp(180), dp(150))
        })
        val statusContainer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.BOTTOM
        }

        weatherText = TextView(this).apply {
            text = "☁ Weather"
            textSize = 14f
            setTextColor(Color.WHITE)
            setPadding(dp(16), dp(9), dp(16), dp(9))
            background = glassBackground(0x331A1A1A.toInt(), dp(24).toFloat())
        }
        statusContainer.addView(weatherText)

        deviceText = TextView(this).apply {
            text = "🔋 --%  •  📶"
            textSize = 14f
            setTextColor(Color.WHITE)
            setPadding(dp(16), dp(9), dp(16), dp(9))
            background = glassBackground(0xB31A1A1A.toInt(), dp(24).toFloat())
        }
        statusContainer.addView(deviceText, LinearLayout.LayoutParams(-2, -2).apply {
            setMargins(16, 0, 0, 0)
        })

        root.addView(statusContainer, FrameLayout.LayoutParams(-2, -2).apply {
            gravity = Gravity.BOTTOM or Gravity.START
            setMargins(dp(22), 0, 0, dp(22))
        })
        statusContainer.post {
            applyBackdropBlur(weatherText, 8)
            applyBackdropBlur(deviceText, 8)
        }

        buildSettingsButton()
        buildSettingsPanel()
        setContentView(root)
    }

    private fun buildSettingsButton() {
        val settingsButton = TextView(this).apply {
            text = "⚙"
            textSize = 22f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            background = glassBackground(0x331A1A1A.toInt(), dp(28).toFloat())
            elevation = 8f
            setOnClickListener {
                settingsPanel.visibility =
                    if (settingsPanel.visibility == View.VISIBLE) View.GONE else View.VISIBLE
                if (settingsPanel.visibility == View.VISIBLE) {
                    settingsPanel.post { applyBackdropBlur(settingsPanel, 10) }
                }
            }
        }

        root.addView(settingsButton, FrameLayout.LayoutParams(dp(56), dp(56)).apply {
            gravity = Gravity.BOTTOM or Gravity.END
            setMargins(0, 0, dp(22), dp(22))
        })
        settingsButton.post { applyBackdropBlur(settingsButton, 8) }
    }

    private fun buildSettingsPanel() {
        settingsPanel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(20), dp(22), dp(18))
            background = glassBackground(0x441A1A1A.toInt(), dp(24).toFloat())
            elevation = 14f
            visibility = View.GONE
        }

        settingsPanel.addView(TextView(this).apply {
            text = "Screen Saver Settings"
            textSize = 21f
            setTextColor(Color.WHITE)
            letterSpacing = -0.015f
            setPadding(0, 0, 0, dp(12))
        })

        addSettingsSection("APPEARANCE")
        settingsPanel.addView(settingsAction("Choose background") { chooseBackground() })
        settingsPanel.addView(TextView(this).apply {
            text = "Clock size"
            textSize = 13f
            setTextColor(0xC9FFFFFF.toInt())
            setPadding(0, dp(12), 0, 0)
        })
        settingsPanel.addView(SeekBar(this).apply {
            max = 40
            progress = (clock.textSize / resources.displayMetrics.scaledDensity - 40).toInt().coerceIn(0,40)
            progressTintList = android.content.res.ColorStateList.valueOf(0xFFC7B6E2.toInt())
            thumbTintList = android.content.res.ColorStateList.valueOf(0xFFE5D9F5.toInt())
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(b: SeekBar?, p: Int, fromUser: Boolean) {
                    clock.textSize = 40f + p
                    prefs.edit().putFloat("clock_size", 40f + p).apply()
                }
                override fun onStartTrackingTouch(b: SeekBar?) {}
                override fun onStopTrackingTouch(b: SeekBar?) {}
            })
        })
        settingsPanel.addView(Switch(this).apply {
            text = "Show date"
            textSize = 14f
            setTextColor(Color.WHITE)
            buttonTintList = android.content.res.ColorStateList.valueOf(0xFFC7B6E2.toInt())
            isChecked = prefs.getBoolean("show_date", true)
            setOnCheckedChangeListener { _, checked ->
                date.visibility = if (checked) View.VISIBLE else View.GONE
                prefs.edit().putBoolean("show_date", checked).apply()
            }
        })

        addSettingsSection("WEATHER")
        settingsPanel.addView(TextView(this).apply {
            text = "City"
            textSize = 13f
            setTextColor(0xC9FFFFFF.toInt())
            setPadding(0, dp(4), 0, dp(2))
        })
        val city = EditText(this).apply {
            hint = "Enter city"
            setSingleLine()
            textSize = 15f
            setPadding(dp(12), 0, dp(12), 0)
            setText(prefs.getString("weather_city", "Sampit"))
            setTextColor(Color.WHITE)
            setHintTextColor(0x99FFFFFF.toInt())
            background = glassBackground(0x44FFFFFF, dp(12).toFloat())
        }
        settingsPanel.addView(city, LinearLayout.LayoutParams(-1, dp(44)))
        settingsPanel.addView(settingsAction("Update weather") {
            val c = city.text.toString().trim()
            if (c.isNotEmpty()) {
                prefs.edit().putString("weather_city", c).apply()
                refreshWeather()
            }
        })

        addSettingsSection("NOTIFICATIONS")
        settingsPanel.addView(settingsAction("Notification access") { openNotificationSettings() })
        settingsPanel.addView(settingsAction("Clear notifications") {
            NotificationStore.all().forEach {
                NotificationStore.remove(this@MainActivity, it.key)
            }
            refreshNotificationCards()
        })

        settingsPanel.addView(settingsAction("Close settings") {
            settingsPanel.visibility = View.GONE
        })

        root.addView(settingsPanel, FrameLayout.LayoutParams(dp(380), -2).apply {
            gravity = Gravity.BOTTOM or Gravity.END
            setMargins(0, 0, dp(22), dp(90))
        })
    }

    private fun addSettingsSection(label: String) {
        settingsPanel.addView(TextView(this).apply {
            text = label
            textSize = 10f
            letterSpacing = 0.12f
            setTextColor(0xBFC7B6E2.toInt())
            setPadding(0, dp(10), 0, dp(5))
        })
    }

    private fun settingsAction(label: String, action: () -> Unit): TextView =
        TextView(this).apply {
            text = label
            textSize = 14f
            gravity = Gravity.CENTER_VERTICAL
            setTextColor(Color.WHITE)
            setPadding(dp(14), 0, dp(14), 0)
            background = glassBackground(0x33FFFFFF, dp(12).toFloat())
            isClickable = true
            isFocusable = true
            setOnClickListener { action() }
            layoutParams = LinearLayout.LayoutParams(-1, dp(42)).apply {
                topMargin = dp(5)
            }
        }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density + 0.5f).toInt()

    private fun glassBackground(color: Int, radius: Float): GradientDrawable =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = radius
            setStroke(dp(1), 0x35FFFFFF)
        }

    private fun roundedBackground(color: Int, radius: Float): GradientDrawable =
        glassBackground(color, radius)

    /**
     * Creates a genuine frosted-glass backdrop from the wallpaper behind a surface.
     * Work is done on a 1/6-resolution snapshot to keep the cost bounded on older devices.
     */
    private fun applyBackdropBlur(surface: View, radius: Int, cornerRadius: Float = dp(24).toFloat()) {
        if (surface.width <= 0 || surface.height <= 0 || background.width <= 0 || background.height <= 0) return
        try {
            val scale = 1f / 6f
            val sourceW = (background.width * scale).toInt().coerceAtLeast(1)
            val sourceH = (background.height * scale).toInt().coerceAtLeast(1)
            val snapshot = android.graphics.Bitmap.createBitmap(
                sourceW, sourceH, android.graphics.Bitmap.Config.ARGB_8888
            )
            val canvas = android.graphics.Canvas(snapshot)
            canvas.scale(scale, scale)
            background.draw(canvas)

            val bgPos = IntArray(2)
            val viewPos = IntArray(2)
            background.getLocationOnScreen(bgPos)
            surface.getLocationOnScreen(viewPos)
            val left = ((viewPos[0] - bgPos[0]) * scale).toInt().coerceIn(0, sourceW - 1)
            val top = ((viewPos[1] - bgPos[1]) * scale).toInt().coerceIn(0, sourceH - 1)
            val right = ((viewPos[0] - bgPos[0] + surface.width) * scale).toInt().coerceIn(left + 1, sourceW)
            val bottom = ((viewPos[1] - bgPos[1] + surface.height) * scale).toInt().coerceIn(top + 1, sourceH)
            val crop = android.graphics.Bitmap.createBitmap(snapshot, left, top, right - left, bottom - top)
            snapshot.recycle()

            val blurred = boxBlur(crop, radius.coerceIn(2, 14))
            crop.recycle()

            // Mask the blurred wallpaper to the same rounded shape as the card.
            // Without this, the rectangular bitmap can remain visible outside the glass border.
            val masked = android.graphics.Bitmap.createBitmap(
                blurred.width, blurred.height, android.graphics.Bitmap.Config.ARGB_8888
            )
            val maskCanvas = android.graphics.Canvas(masked)
            val maskPath = android.graphics.Path().apply {
                addRoundRect(
                    0f, 0f, masked.width.toFloat(), masked.height.toFloat(),
                    cornerRadius * scale, cornerRadius * scale,
                    android.graphics.Path.Direction.CW
                )
            }
            maskCanvas.save()
            maskCanvas.clipPath(maskPath)
            maskCanvas.drawBitmap(blurred, 0f, 0f, android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG))
            maskCanvas.restore()
            blurred.recycle()

            val bitmapDrawable = android.graphics.drawable.BitmapDrawable(resources, masked).apply {
                gravity = Gravity.FILL
            }
            val tint = GradientDrawable().apply {
                setColor(0x553F4655)
                setCornerRadius(cornerRadius)
                setStroke(1, 0x55FFFFFF)
            }
            surface.background = android.graphics.drawable.LayerDrawable(
                arrayOf(bitmapDrawable, tint)
            )
        } catch (_: Exception) {
            // Keep the translucent glass fallback if bitmap capture is unavailable.
        }
    }

    /** Small separable box blur suitable for the downsampled glass snapshot. */
    private fun boxBlur(source: android.graphics.Bitmap, radius: Int): android.graphics.Bitmap {
        val w = source.width
        val h = source.height
        val input = IntArray(w * h)
        source.getPixels(input, 0, w, 0, 0, w, h)
        val temp = IntArray(input.size)
        val output = IntArray(input.size)

        for (y in 0 until h) {
            for (x in 0 until w) {
                var a = 0; var r = 0; var g = 0; var b = 0; var n = 0
                for (kx in (x - radius).coerceAtLeast(0)..(x + radius).coerceAtMost(w - 1)) {
                    val c = input[y * w + kx]
                    a += c ushr 24 and 0xff; r += c ushr 16 and 0xff
                    g += c ushr 8 and 0xff; b += c and 0xff; n++
                }
                temp[y * w + x] = ((a / n) shl 24) or ((r / n) shl 16) or
                    ((g / n) shl 8) or (b / n)
            }
        }
        for (x in 0 until w) {
            for (y in 0 until h) {
                var a = 0; var r = 0; var g = 0; var b = 0; var n = 0
                for (ky in (y - radius).coerceAtLeast(0)..(y + radius).coerceAtMost(h - 1)) {
                    val c = temp[ky * w + x]
                    a += c ushr 24 and 0xff; r += c ushr 16 and 0xff
                    g += c ushr 8 and 0xff; b += c and 0xff; n++
                }
                output[y * w + x] = ((a / n) shl 24) or ((r / n) shl 16) or
                    ((g / n) shl 8) or (b / n)
            }
        }
        return android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888).also {
            it.setPixels(output, 0, w, 0, 0, w, h)
        }
    }

    private fun updateDeviceStatus() {
        val intent = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val pct = if (level >= 0) level * 100 / scale.coerceAtLeast(1) else -1
        val charging = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) in
            listOf(BatteryManager.BATTERY_STATUS_CHARGING, BatteryManager.BATTERY_STATUS_FULL)
        val wifi = try {
            val cm = getSystemService(CONNECTIVITY_SERVICE) as ConnectivityManager
            cm.getNetworkCapabilities(cm.activeNetwork)
                ?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        } catch (_: Exception) { false }
        deviceText.text = "${if (charging) "⚡" else "🔋"} ${if (pct >= 0) "$pct%" else "--%"}  •  ${if (wifi) "📶" else "⌁"}"
    }

    private fun refreshWeather() {
        val city = prefs.getString("weather_city", "Sampit") ?: "Sampit"
        weatherText.text = "☁ $city • …"
        executor.execute {
            try {
                val q = java.net.URLEncoder.encode(city, "UTF-8")
                val geo = java.net.URL("https://geocoding-api.open-meteo.com/v1/search?name=$q&count=1&language=en&format=json")
                    .openStream().bufferedReader().use { it.readText() }
                val r = org.json.JSONObject(geo).getJSONArray("results").getJSONObject(0)
                val lat=r.getDouble("latitude"); val lon=r.getDouble("longitude")
                val name=r.optString("name",city)
                val raw=java.net.URL("https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current=temperature_2m,weather_code&timezone=auto")
                    .openStream().bufferedReader().use { it.readText() }
                val c=org.json.JSONObject(raw).getJSONObject("current")
                val temp=c.getDouble("temperature_2m")
                val icon=when(c.getInt("weather_code")) {
                    0 -> "☀"; 1,2 -> "🌤"; 3 -> "☁"; 45,48 -> "🌫"
                    51,53,55,56,57 -> "🌦"; 61,63,65,66,67,80,81,82 -> "🌧"
                    71,73,75,77,85,86 -> "🌨"; 95,96,99 -> "⛈"; else -> "☁"
                }
                runOnUiThread { weatherText.text="$icon $name • ${temp.toInt()}°C" }
            } catch (_: Exception) {
                runOnUiThread { weatherText.text="☁ $city • unavailable" }
            }
        }
    }

    private fun refreshNotificationCards() {
        if (!::notificationLayer.isInitialized) return

        notificationLayer.removeAllViews()

        // Keep notifications until the user manually dismisses them.
        // Newest notification is placed at the top of the scroll stack.
        NotificationStore.all().forEach { item ->
            val card = createNotificationCard(item)
            notificationLayer.addView(card)
            card.post { applyBackdropBlur(card, 9, 28f) }
        }

        notificationScroll.post {
            notificationScroll.fullScroll(View.FOCUS_UP)
        }
    }

    private fun createNotificationCard(item: NotificationItem): View {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            // Restore the original v10 notification dimensions and spacing.
            setPadding(20, 16, 20, 16)
            background = notificationGlassBackground()
            elevation = dp(4).toFloat()
        }

        val iconView = ImageView(this).apply {
            val iconSize = 64
            layoutParams = LinearLayout.LayoutParams(iconSize, iconSize).apply {
                setMargins(0, 0, 18, 0)
            }
            scaleType = ImageView.ScaleType.FIT_CENTER
            try {
                setImageDrawable(packageManager.getApplicationIcon(item.packageName))
            } catch (_: Exception) {
                setImageResource(android.R.drawable.ic_dialog_info)
            }
        }
        card.addView(iconView)

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        content.addView(TextView(this).apply {
            text = item.appName
            textSize = 15f
            setTextColor(0xD9FFFFFF.toInt())
            maxLines = 1
        })

        if (item.title.isNotBlank()) {
            content.addView(TextView(this).apply {
                text = item.title
                textSize = 19f
                setTextColor(Color.WHITE)
                maxLines = 2
            })
        }

        if (item.text.isNotBlank()) {
            content.addView(TextView(this).apply {
                text = item.text
                textSize = 16f
                setTextColor(0xE6FFFFFF.toInt())
                maxLines = 4
            })
        }

        content.addView(TextView(this).apply {
            text = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(item.timestamp))
            textSize = 12f
            setTextColor(0xB3FFFFFF.toInt())
            setPadding(0, 2, 0, 0)
        })

        card.addView(content, LinearLayout.LayoutParams(0, -2, 1f))

        // Swipe left/right to manually dismiss; tap to open the source app.
        var downX = 0f
        var downY = 0f
        card.setOnTouchListener { view, event ->
            when (event.actionMasked) {
                android.view.MotionEvent.ACTION_DOWN -> {
                    downX = event.rawX
                    downY = event.rawY
                    true
                }
                android.view.MotionEvent.ACTION_UP -> {
                    val dx = event.rawX - downX
                    val dy = event.rawY - downY
                    if (kotlin.math.abs(dx) > 120f && kotlin.math.abs(dx) > kotlin.math.abs(dy)) {
                        NotificationStore.remove(this, item.key)
                        view.animate()
                            .translationX(if (dx > 0) 900f else -900f)
                            .alpha(0f)
                            .setDuration(180)
                            .withEndAction { refreshNotificationCards() }
                            .start()
                    } else if (kotlin.math.abs(dx) < 20f && kotlin.math.abs(dy) < 20f) {
                        openSourceApp(item.packageName)
                    }
                    true
                }
                else -> true
            }
        }

        return card.apply {
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                setMargins(0, 8, 0, 8)
            }
        }
    }

    private fun notificationGlassBackground(): GradientDrawable =
        GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(
                0x8CFFFFFF.toInt(),
                0x6BFFFFFF.toInt(),
                0x78151B27.toInt()
            )
        ).apply {
            setCornerRadius(28f)
            setStroke(1, 0x55FFFFFF)
        }

    private fun openSourceApp(packageName: String) {
        try {
            packageManager.getLaunchIntentForPackage(packageName)?.let {
                startActivity(it)
            } ?: Toast.makeText(this, "Unable to open app", Toast.LENGTH_SHORT).show()
        } catch (_: Exception) {
            Toast.makeText(this, "Unable to open app", Toast.LENGTH_SHORT).show()
        }
    }

    private fun chooseBackground() {
        try {
            startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                type = "image/*"
                addCategory(Intent.CATEGORY_OPENABLE)
                addFlags(
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or
                        Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
                )
            }, pickerRequest)
        } catch (_: Exception) {
            Toast.makeText(this, "Unable to open image picker", Toast.LENGTH_SHORT).show()
        }
    }

    private fun openNotificationSettings() {
        try {
            startActivity(Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS"))
        } catch (_: Exception) {
            startActivity(Intent(Settings.ACTION_SETTINGS))
        }
    }

    @Deprecated("Compatibility callback")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == pickerRequest && resultCode == RESULT_OK) {
            val uri = data?.data ?: return
            try {
                contentResolver.takePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Exception) {}
            try {
                background.setImageURI(uri)
                prefs.edit().putString("background", uri.toString()).apply()
            } catch (_: Exception) {
                Toast.makeText(this, "Unable to load selected image", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun loadBackground() {
        prefs.getString("background", null)?.let {
            try { background.setImageURI(Uri.parse(it)) } catch (_: Exception) {}
        }
    }

    private fun updateClock() {
        clock.text = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
        date.text = SimpleDateFormat("EEEE, dd MMMM yyyy", Locale.getDefault()).format(Date())
        root.postDelayed({ updateClock() }, 1000L)
    }

    override fun onDestroy() {
        try { unregisterReceiver(notificationReceiver) } catch (_: Exception) {}
        executor.shutdownNow()
        super.onDestroy()
    }
}
