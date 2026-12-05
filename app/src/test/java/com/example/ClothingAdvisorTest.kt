package com.example

import com.example.domain.ClothingAdvisor
import com.example.model.DailyForecast
import com.example.model.HourlyForecast
import com.example.model.OuterwearLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ClothingAdvisorTest {

    private fun sampleDay(
        weatherCode: Int = 1,
        tempMax: Double,
        tempMin: Double,
        apparentMax: Double = tempMax,
        apparentMin: Double = tempMin,
        precipProbMax: Int = 10,
        precipSum: Double = 0.0,
        windSpeedMax: Double = 8.0
    ) = DailyForecast(
        dateIso = "2026-12-06",
        dayIndex = 1,
        weatherCode = weatherCode,
        tempMax = tempMax,
        tempMin = tempMin,
        apparentMax = apparentMax,
        apparentMin = apparentMin,
        sunriseIso = "2026-12-06T06:36",
        sunsetIso = "2026-12-06T16:28",
        uvIndexMax = 3.0,
        precipSum = precipSum,
        precipProbMax = precipProbMax,
        windSpeedMax = windSpeedMax
    )

    private fun sampleHourly(minT: Double, maxT: Double): List<HourlyForecast> =
        (0..23).map { hour ->
            val factor = when (hour) {
                in 12..15 -> 1.0
                in 6..9 -> 0.25
                in 17..19 -> 0.55
                else -> 0.15
            }
            HourlyForecast(
                timeIso = "2026-12-06T${hour.toString().padStart(2, '0')}:00",
                hour = hour,
                temperature = minT + (maxT - minT) * factor,
                precipProbability = 10,
                weatherCode = 1,
                isDay = hour in 6..17
            )
        }

    @Test
    fun freezingWeatherRecommendsHeavyCoat() {
        val day = sampleDay(tempMax = 7.0, tempMin = 1.0)
        val rec = ClothingAdvisor.recommendClothing(day, sampleHourly(1.0, 7.0))
        assertEquals(OuterwearLevel.HEAVY_COAT, rec.outerwearLevel)
        assertTrue(rec.outerwearBadge.contains("ダウン"))
        assertEquals(4, rec.timeBlockOutfits.size)
    }

    @Test
    fun coolWinterWeatherRecommendsWarmCoat() {
        val day = sampleDay(tempMax = 12.0, tempMin = 5.0)
        val rec = ClothingAdvisor.recommendClothing(day, sampleHourly(5.0, 12.0))
        assertEquals(OuterwearLevel.WARM_COAT, rec.outerwearLevel)
    }

    @Test
    fun mildSpringWeatherWithRainRecommendsWaterproofJacket() {
        val day = sampleDay(
            weatherCode = 63,
            tempMax = 17.0,
            tempMin = 11.0,
            precipProbMax = 80,
            precipSum = 6.0
        )
        val rec = ClothingAdvisor.recommendClothing(day, sampleHourly(11.0, 17.0))
        assertEquals(OuterwearLevel.JACKET, rec.outerwearLevel)
        assertTrue(rec.recommendedItems.any { it.contains("撥水") })
        assertTrue(rec.essentials.any { it.contains("傘") })
    }

    @Test
    fun largeTemperatureSwingHighlightsLayeringNote() {
        val day = sampleDay(tempMax = 22.0, tempMin = 11.0)
        val rec = ClothingAdvisor.recommendClothing(day, sampleHourly(11.0, 22.0))
        assertEquals(OuterwearLevel.LIGHT_LAYER, rec.outerwearLevel)
        assertNotNull(rec.diurnalSwingNote)
        assertTrue(rec.essentials.any { it.contains("重ね着") })
    }

    @Test
    fun warmSummerWeatherRequiresNoOuterwear() {
        val day = sampleDay(tempMax = 28.0, tempMin = 21.0)
        val rec = ClothingAdvisor.recommendClothing(day, sampleHourly(21.0, 28.0))
        assertEquals(OuterwearLevel.NO_OUTERWEAR, rec.outerwearLevel)
    }
}
