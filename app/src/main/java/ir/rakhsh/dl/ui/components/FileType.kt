package ir.rakhsh.dl.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import ir.rakhsh.dl.R
import ir.rakhsh.dl.data.model.Category

/**
 * The plain word for what a file is — "فیلم", "آهنگ", "تصویر", "برنامه" — so a row never
 * leaves the user guessing from an icon alone. The extension pill answers "which format",
 * this answers "what kind of thing".
 */
@Composable
fun fileTypeName(category: Category): String = when (category) {
    Category.VIDEO -> stringResource(R.string.category_video)
    Category.MUSIC -> stringResource(R.string.category_music)
    Category.IMAGE -> stringResource(R.string.category_image)
    Category.DOCUMENT -> stringResource(R.string.category_document)
    Category.ARCHIVE -> stringResource(R.string.category_archive)
    Category.APK -> stringResource(R.string.category_apk)
    Category.OTHER -> stringResource(R.string.kind_file)
}
