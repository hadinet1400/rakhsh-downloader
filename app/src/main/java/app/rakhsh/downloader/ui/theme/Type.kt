package app.rakhsh.downloader.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import app.rakhsh.downloader.R

val Vazirmatn = FontFamily(
    Font(R.font.vazirmatn_regular, FontWeight.Normal),
    Font(R.font.vazirmatn_medium, FontWeight.Medium),
    Font(R.font.vazirmatn_semibold, FontWeight.SemiBold),
    Font(R.font.vazirmatn_bold, FontWeight.Bold),
)

private val base = Typography()

private fun TextStyle.vazir() = copy(fontFamily = Vazirmatn, letterSpacing = 0.sp)

val RakhshTypography = Typography(
    displayLarge = base.displayLarge.vazir(),
    displayMedium = base.displayMedium.vazir(),
    displaySmall = base.displaySmall.vazir(),
    headlineLarge = base.headlineLarge.vazir(),
    headlineMedium = base.headlineMedium.vazir(),
    headlineSmall = base.headlineSmall.vazir(),
    titleLarge = base.titleLarge.vazir(),
    titleMedium = base.titleMedium.vazir(),
    titleSmall = base.titleSmall.vazir(),
    bodyLarge = base.bodyLarge.vazir(),
    bodyMedium = base.bodyMedium.vazir(),
    bodySmall = base.bodySmall.vazir(),
    labelLarge = base.labelLarge.vazir(),
    labelMedium = base.labelMedium.vazir(),
    labelSmall = base.labelSmall.vazir(),
)
