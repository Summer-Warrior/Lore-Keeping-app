package io.summerwarrior.loreweaver.ui.components

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.summerwarrior.loreweaver.data.repository.ExternalSourceKind
import io.summerwarrior.loreweaver.ui.theme.ArcaneViolet
import io.summerwarrior.loreweaver.ui.theme.AstrolabeGold
import io.summerwarrior.loreweaver.ui.theme.ConcordatEmerald
import io.summerwarrior.loreweaver.ui.theme.DeepTwilightSurface
import io.summerwarrior.loreweaver.ui.theme.ElevatedCodexCard
import io.summerwarrior.loreweaver.ui.theme.GlassBorderSubtle
import io.summerwarrior.loreweaver.ui.theme.MeridianCyan
import io.summerwarrior.loreweaver.ui.theme.MutedStarlight
import io.summerwarrior.loreweaver.ui.theme.ObsidianNight
import io.summerwarrior.loreweaver.ui.theme.ParchmentWhite
import org.json.JSONObject
import org.json.JSONTokener

private data class BrowserQuickBookmark(
    val label: String,
    val url: String
)

private val QUICK_SOURCE_BOOKMARKS = listOf(
    BrowserQuickBookmark("FanFiction.net", "https://www.fanfiction.net/"),
    BrowserQuickBookmark("Google Docs", "https://docs.google.com/"),
    BrowserQuickBookmark("Fandom Wikis", "https://community.fandom.com/"),
    BrowserQuickBookmark("Wikipedia", "https://en.wikipedia.org/")
)

private fun normalizeBrowserUrl(raw: String): String {
    val trimmed = raw.trim()
    return when {
        trimmed.isBlank() -> "https://www.fanfiction.net/"
        trimmed.startsWith("https://", ignoreCase = true) -> trimmed
        trimmed.startsWith("http://", ignoreCase = true) -> trimmed
        else -> "https://$trimmed"
    }
}

private const val DOM_CAPTURE_JS = """
(function() {
  try {
    var host = (window.location.hostname || '').toLowerCase();
    var href = window.location.href || '';
    var title = document.title || '';
    var text = '';
    var provider = host || 'Web Page';
    var kind = 'PERSONAL_WIKI';

    if (host.indexOf('fanfiction.net') !== -1) {
      kind = 'FANFICTION_NET';
      provider = 'FanFiction.net';
      var profile = document.getElementById('profile_top');
      var story = document.getElementById('storytext') || document.querySelector('.storytextp, .storycontent');
      var bTitle = profile ? profile.querySelector('b.xcontrast_txt') : null;
      if (bTitle && bTitle.innerText) { title = bTitle.innerText.trim(); }
      else { title = title.replace(/\s*\|\s*FanFiction.*$/i, '').trim(); }
      var meta = profile ? profile.innerText.trim() : '';
      var body = story ? story.innerText.trim() : (document.body ? document.body.innerText.trim() : '');
      text = (meta ? ('Story Metadata: ' + meta.slice(0, 500) + '\n\n') : '') + body;
    } else if (host.indexOf('docs.google.com') !== -1) {
      kind = 'GOOGLE_DOCS';
      provider = 'Google Docs';
      var docTitleInput = document.querySelector('.docs-title-input');
      if (docTitleInput && docTitleInput.value) { title = docTitleInput.value.trim(); }
      else { title = title.replace(/\s*-\s*Google Docs.*$/i, '').trim(); }
      var pages = document.querySelectorAll('.kix-page-paginated');
      if (pages && pages.length > 0) {
        var acc = [];
        for (var i = 0; i < pages.length; i++) { acc.push(pages[i].innerText); }
        text = acc.join('\n\n').trim();
      } else {
        var editor = document.querySelector('.kix-appview-editor') || document.getElementById('contents') || document.body;
        text = editor ? editor.innerText.trim() : '';
      }
    } else {
      var mwTitle = document.getElementById('firstHeading');
      if (mwTitle && mwTitle.innerText) { title = mwTitle.innerText.trim(); }
      var wikiRoot = document.getElementById('mw-content-text') ||
        document.querySelector('.mw-parser-output') ||
        document.querySelector('article') ||
        document.querySelector('main') ||
        document.body;
      text = wikiRoot ? wikiRoot.innerText.trim() : '';
    }

    return JSON.stringify({
      title: (title || 'Imported Lore').slice(0, 120),
      url: href,
      text: (text || '').slice(0, 6000),
      provider: provider,
      kind: kind
    });
  } catch (e) {
    return JSON.stringify({
      title: document.title || 'Captured Page',
      url: window.location.href || '',
      text: (document.body ? document.body.innerText : '').slice(0, 6000),
      provider: window.location.hostname || 'In-App Browser',
      kind: 'PERSONAL_WIKI'
    });
  }
})();
"""

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun SourceWebViewImporterDialog(
    initialUrl: String,
    readerTitle: String? = null,
    isReaderMode: Boolean = false,
    onSaveBookmarkLink: ((title: String, url: String) -> Unit)? = null,
    onDismiss: () -> Unit,
    onCapturedSource: (
        title: String,
        url: String,
        extractedText: String,
        provider: String,
        sourceKind: ExternalSourceKind
    ) -> Unit
) {
    val context = LocalContext.current
    val startingUrl = remember(initialUrl) { normalizeBrowserUrl(initialUrl) }
    var urlInput by remember(startingUrl) { mutableStateOf(startingUrl) }
    var currentPageUrl by remember(startingUrl) { mutableStateOf(startingUrl) }
    var currentPageTitle by remember(readerTitle) {
        mutableStateOf(readerTitle?.takeIf { it.isNotBlank() } ?: "Loading page...")
    }
    var progress by remember { mutableIntStateOf(0) }
    var canGoBack by remember { mutableStateOf(false) }
    var canGoForward by remember { mutableStateOf(false) }
    var isCapturing by remember { mutableStateOf(false) }

    val webView = remember {
        WebView(context).apply {
            CookieManager.getInstance().setAcceptCookie(true)
            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.loadsImagesAutomatically = true
            settings.useWideViewPort = true
            settings.loadWithOverviewMode = true
            settings.builtInZoomControls = true
            settings.displayZoomControls = false
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest?
                ): Boolean {
                    val uri = request?.url ?: return false
                    val scheme = uri.scheme?.lowercase().orEmpty()
                    return scheme != "http" && scheme != "https"
                }

                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                    if (!url.isNullOrBlank()) {
                        currentPageUrl = url
                        urlInput = url
                    }
                    canGoBack = view?.canGoBack() == true
                    canGoForward = view?.canGoForward() == true
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    if (!url.isNullOrBlank()) {
                        currentPageUrl = url
                        urlInput = url
                    }
                    currentPageTitle = view?.title?.takeIf { it.isNotBlank() } ?: "Loaded Page"
                    canGoBack = view?.canGoBack() == true
                    canGoForward = view?.canGoForward() == true
                }
            }
            webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                    progress = newProgress
                }

                override fun onReceivedTitle(view: WebView?, title: String?) {
                    if (!title.isNullOrBlank()) {
                        currentPageTitle = title
                    }
                }
            }
            loadUrl(startingUrl)
        }
    }

    DisposableEffect(webView) {
        onDispose {
            webView.stopLoading()
            webView.destroy()
        }
    }

    BackHandler(enabled = canGoBack) {
        webView.goBack()
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = ObsidianNight,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .testTag("source_webview_importer_dialog")
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Top Browser Bar
                Surface(
                    color = DeepTwilightSurface,
                    border = BorderStroke(1.dp, GlassBorderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                IconButton(
                                    onClick = onDismiss,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("webview_close_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Close In-App Browser",
                                        tint = MutedStarlight
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = currentPageTitle,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = ParchmentWhite,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (isReaderMode) {
                                            "In-App WebView Reader • Browse chapters or tap Capture to import"
                                        } else {
                                            "Browse to your Wiki, Google Doc, or FanFiction.net chapter & tap Capture"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MeridianCyan,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { webView.goBack() },
                                    enabled = canGoBack,
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = "Back",
                                        tint = if (canGoBack) ParchmentWhite else MutedStarlight.copy(alpha = 0.35f)
                                    )
                                }
                                IconButton(
                                    onClick = { webView.goForward() },
                                    enabled = canGoForward,
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                        contentDescription = "Forward",
                                        tint = if (canGoForward) ParchmentWhite else MutedStarlight.copy(alpha = 0.35f)
                                    )
                                }
                                IconButton(
                                    onClick = { webView.reload() },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Refresh,
                                        contentDescription = "Reload",
                                        tint = AstrolabeGold
                                    )
                                }
                            }
                        }

                        // Address Input + Go
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = urlInput,
                                onValueChange = { urlInput = it },
                                singleLine = true,
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Language,
                                        contentDescription = null,
                                        tint = MeridianCyan,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                placeholder = { Text("https://www.fanfiction.net/s/... or docs.google.com/...") },
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = MeridianCyan,
                                    unfocusedBorderColor = GlassBorderSubtle,
                                    focusedContainerColor = ObsidianNight,
                                    unfocusedContainerColor = ObsidianNight
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("webview_url_input")
                            )
                            Button(
                                onClick = {
                                    val target = normalizeBrowserUrl(urlInput)
                                    webView.loadUrl(target)
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ElevatedCodexCard,
                                    contentColor = AstrolabeGold
                                ),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("webview_go_button")
                            ) {
                                Text("Go", fontWeight = FontWeight.Bold)
                            }
                        }

                        // Quick Source Bookmarks
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            QUICK_SOURCE_BOOKMARKS.forEach { bookmark ->
                                FilterChip(
                                    selected = currentPageUrl.contains(
                                        bookmark.url.removePrefix("https://").substringBefore("/"),
                                        ignoreCase = true
                                    ),
                                    onClick = {
                                        urlInput = bookmark.url
                                        webView.loadUrl(bookmark.url)
                                    },
                                    label = { Text(bookmark.label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = ArcaneViolet.copy(alpha = 0.25f),
                                        selectedLabelColor = AstrolabeGold
                                    )
                                )
                            }
                        }
                    }
                }

                if (progress in 1..99) {
                    LinearProgressIndicator(
                        progress = { progress / 100f },
                        color = MeridianCyan,
                        trackColor = DeepTwilightSurface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                    )
                }

                // Embedded Android WebView
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    AndroidView(
                        factory = { webView },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // Bottom Capture & Optional Bookmark Bar
                Surface(
                    color = DeepTwilightSurface,
                    border = BorderStroke(1.dp, GlassBorderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (onSaveBookmarkLink != null) {
                            OutlinedButton(
                                onClick = {
                                    onSaveBookmarkLink(currentPageTitle, currentPageUrl)
                                },
                                border = BorderStroke(1.dp, AstrolabeGold.copy(alpha = 0.7f)),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("webview_save_bookmark_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.BookmarkAdd,
                                    contentDescription = "Save current URL to Sidebar",
                                    tint = AstrolabeGold,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Save Link",
                                    color = AstrolabeGold,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Button(
                            onClick = {
                                isCapturing = true
                                webView.evaluateJavascript(DOM_CAPTURE_JS) { rawResult ->
                                    isCapturing = false
                                    val jsonString = runCatching {
                                        val parsed = JSONTokener(rawResult).nextValue()
                                        parsed as? String ?: rawResult
                                    }.getOrDefault(rawResult.orEmpty())

                                    val obj = runCatching { JSONObject(jsonString) }.getOrNull()
                                    if (obj != null) {
                                        val title = obj.optString("title", currentPageTitle)
                                        val url = obj.optString("url", currentPageUrl)
                                        val text = obj.optString("text", "")
                                        val provider = obj.optString("provider", "In-App Browser")
                                        val kind = when (obj.optString("kind", "")) {
                                            ExternalSourceKind.FANFICTION_NET.name -> ExternalSourceKind.FANFICTION_NET
                                            ExternalSourceKind.GOOGLE_DOCS.name -> ExternalSourceKind.GOOGLE_DOCS
                                            else -> ExternalSourceKind.PERSONAL_WIKI
                                        }
                                        onCapturedSource(title, url, text, provider, kind)
                                    } else {
                                        onCapturedSource(
                                            currentPageTitle,
                                            currentPageUrl,
                                            "",
                                            "In-App Browser",
                                            ExternalSourceKind.PERSONAL_WIKI
                                        )
                                    }
                                }
                            },
                            enabled = !isCapturing,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ConcordatEmerald,
                                contentColor = ObsidianNight
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("webview_capture_import_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.DownloadDone,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isCapturing) {
                                    "Extracting..."
                                } else if (isReaderMode) {
                                    "Capture & Import"
                                } else {
                                    "Capture Story / Page & Import"
                                },
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
