package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.data.local.CityPreferencesDataStore
import com.example.data.local.LocationHelper
import com.example.data.remote.NetworkModule
import com.example.data.repository.WeatherRepository
import com.example.ui.WeatherViewModel
import com.example.ui.screens.CitySearchScreen
import com.example.ui.screens.WeatherHomeScreen
import com.example.ui.theme.AshitaTenkiTheme

const val ROUTE_HOME = "home"
const val ROUTE_CITY_SEARCH = "city_search"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val repository = WeatherRepository(
            forecastApi = NetworkModule.forecastApi,
            geocodingApi = NetworkModule.geocodingApi,
            cityPreferences = CityPreferencesDataStore(applicationContext)
        )
        val locationHelper = LocationHelper(applicationContext)
        val factory = WeatherViewModel.Factory(repository, locationHelper)

        setContent {
            AshitaTenkiTheme {
                val navController = rememberNavController()
                val viewModel: WeatherViewModel = viewModel(factory = factory)
                val weatherState by viewModel.weatherState.collectAsStateWithLifecycle()
                val searchState by viewModel.searchState.collectAsStateWithLifecycle()

                NavHost(
                    navController = navController,
                    startDestination = ROUTE_HOME
                ) {
                    composable(ROUTE_HOME) {
                        WeatherHomeScreen(
                            uiState = weatherState,
                            locationMessage = searchState.locationMessage,
                            onOpenCitySearch = { navController.navigate(ROUTE_CITY_SEARCH) },
                            onRequestCurrentLocation = { viewModel.fetchCurrentLocationWeather() },
                            onRefresh = { viewModel.refreshWeather() },
                            onSelectDay = { idx -> viewModel.selectDay(idx) },
                            onDismissLocationMessage = { viewModel.clearLocationMessage() }
                        )
                    }
                    composable(ROUTE_CITY_SEARCH) {
                        CitySearchScreen(
                            searchState = searchState,
                            onQueryChange = { viewModel.updateSearchQuery(it) },
                            onSelectCity = { city ->
                                viewModel.selectCity(city)
                                navController.popBackStack()
                            },
                            onRemoveSavedCity = { id -> viewModel.removeSavedCity(id) },
                            onUseCurrentLocation = {
                                viewModel.fetchCurrentLocationWeather(
                                    onSuccess = { navController.popBackStack() }
                                )
                            },
                            onBack = { navController.popBackStack() }
                        )
                    }
                }
            }
        }
    }
}
