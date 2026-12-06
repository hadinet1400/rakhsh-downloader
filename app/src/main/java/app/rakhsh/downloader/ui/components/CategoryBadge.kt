package app.rakhsh.downloader.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.rakhsh.downloader.data.model.Category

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
            .clip(CircleShape)
            .background(tint.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(size * 0.5f),
        )
    }
}

@Composable
fun categoryVisual(category: Category): Pair<ImageVector, Color> {
    val scheme = MaterialTheme.colorScheme
    return when (category) {
        Category.VIDEO -> Icons.Filled.Movie to scheme.primary
        Category.MUSIC -> Icons.Filled.MusicNote to scheme.tertiary
        Category.IMAGE -> Icons.Filled.Image to scheme.secondary
        Category.DOCUMENT -> Icons.Filled.Description to scheme.onSurfaceVariant
        Category.ARCHIVE -> Icons.Filled.Archive to scheme.tertiary
        Category.APK -> Icons.Filled.Android to scheme.secondary
        Category.OTHER -> Icons.Filled.InsertDriveFile to scheme.outline
    }
}
