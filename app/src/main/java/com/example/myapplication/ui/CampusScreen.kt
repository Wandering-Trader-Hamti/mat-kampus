@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)

package com.example.myapplication.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.myapplication.Deal
import com.example.myapplication.Journal
import com.example.myapplication.NewsItem
import com.example.myapplication.NewsRepo
import com.example.myapplication.Store
import com.example.myapplication.newId
import com.example.myapplication.trShort
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.temporal.ChronoUnit

const val IG_MATEMATIK = "https://www.instagram.com/hacettepe_matematik_resmi/"
const val MAT_SITE = "https://mat.hacettepe.edu.tr/duyurular/"

fun openUrl(ctx: Context, url: String) {
    if (url.isBlank()) return
    try {
        ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: Exception) {
    }
}

@Composable
fun CampusScreen() {
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.padding(start = 16.dp, end = 12.dp, top = 16.dp)) {
            ScreenHeader("Duyurular", "Matematik Bölümü duyuruları")
        }
        NewsPage()
    }
}

@Composable
private fun NewsPage() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var cat by remember { mutableStateOf("hepsi") }
    val list = NewsRepo.items.filter { cat == "hepsi" || it.category == cat }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(
                    Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("hepsi" to "Tümü", "ders" to "Ders ve sınav", "genel" to "Genel").forEach { (k, n) ->
                        FilterChip(selected = cat == k, onClick = { cat = k }, label = { Text(n) })
                    }
                }
                if (NewsRepo.refreshing) {
                    CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                } else {
                    IconButton(onClick = {
                        val app = ctx.applicationContext
                        scope.launch(Dispatchers.IO) { NewsRepo.refresh(app) }
                    }) { AppIcon(Ic.REFRESH) }
                }
            }
        }
        NewsRepo.lastError?.let { err ->
            item { Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
        }
        if (list.isEmpty() && !NewsRepo.refreshing) {
            item {
                Text(
                    "Henüz duyuru indirilmedi. İnternet varken yenile butonuna bas.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        items(list, key = { it.id }) { n -> NewsCard(n) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { openUrl(ctx, MAT_SITE) }) {
                    AppIcon(Ic.EXTERNAL, size = 16.dp); Spacer(Modifier.width(6.dp)); Text("Bölüm sitesi")
                }
                OutlinedButton(onClick = { openUrl(ctx, IG_MATEMATIK) }) {
                    AppIcon(Ic.INSTA, size = 16.dp); Spacer(Modifier.width(6.dp)); Text("Bölüm Instagram")
                }
            }
        }
    }
}

@Composable
fun NewsCard(n: NewsItem, compact: Boolean = false) {
    val ctx = LocalContext.current
    val unread = n.isNew && n.id !in NewsRepo.readIds
    Card(
        onClick = {
            NewsRepo.markRead(n.id)
            openUrl(ctx, n.url)
        },
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Row(Modifier.padding(14.dp)) {
            IconBadge(
                when (n.category) {
                    "ders" -> Ic.EXAM
                    "etkinlik" -> Ic.CALENDAR
                    else -> Ic.MEGAPHONE
                },
                size = 36.dp
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        n.dateText,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (unread) {
                        Spacer(Modifier.width(6.dp))
                        Pill("Yeni", MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.onPrimary)
                    }
                }
                Text(
                    n.title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = if (compact) 2 else 6,
                    overflow = TextOverflow.Ellipsis
                )
                if (!compact) {
                    n.attachments.forEach { (t, u) ->
                        Row(
                            Modifier.padding(top = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AppIcon(Ic.EXTERNAL, size = 13.dp, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(4.dp))
                            TextButton(
                                onClick = {
                                    NewsRepo.markRead(n.id)
                                    openUrl(ctx, u)
                                },
                                contentPadding = PaddingValues(0.dp)
                            ) { Text(t, style = MaterialTheme.typography.bodySmall) }
                        }
                    }
                }
            }
        }
    }
}
