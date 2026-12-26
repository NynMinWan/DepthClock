package com.depthclock.wallpaper.ui

import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.FontDownload
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.OpenWith
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PanTool
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.depthclock.wallpaper.BuildConfig
import com.depthclock.wallpaper.R
import com.depthclock.wallpaper.data.WallpaperStorage
import com.depthclock.wallpaper.model.ClockConfig
import com.depthclock.wallpaper.model.ClockFont
import com.depthclock.wallpaper.model.ClockLayout
import com.depthclock.wallpaper.model.ClockStyle
import com.depthclock.wallpaper.model.DateLayout
import com.depthclock.wallpaper.model.WallpaperPreset
import com.depthclock.wallpaper.rendering.DepthClockRenderer
import com.depthclock.wallpaper.service.DepthWallpaperService
import com.depthclock.wallpaper.updater.AppUpdater
import com.depthclock.wallpaper.updater.ReleaseNotesFormatter
import com.depthclock.wallpaper.updater.UpdateInfo
import com.depthclock.wallpaper.updater.UpdaterUtils
import kotlinx.coroutines.delay
import java.time.LocalDateTime

private val BgDark = Color(0xFF090B10)
private val PanelDark = Color(0xFF131722)
private val CardDark = Color(0xFF1C2232)
private val AccentIce = Color(0xFF7DD3FC)
private val TextMuted = Color(0xFF94A3B8)

private val ColorSwatches = listOf(
  0xFFFFFFFFL to "Trắng",
  0xFFD9F2FFL to "Băng",
  0xFFFFF3CDL to "Kem",
  0xFFFFD6E7L to "Hồng",
  0xFFD1FAE5L to "Ngọc",
  0xFF1F2937L to "Than",
)

@Composable
fun DepthClockApp(viewModel: EditorViewModel = viewModel()) {
  val state by viewModel.uiState.collectAsState()
  val context = LocalContext.current

  val photoPicker = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia(),
  ) { uri ->
    if (uri != null) {
      viewModel.importPhoto(uri)
    }
  }

  val fontPicker = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument(),
  ) { uri ->
    if (uri != null) {
      viewModel.importCustomFont(uri)
    }
  }

  // Auto-refresh displayed clock time every 15 seconds while editor stays open
  var now by remember { mutableStateOf(LocalDateTime.now()) }
  LaunchedEffect(Unit) {
    while (true) {
      now = LocalDateTime.now()
      delay(15_000L)
    }
  }

  // Auto-dismiss transient status toast
  LaunchedEffect(state.statusMessage) {
    if (state.statusMessage != null) {
      delay(4000L)
      viewModel.clearStatusMessage()
    }
  }

  // Smooth 120Hz launch splash + staggered editor entrance animation
  var showSplash by remember { mutableStateOf(true) }
  val uiReveal = remember { Animatable(0f) }
  LaunchedEffect(Unit) {
    delay(1150L)
    showSplash = false
    uiReveal.animateTo(
      targetValue = 1f,
      animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
    )
  }

  Box(modifier = Modifier.fillMaxSize().background(BgDark)) {
  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(BgDark)
      .statusBarsPadding()
      .navigationBarsPadding(),
  ) {
    // 1. Top Toolbar (slides softly down on reveal)
    Box(
      modifier = Modifier.graphicsLayer {
        val p = uiReveal.value
        alpha = p
        translationY = (1f - p) * -44f
      },
    ) {
    TopBar(
      hasUpdate = state.availableUpdate != null,
      onPickPhoto = {
        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
      },
      onCheckUpdate = {
        if (state.availableUpdate != null) {
          viewModel.setUpdateDialogVisible(true)
        } else {
          viewModel.checkForUpdates(manual = true)
        }
      },
      onShowGuide = { viewModel.setGuideDialogVisible(true) },
      onApply = {
        viewModel.persistForWallpaper { alreadyActive ->
          if (!alreadyActive) {
            viewModel.markWallpaperPickerOpened()
            launchLiveWallpaperChooser(context)
          }
        }
      },
    )
    }

    // 2. Central interactive 19.5:9 Preview (scales gently into place)
    Box(
      modifier = Modifier
        .weight(1f)
        .fillMaxWidth()
        .padding(horizontal = 20.dp, vertical = 6.dp)
        .graphicsLayer {
          val p = uiReveal.value
          alpha = p
          val s = 0.90f + 0.10f * p
          scaleX = s
          scaleY = s
        },
      contentAlignment = Alignment.Center,
    ) {
      if (state.isLoading || state.backgroundBitmap == null) {
        CircularProgressIndicator(color = AccentIce)
      } else {
        PreviewPhoneFrame(
          state = state,
          dateTime = now,
          onMoveClock = viewModel::moveClockBy,
          onMoveDate = viewModel::moveDateBy,
          onTransformPhoto = viewModel::transformPhoto,
          onBrushStart = viewModel::startBrushStroke,
          onBrushMove = viewModel::paintBrushAt,
          onBrushEnd = viewModel::finishBrushStroke,
          onToggleSafeGuide = viewModel::toggleSafeGuide,
          onCycleMode = {
            when (state.brushMode) {
              BrushMode.MOVE_CLOCK -> viewModel.setBrushMode(BrushMode.MOVE_DATE)
              BrushMode.MOVE_DATE -> viewModel.setBrushMode(BrushMode.MOVE_PHOTO)
              BrushMode.MOVE_PHOTO -> viewModel.setBrushMode(BrushMode.MOVE_CLOCK)
              BrushMode.KEEP_SUBJECT, BrushMode.ERASE_SUBJECT -> viewModel.setBrushMode(BrushMode.MOVE_CLOCK)
            }
          },
        )
      }

      if (state.isSegmenting) {
        Surface(
          color = Color(0xCC0F172A),
          shape = RoundedCornerShape(16.dp),
          border = BorderStroke(1.dp, AccentIce.copy(alpha = 0.4f)),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            CircularProgressIndicator(
              modifier = Modifier.size(18.dp),
              strokeWidth = 2.dp,
              color = AccentIce,
            )
            Text(
              text = state.statusMessage ?: "Đang xử lý...",
              color = Color.White,
              fontSize = 13.sp,
            )
          }
        }
      } else if (state.statusMessage != null) {
        Surface(
          modifier = Modifier
            .align(Alignment.BottomCenter)
            .padding(bottom = 8.dp),
          color = Color(0xE61E293B),
          shape = RoundedCornerShape(14.dp),
          border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
        ) {
          Text(
            text = state.statusMessage!!,
            color = Color.White,
            fontSize = 12.sp,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
          )
        }
      }
    }

    // 3. Bottom Control Panel (glides up smoothly on reveal)
    Surface(
      modifier = Modifier
        .fillMaxWidth()
        .height(274.dp)
        .graphicsLayer {
          val p = uiReveal.value
          alpha = p
          translationY = (1f - p) * 90f
        },
      color = PanelDark,
      shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
      border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
    ) {
      Column(modifier = Modifier.fillMaxSize()) {
        // Tab bar
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          EditorTab.entries.forEach { tab ->
            val selected = state.selectedTab == tab
            val icon = when (tab) {
              EditorTab.CLOCK -> Icons.Rounded.Schedule
              EditorTab.DEPTH -> Icons.Rounded.Layers
              EditorTab.DATE -> Icons.Rounded.CalendarMonth
              EditorTab.PRESETS -> Icons.Rounded.Style
            }
            TabButton(
              modifier = Modifier.weight(1f),
              label = tab.label,
              icon = icon,
              selected = selected,
              onClick = { viewModel.selectTab(tab) },
            )
          }
        }

        // Scrollable controls body (clipped cleanly so scrolled switches never bleed above!)
        Box(
          modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
            .clipToBounds(),
        ) {
          when (state.selectedTab) {
            EditorTab.CLOCK -> ClockControls(
              config = state.config,
              extractedPalette = state.extractedPalette,
              onUpdate = viewModel::updateConfig,
              onToggleAutoColor = viewModel::toggleAutoPhotoColor,
              onSelectColor = viewModel::selectManualColor,
              onPickCustomFont = {
                fontPicker.launch(arrayOf("font/ttf", "font/otf", "application/x-font-ttf", "application/x-font-opentype", "*/*"))
              },
              onResetPosition = viewModel::resetClockPosition,
            )
            EditorTab.DEPTH -> DepthControls(
              state = state,
              onUpdate = viewModel::updateConfig,
              onRunAi = viewModel::runAiSegmentation,
              onRunSky = viewModel::runSkySegmentation,
              onSetBrushMode = viewModel::setBrushMode,
              onSetBrushSize = viewModel::setBrushSize,
              onResetPhoto = viewModel::resetPhotoTransform,
              onToggleOverlay = viewModel::toggleMaskOverlay,
              onUndo = viewModel::undoMask,
              onClearMask = viewModel::clearMask,
            )
            EditorTab.DATE -> DateControls(
              config = state.config,
              onUpdate = viewModel::updateConfig,
              onResetDate = viewModel::resetDatePosition,
            )
            EditorTab.PRESETS -> PresetsControls(
              presets = state.presets,
              autoRandomEnabled = state.autoRandomEnabled,
              autoRandomIntervalMinutes = state.autoRandomIntervalMinutes,
              onSaveNew = { viewModel.setSavePresetDialogVisible(true) },
              onRandomNow = viewModel::switchToRandomPresetNow,
              onToggleAutoRandom = viewModel::setAutoRandomEnabled,
              onSelectInterval = viewModel::setAutoRandomInterval,
              onApplyPreset = viewModel::applyPresetAndPush,
              onDeletePreset = viewModel::deletePreset,
            )
          }
        }
      }
    }
  }

  if (state.showGuideDialog) {
    OneUiGuideDialog(
      onDismiss = { viewModel.setGuideDialogVisible(false) },
      onOpenSystemPicker = {
        viewModel.setGuideDialogVisible(false)
        viewModel.markWallpaperPickerOpened()
        launchLiveWallpaperChooser(context)
      },
    )
  }

  if (state.showSavePresetDialog) {
    SavePresetDialog(
      onDismiss = { viewModel.setSavePresetDialogVisible(false) },
      onSave = viewModel::savePreset,
    )
  }

  val updateInfo = state.availableUpdate
  if (state.showUpdateDialog && updateInfo != null) {
    UpdateDialog(
      info = updateInfo,
      isDownloading = state.isDownloadingUpdate,
      progress = state.downloadProgress,
      errorMessage = state.updateErrorMessage,
      needsInstallPermission = state.needsInstallPermission,
      hasDownloadedApk = state.downloadedApkPath != null,
      onDismiss = {
        if (!state.isDownloadingUpdate) viewModel.setUpdateDialogVisible(false)
      },
      onDownloadAndInstall = viewModel::downloadAndInstallUpdate,
      onOpenPermissionOrInstall = viewModel::retryLaunchDownloadedApk,
    )
  }

  // Sleek Liquid Glass Winter Splash Overlay (tap anywhere to skip immediately)
  AnimatedVisibility(
    visible = showSplash,
    exit = fadeOut(tween(420, easing = FastOutSlowInEasing)) +
      scaleOut(targetScale = 1.08f, animationSpec = tween(420, easing = FastOutSlowInEasing)),
  ) {
    WinterLaunchSplash(onSkip = { showSplash = false })
  }
  } // End outer Box
}

@Composable
private fun WinterLaunchSplash(onSkip: () -> Unit) {
  val avatarScale = remember { Animatable(0.68f) }
  val avatarAlpha = remember { Animatable(0f) }
  val textAlpha = remember { Animatable(0f) }
  val textOffset = remember { Animatable(28f) }

  val infinite = rememberInfiniteTransition(label = "ring")
  val ringAngle by infinite.animateFloat(
    initialValue = 0f,
    targetValue = 360f,
    animationSpec = infiniteRepeatable(
      animation = tween(durationMillis = 2800, easing = LinearEasing),
    ),
    label = "ring_angle",
  )

  LaunchedEffect(Unit) {
    avatarAlpha.animateTo(1f, tween(340, easing = FastOutSlowInEasing))
    avatarScale.animateTo(
      1f,
      spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
    )
  }
  LaunchedEffect(Unit) {
    delay(220L)
    textAlpha.animateTo(1f, tween(420, easing = FastOutSlowInEasing))
  }
  LaunchedEffect(Unit) {
    delay(220L)
    textOffset.animateTo(0f, tween(440, easing = FastOutSlowInEasing))
  }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(
        Brush.radialGradient(
          colors = listOf(Color(0xFF282438), Color(0xFF10131C), Color(0xFF07090D)),
          radius = 950f,
        ),
      )
      .clickable(onClick = onSkip),
    contentAlignment = Alignment.Center,
  ) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
      // Glowing spinning ring around Winter avatar
      Box(
        modifier = Modifier
          .size(152.dp)
          .graphicsLayer {
            alpha = avatarAlpha.value
            scaleX = avatarScale.value
            scaleY = avatarScale.value
          },
        contentAlignment = Alignment.Center,
      ) {
        Box(
          modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { rotationZ = ringAngle }
            .border(
              width = 3.dp,
              brush = Brush.sweepGradient(
                listOf(
                  Color(0xFFFFF3CD),
                  Color(0xFF7DD3FC),
                  Color(0xFFFFD6E7),
                  Color(0xFFFFF3CD),
                ),
              ),
              shape = CircleShape,
            ),
        )
        Image(
          painter = painterResource(id = R.drawable.ic_winter_photo),
          contentDescription = "DepthClock",
          contentScale = ContentScale.Crop,
          modifier = Modifier
            .size(134.dp)
            .clip(CircleShape)
            .border(1.5.dp, Color.White.copy(alpha = 0.35f), CircleShape),
        )
      }

      Spacer(modifier = Modifier.height(22.dp))

      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.graphicsLayer {
          alpha = textAlpha.value
          translationY = textOffset.value
        },
      ) {
        Text(
          text = "DepthClock",
          color = Color.White,
          fontSize = 28.sp,
          fontWeight = FontWeight.Bold,
          letterSpacing = 0.5.sp,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
          text = "Liquid Glass · Winter Edition",
          color = Color(0xFFFFF3CD).copy(alpha = 0.86f),
          fontSize = 13.sp,
          fontWeight = FontWeight.Medium,
          letterSpacing = 0.8.sp,
        )
      }
    }
  }
}

@Composable
private fun TopBar(
  hasUpdate: Boolean,
  onPickPhoto: () -> Unit,
  onCheckUpdate: () -> Unit,
  onShowGuide: () -> Unit,
  onApply: () -> Unit,
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 12.dp, vertical = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = "DepthClock",
        color = Color.White,
        fontSize = 18.sp,
        fontWeight = FontWeight.Bold,
      )
      Text(
        text = "v${BuildConfig.VERSION_NAME}",
        color = TextMuted,
        fontSize = 11.sp,
        maxLines = 1,
      )
    }
    IconButton(onClick = onPickPhoto) {
      Icon(Icons.Rounded.Image, contentDescription = "Chọn ảnh", tint = Color.White)
    }
    Box {
      IconButton(onClick = onCheckUpdate) {
        Icon(
          Icons.Rounded.SystemUpdate,
          contentDescription = "Cập nhật",
          tint = if (hasUpdate) AccentIce else TextMuted,
        )
      }
      if (hasUpdate) {
        Box(
          modifier = Modifier
            .align(Alignment.TopEnd)
            .padding(top = 10.dp, end = 10.dp)
            .size(8.dp)
            .background(Color(0xFF34D399), CircleShape),
        )
      }
    }
    IconButton(onClick = onShowGuide) {
      Icon(Icons.AutoMirrored.Rounded.HelpOutline, contentDescription = "Hướng dẫn One UI", tint = TextMuted)
    }
    Spacer(modifier = Modifier.width(2.dp))
    Button(
      onClick = onApply,
      colors = ButtonDefaults.buttonColors(containerColor = AccentIce, contentColor = Color(0xFF062033)),
      shape = RoundedCornerShape(14.dp),
      contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
    ) {
      Icon(Icons.Rounded.Wallpaper, contentDescription = null, modifier = Modifier.size(16.dp))
      Spacer(modifier = Modifier.width(5.dp))
      Text("Áp dụng", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
  }
}

@Composable
private fun PreviewPhoneFrame(
  state: EditorUiState,
  dateTime: LocalDateTime,
  onMoveClock: (Float, Float) -> Unit,
  onMoveDate: (Float, Float) -> Unit,
  onTransformPhoto: (Float, Float, Float) -> Unit,
  onBrushStart: () -> Unit,
  onBrushMove: (Float, Float) -> Unit,
  onBrushEnd: () -> Unit,
  onToggleSafeGuide: () -> Unit,
  onCycleMode: () -> Unit,
) {
  val bg = state.backgroundBitmap ?: return
  val currentMode = state.brushMode
  val revision = state.renderRevision
  val context = LocalContext.current

  Box(
    modifier = Modifier
      .fillMaxHeight()
      .aspectRatio(1080f / 2340f)
      .clip(RoundedCornerShape(30.dp))
      .border(2.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(30.dp))
      .pointerInput(currentMode) {
        when (currentMode) {
          BrushMode.MOVE_CLOCK -> {
            detectDragGestures { change, dragAmount ->
              change.consume()
              onMoveClock(dragAmount.x / size.width.toFloat(), dragAmount.y / size.height.toFloat())
            }
          }
          BrushMode.MOVE_DATE -> {
            detectDragGestures { change, dragAmount ->
              change.consume()
              onMoveDate(dragAmount.x / size.width.toFloat(), dragAmount.y / size.height.toFloat())
            }
          }
          BrushMode.MOVE_PHOTO -> {
            detectTransformGestures { _, pan, zoom, _ ->
              onTransformPhoto(zoom, pan.x / size.width.toFloat(), pan.y / size.height.toFloat())
            }
          }
          BrushMode.KEEP_SUBJECT, BrushMode.ERASE_SUBJECT -> {
            detectDragGestures(
              onDragStart = { offset ->
                onBrushStart()
                onBrushMove(offset.x / size.width.toFloat(), offset.y / size.height.toFloat())
              },
              onDrag = { change, _ ->
                change.consume()
                onBrushMove(change.position.x / size.width.toFloat(), change.position.y / size.height.toFloat())
              },
              onDragEnd = { onBrushEnd() },
              onDragCancel = { onBrushEnd() },
            )
          }
        }
      }
      .pointerInput(currentMode) {
        if (currentMode == BrushMode.KEEP_SUBJECT || currentMode == BrushMode.ERASE_SUBJECT) {
          detectTapGestures { offset ->
            onBrushStart()
            onBrushMove(offset.x / size.width.toFloat(), offset.y / size.height.toFloat())
            onBrushEnd()
          }
        }
      },
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      // Touch revision & dateTime so Compose redraws on brush edits / config changes / minute ticks
      @Suppress("UNUSED_EXPRESSION")
      revision
      @Suppress("UNUSED_EXPRESSION")
      dateTime
      drawIntoCanvas { composeCanvas ->
        DepthClockRenderer.drawScene(
          canvas = composeCanvas.nativeCanvas,
          width = size.width.toInt(),
          height = size.height.toInt(),
          background = bg,
          foregroundCutout = state.foregroundCutout,
          frostedBackdrop = state.frostedBackdrop,
          maskOverlay = state.maskBitmap,
          showMaskOverlay = state.showMaskOverlay,
          config = state.config,
          dateTime = dateTime,
          context = context,
        )
      }
    }

    // Subtle Samsung Galaxy A35 One UI safe-zone guides (Editor preview ONLY — never drawn on wallpaper!)
    if (state.showSafeGuide) {
      Column(
        modifier = Modifier
          .align(Alignment.TopCenter)
          .padding(top = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Box(
          modifier = Modifier
            .size(11.dp)
            .clip(CircleShape)
            .background(Color(0x88000000))
            .border(0.8.dp, Color.White.copy(alpha = 0.30f), CircleShape),
        )
        Spacer(modifier = Modifier.height(6.dp))
        Icon(
          imageVector = Icons.Rounded.Lock,
          contentDescription = null,
          tint = Color.White.copy(alpha = 0.42f),
          modifier = Modifier.size(12.dp),
        )
      }

      // Fingerprint + bottom shortcuts + contact-text zone hints (exact Galaxy A35 proportions)
      Box(
        modifier = Modifier
          .align(Alignment.BottomCenter)
          .fillMaxWidth()
          .padding(horizontal = 12.dp, vertical = 12.dp),
      ) {
        Column(
          modifier = Modifier.align(Alignment.BottomCenter),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          // Notification icons pill zone
          Box(
            modifier = Modifier
              .width(58.dp)
              .height(14.dp)
              .clip(RoundedCornerShape(7.dp))
              .border(0.8.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(7.dp)),
          )
          Spacer(modifier = Modifier.height(8.dp))
          // In-display fingerprint sensor hint
          Icon(
            imageVector = Icons.Rounded.Fingerprint,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.28f),
            modifier = Modifier.size(26.dp),
          )
          Spacer(modifier = Modifier.height(6.dp))
          // Bottom left & right shortcut circles
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Box(
              modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .border(0.8.dp, Color.White.copy(alpha = 0.28f), CircleShape),
            )
            Box(
              modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .border(0.8.dp, Color.White.copy(alpha = 0.28f), CircleShape),
            )
          }
        }
      }
    }

    // Guide visibility toggle pill (bottom-left)
    Surface(
      modifier = Modifier
        .align(Alignment.BottomStart)
        .padding(10.dp)
        .clickable { onToggleSafeGuide() },
      color = if (state.showSafeGuide) Color(0xCC090B10) else Color(0x70090B10),
      shape = RoundedCornerShape(12.dp),
      border = BorderStroke(1.dp, if (state.showSafeGuide) Color.White.copy(alpha = 0.30f) else Color.White.copy(alpha = 0.14f)),
    ) {
      Icon(
        imageVector = Icons.Rounded.GridOn,
        contentDescription = "Khung canh A35",
        tint = if (state.showSafeGuide) AccentIce else TextMuted,
        modifier = Modifier
          .padding(6.dp)
          .size(13.dp),
      )
    }

    // Mode pill (bottom-right): cycles Kéo giờ -> Kéo ngày -> Kéo ảnh
    Surface(
      modifier = Modifier
        .align(Alignment.BottomEnd)
        .padding(10.dp)
        .clickable { onCycleMode() },
      color = Color(0xCC090B10),
      shape = RoundedCornerShape(12.dp),
      border = BorderStroke(1.dp, AccentIce.copy(alpha = 0.45f)),
    ) {
      Row(
        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Icon(
          imageVector = when (currentMode) {
            BrushMode.MOVE_CLOCK -> Icons.Rounded.OpenWith
            BrushMode.MOVE_DATE -> Icons.Rounded.CalendarMonth
            BrushMode.MOVE_PHOTO -> Icons.Rounded.PanTool
            BrushMode.KEEP_SUBJECT, BrushMode.ERASE_SUBJECT -> Icons.Rounded.Brush
          },
          contentDescription = null,
          tint = AccentIce,
          modifier = Modifier.size(13.dp),
        )
        Text(
          text = when (currentMode) {
            BrushMode.MOVE_CLOCK -> "Kéo giờ"
            BrushMode.MOVE_DATE -> "Kéo ngày"
            BrushMode.MOVE_PHOTO -> "Kéo ảnh"
            BrushMode.KEEP_SUBJECT -> "Cọ giữ"
            BrushMode.ERASE_SUBJECT -> "Cọ xóa"
          },
          color = Color.White,
          fontSize = 10.sp,
          fontWeight = FontWeight.Medium,
        )
      }
    }
  }
}

@Composable
private fun TabButton(
  modifier: Modifier,
  label: String,
  icon: ImageVector,
  selected: Boolean,
  onClick: () -> Unit,
) {
  Surface(
    modifier = modifier
      .clip(RoundedCornerShape(12.dp))
      .clickable(onClick = onClick),
    color = if (selected) AccentIce.copy(alpha = 0.16f) else Color.Transparent,
    shape = RoundedCornerShape(12.dp),
    border = if (selected) BorderStroke(1.dp, AccentIce.copy(alpha = 0.5f)) else null,
  ) {
    Column(
      modifier = Modifier.padding(vertical = 7.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = label,
        tint = if (selected) AccentIce else TextMuted,
        modifier = Modifier.size(17.dp),
      )
      Spacer(modifier = Modifier.height(2.dp))
      Text(
        text = label,
        color = if (selected) Color.White else TextMuted,
        fontSize = 11.sp,
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        maxLines = 1,
      )
    }
  }
}

@Composable
private fun ClockControls(
  config: ClockConfig,
  extractedPalette: List<Long>,
  onUpdate: ((ClockConfig) -> ClockConfig) -> Unit,
  onToggleAutoColor: () -> Unit,
  onSelectColor: (Long) -> Unit,
  onPickCustomFont: () -> Unit,
  onResetPosition: () -> Unit,
) {
  Column(
    modifier = Modifier
      .fillMaxSize()
      .verticalScroll(rememberScrollState())
      .padding(horizontal = 16.dp, vertical = 4.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      ClockStyle.entries.forEach { style ->
        FilterChip(
          selected = config.clockStyle == style,
          onClick = { onUpdate { it.copy(clockStyle = style) } },
          label = { Text(style.label, fontSize = 12.sp) },
          colors = chipColors(),
        )
      }
    }

    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      ClockFont.entries.forEach { font ->
        FilterChip(
          selected = !config.useCustomFont && config.clockFont == font,
          onClick = { onUpdate { it.copy(useCustomFont = false, clockFont = font) } },
          label = { Text(font.label, fontSize = 12.sp) },
          colors = chipColors(),
        )
      }
      FilterChip(
        selected = config.useCustomFont,
        onClick = onPickCustomFont,
        leadingIcon = { Icon(Icons.Rounded.FontDownload, contentDescription = null, modifier = Modifier.size(15.dp)) },
        label = {
          Text(
            if (config.useCustomFont && config.customFontName.isNotBlank()) config.customFontName else "Chọn .ttf",
            fontSize = 12.sp,
            maxLines = 1,
          )
        },
        colors = chipColors(),
      )
      FilterChip(
        selected = config.use24Hour,
        onClick = { onUpdate { it.copy(use24Hour = !it.use24Hour) } },
        label = { Text(if (config.use24Hour) "24h" else "12h", fontSize = 12.sp) },
        colors = chipColors(),
      )
    }

    // Auto color from wallpaper + extracted palette row
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState()),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      FilterChip(
        selected = config.autoColorFromPhoto,
        onClick = onToggleAutoColor,
        leadingIcon = { Icon(Icons.Rounded.Palette, contentDescription = null, modifier = Modifier.size(15.dp)) },
        label = { Text("Tự theo ảnh", fontSize = 11.sp) },
        colors = chipColors(),
      )
      extractedPalette.forEach { hex ->
        val selected = config.clockColorHex == hex
        Box(
          modifier = Modifier
            .size(26.dp)
            .clip(CircleShape)
            .background(Color(hex))
            .border(
              width = if (selected) 2.5.dp else 1.dp,
              color = if (selected) AccentIce else Color.White.copy(alpha = 0.28f),
              shape = CircleShape,
            )
            .clickable { onSelectColor(hex) },
          contentAlignment = Alignment.Center,
        ) {
          if (selected) {
            Icon(
              Icons.Rounded.Check,
              contentDescription = null,
              tint = Color(0xFF0F172A),
              modifier = Modifier.size(13.dp),
            )
          }
        }
      }
    }

    // Classic color swatches + reset position
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        ColorSwatches.forEach { (hex, _) ->
          val selected = !config.autoColorFromPhoto && config.clockColorHex == hex
          Box(
            modifier = Modifier
              .size(26.dp)
              .clip(CircleShape)
              .background(Color(hex))
              .border(
                width = if (selected) 2.5.dp else 1.dp,
                color = if (selected) AccentIce else Color.White.copy(alpha = 0.25f),
                shape = CircleShape,
              )
              .clickable { onSelectColor(hex) },
            contentAlignment = Alignment.Center,
          ) {
            if (selected) {
              Icon(
                Icons.Rounded.Check,
                contentDescription = null,
                tint = if (hex == 0xFF1F2937L) Color.White else Color(0xFF0F172A),
                modifier = Modifier.size(13.dp),
              )
            }
          }
        }
      }
      TextButton(onClick = onResetPosition, contentPadding = PaddingValues(horizontal = 8.dp)) {
        Icon(Icons.Rounded.RestartAlt, contentDescription = null, tint = AccentIce, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(4.dp))
        Text("Giữa", color = AccentIce, fontSize = 12.sp)
      }
    }

    // Clock layout orientation: Ngang / 2 dòng / Cột dọc
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      ClockLayout.entries.forEach { layout ->
        FilterChip(
          selected = config.clockLayout == layout,
          onClick = { onUpdate { it.copy(clockLayout = layout) } },
          label = { Text(layout.label, fontSize = 12.sp) },
          colors = chipColors(),
        )
      }
      listOf(0f to "0°", -90f to "-90°", 90f to "+90°", -15f to "-15°", 15f to "+15°").forEach { (deg, lbl) ->
        FilterChip(
          selected = kotlin.math.abs(config.clockRotationDeg - deg) < 0.5f,
          onClick = { onUpdate { it.copy(clockRotationDeg = deg) } },
          label = { Text(lbl, fontSize = 11.sp) },
          colors = chipColors(),
        )
      }
    }

    LabeledSlider(
      label = "Góc xoay đồng hồ",
      valueText = "${config.clockRotationDeg.toInt()}°",
      value = config.clockRotationDeg,
      range = -180f..180f,
      onValueChange = { v -> onUpdate { it.copy(clockRotationDeg = v) } },
    )
    LabeledSlider(
      label = "Cỡ chữ",
      valueText = "${(config.clockSizeFraction * 100).toInt()}%",
      value = config.clockSizeFraction,
      range = 0.18f..0.52f,
      onValueChange = { v -> onUpdate { it.copy(clockSizeFraction = v) } },
    )
    LabeledSlider(
      label = "Chiều cao số",
      valueText = String.format("%.2fx", config.clockScaleY),
      value = config.clockScaleY,
      range = 0.45f..2.20f,
      onValueChange = { v -> onUpdate { it.copy(clockScaleY = v) } },
    )
    LabeledSlider(
      label = "Giãn chữ",
      valueText = String.format("%.2f", config.letterSpacing),
      value = config.letterSpacing,
      range = -0.08f..0.16f,
      onValueChange = { v -> onUpdate { it.copy(letterSpacing = v) } },
    )
    LabeledSlider(
      label = "Ánh kính mờ",
      valueText = "${(config.glassIntensity * 100).toInt()}%",
      value = config.glassIntensity,
      range = 0f..1f,
      onValueChange = { v -> onUpdate { it.copy(glassIntensity = v) } },
    )
    LabeledSlider(
      label = "Độ rõ / trong suốt",
      valueText = "${(config.opacity * 100).toInt()}%",
      value = config.opacity,
      range = 0.2f..1f,
      onValueChange = { v -> onUpdate { it.copy(opacity = v) } },
    )
    Spacer(modifier = Modifier.height(6.dp))
  }
}

@Composable
private fun DepthControls(
  state: EditorUiState,
  onUpdate: ((ClockConfig) -> ClockConfig) -> Unit,
  onRunAi: () -> Unit,
  onRunSky: () -> Unit,
  onSetBrushMode: (BrushMode) -> Unit,
  onSetBrushSize: (Float) -> Unit,
  onResetPhoto: () -> Unit,
  onToggleOverlay: () -> Unit,
  onUndo: () -> Unit,
  onClearMask: () -> Unit,
) {
  val config = state.config
  Column(
    modifier = Modifier
      .fillMaxSize()
      .verticalScroll(rememberScrollState())
      .padding(horizontal = 16.dp, vertical = 4.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    SwitchRow(
      label = "Bật hiệu ứng ẩn sau chủ thể",
      checked = config.depthEnabled,
      onCheckedChange = { checked -> onUpdate { it.copy(depthEnabled = checked) } },
    )

    // Primary segmentation triggers
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      Button(
        onClick = onRunAi,
        enabled = !state.isSegmenting,
        modifier = Modifier.weight(1f),
        colors = ButtonDefaults.buttonColors(containerColor = AccentIce, contentColor = Color(0xFF062033)),
        shape = RoundedCornerShape(12.dp),
        contentPadding = PaddingValues(vertical = 8.dp),
      ) {
        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text("Tự tách AI", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
      }
      OutlinedButton(
        onClick = onRunSky,
        enabled = !state.isSegmenting,
        modifier = Modifier.weight(1f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, AccentIce.copy(alpha = 0.6f)),
        contentPadding = PaddingValues(vertical = 8.dp),
      ) {
        Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, tint = AccentIce, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text("Tách trời (Offline)", color = Color.White, fontSize = 12.sp)
      }
    }

    // Photo transform + Manual brush row
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      FilterChip(
        selected = state.brushMode == BrushMode.MOVE_PHOTO,
        onClick = {
          onSetBrushMode(if (state.brushMode == BrushMode.MOVE_PHOTO) BrushMode.MOVE_CLOCK else BrushMode.MOVE_PHOTO)
        },
        leadingIcon = { Icon(Icons.Rounded.PanTool, null, Modifier.size(15.dp)) },
        label = { Text("Kéo/Phóng ảnh", fontSize = 11.sp) },
        colors = chipColors(),
      )
      FilterChip(
        selected = state.brushMode == BrushMode.KEEP_SUBJECT,
        onClick = {
          onSetBrushMode(if (state.brushMode == BrushMode.KEEP_SUBJECT) BrushMode.MOVE_CLOCK else BrushMode.KEEP_SUBJECT)
        },
        leadingIcon = { Icon(Icons.Rounded.Brush, null, Modifier.size(15.dp)) },
        label = { Text("Cọ giữ (che giờ)", fontSize = 11.sp) },
        colors = chipColors(),
      )
      FilterChip(
        selected = state.brushMode == BrushMode.ERASE_SUBJECT,
        onClick = {
          onSetBrushMode(if (state.brushMode == BrushMode.ERASE_SUBJECT) BrushMode.MOVE_CLOCK else BrushMode.ERASE_SUBJECT)
        },
        leadingIcon = { Icon(Icons.Rounded.CleaningServices, null, Modifier.size(15.dp)) },
        label = { Text("Cọ xóa (lộ giờ)", fontSize = 11.sp) },
        colors = chipColors(),
      )
      FilterChip(
        selected = state.showMaskOverlay,
        onClick = onToggleOverlay,
        leadingIcon = {
          Icon(
            if (state.showMaskOverlay) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
            null,
            Modifier.size(15.dp),
          )
        },
        label = { Text("Vùng đỏ", fontSize = 11.sp) },
        colors = chipColors(),
      )
      IconButton(onClick = onUndo, enabled = state.canUndoMask) {
        Icon(
          Icons.AutoMirrored.Rounded.Undo,
          contentDescription = "Hoàn tác",
          tint = if (state.canUndoMask) Color.White else TextMuted.copy(alpha = 0.4f),
        )
      }
      IconButton(onClick = { onUpdate { it.copy(invertMask = !it.invertMask) } }) {
        Icon(Icons.Rounded.SwapHoriz, contentDescription = "Đảo vùng", tint = if (config.invertMask) AccentIce else Color.White)
      }
      IconButton(onClick = onClearMask) {
        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Xóa vùng che", tint = Color(0xFFFCA5A5))
      }
    }

    if (state.brushMode == BrushMode.MOVE_PHOTO) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Box(modifier = Modifier.weight(1f)) {
          LabeledSlider(
            label = "Phóng to ảnh (kéo 1 ngón hoặc chụm 2 ngón)",
            valueText = String.format("%.2fx", config.photoScale),
            value = config.photoScale,
            range = 1.0f..3.0f,
            onValueChange = { v -> onUpdate { it.copy(photoScale = v) } },
          )
        }
        TextButton(onClick = onResetPhoto, contentPadding = PaddingValues(horizontal = 8.dp)) {
          Icon(Icons.Rounded.RestartAlt, contentDescription = null, tint = AccentIce, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(3.dp))
          Text("Gốc", color = AccentIce, fontSize = 12.sp)
        }
      }
    } else if (state.brushMode == BrushMode.KEEP_SUBJECT || state.brushMode == BrushMode.ERASE_SUBJECT) {
      LabeledSlider(
        label = "Kích thước cọ tay",
        valueText = "${(state.brushSizeNorm * 100).toInt()}%",
        value = state.brushSizeNorm,
        range = 0.025f..0.16f,
        onValueChange = onSetBrushSize,
      )
    } else {
      LabeledSlider(
        label = "Phóng to ảnh (chạm nút Kéo ảnh để di chuyển)",
        valueText = String.format("%.2fx", config.photoScale),
        value = config.photoScale,
        range = 1.0f..3.0f,
        onValueChange = { v -> onUpdate { it.copy(photoScale = v) } },
      )
      LabeledSlider(
        label = "Độ nhạy tách trời",
        valueText = "${(config.maskThreshold * 100).toInt()}%",
        value = config.maskThreshold,
        range = 0.10f..0.90f,
        onValueChange = { v -> onUpdate { it.copy(maskThreshold = v) } },
      )
      LabeledSlider(
        label = "Độ mềm viền",
        valueText = "${config.maskFeather}px",
        value = config.maskFeather.toFloat(),
        range = 0f..6f,
        onValueChange = { v -> onUpdate { it.copy(maskFeather = v.toInt()) } },
      )
    }
    Spacer(modifier = Modifier.height(6.dp))
  }
}

@Composable
private fun DateControls(
  config: ClockConfig,
  onUpdate: ((ClockConfig) -> ClockConfig) -> Unit,
  onResetDate: () -> Unit,
) {
  Column(
    modifier = Modifier
      .fillMaxSize()
      .verticalScroll(rememberScrollState())
      .padding(horizontal = 16.dp, vertical = 2.dp),
    verticalArrangement = Arrangement.spacedBy(2.dp),
  ) {
    SwitchRow(
      label = "Hiển thị ngày dương",
      checked = config.showDate,
      onCheckedChange = { checked -> onUpdate { it.copy(showDate = checked) } },
    )
    SwitchRow(
      label = "Kèm lịch âm Việt Nam",
      checked = config.showLunarDate,
      onCheckedChange = { checked -> onUpdate { it.copy(showLunarDate = checked) } },
    )
    SwitchRow(
      label = "Cho ngày nằm sau chủ thể",
      checked = config.dateBehindSubject,
      onCheckedChange = { checked -> onUpdate { it.copy(dateBehindSubject = checked) } },
    )
    // Date orientation: 1 dòng / 2 dòng / Xoay dọc + quick angle chips
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      DateLayout.entries.forEach { layout ->
        FilterChip(
          selected = config.dateLayout == layout,
          onClick = {
            onUpdate {
              val rot = if (layout == DateLayout.VERTICAL && kotlin.math.abs(it.dateRotationDeg) < 0.5f) -90f
              else if (layout != DateLayout.VERTICAL && kotlin.math.abs(it.dateRotationDeg + 90f) < 0.5f) 0f
              else it.dateRotationDeg
              it.copy(dateLayout = layout, dateRotationDeg = rot)
            }
          },
          label = { Text(layout.label, fontSize = 11.sp) },
          colors = chipColors(),
        )
      }
      listOf(0f to "0°", -90f to "-90°", 90f to "+90°").forEach { (deg, lbl) ->
        FilterChip(
          selected = kotlin.math.abs(config.dateRotationDeg - deg) < 0.5f,
          onClick = { onUpdate { it.copy(dateRotationDeg = deg) } },
          label = { Text(lbl, fontSize = 11.sp) },
          colors = chipColors(),
        )
      }
    }
    LabeledSlider(
      label = "Góc xoay ngày",
      valueText = "${config.dateRotationDeg.toInt()}°",
      value = config.dateRotationDeg,
      range = -180f..180f,
      onValueChange = { v -> onUpdate { it.copy(dateRotationDeg = v) } },
    )
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Box(modifier = Modifier.weight(1f)) {
        LabeledSlider(
          label = "Vị trí ngày (hoặc chọn Kéo ngày để rê tay)",
          valueText = "${(config.dateYFraction * 100).toInt()}%",
          value = config.dateYFraction,
          range = 0.03f..0.85f,
          onValueChange = { v -> onUpdate { it.copy(dateYFraction = v) } },
        )
      }
      TextButton(onClick = onResetDate, contentPadding = PaddingValues(horizontal = 6.dp)) {
        Icon(Icons.Rounded.RestartAlt, contentDescription = null, tint = AccentIce, modifier = Modifier.size(16.dp))
        Text("Giữa", color = AccentIce, fontSize = 11.sp)
      }
    }
    LabeledSlider(
      label = "Cỡ chữ ngày",
      valueText = "${(config.dateScale * 100).toInt()}%",
      value = config.dateScale,
      range = 0.70f..1.35f,
      onValueChange = { v -> onUpdate { it.copy(dateScale = v) } },
    )
  }
}

@Composable
private fun PresetsControls(
  presets: List<WallpaperPreset>,
  autoRandomEnabled: Boolean,
  autoRandomIntervalMinutes: Int,
  onSaveNew: () -> Unit,
  onRandomNow: () -> Unit,
  onToggleAutoRandom: (Boolean) -> Unit,
  onSelectInterval: (Int) -> Unit,
  onApplyPreset: (WallpaperPreset) -> Unit,
  onDeletePreset: (String) -> Unit,
) {
  val context = LocalContext.current
  Column(
    modifier = Modifier
      .fillMaxSize()
      .verticalScroll(rememberScrollState())
      .padding(horizontal = 16.dp, vertical = 6.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      Button(
        onClick = onSaveNew,
        modifier = Modifier.weight(1.3f),
        colors = ButtonDefaults.buttonColors(containerColor = CardDark, contentColor = Color.White),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, AccentIce.copy(alpha = 0.45f)),
        contentPadding = PaddingValues(vertical = 8.dp),
      ) {
        Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, tint = AccentIce, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text("Lưu mẫu mới", fontSize = 12.sp)
      }
      Button(
        onClick = onRandomNow,
        enabled = presets.isNotEmpty(),
        modifier = Modifier.weight(1f),
        colors = ButtonDefaults.buttonColors(containerColor = AccentIce, contentColor = Color(0xFF062033)),
        shape = RoundedCornerShape(12.dp),
        contentPadding = PaddingValues(vertical = 8.dp),
      ) {
        Icon(Icons.Rounded.Shuffle, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(5.dp))
        Text("Ngẫu nhiên", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
      }
    }

    SwitchRow(
      label = "Tự đổi ngẫu nhiên từ các mẫu đã lưu",
      checked = autoRandomEnabled,
      onCheckedChange = onToggleAutoRandom,
    )

    if (autoRandomEnabled) {
      val intervals = listOf(0 to "Mỗi bật màn", 15 to "15 phút", 30 to "30 phút", 60 to "1 giờ", 180 to "3 giờ")
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        intervals.forEach { (min, label) ->
          FilterChip(
            selected = autoRandomIntervalMinutes == min,
            onClick = { onSelectInterval(min) },
            label = { Text(label, fontSize = 11.sp) },
            colors = chipColors(),
          )
        }
      }
    }

    if (presets.isEmpty()) {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(92.dp),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = "Chưa có mẫu nào được lưu.\nTùy chỉnh xong bấm \"Lưu mẫu mới\" để thêm vào bộ xoay ngẫu nhiên.",
          color = TextMuted,
          fontSize = 12.sp,
          lineHeight = 18.sp,
        )
      }
    } else {
      LazyRow(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        items(presets, key = { it.id }) { preset ->
          val thumbBitmap = remember(preset.id) {
            val file = WallpaperStorage.presetThumbnailFile(context, preset)
            if (file.exists()) BitmapFactory.decodeFile(file.absolutePath) else null
          }
          Surface(
            modifier = Modifier
              .width(88.dp)
              .height(148.dp)
              .clip(RoundedCornerShape(14.dp))
              .clickable { onApplyPreset(preset) },
            color = CardDark,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
          ) {
            Box(modifier = Modifier.fillMaxSize()) {
              if (thumbBitmap != null) {
                Image(
                  bitmap = thumbBitmap.asImageBitmap(),
                  contentDescription = preset.name,
                  contentScale = ContentScale.Crop,
                  modifier = Modifier.fillMaxSize(),
                )
              }
              Box(
                modifier = Modifier
                  .fillMaxWidth()
                  .align(Alignment.BottomCenter)
                  .background(
                    Brush.verticalGradient(listOf(Color.Transparent, Color(0xD9000000))),
                  )
                  .padding(horizontal = 6.dp, vertical = 5.dp),
              ) {
                Text(
                  text = preset.name,
                  color = Color.White,
                  fontSize = 10.sp,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              IconButton(
                onClick = { onDeletePreset(preset.id) },
                modifier = Modifier
                  .align(Alignment.TopEnd)
                  .padding(2.dp)
                  .size(24.dp)
                  .background(Color(0x99000000), CircleShape),
              ) {
                Icon(
                  Icons.Rounded.DeleteOutline,
                  contentDescription = "Xóa",
                  tint = Color(0xFFFCA5A5),
                  modifier = Modifier.size(14.dp),
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun SwitchRow(
  label: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .height(34.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Text(text = label, color = Color.White, fontSize = 13.sp, modifier = Modifier.weight(1f))
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      colors = SwitchDefaults.colors(
        checkedThumbColor = Color(0xFF062033),
        checkedTrackColor = AccentIce,
      ),
    )
  }
}

@Composable
private fun LabeledSlider(
  label: String,
  valueText: String,
  value: Float,
  range: ClosedFloatingPointRange<Float>,
  onValueChange: (Float) -> Unit,
) {
  Column(modifier = Modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(label, color = TextMuted, fontSize = 12.sp)
      Text(valueText, color = AccentIce, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
    Slider(
      value = value.coerceIn(range.start, range.endInclusive),
      onValueChange = onValueChange,
      valueRange = range,
      modifier = Modifier.height(28.dp),
      colors = SliderDefaults.colors(
        thumbColor = AccentIce,
        activeTrackColor = AccentIce,
        inactiveTrackColor = Color.White.copy(alpha = 0.16f),
      ),
    )
  }
}

@Composable
private fun chipColors() = FilterChipDefaults.filterChipColors(
  containerColor = CardDark,
  labelColor = Color.White,
  iconColor = TextMuted,
  selectedContainerColor = AccentIce.copy(alpha = 0.22f),
  selectedLabelColor = AccentIce,
  selectedLeadingIconColor = AccentIce,
)

@Composable
private fun OneUiGuideDialog(
  onDismiss: () -> Unit,
  onOpenSystemPicker: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = PanelDark,
    titleContentColor = Color.White,
    textContentColor = Color(0xFFE2E8F0),
    title = { Text("Hướng dẫn cho Samsung Galaxy A35", fontSize = 17.sp, fontWeight = FontWeight.Bold) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("1. Đổi nền siêu nhanh (sau lần đặt đầu tiên): bấm bất kỳ mẫu nào trong tab \"Mẫu\" là màn khóa đổi ngay lập tức — không cần mở lại bộ chọn của Samsung!", fontSize = 13.sp)
        Text("2. Đổi nền không cần mở app: kéo thanh trạng thái xuống → bấm dấu (+) thêm ô \"Đổi nền Depth\" vào Quick Settings. Mỗi lần bấm sẽ tự chuyển sang mẫu tiếp theo! (Hoặc nhấn giữ icon DepthClock → \"Đổi nền nhanh\".)", fontSize = 13.sp)
        Text("3. Nếu đổi máy/gỡ đặt lại hình nền, bấm nút \"Đặt lại hình nền\" bên dưới để mở lại bộ chọn Live Wallpaper của Samsung.", fontSize = 13.sp)
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) {
        Text("Đã hiểu", color = AccentIce, fontWeight = FontWeight.SemiBold)
      }
    },
    dismissButton = {
      TextButton(onClick = onOpenSystemPicker) {
        Text("Đặt lại hình nền", color = TextMuted)
      }
    },
  )
}

@Composable
private fun SavePresetDialog(
  onDismiss: () -> Unit,
  onSave: (String) -> Unit,
) {
  var name by remember { mutableStateOf("") }
  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = PanelDark,
    titleContentColor = Color.White,
    title = { Text("Lưu mẫu hình nền", fontSize = 17.sp, fontWeight = FontWeight.Bold) },
    text = {
      OutlinedTextField(
        value = name,
        onValueChange = { name = it },
        placeholder = { Text("Ví dụ: Phố Sài Gòn sáng") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )
    },
    confirmButton = {
      TextButton(onClick = { onSave(name) }) {
        Text("Lưu", color = AccentIce, fontWeight = FontWeight.SemiBold)
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Hủy", color = TextMuted)
      }
    },
  )
}

@Composable
private fun UpdateDialog(
  info: UpdateInfo,
  isDownloading: Boolean,
  progress: Float,
  errorMessage: String?,
  needsInstallPermission: Boolean,
  hasDownloadedApk: Boolean,
  onDismiss: () -> Unit,
  onDownloadAndInstall: () -> Unit,
  onOpenPermissionOrInstall: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = PanelDark,
    titleContentColor = Color.White,
    textContentColor = Color(0xFFE2E8F0),
    title = {
      Column {
        Text("Có bản cập nhật mới!", fontSize = 17.sp, fontWeight = FontWeight.Bold)
        val sizeStr = UpdaterUtils.formatMegabytes(info.apkSizeBytes)
        Text(
          text = "v${BuildConfig.VERSION_NAME} → v${info.versionName}" + if (sizeStr.isNotEmpty()) " ($sizeStr)" else "",
          color = AccentIce,
          fontSize = 12.sp,
          fontWeight = FontWeight.Medium,
        )
      }
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (info.releaseNotes.isNotBlank()) {
          val parsedLines = remember(info.releaseNotes) { ReleaseNotesFormatter.parse(info.releaseNotes) }
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(5.dp),
          ) {
            parsedLines.forEach { line ->
              val annotated = buildAnnotatedString {
                if (line.bulletPrefix.isNotEmpty()) {
                  withStyle(SpanStyle(color = AccentIce, fontWeight = FontWeight.Bold)) {
                    append(line.bulletPrefix)
                  }
                }
                line.spans.forEach { span ->
                  when {
                    span.isCode -> withStyle(SpanStyle(color = AccentIce, fontWeight = FontWeight.Medium)) {
                      append(span.text)
                    }
                    span.isBold -> withStyle(SpanStyle(color = Color.White, fontWeight = FontWeight.SemiBold)) {
                      append(span.text)
                    }
                    else -> withStyle(SpanStyle(color = Color(0xFFCBD5E1))) {
                      append(span.text)
                    }
                  }
                }
              }
              Text(
                text = annotated,
                fontSize = if (line.isHeading) 14.sp else 13.sp,
                lineHeight = 18.sp,
                modifier = Modifier.padding(
                  start = (line.indentLevel * 14).dp,
                  top = if (line.isHeading) 2.dp else 0.dp,
                ),
              )
            }
          }
        } else {
          Text(
            text = "Bản cập nhật từ GitHub (${AppUpdater.GITHUB_OWNER}/${AppUpdater.GITHUB_REPO}).",
            fontSize = 13.sp,
          )
        }

        if (isDownloading) {
          Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            LinearProgressIndicator(
              progress = { progress.coerceIn(0f, 1f) },
              modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(4.dp)),
              color = AccentIce,
              trackColor = Color.White.copy(alpha = 0.16f),
            )
            Text(
              text = "Đang tải APK: ${(progress * 100).toInt()}%",
              color = TextMuted,
              fontSize = 12.sp,
            )
          }
        }

        if (needsInstallPermission) {
          Text(
            text = "Đã tải xong! Anh cần bật quyền \"Cài đặt ứng dụng không xác định\" cho DepthClock để Android cập nhật tự động, rồi quay lại bấm \"Cài đặt ngay\".",
            color = Color(0xFFFDE68A),
            fontSize = 12.sp,
          )
        }

        if (errorMessage != null) {
          Text(text = errorMessage, color = Color(0xFFFCA5A5), fontSize = 12.sp)
        }
      }
    },
    confirmButton = {
      if (needsInstallPermission) {
        TextButton(onClick = onOpenPermissionOrInstall) {
          Text("Mở quyền & Cài đặt", color = AccentIce, fontWeight = FontWeight.SemiBold)
        }
      } else if (hasDownloadedApk && !isDownloading && errorMessage == null) {
        TextButton(onClick = onOpenPermissionOrInstall) {
          Text("Cài đặt ngay", color = AccentIce, fontWeight = FontWeight.SemiBold)
        }
      } else {
        TextButton(onClick = onDownloadAndInstall, enabled = !isDownloading) {
          Text(
            if (isDownloading) "Đang tải..." else "Tải & Cài đặt",
            color = if (isDownloading) TextMuted else AccentIce,
            fontWeight = FontWeight.SemiBold,
          )
        }
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss, enabled = !isDownloading) {
        Text("Để sau", color = TextMuted)
      }
    },
  )
}

private fun launchLiveWallpaperChooser(context: Context) {
  val component = ComponentName(context, DepthWallpaperService::class.java)
  val directIntent = Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).apply {
    putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, component)
  }
  val started = runCatching {
    context.startActivity(directIntent)
    true
  }.getOrDefault(false)
  if (!started) {
    runCatching {
      context.startActivity(Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER))
    }
  }
}
