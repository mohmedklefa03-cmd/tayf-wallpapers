package app.tayf.wallpapers.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import app.tayf.wallpapers.data.Wallpaper
import app.tayf.wallpapers.data.formatBytes
import app.tayf.wallpapers.ui.components.GlassSurface
import app.tayf.wallpapers.ui.components.ResolutionBadge
import app.tayf.wallpapers.ui.components.categoryArabicTitle
import app.tayf.wallpapers.ui.icons.TayfIcons
import app.tayf.wallpapers.ui.theme.NumericStyle
import app.tayf.wallpapers.ui.theme.Readex
import app.tayf.wallpapers.ui.theme.Tayf
import app.tayf.wallpapers.wallpaper.ApplyTarget
import app.tayf.wallpapers.wallpaper.CropMath
import app.tayf.wallpapers.wallpaper.HomeTweaks
import coil.compose.AsyncImage
import coil.imageLoader
import coil.request.ImageRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class PreviewMode { NONE, LOCK, HOME }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailScreen(
    wallpaper: Wallpaper,
    isFavorite: Boolean,
    onBack: () -> Unit,
    onToggleFavorite: () -> Unit,
    onApply: (ApplyTarget, HomeTweaks) -> Unit,
    onSaveToGallery: () -> Unit,
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val dominant = remember(wallpaper.dominantArgb) { Color(wallpaper.dominantArgb) }

    var previewMode by remember(wallpaper.id) { mutableStateOf(PreviewMode.NONE) }
    var showTweaks by remember(wallpaper.id) { mutableStateOf(false) }
    var blur by remember(wallpaper.id) { mutableFloatStateOf(0f) }
    var dim by remember(wallpaper.id) { mutableFloatStateOf(0f) }
    var keepLockSharp by remember(wallpaper.id) { mutableStateOf(true) }
    val tweaks = HomeTweaks(blur = blur, dim = dim, keepLockSharp = keepLockSharp)

    var showApplySheet by remember { mutableStateOf(false) }
    var showInfoSheet by remember { mutableStateOf(false) }

    var fullLoading by remember(wallpaper.id) { mutableStateOf(true) }
    var fullError by remember(wallpaper.id) { mutableStateOf(false) }
    var retryToken by remember(wallpaper.id) { mutableIntStateOf(0) }

    // For Android 8–11 preview blur fallback using CropMath.boxBlur on a small bitmap
    var baseThumbBitmap by remember(wallpaper.id) { mutableStateOf<Bitmap?>(null) }
    var legacyBlurred by remember(wallpaper.id) { mutableStateOf<Bitmap?>(null) }

    val storagePermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) onSaveToGallery()
    }

    val requestSave: () -> Unit = {
        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE)
            != PackageManager.PERMISSION_GRANTED
        ) {
            storagePermLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        } else {
            onSaveToGallery()
        }
    }

    // Load a small software bitmap on API 26–30 only so the blur slider previews smoothly without RenderEffect.
    LaunchedEffect(wallpaper.thumbUrl) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val req = ImageRequest.Builder(context)
                        .data(wallpaper.thumbUrl)
                        .size(200, 400)
                        .allowHardware(false)
                        .build()
                    (context.imageLoader.execute(req).drawable as? BitmapDrawable)?.bitmap
                }.getOrNull()
            }
            baseThumbBitmap = res
        }
    }

    val applyPreviewEffects = previewMode != PreviewMode.LOCK || !keepLockSharp
    val effectiveBlur = if (applyPreviewEffects) blur else 0f
    val effectiveDim = if (applyPreviewEffects) dim else 0f

    LaunchedEffect(baseThumbBitmap, effectiveBlur) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S && effectiveBlur > 0.02f) {
            val src = baseThumbBitmap ?: return@LaunchedEffect
            legacyBlurred = withContext(Dispatchers.Default) {
                val w = src.width
                val h = src.height
                val px = IntArray(w * h)
                src.getPixels(px, 0, w, 0, 0, w, h)
                val r = (1 + effectiveBlur * 7).toInt()
                var out = px
                repeat(3) { out = CropMath.boxBlur(out, w, h, r) }
                Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
            }
        } else {
            legacyBlurred = null
        }
    }

    val imageModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && effectiveBlur > 0.01f) {
        val radiusPx = effectiveBlur * 48f
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                renderEffect = BlurEffect(radiusPx, radiusPx, TileMode.Clamp)
            }
    } else {
        Modifier.fillMaxSize()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Tayf.Obsidian),
    ) {
        // Dynamic adaptive tint ambient glow behind the wallpaper
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(dominant.copy(alpha = 0.42f), Tayf.Obsidian),
                        radius = 1200f,
                    ),
                ),
        )

        // Wallpaper layer: thumbnail instantly, then full-res progressive overlay
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = { if (showTweaks) showTweaks = false },
                ),
        ) {
            AsyncImage(
                model = remember(wallpaper.thumbUrl) {
                    ImageRequest.Builder(context)
                        .data(wallpaper.thumbUrl)
                        .crossfade(false)
                        .build()
                },
                contentDescription = wallpaper.title.ifBlank { categoryArabicTitle(wallpaper.category) },
                contentScale = ContentScale.Crop,
                modifier = imageModifier,
            )

            AsyncImage(
                model = remember(wallpaper.fullUrl, retryToken) {
                    ImageRequest.Builder(context)
                        .data(wallpaper.fullUrl)
                        .crossfade(280)
                        .build()
                },
                contentDescription = null,
                contentScale = ContentScale.Crop,
                onLoading = {
                    fullLoading = true
                    fullError = false
                },
                onSuccess = {
                    fullLoading = false
                    fullError = false
                },
                onError = {
                    fullLoading = false
                    fullError = true
                },
                modifier = imageModifier,
            )

            // API 26–30 blurred preview bitmap overlay when blur slider is moved
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S && legacyBlurred != null && effectiveBlur > 0.02f) {
                Image(
                    bitmap = legacyBlurred!!.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S && effectiveBlur > 0.02f) {
                // Soft fallback scrim while blurred bitmap is computing
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Color(0xFF06080E).copy(alpha = (effectiveBlur * 0.45f).coerceAtMost(0.45f))),
                )
            }

            if (effectiveDim > 0.005f) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = effectiveDim.coerceIn(0f, 0.8f))),
                )
            }
        }

        // Subtle top & bottom scrims for chrome legibility
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(110.dp)
                .background(Tayf.topScrim),
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(190.dp)
                .background(Tayf.bottomScrim),
        )

        // Realistic Lock Screen or Home Screen preview overlay
        AnimatedVisibility(
            visible = previewMode == PreviewMode.LOCK,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize(),
        ) {
            LockScreenPreviewOverlay(keepLockSharp = keepLockSharp && !tweaks.isIdentity)
        }

        AnimatedVisibility(
            visible = previewMode == PreviewMode.HOME,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize(),
        ) {
            HomeScreenPreviewOverlay()
        }

        // Top chrome (status-bar safe)
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            CircleChromeButton(icon = TayfIcons.Back, contentDescription = "رجوع", onClick = onBack)

            ResolutionBadge(label = wallpaper.badgeLabel, amoled = wallpaper.amoled)

            CircleChromeButton(
                icon = TayfIcons.Info,
                contentDescription = "معلومات الخلفية",
                onClick = { showInfoSheet = true },
            )
        }

        // Progressive full-res loading / retry indicator
        AnimatedVisibility(
            visible = (fullLoading || fullError) && previewMode == PreviewMode.NONE,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 64.dp),
        ) {
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Tayf.ScrimPill)
                    .border(0.75.dp, Color(0x28F5F7FC), CircleShape)
                    .clickable(enabled = fullError) { retryToken++ }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = if (fullError) TayfIcons.WifiOff else TayfIcons.Sparkle,
                    contentDescription = null,
                    tint = if (fullError) Tayf.Danger else Tayf.Accent,
                    modifier = Modifier.size(13.dp),
                )
                Text(
                    text = if (fullError) "تعذّر تحميل الدقة الكاملة · إعادة المحاولة" else "جارٍ تحميل الدقة الكاملة...",
                    style = MaterialTheme.typography.labelSmall,
                    color = Tayf.TextPrimary,
                )
            }
        }

        // Bottom dock: optional Blur/Dim slider panel + floating glass action bar
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Compact title / dominant color line when not in preview mode
            if (previewMode == PreviewMode.NONE && !showTweaks && wallpaper.title.isNotBlank()) {
                Row(
                    modifier = Modifier
                        .align(Alignment.Start)
                        .clip(CircleShape)
                        .background(Tayf.ScrimPill)
                        .border(0.75.dp, Color(0x22F5F7FC), CircleShape)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(dominant)
                            .border(0.75.dp, Color(0x66FFFFFF), CircleShape),
                    )
                    Text(
                        text = wallpaper.title,
                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = Readex),
                        color = Tayf.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // Blur & Dim panel (Vellum/Muzei style)
            AnimatedVisibility(
                visible = showTweaks,
                enter = slideInVertically { it / 2 } + fadeIn(),
                exit = slideOutVertically { it / 2 } + fadeOut(),
            ) {
                GlassSurface(
                    shape = RoundedCornerShape(22.dp),
                    borderColor = Color(0x2AF5F7FC),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "وضوح أيقونات الشاشة الرئيسية",
                                style = MaterialTheme.typography.labelLarge.copy(fontFamily = Readex),
                                color = Tayf.TextPrimary,
                            )
                            Text(
                                text = "إعادة ضبط",
                                style = MaterialTheme.typography.labelMedium,
                                color = Tayf.Accent,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable {
                                        blur = 0f
                                        dim = 0f
                                    }
                                    .padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }

                        SliderRow(
                            label = "التمويه",
                            value = blur,
                            percent = (blur * 100).toInt(),
                            onValueChange = { blur = it },
                        )
                        SliderRow(
                            label = "التعتيم",
                            value = dim / 0.75f,
                            percent = (dim * 100).toInt(),
                            onValueChange = { dim = it * 0.75f },
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "إبقاء شاشة القفل حادة",
                                style = MaterialTheme.typography.bodySmall,
                                color = Tayf.TextPrimary,
                            )
                            Switch(
                                checked = keepLockSharp,
                                onCheckedChange = { keepLockSharp = it },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Tayf.AccentInk,
                                    checkedTrackColor = Tayf.Accent,
                                    uncheckedThumbColor = Tayf.TextSecondary,
                                    uncheckedTrackColor = Tayf.SurfaceHigh,
                                ),
                            )
                        }
                    }
                }
            }

            // Floating glass preview + action bar
            GlassSurface(
                shape = CircleShape,
                borderColor = Color(0x2EF5F7FC),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ActionIconButton(
                        icon = if (isFavorite) TayfIcons.HeartFilled else TayfIcons.Heart,
                        tint = if (isFavorite) Tayf.Heart else Tayf.TextPrimary,
                        active = isFavorite,
                        contentDescription = "المحفوظات",
                        onClick = onToggleFavorite,
                    )
                    ActionIconButton(
                        icon = TayfIcons.Lock,
                        tint = if (previewMode == PreviewMode.LOCK) Tayf.Accent else Tayf.TextPrimary,
                        active = previewMode == PreviewMode.LOCK,
                        contentDescription = "معاينة شاشة القفل",
                        onClick = {
                            val next = if (previewMode == PreviewMode.LOCK) PreviewMode.NONE else PreviewMode.LOCK
                            previewMode = next
                            if (next == PreviewMode.HOME) showTweaks = true
                        },
                    )
                    ActionIconButton(
                        icon = TayfIcons.Home,
                        tint = if (previewMode == PreviewMode.HOME) Tayf.Accent else Tayf.TextPrimary,
                        active = previewMode == PreviewMode.HOME,
                        contentDescription = "معاينة الشاشة الرئيسية",
                        onClick = {
                            val next = if (previewMode == PreviewMode.HOME) PreviewMode.NONE else PreviewMode.HOME
                            previewMode = next
                            showTweaks = next == PreviewMode.HOME
                        },
                    )
                    ActionIconButton(
                        icon = TayfIcons.Settings,
                        tint = if (showTweaks || !tweaks.isIdentity) Tayf.Accent else Tayf.TextPrimary,
                        active = showTweaks,
                        contentDescription = "التمويه والتعتيم",
                        onClick = { showTweaks = !showTweaks },
                    )
                    ActionIconButton(
                        icon = TayfIcons.Download,
                        tint = Tayf.TextPrimary,
                        active = false,
                        contentDescription = "حفظ في المعرض",
                        onClick = requestSave,
                    )

                    Spacer(Modifier.weight(1f))

                    Button(
                        onClick = { showApplySheet = true },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Tayf.Accent,
                            contentColor = Tayf.AccentInk,
                        ),
                        modifier = Modifier.height(42.dp),
                    ) {
                        Icon(TayfIcons.Apply, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("تعيين", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }

    // Apply bottom sheet
    if (showApplySheet) {
        ModalBottomSheet(
            onDismissRequest = { showApplySheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = Tayf.Surface,
            contentColor = Tayf.TextPrimary,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "تعيين الخلفية بالدقة الكاملة",
                    style = MaterialTheme.typography.titleLarge,
                    color = Tayf.TextPrimary,
                )
                Text(
                    text = if (!tweaks.isIdentity && keepLockSharp) {
                        "سيُطبَّق التمويه والتعتيم على الشاشة الرئيسية فقط، وتبقى شاشة القفل حادة."
                    } else if (!tweaks.isIdentity) {
                        "سيُطبَّق التمويه والتعتيم المختاران عند التعيين."
                    } else {
                        "يتم تنزيل النسخة الأصلية وقصّها بذكاء لتناسب أبعاد شاشتك تماماً."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = Tayf.TextSecondary,
                )
                Spacer(Modifier.height(10.dp))

                SheetActionRow(
                    icon = TayfIcons.Home,
                    title = ApplyTarget.HOME.label,
                    subtitle = "تعيين كخلفية لصفحة التطبيقات",
                    onClick = {
                        showApplySheet = false
                        onApply(ApplyTarget.HOME, tweaks)
                    },
                )
                HorizontalDivider(color = Tayf.Stroke, thickness = 0.75.dp)
                SheetActionRow(
                    icon = TayfIcons.Lock,
                    title = ApplyTarget.LOCK.label,
                    subtitle = "تعيين لشاشة القفل والساعة",
                    onClick = {
                        showApplySheet = false
                        onApply(ApplyTarget.LOCK, tweaks)
                    },
                )
                HorizontalDivider(color = Tayf.Stroke, thickness = 0.75.dp)
                SheetActionRow(
                    icon = TayfIcons.Both,
                    title = ApplyTarget.BOTH.label,
                    subtitle = "تطبيق متناغم على الشاشتين",
                    onClick = {
                        showApplySheet = false
                        onApply(ApplyTarget.BOTH, tweaks)
                    },
                )
                HorizontalDivider(color = Tayf.Stroke, thickness = 0.75.dp)
                SheetActionRow(
                    icon = TayfIcons.Download,
                    title = "حفظ في المعرض",
                    subtitle = "حفظ الملف الأصلي (${wallpaper.badgeLabel}) مع بيانات المصدر",
                    onClick = {
                        showApplySheet = false
                        requestSave()
                    },
                )
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    // Info / attribution bottom sheet
    if (showInfoSheet) {
        ModalBottomSheet(
            onDismissRequest = { showInfoSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = Tayf.Surface,
            contentColor = Tayf.TextPrimary,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = wallpaper.title.ifBlank { categoryArabicTitle(wallpaper.category) },
                    style = MaterialTheme.typography.titleLarge,
                    color = Tayf.TextPrimary,
                )
                Text(
                    text = categoryArabicTitle(wallpaper.category),
                    style = MaterialTheme.typography.bodySmall,
                    color = Tayf.TextSecondary,
                )
                Spacer(Modifier.height(12.dp))

                DetailInfoRow("الدقة الأصلية", wallpaper.resolutionLabel, tabular = true)
                HorizontalDivider(color = Tayf.Stroke, thickness = 0.75.dp)
                DetailInfoRow("الحجم", formatBytes(wallpaper.fileSize), tabular = true)
                HorizontalDivider(color = Tayf.Stroke, thickness = 0.75.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("اللون السائد", style = MaterialTheme.typography.bodyMedium, color = Tayf.TextSecondary)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .clip(CircleShape)
                                .background(dominant)
                                .border(1.dp, Color(0x44FFFFFF), CircleShape),
                        )
                        Text(wallpaper.dominantColor, style = NumericStyle, color = Tayf.TextPrimary)
                    }
                }
                HorizontalDivider(color = Tayf.Stroke, thickness = 0.75.dp)
                DetailInfoRow("AMOLED", if (wallpaper.amoled) "نعم" else "لا")
                HorizontalDivider(color = Tayf.Stroke, thickness = 0.75.dp)
                DetailInfoRow("المصمم / المصور", wallpaper.author.ifBlank { wallpaper.source })
                HorizontalDivider(color = Tayf.Stroke, thickness = 0.75.dp)
                DetailInfoRow("المصدر", wallpaper.source.ifBlank { "—" })
                if (wallpaper.license.isNotBlank()) {
                    HorizontalDivider(color = Tayf.Stroke, thickness = 0.75.dp)
                    DetailInfoRow("الترخيص", wallpaper.license)
                }
                if (wallpaper.dateAdded.isNotBlank()) {
                    HorizontalDivider(color = Tayf.Stroke, thickness = 0.75.dp)
                    DetailInfoRow("تاريخ الإضافة", wallpaper.dateAdded, tabular = true)
                }

                wallpaper.sourceUrl?.takeIf { it.startsWith("https://") }?.let { url ->
                    Spacer(Modifier.height(14.dp))
                    Button(
                        onClick = {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                            }
                        },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Tayf.SurfaceHigh,
                            contentColor = Tayf.TextPrimary,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp),
                    ) {
                        Icon(TayfIcons.ExternalLink, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("فتح المصدر الأصلي", style = MaterialTheme.typography.labelLarge)
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun LockScreenPreviewOverlay(keepLockSharp: Boolean) {
    val textShadow = Shadow(color = Color(0x99000000), offset = Offset(0f, 3f), blurRadius = 12f)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 88.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = TayfIcons.Lock,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = "الخميس، 31 ديسمبر",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = Readex,
                    shadow = textShadow,
                ),
                color = Color.White,
            )
            Text(
                text = "01:25",
                style = MaterialTheme.typography.displayLarge.copy(
                    fontSize = 84.sp,
                    lineHeight = 90.sp,
                    fontWeight = FontWeight.Medium,
                    fontFeatureSettings = "tnum",
                    shadow = textShadow,
                ),
                color = Color.White,
            )
            if (keepLockSharp) {
                Box(
                    modifier = Modifier
                        .padding(top = 8.dp)
                        .clip(CircleShape)
                        .background(Tayf.ScrimPill)
                        .border(0.75.dp, Color(0x2AF5F7FC), CircleShape)
                        .padding(horizontal = 12.dp, vertical = 5.dp),
                ) {
                    Text(
                        text = "شاشة القفل تبقى حادة",
                        style = MaterialTheme.typography.labelSmall,
                        color = Tayf.TextPrimary,
                    )
                }
            }
        }

        // Fingerprint sensor ring
        Canvas(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 110.dp)
                .size(66.dp),
        ) {
            val c = center
            drawCircle(color = Color(0x8806080E), radius = size.minDimension / 2f)
            drawCircle(
                color = Color.White.copy(alpha = 0.8f),
                radius = size.minDimension / 2f,
                style = Stroke(width = 2.dp.toPx()),
            )
            listOf(0.32f, 0.22f, 0.12f).forEach { factor ->
                drawCircle(
                    color = Color.White.copy(alpha = 0.72f),
                    radius = size.minDimension * factor,
                    center = c,
                    style = Stroke(width = 1.6.dp.toPx()),
                )
            }
        }
    }
}

@Composable
private fun HomeScreenPreviewOverlay() {
    val gridApps = listOf(
        "الساعة" to TayfIcons.Today,
        "الطقس" to TayfIcons.Moon,
        "الملاحظات" to TayfIcons.Info,
        "الملفات" to TayfIcons.Collections,
        "التقويم" to TayfIcons.Sparkle,
        "الصور" to TayfIcons.Apply,
        "المفضلة" to TayfIcons.Heart,
        "الإعدادات" to TayfIcons.Settings,
    )
    val dockIcons = listOf(TayfIcons.Home, TayfIcons.Collections, TayfIcons.Eye, TayfIcons.Download)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(
            modifier = Modifier.padding(top = 86.dp),
            verticalArrangement = Arrangement.spacedBy(26.dp),
        ) {
            // Subtle frosted search bar placeholder
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(CircleShape)
                    .background(Color(0x800A0E17))
                    .border(0.75.dp, Color(0x38FFFFFF), CircleShape)
                    .padding(horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "البحث في التطبيقات",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.85f),
                )
                Icon(TayfIcons.Sparkle, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
            }

            // 4x2 minimal monoline icon grid
            for (row in 0 until 2) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    for (col in 0 until 4) {
                        val (label, icon) = gridApps[row * 4 + col]
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.width(64.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color(0x990C111D))
                                    .border(0.75.dp, Color(0x38FFFFFF), RoundedCornerShape(16.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
                            }
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    shadow = Shadow(Color(0xCC000000), Offset(0f, 1.5f), 6f),
                                ),
                                color = Color.White,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }

        // Minimal 4-icon dock sitting above our bottom controls
        Row(
            modifier = Modifier
                .padding(bottom = 175.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(Color(0x8A0A0E17))
                .border(0.75.dp, Color(0x33FFFFFF), RoundedCornerShape(24.dp))
                .padding(horizontal = 18.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            dockIcons.forEach { icon ->
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0x55FFFFFF).copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
                }
            }
        }
    }
}

@Composable
private fun SliderRow(
    label: String,
    value: Float,
    percent: Int,
    onValueChange: (Float) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = Tayf.TextPrimary)
            Text("$percent%", style = NumericStyle.copy(fontSize = 11.sp), color = Tayf.TextSecondary)
        }
        Slider(
            value = value.coerceIn(0f, 1f),
            onValueChange = onValueChange,
            colors = SliderDefaults.colors(
                thumbColor = Tayf.Accent,
                activeTrackColor = Tayf.Accent,
                inactiveTrackColor = Color(0x33FFFFFF),
            ),
            modifier = Modifier.height(32.dp),
        )
    }
}

@Composable
private fun CircleChromeButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(Tayf.ScrimPill)
            .border(0.75.dp, Color(0x2AF5F7FC), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = contentDescription, tint = Tayf.TextPrimary, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun ActionIconButton(
    icon: ImageVector,
    tint: Color,
    active: Boolean,
    contentDescription: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(if (active) Color(0x2B8FB4FF) else Color.Transparent)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun SheetActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 13.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Tayf.SurfaceHigh)
                .border(0.75.dp, Tayf.Stroke, RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = Tayf.Accent, modifier = Modifier.size(20.dp))
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall.copy(fontFamily = Readex), color = Tayf.TextPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Tayf.TextSecondary)
        }
    }
}

@Composable
private fun DetailInfoRow(label: String, value: String, tabular: Boolean = false) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = Tayf.TextSecondary)
        Spacer(Modifier.width(12.dp))
        Text(
            text = value,
            style = if (tabular) NumericStyle.copy(fontSize = 13.sp) else MaterialTheme.typography.bodyMedium,
            color = Tayf.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
