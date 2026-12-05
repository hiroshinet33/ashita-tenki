package com.example.domain

import com.example.model.ClothingRecommendation
import com.example.model.DailyForecast
import com.example.model.HourlyForecast
import com.example.model.LifestyleIndices
import com.example.model.OuterwearLevel
import com.example.model.TimeBlockOutfit
import com.example.model.WeatherCategory
import com.example.model.WeatherCodeInfo
import kotlin.math.roundToInt

object ClothingAdvisor {

    fun recommendClothing(
        day: DailyForecast,
        hourly: List<HourlyForecast>
    ): ClothingRecommendation {
        val weatherInfo = day.weatherInfo
        val windChillPenalty = if (day.windSpeedMax >= 25.0) 2.0 else if (day.windSpeedMax >= 16.0) 1.0 else 0.0
        val effectiveMax = ((day.tempMax + day.apparentMax) / 2.0) - windChillPenalty
        val effectiveMin = ((day.tempMin + day.apparentMin) / 2.0) - windChillPenalty
        val tempSwing = day.tempMax - day.tempMin
        val needsRainGear = day.precipProbMax >= 50 || day.precipSum >= 1.5 ||
            weatherInfo.category == WeatherCategory.RAIN ||
            weatherInfo.category == WeatherCategory.THUNDERSTORM ||
            weatherInfo.category == WeatherCategory.SNOW

        val level: OuterwearLevel
        val badge: String
        val headline: String
        val items = mutableListOf<String>()

        when {
            effectiveMax < 9.0 || effectiveMin < 2.0 -> {
                level = OuterwearLevel.HEAVY_COAT
                badge = "厚手コート・ダウン必須"
                headline = "真冬並みの寒さ。しっかり防寒できるアウターを"
                items += listOf("ダウンコート・厚手ウールコート", "ニット・フリース", "保温インナー")
                if (effectiveMin < 4.0) {
                    items += "マフラー・手袋"
                }
            }
            effectiveMax < 14.5 -> {
                level = OuterwearLevel.WARM_COAT
                badge = "コート・冬物ジャケットが必要"
                headline = "空気がひんやり。暖かいアウターが主役の気温です"
                items += listOf("メルトンコート・中綿ジャケット", "セーター・スウェット", "長袖インナー")
            }
            effectiveMax < 19.5 -> {
                level = OuterwearLevel.JACKET
                badge = "ジャケット・トレンチが必要"
                headline = "日中は過ごしやすいですが、上着があると安心です"
                items += listOf("トレンチコート・マウンテンパーカー", "長袖シャツ・薄手ニット", "ロングパンツ")
            }
            effectiveMax < 24.5 -> {
                level = OuterwearLevel.LIGHT_LAYER
                if (effectiveMin < 15.0) {
                    badge = "朝晩用に薄手の上着を"
                    headline = "昼は快適、朝晩は少し肌寒いので羽織りものを"
                    items += listOf("カーディガン・ライトジャケット", "長袖カットソー・シャツ")
                } else {
                    badge = "薄手の羽織りがあると安心"
                    headline = "長袖1枚で快適。冷房や夜風対策に軽い羽織りを"
                    items += listOf("薄手カーディガン・シャツ羽織", "カットソー・七分袖")
                }
            }
            else -> {
                if (effectiveMin < 17.5) {
                    level = OuterwearLevel.LIGHT_LAYER
                    badge = "日中は上着不要・朝晩のみ羽織り"
                    headline = "昼間は半袖で快適。朝晩の冷え込みに薄手の上着を"
                    items += listOf("半袖トップス・通気性の良いシャツ", "薄手のカーディガン（朝晩用）")
                } else {
                    level = OuterwearLevel.NO_OUTERWEAR
                    badge = "上着なしで快適"
                    headline = "暖かく過ごしやすい気温。軽やかな服装でOKです"
                    items += listOf("半袖Tシャツ・リネンシャツ", "風通しの良いボトムス")
                }
            }
        }

        val essentials = mutableListOf<String>()
        if (needsRainGear) {
            essentials += if (day.precipProbMax >= 70 || day.precipSum >= 5.0) "長傘・撥水アウター" else "折り畳み傘"
            if (level == OuterwearLevel.JACKET || level == OuterwearLevel.LIGHT_LAYER) {
                items[0] = "撥水マウンテンパーカー・レインジャケット"
            }
        }
        if (day.windSpeedMax >= 20.0) {
            essentials += "防風性のある上着"
        }
        if (day.uvIndexMax >= 6.0 && weatherInfo.category != WeatherCategory.RAIN) {
            essentials += "帽子・日焼け対策"
        }
        if (tempSwing >= 8.0) {
            essentials += "脱ぎ着しやすい重ね着"
        }
        if (essentials.isEmpty()) {
            essentials += "身軽にお出かけOK"
        }

        val swingNote = if (tempSwing >= 8.0) {
            "最低${day.tempMin.roundToInt()}°C〜最高${day.tempMax.roundToInt()}°Cと寒暖差が${tempSwing.roundToInt()}°Cあります。体温調節しやすい重ね着がおすすめです。"
        } else {
            null
        }

        val detailBuilder = StringBuilder()
        detailBuilder.append(
            when (level) {
                OuterwearLevel.HEAVY_COAT ->
                    "最高気温は${day.tempMax.roundToInt()}°C、最低気温は${day.tempMin.roundToInt()}°Cの予想です。風を通しにくい厚手のコートやダウンでしっかり防寒してください。"
                OuterwearLevel.WARM_COAT ->
                    "最高${day.tempMax.roundToInt()}°C・最低${day.tempMin.roundToInt()}°Cで上着が手放せない一日です。中にニットやスウェットを合わせると安心です。"
                OuterwearLevel.JACKET ->
                    "最高${day.tempMax.roundToInt()}°C前後で比較的穏やかですが、ジャケットやブルゾンなどしっかりめの上着があると快適に過ごせます。"
                OuterwearLevel.LIGHT_LAYER ->
                    "日中は${day.tempMax.roundToInt()}°Cまで上がりますが、朝晩は${day.tempMin.roundToInt()}°Cまで下がります。さっと羽織れるカーディガンやパーカーが便利です。"
                OuterwearLevel.NO_OUTERWEAR ->
                    "最高${day.tempMax.roundToInt()}°Cと暖かく、日中は上着なしで身軽に動けます。通気性の良い服装がおすすめです。"
            }
        )
        if (day.windSpeedMax >= 20.0) {
            val windMs = (day.windSpeedMax / 3.6).roundToInt()
            detailBuilder.append(" 風がやや強く（最大約${windMs}m/s）、体感温度が下がりやすいため風よけのある上着が安心です。")
        }
        if (needsRainGear) {
            detailBuilder.append(" 降水確率が高め（${day.precipProbMax}%）なので、濡れても気になりにくい素材や撥水アウターがおすすめです。")
        }

        val timeBlocks = buildTimeBlockOutfits(hourly, day)

        return ClothingRecommendation(
            outerwearLevel = level,
            outerwearBadge = badge,
            headline = headline,
            recommendedItems = items.distinct(),
            detailAdvice = detailBuilder.toString(),
            diurnalSwingNote = swingNote,
            essentials = essentials.distinct(),
            timeBlockOutfits = timeBlocks
        )
    }

    private fun buildTimeBlockOutfits(
        hourly: List<HourlyForecast>,
        day: DailyForecast
    ): List<TimeBlockOutfit> {
        fun pickPeriod(label: String, rangeLabel: String, hours: IntRange, fallbackTemp: Double): TimeBlockOutfit {
            val slots = hourly.filter { it.hour in hours }
            val avgTemp = if (slots.isNotEmpty()) slots.map { it.temperature }.average() else fallbackTemp
            val maxProb = slots.maxOfOrNull { it.precipProbability } ?: day.precipProbMax
            val repCode = slots.getOrNull(slots.size / 2)?.weatherCode ?: day.weatherCode
            val advice = when {
                avgTemp < 8.0 -> "厚手コート必須"
                avgTemp < 14.0 -> "コート・防寒着"
                avgTemp < 19.0 -> "ジャケット推奨"
                avgTemp < 24.0 -> "薄手の羽織り"
                else -> "軽装で快適"
            }
            return TimeBlockOutfit(
                periodLabel = label,
                timeRangeLabel = rangeLabel,
                temperature = avgTemp,
                precipProb = maxProb,
                weatherCode = repCode,
                advice = advice
            )
        }

        return listOf(
            pickPeriod("朝", "6〜9時", 6..9, day.tempMin + (day.tempMax - day.tempMin) * 0.25),
            pickPeriod("昼", "12〜15時", 12..15, day.tempMax),
            pickPeriod("夕", "17〜19時", 17..19, day.tempMin + (day.tempMax - day.tempMin) * 0.55),
            pickPeriod("夜", "21〜23時", 21..23, day.tempMin + (day.tempMax - day.tempMin) * 0.2)
        )
    }

    fun buildLifestyleIndices(
        targetDay: DailyForecast,
        today: DailyForecast?,
        isTomorrow: Boolean
    ): LifestyleIndices {
        val info = targetDay.weatherInfo
        val dayWord = if (isTomorrow) "明日" else "この日"

        val verdictHeadline = when (info.category) {
            WeatherCategory.SUNNY ->
                if (targetDay.precipProbMax < 20) "${dayWord}は気持ちよく晴れそうです！"
                else "${dayWord}はおおむね晴れる見込みです"
            WeatherCategory.PARTLY_CLOUDY ->
                "${dayWord}は晴れ時々曇り、お出かけ日和です"
            WeatherCategory.CLOUDY ->
                if (targetDay.precipProbMax >= 40) "${dayWord}は雲が多く、にわか雨に注意"
                else "${dayWord}は穏やかな曇り空になりそうです"
            WeatherCategory.FOG ->
                "${dayWord}は朝霧が出やすい見込みです"
            WeatherCategory.RAIN ->
                if (targetDay.precipSum >= 10.0) "${dayWord}は本降りの雨になりそうです"
                else "${dayWord}は雨が降りやすい空模様です"
            WeatherCategory.SNOW ->
                "${dayWord}は雪の予報。暖かくしてお出かけを"
            WeatherCategory.THUNDERSTORM ->
                "${dayWord}は雷を伴う雨に注意が必要です"
        }

        val verdictSubtext = buildString {
            append(info.labelJa)
            append(" ・ 降水確率 ${targetDay.precipProbMax}%")
            today?.takeIf { isTomorrow }?.let { t ->
                val diff = (targetDay.tempMax - t.tempMax).roundToInt()
                when {
                    diff >= 2 -> append(" ・ 今日より+${diff}°C暖かい")
                    diff <= -2 -> append(" ・ 今日より${diff}°C涼しい")
                    else -> append(" ・ 今日と同じくらいの気温")
                }
            }
        }

        val umbrellaRequired = targetDay.precipProbMax >= 40 ||
            targetDay.precipSum >= 1.0 ||
            info.category == WeatherCategory.RAIN ||
            info.category == WeatherCategory.THUNDERSTORM ||
            info.category == WeatherCategory.SNOW

        val (umbrellaTitle, umbrellaDetail) = when {
            targetDay.precipProbMax >= 70 || targetDay.precipSum >= 5.0 ->
                "大きな傘が必須" to "降水確率${targetDay.precipProbMax}%。しっかり雨対策を。"
            targetDay.precipProbMax >= 40 || targetDay.precipSum >= 1.0 ->
                "折り畳み傘を携帯" to "念のためカバンに入れておくと安心です。"
            targetDay.precipProbMax >= 20 ->
                "念のため安心" to "雨の心配は少なめですが空模様の変化に注意。"
            else ->
                "傘は不要です" to "雨の心配はなく、手ぶらでお出かけできます。"
        }

        val (laundryTitle, laundryDetail) = when {
            info.category == WeatherCategory.RAIN ||
                info.category == WeatherCategory.THUNDERSTORM ||
                info.category == WeatherCategory.SNOW ||
                targetDay.precipProbMax >= 50 ->
                "部屋干しがおすすめ" to "雨や湿気のため外干しは避けた方が安心です。"
            info.category == WeatherCategory.SUNNY && targetDay.precipProbMax < 20 ->
                "外干し日和！" to "日差しがあり、洗濯物がしっかり乾きそうです。"
            info.category == WeatherCategory.PARTLY_CLOUDY ->
                "外干しOK" to "雲は出ますが日中なら十分乾く見込みです。"
            else ->
                "乾きにくめ" to "厚手の衣類は室内の風通しの良い場所が安心です。"
        }

        val diffVsToday = today?.takeIf { isTomorrow }?.let { targetDay.tempMax - it.tempMax }

        return LifestyleIndices(
            verdictHeadline = verdictHeadline,
            verdictSubtext = verdictSubtext,
            umbrellaTitle = umbrellaTitle,
            umbrellaDetail = umbrellaDetail,
            umbrellaRequired = umbrellaRequired,
            laundryTitle = laundryTitle,
            laundryDetail = laundryDetail,
            tempDiffVsTodayMax = diffVsToday
        )
    }
}
