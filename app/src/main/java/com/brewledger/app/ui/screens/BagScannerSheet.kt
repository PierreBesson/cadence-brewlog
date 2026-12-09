package com.brewledger.app.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.brewledger.app.scanner.BagImageLoader
import com.brewledger.app.scanner.BagScanResult
import com.brewledger.app.scanner.BagScanStage
import com.brewledger.app.scanner.BagSide
import com.brewledger.app.scanner.CoffeeBagScanCoordinator
import com.brewledger.app.ui.i18n.LocalStrings
import com.brewledger.app.ui.theme.DialedInGreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BagScannerSheet(
    coordinator: CoffeeBagScanCoordinator,
    onDismiss: () -> Unit,
    onScanComplete: (BagScanResult) -> Unit
) {
    val strings = LocalStrings.current
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var imageUris by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var pendingCaptureUri by remember { mutableStateOf<Uri?>(null) }
    var previews by remember { mutableStateOf<Map<Uri, Bitmap>>(emptyMap()) }

    var isScanning by remember { mutableStateOf(false) }
    var scanStage by remember { mutableStateOf(BagScanStage.IDLE) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(imageUris) {
        val currentSet = imageUris.toSet()
        // Recycle removed bitmaps
        val removed = previews.filterKeys { it !in currentSet }
        removed.values.forEach { it.recycle() }
        val kept = previews.filterKeys { it in currentSet }.toMutableMap()
        // Decode newly added URIs
        imageUris.forEach { uri ->
            if (uri !in kept) {
                val bmp = withContext(Dispatchers.IO) {
                    BagImageLoader.decodeScaledBitmap(context, uri, 640)
                }
                if (bmp != null) kept[uri] = bmp
            }
        }
        previews = kept
    }

    DisposableEffect(Unit) {
        onDispose {
            previews.values.forEach { it.recycle() }
        }
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCaptureUri
        if (success && uri != null) {
            errorMessage = null
            imageUris = (imageUris + uri).distinct()
        }
        pendingCaptureUri = null
    }

    val galleryPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 5)
    ) { uris ->
        if (uris.isNotEmpty()) {
            errorMessage = null
            imageUris = (imageUris + uris).distinct()
        }
    }

    fun launchCamera() {
        val uri = runCatching { BagImageLoader.createTempCaptureUri(context, BagSide.FRONT) }.getOrNull()
        if (uri == null) {
            Toast.makeText(context, "Unable to open camera", Toast.LENGTH_SHORT).show()
            return
        }
        pendingCaptureUri = uri
        runCatching {
            takePictureLauncher.launch(uri)
        }.onFailure {
            pendingCaptureUri = null
            Toast.makeText(context, "Camera not available on this device", Toast.LENGTH_SHORT).show()
        }
    }

    fun launchGallery() {
        galleryPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    ModalBottomSheet(
        onDismissRequest = {
            if (!isScanning) {
                coordinator.cleanupTempFiles()
                onDismiss()
            }
        },
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DocumentScanner,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier
                                .padding(8.dp)
                                .size(22.dp)
                        )
                    }
                    Column {
                        Text(
                            text = strings.scanBagTitle,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = strings.scanBagSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (!isScanning) {
                    IconButton(onClick = {
                        coordinator.cleanupTempFiles()
                        onDismiss()
                    }) {
                        Icon(Icons.Filled.Close, contentDescription = strings.cancelLabel)
                    }
                }
            }

            // Add Photos Controls (Camera + Multi-pick Gallery, no recto/verso distinction)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FilledTonalButton(
                    onClick = { launchCamera() },
                    enabled = !isScanning,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.CameraAlt,
                        contentDescription = strings.takePhotoCta,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(strings.takePhotoCta, maxLines = 1)
                }
                FilledTonalButton(
                    onClick = { launchGallery() },
                    enabled = !isScanning,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.PhotoLibrary,
                        contentDescription = strings.pickGalleryCta,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(strings.pickGalleryCta, maxLines = 1)
                }
            }

            // Uploaded Photos Strip — hidden when empty (no placeholder that looks like an upload button)
            if (imageUris.isNotEmpty()) {
                val accentColor = MaterialTheme.colorScheme.primary
                val secondaryColor = MaterialTheme.colorScheme.secondary
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    imageUris.forEachIndexed { idx, uri ->
                        val bmp = previews[uri]
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(
                                width = if (isScanning) 1.5.dp else 1.dp,
                                color = if (isScanning) accentColor else DialedInGreen.copy(alpha = 0.65f)
                            ),
                            modifier = Modifier
                                .width(116.dp)
                                .aspectRatio(0.78f)
                        ) {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                if (bmp != null) {
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = "Photo ${idx + 1}",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                if (isScanning) {
                                    BagScanLaserOverlay(
                                        accentColor = accentColor,
                                        glowColor = secondaryColor,
                                        phaseOffset = (idx * 0.25f) % 1f,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Surface(
                                        shape = CircleShape,
                                        color = Color.Black.copy(alpha = 0.55f),
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(6.dp)
                                            .size(26.dp)
                                    ) {
                                        IconButton(
                                            onClick = { imageUris = imageUris.filterNot { it == uri } },
                                            modifier = Modifier.fillMaxSize()
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Close,
                                                contentDescription = "Remove photo",
                                                tint = Color.White,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Animated Scanning Status Banner
            AnimatedVisibility(
                visible = isScanning,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                val statusText = when (scanStage) {
                    BagScanStage.READING_LABELS -> strings.scanningReadingLabels
                    BagScanStage.ANALYZING_AI -> strings.scanningAnalyzingAi
                    BagScanStage.PARSING_PROFILE -> strings.scanningParsingProfile
                    BagScanStage.IDLE -> strings.scanningReadingLabels
                }
                ScanningStatusPill(statusText = statusText)
            }

            // Error banner
            if (!errorMessage.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = errorMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }
            }

            // Bottom Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        coordinator.cleanupTempFiles()
                        onDismiss()
                    },
                    enabled = !isScanning,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(0.9f)
                ) {
                    Text(strings.cancelLabel)
                }
                Button(
                    onClick = {
                        if (imageUris.isEmpty()) return@Button
                        errorMessage = null
                        isScanning = true
                        scanStage = BagScanStage.READING_LABELS
                        coroutineScope.launch {
                            val startMs = System.currentTimeMillis()
                            val result = runCatching {
                                coordinator.scanBagImages(
                                    imageUris = imageUris,
                                    onStageChanged = { stage -> scanStage = stage }
                                )
                            }
                            // Ensure the laser sweep animation is smoothly visible for at least 850ms
                            val elapsed = System.currentTimeMillis() - startMs
                            if (elapsed < 850L) {
                                delay(850L - elapsed)
                            }
                            isScanning = false
                            scanStage = BagScanStage.IDLE

                            result.onSuccess { scanResult ->
                                if (scanResult.combinedRawText.isBlank() &&
                                    scanResult.draft.populatedFieldCount() == 0
                                ) {
                                    errorMessage = strings.scanNoTextFound
                                } else {
                                    coordinator.cleanupTempFiles()
                                    onScanComplete(scanResult)
                                }
                            }.onFailure {
                                errorMessage = strings.scanNoTextFound
                            }
                        }
                    },
                    enabled = !isScanning && imageUris.isNotEmpty(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1.3f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(strings.analyzeBagCta)
                }
            }
            Spacer(Modifier.height(14.dp))
        }
    }
}

@Composable
private fun BagPhotoSlotCard(
    title: String,
    subtitle: String?,
    bitmap: Bitmap?,
    isScanning: Boolean,
    phaseOffset: Float,
    enabled: Boolean,
    cameraLabel: String,
    galleryLabel: String,
    onCameraClick: () -> Unit,
    onGalleryClick: () -> Unit,
    onClearClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accentColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val outlineColor = MaterialTheme.colorScheme.outlineVariant

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            width = if (isScanning) 1.5.dp else 1.dp,
            color = when {
                isScanning -> accentColor
                bitmap != null -> DialedInGreen.copy(alpha = 0.65f)
                else -> outlineColor
            }
        ),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Slot title + checkmark
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (bitmap != null && !isScanning) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = null,
                        tint = DialedInGreen,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            // Preview / Viewfinder Frame
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.78f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center
            ) {
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    if (isScanning) {
                        BagScanLaserOverlay(
                            accentColor = accentColor,
                            glowColor = secondaryColor,
                            phaseOffset = phaseOffset,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else if (enabled) {
                        Surface(
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.55f),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(6.dp)
                                .size(26.dp)
                        ) {
                            IconButton(
                                onClick = onClearClick,
                                modifier = Modifier.fillMaxSize()
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Remove photo",
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                } else {
                    // Empty viewfinder frame with subtle corner brackets
                    ViewfinderCornersCanvas(
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(14.dp)
                    )
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CameraAlt,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier.size(28.dp)
                        )
                        Text(
                            text = title,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            // Camera + Gallery Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilledTonalButton(
                    onClick = onCameraClick,
                    enabled = enabled,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.CameraAlt,
                        contentDescription = cameraLabel,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = cameraLabel,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                OutlinedButton(
                    onClick = onGalleryClick,
                    enabled = enabled,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.PhotoLibrary,
                        contentDescription = galleryLabel,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = galleryLabel,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Animated laser sweep + trailing light curtain + pulsing viewfinder brackets +
 * floating OCR detection reticles drawn smoothly over the coffee bag thumbnail.
 */
@Composable
private fun BagScanLaserOverlay(
    accentColor: Color,
    glowColor: Color,
    phaseOffset: Float,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "bag-scan-laser")

    val rawSweep by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "laser-sweep"
    )
    // Shift phase smoothly for staggered front/back motion
    val sweepFraction = ((rawSweep + phaseOffset) % 1f).let { shifted ->
        if (phaseOffset == 0f) rawSweep else if (shifted <= 0.5f) shifted * 2f else (1f - shifted) * 2f
    }

    val bracketPulse by transition.animateFloat(
        initialValue = 0.55f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "bracket-pulse"
    )

    val reticlePhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "reticle-phase"
    )

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // Subtle dark scrim so the luminous laser pops cleanly over light/dark bags
        drawRect(color = Color.Black.copy(alpha = 0.24f))

        // Subtle horizontal tech-grid lines
        val gridRows = 8
        for (i in 1 until gridRows) {
            val gy = h * i / gridRows
            drawLine(
                color = Color.White.copy(alpha = 0.08f),
                start = Offset(0f, gy),
                end = Offset(w, gy),
                strokeWidth = 1f
            )
        }

        // Laser beam position
        val beamY = (0.08f + sweepFraction * 0.84f) * h
        val trailHeight = h * 0.24f

        // Trailing luminous gradient curtain above the beam
        val trailTop = (beamY - trailHeight).coerceAtLeast(0f)
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.Transparent,
                    glowColor.copy(alpha = 0.18f),
                    accentColor.copy(alpha = 0.48f)
                ),
                startY = trailTop,
                endY = beamY
            ),
            topLeft = Offset(0f, trailTop),
            size = Size(w, beamY - trailTop)
        )

        // Soft ambient glow below the beam
        val belowEnd = (beamY + h * 0.06f).coerceAtMost(h)
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    accentColor.copy(alpha = 0.30f),
                    Color.Transparent
                ),
                startY = beamY,
                endY = belowEnd
            ),
            topLeft = Offset(0f, beamY),
            size = Size(w, belowEnd - beamY)
        )

        // Glowing outer laser line
        drawLine(
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color.Transparent,
                    accentColor.copy(alpha = 0.85f),
                    Color.White,
                    accentColor.copy(alpha = 0.85f),
                    Color.Transparent
                )
            ),
            start = Offset(0f, beamY),
            end = Offset(w, beamY),
            strokeWidth = 6.dp.toPx(),
            cap = StrokeCap.Round
        )

        // Crisp white-hot laser core
        drawLine(
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color.Transparent,
                    Color.White.copy(alpha = 0.95f),
                    Color.White,
                    Color.White.copy(alpha = 0.95f),
                    Color.Transparent
                )
            ),
            start = Offset(w * 0.04f, beamY),
            end = Offset(w * 0.96f, beamY),
            strokeWidth = 2.dp.toPx(),
            cap = StrokeCap.Round
        )

        // Animated OCR "token lock" bounding boxes shimmering near the beam
        val reticles = listOf(
            Triple(0.16f, 0.26f, 0.42f),
            Triple(0.32f, 0.48f, 0.50f),
            Triple(0.18f, 0.68f, 0.36f)
        )
        reticles.forEachIndexed { idx, (rx, ry, rw) ->
            val boxCenterY = ry * h
            val distance = kotlin.math.abs(boxCenterY - beamY) / h
            val proximityAlpha = (1f - (distance / 0.22f)).coerceIn(0f, 1f)
            val shimmer = ((kotlin.math.sin((reticlePhase + idx * 0.33f) * 2.0 * Math.PI) + 1.0) / 2.0).toFloat()
            val alpha = (proximityAlpha * (0.45f + 0.55f * shimmer)).coerceIn(0f, 0.9f)
            if (alpha > 0.05f) {
                drawRoundRect(
                    color = Color.White.copy(alpha = alpha),
                    topLeft = Offset(rx * w, (ry - 0.035f) * h),
                    size = Size(rw * w, h * 0.07f),
                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                    style = Stroke(width = 1.5.dp.toPx())
                )
            }
        }

        // Pulsing corner viewfinder brackets
        val pad = 10.dp.toPx()
        val cornerLen = (w * 0.16f).coerceAtLeast(14.dp.toPx())
        val strokePx = 2.5.dp.toPx()
        val bracketColor = Color.White.copy(alpha = bracketPulse)

        // Top-left
        drawLine(bracketColor, Offset(pad, pad), Offset(pad + cornerLen, pad), strokePx, StrokeCap.Round)
        drawLine(bracketColor, Offset(pad, pad), Offset(pad, pad + cornerLen), strokePx, StrokeCap.Round)
        // Top-right
        drawLine(bracketColor, Offset(w - pad, pad), Offset(w - pad - cornerLen, pad), strokePx, StrokeCap.Round)
        drawLine(bracketColor, Offset(w - pad, pad), Offset(w - pad, pad + cornerLen), strokePx, StrokeCap.Round)
        // Bottom-left
        drawLine(bracketColor, Offset(pad, h - pad), Offset(pad + cornerLen, h - pad), strokePx, StrokeCap.Round)
        drawLine(bracketColor, Offset(pad, h - pad), Offset(pad, h - pad - cornerLen), strokePx, StrokeCap.Round)
        // Bottom-right
        drawLine(bracketColor, Offset(w - pad, h - pad), Offset(w - pad - cornerLen, h - pad), strokePx, StrokeCap.Round)
        drawLine(bracketColor, Offset(w - pad, h - pad), Offset(w - pad, h - pad - cornerLen), strokePx, StrokeCap.Round)
    }
}

@Composable
private fun ViewfinderCornersCanvas(
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val len = (w * 0.22f).coerceAtLeast(12.dp.toPx())
        val stroke = 2.dp.toPx()

        drawLine(color, Offset(0f, 0f), Offset(len, 0f), stroke, StrokeCap.Round)
        drawLine(color, Offset(0f, 0f), Offset(0f, len), stroke, StrokeCap.Round)

        drawLine(color, Offset(w, 0f), Offset(w - len, 0f), stroke, StrokeCap.Round)
        drawLine(color, Offset(w, 0f), Offset(w, len), stroke, StrokeCap.Round)

        drawLine(color, Offset(0f, h), Offset(len, h), stroke, StrokeCap.Round)
        drawLine(color, Offset(0f, h), Offset(0f, h - len), stroke, StrokeCap.Round)

        drawLine(color, Offset(w, h), Offset(w - len, h), stroke, StrokeCap.Round)
        drawLine(color, Offset(w, h), Offset(w, h - len), stroke, StrokeCap.Round)
    }
}

@Composable
private fun ScanningStatusPill(statusText: String) {
    val transition = rememberInfiniteTransition(label = "scan-status-dots")
    val dot1 by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(550, delayMillis = 0, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dot1"
    )
    val dot2 by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(550, delayMillis = 160, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dot2"
    )
    val dot3 by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(550, delayMillis = 320, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dot3"
    )

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.AutoAwesome,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = statusText,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf(dot1, dot2, dot3).forEach { alpha ->
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = alpha))
                    )
                }
            }
        }
    }
}
