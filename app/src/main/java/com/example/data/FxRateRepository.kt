package com.example.data

import android.content.Context
import android.util.Log
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.StrideCurrency
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import java.text.NumberFormat
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.roundToLong

private val Context.fxDataStore by preferencesDataStore(name = "stride_fx_rates")

@JsonClass(generateAdapter = true)
data class OpenExchangeRateResponse(
    val result: String? = null,
    val base_code: String? = null,
    val rates: Map<String, Double>? = null
)

@JsonClass(generateAdapter = true)
data class FrankfurterRateItem(
    val quote: String? = null,
    val rate: Double? = null
)

interface FxApiService {
    @GET("v6/latest/KES")
    suspend fun getOpenExchangeRates(): OpenExchangeRateResponse
}

interface FrankfurterApiService {
    @GET("v2/rates?base=KES&quotes=USD,GBP,JPY,ZAR")
    suspend fun getFrankfurterRates(): List<FrankfurterRateItem>
}

data class FxRatesSnapshot(
    val ratesFromKes: Map<String, Double> = StrideCurrency.entries.associate { it.code to it.fallbackRateFromKes },
    val lastUpdatedMs: Long = 0L,
    val sourceLabel: String = "Baseline"
)

class FxRateRepository(private val context: Context) {
    private val keyRatesJson = stringPreferencesKey("rates_json")
    private val keyLastUpdated = longPreferencesKey("last_updated_ms")
    private val keySource = stringPreferencesKey("source_label")

    private val moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val okHttp = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    private val openErService: FxApiService by lazy {
        Retrofit.Builder()
            .baseUrl("https://open.exchangerate-api.com/")
            .client(okHttp)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(FxApiService::class.java)
    }

    private val frankfurterService: FrankfurterApiService by lazy {
        Retrofit.Builder()
            .baseUrl("https://api.frankfurter.dev/")
            .client(okHttp)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(FrankfurterApiService::class.java)
    }

    val ratesFlow: Flow<FxRatesSnapshot> = context.fxDataStore.data.map { prefs ->
        val raw = prefs[keyRatesJson]
        val parsed = parseRatesString(raw)
        FxRatesSnapshot(
            ratesFromKes = parsed,
            lastUpdatedMs = prefs[keyLastUpdated] ?: 0L,
            sourceLabel = prefs[keySource] ?: if (raw != null) "Cached FX" else "Baseline"
        )
    }

    suspend fun refreshRatesIfStale(force: Boolean = false): Result<FxRatesSnapshot> {
        return try {
            val current = ratesFlow.first()
            val now = System.currentTimeMillis()
            val sixHoursMs = 6 * 60 * 60 * 1000L
            if (!force && current.lastUpdatedMs > 0L && (now - current.lastUpdatedMs) < sixHoursMs) {
                return Result.success(current)
            }

            val fetched = fetchFromPrimaryOrFallback()
            context.fxDataStore.edit { prefs ->
                prefs[keyRatesJson] = serializeRates(fetched.ratesFromKes)
                prefs[keyLastUpdated] = fetched.lastUpdatedMs
                prefs[keySource] = fetched.sourceLabel
            }
            Result.success(fetched)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("FxRateRepository", "Failed to refresh live FX rates: ${e.message}")
            Result.failure(e)
        }
    }

    private suspend fun fetchFromPrimaryOrFallback(): FxRatesSnapshot {
        val now = System.currentTimeMillis()
        try {
            val resp = openErService.getOpenExchangeRates()
            val rates = resp.rates
            if (rates != null && rates["USD"] != null) {
                val filtered = mapOf(
                    "KES" to 1.0,
                    "USD" to (rates["USD"] ?: StrideCurrency.USD.fallbackRateFromKes),
                    "GBP" to (rates["GBP"] ?: StrideCurrency.GBP.fallbackRateFromKes),
                    "JPY" to (rates["JPY"] ?: StrideCurrency.JPY.fallbackRateFromKes),
                    "ZAR" to (rates["ZAR"] ?: StrideCurrency.ZAR.fallbackRateFromKes)
                )
                return FxRatesSnapshot(
                    ratesFromKes = filtered,
                    lastUpdatedMs = now,
                    sourceLabel = "Live Market FX"
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("FxRateRepository", "Primary FX endpoint failed, trying Frankfurter: ${e.message}")
        }

        val items = frankfurterService.getFrankfurterRates()
        val map = mutableMapOf("KES" to 1.0)
        items.forEach { item ->
            val q = item.quote
            val r = item.rate
            if (q != null && r != null && r > 0.0) {
                map[q] = r
            }
        }
        StrideCurrency.entries.forEach { cur ->
            if (!map.containsKey(cur.code)) {
                map[cur.code] = cur.fallbackRateFromKes
            }
        }
        return FxRatesSnapshot(
            ratesFromKes = map,
            lastUpdatedMs = now,
            sourceLabel = "Live ECB/CBK FX"
        )
    }

    private fun serializeRates(map: Map<String, Double>): String =
        StrideCurrency.entries.joinToString(",") { "${it.code}:${map[it.code] ?: it.fallbackRateFromKes}" }

    private fun parseRatesString(raw: String?): Map<String, Double> {
        val defaults = StrideCurrency.entries.associate { it.code to it.fallbackRateFromKes }.toMutableMap()
        if (raw.isNullOrBlank()) return defaults
        raw.split(",").forEach { pair ->
            val parts = pair.split(":")
            if (parts.size == 2) {
                val v = parts[1].toDoubleOrNull()
                if (v != null && v > 0.0) defaults[parts[0]] = v
            }
        }
        return defaults
    }
}

object CurrencyFormatter {
    fun convertFromKesCents(
        kesCents: Long,
        currency: StrideCurrency,
        ratesFromKes: Map<String, Double>
    ): Double {
        val kesMajor = kesCents / 100.0
        val rate = ratesFromKes[currency.code] ?: currency.fallbackRateFromKes
        return kesMajor * rate
    }

    fun convertMajorToKesCents(
        amountInDisplayCurrency: Double,
        currency: StrideCurrency,
        ratesFromKes: Map<String, Double>
    ): Long {
        val rate = ratesFromKes[currency.code] ?: currency.fallbackRateFromKes
        val kesMajor = if (rate <= 0.0) amountInDisplayCurrency else amountInDisplayCurrency / rate
        return (kesMajor * 100.0).roundToLong()
    }

    fun format(
        kesCents: Long,
        currency: StrideCurrency,
        ratesFromKes: Map<String, Double>,
        hidden: Boolean = false,
        compact: Boolean = false
    ): String {
        if (hidden) return "${currency.symbol} ••••••"
        val value = convertFromKesCents(kesCents, currency, ratesFromKes)
        val sign = if (value < 0) "-" else ""
        val absVal = abs(value)
        val prefix = if (currency == StrideCurrency.KES || currency == StrideCurrency.ZAR) {
            "${currency.symbol} "
        } else {
            currency.symbol
        }

        if (compact) {
            return when {
                absVal >= 1_000_000.0 -> String.format(Locale.US, "%s%s%.2fM", sign, prefix, absVal / 1_000_000.0)
                absVal >= 1_000.0 -> String.format(Locale.US, "%s%s%.1fK", sign, prefix, absVal / 1_000.0)
                else -> formatStandard(sign, prefix, absVal, currency)
            }
        }
        return formatStandard(sign, prefix, absVal, currency)
    }

    private fun formatStandard(
        sign: String,
        prefix: String,
        absVal: Double,
        currency: StrideCurrency
    ): String {
        val nf = NumberFormat.getNumberInstance(Locale.US).apply {
            maximumFractionDigits = if (currency == StrideCurrency.KES || currency == StrideCurrency.JPY) 0 else 2
            minimumFractionDigits = if (currency == StrideCurrency.KES || currency == StrideCurrency.JPY || absVal % 1.0 == 0.0) 0 else 2
        }
        return "$sign$prefix${nf.format(absVal)}"
    }
}
