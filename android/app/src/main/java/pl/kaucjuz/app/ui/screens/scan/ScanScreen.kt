package pl.kaucjuz.app.ui.screens.scan

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.NoPhotography
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import pl.kaucjuz.app.R
import pl.kaucjuz.app.domain.model.CodeKind
import pl.kaucjuz.app.domain.model.stripSymbologyPrefix
import pl.kaucjuz.app.ui.components.GradientButton
import pl.kaucjuz.app.ui.components.KaucJuzLoader
import pl.kaucjuz.app.ui.components.KaucTopBar
import pl.kaucjuz.app.ui.rememberAppHaptics
import pl.kaucjuz.app.ui.theme.KaucGradient
import pl.kaucjuz.app.ui.theme.KaucShapes
import pl.kaucjuz.app.ui.theme.KaucTheme
import pl.kaucjuz.app.ui.theme.kaucShadow
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.resume

// shortcut: próg dobrany na oko, skalibrować na kilku telefonach
private const val SHARPNESS_THRESHOLD = 180.0
private const val MIN_CONTRAST_VARIANCE = 80.0
private const val CONSECUTIVE_FRAMES_REQUIRED = 3

@Composable
fun ScanScreen(
    onBack: () -> Unit,
    onManualEntry: () -> Unit,
    onScanned: (code: String?, codeType: String?, success: Boolean) -> Unit = { _, _, _ -> },
    modifier: Modifier = Modifier,
    viewModel: ScanViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val coroutineScope = rememberCoroutineScope()
    val appHaptics = rememberAppHaptics()
    val c = KaucTheme.colors

    val hasCameraHardware = remember(context) {
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)
    }

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CAMERA,
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    var permissionRequestedOnce by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasCameraPermission = granted
        permissionRequestedOnce = true
    }

    LaunchedEffect(hasCameraHardware) {
        if (hasCameraHardware && !hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
            permissionRequestedOnce = true
        }
    }

    var isTorchOn by remember { mutableStateOf(false) }
    var hasFlashUnit by remember { mutableStateOf(false) }
    var isAnalyzing by remember { mutableStateOf(false) }
    var frozenBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var autoCaptureTriggered by remember { mutableStateOf(false) }
    val consecutiveSharpFrames = remember { AtomicInteger(0) }
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }

    var cameraInstance by remember { mutableStateOf<Camera?>(null) }
    var cameraProviderInstance by remember { mutableStateOf<ProcessCameraProvider?>(null) }
    var imageCaptureInstance by remember { mutableStateOf<ImageCapture?>(null) }
    var previewViewInstance by remember { mutableStateOf<PreviewView?>(null) }

    // Po jednym auto-zdjęciu nie powtarzamy, dopóki użytkownik nie wróci do skanowania (ON_RESUME)
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        autoCaptureTriggered = false
        isAnalyzing = false
        frozenBitmap = null
        consecutiveSharpFrames.set(0)
    }

    DisposableEffect(Unit) {
        onDispose {
            try {
                analysisExecutor.shutdown()
            } catch (_: Exception) {}
            try {
                if (isTorchOn) {
                    cameraInstance?.cameraControl?.enableTorch(false)
                }
            } catch (_: Exception) {}
            try {
                cameraProviderInstance?.unbindAll()
            } catch (_: Exception) {}
        }
    }

    // Wykonywanie zdjęcia (ręczna migawka oraz auto-capture po stop-klatce 200 ms tą samą ścieżką)
    fun triggerCapture(isAuto: Boolean = false) {
        val imageCapture = imageCaptureInstance ?: return
        if (isAnalyzing) return

        if (!isAuto) {
            appHaptics.confirm()
        }

        isAnalyzing = true
        // Stop-klatka: zamroź podgląd – pokaż bitmapę z PreviewView.bitmap nad podglądem
        frozenBitmap = previewViewInstance?.bitmap

        coroutineScope.launch {
            if (isAuto) {
                delay(200) // 200 ms stop-klatki przed wyzwoleniem migawki
            }

            val startMs = System.currentTimeMillis()
            val executor = ContextCompat.getMainExecutor(context)

            imageCapture.takePicture(
                executor,
                object : ImageCapture.OnImageCapturedCallback() {
                    override fun onCaptureSuccess(imageProxy: ImageProxy) {
                        var bitmap: Bitmap? = null
                        var rotation = 0
                        try {
                            bitmap = imageProxy.toBitmap()
                            rotation = imageProxy.imageInfo.rotationDegrees
                        } catch (_: Throwable) {
                            bitmap = null
                        } finally {
                            imageProxy.close()
                        }
                        val frame = bitmap
                        coroutineScope.launch(Dispatchers.Default) {
                            var scanResult: Pair<String, String>? = null
                            try {
                                if (frame != null) {
                                    val inputImage = InputImage.fromBitmap(frame, rotation)
                                    scanResult = scanBarcodes(inputImage)
                                    if (scanResult != null) {
                                        viewModel.onScanSuccess(frame, rotation)
                                    }
                                }
                            } catch (_: Exception) {
                                scanResult = null
                            }

                            val elapsed = System.currentTimeMillis() - startMs
                            val remaining = 900L - elapsed
                            if (remaining > 0) {
                                delay(remaining)
                            }

                            withContext(Dispatchers.Main) {
                                isAnalyzing = false
                                if (scanResult != null) {
                                    onScanned(scanResult.first, scanResult.second, true)
                                } else {
                                    onScanned(null, null, false)
                                }
                            }
                        }
                    }

                    override fun onError(exception: ImageCaptureException) {
                        coroutineScope.launch {
                            val elapsed = System.currentTimeMillis() - startMs
                            val remaining = 900L - elapsed
                            if (remaining > 0) delay(remaining)
                            withContext(Dispatchers.Main) {
                                isAnalyzing = false
                                onScanned(null, null, false)
                            }
                        }
                    }
                },
            )
        }
    }

    // Wybór zdjęcia bonu z galerii
    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri: Uri? ->
        if (uri != null && !isAnalyzing) {
            isAnalyzing = true
            appHaptics.confirm()

            coroutineScope.launch {
                val startMs = System.currentTimeMillis()
                var scanResult: Pair<String, String>? = null
                var galleryBitmap: Bitmap? = null

                try {
                    galleryBitmap = withContext(Dispatchers.IO) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                            val source = ImageDecoder.createSource(context.contentResolver, uri)
                            ImageDecoder.decodeBitmap(source) { decoder, _, _ ->
                                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                                decoder.isMutableRequired = true
                            }
                        } else {
                            @Suppress("DEPRECATION")
                            MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
                        }
                    }
                    frozenBitmap = galleryBitmap

                    val inputImage = InputImage.fromFilePath(context, uri)
                    scanResult = scanBarcodes(inputImage)
                    if (scanResult != null && galleryBitmap != null) {
                        viewModel.onScanSuccess(galleryBitmap, 0)
                    }
                } catch (_: Exception) {
                    scanResult = null
                }

                val elapsed = System.currentTimeMillis() - startMs
                val remaining = 900L - elapsed
                if (remaining > 0) delay(remaining)

                withContext(Dispatchers.Main) {
                    isAnalyzing = false
                    if (scanResult != null) {
                        onScanned(scanResult.first, scanResult.second, true)
                    } else {
                        onScanned(null, null, false)
                    }
                }
            }
        }
    }

    Scaffold(
        topBar = {
            KaucTopBar(
                title = stringResource(R.string.scan_title),
                onBack = onBack,
            )
        },
        containerColor = c.tlo,
        modifier = modifier.fillMaxSize(),
    ) { paddingValues ->
        if (!hasCameraHardware) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(c.sloncTlo),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NoPhotography,
                        contentDescription = null,
                        tint = c.sloncTekst,
                        modifier = Modifier.size(32.dp),
                    )
                }
                Spacer(Modifier.height(16.dp))
                Text(
                    text = stringResource(R.string.scan_no_camera),
                    color = c.tusz,
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.scan_no_camera_hint),
                    color = c.pom,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(24.dp))
                GradientButton(
                    text = stringResource(R.string.scan_manual_entry),
                    onClick = onManualEntry,
                )
            }
            return@Scaffold
        }

        if (!hasCameraPermission) {
            val activity = context.findActivity()
            val shouldShowRationale = activity != null && ActivityCompat.shouldShowRequestPermissionRationale(
                activity,
                Manifest.permission.CAMERA,
            )
            val showSettings = permissionRequestedOnce && !shouldShowRationale

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(c.mieta),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PhotoCamera,
                        contentDescription = null,
                        tint = c.zielenTekst,
                        modifier = Modifier.size(32.dp),
                    )
                }
                Spacer(Modifier.height(16.dp))
                Text(
                    text = stringResource(R.string.scan_permission_needed),
                    color = c.tusz,
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(24.dp))
                if (showSettings) {
                    GradientButton(
                        text = stringResource(R.string.scan_permission_open_settings),
                        onClick = {
                            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                data = Uri.fromParts("package", context.packageName, null)
                            }
                            context.startActivity(intent)
                        },
                    )
                } else {
                    GradientButton(
                        text = stringResource(R.string.scan_permission_grant),
                        onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                    )
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.scan_manual_entry),
                    color = c.pom,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier
                        .clip(KaucShapes.Button)
                        .clickable(role = Role.Button, onClick = onManualEntry)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                )
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val infiniteTransition = rememberInfiniteTransition(label = "scan_line")
            val lineFraction by infiniteTransition.animateFloat(
                initialValue = 0.08f,
                targetValue = 0.92f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 1800, easing = LinearEasing),
                    repeatMode = RepeatMode.Reverse,
                ),
                label = "line_fraction",
            )

            val frameShape = RoundedCornerShape(24.dp)

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = true)
                    .wrapContentHeight(Alignment.CenterVertically)
                    .heightIn(min = 200.dp, max = 520.dp)
                    .kaucShadow(frameShape)
                    .clip(frameShape)
                    .background(
                        Brush.linearGradient(
                            listOf(Color(0xFF1C3328), Color(0xFF0F1F17)),
                        ),
                    ),
            ) {
                val frameHeight = maxHeight
                AndroidView(
                    factory = { ctx ->
                        PreviewView(ctx).apply {
                            scaleType = PreviewView.ScaleType.FILL_CENTER
                            previewViewInstance = this

                            val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                            cameraProviderFuture.addListener({
                                val cameraProvider = cameraProviderFuture.get()
                                cameraProviderInstance = cameraProvider

                                val preview = Preview.Builder().build().also {
                                    it.surfaceProvider = this.surfaceProvider
                                }

                                val imageCapture = ImageCapture.Builder()
                                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                                    .build()
                                imageCaptureInstance = imageCapture

                                val imageAnalysis = ImageAnalysis.Builder()
                                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                    .setTargetResolution(android.util.Size(640, 480))
                                    .build()

                                imageAnalysis.setAnalyzer(analysisExecutor) { imageProxy ->
                                    try {
                                        if (isAnalyzing || autoCaptureTriggered) {
                                            return@setAnalyzer
                                        }

                                        val planes = imageProxy.planes
                                        if (planes.isEmpty()) return@setAnalyzer

                                        val yPlane = planes[0]
                                        val buffer = yPlane.buffer
                                        val rowStride = yPlane.rowStride
                                        val pixelStride = yPlane.pixelStride
                                        val width = imageProxy.width
                                        val height = imageProxy.height

                                        // Centralny obszar kadru (środkowe 50% kadru)
                                        val startX = width / 4
                                        val endX = (width * 3) / 4
                                        val startY = height / 4
                                        val endY = (height * 3) / 4
                                        val step = 3 // próbkowanie co 3 piksele (z zakresu 2–4)

                                        var sumL = 0.0
                                        var sumLSq = 0.0
                                        var sumY = 0.0
                                        var sumYSq = 0.0
                                        var count = 0
                                        val limit = buffer.limit()

                                        for (y in (startY + step) until (endY - step) step step) {
                                            val rowOffset = y * rowStride
                                            val prevRowOffset = (y - step) * rowStride
                                            val nextRowOffset = (y + step) * rowStride
                                            for (x in (startX + step) until (endX - step) step step) {
                                                val centerIdx = rowOffset + x * pixelStride
                                                val leftIdx = rowOffset + (x - step) * pixelStride
                                                val rightIdx = rowOffset + (x + step) * pixelStride
                                                val topIdx = prevRowOffset + x * pixelStride
                                                val bottomIdx = nextRowOffset + x * pixelStride

                                                if (centerIdx < limit && leftIdx < limit && rightIdx < limit && topIdx < limit && bottomIdx < limit) {
                                                    val center = buffer.get(centerIdx).toInt() and 0xFF
                                                    val left = buffer.get(leftIdx).toInt() and 0xFF
                                                    val right = buffer.get(rightIdx).toInt() and 0xFF
                                                    val top = buffer.get(topIdx).toInt() and 0xFF
                                                    val bottom = buffer.get(bottomIdx).toInt() and 0xFF

                                                    val laplacian = (left + right + top + bottom - 4 * center).toDouble()
                                                    sumL += laplacian
                                                    sumLSq += laplacian * laplacian

                                                    sumY += center
                                                    sumYSq += (center * center).toDouble()
                                                    count++
                                                }
                                            }
                                        }

                                        if (count > 0) {
                                            val meanL = sumL / count
                                            val varL = (sumLSq / count) - (meanL * meanL)

                                            val meanY = sumY / count
                                            val varY = (sumYSq / count) - (meanY * meanY)

                                            val isSharp = varL >= SHARPNESS_THRESHOLD
                                            val hasContrast = varY >= MIN_CONTRAST_VARIANCE

                                            if (isSharp && hasContrast) {
                                                val consecutive = consecutiveSharpFrames.incrementAndGet()
                                                if (consecutive >= CONSECUTIVE_FRAMES_REQUIRED) {
                                                    autoCaptureTriggered = true
                                                    coroutineScope.launch(Dispatchers.Main) {
                                                        if (!isAnalyzing) {
                                                            triggerCapture(isAuto = true)
                                                        }
                                                    }
                                                }
                                            } else {
                                                consecutiveSharpFrames.set(0)
                                            }
                                        }
                                    } catch (_: Exception) {
                                    } finally {
                                        imageProxy.close()
                                    }
                                }

                                val cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA

                                try {
                                    cameraProvider.unbindAll()
                                    val camera = cameraProvider.bindToLifecycle(
                                        lifecycleOwner,
                                        cameraSelector,
                                        preview,
                                        imageCapture,
                                        imageAnalysis,
                                    )
                                    cameraInstance = camera
                                    hasFlashUnit = camera.cameraInfo.hasFlashUnit()
                                } catch (_: Exception) {}
                            }, ContextCompat.getMainExecutor(ctx))
                        }
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(cameraInstance) {
                            detectTapGestures { offset ->
                                val camera = cameraInstance ?: return@detectTapGestures
                                val pv = previewViewInstance ?: return@detectTapGestures
                                try {
                                    val point = pv.meteringPointFactory.createPoint(offset.x, offset.y)
                                    val action = FocusMeteringAction.Builder(point).build()
                                    camera.cameraControl.startFocusAndMetering(action)
                                } catch (_: Exception) {}
                            }
                        },
                )

                // Zamrożona klatka nad podglądem (stop-klatka 200 ms lub klatka analizowana)
                if (frozenBitmap != null) {
                    Image(
                        bitmap = frozenBitmap!!.asImageBitmap(),
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                    )
                }

                // Animowana linia skanowania / poświata (glow) w obrębie ramki
                val density = LocalDensity.current
                val lineOffsetY = with(density) { (frameHeight * lineFraction) }

                if (isAnalyzing) {
                    // Poświata (glow) podczas analizy w obrębie ramki
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp)
                            .offset(y = lineOffsetY - 20.dp)
                            .height(44.dp)
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color.Transparent,
                                        c.zielen.copy(alpha = 0.35f),
                                        c.turkus.copy(alpha = 0.5f),
                                        c.zielen.copy(alpha = 0.35f),
                                        Color.Transparent,
                                    ),
                                ),
                            ),
                    )
                    // Wyraźna linia skanu podczas analizy
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .offset(y = lineOffsetY)
                            .height(3.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        Color.Transparent,
                                        c.zielen,
                                        Color.White,
                                        c.turkus,
                                        Color.Transparent,
                                    ),
                                ),
                            )
                            .shadow(
                                elevation = 12.dp,
                                shape = RoundedCornerShape(3.dp),
                                ambientColor = c.zielen,
                                spotColor = c.turkus,
                            ),
                    )
                } else {
                    // Standardowa linia podglądu .d-linia
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .offset(y = lineOffsetY)
                            .height(3.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        Color.Transparent,
                                        c.zielen,
                                        c.turkus,
                                        c.zielen,
                                        Color.Transparent,
                                    ),
                                ),
                            )
                            .shadow(
                                elevation = 8.dp,
                                shape = RoundedCornerShape(3.dp),
                                ambientColor = c.zielen,
                                spotColor = c.zielen,
                            ),
                    )
                }

                // Rogi ramki celownika
                val cornerColor = c.zielen
                Canvas(modifier = Modifier.fillMaxSize().padding(18.dp)) {
                    val len = 36.dp.toPx()
                    val sw = 4.dp.toPx()
                    val w = size.width
                    val h = size.height
                    fun corner(x: Float, y: Float, dx: Float, dy: Float) {
                        drawLine(cornerColor, Offset(x, y), Offset(x + dx * len, y), sw, StrokeCap.Round)
                        drawLine(cornerColor, Offset(x, y), Offset(x, y + dy * len), sw, StrokeCap.Round)
                    }
                    corner(0f, 0f, 1f, 1f)
                    corner(w, 0f, -1f, 1f)
                    corner(0f, h, 1f, -1f)
                    corner(w, h, -1f, -1f)
                }

                // Animacja „odczytuje bon” nałożona na zamrożoną klatkę bonu: cień tylko pod loaderem
                // (jasny tekst musi być czytelny), reszta zdjęcia bonu zostaje widoczna.
                if (isAnalyzing) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.radialGradient(
                                    listOf(Color.Black.copy(alpha = 0.5f), Color.Black.copy(alpha = 0.08f)),
                                ),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        KaucJuzLoader(
                            modifier = Modifier.fillMaxSize(),
                            message = stringResource(R.string.scan_reading_voucher),
                            containerColor = Color.Transparent,
                        )
                    }
                }

                // Przycisk latarki (jeśli urządzenie ma diodę i nie trwa analiza) - górny środek
                if (hasFlashUnit && !isAnalyzing) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(14.dp)
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(Color(0x990C2419))
                            .clickable(role = Role.Button) {
                                val nextTorch = !isTorchOn
                                isTorchOn = nextTorch
                                try {
                                    cameraInstance?.cameraControl?.enableTorch(nextTorch)
                                } catch (_: Exception) {}
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (isTorchOn) Icons.Rounded.FlashOn else Icons.Rounded.FlashOff,
                            contentDescription = if (isTorchOn) {
                                stringResource(R.string.scan_torch_off)
                            } else {
                                stringResource(R.string.scan_torch_on)
                            },
                            tint = if (isTorchOn) c.zielen else Color.White,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            Text(
                text = stringResource(R.string.scan_hint_frame),
                color = c.pom,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(14.dp))

            // Rząd migawki: migawka na środku, galeria po prawej
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                contentAlignment = Alignment.Center,
            ) {
                // Duży okrągły przycisk migawki z gradientem KaucGradient
                val shutterSize = 72.dp
                Box(
                    modifier = Modifier
                        .size(shutterSize)
                        .shadow(
                            elevation = 8.dp,
                            shape = CircleShape,
                            clip = false,
                            ambientColor = c.turkus,
                            spotColor = c.turkus,
                        )
                        .clip(CircleShape)
                        .background(KaucGradient)
                        .clickable(
                            role = Role.Button,
                            enabled = !isAnalyzing,
                            onClick = { triggerCapture(isAuto = false) },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PhotoCamera,
                        contentDescription = stringResource(R.string.scan_shutter_label),
                        tint = c.ink,
                        modifier = Modifier.size(34.dp),
                    )
                }

                // Bon ze zdjęcia z galerii (ikona w prawym rogu rzędu z migawką)
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(c.pow)
                        .clickable(
                            role = Role.Button,
                            enabled = !isAnalyzing,
                            onClick = {
                                galleryLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                )
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.PhotoLibrary,
                        contentDescription = "Wybierz bon z galerii",
                        tint = c.pom,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }

            Spacer(Modifier.height(6.dp))

            Text(
                text = stringResource(R.string.scan_shutter_label),
                color = c.tusz,
                style = MaterialTheme.typography.labelLarge,
            )

            Spacer(Modifier.height(6.dp))

            Text(
                text = stringResource(R.string.scan_manual_entry),
                color = c.pom,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                modifier = Modifier
                    .clip(KaucShapes.Button)
                    .clickable(role = Role.Button, onClick = onManualEntry)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
    }
}

private suspend fun scanBarcodes(inputImage: InputImage): Pair<String, String>? =
    suspendCancellableCoroutine { continuation ->
        val options = BarcodeScannerOptions.Builder()
            .setBarcodeFormats(
                Barcode.FORMAT_EAN_13,
                Barcode.FORMAT_EAN_8,
                Barcode.FORMAT_CODE_128,
                Barcode.FORMAT_CODE_39,
                Barcode.FORMAT_ITF,
                Barcode.FORMAT_QR_CODE,
                Barcode.FORMAT_DATA_MATRIX,
                Barcode.FORMAT_PDF417,
                Barcode.FORMAT_AZTEC,
            )
            .build()
        val scanner = BarcodeScanning.getClient(options)
        scanner.process(inputImage)
            .addOnSuccessListener { barcodes ->
                val match = barcodes.firstOrNull { !it.rawValue.isNullOrBlank() }
                if (match != null && match.rawValue != null) {
                    val rawCleaned = stripSymbologyPrefix(match.rawValue!!)
                    val formatContract = mapBarcodeFormat(match.format)
                    continuation.resume(Pair(rawCleaned, formatContract))
                } else {
                    continuation.resume(null)
                }
            }
            .addOnFailureListener {
                continuation.resume(null)
            }
            .addOnCompleteListener {
                scanner.close()
            }
    }

private fun mapBarcodeFormat(format: Int): String = when (format) {
    Barcode.FORMAT_QR_CODE,
    Barcode.FORMAT_DATA_MATRIX,
    Barcode.FORMAT_PDF417,
    Barcode.FORMAT_AZTEC -> CodeKind.QR.apiValue
    else -> CodeKind.BARCODE.apiValue
}

private fun Context.findActivity(): Activity? {
    var current = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}
