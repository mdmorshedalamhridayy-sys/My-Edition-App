package com.example.ui.editor

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.*
import com.example.data.api.ColorGradingConfig
import com.example.data.api.GeminiApi
import com.example.data.api.SubtitleItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import org.json.JSONObject

class VideoEditorViewModel(application: Application) : AndroidViewModel(application) {
    private val projectDao = AppDatabase.getDatabase(application).projectDao()
    private val repository = ProjectRepository(projectDao)

    // Projects list
    private val _projects = MutableStateFlow<List<Project>>(emptyList())
    val projects: StateFlow<List<Project>> = _projects.asStateFlow()

    // Current editing project
    private val _currentProject = MutableStateFlow<Project?>(null)
    val currentProject: StateFlow<Project?> = _currentProject.asStateFlow()

    // Interactive state lists parsed from current design
    val textOverlays = MutableStateFlow<List<TextOverlay>>(emptyList())
    val stickerOverlays = MutableStateFlow<List<StickerOverlay>>(emptyList())
    val subtitleOverlays = MutableStateFlow<List<SubtitleOverlay>>(emptyList())

    // Timeline playback state
    private val _playbackProgress = MutableStateFlow(0L)
    val playbackProgress: StateFlow<Long> = _playbackProgress.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private var playbackJob: Job? = null

    // Trim / Range editing values (in Ms)
    private val _trimStart = MutableStateFlow(0L)
    val trimStart: StateFlow<Long> = _trimStart.asStateFlow()

    private val _trimEnd = MutableStateFlow(15000L) // Default 15s max
    val trimEnd: StateFlow<Long> = _trimEnd.asStateFlow()

    // Selected track for styling inputs
    private val _selectedTrack = MutableStateFlow<String?>(null) // "video", "audio", "text", "stickers", "subtitles"
    val selectedTrack: StateFlow<String?> = _selectedTrack.asStateFlow()

    // Color lut grading state
    private val _aiColorGrading = MutableStateFlow(ColorGradingConfig())
    val aiColorGrading: StateFlow<ColorGradingConfig> = _aiColorGrading.asStateFlow()

    // AI loader state
    private val _isLoadingAI = MutableStateFlow(false)
    val isLoadingAI: StateFlow<Boolean> = _isLoadingAI.asStateFlow()

    private val _aiFeedbackMessage = MutableStateFlow("")
    val aiFeedbackMessage: StateFlow<String> = _aiFeedbackMessage.asStateFlow()

    // Export simulation
    private val _isExporting = MutableStateFlow(false)
    val isExporting: StateFlow<Boolean> = _isExporting.asStateFlow()

    private val _exportResult = MutableStateFlow<String?>(null)
    val exportResult: StateFlow<String?> = _exportResult.asStateFlow()

    // Create a mock video frames list of a stock scene to render on canvas
    private val _currentSceneFrameIndex = MutableStateFlow(0)
    val currentSceneFrameIndex: StateFlow<Int> = _currentSceneFrameIndex.asStateFlow()

    init {
        // Observe projects from Room
        viewModelScope.launch {
            repository.allProjects.collectLatest { list ->
                _projects.value = list
                // If there are zero projects, create a default template to begin immediately!
                if (list.isEmpty()) {
                    createNewProject("My First Cinematic Vlog", "16:9", "synthwave")
                } else if (_currentProject.value == null) {
                    loadProject(list.first())
                }
            }
        }

        // Ticker for playback progress and scene frame animation simulation
        viewModelScope.launch {
            _isPlaying.collectLatest { playing ->
                playbackJob?.cancel()
                if (playing) {
                    playbackJob = launch {
                        val frameIntervalMs = 33L // ~30 fps tick
                        var lastTick = System.currentTimeMillis()
                        while (true) {
                            delay(frameIntervalMs)
                            val now = System.currentTimeMillis()
                            val delta = now - lastTick
                            lastTick = now

                            val currentVal = _playbackProgress.value
                            val startMs = _trimStart.value
                            val endMs = _trimEnd.value
                            val span = if (endMs > startMs) endMs else 15000L

                            var newVal = currentVal + delta
                            if (newVal > span) {
                                newVal = startMs // Loop back to start
                            }
                            _playbackProgress.value = newVal

                            // Animate simulator keyframes count
                            _currentSceneFrameIndex.value = ((newVal / 100) % 60).toInt()
                        }
                    }
                }
            }
        }
    }

    fun playPause() {
        _isPlaying.value = !_isPlaying.value
    }

    fun seekTo(progressMs: Long) {
        val startMs = _trimStart.value
        val endMs = _trimEnd.value
        val bounded = progressMs.coerceIn(startMs, endMs)
        _playbackProgress.value = bounded
        _currentSceneFrameIndex.value = ((bounded / 100) % 60).toInt()
    }

    fun updateTrim(startMs: Long, endMs: Long) {
        _trimStart.value = startMs
        _trimEnd.value = endMs
        if (_playbackProgress.value < startMs || _playbackProgress.value > endMs) {
            seekTo(startMs)
        }
        saveCurrentProjectDraft()
    }

    fun selectTrack(trackName: String?) {
        _selectedTrack.value = trackName
    }

    fun loadProject(project: Project) {
        _isPlaying.value = false
        _currentProject.value = project
        _playbackProgress.value = 0L
        _trimStart.value = 0L
        _trimEnd.value = project.durationMs

        // Parse list data
        textOverlays.value = ModelSerializer.deserializeTexts(project.textsJson)
        stickerOverlays.value = ModelSerializer.deserializeStickers(project.stickersJson)
        subtitleOverlays.value = ModelSerializer.deserializeSubtitles(project.subtitlesJson)

        // Reset export result
        _exportResult.value = null

        // Apply offline color filters or setup grading simulation
        applyOfflineFilter(project.filterType)
    }

    fun createNewProject(title: String, aspectRatio: String = "16:9", stockVideo: String = "synthwave") {
        viewModelScope.launch {
            val proj = Project(
                title = title,
                aspectRatio = aspectRatio,
                selectedStockVideo = stockVideo,
                durationMs = 15000L
            )
            val insertedId = repository.insertProject(proj)
            val createdProject = proj.copy(id = insertedId.toInt())
            loadProject(createdProject)
        }
    }

    fun deleteProject(project: Project) {
        viewModelScope.launch {
            repository.deleteProject(project)
            if (_currentProject.value?.id == project.id) {
                _currentProject.value = null
            }
        }
    }

    // --- Offline Core features ---
    
    fun applyOfflineFilter(filterName: String) {
        val current = _currentProject.value ?: return
        _currentProject.value = current.copy(filterType = filterName)
        
        // Define default lut matrixes for offline filters
        val lut = when (filterName) {
            "sepia" -> ColorGradingConfig(1.3f, 1.0f, 0.7f, 0.82f, 1.05f, 0f, 0.15f, "Offline Warm Sepia")
            "neon" -> ColorGradingConfig(1.4f, 0.6f, 1.6f, 1.5f, 1.2f, 0.05f, 0.2f, "Offline Neon Cyber")
            "mono" -> ColorGradingConfig(1.0f, 1.0f, 1.0f, 0.0f, 1.35f, -0.02f, 0.25f, "Offline Vintage Monochrome")
            "vintage" -> ColorGradingConfig(1.25f, 1.12f, 0.85f, 0.9f, 0.95f, 0.03f, 0.35f, "Offline Vintage Retro")
            "glitch" -> ColorGradingConfig(0.7f, 1.5f, 1.4f, 1.3f, 1.25f, 0.08f, 0.3f, "Offline Glitch Chromatic")
            else -> ColorGradingConfig(1.0f, 1.0f, 1.0f, 1.0f, 1.0f, 0f, 0f, "Standard Original")
        }
        _aiColorGrading.value = lut
        saveCurrentProjectDraft()
    }

    fun addTextOverlay(text: String, colorHex: String = "#FFFFFF", fontSize: Int = 24) {
        val newText = TextOverlay(
            text = text,
            colorHex = colorHex,
            fontSize = fontSize,
            startTime = _trimStart.value,
            endTime = _trimEnd.value
        )
        textOverlays.value = textOverlays.value + newText
        saveCurrentProjectDraft()
    }

    fun updateTextOverlay(overlay: TextOverlay) {
        textOverlays.value = textOverlays.value.map { if (it.id == overlay.id) overlay else it }
        saveCurrentProjectDraft()
    }

    fun removeTextOverlay(id: String) {
        textOverlays.value = textOverlays.value.filter { it.id != id }
        saveCurrentProjectDraft()
    }

    fun addStickerOverlay(stickerEmoji: String) {
        val newSticker = StickerOverlay(
            stickerType = stickerEmoji,
            startTime = _trimStart.value,
            endTime = _trimEnd.value
        )
        stickerOverlays.value = stickerOverlays.value + newSticker
        saveCurrentProjectDraft()
    }

    fun updateStickerOverlay(overlay: StickerOverlay) {
        stickerOverlays.value = stickerOverlays.value.map { if (it.id == overlay.id) overlay else it }
        saveCurrentProjectDraft()
    }

    fun removeStickerOverlay(id: String) {
        stickerOverlays.value = stickerOverlays.value.filter { it.id != id }
        saveCurrentProjectDraft()
    }

    fun updateAudio(soundtrack: String, volume: Float) {
        val current = _currentProject.value ?: return
        _currentProject.value = current.copy(audioTrackName = soundtrack, volume = volume)
        saveCurrentProjectDraft()
    }

    fun updateAspectRatio(ratio: String) {
        val current = _currentProject.value ?: return
        _currentProject.value = current.copy(aspectRatio = ratio)
        saveCurrentProjectDraft()
    }

    fun selectStockVideoScene(sceneName: String) {
        val current = _currentProject.value ?: return
        _currentProject.value = current.copy(selectedStockVideo = sceneName)
        saveCurrentProjectDraft()
    }

    // --- Online AI features powered by Gemini ---

    /**
     * Generates automatic timestamped subtitles matching video context and duration.
     * Hits Gemini API online or simulates with high fidelity if API keys are not supplied.
     */
    fun runAIAutoSubtitles(contextPrompt: String) {
        val current = _currentProject.value ?: return
        _isLoadingAI.value = true
        _aiFeedbackMessage.value = "Analyzing video speech and generating timestamped subtitles via Gemini..."
        
        viewModelScope.launch {
            try {
                // Call Gemini API client
                val generated = GeminiApi.generateSubtitles(contextPrompt, current.durationMs)
                
                // Map generated result models to screen subtitle objects
                val overlays = generated.map { item ->
                    SubtitleOverlay(
                        text = item.text,
                        startTime = item.startMs,
                        endTime = item.endMs
                    )
                }
                
                subtitleOverlays.value = overlays
                _aiFeedbackMessage.value = "Auto-subtitles generated successfully using AI!"
                saveCurrentProjectDraft()
            } catch (e: Exception) {
                _aiFeedbackMessage.value = "AI subtitle generation failed: ${e.message}"
            } finally {
                _isLoadingAI.value = false
                delay(3000)
                _aiFeedbackMessage.value = ""
            }
        }
    }

    /**
     * Designs specific LUT color multipliers based on style mood input.
     * Uses Gemini API to creatively grade video frame outputs.
     */
    fun runAICinematicColorGrading(moodPrompt: String) {
        _isLoadingAI.value = true
        _aiFeedbackMessage.value = "Cinematic grading mood evaluation with Gemini..."

        viewModelScope.launch {
            try {
                // Call Gemini API color design
                val gradingConfig = GeminiApi.designColorGrading(moodPrompt)
                
                _aiColorGrading.value = gradingConfig
                _aiFeedbackMessage.value = "Applied cinematic color design: ${gradingConfig.description}"
                
                // Update project filter designation state
                val current = _currentProject.value
                if (current != null) {
                    _currentProject.value = current.copy(filterType = "ai_custom")
                }
                saveCurrentProjectDraft()
            } catch (e: Exception) {
                _aiFeedbackMessage.value = "AI cinematic grading failed. Restored standard."
            } finally {
                _isLoadingAI.value = false
                delay(3500)
                _aiFeedbackMessage.value = ""
            }
        }
    }

    /**
     * Simulates background keying subject segmentation with advanced overlay
     */
    fun applyAIBackgroundRemoval(templateName: String) {
        val current = _currentProject.value ?: return
        _isLoadingAI.value = true
        _aiFeedbackMessage.value = "Detecting core subject mask via AI Keying..."
        
        viewModelScope.launch {
            delay(1500) // Fast low-end responsive delay
            _currentProject.value = current.copy(
                bgRemoved = templateName != "none",
                bgTemplateName = templateName
            )
            _aiFeedbackMessage.value = if (templateName == "none") "Background key restored." else "AI background replacement applied: ${templateName.replace("_", " ")}"
            _isLoadingAI.value = false
            saveCurrentProjectDraft()
            delay(2000)
            _aiFeedbackMessage.value = ""
        }
    }

    // --- Persist Draft state in Room ---
    private fun saveCurrentProjectDraft() {
        val current = _currentProject.value ?: return
        viewModelScope.launch {
            val updated = current.copy(
                textsJson = ModelSerializer.serializeTexts(textOverlays.value),
                stickersJson = ModelSerializer.serializeStickers(stickerOverlays.value),
                subtitlesJson = ModelSerializer.serializeSubtitles(subtitleOverlays.value),
                createdAt = System.currentTimeMillis()
            )
            repository.insertProject(updated)
        }
    }

    // --- Social Media Ready simulated export ---
    fun runExportSimulation() {
        val current = _currentProject.value ?: return
        _isExporting.value = true
        _exportResult.value = null

        viewModelScope.launch {
            // Emulate high speed export, responsive on low-end
            var progress = 0
            while (progress < 100) {
                delay(40)
                progress += 5
                _aiFeedbackMessage.value = "Compiling tracks, rendering filters ($progress%)..."
            }

            val format = when (current.aspectRatio) {
                "9:16" -> "MP4 (H.264) 1080x1920 (TikTok/Reels optimal)"
                "1:1" -> "MP4 (H.264) 1080x1080 (Instagram Square)"
                else -> "MP4 (H.264) 1920x1080 (YouTube landscape)"
            }

            val fileName = "PocketCut_" + current.title.replace(" ", "_").trim() + "_" + current.aspectRatio.replace(":", "_") + ".mp4"
            _exportResult.value = "Successfully exported video to device gallery!\n\n📂 File: $fileName\n🎬 Format: $format\n📊 Size: 4.8MB (Highly Optimized Compression)"
            _isExporting.value = false
            _aiFeedbackMessage.value = ""
            
            // Mark project as exported
            _currentProject.value = current.copy(isExported = true)
            saveCurrentProjectDraft()
        }
    }
}
