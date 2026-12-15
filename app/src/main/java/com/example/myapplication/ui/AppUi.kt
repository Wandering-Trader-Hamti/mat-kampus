@file:OptIn(ExperimentalFoundationApi::class)

package com.example.myapplication.ui

import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myapplication.MenuRepo
import com.example.myapplication.NewsRepo
import com.example.myapplication.Store
import com.example.myapplication.WeatherRepo
import com.example.myapplication.Widgets
import com.example.myapplication.refreshDue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val TABS = listOf(
    Ic.HOME to "Ana Sayfa",
    Ic.GRID to "Program",
    Ic.FOOD to "Yemek",
    Ic.CALENDAR to "Takvim",
    Ic.BOOK to "Günlük",
    Ic.MEGAPHONE to "Duyurular"
)

@Composable
fun KampusApp() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var settingsOpen by rememberSaveable { mutableStateOf(false) }
    val pager = rememberPagerState(pageCount = { TABS.size })
    val swipe = Store.settings.swipeNav

    fun go(i: Int) {
        settingsOpen = false
        scope.launch { if (swipe) pager.animateScrollToPage(i) else pager.scrollToPage(i) }
    }

    // İnternet varsa verileri arka planda tazele (Ayarlar → Otomatik güncelleme)
    LaunchedEffect(Unit) {
        val app = ctx.applicationContext
        withContext(Dispatchers.IO) {
            val st = Store.settings
            if (refreshDue(st.refreshWeather, WeatherRepo.fetchedAt)) {
                try { WeatherRepo.refresh(app) } catch (_: Exception) { }
            }
            if (refreshDue(st.refreshNews, NewsRepo.fetchedAt)) {
                try { NewsRepo.refresh(app) } catch (_: Exception) { }
            }
            if (refreshDue(st.refreshMenu, MenuRepo.lastRefresh)) {
                try { MenuRepo.refresh(app, true) } catch (_: Exception) { }
            }
            Widgets.updateAll(app)
        }
    }

    BackHandler(enabled = settingsOpen) { settingsOpen = false }
    BackHandler(enabled = !settingsOpen && pager.currentPage != 0) { go(0) }

    val body: @Composable () -> Unit = {
        if (settingsOpen) {
            SettingsScreen(
                onBack = { settingsOpen = false },
                onReplayTour = {
                    settingsOpen = false
                    scope.launch { pager.scrollToPage(0) }
                }
            )
        } else {
            HorizontalPager(
                state = pager,
                userScrollEnabled = swipe,
                beyondViewportPageCount = 1, // komşu sayfalar önceden hazır, kaydırma takılmasın
                key = { it },
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.Top
            ) { p ->
                when (p) {
                    0 -> HomeScreen(onNavigate = { go(it) }, onSettings = { settingsOpen = true })
                    1 -> ScheduleScreen()
                    2 -> MenuScreen()
                    3 -> CalendarScreen()
                    4 -> DiaryScreen()
                    else -> CampusScreen()
                }
            }
        }
    }

    if (Store.settings.navStyle == 1) {
        val drawer = rememberDrawerState(DrawerValue.Closed)
        BackHandler(enabled = drawer.isOpen) { scope.launch { drawer.close() } }
        // Tanıtım turu: sekme adımlarında yan menüyü açıp ilgili satırı göster
        val tourStep = TourTargets.active
        var tourOpened by remember { mutableStateOf(false) }
        LaunchedEffect(tourStep) {
            val wantOpen = tourStep?.startsWith("tab") == true
            if (wantOpen) {
                tourOpened = true
                drawer.open()
            } else if (tourOpened) {
                tourOpened = false
                drawer.close()
            }
        }
        ModalNavigationDrawer(
            drawerState = drawer,
            // İçerideki kaydırmalar (sayfalar, hava kartı) dokunuşu önce alır; kalan sağa çekme menüyü parmakla açar
            gesturesEnabled = true,
            drawerContent = {
                ModalDrawerSheet(drawerContainerColor = MaterialTheme.colorScheme.surfaceContainer) {
                    Spacer(Modifier.height(20.dp))
                    Text(
                        "Mat Kampüs",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 28.dp, vertical = 12.dp)
                    )
                    TABS.forEachIndexed { i, (ic, label) ->
                        NavigationDrawerItem(
                            label = { Text(label) },
                            icon = { AppIcon(ic) },
                            selected = !settingsOpen && pager.currentPage == i,
                            onClick = {
                                go(i)
                                scope.launch { drawer.close() }
                            },
                            modifier = Modifier
                                .padding(NavigationDrawerItemDefaults.ItemPadding)
                                .tourTarget("tab$i")
                        )
                    }
                    HorizontalDivider(Modifier.padding(horizontal = 28.dp, vertical = 8.dp))
                    NavigationDrawerItem(
                        label = { Text("Ayarlar") },
                        icon = { AppIcon(Ic.SETTINGS) },
                        selected = settingsOpen,
                        onClick = {
                            settingsOpen = true
                            scope.launch { drawer.close() }
                        },
                        modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                    )
                }
            }
        ) {
            Scaffold { pad ->
                Box(
                    Modifier
                        .fillMaxSize()
                        .padding(pad)
                ) {
                    CompositionLocalProvider(LocalMenuAction provides { scope.launch { drawer.open() } }) {
                        body()
                    }
                    // Sol kenar şeridi: altındaki sayfa kaydırması dokunuşu almaz, sürükleme doğrudan yan menüye gider;
                    // böylece menü parmakla birlikte kayarak açılır (her sayfada)
                    if (!drawer.isOpen) {
                        Box(
                            Modifier
                                .align(Alignment.CenterStart)
                                .fillMaxHeight()
                                .width(20.dp)
                                .systemGestureExclusion()
                                .pointerInput(Unit) {
                                    awaitPointerEventScope { while (true) awaitPointerEvent() }
                                }
                        )
                    }
                }
            }
        }
    } else {
        Scaffold(
            bottomBar = {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                    TABS.forEachIndexed { i, (ic, label) ->
                        NavigationBarItem(
                            selected = !settingsOpen && pager.currentPage == i,
                            onClick = { go(i) },
                            modifier = Modifier.tourTarget("tab$i"),
                            icon = { AppIcon(ic) },
                            label = { Text(label, fontSize = 10.sp, maxLines = 1, softWrap = false) },
                            alwaysShowLabel = true
                        )
                    }
                }
            }
        ) { pad ->
            Box(
                Modifier
                    .fillMaxSize()
                    .padding(pad)
            ) { body() }
        }
    }
}
