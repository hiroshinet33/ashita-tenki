package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.CityPreferencesDataStore
import com.example.data.local.LocationHelper
import com.example.data.repository.WeatherRepository
import com.example.domain.ClothingAdvisor
import com.example.model.CityLocation
import com.example.model.ClothingRecommendation
import com.example.model.DailyForecast
import com.example.model.HourlyForecast
import com.example.model.LifestyleIndices
import com.example.model.WeatherBundle
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface WeatherUiState {
    data class Loading(val city: CityLocation?) : WeatherUiState

    data class Success(
        val bundle: WeatherBundle,
        val selectedDayIndex: Int,
        val selectedDay: DailyForecast,
        val selectedHourly: List<HourlyForecast>,
        val clothing: ClothingRecommendation,
        val lifestyle: LifestyleIndices,
        val isRefreshing: Boolean = false
    ) : WeatherUiState

    data class Error(
        val city: CityLocation?,
        val message: String
    ) : WeatherUiState
}

data class CitySearchUiState(
    val query: String = "",
    val isSearching: Boolean = false,
    val results: List<CityLocation> = emptyList(),
    val searchError: String? = null,
    val savedCities: List<CityLocation> = emptyList(),
    val popularCities: List<CityLocation> = CityPreferencesDataStore.POPULAR_CITIES,
    val isLocating: Boolean = false,
    val locationMessage: String? = null
)

class WeatherViewModel(
    private val repository: WeatherRepository,
    private val locationHelper: LocationHelper
) : ViewModel() {

    private val _weatherState = MutableStateFlow<WeatherUiState>(WeatherUiState.Loading(null))
    val weatherState: StateFlow<WeatherUiState> = _weatherState.asStateFlow()

    private val _searchState = MutableStateFlow(CitySearchUiState())
    val searchState: StateFlow<CitySearchUiState> = _searchState.asStateFlow()

    private var currentCity: CityLocation = CityPreferencesDataStore.DEFAULT_TOKYO
    private var currentBundle: WeatherBundle? = null
    private var selectedDayIndex: Int = 1 // Default to Tomorrow ("明日の天気")
    private var searchJob: Job? = null

    init {
        observeSavedCities()
        observeSelectedCity()
    }

    private fun observeSavedCities() {
        viewModelScope.launch {
            repository.savedCitiesFlow.collectLatest { saved ->
                _searchState.update { it.copy(savedCities = saved) }
            }
        }
    }

    private fun observeSelectedCity() {
        viewModelScope.launch {
            repository.selectedCityFlow.collectLatest { city ->
                currentCity = city
                loadWeather(city = city, isRefresh = false)
            }
        }
    }

    fun refreshWeather() {
        loadWeather(city = currentCity, isRefresh = true)
    }

    fun selectDay(index: Int) {
        val bundle = currentBundle ?: return
        val clamped = index.coerceIn(0, (bundle.daily.size - 1).coerceAtLeast(0))
        selectedDayIndex = clamped
        emitSuccess(bundle, isRefreshing = false)
    }

    fun selectCity(city: CityLocation) {
        viewModelScope.launch {
            selectedDayIndex = 1
            repository.selectCity(city)
        }
    }

    fun removeSavedCity(cityId: String) {
        viewModelScope.launch {
            repository.removeSavedCity(cityId)
        }
    }

    fun updateSearchQuery(newQuery: String) {
        _searchState.update { it.copy(query = newQuery, searchError = null) }
        searchJob?.cancel()
        val trimmed = newQuery.trim()
        if (trimmed.isEmpty()) {
            _searchState.update { it.copy(isSearching = false, results = emptyList()) }
            return
        }
        searchJob = viewModelScope.launch {
            delay(300)
            _searchState.update { it.copy(isSearching = true, searchError = null) }
            repository.searchCities(trimmed)
                .onSuccess { list ->
                    _searchState.update {
                        it.copy(isSearching = false, results = list, searchError = null)
                    }
                }
                .onFailure {
                    _searchState.update {
                        it.copy(
                            isSearching = false,
                            results = emptyList(),
                            searchError = "地域の検索に失敗しました。通信環境をご確認ください。"
                        )
                    }
                }
        }
    }

    fun fetchCurrentLocationWeather(onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _searchState.update { it.copy(isLocating = true, locationMessage = null) }
            locationHelper.getCurrentCityLocation()
                .onSuccess { gpsCity ->
                    _searchState.update { it.copy(isLocating = false, locationMessage = null) }
                    selectedDayIndex = 1
                    repository.selectCity(gpsCity)
                    onSuccess()
                }
                .onFailure { err ->
                    _searchState.update {
                        it.copy(
                            isLocating = false,
                            locationMessage = err.message ?: "現在地を取得できませんでした。"
                        )
                    }
                }
        }
    }

    fun clearLocationMessage() {
        _searchState.update { it.copy(locationMessage = null) }
    }

    private fun loadWeather(city: CityLocation, isRefresh: Boolean) {
        viewModelScope.launch {
            val existing = _weatherState.value
            if (isRefresh && existing is WeatherUiState.Success) {
                _weatherState.value = existing.copy(isRefreshing = true)
            } else {
                _weatherState.value = WeatherUiState.Loading(city)
            }

            repository.fetchWeather(city)
                .onSuccess { bundle ->
                    currentBundle = bundle
                    if (selectedDayIndex >= bundle.daily.size) {
                        selectedDayIndex = if (bundle.daily.size > 1) 1 else 0
                    }
                    emitSuccess(bundle, isRefreshing = false)
                }
                .onFailure { err ->
                    _weatherState.value = WeatherUiState.Error(
                        city = city,
                        message = err.localizedMessage?.let {
                            "天気データの取得に失敗しました。ネットワーク接続を確認して再試行してください。"
                        } ?: "天気データの取得に失敗しました。"
                    )
                }
        }
    }

    private fun emitSuccess(bundle: WeatherBundle, isRefreshing: Boolean) {
        val day = bundle.daily.getOrNull(selectedDayIndex) ?: return
        val hourly = bundle.allHourlyByDay[day.dateIso].orEmpty()
        val clothing = ClothingAdvisor.recommendClothing(day = day, hourly = hourly)
        val lifestyle = ClothingAdvisor.buildLifestyleIndices(
            targetDay = day,
            today = bundle.today,
            isTomorrow = selectedDayIndex == 1
        )
        _weatherState.value = WeatherUiState.Success(
            bundle = bundle,
            selectedDayIndex = selectedDayIndex,
            selectedDay = day,
            selectedHourly = hourly,
            clothing = clothing,
            lifestyle = lifestyle,
            isRefreshing = isRefreshing
        )
    }

    class Factory(
        private val repository: WeatherRepository,
        private val locationHelper: LocationHelper
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return WeatherViewModel(repository, locationHelper) as T
        }
    }
}
