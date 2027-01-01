package dev.supergooey.materialglass.diet

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** A packaged product looked up from OpenFoodFacts (reconciled through Atwater math). */
data class BarcodeProduct(
    val barcode: String,
    val name: String,
    val brand: String,
    val servingGrams: Float,
    val kcal100: Float,
    val p100: Float,
    val c100: Float,
    val f100: Float,
    val adjusted: Boolean,
)

object OpenFoodFactsClient {
    suspend fun lookup(rawCode: String): BarcodeProduct = withContext(Dispatchers.IO) {
        val code = rawCode.filter { it.isDigit() }
        if (code.length < 6) throw GeminiException("Geçerli bir barkod numarası girin (en az 6 rakam).")
        val url = URL("https://world.openfoodfacts.org/api/v2/product/$code.json?fields=product_name,product_name_tr,brands,serving_quantity,nutriments")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 12_000
            readTimeout = 15_000
            setRequestProperty("User-Agent", "NourishAndroid/2.2 (contact: nourish-app)")
        }
        try {
            val http = conn.responseCode
            val text = (if (http in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (http == 404) throw GeminiException("Ürün OpenFoodFacts veritabanında bulunamadı ($code).")
            if (http !in 200..299) throw GeminiException("Barkod sorgusu başarısız (HTTP $http).")
            val root = JSONObject(text)
            if (root.optInt("status", 0) != 1) {
                throw GeminiException("Ürün bulunamadı ($code). Sesli/yazılı eklemeyi deneyebilirsin.")
            }
            val p = root.optJSONObject("product") ?: throw GeminiException("Ürün bilgisi boş geldi.")
            val name = p.optString("product_name_tr").ifBlank { p.optString("product_name") }.ifBlank { "Ürün $code" }
            val brand = p.optString("brands").split(",").firstOrNull()?.trim().orEmpty()
            val n = p.optJSONObject("nutriments") ?: JSONObject()

            val kcal = n.optDouble("energy-kcal_100g", Double.NaN).takeIf { !it.isNaN() }
                ?: (n.optDouble("energy_100g", 0.0) / 4.184)
            val prot = n.optDouble("proteins_100g", 0.0).coerceAtLeast(0.0)
            val carb = n.optDouble("carbohydrates_100g", 0.0).coerceAtLeast(0.0)
            val fat = n.optDouble("fat_100g", 0.0).coerceAtLeast(0.0)

            val (reconciled, adj) = Nutrition.reconcile(
                kcal.toFloat(), prot.toFloat(), carb.toFloat(), fat.toFloat(),
                trustLabelKcal = true,
            )
            val serving = p.optDouble("serving_quantity", 100.0).toFloat().let {
                if (it in 5f..1000f) it else 100f
            }
            BarcodeProduct(
                barcode = code,
                name = if (brand.isNotBlank() && !name.contains(brand, true)) "$brand $name" else name,
                brand = brand,
                servingGrams = serving,
                kcal100 = reconciled[0],
                p100 = reconciled[1],
                c100 = reconciled[2],
                f100 = reconciled[3],
                adjusted = adj,
            )
        } catch (e: GeminiException) {
            throw e
        } catch (_: Exception) {
            throw GeminiException("Barkod sorgusunda bağlantı hatası oluştu.")
        } finally {
            conn.disconnect()
        }
    }
}
