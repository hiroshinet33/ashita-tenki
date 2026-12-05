package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.CityLocation
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.cityDataStore: DataStore<Preferences> by preferencesDataStore(name = "city_preferences")

@JsonClass(generateAdapter = true)
data class StoredCityDto(
    val id: String,
    val name: String,
    val admin1: String? = null,
    val country: String? = null,
    val latitude: Double,
    val longitude: Double,
    val isCurrentLocation: Boolean = false
) {
    fun toDomain(): CityLocation = CityLocation(
        id = id,
        name = name,
        admin1 = admin1,
        country = country,
        latitude = latitude,
        longitude = longitude,
        isCurrentLocation = isCurrentLocation
    )

    companion object {
        fun fromDomain(city: CityLocation): StoredCityDto = StoredCityDto(
            id = city.id,
            name = city.name,
            admin1 = city.admin1,
            country = city.country,
            latitude = city.latitude,
            longitude = city.longitude,
            isCurrentLocation = city.isCurrentLocation
        )
    }
}

class CityPreferencesDataStore(private val context: Context) {

    private val moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val singleCityAdapter = moshi.adapter(StoredCityDto::class.java)
    private val cityListType = Types.newParameterizedType(List::class.java, StoredCityDto::class.java)
    private val cityListAdapter = moshi.adapter<List<StoredCityDto>>(cityListType)

    val selectedCityFlow: Flow<CityLocation> = context.cityDataStore.data.map { prefs ->
        val raw = prefs[KEY_SELECTED_CITY]
        runCatching { raw?.let { singleCityAdapter.fromJson(it)?.toDomain() } }
            .getOrNull() ?: DEFAULT_TOKYO
    }

    val savedCitiesFlow: Flow<List<CityLocation>> = context.cityDataStore.data.map { prefs ->
        val raw = prefs[KEY_SAVED_CITIES]
        runCatching {
            raw?.let { cityListAdapter.fromJson(it)?.map { dto -> dto.toDomain() } }
        }.getOrNull() ?: listOf(DEFAULT_TOKYO)
    }

    suspend fun selectCity(city: CityLocation) {
        context.cityDataStore.edit { prefs ->
            prefs[KEY_SELECTED_CITY] = singleCityAdapter.toJson(StoredCityDto.fromDomain(city))
            if (!city.isCurrentLocation) {
                val existing = runCatching {
                    prefs[KEY_SAVED_CITIES]?.let { cityListAdapter.fromJson(it) }
                }.getOrNull().orEmpty()
                val updated = listOf(StoredCityDto.fromDomain(city)) +
                    existing.filterNot { it.id == city.id }
                prefs[KEY_SAVED_CITIES] = cityListAdapter.toJson(updated.take(10))
            }
        }
    }

    suspend fun removeSavedCity(cityId: String) {
        context.cityDataStore.edit { prefs ->
            val existing = runCatching {
                prefs[KEY_SAVED_CITIES]?.let { cityListAdapter.fromJson(it) }
            }.getOrNull().orEmpty()
            val updated = existing.filterNot { it.id == cityId }
            prefs[KEY_SAVED_CITIES] = cityListAdapter.toJson(updated)
        }
    }

    companion object {
        private val KEY_SELECTED_CITY = stringPreferencesKey("selected_city")
        private val KEY_SAVED_CITIES = stringPreferencesKey("saved_cities")

        val DEFAULT_TOKYO = CityLocation(
            id = "tokyo_1850147",
            name = "東京",
            admin1 = "東京都",
            country = "日本",
            latitude = 35.6895,
            longitude = 139.6917
        )

        val POPULAR_CITIES = listOf(
            DEFAULT_TOKYO,
            CityLocation("osaka_1853909", "大阪", "大阪府", "日本", 34.6937, 135.5023),
            CityLocation("nagoya_1856057", "名古屋", "愛知県", "日本", 35.1815, 136.9066),
            CityLocation("sapporo_2128295", "札幌", "北海道", "日本", 43.0618, 141.3545),
            CityLocation("fukuoka_1863967", "福岡", "福岡県", "日本", 33.5902, 130.4017),
            CityLocation("sendai_2111149", "仙台", "宮城県", "日本", 38.2682, 140.8694),
            CityLocation("kyoto_1857910", "京都", "京都府", "日本", 35.0116, 135.7681),
            CityLocation("naha_1856035", "那覇", "沖縄県", "日本", 26.2124, 127.6809)
        )
    }
}
