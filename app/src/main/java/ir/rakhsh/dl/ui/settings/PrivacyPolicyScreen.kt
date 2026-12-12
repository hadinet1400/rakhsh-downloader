package ir.rakhsh.dl.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ir.rakhsh.dl.R
import ir.rakhsh.dl.ui.components.IconTile
import ir.rakhsh.dl.ui.components.SectionHeader
import ir.rakhsh.dl.ui.components.SoftCard
import kotlinx.coroutines.launch

/**
 * The privacy policy, readable inside the app.
 *
 * Myket and Bazaar both ask for a privacy policy, and a link that leaves the app is easy to
 * distrust. This page states exactly what the app does with data — which is: nothing leaves
 * the phone unless the user asks for it — and offers the same text for copying into the
 * store listing.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun PrivacyPolicyScreen(onBack: () -> Unit) {
    val clipboard = LocalClipboardManager.current
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val copied = stringResource(R.string.privacy_copied)
    val appName = stringResource(R.string.app_name)
    val policyText = remember(appName) { buildPolicyText(appName) }

    val sections = listOf(
        Triple(
            Icons.Filled.Shield,
            R.string.privacy_s1_title,
            R.string.privacy_s1_body,
        ),
        Triple(
            Icons.Filled.Lock,
            R.string.privacy_s2_title,
            R.string.privacy_s2_body,
        ),
        Triple(
            Icons.Filled.Dns,
            R.string.privacy_s3_title,
            R.string.privacy_s3_body,
        ),
        Triple(
            Icons.Filled.CheckCircle,
            R.string.privacy_s4_title,
            R.string.privacy_s4_body,
        ),
        Triple(
            Icons.Filled.Policy,
            R.string.privacy_s5_title,
            R.string.privacy_s5_body,
        ),
    )

    androidx.compose.material3.Scaffold(
        contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            androidx.compose.material3.TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.section_privacy_policy),
                        fontWeight = FontWeight.SemiBold,
                    )
                },
                navigationIcon = {
                    androidx.compose.material3.IconButton(onClick = onBack) {
                        Icon(
                            Icons.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                        )
                    }
                },
                colors = androidx.compose.material3.TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                SoftCard {
                    Column(Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconTile(
                                icon = Icons.Filled.Shield,
                                tint = MaterialTheme.colorScheme.primary,
                                size = 44.dp,
                            )
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = stringResource(R.string.privacy_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = stringResource(R.string.privacy_updated),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = stringResource(R.string.privacy_intro),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }

            item { SectionHeader(stringResource(R.string.privacy_details)) }

            items(sections) { (icon, title, body) ->
                SoftCard {
                    Column(Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = stringResource(title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = stringResource(body),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            item {
                OutlinedButton(
                    onClick = {
                        clipboard.setText(AnnotatedString(policyText))
                        scope.launch { snackbar.showSnackbar(copied) }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(
                        Icons.Filled.ContentCopy,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.privacy_copy))
                }
            }

            item {
                Text(
                    text = stringResource(R.string.privacy_footer),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
        }
    }
}

/**
 * The same policy as plain text, so it can be pasted into a store listing or published on a
 * simple web page without retyping it.
 */
fun buildPolicyText(appName: String): String = """
    سیاست حریم خصوصی $appName

    $appName هیچ اطلاعاتی از کاربر جمع‌آوری، ذخیره یا ارسال نمی‌کند.

    ۱. داده‌ای که جمع نمی‌شود
    برنامه هیچ حساب کاربری، تحلیل‌گر، تبلیغ، شناسهٔ تبلیغاتی، موقعیت مکانی، مخاطبین،
    دوربین یا میکروفون ندارد.

    ۲. داده‌ای که روی گوشی می‌ماند
    فهرست دانلودها، تنظیمات، نشانک‌ها و تاریخچهٔ مرورگر فقط در حافظهٔ خود دستگاه
    ذخیره می‌شوند و با حذف برنامه از بین می‌روند.

    ۳. اتصال شبکه
    برنامه فقط به آدرس‌هایی وصل می‌شود که خود کاربر برای دانلود یا مرور وارد کرده است.
    اگر کاربر پشتیبان WebDAV را فعال کند، فایل پشتیبان تنها به همان سروری می‌رود که
    آدرسش را وارد کرده است.

    ۴. مجوزها
    اینترنت (برای دانلود)، وضعیت شبکه (برای حالت فقط وای‌فای)، سرویس پیش‌زمینه
    (برای ادامهٔ دانلود در پس‌زمینه)، اعلان‌ها (برای نمایش پیشرفت)، بیدار ماندن
    (برای جلوگیری از خواب گوشی)، اجرا پس از راه‌اندازی (برای ادامهٔ صف) و اثر انگشت
    (برای قفل برنامه).

    ۵. امنیت
    رمز قفل برنامه فقط به‌صورت هش ذخیره می‌شود، نه خودِ رقم‌ها.

    برای پرسش یا گزارش مشکل، از صفحهٔ برنامه در مایکت پیام بدهید.
""".trimIndent()
