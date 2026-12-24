package com.a4sizepaper.typing.texttopdf.scannerpdf.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val PdfRed = Color(0xFFDD202A)
val PdfRedLightBg = Color(0xFFFFEBEE)
val WordBlue = Color(0xFF1E88E5)
val ExcelGreen = Color(0xFF1BA363)
val PptOrange = Color(0xFFFB8C00)
val TxtGray = Color(0xFF607D8B)
val ProGold = Color(0xFFFFC107)

/** One accent for the whole app, taken from the launcher icon. */
val BrandFill = Color(0xFFC81E26)
val BrandOnDark = Color(0xFFFF9C9A)
val Brand: Color @Composable get() = MaterialTheme.colorScheme.primary
