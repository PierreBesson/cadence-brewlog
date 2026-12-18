package com.brewledger.app.ui.screens

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.webkit.DownloadListener
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.brewledger.app.data.ShotProfileEntity
import com.brewledger.app.meticulous.MetProfilesClient
import com.brewledger.app.ui.i18n.AppLanguage
import com.brewledger.app.ui.i18n.LocalStrings
import com.brewledger.app.ui.theme.DialedInGreen
import kotlinx.coroutines.launch
import java.util.Locale

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun MetProfilesBrowserDialog(
    meticulousConfigured: Boolean,
    onDismiss: () -> Unit,
    onImportProfile: suspend (urlOrUuid: String, pushToMachine: Boolean) -> Result<ShotProfileEntity>,
    onEditProfile: (ShotProfileEntity) -> Unit,
    onUseProfile: (ShotProfileEntity) -> Unit
) {
    val strings = LocalStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var canGoBack by remember { mutableStateOf(false) }
    var currentUrl by remember { mutableStateOf(MetProfilesClient.DEFAULT_BASE_URL) }
    var detectedUuid by remember { mutableStateOf<String?>(null) }
    var loadProgress by remember { mutableIntStateOf(0) }
    var pushToMachine by remember(meticulousConfigured) { mutableStateOf(meticulousConfigured) }
    var isImporting by remember { mutableStateOf(false) }
    var importedProfile by remember { mutableStateOf<ShotProfileEntity?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun updateNavigationState(view: WebView?, url: String?) {
        canGoBack = view?.canGoBack() ?: false
        val resolvedUrl = url?.takeIf { it.isNotBlank() } ?: view?.url.orEmpty()
        if (resolvedUrl.isNotBlank()) {
            currentUrl = resolvedUrl
            val nextUuid = MetProfilesClient.extractProfileUuid(resolvedUrl)
            if (nextUuid != detectedUuid) {
                detectedUuid = nextUuid
                importedProfile = null
                errorMessage = null
            }
        }
    }

    fun triggerImport(uuidOrUrl: String) {
        if (isImporting) return
        scope.launch {
            isImporting = true
            errorMessage = null
            val res = onImportProfile(uuidOrUrl, pushToMachine && meticulousConfigured)
            res.onSuccess { entity ->
                importedProfile = entity
            }.onFailure { err ->
                errorMessage = err.message ?: "Import failed"
            }
            isImporting = false
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.apply {
                stopLoading()
                destroy()
            }
            webViewRef = null
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        BackHandler(enabled = canGoBack) {
            webViewRef?.goBack()
        }

        Surface(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding(),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Top Browser Toolbar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    IconButton(
                        onClick = { webViewRef?.goBack() },
                        enabled = canGoBack
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 4.dp)
                    ) {
                        Text(
                            text = "metprofiles.link",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val displayPath = remember(currentUrl, detectedUuid) {
                            detectedUuid?.let { "/profile/${it.take(8)}…" }
                                ?: Uri.parse(currentUrl).path?.ifBlank { "/" }
                                ?: "/"
                        }
                        Text(
                            text = displayPath,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = {
                            webViewRef?.loadUrl(MetProfilesClient.DEFAULT_BASE_URL)
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Home,
                            contentDescription = "Home"
                        )
                    }
                    IconButton(
                        onClick = { webViewRef?.reload() }
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "Refresh"
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = strings.dismissLabel
                        )
                    }
                }

                if (loadProgress in 1..99) {
                    LinearProgressIndicator(
                        progress = { loadProgress / 100f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                    )
                } else {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                }

                // Embedded Browser Content
                AndroidView(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    factory = { ctx ->
                        WebView(ctx).apply {
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.loadsImagesAutomatically = true
                            settings.useWideViewPort = true
                            settings.loadWithOverviewMode = true
                            settings.builtInZoomControls = true
                            settings.displayZoomControls = false

                            webChromeClient = object : WebChromeClient() {
                                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                    loadProgress = newProgress
                                }
                            }

                            webViewClient = object : WebViewClient() {
                                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                    super.onPageStarted(view, url, favicon)
                                    updateNavigationState(view, url)
                                }

                                override fun doUpdateVisitedHistory(
                                    view: WebView?,
                                    url: String?,
                                    isReload: Boolean
                                ) {
                                    super.doUpdateVisitedHistory(view, url, isReload)
                                    updateNavigationState(view, url)
                                }

                                override fun onPageFinished(view: WebView?, url: String?) {
                                    super.onPageFinished(view, url)
                                    updateNavigationState(view, url)
                                }

                                override fun shouldOverrideUrlLoading(
                                    view: WebView?,
                                    request: WebResourceRequest?
                                ): Boolean {
                                    val reqUri = request?.url ?: return false
                                    val raw = reqUri.toString()
                                    val reqUuid = MetProfilesClient.extractProfileUuid(raw)
                                    if (raw.contains("/api/profiles/", ignoreCase = true) && reqUuid != null) {
                                        triggerImport(reqUuid)
                                        return true
                                    }
                                    val host = reqUri.host?.lowercase(Locale.US).orEmpty()
                                    if (host == "metprofiles.link" || host.endsWith(".metprofiles.link")) {
                                        return false
                                    }
                                    return try {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, reqUri))
                                        true
                                    } catch (_: Exception) {
                                        true
                                    }
                                }
                            }

                            setDownloadListener(
                                DownloadListener { url, _, _, _, _ ->
                                    MetProfilesClient.extractProfileUuid(url)?.let { uuid ->
                                        triggerImport(uuid)
                                    }
                                }
                            )

                            webViewRef = this
                            loadUrl(MetProfilesClient.DEFAULT_BASE_URL)
                        }
                    },
                    update = { view ->
                        webViewRef = view
                    }
                )

                // Sticky Bottom Import Controls
                Surface(
                    tonalElevation = 4.dp,
                    shadowElevation = 6.dp,
                    color = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        importedProfile?.let { imported ->
                            val editLabel = when (strings.language) {
                                AppLanguage.FRENCH -> "Modifier"
                                AppLanguage.CHINESE -> "编辑"
                                AppLanguage.ENGLISH -> "Edit"
                            }
                            val useLabel = when (strings.language) {
                                AppLanguage.FRENCH -> "Utiliser"
                                AppLanguage.CHINESE -> "使用"
                                AppLanguage.ENGLISH -> "Use"
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = DialedInGreen.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, DialedInGreen.copy(alpha = 0.5f))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = null,
                                        tint = DialedInGreen,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = imported.name,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = DialedInGreen,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedButton(
                                        onClick = { onEditProfile(imported) },
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Text(editLabel, style = MaterialTheme.typography.labelMedium)
                                    }
                                    FilledTonalButton(
                                        onClick = { onUseProfile(imported) },
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Text(useLabel, style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        }

                        errorMessage?.let { err ->
                            Text(
                                text = err,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        val activeUuid = detectedUuid
                        if (activeUuid != null) {
                            if (meticulousConfigured) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { pushToMachine = !pushToMachine }
                                        .padding(horizontal = 4.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Checkbox(
                                        checked = pushToMachine,
                                        onCheckedChange = { pushToMachine = it }
                                    )
                                    Text(
                                        text = strings.meticulousSaveToMachineLabel,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }

                            Button(
                                onClick = { triggerImport(activeUuid) },
                                enabled = !isImporting,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                if (isImporting) {
                                    CircularProgressIndicator(
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(16.dp),
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                    Spacer(Modifier.width(8.dp))
                                } else {
                                    Icon(
                                        imageVector = Icons.Filled.CloudDownload,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                }
                                Text(strings.meticulousImportProfileCta)
                            }
                        } else {
                            val browseHint = when (strings.language) {
                                AppLanguage.FRENCH ->
                                    "Ouvrez un profil puis touchez « ${strings.meticulousImportProfileCta} » (ou le téléchargement du site)."
                                AppLanguage.CHINESE ->
                                    "点开任意配方即可点击「${strings.meticulousImportProfileCta}」导入。"
                                AppLanguage.ENGLISH ->
                                    "Tap any profile page or its download button to import it directly."
                            }
                            Text(
                                text = browseHint,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
