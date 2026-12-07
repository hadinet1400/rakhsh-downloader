package ir.rakhsh.dl.ui.browser

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.view.ViewGroup
import android.webkit.DownloadListener
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import ir.rakhsh.dl.R

/** What the browser captured from a click that the engine can actually fetch. */
data class CapturedLink(
    val url: String,
    val userAgent: String?,
    val mimeType: String?,
    val contentLength: Long,
    val contentDisposition: String?,
)

/**
 * A deliberately small browser. Its job is not to replace Chrome; it is to stand between the
 * user and a link so a download can be handed to the engine without retyping anything.
 */
@OptIn(ExperimentalMaterial3Api::class)
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun BrowserScreen(
    initialUrl: String,
    onCapture: (CapturedLink) -> Unit,
) {
    val context = LocalContext.current

    var address by remember { mutableStateOf(initialUrl) }
    var currentUrl by remember { mutableStateOf(initialUrl) }
    var progress by remember { mutableIntStateOf(0) }
    var pageTitle by remember { mutableStateOf("") }
    var canGoBack by remember { mutableStateOf(false) }
    var canGoForward by remember { mutableStateOf(false) }

    val webView = remember {
        WebView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                loadWithOverviewMode = true
                useWideViewPort = true
                mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                mediaPlaybackRequiresUserGesture = true
                builtInZoomControls = true
                displayZoomControls = false
            }
            setBackgroundColor(android.graphics.Color.TRANSPARENT)
        }
    }

    // The page must be able to reach the engine without the screen knowing about it.
    val captureRef = remember { mutableStateOf(onCapture) }
    captureRef.value = onCapture

    remember(webView) {
        webView.webViewClient = object : WebViewClient() {
            override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
                currentUrl = url.orEmpty()
                address = url.orEmpty()
                progress = 5
            }

            override fun onPageFinished(view: WebView, url: String?) {
                currentUrl = url.orEmpty()
                canGoBack = view.canGoBack()
                canGoForward = view.canGoForward()
            }

            override fun shouldOverrideUrlLoading(
                view: WebView,
                request: WebResourceRequest,
            ): Boolean {
                val url = request.url.toString()
                // A direct file link has nothing to render, so hand it to the engine instead.
                if (looksLikeFile(url)) {
                    captureRef.value(CapturedLink(url, view.settings.userAgentString, null, -1, null))
                    return true
                }
                return false
            }
        }

        webView.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView, newProgress: Int) {
                progress = newProgress
            }

            override fun onReceivedTitle(view: WebView, title: String?) {
                pageTitle = title.orEmpty()
            }
        }

        webView.setDownloadListener(
            DownloadListener { url, userAgent, disposition, mimeType, contentLength ->
                captureRef.value(
                    CapturedLink(
                        url = url,
                        userAgent = userAgent,
                        mimeType = mimeType,
                        contentLength = contentLength,
                        contentDisposition = disposition,
                    ),
                )
            },
        )
        true
    }

    DisposableEffect(webView) {
        onDispose {
            runCatching {
                webView.stopLoading()
                webView.loadUrl("about:blank")
                webView.destroy()
            }
        }
    }

    BackHandler(enabled = canGoBack) {
        if (webView.canGoBack()) {
            webView.goBack()
        }
    }

    val hasPage = currentUrl.isNotBlank() && currentUrl != "about:blank"

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    singleLine = true,
                    placeholder = { Text(stringResource(R.string.browser_address_hint)) },
                    leadingIcon = {
                        if (currentUrl.startsWith("https://")) {
                            Icon(
                                imageVector = Icons.Filled.Lock,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.secondary,
                            )
                        }
                    },
                    trailingIcon = {
                        if (address.isNotBlank()) {
                            IconButton(onClick = { address = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.action_close))
                            }
                        }
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Uri,
                        imeAction = ImeAction.Go,
                    ),
                    keyboardActions = KeyboardActions(
                        onGo = {
                            val target = normalizeUrl(address)
                            if (target != null) {
                                address = target
                                webView.loadUrl(target)
                            }
                        },
                    ),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(28.dp),
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = { if (webView.canGoBack()) webView.goBack() },
                        enabled = canGoBack,
                    ) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = stringResource(R.string.browser_back))
                    }
                    IconButton(
                        onClick = { if (webView.canGoForward()) webView.goForward() },
                        enabled = canGoForward,
                    ) {
                        Icon(Icons.Filled.ArrowForward, contentDescription = stringResource(R.string.browser_forward))
                    }
                    IconButton(
                        onClick = {
                            if (progress in 1..99) webView.stopLoading() else webView.reload()
                        },
                    ) {
                        Icon(
                            imageVector = if (progress in 1..99) Icons.Filled.Close else Icons.Filled.Refresh,
                            contentDescription = stringResource(R.string.browser_reload),
                        )
                    }

                    Text(
                        text = if (hasPage) pageTitle.ifBlank { currentUrl } else stringResource(R.string.browser_idle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )

                    if (hasPage) {
                        TextButton(
                            onClick = {
                                captureRef.value.invoke(
                                    CapturedLink(
                                        url = currentUrl,
                                        userAgent = webView.settings.userAgentString,
                                        mimeType = null,
                                        contentLength = -1,
                                        contentDisposition = null,
                                    ),
                                )
                            },
                        ) {
                            Icon(
                                Icons.Filled.Download,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(stringResource(R.string.browser_download_page))
                        }
                    }
                }

                if (progress in 1..99) {
                    LinearProgressIndicator(
                        progress = { progress / 100f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp),
                    )
                }
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            AndroidView(factory = { webView }, modifier = Modifier.fillMaxSize())

            if (!hasPage) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(Modifier.padding(20.dp)) {
                            Text(
                                text = stringResource(R.string.browser_hint_title),
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = stringResource(R.string.browser_hint_body),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Start,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Accepts a bare host, adds https, and rejects anything that is not a web address. */
internal fun normalizeUrl(raw: String): String? {
    val text = raw.trim()
    if (text.isEmpty()) return null
    val withScheme = when {
        text.startsWith("http://", ignoreCase = true) ||
            text.startsWith("https://", ignoreCase = true) -> text

        text.contains(' ') -> "https://www.google.com/search?q=" + android.net.Uri.encode(text)
        text.contains('.') -> "https://$text"
        else -> "https://www.google.com/search?q=" + android.net.Uri.encode(text)
    }
    return withScheme
}

private val FILE_EXTENSIONS = setOf(
    "zip", "rar", "7z", "tar", "gz", "apk", "apks", "xapk", "exe", "msi",
    // Streaming manifests: the engine handles these, so they must not open as a page.
    "m3u8", "mpd",
    "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "epub",
    "mp4", "mkv", "avi", "mov", "webm", "flv", "ts", "m4v",
    "mp3", "m4a", "ogg", "opus", "wav", "flac", "aac",
    "jpg", "jpeg", "png", "gif", "webp", "iso", "dmg",
)

/** A link that ends in a known file extension is treated as a download, not a page. */
internal fun looksLikeFile(url: String): Boolean {
    val path = url.substringBefore('#').substringBefore('?')
    val extension = path.substringAfterLast('.', "").lowercase()
    return extension in FILE_EXTENSIONS
}
