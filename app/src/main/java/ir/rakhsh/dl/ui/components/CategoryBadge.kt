package ir.rakhsh.dl.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ir.rakhsh.dl.data.model.Category

/**
 * Fixed category colours rather than theme roles.
 *
 * A file type should look the same in light and dark mode, and should be recognisable at a
 * glance — a tint that follows the wallpaper cannot promise either.
 */
object CategoryColors {
    val Video = Color(0xFF2563EB)
    val Music = Color(0xFFDB2777)
    val Image = Color(0xFF059669)
    val Document = Color(0xFFD97706)
    val Archive = Color(0xFFEA580C)
    val Apk = Color(0xFF16A34A)
    val Other = Color(0xFF64748B)

    fun of(category: Category): Color = when (category) {
        Category.VIDEO -> Video
        Category.MUSIC -> Music
        Category.IMAGE -> Image
        Category.DOCUMENT -> Document
        Category.ARCHIVE -> Archive
        Category.APK -> Apk
        Category.OTHER -> Other
    }
}

@Composable
fun categoryVisual(category: Category): Pair<ImageVector, Color> = when (category) {
    Category.VIDEO -> Icons.Filled.Movie to CategoryColors.Video
    Category.MUSIC -> Icons.Filled.MusicNote to CategoryColors.Music
    Category.IMAGE -> Icons.Filled.Image to CategoryColors.Image
    Category.DOCUMENT -> Icons.Filled.Description to CategoryColors.Document
    Category.ARCHIVE -> Icons.Filled.Archive to CategoryColors.Archive
    Category.APK -> Icons.Filled.Android to CategoryColors.Apk
    Category.OTHER -> Icons.Filled.InsertDriveFile to CategoryColors.Other
}

/** Squircle badge with a soft gradient: the anchor of every row. */
@Composable
fun CategoryBadge(
    category: Category,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
) {
    val (icon, tint) = categoryVisual(category)

    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.32f))
            .background(
                Brush.linearGradient(
                    listOf(
                        tint.copy(alpha = 0.22f),
                        tint.copy(alpha = 0.08f),
                    ),
                ),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(size * 0.46f),
        )
    }
}
