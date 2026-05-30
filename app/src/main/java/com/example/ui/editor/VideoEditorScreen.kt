package com.example.ui.editor

import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.*
import com.example.data.api.ColorGradingConfig
import com.example.data.api.GeminiApi
import kotlin.math.absoluteValue
import kotlin.math.sin

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoEditorScreen(
    viewModel: VideoEditorViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    
    // ViewModel state bindings
    val currentProject by viewModel.currentProject.collectAsStateWithLifecycle()
    val projectsList by viewModel.projects.collectAsStateWithLifecycle()
    val playbackProgress by viewModel.playbackProgress.collectAsStateWithLifecycle()
    val isPlaying by viewModel.isPlaying.collectAsStateWithLifecycle()
    val trimStart by viewModel.trimStart.collectAsStateWithLifecycle()
    val trimEnd by viewModel.trimEnd.collectAsStateWithLifecycle()
    val selectedTrack by viewModel.selectedTrack.collectAsStateWithLifecycle()
    val colorGrading by viewModel.aiColorGrading.collectAsStateWithLifecycle()
    val isLoadingAI by viewModel.isLoadingAI.collectAsStateWithLifecycle()
    val aiFeedbackMessage by viewModel.aiFeedbackMessage.collectAsStateWithLifecycle()
    val isExporting by viewModel.isExporting.collectAsStateWithLifecycle()
    val exportResult by viewModel.exportResult.collectAsStateWithLifecycle()
    val frameIndex by viewModel.currentSceneFrameIndex.collectAsStateWithLifecycle()

    val textOverlays by viewModel.textOverlays.collectAsStateWithLifecycle()
    val stickerOverlays by viewModel.stickerOverlays.collectAsStateWithLifecycle()
    val subtitleOverlays by viewModel.subtitleOverlays.collectAsStateWithLifecycle()

    // UI state controls
    var activeTab by remember { mutableStateOf("trim") } // "trim", "filters", "text", "ai", "projects", "export"
    var showNewProjectDialog by remember { mutableStateOf(false) }

    // Floating UI help snackbar or status info
    val isApiConfigured = remember { GeminiApi.isKeyConfigured() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .drawBehind {
                // Base solid deep black background
                drawRect(Color(0xFF0F0F10))

                // Subtle glowing indigo/blue light in top-right area
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFF6366F1).copy(alpha = 0.16f), Color.Transparent),
                        center = Offset(size.width * 0.82f, size.height * 0.12f),
                        radius = size.width * 0.65f
                    ),
                    center = Offset(size.width * 0.82f, size.height * 0.12f),
                    radius = size.width * 0.65f
                )

                // Subtle glowing violet light in bottom-left area
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFFA855F7).copy(alpha = 0.10f), Color.Transparent),
                        center = Offset(size.width * 0.18f, size.height * 0.80f),
                        radius = size.width * 0.55f
                    ),
                    center = Offset(size.width * 0.18f, size.height * 0.80f),
                    radius = size.width * 0.55f
                )
            }
            .windowInsetsPadding(WindowInsets.statusBars)
    ) {
        Column(
            modifier = Modifier.fillMaxSize()
        ) {
            // 1. TOP TITLE HEADER BAR (Frosted glass effect)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.20f))
                    .drawBehind {
                        // Subtle frosted bottom border line
                        drawLine(
                            color = Color.White.copy(alpha = 0.08f),
                            start = Offset(0f, size.height),
                            end = Offset(size.width, size.height),
                            strokeWidth = 1.dp.toPx()
                        )
                    }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.MovieCreation,
                        contentDescription = "App Logo",
                        tint = Color(0xFFD0BCFF),
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "PocketCut AI",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                letterSpacing = 0.5.sp
                            )
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .background(if (isApiConfigured) Color(0xFF00FFCC) else Color(0xFFFFB300), CircleShape)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (isApiConfigured) "Online AI Active ✨" else "Offline Studio 🟢",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    color = if (isApiConfigured) Color(0xFF00FFCC) else Color(0xFFFFB300)
                                )
                            )
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    // Small quick project pill dropdown
                    Button(
                        onClick = { activeTab = "projects" },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White.copy(alpha = 0.08f),
                            contentColor = Color.White
                        ),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Icon(Icons.Default.Folder, contentDescription = "Projects", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = currentProject?.title ?: "Select Project",
                            fontSize = 12.sp,
                            maxLines = 1,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }

            // 2. VIDEO CANVAS PLAYBACK PREVIEW (Adaptive boundary layout)
            currentProject?.let { proj ->
                Box(
                    modifier = Modifier
                        .weight(1.2f)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF16151A).copy(alpha = 0.55f))
                        .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    // Dynamic Canvas aspect ratio wrapper
                    val canvasModifier = when (proj.aspectRatio) {
                        "9:16" -> Modifier
                            .fillMaxHeight()
                            .aspectRatio(9f / 16f)
                        "1:1" -> Modifier
                            .fillMaxSize()
                            .aspectRatio(1f)
                        else -> Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                    }

                    BoxWithConstraints(
                        modifier = canvasModifier
                            .background(Color.DarkGray)
                            .clip(RectangleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        val maxW = this.maxWidth
                        val maxH = this.maxHeight

                        // Renders custom animated graphic simulation with direct color filter multipliers applied
                        LiveVideoSimCanvas(
                            sceneName = proj.selectedStockVideo,
                            frameIndex = frameIndex,
                            grading = colorGrading,
                            bgTemplate = if (proj.bgRemoved) proj.bgTemplateName else "none",
                            modifier = Modifier.fillMaxSize()
                        )

                        // Draw subtitles layer
                        val activeSubtitle = subtitleOverlays.firstOrNull {
                            playbackProgress in it.startTime..it.endTime
                        }
                        if (activeSubtitle != null) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = 24.dp).padding(horizontal = 16.dp)
                                    .background(
                                        Color.Black.copy(alpha = 0.72f),
                                        RoundedCornerShape(8.dp)
                                    )
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = activeSubtitle.text,
                                    color = Color(0xFFFFFF33), // Elegant cinema yellow text
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }

                        // Renders interactive drag-to-position custom texts
                        textOverlays.forEach { textItem ->
                            if (playbackProgress in textItem.startTime..textItem.endTime) {
                                var positionX by remember(textItem.id) { mutableStateOf(textItem.x) }
                                var positionY by remember(textItem.id) { mutableStateOf(textItem.y) }

                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .pointerInput(textItem.id) {
                                            detectDragGestures { change, dragAmount ->
                                                change.consume()
                                                val normX = dragAmount.x / size.width
                                                val normY = dragAmount.y / size.height
                                                positionX = (positionX + normX).coerceIn(0.05f, 0.95f)
                                                positionY = (positionY + normY).coerceIn(0.05f, 0.95f)
                                                // Save coordinate shifts to viewmodel
                                                viewModel.updateTextOverlay(
                                                    textItem.copy(x = positionX, y = positionY)
                                                )
                                            }
                                        }
                                ) {
                                    Text(
                                        text = textItem.text,
                                        color = Color(android.graphics.Color.parseColor(textItem.colorHex)),
                                        fontSize = textItem.fontSize.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier
                                            .align(Alignment.TopStart)
                                            .offset(
                                                x = (positionX * maxW.value).dp - 32.dp,
                                                y = (positionY * maxH.value).dp - 10.dp
                                            )
                                            .background(Color.Black.copy(alpha = 0.4f), RoundedCornerShape(4.dp))
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }

                        // Renders interactive stickers
                        stickerOverlays.forEach { stickerItem ->
                            if (playbackProgress in stickerItem.startTime..stickerItem.endTime) {
                                var positionX by remember(stickerItem.id) { mutableStateOf(stickerItem.x) }
                                var positionY by remember(stickerItem.id) { mutableStateOf(stickerItem.y) }

                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .pointerInput(stickerItem.id) {
                                            detectDragGestures { change, dragAmount ->
                                                change.consume()
                                                val normX = dragAmount.x / size.width
                                                val normY = dragAmount.y / size.height
                                                positionX = (positionX + normX).coerceIn(0.05f, 0.95f)
                                                positionY = (positionY + normY).coerceIn(0.05f, 0.95f)
                                                viewModel.updateStickerOverlay(
                                                    stickerItem.copy(x = positionX, y = positionY)
                                                )
                                            }
                                        }
                                ) {
                                    Text(
                                        text = stickerItem.stickerType,
                                        fontSize = (36 * stickerItem.scale).sp,
                                        modifier = Modifier
                                            .align(Alignment.TopStart)
                                            .offset(
                                                x = (positionX * maxW.value).dp - 24.dp,
                                                y = (positionY * maxH.value).dp - 24.dp
                                            )
                                    )
                                }
                            }
                        }

                        // Local loading / rendering overlays
                        if (isLoadingAI || isExporting) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black.copy(alpha = 0.75f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    CircularProgressIndicator(color = Color(0xFFD0BCFF))
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text(
                                        text = if (isExporting) "Processing Film..." else "Consulting Gemini AI...",
                                        color = Color.White,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = aiFeedbackMessage,
                                        color = Color.LightGray,
                                        fontSize = 11.sp,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(horizontal = 24.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            } ?: Box(
                modifier = Modifier
                    .weight(1.2f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF16151A).copy(alpha = 0.40f))
                    .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(16.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text("No project selected.", color = Color.Gray)
            }

            // AI dynamic feedback notifier pop bar
            if (aiFeedbackMessage.isNotEmpty() && !isLoadingAI && !isExporting) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFFD0BCFF).copy(alpha = 0.15f))
                        .border(1.dp, Color(0xFFD0BCFF).copy(alpha = 0.3f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = "AI Action",
                            tint = Color(0xFFD0BCFF),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = aiFeedbackMessage,
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            // 3. PLAYBACK CONTROLLER BUTTONS ROW
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Time position tracker text code
                val progressS = playbackProgress / 1000f
                val totalS = (trimEnd - trimStart) / 1000f
                Text(
                    text = String.format("%02d:%04.1f / %02d:%04.1f", (progressS/60).toInt(), progressS % 60, (totalS/60).toInt(), totalS % 60),
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = Color.LightGray,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp
                    )
                )

                // Big play button (Frosted glass circle button)
                IconButton(
                    onClick = { viewModel.playPause() },
                    modifier = Modifier
                        .size(44.dp)
                        .background(Color.White.copy(alpha = 0.12f), CircleShape)
                        .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                        .testTag("play_pause_button")
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = "Play/Pause",
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }

                // Volume slider launcher indicator
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (currentProject?.volume == 0f) Icons.Default.VolumeMute else Icons.Default.VolumeUp,
                        contentDescription = "Audio Volume",
                        tint = Color.LightGray,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = currentProject?.audioTrackName ?: "None",
                        color = Color.LightGray,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            // 4. MULTI-LAYER TIMELINE VISUAL TRACK CONTAINER
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 2.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF16151A).copy(alpha = 0.65f))
                    .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(12.dp))
                    .padding(8.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    // Playhead Scrub bar
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(18.dp)
                            .pointerInput(Unit) {
                                detectDragGestures { change, dragAmount ->
                                    change.consume()
                                    val percent = (change.position.x / size.width).coerceIn(0f, 1f)
                                    val target = trimStart + (percent * (trimEnd - trimStart)).toLong()
                                    viewModel.seekTo(target)
                                }
                            }
                    ) {
                        val duration = (trimEnd - trimStart)
                        val ratio = if (duration > 0) (playbackProgress - trimStart).toFloat() / duration else 0f
                        
                        // Rule increments
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val itemsCount = 10
                            val spacing = size.width / itemsCount
                            for (i in 0..itemsCount) {
                                drawLine(
                                    color = Color.DarkGray,
                                    start = Offset(i * spacing, size.height),
                                    end = Offset(i * spacing, size.height * 0.4f),
                                    strokeWidth = 1.dp.toPx()
                                )
                            }
                            // Glow playhead tick
                            drawLine(
                                color = Color(0xFFD0BCFF),
                                start = Offset(ratio * size.width, 0f),
                                end = Offset(ratio * size.width, size.height),
                                strokeWidth = 3.dp.toPx()
                            )
                        }
                    }

                    // TRACK 1: Video Track
                    TimelineTrackItem(
                        label = "🎬 Video",
                        color = Color(0xFF425661),
                        isSelected = selectedTrack == "video",
                        onClick = { viewModel.selectTrack("video") }
                    ) {
                        Text(
                            text = "Scene: ${currentProject?.selectedStockVideo?.uppercase()} [${trimEnd - trimStart}ms]",
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(start = 8.dp)
                        )
                    }

                    // TRACK 2: Audio Soundtrack track
                    TimelineTrackItem(
                        label = "🎵 Sound",
                        color = Color(0xFF3B5D4E),
                        isSelected = selectedTrack == "audio",
                        onClick = { viewModel.selectTrack("audio") }
                    ) {
                        Text(
                            text = "Track: ${currentProject?.audioTrackName ?: "None"} (${(currentProject?.volume?.times(100))?.toInt() ?: 100}%)",
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(start = 8.dp)
                        )
                    }

                    // TRACK 3: Text & Stickers overlays
                    TimelineTrackItem(
                        label = "🔤 Overlay",
                        color = Color(0xFF5D3E5D),
                        isSelected = selectedTrack == "text",
                        onClick = { viewModel.selectTrack("text") }
                    ) {
                        Text(
                            text = "Texts (${textOverlays.size}) • Stickers (${stickerOverlays.size})",
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(start = 8.dp)
                        )
                    }

                    // TRACK 4: Subtitles
                    TimelineTrackItem(
                        label = "💬 Captions",
                        color = Color(0xFF635639),
                        isSelected = selectedTrack == "subtitles",
                        onClick = { viewModel.selectTrack("subtitles") }
                    ) {
                        val subText = if (subtitleOverlays.isEmpty()) "Click AI Pro Tools to Auto-字幕" else "Auto Generated (${subtitleOverlays.size} captions)"
                        Text(
                            text = subText,
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(start = 8.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // 5. WORKSPACE TABS STRIP ROW
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF16151A).copy(alpha = 0.50f))
                    .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(12.dp)),
                horizontalArrangement = Arrangement.SpaceAround
            ) {
                TabButton(
                    active = activeTab == "trim",
                    icon = Icons.Outlined.ContentCut,
                    label = "Cut/Ratio",
                    onClick = { activeTab = "trim" }
                )
                TabButton(
                    active = activeTab == "filters",
                    icon = Icons.Outlined.Palette,
                    label = "AI Grade",
                    onClick = { activeTab = "filters" }
                )
                TabButton(
                    active = activeTab == "text",
                    icon = Icons.Outlined.TextFields,
                    label = "Text/Sticker",
                    onClick = { activeTab = "text" }
                )
                TabButton(
                    active = activeTab == "ai",
                    icon = Icons.Outlined.AutoAwesome,
                    label = "AI Tools",
                    onClick = { activeTab = "ai" }
                )
                TabButton(
                    active = activeTab == "projects",
                    icon = Icons.Outlined.FolderOpen,
                    label = "Drafts",
                    onClick = { activeTab = "projects" }
                )
                TabButton(
                    active = activeTab == "export",
                    icon = Icons.Outlined.IosShare,
                    label = "Export",
                    onClick = { activeTab = "export" }
                )
            }

            // 6. BOTTOM DOCK WORKING SHEET DETAIL
            Box(
                modifier = Modifier
                    .weight(0.9f)
                    .fillMaxWidth()
                    .padding(top = 8.dp)
                    .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
                    .background(Color(0xFF16151A).copy(alpha = 0.75f))
                    .border(
                        1.dp,
                        Color.White.copy(alpha = 0.08f),
                        RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)
                    )
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                AnimatedContent(
                    targetState = activeTab,
                    transitionSpec = {
                        fadeIn(animationSpec = twinSpring()) togetherWith fadeOut(animationSpec = twinSpring())
                    },
                    label = "TabContent"
                ) { targetTab ->
                    when (targetTab) {
                        "trim" -> {
                            currentProject?.let { proj ->
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text(
                                        text = "✂️ TRIM & ASPECT RATIO",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold
                                    )
                                    
                                    // Simulated trim slider
                                    Column {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text("Set Timeline Length Limit", color = Color.Gray, fontSize = 11.sp)
                                            Text("${trimEnd - trimStart}ms Trimmed", color = Color(0xFFD0BCFF), fontSize = 11.sp)
                                        }
                                        Spacer(modifier = Modifier.height(4.dp))
                                        
                                        // Quick set trim ranges buttons
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Button(
                                                onClick = { viewModel.updateTrim(0, 5000) },
                                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF262235), contentColor = Color.White),
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                shape = RoundedCornerShape(4.dp),
                                                modifier = Modifier.height(26.dp)
                                            ) {
                                                Text("5s Crop", fontSize = 10.sp)
                                            }
                                            Button(
                                                onClick = { viewModel.updateTrim(0, 10000) },
                                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF262235), contentColor = Color.White),
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                shape = RoundedCornerShape(4.dp),
                                                modifier = Modifier.height(26.dp)
                                            ) {
                                                Text("10s Crop", fontSize = 10.sp)
                                            }
                                            Button(
                                                onClick = { viewModel.updateTrim(0, 15000) },
                                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF262235), contentColor = Color.White),
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                shape = RoundedCornerShape(4.dp),
                                                modifier = Modifier.height(26.dp)
                                            ) {
                                                Text("Full 15s", fontSize = 10.sp)
                                            }
                                        }
                                    }

                                    Divider(color = Color.DarkGray, thickness = 0.5.dp)

                                    Column {
                                        Text("Select Export Aspect Presets", color = Color.Gray, fontSize = 11.sp)
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            RatioOptionItem(
                                                selected = proj.aspectRatio == "9:16",
                                                icon = Icons.Default.PhoneAndroid,
                                                label = "9:16 (Tik Tok / Shorts)",
                                                onClick = { viewModel.updateAspectRatio("9:16") }
                                            )
                                            RatioOptionItem(
                                                selected = proj.aspectRatio == "16:9",
                                                icon = Icons.Default.Tv,
                                                label = "16:9 (YouTube)",
                                                onClick = { viewModel.updateAspectRatio("16:9") }
                                            )
                                            RatioOptionItem(
                                                selected = proj.aspectRatio == "1:1",
                                                icon = Icons.Default.GridOn,
                                                label = "1:1 (Instagram)",
                                                onClick = { viewModel.updateAspectRatio("1:1") }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        "filters" -> {
                            var customMoodText by remember { mutableStateOf("") }
                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                item {
                                    Text(
                                        text = "🎨 PRELOAD FILTERS (OFFLINE CORE)",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.Gray
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        val filters = listOf(
                                            "none" to "Raw Original",
                                            "sepia" to "Sundance Sepia",
                                            "vintage" to "Retro 1982",
                                            "mono" to "Cinema Noir",
                                            "neon" to "Cyberpunk Violet",
                                            "glitch" to "VHS Analog"
                                        )
                                        items(filters) { (id, name) ->
                                            Box(
                                                modifier = Modifier
                                                    .width(110.dp)
                                                    .height(55.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(
                                                        if (currentProject?.filterType == id) Color(0xFFD0BCFF).copy(0.2f)
                                                        else Color(0xFF1E1C24)
                                                    )
                                                    .border(
                                                        1.dp,
                                                        if (currentProject?.filterType == id) Color(0xFFD0BCFF)
                                                        else Color.Transparent,
                                                        RoundedCornerShape(8.dp)
                                                    )
                                                    .clickable { viewModel.applyOfflineFilter(id) }
                                                    .padding(8.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = name,
                                                    color = Color.White,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    textAlign = TextAlign.Center
                                                )
                                            }
                                        }
                                    }
                                }

                                item {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Divider(color = Color.DarkGray, thickness = 0.5.dp)
                                    Spacer(modifier = Modifier.height(4.dp))

                                    Text(
                                        text = "✨ SMART AI COLOR GRADING (ONLINE)",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFD0BCFF)
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Describe your cinematic look. Gemini AI designs direct color filters dynamically!",
                                        fontSize = 11.sp,
                                        color = Color.LightGray
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        OutlinedTextField(
                                            value = customMoodText,
                                            onValueChange = { customMoodText = it },
                                            placeholder = { Text("e.g. cold nordic winter film, warm 70s morning vlogging vibe...", fontSize = 11.sp) },
                                            singleLine = true,
                                            colors = OutlinedTextFieldDefaults.colors(
                                                focusedBorderColor = Color(0xFFD0BCFF),
                                                unfocusedBorderColor = Color.DarkGray,
                                                focusedTextColor = Color.White,
                                                unfocusedTextColor = Color.LightGray
                                            ),
                                            textStyle = TextStyle(fontSize = 12.sp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(50.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Button(
                                            onClick = {
                                                if (customMoodText.isNotEmpty()) {
                                                    viewModel.runAICinematicColorGrading(customMoodText)
                                                } else {
                                                    Toast.makeText(context, "Please enter a mood description!", Toast.LENGTH_SHORT).show()
                                                }
                                            },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = Color(0xFFD0BCFF),
                                                contentColor = Color.Black
                                            ),
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier.height(50.dp),
                                            contentPadding = PaddingValues(horizontal = 12.dp)
                                        ) {
                                            Icon(Icons.Filled.AutoAwesome, contentDescription = "AI")
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Grade", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                    
                                    // Highlight custom values designed by AI
                                    if (currentProject?.filterType == "ai_custom") {
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(Color(0xFF00FFCC).copy(alpha = 0.05f), RoundedCornerShape(6.dp))
                                                .border(0.5.dp, Color(0xFF00FFCC).copy(alpha = 0.2f), RoundedCornerShape(6.dp))
                                                .padding(6.dp)
                                        ) {
                                            Text(
                                                text = "Current LUT designed by Gemini: ${colorGrading.description}\nParams -> R: ${colorGrading.redMultiplier} G: ${colorGrading.greenMultiplier} B: ${colorGrading.blueMultiplier} | Sat: ${colorGrading.saturation} Lnd: ${colorGrading.contrast}",
                                                color = Color(0xFF00FFCC),
                                                fontSize = 9.sp,
                                                fontFamily = FontFamily.Monospace
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        "text" -> {
                            var textValue by remember { mutableStateOf("") }
                            var labelColorHex by remember { mutableStateOf("#FFFFFF") }
                            var fontSizeVal by remember { mutableStateOf(24f) }

                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                item {
                                    Text(
                                        text = "🔤 TYPE & ADD OVERLAYS",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        OutlinedTextField(
                                            value = textValue,
                                            onValueChange = { textValue = it },
                                            placeholder = { Text("Write something here (e.g. My Trip ✨)", fontSize = 11.sp) },
                                            colors = OutlinedTextFieldDefaults.colors(
                                                focusedBorderColor = Color(0xFFD0BCFF),
                                                unfocusedBorderColor = Color.DarkGray,
                                                focusedTextColor = Color.White,
                                                unfocusedTextColor = Color.LightGray
                                            ),
                                            textStyle = TextStyle(fontSize = 12.sp),
                                            singleLine = true,
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(50.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Button(
                                            onClick = {
                                                if (textValue.isNotBlank()) {
                                                    viewModel.addTextOverlay(
                                                        text = textValue,
                                                        colorHex = labelColorHex,
                                                        fontSize = fontSizeVal.toInt()
                                                    )
                                                    textValue = ""
                                                } else {
                                                    Toast.makeText(context, "Type text first!", Toast.LENGTH_SHORT).show()
                                                }
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD0BCFF), contentColor = Color.Black),
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier.height(50.dp)
                                        ) {
                                            Text("Add Text", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }

                                item {
                                    // Palette grid
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Color:", color = Color.Gray, fontSize = 10.sp)
                                        val palette = listOf("#FFFFFF", "#FFFF00", "#00FFFF", "#FF007F", "#00FF00", "#FF5722")
                                        palette.forEach { col ->
                                            Box(
                                                modifier = Modifier
                                                    .size(22.dp)
                                                    .background(Color(android.graphics.Color.parseColor(col)), CircleShape)
                                                    .border(
                                                        2.dp,
                                                        if (labelColorHex == col) Color.White else Color.Transparent,
                                                        CircleShape
                                                    )
                                                    .clickable { labelColorHex = col }
                                            )
                                        }
                                        Spacer(modifier = Modifier.weight(1f))
                                        Text("Size: ${fontSizeVal.toInt()}sp", color = Color.Gray, fontSize = 10.sp)
                                        Slider(
                                            value = fontSizeVal,
                                            onValueChange = { fontSizeVal = it },
                                            valueRange = 14f..48f,
                                            modifier = Modifier.width(90.dp)
                                        )
                                    }
                                }

                                item {
                                    Divider(color = Color.DarkGray, thickness = 0.5.dp)
                                    Text(
                                        text = "⭐ QUICK STICKERS DOCK",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    LazyRow(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        val emojis = listOf("🔥", "😂", "💖", "⚡", "🎥", "🍿", "🎉", "🎵", "🏆", "🌟", "😱")
                                        items(emojis) { emot ->
                                            IconButton(
                                                onClick = {
                                                    viewModel.addStickerOverlay(emot)
                                                },
                                                modifier = Modifier
                                                    .size(40.dp)
                                                    .background(Color(0xFF1E1C24), CircleShape)
                                            ) {
                                                Text(emot, fontSize = 18.sp)
                                            }
                                        }
                                    }
                                }

                                if (textOverlays.isNotEmpty() || stickerOverlays.isNotEmpty()) {
                                    item {
                                        Divider(color = Color.DarkGray, thickness = 0.5.dp)
                                        Text(
                                            text = "Manage Active Canvas Layers (Drag overlay items on Canvas to move)",
                                            fontSize = 10.sp,
                                            color = Color.Gray
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                    }

                                    items(textOverlays) { tItem ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(Color(0xFF1E1C24), RoundedCornerShape(6.dp))
                                                .padding(horizontal = 8.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(10.dp)
                                                        .background(Color(android.graphics.Color.parseColor(tItem.colorHex)), CircleShape)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(tItem.text, color = Color.White, fontSize = 11.sp, maxLines = 1)
                                            }
                                            IconButton(
                                                onClick = { viewModel.removeTextOverlay(tItem.id) },
                                                modifier = Modifier.size(24.dp)
                                            ) {
                                                Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color.Red, modifier = Modifier.size(14.dp))
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(4.dp))
                                    }

                                    items(stickerOverlays) { sItem ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(Color(0xFF1E1C24), RoundedCornerShape(6.dp))
                                                .padding(horizontal = 8.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text(sItem.stickerType, fontSize = 14.sp)
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Sticker Overlay (Scale x${sItem.scale})", color = Color.White, fontSize = 11.sp)
                                            }
                                            IconButton(
                                                onClick = { viewModel.removeStickerOverlay(sItem.id) },
                                                modifier = Modifier.size(24.dp)
                                            ) {
                                                Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color.Red, modifier = Modifier.size(14.dp))
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(4.dp))
                                    }
                                }
                            }
                        }

                        "ai" -> {
                            var aiVoicePrompt by remember { mutableStateOf("") }
                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                item {
                                    Text(
                                        text = "✨ ONLINE GEMINI API SMART TOOLS",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFD0BCFF)
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "Generate professional elements instantly from AI inference.",
                                        fontSize = 11.sp,
                                        color = Color.LightGray
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                }

                                item {
                                    Text(
                                        text = "1. AI Auto Subtitles Generator",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        OutlinedTextField(
                                            value = aiVoicePrompt,
                                            onValueChange = { aiVoicePrompt = it },
                                            placeholder = { Text("What is happening/spoken in video? (e.g. traveling in Japan)", fontSize = 11.sp) },
                                            colors = OutlinedTextFieldDefaults.colors(
                                                focusedBorderColor = Color(0xFFD0BCFF),
                                                unfocusedBorderColor = Color.DarkGray,
                                                focusedTextColor = Color.White,
                                                unfocusedTextColor = Color.LightGray
                                            ),
                                            textStyle = TextStyle(fontSize = 12.sp),
                                            singleLine = true,
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(50.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Button(
                                            onClick = {
                                                val desc = if (aiVoicePrompt.isNotBlank()) aiVoicePrompt else (currentProject?.title ?: "vlogging exploration clip")
                                                viewModel.runAIAutoSubtitles(desc)
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD0BCFF), contentColor = Color.Black),
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier.height(50.dp)
                                        ) {
                                            Text("Sub-Gen", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }

                                item {
                                    Divider(color = Color.DarkGray, thickness = 0.5.dp)
                                    Text(
                                        text = "2. AI Background Removal & Replacement",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Simulates subject extraction. Select a futuristic backdrop replacement track below:",
                                        fontSize = 10.sp,
                                        color = Color.LightGray
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        BgTemplateItem(
                                            selected = currentProject?.bgRemoved == true && currentProject?.bgTemplateName == "cyberpunk_neon",
                                            name = "Cyber Grid Glow",
                                            onClick = { viewModel.applyAIBackgroundRemoval("cyberpunk_neon") }
                                        )
                                        BgTemplateItem(
                                            selected = currentProject?.bgRemoved == true && currentProject?.bgTemplateName == "matrix_rain",
                                            name = "Matrix Code",
                                            onClick = { viewModel.applyAIBackgroundRemoval("matrix_rain") }
                                        )
                                        BgTemplateItem(
                                            selected = currentProject?.bgRemoved == true && currentProject?.bgTemplateName == "space_stars",
                                            name = "Galactic Dust",
                                            onClick = { viewModel.applyAIBackgroundRemoval("space_stars") }
                                        )
                                        BgTemplateItem(
                                            selected = currentProject?.bgRemoved == false,
                                            name = "original Off",
                                            onClick = { viewModel.applyAIBackgroundRemoval("none") }
                                        )
                                    }
                                }
                            }
                        }

                        "projects" -> {
                            var newProjectTitle by remember { mutableStateOf("") }
                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                item {
                                    Text(
                                        text = "📁 PROJECT MANAGER (Room SQL Drafts)",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        OutlinedTextField(
                                            value = newProjectTitle,
                                            onValueChange = { newProjectTitle = it },
                                            placeholder = { Text("Title of new vlog draft", fontSize = 11.sp) },
                                            colors = OutlinedTextFieldDefaults.colors(
                                                focusedBorderColor = Color(0xFFD0BCFF),
                                                unfocusedBorderColor = Color.DarkGray,
                                                focusedTextColor = Color.White,
                                                unfocusedTextColor = Color.LightGray
                                            ),
                                            textStyle = TextStyle(fontSize = 12.sp),
                                            singleLine = true,
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(50.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Button(
                                            onClick = {
                                                if (newProjectTitle.isNotBlank()) {
                                                    viewModel.createNewProject(newProjectTitle)
                                                    newProjectTitle = ""
                                                    activeTab = "trim"
                                                } else {
                                                    Toast.makeText(context, "Please write a title!", Toast.LENGTH_SHORT).show()
                                                }
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD0BCFF), contentColor = Color.Black),
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier.height(50.dp)
                                        ) {
                                            Text("Create", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }

                                items(projectsList) { proj ->
                                    val isCurrent = proj.id == currentProject?.id
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (isCurrent) Color(0xFF262235) else Color(0xFF1E1C24))
                                            .border(
                                                1.dp,
                                                if (isCurrent) Color(0xFFD0BCFF) else Color.Transparent,
                                                RoundedCornerShape(8.dp)
                                            )
                                            .clickable { viewModel.loadProject(proj) }
                                            .padding(10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = proj.title,
                                                color = Color.White,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "Ratio: ${proj.aspectRatio} • Track Asset: ${proj.selectedStockVideo.uppercase()} • Filters: ${proj.filterType.uppercase()}",
                                                color = Color.Gray,
                                                fontSize = 9.sp
                                            )
                                        }
                                        
                                        // Delete draft icon
                                        if (projectsList.size > 1) {
                                            IconButton(
                                                onClick = { viewModel.deleteProject(proj) },
                                                modifier = Modifier.size(24.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Delete,
                                                    contentDescription = "Delete Draft",
                                                    tint = Color.Red.copy(alpha = 0.7f),
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        "export" -> {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                Text(
                                    text = "📤 EXPORT CINEMATIC VIDEO (SOCIAL SIZES)",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                Text(
                                    text = "Perfect formatting for TikTok, Reels, YouTube, and and of your personal platforms. Compressed with zero quality loss instantly on-device.",
                                    fontSize = 10.sp,
                                    color = Color.LightGray
                                )

                                Button(
                                    onClick = { viewModel.runExportSimulation() },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFF00FFCC),
                                        contentColor = Color.Black
                                    ),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("submit_export_button")
                                ) {
                                    Icon(Icons.Filled.Movie, contentDescription = "Export")
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Compile & Export Master Movie Pro 📽️", fontWeight = FontWeight.Bold)
                                }

                                exportResult?.let { resText ->
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(Color(0xFF0F0E13), RoundedCornerShape(8.dp))
                                            .border(1.dp, Color(0xFF00FFCC).copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                                            .padding(12.dp)
                                    ) {
                                        Text(
                                            text = resText,
                                            color = Color.White,
                                            fontSize = 11.sp,
                                            fontFamily = FontFamily.SansSerif,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Live Simulation Canvas
 * Draws Outrun Cyberpunk Retro Sun grids, Neo-Tokyo Glitch Billboards, or Morning Forest rays using absolute high performance vector brushes.
 */
@Composable
fun LiveVideoSimCanvas(
    sceneName: String,
    frameIndex: Int,
    grading: ColorGradingConfig,
    bgTemplate: String,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // 1. Draw Simulated Background
        if (bgTemplate != "none") {
            drawAIBackgroundSimulation(bgTemplate, frameIndex, w, h)
        } else {
            // Standard original scene background
            when (sceneName) {
                "synthwave" -> {
                    // Sky gradient
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(Color(0xFF0A0017), Color(0xFF1F0038), Color(0xFF3B0061))
                        ),
                        size = size
                    )
                }
                "cyberpunk" -> {
                    // Neon city dark horizon
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(Color(0xFF02010A), Color(0xFF0E0B1A), Color(0xFF1E172E))
                        ),
                        size = size
                    )
                }
                else -> { // "nature"
                    // Forest sunrise radial glow
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(Color(0xFF80D0C7), Color(0xFF0093E9))
                        ),
                        size = size
                    )
                }
            }
        }

        // 2. Render Main Scene graphics
        when (sceneName) {
            "synthwave" -> {
                // Outrun Glowing Sunset Disc
                val sunRadius = w * 0.22f
                val sunCenterY = h * 0.45f
                drawCircle(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0xFFFFB300), Color(0xFFFF007F))
                    ),
                    radius = sunRadius,
                    center = Offset(w * 0.5f, sunCenterY)
                )

                // Split sun slits relative to frame count
                for (i in 0..7) {
                    val sliceY = sunCenterY - sunRadius + (i * (sunRadius * 2) / 8f) + (frameIndex % 10)
                    if (sliceY > sunCenterY - sunRadius && sliceY < sunCenterY + sunRadius) {
                        val thickness = (i * 1.5f + 1f).dp.toPx()
                        drawLine(
                            color = Color(0xFF0A0017),
                            start = Offset(w * 0.1f, sliceY),
                            end = Offset(w * 0.9f, sliceY),
                            strokeWidth = thickness
                        )
                    }
                }

                // Grid ground perspective
                val horizonY = h * 0.6f
                drawLine(
                    color = Color(0xFF00FFFF),
                    start = Offset(0f, horizonY),
                    end = Offset(w, horizonY),
                    strokeWidth = 2.dp.toPx()
                )

                // Vertical perspective line rays
                val gridLines = 12
                val spacing = w / gridLines
                val animationShift = (frameIndex % 20).toFloat() / 20f

                for (i in 0..gridLines) {
                    val startX = i * spacing
                    // Map perspectives lines outward
                    val endX = w * 0.5f + (i - gridLines/2f) * spacing * 3.5f
                    drawLine(
                        color = Color(0xFF00FFCC).copy(alpha = 0.5f),
                        start = Offset(startX, horizonY),
                        end = Offset(endX, h),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                // Horizontal flowing lines
                val numHorizontal = 5
                for (i in 0..numHorizontal) {
                    val progress = (i + animationShift) / numHorizontal
                    // Exponential spacing for deep 3D perspective
                    val lineY = horizonY + (progress * progress) * (h - horizonY)
                    drawLine(
                        color = Color(0xFF00FFCC).copy(alpha = 0.61f - (progress * 0.3f)),
                        start = Offset(0f, lineY),
                        end = Offset(w, lineY),
                        strokeWidth = (1f + progress * 2.5f).dp.toPx()
                    )
                }
            }

            "cyberpunk" -> {
                // Neon skyline shapes
                val skylineColors = listOf(Color(0xFF3D144C), Color(0xFFF12711), Color(0xFFF5AF19), Color(0xFF1E3C72))
                
                // Draw skyscrapers blocks outline list
                val buildings = listOf(
                    Triple(0.05f, 0.45f, 0.3f),
                    Triple(0.2f, 0.55f, 0.25f),
                    Triple(0.42f, 0.35f, 0.2f),
                    Triple(0.58f, 0.4f, 0.28f),
                    Triple(0.75f, 0.3f, 0.22f)
                )
                
                buildings.forEachIndexed { idx, (bx, bh, bw) ->
                    val x = bx * w
                    val height = bh * h
                    val width = bw * w
                    val ground = h * 0.85f
                    
                    // Shadow silhouette
                    drawRect(
                        color = Color(0xFF0C091A),
                        topLeft = Offset(x, ground - height),
                        size = Size(width, height)
                    )

                    // Glowing neon edge tracers representing active overlays
                    val glowColor = skylineColors[idx % skylineColors.size].copy(alpha = 0.6f + 0.3f * sin(frameIndex.toFloat() * 0.3f))
                    drawRect(
                        color = glowColor,
                        style = Stroke(width = 1.5.dp.toPx()),
                        topLeft = Offset(x, ground - height),
                        size = Size(width, height)
                    )

                    // Window dot grids
                    val rows = 8
                    val cols = 4
                    for (r in 0 until rows) {
                        for (c in 0 until cols) {
                            if ((r + c + frameIndex/4) % 3 != 0) {
                                drawCircle(
                                    color = Color(0xFFFFFFB3).copy(alpha = 0.7f),
                                    radius = 1.5.dp.toPx(),
                                    center = Offset(x + (c + 1) * (width/(cols+1)), ground - height + (r + 1) * (height/(rows+1)))
                                )
                            }
                        }
                    }
                }

                // Glitch neon laser particle lines
                val pulseX = (frameIndex * 15) % w.toInt()
                drawLine(
                    color = Color(0xFFFF007F).copy(alpha = 0.82f),
                    start = Offset(pulseX.toFloat(), 0f),
                    end = Offset(pulseX.toFloat() - w*0.1f, h),
                    strokeWidth = 2.dp.toPx()
                )
            }

            else -> { // "nature"
                // Morning sunlight volumetric shafts
                val glowAlpha = (0.5f + 0.25f * sin((frameIndex * 0.05).toFloat())).absoluteValue
                
                // Forest ground hills
                drawCircle(
                    color = Color(0xFF165B33),
                    radius = w * 0.8f,
                    center = Offset(w * 0.1f, h * 1.5f)
                )
                drawCircle(
                    color = Color(0xFF278C4E),
                    radius = w * 0.6f,
                    center = Offset(w * 0.8f, h * 1.4f)
                )

                // Sun rays
                val rayCount = 4
                for (r in 0 until rayCount) {
                    val angleOffset = r * 45f + (frameIndex * 0.3f) % 15f
                    drawLine(
                        brush = Brush.linearGradient(
                            colors = listOf(Color(0xFFFFFADD).copy(alpha = (0.35f * glowAlpha).toFloat()), Color.Transparent),
                            start = Offset(0f, 0f),
                            end = Offset(w * 0.7f, h * 0.8f)
                        ),
                        start = Offset(0f, 0f),
                        end = Offset(w * 0.9f * (r + 1)/rayCount, h * 0.9f),
                        strokeWidth = (24 + r * 12).dp.toPx()
                    )
                }

                // Rising air sparkles
                for (i in 0..10) {
                    val sY = (h - (i * 45 + frameIndex * 2) % h)
                    val sX = (w * 0.1f + (i * 77) % (w * 0.8f))
                    drawCircle(
                        color = Color.White.copy(alpha = 0.4f),
                        radius = 2.dp.toPx(),
                        center = Offset(sX.toFloat(), sY.toFloat())
                    )
                }
            }
        }

        // 3. Draw subject core foreground simulation (if background is AI keyed)
        if (bgTemplate != "none") {
            // Draws an advanced vector humanoid overlay representing the key masked subject!
            val fillGrad = Brush.verticalGradient(
                colors = listOf(Color(0xFFE2E2FF).copy(0.9f), Color(0xFF9070FF).copy(0.85f))
            )
            // Head
            drawCircle(brush = fillGrad, radius = h*0.12f, center = Offset(w*0.5f, h*0.42f))
            // Body torso
            drawRect(
                brush = fillGrad,
                topLeft = Offset(w*0.36f, h*0.58f),
                size = Size(w*0.28f, h*0.45f)
            )
            // Cyber glow mask outline
            drawCircle(
                color = Color(0xFF00FFCC),
                radius = h*0.12f,
                style = Stroke(width = 1.dp.toPx()),
                center = Offset(w*0.5f, h*0.42f)
            )
            val path = Path().apply {
                moveTo(w*0.36f, h)
                lineTo(w*0.36f, h*0.58f)
                lineTo(w*0.64f, h*0.58f)
                lineTo(w*0.64f, h)
            }
            drawPath(path, Color(0xFF00FFCC), style = Stroke(width = 1.dp.toPx()))
        }

        // 4. APPLY CINEMATIC LUT DYNAMIC COLOR GRADIENT (RGB SCALE, BRIGHTNESS, SATURATION AND VIGNETTE OVERLAY)
        applyCinematicLUTGrading(grading, w, h)
    }
}

/**
 * Draws custom digital grid replacement for simulated AI Background isolation
 */
fun DrawScope.drawAIBackgroundSimulation(templateName: String, frameIndex: Int, w: Float, h: Float) {
    when (templateName) {
        "cyberpunk_neon" -> {
            drawRect(color = Color(0xFF070014), size = size)
            // Neon vertical grid bars
            val step = w / 16f
            val anim = (frameIndex * 2) % step
            for (i in 0..16) {
                drawLine(
                    color = Color(0xFFFF007F).copy(alpha = 0.25f),
                    start = Offset(i * step + anim, 0f),
                    end = Offset(i * step + anim, h),
                    strokeWidth = 1.dp.toPx()
                )
            }
        }
        "matrix_rain" -> {
            drawRect(color = Color(0xFF000802), size = size)
            // Draw floating rain drops
            for (i in 0..15) {
                val dx = (i * w/15)
                val dy = ((i * 40 + frameIndex * 8) % h)
                drawRect(
                    color = Color(0xFF00FF55).copy(alpha = 0.4f),
                    topLeft = Offset(dx, dy),
                    size = Size(2.dp.toPx(), 20.dp.toPx())
                )
            }
        }
        else -> { // "space_stars"
            drawRect(color = Color(0xFF000211), size = size)
            // Star fields
            for (i in 0..30) {
                val sx = (i * 91) % w
                val sy = (i * 73) % h
                val sAlpha = (0.2f + 0.8f * sin((frameIndex * 0.1f + i).toDouble())).absoluteValue.toFloat()
                drawCircle(
                    color = Color.White.copy(alpha = sAlpha),
                    radius = 1.dp.toPx(),
                    center = Offset(sx, sy)
                )
            }
        }
    }
}

/**
 * Procedural implementation of RGB custom multi-layer shaders using direct Canvas blend overlays
 */
fun DrawScope.applyCinematicLUTGrading(grading: ColorGradingConfig, w: Float, h: Float) {
    // 1. Brightness / Contrast overlays
    if (grading.brightness != 0f) {
        val bCol = if (grading.brightness > 0) Color.White else Color.Black
        val bAlpha = grading.brightness.absoluteValue.coerceIn(0f, 0.4f)
        drawRect(color = bCol.copy(alpha = bAlpha), size = size)
    }

    // 2. RGB tint adjustment emulation
    // Warm elements -> red multiplier > 1, blue multiplier < 1
    // Cool elements -> blue multiplier > 1, red multiplier < 1
    val rDev = grading.redMultiplier - 1.0f
    val gDev = grading.greenMultiplier - 1.0f
    val bDev = grading.blueMultiplier - 1.0f

    if (rDev > 0.05f) {
        drawRect(color = Color.Red.copy(alpha = (rDev * 0.08f).coerceIn(0f, 0.15f)), size = size)
    } else if (rDev < -0.05f) {
        drawRect(color = Color.Cyan.copy(alpha = (rDev.absoluteValue * 0.08f).coerceIn(0f, 0.15f)), size = size)
    }

    if (bDev > 0.05f) {
        drawRect(color = Color.Blue.copy(alpha = (bDev * 0.08f).coerceIn(0f, 0.15f)), size = size)
    } else if (bDev < -0.05f) {
        drawRect(color = Color.Yellow.copy(alpha = (bDev.absoluteValue * 0.08f).coerceIn(0f, 0.15f)), size = size)
    }

    if (gDev > 0.05f) {
        drawRect(color = Color.Green.copy(alpha = (gDev * 0.06f).coerceIn(0f, 0.10f)), size = size)
    }

    // 3. Vignette radial dark borders
    if (grading.vignetteIntensity > 0.05f) {
        val vigRad = size.minDimension * 0.72f
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(Color.Transparent, Color.Black.copy(alpha = (grading.vignetteIntensity * 0.82f).coerceIn(0f, 0.95f))),
                center = Offset(w * 0.5f, h * 0.5f),
                radius = vigRad
            ),
            size = size
        )
    }
}

@Composable
fun TabButton(
    active: Boolean,
    icon: Any, // ImageVector
    label: String,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(55.dp)
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = icon as androidx.compose.ui.graphics.vector.ImageVector,
            contentDescription = label,
            tint = if (active) Color(0xFFD0BCFF) else Color.Gray,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            color = if (active) Color(0xFFD0BCFF) else Color.Gray,
            fontSize = 9.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun TimelineTrackItem(
    label: String,
    color: Color,
    isSelected: Boolean,
    onClick: () -> Unit,
    content: @Composable RowScope.() -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(30.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(if (isSelected) color.copy(alpha = 0.35f) else Color.White.copy(alpha = 0.04f))
            .border(
                1.dp,
                if (isSelected) color else Color.White.copy(alpha = 0.06f),
                RoundedCornerShape(6.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Label header badge
        Box(
            modifier = Modifier
                .width(56.dp)
                .background(color, RoundedCornerShape(4.dp))
                .padding(vertical = 2.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                color = Color.White,
                fontSize = 8.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(modifier = Modifier.width(6.dp))
        
        // Dynamic nested content track indicators
        content()
    }
}

@Composable
fun RatioOptionItem(
    selected: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(100.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) Color(0xFFD0BCFF).copy(0.25f) else Color.White.copy(alpha = 0.04f))
            .border(
                1.dp,
                if (selected) Color(0xFFD0BCFF) else Color.White.copy(alpha = 0.08f),
                RoundedCornerShape(8.dp)
            )
            .clickable(onClick = onClick)
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, contentDescription = label, tint = if (selected) Color(0xFFD0BCFF) else Color.Gray, modifier = Modifier.size(24.dp))
        Spacer(modifier = Modifier.height(4.dp))
        Text(label, color = Color.White, fontSize = 9.sp, textAlign = TextAlign.Center, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
fun BgTemplateItem(
    selected: Boolean,
    name: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .width(78.dp)
            .height(48.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(if (selected) Color(0xFFD0BCFF).copy(0.28f) else Color.White.copy(alpha = 0.04f))
            .border(1.dp, if (selected) Color(0xFFD0BCFF) else Color.White.copy(alpha = 0.08f), RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(name, color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
    }
}

fun twinSpring(): FiniteAnimationSpec<Float> {
    return spring(
        dampingRatio = Spring.DampingRatioLowBouncy,
        stiffness = Spring.StiffnessMedium
    )
}
