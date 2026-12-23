
package com.example.myapplication

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import com.example.myapplication.ui.KampusApp
import com.example.myapplication.ui.theme.KampusTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Store.init(this)
        MenuRepo.init(this)
        WeatherRepo.init(this)
        Journal.init(this)
        NewsRepo.init(this)
        Budget.init(this)
        Ratings.init(this)
        AppNews.init(this)
        if (savedInstanceState == null && intent.getBooleanExtra(Notifier.EXTRA_UPDATE, false)) AppNews.showUpdate = true
        Notifier.ensureChannels(this)
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
        Scheduler.rescheduleAll(this)
        AppNews.schedule(this)
        enableEdgeToEdge()
        setContent {
            val sysDark = isSystemInDarkTheme()
            val mode = when (Store.settings.theme) {
                1 -> 1
                2 -> 2
                3 -> 3
                else -> if (sysDark) 2 else 1
            }
            val dark = mode != 1
            LaunchedEffect(dark) {
                val t = android.graphics.Color.TRANSPARENT
                val style = if (dark) SystemBarStyle.dark(t) else SystemBarStyle.light(t, t)
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }
            KampusTheme(
                mode = mode,
                accent = Store.settings.accent,
                custom = androidx.compose.ui.graphics.Color(Store.settings.customAccent)
            ) {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    androidx.compose.foundation.layout.Box(Modifier.fillMaxSize()) {
                        KampusApp()
                        val update = AppNews.update
                        if (AppNews.showUpdate && update != null) {
                            com.example.myapplication.ui.UpdateDialog(update) { AppNews.showUpdate = false }
                        }
                        val current = CHANGELOG.first().code
                        val st = Store.settings
                        if (!st.tourDone) {
                            com.example.myapplication.ui.TourOverlay(
                                onFinish = { Store.updateSettings { it.copy(tourDone = true, budgetTourDone = true, lastSeenVersion = current) } }
                            )
                        } else if (st.lastSeenVersion < current) {
                            com.example.myapplication.ui.WhatsNewDialog(st.lastSeenVersion) {
                                Store.updateSettings { it.copy(lastSeenVersion = current) }
                            }
                        } else if (!st.budgetTourDone) {
                            // Yemek bütçesi tanıtımı: güncelleyenler de görür, Yemek sekmesine götürür
                            com.example.myapplication.ui.TourOverlay(
                                steps = com.example.myapplication.ui.BUDGET_TOUR,
                                onFinish = { Store.updateSettings { it.copy(budgetTourDone = true) } }
                            )
                        }
                    }
                }
            }
        }
    }
}
