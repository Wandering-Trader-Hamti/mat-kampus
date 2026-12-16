package com.example.myapplication.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs

val DRAWER_WIDTH = 300.dp

/** Sayfa geçişleriyle aynı his: kritik sönümlü, orta-yumuşak yay */
private val DRAWER_SPRING = spring<Float>(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)

/** Yan menünün açıklık oranı: 0 kapalı, 1 açık. Parmakla sürüklenir, bırakınca yayla yerine oturur. */
@Stable
class SideDrawerState(private val scope: CoroutineScope) {
    var fraction by mutableFloatStateOf(0f)
        internal set
    private var anim: Job? = null

    val isOpen: Boolean get() = fraction > 0.5f
    val isVisible: Boolean get() = fraction > 0.001f

    internal fun stop() {
        anim?.cancel()
        anim = null
    }

    /** velocity: açılma yönünde saniyede menü genişliği cinsinden hız */
    internal fun settle(velocity: Float) {
        val target = when {
            velocity > 1.2f -> 1f
            velocity < -1.2f -> 0f
            else -> if (fraction > 0.5f) 1f else 0f
        }
        animateTo(target, velocity)
    }

    private fun animateTo(target: Float, velocity: Float = 0f) {
        stop()
        anim = scope.launch {
            animate(fraction, target, velocity, DRAWER_SPRING) { v, _ -> fraction = v.coerceIn(0f, 1f) }
        }
    }

    suspend fun open() = coroutineScope { animateTo(1f) }
    suspend fun close() = coroutineScope { animateTo(0f) }
}

@Composable
fun rememberSideDrawerState(): SideDrawerState {
    val scope = rememberCoroutineScope()
    return remember { SideDrawerState(scope) }
}

/**
 * Parmağı takip eden yan menü. right = true ise sağdan açılır (sağlak kullanım).
 * Açmak için ekranın kenara yakın dörtte birinden, ya da içerideki sayfa o yöne kayamıyorsa (ör. Ana Sayfa'da sağa)
 * ekranın herhangi bir yerinden menü yönüne çekmek yeter.
 * Dokunuşlar ve dikey kaydırmalar içeriğe gider, yalnızca yataydaki açma hareketi menüye alınır.
 */
@Composable
fun SideDrawer(
    state: SideDrawerState,
    right: Boolean,
    anywhere: Boolean = false,
    drawerContent: @Composable () -> Unit,
    content: @Composable () -> Unit
) {
    val density = LocalDensity.current
    val widthPx = with(density) { DRAWER_WIDTH.toPx() }
    val slop = LocalViewConfiguration.current.touchSlop
    val sign = if (right) -1f else 1f
    val edgePx = with(density) { 24.dp.toPx() }

    // Ekranın herhangi bir yerinden menü yönüne çekme: içerideki kaydırmalar (sayfalar, hava kartı)
    // o yöne gidemiyorsa artan hareket menüye geçer ve menü parmakla birlikte açılır.
    val nestedDrag = remember { mutableStateOf(false) }
    val conn = remember(right, widthPx) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (nestedDrag.value && source == NestedScrollSource.UserInput) {
                    state.fraction = (state.fraction + sign * available.x / widthPx).coerceIn(0f, 1f)
                    return Offset(available.x, 0f)
                }
                return Offset.Zero
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && !state.isVisible && sign * available.x > 0f) {
                    nestedDrag.value = true
                    state.stop()
                    state.fraction = (sign * available.x / widthPx).coerceIn(0f, 1f)
                    return Offset(available.x, 0f)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (nestedDrag.value) {
                    nestedDrag.value = false
                    state.settle(sign * available.x / widthPx)
                    return available
                }
                return Velocity.Zero
            }
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .nestedScroll(conn)
            // Telefonun "geri" hareketi menü kenarındaki çekmeyi yutmasın
            .systemGestureExclusion { c ->
                val h = c.size.height.toFloat()
                if (right) Rect(c.size.width - edgePx, h * 0.25f, c.size.width.toFloat(), h * 0.75f)
                else Rect(0f, h * 0.25f, edgePx, h * 0.75f)
            }
            .pointerInput(right, anywhere) {
                // Initial aşamasında bakıyoruz: menü yönünde yatay çekme başlarsa içerideki sayfa kaydırması almadan önce biz alırız
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    // Menü açıkken her yerden geri çekip kapatılabilir; kapalıyken kenara yakın dörtte birden açılır
                    val closing = state.isVisible
                    if (!closing) {
                        val w = size.width.toFloat()
                        // Sayfa kaydırma kapalıysa ekranın her yerinden, açıksa kenara yakın dörtte birden
                        val zone = if (anywhere) w else w / 4f
                        val inZone = if (right) down.position.x > w - zone else down.position.x < zone
                        if (!inZone) return@awaitEachGesture
                    }
                    val vt = VelocityTracker()
                    vt.addPosition(down.uptimeMillis, down.position)
                    var total = Offset.Zero
                    var dragging = false
                    while (true) {
                        val ev = awaitPointerEvent(PointerEventPass.Initial)
                        val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                        if (!ch.pressed) {
                            if (dragging) {
                                ch.consume()
                                state.settle(sign * vt.calculateVelocity().x / widthPx)
                            }
                            break
                        }
                        val d = ch.positionChange()
                        vt.addPosition(ch.uptimeMillis, ch.position)
                        if (!dragging) {
                            total += d
                            if (abs(total.x) > slop) {
                                val towardOpen = sign * total.x > 0
                                if ((closing || towardOpen) && abs(total.x) > abs(total.y) * 1.2f) {
                                    dragging = true
                                    state.stop()
                                } else break
                            } else if (abs(total.y) > slop) break
                        }
                        if (dragging) {
                            ch.consume()
                            state.fraction = (state.fraction + sign * d.x / widthPx).coerceIn(0f, 1f)
                        }
                    }
                }
            }
    ) {
        content()

        if (state.isVisible) {
            // Karartma + kapatma: dokununca ya da geri çekince kapanır
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.5f * state.fraction))
                    .pointerInput(Unit) { detectTapGestures { state.settle(-10f) } }
            )
        }
        Box(
            Modifier
                .align(if (right) Alignment.CenterEnd else Alignment.CenterStart)
                .fillMaxHeight()
                .graphicsLayer { translationX = -sign * (1f - state.fraction) * widthPx }
        ) {
            drawerContent()
        }
    }
}
