package com.example.ui

import android.app.Application
import android.graphics.Bitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiResult
import com.example.ai.SamarAiRepository
import com.example.data.AiEnhanceSuggestion
import com.example.data.AiTrendIdea
import com.example.data.AppDatabase
import com.example.data.LocalStudioRepository
import com.example.data.ProjectEntity
import com.example.data.SettingsRepository
import com.example.data.StudioSettings
import com.example.data.TemplateCategory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface AiTaskState<out T> {
    data object Idle : AiTaskState<Nothing>
    data class Loading(val label: String) : AiTaskState<Nothing>
    data class Success<T>(val data: T) : AiTaskState<T>
    data class Error(val message: String) : AiTaskState<Nothing>
}

class SamarStudioViewModel(application: Application) : AndroidViewModel(application) {
    private val db = AppDatabase.getInstance(application)
    val studioRepository = LocalStudioRepository(db.projectDao())
    val settingsRepository = SettingsRepository(application)
    val aiRepository = SamarAiRepository()

    val projects: StateFlow<List<ProjectEntity>> = studioRepository.allProjects
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val favoriteTemplateIds: StateFlow<List<String>> = studioRepository.favoriteTemplateIds
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val settings: StateFlow<StudioSettings> = settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), StudioSettings())

    private val _selectedTemplateCategory = MutableStateFlow(TemplateCategory.ALL)
    val selectedTemplateCategory: StateFlow<TemplateCategory> = _selectedTemplateCategory.asStateFlow()

    private val _templateSearchQuery = MutableStateFlow("")
    val templateSearchQuery: StateFlow<String> = _templateSearchQuery.asStateFlow()

    private val _trendIdeasState = MutableStateFlow<AiTaskState<List<AiTrendIdea>>>(AiTaskState.Idle)
    val trendIdeasState: StateFlow<AiTaskState<List<AiTrendIdea>>> = _trendIdeasState.asStateFlow()

    private val _photoEnhanceState = MutableStateFlow<AiTaskState<AiEnhanceSuggestion>>(AiTaskState.Idle)
    val photoEnhanceState: StateFlow<AiTaskState<AiEnhanceSuggestion>> = _photoEnhanceState.asStateFlow()

    private val _photoAiEditState = MutableStateFlow<AiTaskState<Bitmap>>(AiTaskState.Idle)
    val photoAiEditState: StateFlow<AiTaskState<Bitmap>> = _photoAiEditState.asStateFlow()

    fun setTemplateCategory(category: TemplateCategory) {
        _selectedTemplateCategory.value = category
    }

    fun setTemplateSearchQuery(query: String) {
        _templateSearchQuery.value = query
    }

    fun toggleFavoriteTemplate(templateId: String) {
        viewModelScope.launch {
            val isFav = favoriteTemplateIds.value.contains(templateId)
            studioRepository.toggleFavorite(templateId, isFav)
        }
    }

    fun saveProject(project: ProjectEntity, onSaved: ((Long) -> Unit)? = null) {
        viewModelScope.launch {
            val id = studioRepository.saveProject(project)
            onSaved?.invoke(id)
        }
    }

    fun deleteProject(projectId: Long) {
        viewModelScope.launch {
            studioRepository.deleteProject(projectId)
        }
    }

    fun duplicateProject(project: ProjectEntity) {
        viewModelScope.launch {
            studioRepository.duplicateProject(project)
        }
    }

    fun renameProject(project: ProjectEntity, newTitle: String) {
        if (newTitle.isBlank()) return
        viewModelScope.launch {
            studioRepository.saveProject(project.copy(title = newTitle.trim()))
        }
    }

    fun setDarkMode(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setDarkMode(enabled) }
    }

    fun setDefaultResolution(res: String) {
        viewModelScope.launch { settingsRepository.setDefaultResolution(res) }
    }

    fun setAutoSaveDrafts(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setAutoSaveDrafts(enabled) }
    }

    fun setShowWatermark(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setShowWatermark(enabled) }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setHapticsEnabled(enabled) }
    }

    fun runAiPhotoEnhance(bitmap: Bitmap) {
        viewModelScope.launch {
            _photoEnhanceState.value = AiTaskState.Loading("Analyzing lighting & color balance...")
            when (val res = aiRepository.analyzeAndSuggestPhotoEdits(bitmap)) {
                is AiResult.Success -> _photoEnhanceState.value = AiTaskState.Success(res.data)
                is AiResult.Error -> _photoEnhanceState.value = AiTaskState.Error(res.message)
            }
        }
    }

    fun runAiImageTransform(bitmap: Bitmap, instruction: String, statusLabel: String) {
        viewModelScope.launch {
            _photoAiEditState.value = AiTaskState.Loading(statusLabel)
            when (val res = aiRepository.editPhotoWithAi(bitmap, instruction)) {
                is AiResult.Success -> _photoAiEditState.value = AiTaskState.Success(res.data)
                is AiResult.Error -> _photoAiEditState.value = AiTaskState.Error(res.message)
            }
        }
    }

    fun clearPhotoAiStates() {
        _photoEnhanceState.value = AiTaskState.Idle
        _photoAiEditState.value = AiTaskState.Idle
    }

    fun loadAiTrendIdeas(niche: String = "Travel & Lifestyle Reels") {
        viewModelScope.launch {
            _trendIdeasState.value = AiTaskState.Loading("Brainstorming viral reel hooks...")
            when (val res = aiRepository.generateTrendIdeas(niche)) {
                is AiResult.Success -> _trendIdeasState.value = AiTaskState.Success(res.data)
                is AiResult.Error -> _trendIdeasState.value = AiTaskState.Error(res.message)
            }
        }
    }
}
