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
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.runtime.rememberUpdatedState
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
import pl.kaucjuz.app.ui.components.bottomBarContentPadding
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import pl.kaucjuz.app.ui.components.ScanShutter
import pl.kaucjuz.app.ui.components.ScanShutterSize
import pl.kaucjuz.app.ui.navigation.parseDeepLink
import pl.kaucjuz.app.ui.rememberAppHaptics
import pl.kaucjuz.app.ui.theme.KaucGradient
import pl.kaucjuz.app.ui.theme.KaucShapes
import pl.kaucjuz.app.ui.theme.KaucTheme
import pl.kaucjuz.app.ui.theme.kaucShadow
import kotlin.coroutines.resume

@Composable
fun ScanScreen(
    shutter: ScanShutter,
    onBack: () -> Unit,
    onManualEntry: () -> Unit,
    onScanned: (code: String?, codeType: String?, success: Boolean, scanId: String?) -> Unit =
        { _, _, _, _ -> },
    onAppLink: (Uri) -> Unit = {},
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
    var appLinkHandled by remember { mutableStateOf(false) }
    var galleryScanPending by remember { mutableStateOf(false) }
    val currentOnAppLink by rememberUpdatedState(onAppLink)

    var cameraInstance by remember { mutableStateOf<Camera?>(null) }
    var cameraProviderInstance by remember { mutableStateOf<ProcessCameraProvider?>(null) }
    var imageCaptureInstance by remember { mutableStateOf<ImageCapture?>(null) }
    var previewViewInstance by remember { mutableStateOf<PreviewView?>(null) }

    // Po powrocie do skanera odmrażamy podgląd (chyba że właśnie analizujemy wynik z galerii)
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        // zgoda mogła zostać włączona w ustawieniach systemu
        hasCameraPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA,
        ) == PackageManager.PERMISSION_GRANTED
        if (galleryScanPending) {
            galleryScanPending = false
        } else {
            isAnalyzing = false
            frozenBitmap = null
            appLinkHandled = false
        }
    }

    DisposableEffect(Unit) {
        onDispose {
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

    // Zdjęcie ręczną migawką; zamrożona klatka zostaje pod animacją odczytu
    fun triggerCapture() {
        val imageCapture = imageCaptureInstance ?: return
        if (isAnalyzing) return

        appHaptics.confirm()
        isAnalyzing = true
        frozenBitmap = previewViewInstance?.bitmap

        coroutineScope.launch {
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
                        val scanId = frame?.let { viewModel.photoScans.start(it, rotation) }
                        coroutineScope.launch(Dispatchers.Default) {
                            var outcome: ScanOutcome? = null
                            try {
                                if (frame != null) {
                                    val inputImage = InputImage.fromBitmap(frame, rotation)
                                    outcome = scanBarcodes(inputImage)
                                }
                            } catch (_: Exception) {
                                outcome = null
                            }

                            viewModel.photoScans.codeRead(scanId, outcome is ScanOutcome.Voucher)

                            if (outcome is ScanOutcome.AppLink) {
                                viewModel.photoScans.discard(scanId)
                                withContext(Dispatchers.Main) {
                                    if (!appLinkHandled) {
                                        appLinkHandled = true
                                        currentOnAppLink(outcome.uri)
                                    }
                                }
                                return@launch
                            }

                            val elapsed = System.currentTimeMillis() - startMs
                            val remaining = 900L - elapsed
                            if (remaining > 0) {
                                delay(remaining)
                            }

                            withContext(Dispatchers.Main) {
                                isAnalyzing = false
                                val voucher = outcome as? ScanOutcome.Voucher
                                if (voucher != null) {
                                    onScanned(voucher.code, voucher.formatContract, true, scanId)
                                } else {
                                    onScanned(null, null, false, scanId)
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
                                onScanned(null, null, false, null)
                            }
                        }
                    }
                },
            )
        }
    }

    // Migawką jest przycisk z dolnego paska - przekazujemy mu akcję i miejsce docelowe
    SideEffect {
        shutter.enabled = !isAnalyzing
        shutter.onClick = { triggerCapture() }
    }
    var screenCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }

    // Wybór zdjęcia bonu z galerii
    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri: Uri? ->
        if (uri != null && !isAnalyzing) {
            galleryScanPending = true
            isAnalyzing = true
            appHaptics.confirm()

            coroutineScope.launch {
                val startMs = System.currentTimeMillis()
                var outcome: ScanOutcome? = null
                var scanId: String? = null

                try {
                    val galleryBitmap = withContext(Dispatchers.IO) {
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
                    scanId = viewModel.photoScans.start(galleryBitmap, 0)

                    val inputImage = InputImage.fromFilePath(context, uri)
                    outcome = scanBarcodes(inputImage)
                } catch (_: Exception) {
                    outcome = null
                }

                viewModel.photoScans.codeRead(scanId, outcome is ScanOutcome.Voucher)

                if (outcome is ScanOutcome.AppLink) {
                    viewModel.photoScans.discard(scanId)
                    withContext(Dispatchers.Main) {
                        if (!appLinkHandled) {
                            appLinkHandled = true
                            currentOnAppLink(outcome.uri)
                        }
                    }
                    return@launch
                }

                val elapsed = System.currentTimeMillis() - startMs
                val remaining = 900L - elapsed
                if (remaining > 0) delay(remaining)

                withContext(Dispatchers.Main) {
                    isAnalyzing = false
                    val voucher = outcome as? ScanOutcome.Voucher
                    if (voucher != null) {
                        onScanned(voucher.code, voucher.formatContract, true, scanId)
                    } else {
                        onScanned(null, null, false, scanId)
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
        bottomBar = { Spacer(Modifier.height(bottomBarContentPadding())) },
        containerColor = c.tlo,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        modifier = modifier.fillMaxSize().onGloballyPositioned { screenCoords = it },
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
                Box(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(KaucShapes.Button)
                        .clickable(role = Role.Button, onClick = onManualEntry)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.scan_manual_entry),
                        color = c.pom,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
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
                    .heightIn(min = 160.dp, max = 520.dp)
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

                                val cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA

                                try {
                                    cameraProvider.unbindAll()
                                    val camera = cameraProvider.bindToLifecycle(
                                        lifecycleOwner,
                                        cameraSelector,
                                        preview,
                                        imageCapture,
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
                            .size(48.dp)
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
                text = stringResource(R.string.invites05_scan_hint),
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
                // bez aparatu lub zgody miejsca nie ma - przycisk zostaje wtedy w pasku
                DisposableEffect(Unit) { onDispose { shutter.centerAboveBottom = 0f } }
                // Puste miejsce, w które wjeżdża przycisk skanera z dolnego paska i staje się migawką.
                // Mierzone od dołu ekranu, więc wysuwanie skanera nie zmienia wyniku.
                Spacer(
                    Modifier
                        .size(ScanShutterSize)
                        .onGloballyPositioned { slot ->
                            val screen = screenCoords?.takeIf { it.isAttached } ?: return@onGloballyPositioned
                            val center = screen.localPositionOf(
                                slot,
                                Offset(slot.size.width / 2f, slot.size.height / 2f),
                            )
                            shutter.centerAboveBottom = screen.size.height - center.y
                        },
                )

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

            Box(
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clip(KaucShapes.Button)
                    .clickable(role = Role.Button, enabled = !isAnalyzing, onClick = onManualEntry)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.scan_manual_entry),
                    color = c.pom,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                )
            }
        }
    }
}

internal sealed interface ScanOutcome {
    data class AppLink(val uri: Uri) : ScanOutcome
    data class Voucher(val code: String, val formatContract: String) : ScanOutcome
}

internal fun parseKaucAppLink(rawValue: String?): Uri? {
    if (rawValue.isNullOrBlank()) return null
    val cleaned = stripSymbologyPrefix(rawValue).trim()
    if (cleaned.isEmpty()) return null
    val uri = runCatching { Uri.parse(cleaned) }.getOrNull() ?: return null
    return if (parseDeepLink(uri) != null) uri else null
}

private suspend fun scanBarcodes(inputImage: InputImage): ScanOutcome? =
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
                val appLink = barcodes.firstNotNullOfOrNull { parseKaucAppLink(it.rawValue) }
                if (appLink != null) {
                    continuation.resume(ScanOutcome.AppLink(appLink))
                    return@addOnSuccessListener
                }
                val match = barcodes.firstOrNull { !it.rawValue.isNullOrBlank() }
                if (match != null && match.rawValue != null) {
                    val rawCleaned = stripSymbologyPrefix(match.rawValue!!)
                    val formatContract = mapBarcodeFormat(match.format)
                    continuation.resume(ScanOutcome.Voucher(rawCleaned, formatContract))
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
