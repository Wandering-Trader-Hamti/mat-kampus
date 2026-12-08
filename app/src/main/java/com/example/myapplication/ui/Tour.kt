package com.example.myapplication.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.composed
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** Turda vurgulanacak öğelerin ekrandaki yerleri */
object TourTargets {
    val rects = mutableStateMapOf<String, Rect>()
    /** Turun o an gösterdiği hedef (yan menü, sekme adımlarında kendini açar) */
    var active by mutableStateOf<String?>(null)
}

/** Ekrandan kalkan öğenin eski konumu silinir, böylece tur boşluğu göstermez */
fun Modifier.tourTarget(key: String): Modifier = composed {
    DisposableEffect(key) { onDispose { TourTargets.rects.remove(key) } }
    onGloballyPositioned { TourTargets.rects[key] = it.boundsInRoot() }
}

private data class TourStep(val target: String?, val title: String, val text: String)

private val TOUR = listOf(
    TourStep(
        null, "Mat Kampüs'e hoş geldin",
        "Ders programın, yemekhane menüsü, sınavların ve bölüm duyuruları tek bir yerde. Kısa bir tanıtıma ne dersin?"
    ),
    TourStep(
        "tab0", "Ana Sayfa",
        "Günün özeti: hava durumu, bugünkü derslerin, yemekhane menüsü ve yaklaşan sınavların."
    ),
    TourStep(
        "tab1", "Program",
        "Haftalık ders programın kareli bir tabloda. Boş bir kareye dokunarak ders ekle, bir derse dokunarak düzenle. Dersten önce hatırlatma gelir."
    ),
    TourStep(
        "tab2", "Yemek",
        "Beytepe yemekhanesinin menüsü, kalorileri, puanları ve açılış-kapanış saatleri. Kalbe dokunarak yemeği favorilerine ekle; menüye girdiği gün haber verilir."
    ),
    TourStep(
        "tab3", "Takvim",
        "Sınavlar, ödevler ve hatırlatıcılar aylık takvimde. Sınavdan bir gün önce ve o sabah bildirim gelir."
    ),
    TourStep(
        "tab4", "Günlük",
        "Her derste işlenen konuları ve tahtanın fotoğraflarını kaydet. Dönem sonunda bir dersin tüm konularını tek bakışta görürsün."
    ),
    TourStep(
        "tab5", "Duyurular",
        "Matematik Bölümü'nün duyuruları kendiliğinden gelir. Yeni bir duyuru çıkınca bildirim alırsın."
    ),
    TourStep(
        "weather", "Hava durumu",
        "Kartı sağa kaydırarak önümüzdeki günlerin tahminini gör, dokunarak saat saat tahmini aç. Yağmur, kar ya da ayaz varsa bir gün önceden bildirim gelir."
    ),
    TourStep(
        "settings", "Ayarlar",
        "Tema (AMOLED dahil), vurgu rengi, menü tipi, bildirim saatleri ve verilerin ne sıklıkla güncelleneceği burada."
    ),
    TourStep(
        null, "Son bir ipucu",
        "Telefonunun ana ekranına Mat Kampüs widget'larını ekleyebilirsin: ana ekranda boş bir yere basılı tut → Widget'lar → Mat Kampüs.\n\nHazırsın, iyi dersler!"
    )
)

@Composable
fun TourOverlay(onFinish: () -> Unit) {
    var step by remember { mutableIntStateOf(0) }
    val s = TOUR[step]
    LaunchedEffect(s.target) { TourTargets.active = s.target }
    DisposableEffect(Unit) { onDispose { TourTargets.active = null } }
    val rect = s.target?.let { TourTargets.rects[it] }
    val density = LocalDensity.current
    val pad = with(density) { 8.dp.toPx() }
    val spring = tween<Float>(350)
    val l by animateFloatAsState(rect?.left ?: 0f, spring, label = "l")
    val t by animateFloatAsState(rect?.top ?: 0f, spring, label = "t")
    val r by animateFloatAsState(rect?.right ?: 0f, spring, label = "r")
    val b by animateFloatAsState(rect?.bottom ?: 0f, spring, label = "b")
    val hole by animateFloatAsState(if (rect != null) 1f else 0f, spring, label = "h")
    val accent = MaterialTheme.colorScheme.primary

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) { detectTapGestures { } } // arkadaki ekrana dokunulmasın
    ) {
        val screenH = with(density) { maxHeight.toPx() }
        Canvas(
            Modifier
                .fillMaxSize()
                .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
        ) {
            drawRect(Color.Black.copy(alpha = 0.74f))
            if (hole > 0.01f) {
                val tl = Offset(l - pad, t - pad)
                val sz = Size(r - l + 2 * pad, b - t + 2 * pad)
                val cr = CornerRadius(18.dp.toPx(), 18.dp.toPx())
                drawRoundRect(Color.Black, tl, sz, cr, alpha = hole, blendMode = BlendMode.Clear)
                drawRoundRect(accent, tl, sz, cr, alpha = hole, style = Stroke(2.dp.toPx()))
            }
        }

        val card: @Composable () -> Unit = {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                modifier = Modifier
                    .widthIn(max = 420.dp)
                    .padding(horizontal = 20.dp)
            ) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "${step + 1} / ${TOUR.size}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(s.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(s.text, style = MaterialTheme.typography.bodyMedium)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        if (step < TOUR.size - 1) {
                            TextButton(onClick = onFinish) { Text("Atla") }
                        }
                        Spacer(Modifier.weight(1f))
                        if (step > 0) TextButton(onClick = { step-- }) { Text("Geri") }
                        Button(onClick = { if (step < TOUR.size - 1) step++ else onFinish() }) {
                            Text(
                                when (step) {
                                    0 -> "Başlayalım"
                                    TOUR.size - 1 -> "Bitir"
                                    else -> "İleri"
                                }
                            )
                        }
                    }
                }
            }
        }

        when {
            rect == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { card() }
            rect.center.y > screenH / 2 -> {
                // Hedef aşağıdaysa baloncuk üstünde
                val h = with(density) { (rect.top - pad * 2).coerceAtLeast(0f).toDp() }
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(h),
                    contentAlignment = Alignment.BottomCenter
                ) { card() }
            }
            else -> {
                val y = with(density) { (rect.bottom + pad * 2).toDp() }
                Box(
                    Modifier
                        .fillMaxWidth()
                        .offset(y = y),
                    contentAlignment = Alignment.TopCenter
                ) { card() }
            }
        }
    }
}
