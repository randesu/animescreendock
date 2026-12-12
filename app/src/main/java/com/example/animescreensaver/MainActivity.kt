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
            textSize = prefs.getFloat("clock_size", 54f)
            setTextColor(Color.WHITE)
            setShadowLayer(8f, 0f, 2f, Color.BLACK)
        }

        date = TextView(this).apply {
            textSize = 18f
            setTextColor(Color.WHITE)
            setShadowLayer(6f, 0f, 2f, Color.BLACK)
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

        root.addView(notificationScroll, FrameLayout.LayoutParams(620, 520).apply {
            gravity = Gravity.CENTER
        })
        val statusContainer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.BOTTOM
        }

        weatherText = TextView(this).apply {
            text = "☁ Weather"
            textSize = 15f
            setTextColor(Color.WHITE)
            setPadding(18, 10, 18, 10)
            background = roundedBackground(0x99111111.toInt(), 28f)
        }
        statusContainer.addView(weatherText)

        deviceText = TextView(this).apply {
            text = "🔋 --%  •  📶"
            textSize = 15f
            setTextColor(Color.WHITE)
            setPadding(18, 10, 18, 10)
            background = roundedBackground(0x99111111.toInt(), 28f)
        }
        statusContainer.addView(deviceText, LinearLayout.LayoutParams(-2, -2).apply {
            setMargins(16, 0, 0, 0)
        })

        root.addView(statusContainer, FrameLayout.LayoutParams(-2, -2).apply {
            gravity = Gravity.BOTTOM or Gravity.START
            setMargins(22, 0, 0, 22)
        })

        buildSettingsButton()
        buildSettingsPanel()
        setContentView(root)
    }

    private fun buildSettingsButton() {
        val settingsButton = TextView(this).apply {
            text = "⚙"
            textSize = 24f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                setColor(0xAA111111.toInt())
                cornerRadius = 34f
                setStroke(1, 0x55FFFFFF)
            }
            elevation = 8f
            setOnClickListener {
                settingsPanel.visibility =
                    if (settingsPanel.visibility == View.VISIBLE) View.GONE else View.VISIBLE
            }
        }

        root.addView(settingsButton, FrameLayout.LayoutParams(68, 68).apply {
            gravity = Gravity.BOTTOM or Gravity.END
            setMargins(0, 0, 22, 22)
        })
    }

    private fun buildSettingsPanel() {
        settingsPanel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 20, 24, 20)
            background = GradientDrawable().apply {
                setColor(0xF0151515.toInt())
                cornerRadius = 24f
                setStroke(1, 0x55FFFFFF)
            }
            elevation = 12f
            visibility = View.GONE
        }

        settingsPanel.addView(TextView(this).apply {
            text = "Screen Saver Settings"
            textSize = 22f
            setTextColor(Color.WHITE)
        })

        settingsPanel.addView(Button(this).apply {
            text = "Choose Background"
            setOnClickListener { chooseBackground() }
        })

        settingsPanel.addView(Button(this).apply {
            text = "Notification Access"
            setOnClickListener { openNotificationSettings() }
        })

        settingsPanel.addView(Button(this).apply {
            text = "Clear Notifications"
            setOnClickListener {
                NotificationStore.all().forEach {
                    NotificationStore.remove(this@MainActivity, it.key)
                }
                refreshNotificationCards()
            }
        })

        settingsPanel.addView(TextView(this).apply {
            text = "Clock size"
            textSize = 15f
            setTextColor(Color.LTGRAY)
        })
        settingsPanel.addView(SeekBar(this).apply {
            max = 40
            progress = (clock.textSize / resources.displayMetrics.scaledDensity - 40).toInt().coerceIn(0,40)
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
            setTextColor(Color.WHITE)
            isChecked = prefs.getBoolean("show_date", true)
            setOnCheckedChangeListener { _, checked ->
                date.visibility = if (checked) View.VISIBLE else View.GONE
                prefs.edit().putBoolean("show_date", checked).apply()
            }
        })
        settingsPanel.addView(TextView(this).apply {
            text = "Weather city"
            textSize = 15f
            setTextColor(Color.LTGRAY)
        })
        val city = EditText(this).apply {
            hint = "City"
            setSingleLine()
            setText(prefs.getString("weather_city", "Sampit"))
            setTextColor(Color.WHITE)
        }
        settingsPanel.addView(city)
        settingsPanel.addView(Button(this).apply {
            text = "Update Weather"
            setOnClickListener {
                val c = city.text.toString().trim()
                if (c.isNotEmpty()) { prefs.edit().putString("weather_city", c).apply(); refreshWeather() }
            }
        })

        settingsPanel.addView(Button(this).apply {
            text = "Close"
            setOnClickListener { settingsPanel.visibility = View.GONE }
        })

        root.addView(settingsPanel, FrameLayout.LayoutParams(420, -2).apply {
            gravity = Gravity.BOTTOM or Gravity.END
            setMargins(0, 0, 22, 100)
        })
    }

    private fun roundedBackground(color: Int, radius: Float): GradientDrawable =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = radius
            setStroke(1, 0x55FFFFFF)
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
            notificationLayer.addView(createNotificationCard(item))
        }

        notificationScroll.post {
            notificationScroll.fullScroll(View.FOCUS_UP)
        }
    }

    private fun createNotificationCard(item: NotificationItem): View {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(20, 16, 20, 16)
            background = GradientDrawable().apply {
                setColor(0xE61E1E1E.toInt())
                cornerRadius = 28f
                setStroke(1, 0x55FFFFFF)
            }
        }

        // App icon
        val iconView = ImageView(this).apply {
            val iconSize = 64
            layoutParams = LinearLayout.LayoutParams(iconSize, iconSize).apply {
                setMargins(0, 0, 18, 0)
            }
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
            setTextColor(Color.LTGRAY)
        })

        if (item.title.isNotBlank()) {
            content.addView(TextView(this).apply {
                text = item.title
                textSize = 19f
                setTextColor(Color.WHITE)
            })
        }

        if (item.text.isNotBlank()) {
            content.addView(TextView(this).apply {
                text = item.text
                textSize = 16f
                setTextColor(Color.LTGRAY)
                maxLines = 4
            })
        }

        content.addView(TextView(this).apply {
            text = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(item.timestamp))
            textSize = 12f
            setTextColor(Color.GRAY)
        })

        card.addView(content, LinearLayout.LayoutParams(0, -2, 1f))

        // Swipe left/right to manually dismiss.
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
