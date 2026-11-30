package com.example.myapplication.ui.theme

import androidx.compose.ui.graphics.Color

val Gold = Color(0xFFF2B01E)

val CoursePalette = listOf(
    Color(0xFF4C7DF0), // mavi
    Color(0xFF8E6CEF), // mor
    Color(0xFF1FA6A0), // turkuaz
    Color(0xFF3DA35D), // yeşil
    Color(0xFFE0577D), // pembe
    Color(0xFFE5A630), // kehribar
    Color(0xFF3BA7E0), // gök
    Color(0xFF6B7280)  // gri
)

/** 0..7 hazır renk; negatif değerler kullanıcının seçtiği özel renk (ARGB). */
fun courseColor(i: Int): Color =
    if (i < 0) Color(i) else CoursePalette[i % CoursePalette.size]

val FavColor = Color(0xFFE5484D)
