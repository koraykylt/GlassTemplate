package dev.supergooey.materialglass.diet

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import kotlin.math.roundToInt
import kotlin.random.Random

enum class Meal(val label: String, val emoji: String) {
    Breakfast("Kahvaltı", "🍳"), Lunch("Öğle", "🥗"), Dinner("Akşam", "🍝"), Snack("Ara Öğün", "🍎");

    companion object {
        /** The meal that fits the hour, to preselect when adding. */
        fun forNow(hour: Int = java.time.LocalTime.now().hour) = when (hour) {
            in 4..10 -> Breakfast
            in 11..15 -> Lunch
            in 16..21 -> Dinner
            else -> Snack
        }
    }
}

/** A food with its nutrition per 100 g, so any portion in grams is exact arithmetic. */
data class Food(
    val name: String,
    val emoji: String,
    val servingLabel: String,
    val servingGrams: Float,
    val kcal100: Float,
    val p100: Float,
    val c100: Float,
    val f100: Float,
    val unitLabel: String? = null,
    val unitGrams: Float = servingGrams,
    val defaultCount: Float = 1f,
    val countable: Boolean = false,
    val supportsFat: Boolean = false,
    val aliases: String = "",
    val mealHint: Meal? = null,
)

/** Quick cooking fats & sides offered inside the ingredient editor. */
data class ExtraOption(
    val id: String,
    val label: String,
    val emoji: String,
    val unit: String,
    val steps: List<Float>,
    val kcal100: Float,
    val p100: Float,
    val c100: Float,
    val f100: Float,
)

val CookingExtras = listOf(
    ExtraOption("olive_oil", "Zeytinyağı", "🫒", "g", listOf(0f, 5f, 10f, 15f), 884f, 0f, 0f, 100f),
    ExtraOption("butter", "Tereyağı", "🧈", "g", listOf(0f, 5f, 10f, 15f), 717f, 0.9f, 0.1f, 81f),
    ExtraOption("bread", "Ekmek", "🍞", "dilim (30 g)", listOf(0f, 1f, 2f), 265f, 9f, 49f, 3.2f),
)

/** One diary line: totals are for the whole portion and kept as floats; rounding happens only when shown. */
data class Entry(
    val id: Long, val day: Long, val meal: Meal, val name: String, val emoji: String, val grams: Float,
    val kcal: Float, val p: Float, val c: Float, val f: Float, val source: String = "db",
    val recipeNote: String = "",
)

/** A serving's label values, turned into per-100 g. */
private fun food(
    name: String,
    emoji: String,
    label: String,
    grams: Float,
    kcal: Int,
    p: Float,
    c: Float,
    f: Float,
    unitLabel: String? = null,
    unitGrams: Float = grams,
    defaultCount: Float = 1f,
    countable: Boolean = false,
    supportsFat: Boolean = false,
    aliases: String = "",
    mealHint: Meal? = null,
): Food {
    val k = 100f / grams
    return Food(
        name, emoji, label, grams, kcal * k, p * k, c * k, f * k,
        unitLabel, unitGrams, defaultCount, countable, supportsFat, aliases, mealHint,
    )
}

val FoodDb = listOf(
    // --- Kahvaltı ---
    food("Yumurta", "🍳", "1 adet", 55f, 78, 6.9f, 0.6f, 5.2f, unitLabel = "yumurta", unitGrams = 55f, defaultCount = 2f, countable = true, supportsFat = true, aliases = "egg yumurta boiled fried sahanda omlet haşlanmış", mealHint = Meal.Breakfast),
    food("Menemen", "🍅", "1 kase", 250f, 240, 12f, 11f, 16f, supportsFat = true, aliases = "menemen egg tomato turkish breakfast", mealHint = Meal.Breakfast),
    food("Beyaz peynir", "🧀", "1 dilim", 30f, 79, 5.1f, 0.8f, 6.2f, unitLabel = "dilim", unitGrams = 30f, defaultCount = 2f, countable = true, aliases = "feta cheese beyaz peynir kahvalti", mealHint = Meal.Breakfast),
    food("Kaşar peyniri", "🧀", "1 dilim", 25f, 88, 6.3f, 0.5f, 6.8f, unitLabel = "dilim", unitGrams = 25f, defaultCount = 2f, countable = true, aliases = "kasar kashar cheese cheddar", mealHint = Meal.Breakfast),
    food("Simit", "🥯", "1 adet", 100f, 320, 9.5f, 56f, 6.5f, unitLabel = "simit", unitGrams = 100f, countable = true, aliases = "simit sesame bagel gevrek", mealHint = Meal.Breakfast),
    food("Tam buğday ekmeği", "🍞", "1 dilim", 30f, 74, 3.0f, 13f, 1.0f, unitLabel = "dilim", unitGrams = 30f, defaultCount = 2f, countable = true, aliases = "tam bugday ekmek bread dilim whole wheat", mealHint = Meal.Breakfast),
    food("Beyaz ekmek (somun)", "🥖", "1 dilim", 30f, 80, 2.7f, 15f, 1.0f, unitLabel = "dilim", unitGrams = 30f, defaultCount = 2f, countable = true, aliases = "beyaz ekmek somun bread white", mealHint = Meal.Breakfast),
    food("Zeytin", "🫒", "5 adet", 20f, 29, 0.2f, 1.0f, 2.8f, unitLabel = "zeytin", unitGrams = 4f, defaultCount = 6f, countable = true, aliases = "zeytin olive siyah yesil", mealHint = Meal.Breakfast),
    food("Bal & kaymak", "🍯", "1 yemek kaşığı", 30f, 128, 0.6f, 13f, 8.2f, unitLabel = "kaşık", unitGrams = 30f, countable = true, aliases = "bal kaymak honey cream", mealHint = Meal.Breakfast),
    food("Sucuk (ızgara)", "🌭", "1 porsiyon", 50f, 165, 9.0f, 1.0f, 14f, unitLabel = "porsiyon", unitGrams = 50f, supportsFat = true, aliases = "sucuk sausage turkish", mealHint = Meal.Breakfast),
    food("Peynirli börek", "🥐", "1 parça", 120f, 330, 10f, 31f, 18f, unitLabel = "parça", unitGrams = 120f, countable = true, aliases = "borek pastry cheese su boregi", mealHint = Meal.Breakfast),
    food("Meyveli yulaf", "🥣", "1 kase", 240f, 310, 11f, 52f, 6f, aliases = "yulaf oatmeal porridge berries", mealHint = Meal.Breakfast),
    food("Süzme yoğurt", "🥛", "150 g", 150f, 145, 13f, 5.5f, 7.5f, aliases = "greek yogurt suzme yogurt", mealHint = Meal.Breakfast),
    food("Avokadolu tost", "🥑", "1 dilim", 100f, 280, 7f, 27f, 17f, unitLabel = "dilim", unitGrams = 100f, countable = true, aliases = "avokado tost avocado toast", mealHint = Meal.Breakfast),

    // --- Öğle & Akşam ---
    food("Mercimek çorbası", "🍲", "1 kase", 300f, 180, 9f, 26f, 4.5f, supportsFat = true, aliases = "lentil soup mercimek corba", mealHint = Meal.Lunch),
    food("Ezogelin çorbası", "🍲", "1 kase", 300f, 195, 8f, 29f, 5f, supportsFat = true, aliases = "ezogelin soup corba", mealHint = Meal.Lunch),
    food("Kuru fasulye", "🫘", "1 tabak", 250f, 290, 14f, 40f, 8f, supportsFat = true, aliases = "white bean stew kuru fasulye", mealHint = Meal.Dinner),
    food("Pirinç pilavı", "🍚", "1 su bardağı", 180f, 285, 4.5f, 48f, 8f, supportsFat = true, aliases = "rice pilaf pirinc pilavi", mealHint = Meal.Lunch),
    food("Bulgur pilavı", "🍚", "1 su bardağı", 180f, 240, 6.5f, 40f, 6f, supportsFat = true, aliases = "bulgur pilaf pilavi", mealHint = Meal.Lunch),
    food("Izgara köfte", "🍖", "1 köfte", 30f, 72, 5.5f, 2.0f, 4.6f, unitLabel = "köfte", unitGrams = 30f, defaultCount = 5f, countable = true, supportsFat = true, aliases = "kofte meatball grilled izgara", mealHint = Meal.Dinner),
    food("Tavuk şiş", "🍢", "1 şiş", 180f, 270, 42f, 2f, 10f, supportsFat = true, aliases = "chicken skewer tavuk sis", mealHint = Meal.Dinner),
    food("Izgara tavuk göğsü", "🍗", "1 parça", 150f, 248, 46f, 0f, 5.4f, unitLabel = "parça", unitGrams = 150f, countable = true, supportsFat = true, aliases = "tavuk gogsu izgara chicken breast", mealHint = Meal.Dinner),
    food("Lahmacun", "🫓", "1 adet", 120f, 290, 13f, 36f, 10f, unitLabel = "lahmacun", unitGrams = 120f, defaultCount = 2f, countable = true, aliases = "lahmacun flatbread mince", mealHint = Meal.Dinner),
    food("Kıymalı pide", "🥖", "1 porsiyon", 200f, 510, 22f, 56f, 21f, unitLabel = "porsiyon", unitGrams = 200f, countable = true, aliases = "pide minced meat kiymali kasarli", mealHint = Meal.Dinner),
    food("Mantı (yoğurtlu)", "🥟", "1 tabak", 280f, 430, 19f, 54f, 15f, aliases = "manti dumplings turkish yogurt", mealHint = Meal.Dinner),
    food("Karnıyarık", "🍆", "1 adet", 250f, 340, 16f, 18f, 23f, unitLabel = "adet", unitGrams = 250f, countable = true, aliases = "karniyarik stuffed eggplant patlican", mealHint = Meal.Dinner),
    food("İmam bayıldı", "🍆", "1 adet", 240f, 260, 4f, 22f, 17f, unitLabel = "adet", unitGrams = 240f, countable = true, aliases = "imam bayildi zeytinyagli eggplant", mealHint = Meal.Dinner),
    food("Zeytinyağlı taze fasulye", "🫛", "1 tabak", 220f, 165, 4f, 16f, 9f, supportsFat = true, aliases = "green beans olive oil taze fasulye", mealHint = Meal.Lunch),
    food("Çoban salata", "🥗", "1 kase", 250f, 95, 2.5f, 12f, 4.5f, supportsFat = true, aliases = "coban shepherd salad salata", mealHint = Meal.Lunch),
    food("Cacık", "🥒", "1 kase", 200f, 100, 5.5f, 6.5f, 5.5f, aliases = "cacik yogurt cucumber tzatziki", mealHint = Meal.Lunch),
    food("Kısır", "🥗", "1 kase", 180f, 280, 6f, 42f, 10f, aliases = "kisir bulgur salad", mealHint = Meal.Lunch),
    food("Humus", "🥙", "100 g", 100f, 220, 7.5f, 18f, 13f, aliases = "humus hummus chickpea nohut", mealHint = Meal.Lunch),
    food("Somon fileto", "🐟", "1 fileto", 150f, 310, 34f, 0f, 19f, unitLabel = "fileto", unitGrams = 150f, countable = true, supportsFat = true, aliases = "salmon somon fish balik", mealHint = Meal.Dinner),
    food("Tavuklu salata", "🥗", "1 tabak", 300f, 420, 38f, 18f, 22f, supportsFat = true, aliases = "tavuklu salata chicken salad", mealHint = Meal.Lunch),
    food("Domates soslu makarna", "🍝", "1 tabak", 300f, 480, 15f, 85f, 9f, supportsFat = true, aliases = "makarna pasta tomato sauce", mealHint = Meal.Dinner),
    food("Suşi rulo", "🍣", "6 parça", 180f, 300, 12f, 48f, 6f, unitLabel = "parça", unitGrams = 30f, defaultCount = 6f, countable = true, aliases = "sushi suşi", mealHint = Meal.Lunch),
    food("Margarita pizza", "🍕", "1 dilim", 110f, 270, 11f, 33f, 10f, unitLabel = "dilim", unitGrams = 110f, defaultCount = 2f, countable = true, aliases = "pizza dilim margherita", mealHint = Meal.Dinner),
    food("Cheeseburger", "🍔", "1 adet", 200f, 520, 28f, 40f, 28f, unitLabel = "adet", unitGrams = 200f, countable = true, aliases = "burger cheeseburger", mealHint = Meal.Dinner),
    food("Tatlı patates", "🍠", "1 orta boy", 130f, 115, 2f, 27f, 0.2f, unitLabel = "adet", unitGrams = 130f, countable = true, supportsFat = true, aliases = "tatli patates sweet potato", mealHint = Meal.Dinner),
    food("Haşlanmış brokoli", "🥦", "1 kase", 90f, 35, 3f, 6f, 0.4f, supportsFat = true, aliases = "brokoli broccoli", mealHint = Meal.Dinner),

    // --- İçecek & Ara Öğün ---
    food("Ayran", "🥛", "1 bardak", 200f, 74, 3.6f, 5.2f, 4.2f, unitLabel = "bardak", unitGrams = 200f, countable = true, aliases = "ayran yogurt drink", mealHint = Meal.Snack),
    food("Çay", "🍵", "1 bardak", 100f, 1, 0f, 0.2f, 0f, unitLabel = "bardak", unitGrams = 100f, countable = true, aliases = "cay tea turkish siyah", mealHint = Meal.Snack),
    food("Türk kahvesi (sade)", "☕", "1 fincan", 70f, 2, 0.1f, 0.3f, 0f, unitLabel = "fincan", unitGrams = 70f, countable = true, aliases = "turk kahvesi coffee sade", mealHint = Meal.Snack),
    food("Latte", "☕", "350 ml", 350f, 150, 8f, 13f, 6f, unitLabel = "bardak", unitGrams = 350f, countable = true, aliases = "latte kahve coffee", mealHint = Meal.Snack),
    food("Baklava", "🍯", "1 dilim", 45f, 195, 2.5f, 24f, 10f, unitLabel = "dilim", unitGrams = 45f, countable = true, aliases = "baklava fistikli dessert tatli", mealHint = Meal.Snack),
    food("Sütlaç", "🍮", "1 kase", 200f, 240, 6f, 42f, 5f, unitLabel = "kase", unitGrams = 200f, countable = true, aliases = "sutlac rice pudding tatli", mealHint = Meal.Snack),
    food("Sade yoğurt", "🥛", "1 kase", 200f, 122, 7f, 9.4f, 6.6f, aliases = "yogurt sade ev yogurdu", mealHint = Meal.Snack),
    food("Muz", "🍌", "1 orta boy", 118f, 105, 1.3f, 27f, 0.4f, unitLabel = "muz", unitGrams = 118f, countable = true, aliases = "muz banana", mealHint = Meal.Snack),
    food("Elma", "🍎", "1 orta boy", 182f, 95, 0.5f, 25f, 0.3f, unitLabel = "elma", unitGrams = 182f, countable = true, aliases = "elma apple", mealHint = Meal.Snack),
    food("Badem", "🌰", "1 avuç", 28f, 165, 6f, 6f, 14f, aliases = "badem almonds kuruyemis", mealHint = Meal.Snack),
    food("Fındık", "🌰", "1 avuç", 28f, 176, 4.2f, 4.7f, 17f, aliases = "findik hazelnuts kuruyemis", mealHint = Meal.Snack),
    food("Ceviz", "🌰", "1 avuç", 30f, 196, 4.6f, 4.1f, 19.6f, aliases = "ceviz walnuts kuruyemis", mealHint = Meal.Snack),
    food("Leblebi", "🟡", "30 g", 30f, 112, 6f, 18f, 1.8f, aliases = "leblebi roasted chickpea", mealHint = Meal.Snack),
    food("Protein shake", "🥤", "1 ölçek", 35f, 150, 25f, 6f, 3f, unitLabel = "ölçek", unitGrams = 35f, countable = true, aliases = "protein shake whey", mealHint = Meal.Snack),
    food("Bitter çikolata", "🍫", "3 kare", 30f, 170, 2f, 13f, 12f, aliases = "bitter cikolata dark chocolate", mealHint = Meal.Snack),
    food("Portakal suyu", "🍊", "250 ml", 250f, 110, 2f, 26f, 0.5f, unitLabel = "bardak", unitGrams = 250f, countable = true, aliases = "portakal suyu orange juice", mealHint = Meal.Snack),
)

val DietaryOptions = listOf(
    "Lactose intolerant",
    "Dairy-free",
    "Gluten-free",
    "Nut allergy",
    "Peanut allergy",
    "Egg allergy",
    "Fish / Seafood",
    "Sesame allergy",
    "Soy allergy",
    "Vegetarian",
)

fun dietaryLabel(key: String): String = when (key) {
    "Lactose intolerant" -> "Laktoz hassasiyeti"
    "Dairy-free" -> "Süt ürünsüz"
    "Gluten-free" -> "Glutensiz"
    "Nut allergy" -> "Kuruyemiş alerjisi"
    "Peanut allergy" -> "Yer fıstığı alerjisi"
    "Egg allergy" -> "Yumurta alerjisi"
    "Fish / Seafood" -> "Balık / Deniz ürünü"
    "Sesame allergy" -> "Susam alerjisi"
    "Soy allergy" -> "Soya alerjisi"
    "Vegetarian" -> "Vejetaryen"
    else -> key
}

val EquipmentOptions = listOf(
    "Bodyweight",
    "Dumbbells",
    "Barbell & rack",
    "Kettlebell",
    "Resistance bands",
    "Pull-up bar",
    "Bench",
    "Running / Walking",
    "Bike",
    "Full gym",
)

fun equipmentLabel(key: String): String = when (key) {
    "Bodyweight" -> "Vücut ağırlığı"
    "Dumbbells" -> "Dambıl"
    "Barbell & rack" -> "Halter & sehpa"
    "Kettlebell" -> "Kettlebell"
    "Resistance bands" -> "Direnç bandı"
    "Pull-up bar" -> "Barfiks demiri"
    "Bench" -> "Bench sehpası"
    "Running / Walking" -> "Koşu / Yürüyüş"
    "Bike" -> "Bisiklet"
    "Full gym" -> "Spor salonu"
    else -> key
}

data class WorkoutLog(
    val id: Long,
    val day: Long,
    val name: String,
    val minutes: Int,
    val setsReps: String = "",
    val kcalBurned: Int = 0,
    val emoji: String = "💪",
    val grossKcal: Int = kcalBurned,
    val met: Float = 0f,
    val volumeKg: Float = 0f,
)

val HealthConditionOptions = listOf(
    "İnsülin direnci",
    "Tiroid / Hipotiroid",
    "PCOS",
    "Reflü / Gastrit",
    "Demir eksikliği",
    "Yüksek kolesterol",
    "Hipertansiyon",
)

val SupplementOptions = listOf(
    "Kreatin",
    "D Vitamini",
    "B12",
    "Demir",
    "Magnezyum",
    "Omega-3",
    "Çinko",
)

data class CyclePhaseInfo(
    val dayOfCycle: Int,
    val phaseName: String,
    val emoji: String,
    val tip: String,
    val extraKcalHint: Int,
    val waterRetentionLikely: Boolean,
)

data class HungerRescue(
    val name: String,
    val emoji: String,
    val grams: Float,
    val kcal: Float,
    val p: Float,
    val c: Float,
    val f: Float,
    val note: String,
    val ingredients: String = "",
    val recipe: String = "",
    val tags: String = "",
)

val HungerRescueFoods = listOf(
    HungerRescue(
        "Maden suyu & limon", "🫧", 200f, 3f, 0f, 0.9f, 0f, "Sıfıra yakın kalori, mide hacmini doldurur",
        ingredients = "1 şişe sade maden suyu (200 ml) · ¼ limon suyu (≈10 ml) · birkaç buz",
        recipe = "Soğuk maden suyuna limon sık, yavaş yudumla.",
        tags = "",
    ),
    HungerRescue(
        "Bitki çayı (rezene/yeşil çay)", "🍵", 250f, 2f, 0f, 0.4f, 0f, "Sıcak içecek açlık hissini bastırır",
        ingredients = "1 poşet rezene/yeşil çay · 1 kupa sıcak su (250 ml) · isteğe bağlı tarçın",
        recipe = "3–4 dk demle, şekersiz iç. Tarçın tatlı isteğini de azaltır.",
        tags = "",
    ),
    HungerRescue(
        "Salatalık & domates tabağı", "🥒", 250f, 41f, 2.0f, 9.4f, 0.4f, "Yüksek su ve hacim, çok düşük kalori",
        ingredients = "1 orta salatalık (120 g) · 1 orta domates (130 g) · limon, tuz, nane",
        recipe = "İri doğrayıp limon ve kuru nane ile karıştır. (Yağ eklersen: +44 kcal/tatlı kaşığı.)",
        tags = "",
    ),
    HungerRescue(
        "Ayran (1 bardak)", "🥛", 200f, 74f, 3.6f, 5.2f, 4.2f, "Hem sıvı hem protein desteği",
        ingredients = "1 su bardağı hazır/ev ayranı (200 ml) · bir tutam tuz veya nane",
        recipe = "Soğuk olarak nane ekleyip içebilirsin; tuzlu isteği bastırır.",
        tags = "lactose dairy",
    ),
    HungerRescue(
        "Haşlanmış yumurta (1 adet)", "🍳", 55f, 78f, 6.9f, 0.6f, 5.2f, "Uzun süre tok tutar",
        ingredients = "1 orta boy yumurta (55 g) · tuz, karabiber veya pul biber",
        recipe = "Kaynayan suda 7–9 dk haşla, soğuk sudan geçirip baharatla tüket.",
        tags = "egg",
    ),
    HungerRescue(
        "Lor peyniri + salatalık", "🧀", 180f, 88f, 10.2f, 4.1f, 2.8f, "Hafif ve yüksek proteinli",
        ingredients = "3 yemek kaşığı lor peyniri (60 g) · 1 orta salatalık (120 g) · pul biber, nane",
        recipe = "Salatalığı dilimle, üzerine baharatlı loru ekleyip atıştır.",
        tags = "lactose dairy",
    ),
    HungerRescue(
        "Çoban salata (yağsız)", "🥗", 260f, 55f, 2.4f, 11.2f, 0.5f, "Yüksek hacimli kurtarıcı",
        ingredients = "1 orta domates (120 g) · 1 küçük salatalık (90 g) · ½ yeşil biber (25 g) · ¼ soğan (25 g) · limon",
        recipe = "Hepsini küçük doğra, bol limon ve sumakla karıştır. (Yağsız olduğu için 55 kcal.)",
        tags = "",
    ),
    HungerRescue(
        "Sade yoğurt (1 küçük kase)", "🥣", 150f, 92f, 5.3f, 7.0f, 5.0f, "Kremamsı ve tok tutucu",
        ingredients = "4–5 yemek kaşığı sade yoğurt (150 g) · yarım çay kaşığı tarçın veya nane",
        recipe = "Tatlı isteği varsa tarçın, tuzlu isteği varsa nane/pul biberle karıştırıp ye.",
        tags = "lactose dairy",
    ),
)

val BodyZoneOptions = listOf(
    "Omuz",
    "Göğüs",
    "Sırt",
    "Kol",
    "Göbek / Karın",
    "Bel",
    "Kalça",
    "Bacak",
)

val BodyGoalOptions = listOf(
    "İnceltme",
    "Yağ yakma",
    "Sıkılaşma",
    "Kas kazanımı / Genişletme",
)

/** Quick rule-based check so AddScreen warns when a food conflicts with saved allergies/intolerances. */
fun foodAllergenWarnings(food: Food, restrictions: Set<String>): List<String> {
    if (restrictions.isEmpty()) return emptyList()
    val hay = (food.name + " " + food.aliases).lowercase()
    val hits = mutableListOf<String>()
    fun hasAny(vararg words: String) = words.any { hay.contains(it) }

    if (("Lactose intolerant" in restrictions || "Dairy-free" in restrictions) &&
        hasAny("peynir", "cheese", "feta", "kasar", "kaşar", "yogurt", "yoğurt", "ayran", "sut", "süt", "kaymak", "latte", "cacik", "cacık", "borek", "börek", "manti", "mantı", "pizza", "cheeseburger")
    ) hits += if ("Dairy-free" in restrictions) "süt ürünü" else "laktoz"

    if ("Gluten-free" in restrictions &&
        hasAny("bread", "ekmek", "simit", "borek", "börek", "lahmacun", "pide", "manti", "mantı", "pasta", "makarna", "pizza", "burger", "baklava", "bulgur", "kisir", "kısır", "toast", "tost")
    ) hits += "gluten"

    if ("Nut allergy" in restrictions &&
        hasAny("almond", "badem", "hazelnut", "findik", "fındık", "walnut", "ceviz", "baklava", "fistik", "fıstık")
    ) hits += "kuruyemiş"

    if ("Peanut allergy" in restrictions && hasAny("peanut", "yer fistigi", "yer fıstığı")) hits += "yer fıstığı"

    if ("Egg allergy" in restrictions && hasAny("egg", "yumurta", "menemen", "omlet", "sahanda")) hits += "yumurta"

    if ("Fish / Seafood" in restrictions && hasAny("salmon", "somon", "fish", "balik", "balık", "sushi", "hamsi")) hits += "balık"

    if ("Sesame allergy" in restrictions && hasAny("simit", "humus", "hummus", "tahin", "sesame", "susam")) hits += "susam"

    if ("Vegetarian" in restrictions &&
        hasAny("chicken", "tavuk", "kofte", "köfte", "sucuk", "lahmacun", "pide", "manti", "mantı", "karniyarik", "karnıyarık", "burger", "salmon", "somon", "sushi", "fish", "balik")
    ) hits += "et/balık"

    return hits.distinct()
}

data class FavoriteFood(
    val name: String,
    val emoji: String,
    val grams: Float,
    val kcal: Float,
    val p: Float,
    val c: Float,
    val f: Float,
)

data class CustomFood(
    val id: Long,
    val name: String,
    val emoji: String,
    val servingGrams: Float,
    val kcal: Float,
    val p: Float,
    val c: Float,
    val f: Float,
)

data class ExercisePr(
    val bestVolumeKg: Float,
    val lastSetsReps: String,
    val sessionCount: Int,
)

/** Diary, profile and settings: in memory, saved to SharedPreferences on every change. */
class DietStore(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences("nourish", Context.MODE_PRIVATE)

    val entries = mutableStateListOf<Entry>()
    val workouts = mutableStateListOf<WorkoutLog>()
    val favorites = mutableStateListOf<FavoriteFood>()
    val customFoods = mutableStateListOf<CustomFood>()
    val water = mutableStateMapOf<Long, Int>()
    val weights = mutableStateMapOf<Long, Float>()
    val creatineDays = mutableStateMapOf<Long, Boolean>()
    val caffeineCups = mutableStateMapOf<Long, Int>()
    var profile by mutableStateOf(Profile())
    var profileSet by mutableStateOf(false)
    var waterGoal by mutableIntStateOf(8)
    var eatBackExercise by mutableStateOf(false)
    /** Percentage (50 / 75 / 100) of net exercise burn added to daily kcal goal when eatBackExercise is enabled. */
    var exerciseCompensationPct by mutableIntStateOf(75)
    /** Typical training window passed to AI Coach for carb/protein timing advice. */
    var workoutTimeHint by mutableStateOf("Esnek")
    /** Permanent user notes injected into AI Coach context (e.g. ingredient swaps). */
    var coachMemory by mutableStateOf("")
    /** Free-text goal & timeframe wish shared between Onboarding and AI Goal Planner. */
    var goalWish by mutableStateOf("")
    /** Summary of the last applied AI Goal Plan (including body zone strategy) injected into AI Coach context. */
    var activePlanSummary by mutableStateOf("")
    /** User-selected target timeframe in months (1, 2, 3, 6, 12) persisted across tabs & restarts. */
    var goalMonths by mutableIntStateOf(3)
    /** Serialized full GoalPlan JSON (includes personalized diet menu, workout plan & body zone plan). */
    var activePlanJson by mutableStateOf("")
    /** Per-day serialized DailyMealPlan JSON shown directly on the Today home screen. */
    val dailyMenus = mutableStateMapOf<Long, String>()
    var dailyMenuLoading by mutableStateOf(false)
    var dailyMenuError by mutableStateOf<String?>(null)

    fun dailyMenuOf(day: Long = selectedDay): DailyMealPlan? =
        dailyMenus[day]?.let { DailyMealPlan.fromJson(it) }

    /** Short-lived Undo buffers for accidental deletions. */
    var lastDeletedEntry by mutableStateOf<Entry?>(null)
    var lastDeletedWorkout by mutableStateOf<WorkoutLog?>(null)

    /** Currently viewed day on the Today tab (defaults to today). */
    var selectedDay by mutableStateOf(LocalDate.now().toEpochDay())

    /** Personalization & Onboarding wizard (v2.9). */
    var userName by mutableStateOf("")
    var onboardingDone by mutableStateOf(false)
    var healthConditions by mutableStateOf(setOf<String>())
    var healthNotes by mutableStateOf("")
    var supplements by mutableStateOf(setOf("Kreatin"))
    val supplementDays = mutableStateMapOf<String, Boolean>()

    /** Optional menstrual cycle tracking (informational + gentle flexibility, never overwrites base formula). */
    var cycleEnabled by mutableStateOf(false)
    var lastPeriodStartDay by mutableStateOf(0L)
    var cycleLengthDays by mutableIntStateOf(28)

    /** Body silhouette focus areas: zone name -> goal label. */
    val bodyFocus = mutableStateMapOf<String, String>()

    fun setBodyFocus(zone: String, goal: String?) {
        if (goal.isNullOrBlank()) bodyFocus.remove(zone) else bodyFocus[zone] = goal
        save()
    }

    /** Food allergies, intolerances & diet style. */
    var allergies by mutableStateOf(setOf<String>())
    var likedFoods by mutableStateOf("")
    var dislikedFoods by mutableStateOf("")
    /** Available sports equipment for AI workout & set/rep suggestions. */
    var equipment by mutableStateOf(setOf("Bodyweight"))

    /** Notification reminders & motivation settings. */
    var mealReminders by mutableStateOf(false)
    var waterReminders by mutableStateOf(false)
    var motivationReminders by mutableStateOf(false)
    var motivationHour by mutableIntStateOf(20)

    /** -1 = Material You (wallpaper), -2 = custom HSL sliders; otherwise an index into the fixed accents. */
    var seedIndex by mutableIntStateOf(-1)
    /** 0 = follow the system, 1 = light, 2 = dark. */
    var themeMode by mutableIntStateOf(0)
    var customHue by mutableStateOf(155f)
    var customSat by mutableStateOf(0.62f)
    /** 0 = TonalSpot, 1 = Vibrant, 2 = Expressive, 3 = Neutral */
    var paletteStyleIndex by mutableIntStateOf(0)

    var apiKey by mutableStateOf("")
    var model by mutableStateOf("gemini-3.5-flash-lite")
    /** 0 = Hybrid (Cloud with Gemini Nano offline/fallback), 1 = On-device Nano, 2 = Cloud only. */
    var aiMode by mutableIntStateOf(0)

    val targets: Targets get() = Nutrition.targets(profile)
    val today: Long get() = LocalDate.now().toEpochDay()

    fun toggleHealthCondition(item: String) {
        healthConditions = if (item in healthConditions) healthConditions - item else healthConditions + item
        save()
    }

    fun toggleSupplementOption(item: String) {
        supplements = if (item in supplements) supplements - item else supplements + item
        save()
    }

    fun hasSupplement(name: String, day: Long = selectedDay): Boolean =
        if (name == "Kreatin") hasCreatine(day) else supplementDays["$day:$name"] == true

    fun toggleSupplement(name: String, day: Long = selectedDay) {
        if (name == "Kreatin") toggleCreatine(day)
        else {
            val k = "$day:$name"
            supplementDays[k] = !(supplementDays[k] ?: false)
            save()
        }
    }

    fun cyclePhaseInfo(day: Long = selectedDay): CyclePhaseInfo? {
        if (profile.sex != Sex.Female || !cycleEnabled || lastPeriodStartDay <= 0L) return null
        val len = cycleLengthDays.coerceIn(21, 40)
        val rawDiff = day - lastPeriodStartDay
        val d = (((rawDiff % len) + len) % len).toInt() + 1
        return when {
            d <= 5 -> CyclePhaseInfo(
                dayOfCycle = d,
                phaseName = "Regl dönemi",
                emoji = "🩸",
                tip = "Ödem kaynaklı +0.5–1.5 kg normaldir. Sıcak/demir & magnezyum ağırlıklı öğünler ve hafif yürüyüş/pilates iyi gelir.",
                extraKcalHint = if (d <= 2) 120 else 0,
                waterRetentionLikely = true,
            )
            d <= 13 -> CyclePhaseInfo(
                dayOfCycle = d,
                phaseName = "Foliküler faz",
                emoji = "🌱",
                tip = "Enerjin ve toparlanma kapasiten yüksektir; direnç antrenmanları ve düzenli kalori hedefi için ideal dönem.",
                extraKcalHint = 0,
                waterRetentionLikely = false,
            )
            d <= 16 -> CyclePhaseInfo(
                dayOfCycle = d,
                phaseName = "Yumurtlama",
                emoji = "✨",
                tip = "Enerji zirvededir. Yeterli protein ve su ile tempoyu koruyabilirsin.",
                extraKcalHint = 0,
                waterRetentionLikely = false,
            )
            else -> CyclePhaseInfo(
                dayOfCycle = d,
                phaseName = "Luteal faz (regl öncesi)",
                emoji = "🌙",
                tip = "İştah ve su tutumu artabilir (+0.5–1.5 kg ödem). Kompleks karbonhidrat, magnezyum ve +120 kcal esneklik rahatlatır.",
                extraKcalHint = 120,
                waterRetentionLikely = true,
            )
        }
    }

    fun effectiveTargetKcal(day: Long = selectedDay): Int {
        val bonus = if (eatBackExercise) (burnedKcal(day) * exerciseCompensationPct / 100f).roundToInt() else 0
        return targets.kcal + bonus
    }

    init {
        val raw = prefs.getString("entries2", null)
        loadSettings()
        if (raw == null) save() else load(raw)
    }

    /** Clears all logged meals, water, weights, and workouts while keeping profile, preferences & API key. */
    fun clearHistory() {
        entries.clear()
        workouts.clear()
        water.clear()
        weights.clear()
        creatineDays.clear()
        caffeineCups.clear()
        lastDeletedEntry = null
        lastDeletedWorkout = null
        save()
    }

    fun addWorkout(
        name: String,
        minutes: Int,
        setsReps: String = "",
        kcalBurned: Int = 0,
        emoji: String = "💪",
        grossKcal: Int = kcalBurned,
        met: Float = 0f,
        volumeKg: Float = 0f,
    ) {
        workouts.add(
            0,
            WorkoutLog(
                System.nanoTime(), today, name.trim(), minutes.coerceAtLeast(1), setsReps.trim(),
                kcalBurned.coerceAtLeast(0), emoji, grossKcal.coerceAtLeast(0), met, volumeKg.coerceAtLeast(0f),
            ),
        )
        save()
    }

    fun removeWorkout(id: Long) {
        lastDeletedWorkout = workouts.firstOrNull { it.id == id }
        workouts.removeAll { it.id == id }
        save()
    }

    fun undoRemoveWorkout() {
        lastDeletedWorkout?.let { workouts.add(0, it); lastDeletedWorkout = null; save() }
    }

    fun exerciseStats(name: String): ExercisePr? {
        val matches = workouts.filter { it.name.equals(name, ignoreCase = true) }
        if (matches.isEmpty()) return null
        return ExercisePr(
            bestVolumeKg = matches.maxOf { it.volumeKg },
            lastSetsReps = matches.firstOrNull { it.setsReps.isNotBlank() }?.setsReps.orEmpty(),
            sessionCount = matches.size,
        )
    }

    fun hasCreatine(day: Long = selectedDay) = creatineDays[day] == true
    fun toggleCreatine(day: Long = selectedDay) { creatineDays[day] = !hasCreatine(day); save() }
    fun caffeine(day: Long = selectedDay) = caffeineCups[day] ?: 0
    fun addCaffeine(delta: Int, day: Long = selectedDay) { caffeineCups[day] = (caffeine(day) + delta).coerceIn(0, 12); save() }

    fun addCustomFood(name: String, emoji: String, grams: Float, kcal: Float, p: Float, c: Float, f: Float) {
        val (rec, _) = Nutrition.reconcile(
            kcal * 100f / grams.coerceAtLeast(1f),
            p * 100f / grams.coerceAtLeast(1f),
            c * 100f / grams.coerceAtLeast(1f),
            f * 100f / grams.coerceAtLeast(1f),
            trustLabelKcal = true,
        )
        val k = grams.coerceAtLeast(1f) / 100f
        customFoods.add(0, CustomFood(System.nanoTime(), name.trim(), emoji.ifBlank { "🍽️" }, grams.coerceAtLeast(1f), rec[0] * k, rec[1] * k, rec[2] * k, rec[3] * k))
        save()
    }

    fun removeCustomFood(id: Long) {
        customFoods.removeAll { it.id == id }
        save()
    }

    /** Completed past days (excluding unfinished today) with at least 500 kcal logged. */
    fun completedWeekDays(includeTodayIfEmpty: Boolean = true): List<Pair<Long, List<Entry>>> {
        val past = (today - 7 until today).map { it to forDay(it) }.filter { d ->
            d.second.sumOf { it.kcal.toDouble() } >= 500.0
        }
        if (past.isNotEmpty() || !includeTodayIfEmpty) return past
        return listOf(today to forDay(today)).filter { d -> d.second.sumOf { it.kcal.toDouble() } >= 500.0 }
    }

    /** Net remaining (+) or surplus (-) kcal across the last 7 logged days (>=500 kcal). */
    fun weeklyCalorieBudget(): Int {
        val logged = (today - 6..today).map { it to kcal(it) }.filter { it.second >= 500 }
        return logged.sumOf { (d, k) -> effectiveTargetKcal(d) - k }
    }

    /** Extra water glasses (250 ml per glass) suggested from today's logged workouts. */
    fun extraWaterGlasses(day: Long = selectedDay): Int {
        val mins = workoutMinutes(day)
        if (mins <= 0) return 0
        val ml = (mins / 15f) * 180f
        return (ml / 250f).roundToInt().coerceIn(0, 6)
    }

    fun effectiveWaterGoal(day: Long = selectedDay): Int = waterGoal + extraWaterGlasses(day)

    /** Automatic one-sentence local diagnosis comparing weekday vs weekend kcal and protein gap using completed >=500 kcal days. */
    fun weeklyDeviationSummary(): String {
        val days = completedWeekDays()
        if (days.size < 2) return "Sapma özeti için en az 2 tamamlanmış gün (≥500 kcal) kayıt gerekli."
        val weekday = days.filter { LocalDate.ofEpochDay(it.first).dayOfWeek.value <= 5 }
        val weekend = days.filter { LocalDate.ofEpochDay(it.first).dayOfWeek.value >= 6 }
        val avgProt = days.map { d -> d.second.sumOf { it.p.toDouble() } }.average().roundToInt()
        val protDiff = avgProt - targets.protein
        val protPart = when {
            protDiff >= -10 -> "protein hedefte ($avgProt g/gün)"
            else -> "proteinde günlük ${-protDiff} g açık var ($avgProt/${targets.protein} g)"
        }
        return if (weekday.isNotEmpty() && weekend.isNotEmpty()) {
            val wdAvg = weekday.map { d -> d.second.sumOf { it.kcal.toDouble() } }.average().roundToInt()
            val weAvg = weekend.map { d -> d.second.sumOf { it.kcal.toDouble() } }.average().roundToInt()
            val diff = weAvg - wdAvg
            val wkPart = when {
                diff > 150 -> "Hafta sonu hafta içine göre günde +$diff kcal daha yüksek"
                diff < -150 -> "Hafta sonu hafta içine göre günde $diff kcal daha düşük"
                else -> "Hafta içi ve hafta sonu dengeli (±${kotlin.math.abs(diff)} kcal)"
            }
            "$wkPart; $protPart."
        } else {
            val avgK = days.map { d -> d.second.sumOf { it.kcal.toDouble() } }.average().roundToInt()
            val kDiff = avgK - targets.kcal
            val band = Nutrition.onTargetBand(targets.kcal)
            val kPart = if (kotlin.math.abs(kDiff) <= band) "Kalori ortalaman hedefte ($avgK kcal)"
            else "Kalori ortalaman hedeften ${if (kDiff > 0) "+$kDiff" else "$kDiff"} kcal sapıyor"
            "$kPart; $protPart."
        }
    }

    fun burnedKcal(day: Long) = workouts.filter { it.day == day }.sumOf { it.kcalBurned }
    fun workoutMinutes(day: Long) = workouts.filter { it.day == day }.sumOf { it.minutes }

    fun toggleAllergy(item: String) {
        allergies = if (item in allergies) allergies - item else allergies + item
        save()
    }

    fun toggleEquipment(item: String) {
        equipment = if (item in equipment) equipment - item else equipment + item
        save()
    }

    fun addPortion(
        name: String, emoji: String, grams: Float,
        kcal100: Float, p100: Float, c100: Float, f100: Float,
        meal: Meal, source: String, day: Long = selectedDay,
    ) {
        val k = grams / 100f
        entries += Entry(System.nanoTime(), day, meal, name, emoji, grams, kcal100 * k, p100 * k, c100 * k, f100 * k, source)
        save()
    }

    fun addExact(
        name: String, emoji: String, grams: Float,
        kcal: Float, p: Float, c: Float, f: Float,
        meal: Meal, source: String = "db", day: Long = selectedDay,
        recipeNote: String = "",
    ) {
        entries += Entry(System.nanoTime(), day, meal, name, emoji, grams, kcal, p, c, f, source, recipeNote)
        save()
    }

    fun add(food: Food, grams: Float, meal: Meal) = addPortion(food.name, food.emoji, grams, food.kcal100, food.p100, food.c100, food.f100, meal, "db", selectedDay)

    fun remove(id: Long) {
        lastDeletedEntry = entries.firstOrNull { it.id == id }
        entries.removeAll { it.id == id }
        save()
    }

    fun undoRemoveEntry() {
        lastDeletedEntry?.let { entries.add(it); lastDeletedEntry = null; save() }
    }

    fun editEntry(id: Long, newMeal: Meal, newGrams: Float) {
        val i = entries.indexOfFirst { it.id == id }.takeIf { it >= 0 } ?: return
        val e = entries[i]
        val safeG = newGrams.coerceAtLeast(1f)
        val scale = safeG / e.grams.coerceAtLeast(1f)
        entries[i] = e.copy(
            meal = newMeal,
            grams = safeG,
            kcal = e.kcal * scale,
            p = e.p * scale,
            c = e.c * scale,
            f = e.f * scale,
        )
        save()
    }

    fun duplicate(id: Long) {
        val i = entries.indexOfFirst { it.id == id }.takeIf { it >= 0 } ?: return
        entries.add(i + 1, entries[i].copy(id = System.nanoTime())); save()
    }

    fun doublePortion(id: Long) {
        val i = entries.indexOfFirst { it.id == id }.takeIf { it >= 0 } ?: return
        val e = entries[i]
        entries[i] = e.copy(grams = e.grams * 2, kcal = e.kcal * 2, p = e.p * 2, c = e.c * 2, f = e.f * 2); save()
    }

    fun isFavorite(name: String): Boolean = favorites.any { it.name.equals(name, ignoreCase = true) }

    fun toggleFavorite(e: Entry) {
        val existing = favorites.indexOfFirst { it.name.equals(e.name, ignoreCase = true) }
        if (existing >= 0) favorites.removeAt(existing)
        else favorites.add(0, FavoriteFood(e.name, e.emoji, e.grams, e.kcal, e.p, e.c, e.f))
        save()
    }

    fun recentFoods(limit: Int = 8): List<FavoriteFood> {
        val seen = HashSet<String>()
        val out = mutableListOf<FavoriteFood>()
        for (e in entries.asReversed()) {
            val k = e.name.lowercase()
            if (seen.add(k)) {
                out += FavoriteFood(e.name, e.emoji, e.grams, e.kcal, e.p, e.c, e.f)
                if (out.size >= limit) break
            }
        }
        return out
    }

    fun hasYesterdayMeal(meal: Meal, targetDay: Long = selectedDay): Boolean =
        entries.any { it.day == targetDay - 1 && it.meal == meal }

    fun repeatYesterdayMeal(meal: Meal, targetDay: Long = selectedDay): Int {
        val prev = entries.filter { it.day == targetDay - 1 && it.meal == meal }
        if (prev.isEmpty()) return 0
        prev.forEach { e ->
            entries += e.copy(id = System.nanoTime() + entries.size, day = targetDay)
        }
        save()
        return prev.size
    }

    /** Consecutive days with at least one logged entry, ending today (or yesterday if today is still empty). */
    fun streak(): Int {
        val daysWithData = entries.map { it.day }.toSet()
        if (daysWithData.isEmpty()) return 0
        var d = if (today in daysWithData) today else if ((today - 1) in daysWithData) today - 1 else return 0
        var count = 0
        while (d in daysWithData) { count++; d-- }
        return count
    }

    fun loadCoachMessages(): List<ChatMsg> = runCatching {
        val raw = stringPref("coachHistory", "[]")
        val a = JSONArray(raw)
        buildList {
            for (i in 0 until a.length()) {
                val o = a.getJSONObject(i)
                add(ChatMsg(o.optBoolean("u"), o.optString("t"), o.optBoolean("e"), o.optString("s").takeIf { it.isNotBlank() }))
            }
        }
    }.getOrDefault(emptyList())

    fun saveCoachMessages(msgs: List<ChatMsg>) {
        runCatching {
            val a = JSONArray()
            msgs.takeLast(40).forEach { m ->
                a.put(JSONObject().put("u", m.fromUser).put("t", m.text).put("e", m.error).put("s", m.source ?: ""))
            }
            prefs.edit().putString("coachHistory", a.toString()).apply()
        }
    }

    val waterMl = mutableStateMapOf<Long, Int>()

    fun waterMlOf(day: Long = selectedDay): Int = waterMl[day] ?: ((water[day] ?: 0) * 250)
    fun glasses(day: Long = selectedDay) = ((waterMlOf(day)) / 250f).roundToInt()
    fun addWaterMl(deltaMl: Int, day: Long = selectedDay) {
        val next = (waterMlOf(day) + deltaMl).coerceIn(0, 6000)
        waterMl[day] = next
        water[day] = (next / 250f).roundToInt()
        save()
    }
    fun addWater(delta: Int, day: Long = selectedDay) = addWaterMl(delta * 250, day)

    fun logWeight(kg: Float) {
        weights[today] = kg
        profile = profile.copy(weightKg = kg)
        save()
    }

    fun forDay(day: Long) = entries.filter { it.day == day }
    fun kcal(day: Long) = forDay(day).sumOf { it.kcal.toDouble() }.roundToInt()

    fun updateProfile(p: Profile) {
        val weightChanged = kotlin.math.abs(p.weightKg - profile.weightKg) > 0.01f
        profile = p
        if (p.sex != Sex.Female && cycleEnabled) cycleEnabled = false
        if (weightChanged) weights[today] = p.weightKg
        profileSet = true
        save()
    }

    fun save() {
        prefs.edit()
            .putString("entries2", JSONArray().also { a ->
                entries.forEach { e ->
                    a.put(JSONObject().put("id", e.id).put("day", e.day).put("meal", e.meal.name).put("name", e.name)
                        .put("emoji", e.emoji).put("grams", e.grams.toDouble()).put("kcal", e.kcal.toDouble())
                        .put("p", e.p.toDouble()).put("c", e.c.toDouble()).put("f", e.f.toDouble()).put("source", e.source)
                        .also { o -> if (e.recipeNote.isNotBlank()) o.put("recipeNote", e.recipeNote) })
                }
            }.toString())
            .putString("favorites", JSONArray().also { a ->
                favorites.forEach { f ->
                    a.put(JSONObject().put("name", f.name).put("emoji", f.emoji).put("grams", f.grams.toDouble())
                        .put("kcal", f.kcal.toDouble()).put("p", f.p.toDouble()).put("c", f.c.toDouble()).put("f", f.f.toDouble()))
                }
            }.toString())
            .putString("customFoods", JSONArray().also { a ->
                customFoods.forEach { f ->
                    a.put(JSONObject().put("id", f.id).put("name", f.name).put("emoji", f.emoji).put("grams", f.servingGrams.toDouble())
                        .put("kcal", f.kcal.toDouble()).put("p", f.p.toDouble()).put("c", f.c.toDouble()).put("f", f.f.toDouble()))
                }
            }.toString())
            .putString("water", JSONObject().also { o -> water.forEach { (d, n) -> o.put(d.toString(), n) } }.toString())
            .putString("waterMl", JSONObject().also { o -> waterMl.forEach { (d, n) -> o.put(d.toString(), n) } }.toString())
            .putString("weights", JSONObject().also { o -> weights.forEach { (d, w) -> o.put(d.toString(), w.toDouble()) } }.toString())
            .putString("creatineDays", JSONObject().also { o -> creatineDays.forEach { (d, v) -> if (v) o.put(d.toString(), true) } }.toString())
            .putString("caffeineCups", JSONObject().also { o -> caffeineCups.forEach { (d, n) -> if (n > 0) o.put(d.toString(), n) } }.toString())
            .putString("sex", profile.sex.name).putInt("age", profile.age).putInt("height", profile.heightCm)
            .putFloat("weight", profile.weightKg).putFloat("target", profile.targetKg)
            .putString("activity", profile.activity.name).putString("goalType", profile.goal.name).putFloat("rate", profile.rateKgPerWeek)
            .putBoolean("profileSet", profileSet).putInt("waterGoal", waterGoal)
            .putBoolean("eatBackExercise", eatBackExercise)
            .putInt("exerciseCompensationPct", exerciseCompensationPct)
            .putString("workoutTimeHint", workoutTimeHint)
            .putString("coachMemory", coachMemory)
            .putString("goalWish", goalWish)
            .putString("activePlanSummary", activePlanSummary)
            .putInt("goalMonths", goalMonths)
            .putString("activePlanJson", activePlanJson)
            .putString("dailyMenus", JSONObject().also { o -> dailyMenus.forEach { (d, v) -> o.put(d.toString(), v) } }.toString())
            .putString("userName", userName)
            .putBoolean("onboardingDone", onboardingDone)
            .putString("healthConditions", JSONArray(healthConditions.toList()).toString())
            .putString("healthNotes", healthNotes)
            .putString("supplements", JSONArray(supplements.toList()).toString())
            .putString("supplementDays", JSONObject().also { o -> supplementDays.forEach { (k, v) -> if (v) o.put(k, true) } }.toString())
            .putBoolean("cycleEnabled", cycleEnabled)
            .putLong("lastPeriodStartDay", lastPeriodStartDay)
            .putInt("cycleLengthDays", cycleLengthDays)
            .putString("bodyFocus", JSONObject().also { o -> bodyFocus.forEach { (k, v) -> o.put(k, v) } }.toString())
            .putInt("seed", seedIndex).putInt("themeMode", themeMode)
            .putFloat("customHue", customHue).putFloat("customSat", customSat).putInt("paletteStyleIndex", paletteStyleIndex)
            .putString("apiKey", apiKey).putString("model", model).putInt("aiMode", aiMode)
            .putString("allergies", JSONArray(allergies.toList()).toString())
            .putString("likedFoods", likedFoods)
            .putString("dislikedFoods", dislikedFoods)
            .putString("equipment", JSONArray(equipment.toList()).toString())
            .putString("workouts", JSONArray().also { a ->
                workouts.forEach { w ->
                    a.put(JSONObject().put("id", w.id).put("day", w.day).put("name", w.name)
                        .put("minutes", w.minutes).put("setsReps", w.setsReps).put("kcal", w.kcalBurned)
                        .put("emoji", w.emoji).put("grossKcal", w.grossKcal)
                        .put("met", w.met.toDouble()).put("volumeKg", w.volumeKg.toDouble()))
                }
            }.toString())
            .putBoolean("mealReminders", mealReminders)
            .putBoolean("waterReminders", waterReminders)
            .putBoolean("motivationReminders", motivationReminders)
            .putInt("motivationHour", motivationHour)
            .apply()
        NourishWidgetProvider.updateAll(appContext)
        NourishMiniWidgetProvider.updateAll(appContext)
    }

    /** Versioned full JSON backup (does NOT include API key for safety). */
    fun exportJson(): String {
        val root = JSONObject()
            .put("schemaVersion", 2)
            .put("exportedAt", LocalDate.now().toString())
            .put("profile", JSONObject()
                .put("sex", profile.sex.name).put("age", profile.age).put("heightCm", profile.heightCm)
                .put("weightKg", profile.weightKg.toDouble()).put("targetKg", profile.targetKg.toDouble())
                .put("activity", profile.activity.name).put("goal", profile.goal.name).put("rate", profile.rateKgPerWeek.toDouble())
                .put("profileSet", profileSet).put("waterGoal", waterGoal)
                .put("eatBackExercise", eatBackExercise).put("exerciseCompensationPct", exerciseCompensationPct)
                .put("workoutTimeHint", workoutTimeHint).put("coachMemory", coachMemory)
                .put("goalWish", goalWish).put("activePlanSummary", activePlanSummary)
                .put("goalMonths", goalMonths).put("activePlanJson", activePlanJson)
                .put("bodyFocus", JSONObject().also { o -> bodyFocus.forEach { (k, v) -> o.put(k, v) } })
                .put("likedFoods", likedFoods).put("dislikedFoods", dislikedFoods)
                .put("allergies", JSONArray(allergies.toList()))
                .put("equipment", JSONArray(equipment.toList())))
            .put("entries", JSONArray(stringPref("entries2", "[]")))
            .put("favorites", JSONArray(stringPref("favorites", "[]")))
            .put("customFoods", JSONArray(stringPref("customFoods", "[]")))
            .put("workouts", JSONArray(stringPref("workouts", "[]")))
            .put("water", JSONObject(stringPref("water", "{}")))
            .put("weights", JSONObject(stringPref("weights", "{}")))
            .put("creatineDays", JSONObject(stringPref("creatineDays", "{}")))
            .put("caffeineCups", JSONObject(stringPref("caffeineCups", "{}")))
            .put("coachHistory", JSONArray(stringPref("coachHistory", "[]")))
        return root.toString(2)
    }

    /** Imports a JSON backup created by exportJson(). */
    fun importJson(raw: String): Result<String> = runCatching {
        val root = JSONObject(raw)
        val ver = root.optInt("schemaVersion", 1)
        if (ver !in 1..2) error("Desteklenmeyen yedek sürümü: $ver")

        root.optJSONObject("profile")?.let { p ->
            profile = Profile(
                sex = runCatching { Sex.valueOf(p.optString("sex", profile.sex.name)) }.getOrDefault(profile.sex),
                age = p.optInt("age", profile.age),
                heightCm = p.optInt("heightCm", profile.heightCm),
                weightKg = p.optDouble("weightKg", profile.weightKg.toDouble()).toFloat(),
                targetKg = p.optDouble("targetKg", profile.targetKg.toDouble()).toFloat(),
                activity = runCatching { Activity.valueOf(p.optString("activity", profile.activity.name)) }.getOrDefault(profile.activity),
                goal = runCatching { GoalType.valueOf(p.optString("goal", profile.goal.name)) }.getOrDefault(profile.goal),
                rateKgPerWeek = p.optDouble("rate", profile.rateKgPerWeek.toDouble()).toFloat(),
            )
            profileSet = p.optBoolean("profileSet", true)
            waterGoal = p.optInt("waterGoal", waterGoal)
            eatBackExercise = p.optBoolean("eatBackExercise", eatBackExercise)
            exerciseCompensationPct = p.optInt("exerciseCompensationPct", exerciseCompensationPct).coerceIn(25, 100)
            workoutTimeHint = p.optString("workoutTimeHint", workoutTimeHint)
            coachMemory = p.optString("coachMemory", coachMemory)
            goalWish = p.optString("goalWish", goalWish)
            activePlanSummary = p.optString("activePlanSummary", activePlanSummary)
            goalMonths = p.optInt("goalMonths", goalMonths).coerceIn(1, 24)
            activePlanJson = p.optString("activePlanJson", activePlanJson)
            p.optJSONObject("bodyFocus")?.let { bf ->
                bodyFocus.clear()
                bf.keys().forEach { k -> bf.optString(k).takeIf { it.isNotBlank() }?.let { bodyFocus[k] = it } }
            }
            likedFoods = p.optString("likedFoods", likedFoods)
            dislikedFoods = p.optString("dislikedFoods", dislikedFoods)
            p.optJSONArray("allergies")?.let { a -> allergies = buildSet { for (i in 0 until a.length()) add(a.getString(i)) } }
            p.optJSONArray("equipment")?.let { a -> equipment = buildSet { for (i in 0 until a.length()) add(a.getString(i)) } }
        }

        entries.clear(); favorites.clear(); customFoods.clear(); workouts.clear()
        water.clear(); weights.clear(); creatineDays.clear(); caffeineCups.clear()

        root.optJSONArray("entries")?.let { a ->
            for (i in 0 until a.length()) a.getJSONObject(i).run {
                entries += Entry(
                    optLong("id", System.nanoTime() + i), getLong("day"),
                    runCatching { Meal.valueOf(getString("meal")) }.getOrDefault(Meal.Snack),
                    getString("name"), optString("emoji", "🍽️"),
                    getDouble("grams").toFloat(), getDouble("kcal").toFloat(),
                    getDouble("p").toFloat(), getDouble("c").toFloat(), getDouble("f").toFloat(),
                    optString("source", "db"),
                )
            }
        }
        root.optJSONArray("favorites")?.let { a ->
            for (i in 0 until a.length()) a.getJSONObject(i).run {
                favorites += FavoriteFood(getString("name"), optString("emoji", "🍽️"), getDouble("grams").toFloat(), getDouble("kcal").toFloat(), getDouble("p").toFloat(), getDouble("c").toFloat(), getDouble("f").toFloat())
            }
        }
        root.optJSONArray("customFoods")?.let { a ->
            for (i in 0 until a.length()) a.getJSONObject(i).run {
                customFoods += CustomFood(optLong("id", System.nanoTime() + i), getString("name"), optString("emoji", "🍽️"), getDouble("grams").toFloat(), getDouble("kcal").toFloat(), getDouble("p").toFloat(), getDouble("c").toFloat(), getDouble("f").toFloat())
            }
        }
        root.optJSONArray("workouts")?.let { a ->
            for (i in 0 until a.length()) a.getJSONObject(i).run {
                val kcal = optInt("kcal", 0)
                workouts += WorkoutLog(optLong("id", System.nanoTime() + i), getLong("day"), getString("name"), optInt("minutes", 30), optString("setsReps", ""), kcal, optString("emoji", "💪"), optInt("grossKcal", kcal), optDouble("met", 0.0).toFloat(), optDouble("volumeKg", 0.0).toFloat())
            }
        }
        root.optJSONObject("water")?.let { o -> o.keys().forEach { water[it.toLong()] = o.getInt(it) } }
        root.optJSONObject("weights")?.let { o -> o.keys().forEach { weights[it.toLong()] = o.getDouble(it).toFloat() } }
        root.optJSONObject("creatineDays")?.let { o -> o.keys().forEach { creatineDays[it.toLong()] = o.getBoolean(it) } }
        root.optJSONObject("caffeineCups")?.let { o -> o.keys().forEach { caffeineCups[it.toLong()] = o.getInt(it) } }
        root.optJSONArray("coachHistory")?.let { a -> prefs.edit().putString("coachHistory", a.toString()).apply() }

        save()
        "Yedek yüklendi: ${entries.size} öğün, ${workouts.size} antrenman, ${customFoods.size} özel yemek."
    }

    private fun intPref(key: String, default: Int) = runCatching { prefs.getInt(key, default) }.getOrDefault(default)
    private fun floatPref(key: String, default: Float) = runCatching { prefs.getFloat(key, default) }.getOrDefault(default)
    private fun boolPref(key: String, default: Boolean) = runCatching { prefs.getBoolean(key, default) }.getOrDefault(default)
    private fun stringPref(key: String, default: String) = runCatching { prefs.getString(key, default) ?: default }.getOrDefault(default)

    private fun stringSetPref(key: String, default: Set<String>): Set<String> = runCatching {
        val raw = stringPref(key, "")
        if (raw.isBlank()) return default
        val a = JSONArray(raw)
        buildSet { for (i in 0 until a.length()) add(a.getString(i)) }
    }.getOrDefault(default)

    private fun loadSettings() {
        profile = Profile(
            sex = runCatching { Sex.valueOf(stringPref("sex", Sex.Male.name)) }.getOrDefault(Sex.Male),
            age = intPref("age", 30),
            heightCm = intPref("height", 175),
            weightKg = floatPref("weight", 75f),
            targetKg = floatPref("target", 75f),
            activity = runCatching { Activity.valueOf(stringPref("activity", Activity.Moderate.name)) }.getOrDefault(Activity.Moderate),
            goal = runCatching { GoalType.valueOf(stringPref("goalType", GoalType.Maintain.name)) }.getOrDefault(GoalType.Maintain),
            rateKgPerWeek = floatPref("rate", 0.5f),
        )
        profileSet = boolPref("profileSet", false)
        waterGoal = intPref("waterGoal", 8)
        eatBackExercise = boolPref("eatBackExercise", false)
        exerciseCompensationPct = intPref("exerciseCompensationPct", 75).coerceIn(25, 100)
        workoutTimeHint = stringPref("workoutTimeHint", "Esnek")
        coachMemory = stringPref("coachMemory", "")
        goalWish = stringPref("goalWish", "")
        activePlanSummary = stringPref("activePlanSummary", "")
        goalMonths = intPref("goalMonths", 3).coerceIn(1, 24)
        activePlanJson = stringPref("activePlanJson", "")
        runCatching {
            JSONObject(stringPref("dailyMenus", "{}")).let { o ->
                o.keys().forEach { k -> k.toLongOrNull()?.let { d -> o.optString(k).takeIf { it.isNotBlank() }?.let { dailyMenus[d] = it } } }
            }
        }
        userName = stringPref("userName", "")
        onboardingDone = boolPref("onboardingDone", profileSet)
        healthConditions = stringSetPref("healthConditions", emptySet())
        healthNotes = stringPref("healthNotes", "")
        supplements = stringSetPref("supplements", setOf("Kreatin"))
        runCatching {
            JSONObject(stringPref("supplementDays", "{}")).let { o ->
                o.keys().forEach { k -> if (o.optBoolean(k, false)) supplementDays[k] = true }
            }
        }
        cycleEnabled = boolPref("cycleEnabled", false)
        lastPeriodStartDay = runCatching { prefs.getLong("lastPeriodStartDay", 0L) }.getOrDefault(0L)
        cycleLengthDays = intPref("cycleLengthDays", 28).coerceIn(21, 40)
        runCatching {
            JSONObject(stringPref("bodyFocus", "{}")).let { o ->
                o.keys().forEach { k -> o.optString(k).takeIf { it.isNotBlank() }?.let { bodyFocus[k] = it } }
            }
        }
        allergies = stringSetPref("allergies", emptySet())
        likedFoods = stringPref("likedFoods", "")
        dislikedFoods = stringPref("dislikedFoods", "")
        equipment = stringSetPref("equipment", setOf("Bodyweight"))
        mealReminders = boolPref("mealReminders", false)
        waterReminders = boolPref("waterReminders", false)
        motivationReminders = boolPref("motivationReminders", false)
        motivationHour = intPref("motivationHour", 20).coerceIn(7, 23)
        seedIndex = intPref("seed", -1)
        themeMode = intPref("themeMode", 0)
        customHue = floatPref("customHue", 155f).coerceIn(0f, 359f)
        customSat = floatPref("customSat", 0.62f).coerceIn(0.08f, 1f)
        paletteStyleIndex = intPref("paletteStyleIndex", 0).coerceIn(0, 3)
        apiKey = stringPref("apiKey", "")
        val savedModel = stringPref("model", "gemini-3.5-flash-lite").trim()
        model = if (savedModel.isBlank() || savedModel == "gemini-helium" || savedModel == "gemini-4-hydrogen") "gemini-3.5-flash-lite" else savedModel
        aiMode = intPref("aiMode", 0).coerceIn(0, 2)
    }

    private fun load(raw: String) {
        runCatching {
            JSONArray(raw).let { a ->
                for (i in 0 until a.length()) a.getJSONObject(i).run {
                    entries += Entry(
                        getLong("id"), getLong("day"), Meal.valueOf(getString("meal")), getString("name"), getString("emoji"),
                        getDouble("grams").toFloat(), getDouble("kcal").toFloat(), getDouble("p").toFloat(), getDouble("c").toFloat(),
                        getDouble("f").toFloat(), optString("source", "db"), optString("recipeNote", ""),
                    )
                }
            }
        }
        runCatching {
            JSONArray(stringPref("favorites", "[]")).let { a ->
                for (i in 0 until a.length()) a.getJSONObject(i).run {
                    favorites += FavoriteFood(
                        getString("name"), getString("emoji"),
                        getDouble("grams").toFloat(), getDouble("kcal").toFloat(),
                        getDouble("p").toFloat(), getDouble("c").toFloat(), getDouble("f").toFloat(),
                    )
                }
            }
        }
        runCatching {
            JSONArray(stringPref("customFoods", "[]")).let { a ->
                for (i in 0 until a.length()) a.getJSONObject(i).run {
                    customFoods += CustomFood(
                        optLong("id", System.nanoTime() + i), getString("name"), optString("emoji", "🍽️"),
                        getDouble("grams").toFloat(), getDouble("kcal").toFloat(),
                        getDouble("p").toFloat(), getDouble("c").toFloat(), getDouble("f").toFloat(),
                    )
                }
            }
        }
        runCatching {
            JSONObject(stringPref("water", "{}")).let { o -> o.keys().forEach { water[it.toLong()] = o.getInt(it) } }
            JSONObject(stringPref("waterMl", "{}")).let { o -> o.keys().forEach { waterMl[it.toLong()] = o.getInt(it) } }
        }
        runCatching {
            JSONObject(stringPref("weights", "{}")).let { o -> o.keys().forEach { weights[it.toLong()] = o.getDouble(it).toFloat() } }
        }
        runCatching {
            JSONObject(stringPref("creatineDays", "{}")).let { o -> o.keys().forEach { creatineDays[it.toLong()] = o.getBoolean(it) } }
        }
        runCatching {
            JSONObject(stringPref("caffeineCups", "{}")).let { o -> o.keys().forEach { caffeineCups[it.toLong()] = o.getInt(it) } }
        }
        runCatching {
            JSONArray(stringPref("workouts", "[]")).let { a ->
                for (i in 0 until a.length()) a.getJSONObject(i).run {
                    val kcal = optInt("kcal", 0)
                    workouts += WorkoutLog(
                        getLong("id"), getLong("day"), getString("name"),
                        optInt("minutes", 30), optString("setsReps", ""), kcal,
                        optString("emoji", "💪"), optInt("grossKcal", kcal),
                        optDouble("met", 0.0).toFloat(), optDouble("volumeKg", 0.0).toFloat(),
                    )
                }
            }
        }
    }

    /** First launch: a week of plausible history so Insights isn't empty, and a start on today. */
    private fun seed() {
        val rnd = Random(7)
        for (back in 6 downTo 0) {
            val day = today - back
            val meals = if (back == 0) listOf(Meal.Breakfast to 2) else Meal.entries.map { it to (1 + rnd.nextInt(2)) }
            for ((meal, n) in meals) repeat(n) {
                val pool = FoodDb.filter { it.mealHint == meal }.ifEmpty { FoodDb }
                val f = pool.random(rnd)
                val g = f.unitGrams * f.defaultCount
                entries += Entry(System.nanoTime() + entries.size, day, meal, f.name, f.emoji, g, f.kcal100 * g / 100, f.p100 * g / 100, f.c100 * g / 100, f.f100 * g / 100)
            }
            if (back > 0) water[day] = 4 + rnd.nextInt(5)
        }
        water[today] = 3
        save()
    }
}
