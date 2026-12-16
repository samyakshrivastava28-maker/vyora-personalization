package com.prismstudio.personalization.core.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class CryptoPriceItem(
    val symbol: String,
    val priceUsd: Double,
    val change24h: Double,
)

data class PublicWidgetFeeds(
    val cryptoItems: List<CryptoPriceItem> = emptyList(),
    val dailyQuote: String = "Design with light, build with precision.",
    val quoteSource: String = "AdviceSlip.com",
    val cryptoSource: String = "CoinGecko",
)

/**
 * Free, zero-key public API client for Crypto Ticker (CoinGecko) and Daily Focus Quote (AdviceSlip).
 * Caches responses in-memory for 15 minutes with graceful offline fallbacks.
 */
class PublicFeedClient(
    private val cryptoBaseUrl: String = "https://api.coingecko.com",
    private val quoteBaseUrl: String = "https://api.adviceslip.com",
) {
    private val http = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    @Volatile
    private var cachedFeeds: PublicWidgetFeeds? = null

    @Volatile
    private var cachedAtMs: Long = 0L

    suspend fun getFeeds(forceRefresh: Boolean = false): PublicWidgetFeeds = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val existing = cachedFeeds
        if (!forceRefresh && existing != null && (now - cachedAtMs) < 15 * 60_000L) {
            return@withContext existing
        }

        val crypto = runCatching { fetchCrypto() }.getOrElse {
            existing?.cryptoItems ?: listOf(
                CryptoPriceItem("BTC", 94250.0, 2.4),
                CryptoPriceItem("ETH", 3420.0, 1.8),
                CryptoPriceItem("SOL", 198.5, 4.1),
            )
        }
        val quote = runCatching { fetchQuote() }.getOrElse {
            existing?.dailyQuote ?: "Simplicity is the ultimate sophistication."
        }

        PublicWidgetFeeds(
            cryptoItems = crypto,
            dailyQuote = quote,
        ).also {
            cachedFeeds = it
            cachedAtMs = now
        }
    }

    private fun fetchCrypto(): List<CryptoPriceItem> {
        val req = Request.Builder()
            .url("$cryptoBaseUrl/api/v3/simple/price?ids=bitcoin,ethereum,solana&vs_currencies=usd&include_24hr_change=true")
            .header("User-Agent", "VYORA-Android/1.0")
            .build()
        http.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("HTTP ${resp.code}")
            val json = JSONObject(resp.body?.string().orEmpty())
            val out = mutableListOf<CryptoPriceItem>()
            listOf("bitcoin" to "BTC", "ethereum" to "ETH", "solana" to "SOL").forEach { (id, sym) ->
                if (json.has(id)) {
                    val obj = json.getJSONObject(id)
                    out += CryptoPriceItem(
                        symbol = sym,
                        priceUsd = obj.optDouble("usd", 0.0),
                        change24h = obj.optDouble("usd_24h_change", 0.0),
                    )
                }
            }
            return out
        }
    }

    private fun fetchQuote(): String {
        val req = Request.Builder()
            .url("$quoteBaseUrl/advice")
            .header("User-Agent", "VYORA-Android/1.0")
            .build()
        http.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("HTTP ${resp.code}")
            val json = JSONObject(resp.body?.string().orEmpty())
            return json.getJSONObject("slip").optString("advice", "Stay curious.")
        }
    }
}
