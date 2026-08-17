package com.tagcopy.app

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class CaptionViewModel(app: Application) : AndroidViewModel(app) {

    private val prefs = Prefs(app)
    private val repository = CaptionRepository()
    private val savedCaptionDao = AppDatabase.get(app).savedCaptionDao()

    val savedCaptions: StateFlow<List<SavedCaption>> = savedCaptionDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedProvider = MutableStateFlow(AiProvider.ANTHROPIC)
    val selectedProvider: StateFlow<AiProvider> = _selectedProvider.asStateFlow()

    private val _selectedStyle = MutableStateFlow(CaptionStyle.SEED)
    val selectedStyle: StateFlow<CaptionStyle> = _selectedStyle.asStateFlow()

    private val _outputLanguage = MutableStateFlow(OutputLanguage.ZH_TW)
    val outputLanguage: StateFlow<OutputLanguage> = _outputLanguage.asStateFlow()

    private val _productName = MutableStateFlow("")
    val productName: StateFlow<String> = _productName.asStateFlow()

    private val _productInfo = MutableStateFlow("")
    val productInfo: StateFlow<String> = _productInfo.asStateFlow()

    private val _imageBase64 = MutableStateFlow<String?>(null)
    val imageBase64: StateFlow<String?> = _imageBase64.asStateFlow()

    private val _state = MutableStateFlow<GenerateState>(GenerateState.Idle)
    val state: StateFlow<GenerateState> = _state.asStateFlow()

    // 各家 API Key，畫面上設定頁用
    private val _apiKeys = MutableStateFlow<Map<AiProvider, String>>(emptyMap())
    val apiKeys: StateFlow<Map<AiProvider, String>> = _apiKeys.asStateFlow()

    init {
        viewModelScope.launch {
            _apiKeys.value = AiProvider.entries.associateWith { prefs.getApiKey(it) }
            _selectedProvider.value = prefs.selectedProviderFlow.first()
            _selectedStyle.value = prefs.selectedStyleFlow.first()
        }
    }

    fun onProductNameChange(value: String) { _productName.value = value }
    fun onProductInfoChange(value: String) { _productInfo.value = value }
    fun onImageSelected(base64: String?) { _imageBase64.value = base64 }
    fun onStyleChange(style: CaptionStyle) {
        _selectedStyle.value = style
        viewModelScope.launch { prefs.setSelectedStyle(style) }
    }
    fun onProviderChange(provider: AiProvider) {
        _selectedProvider.value = provider
        viewModelScope.launch { prefs.setSelectedProvider(provider) }
    }
    fun onOutputLanguageChange(language: OutputLanguage) {
        _outputLanguage.value = language
    }
    fun onApiKeyChange(provider: AiProvider, value: String) {
        _apiKeys.value = _apiKeys.value.toMutableMap().apply { put(provider, value) }
        viewModelScope.launch { prefs.setApiKey(provider, value) }
    }

    fun saveCaption(result: CaptionResult) {
        val name = _productName.value.ifBlank { "未命名商品" }
        val style = _selectedStyle.value.label
        viewModelScope.launch {
            savedCaptionDao.insert(
                SavedCaption(
                    productName = name,
                    title = result.title,
                    caption = result.caption,
                    style = style
                )
            )
        }
    }

    fun deleteSavedCaption(item: SavedCaption) {
        viewModelScope.launch { savedCaptionDao.delete(item) }
    }

    fun generate() {
        val name = _productName.value
        if (name.isBlank()) {
            _state.value = GenerateState.Error("請至少填寫商品名稱")
            return
        }
        val provider = _selectedProvider.value
        val apiKey = _apiKeys.value[provider].orEmpty()

        _state.value = GenerateState.Loading
        viewModelScope.launch {
            try {
                val results = repository.generate(
                    provider = provider,
                    apiKey = apiKey,
                    productName = name,
                    productInfo = _productInfo.value,
                    style = _selectedStyle.value,
                    imageBase64 = _imageBase64.value,
                    outputLanguage = _outputLanguage.value
                )
                _state.value = GenerateState.Success(results)
            } catch (e: Exception) {
                _state.value = GenerateState.Error(e.message ?: "產生失敗，請再試一次")
            }
        }
    }
}
