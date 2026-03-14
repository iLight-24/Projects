package com.hifzpath.core.database

import android.content.Context
import com.hifzpath.core.database.dao.QuranDao
import com.hifzpath.core.database.entity.AyahEntity
import com.hifzpath.core.database.entity.SurahEntity
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Pre-populates the Room database with quran.json data from assets.
 * Called on first launch when the database is empty.
 *
 * quran.json structure:
 * {
 *   "1": [ { "chapter": 1, "verse": 1, "text": "..." }, ... ],
 *   "2": [ ... ],
 *   ...
 *   "114": [ ... ]
 * }
 */
@Singleton
class QuranDataPopulator @Inject constructor(
    @ApplicationContext private val context: Context,
    private val quranDao: QuranDao
) {

    suspend fun populateIfNeeded() {
        withContext(Dispatchers.IO) {
            val count = quranDao.getAyahCount()
            if (count > 0) return@withContext // Already populated

            populateAyahs()
            populateSurahs()
        }
    }

    private suspend fun populateAyahs() {
        val jsonString = context.assets.open("quran.json").bufferedReader().use { it.readText() }
        val json = Json { ignoreUnknownKeys = true }
        val rootObject = json.parseToJsonElement(jsonString).jsonObject

        val allAyahs = mutableListOf<AyahEntity>()

        for (surahKey in rootObject.keys) {
            val surahArray = rootObject[surahKey]?.jsonArray ?: continue
            for (ayahElement in surahArray) {
                val ayahObj = ayahElement.jsonObject
                allAyahs.add(
                    AyahEntity(
                        surahNumber = ayahObj["chapter"]!!.jsonPrimitive.int,
                        ayahNumber = ayahObj["verse"]!!.jsonPrimitive.int,
                        text = ayahObj["text"]!!.jsonPrimitive.content
                    )
                )
            }
        }

        // Insert in batches of 500 for performance
        allAyahs.chunked(500).forEach { batch ->
            quranDao.insertAyahs(batch)
        }
    }

    private suspend fun populateSurahs() {
        val surahs = SURAH_METADATA.map { (number, name, english, translation, ayahs, type, difficulty) ->
            SurahEntity(
                number = number,
                nameArabic = name,
                nameEnglish = english,
                englishTranslation = translation,
                totalAyahs = ayahs,
                revelationType = type,
                difficultyMultiplier = difficulty
            )
        }
        quranDao.insertSurahs(surahs)
    }

    companion object {
        /**
         * All 114 surahs: (number, arabicName, englishName, translation, ayahCount, revelationType, difficultyMultiplier)
         */
        private val SURAH_METADATA: List<SurahMeta> = listOf(
            SurahMeta(1, "الفاتحة", "Al-Fatiha", "The Opening", 7, "Meccan", 1.0f),
            SurahMeta(2, "البقرة", "Al-Baqara", "The Cow", 286, "Medinan", 1.5f),
            SurahMeta(3, "آل عمران", "Aal-Imran", "Family of Imran", 200, "Medinan", 1.5f),
            SurahMeta(4, "النساء", "An-Nisa", "The Women", 176, "Medinan", 1.4f),
            SurahMeta(5, "المائدة", "Al-Ma'ida", "The Table Spread", 120, "Medinan", 1.4f),
            SurahMeta(6, "الأنعام", "Al-An'am", "The Cattle", 165, "Meccan", 1.3f),
            SurahMeta(7, "الأعراف", "Al-A'raf", "The Heights", 206, "Meccan", 1.5f),
            SurahMeta(8, "الأنفال", "Al-Anfal", "The Spoils of War", 75, "Medinan", 1.2f),
            SurahMeta(9, "التوبة", "At-Tawba", "The Repentance", 129, "Medinan", 1.4f),
            SurahMeta(10, "يونس", "Yunus", "Jonah", 109, "Meccan", 1.3f),
            SurahMeta(11, "هود", "Hud", "Hud", 123, "Meccan", 1.3f),
            SurahMeta(12, "يوسف", "Yusuf", "Joseph", 111, "Meccan", 1.3f),
            SurahMeta(13, "الرعد", "Ar-Ra'd", "The Thunder", 43, "Medinan", 1.1f),
            SurahMeta(14, "إبراهيم", "Ibrahim", "Abraham", 52, "Meccan", 1.1f),
            SurahMeta(15, "الحجر", "Al-Hijr", "The Rocky Tract", 99, "Meccan", 1.2f),
            SurahMeta(16, "النحل", "An-Nahl", "The Bee", 128, "Meccan", 1.3f),
            SurahMeta(17, "الإسراء", "Al-Isra", "The Night Journey", 111, "Meccan", 1.3f),
            SurahMeta(18, "الكهف", "Al-Kahf", "The Cave", 110, "Meccan", 1.3f),
            SurahMeta(19, "مريم", "Maryam", "Mary", 98, "Meccan", 1.2f),
            SurahMeta(20, "طه", "Ta-Ha", "Ta-Ha", 135, "Meccan", 1.3f),
            SurahMeta(21, "الأنبياء", "Al-Anbiya", "The Prophets", 112, "Meccan", 1.3f),
            SurahMeta(22, "الحج", "Al-Hajj", "The Pilgrimage", 78, "Medinan", 1.2f),
            SurahMeta(23, "المؤمنون", "Al-Mu'minun", "The Believers", 118, "Meccan", 1.3f),
            SurahMeta(24, "النور", "An-Nur", "The Light", 64, "Medinan", 1.2f),
            SurahMeta(25, "الفرقان", "Al-Furqan", "The Criterion", 77, "Meccan", 1.2f),
            SurahMeta(26, "الشعراء", "Ash-Shu'ara", "The Poets", 227, "Meccan", 1.5f),
            SurahMeta(27, "النمل", "An-Naml", "The Ant", 93, "Meccan", 1.2f),
            SurahMeta(28, "القصص", "Al-Qasas", "The Stories", 88, "Meccan", 1.2f),
            SurahMeta(29, "العنكبوت", "Al-Ankabut", "The Spider", 69, "Meccan", 1.2f),
            SurahMeta(30, "الروم", "Ar-Rum", "The Romans", 60, "Meccan", 1.1f),
            SurahMeta(31, "لقمان", "Luqman", "Luqman", 34, "Meccan", 1.0f),
            SurahMeta(32, "السجدة", "As-Sajda", "The Prostration", 30, "Meccan", 1.0f),
            SurahMeta(33, "الأحزاب", "Al-Ahzab", "The Combined Forces", 73, "Medinan", 1.2f),
            SurahMeta(34, "سبأ", "Saba", "Sheba", 54, "Meccan", 1.1f),
            SurahMeta(35, "فاطر", "Fatir", "Originator", 45, "Meccan", 1.1f),
            SurahMeta(36, "يس", "Ya-Sin", "Ya-Sin", 83, "Meccan", 1.2f),
            SurahMeta(37, "الصافات", "As-Saffat", "Those Who Set The Ranks", 182, "Meccan", 1.4f),
            SurahMeta(38, "ص", "Sad", "Sad", 88, "Meccan", 1.2f),
            SurahMeta(39, "الزمر", "Az-Zumar", "The Troops", 75, "Meccan", 1.2f),
            SurahMeta(40, "غافر", "Ghafir", "The Forgiver", 85, "Meccan", 1.2f),
            SurahMeta(41, "فصلت", "Fussilat", "Explained in Detail", 54, "Meccan", 1.1f),
            SurahMeta(42, "الشورى", "Ash-Shura", "The Consultation", 53, "Meccan", 1.1f),
            SurahMeta(43, "الزخرف", "Az-Zukhruf", "The Ornaments of Gold", 89, "Meccan", 1.2f),
            SurahMeta(44, "الدخان", "Ad-Dukhan", "The Smoke", 59, "Meccan", 1.1f),
            SurahMeta(45, "الجاثية", "Al-Jathiya", "The Crouching", 37, "Meccan", 1.0f),
            SurahMeta(46, "الأحقاف", "Al-Ahqaf", "The Wind-Curved Sandhills", 35, "Meccan", 1.0f),
            SurahMeta(47, "محمد", "Muhammad", "Muhammad", 38, "Medinan", 1.0f),
            SurahMeta(48, "الفتح", "Al-Fath", "The Victory", 29, "Medinan", 1.0f),
            SurahMeta(49, "الحجرات", "Al-Hujurat", "The Rooms", 18, "Medinan", 1.0f),
            SurahMeta(50, "ق", "Qaf", "Qaf", 45, "Meccan", 1.1f),
            SurahMeta(51, "الذاريات", "Adh-Dhariyat", "The Winnowing Winds", 60, "Meccan", 1.1f),
            SurahMeta(52, "الطور", "At-Tur", "The Mount", 49, "Meccan", 1.1f),
            SurahMeta(53, "النجم", "An-Najm", "The Star", 62, "Meccan", 1.1f),
            SurahMeta(54, "القمر", "Al-Qamar", "The Moon", 55, "Meccan", 1.1f),
            SurahMeta(55, "الرحمن", "Ar-Rahman", "The Beneficent", 78, "Medinan", 1.2f),
            SurahMeta(56, "الواقعة", "Al-Waqi'a", "The Inevitable", 96, "Meccan", 1.2f),
            SurahMeta(57, "الحديد", "Al-Hadid", "The Iron", 29, "Medinan", 1.0f),
            SurahMeta(58, "المجادلة", "Al-Mujadila", "The Pleading Woman", 22, "Medinan", 1.0f),
            SurahMeta(59, "الحشر", "Al-Hashr", "The Exile", 24, "Medinan", 1.0f),
            SurahMeta(60, "الممتحنة", "Al-Mumtahana", "She That Is To Be Examined", 13, "Medinan", 1.0f),
            SurahMeta(61, "الصف", "As-Saff", "The Ranks", 14, "Medinan", 1.0f),
            SurahMeta(62, "الجمعة", "Al-Jumu'a", "The Congregation", 11, "Medinan", 1.0f),
            SurahMeta(63, "المنافقون", "Al-Munafiqun", "The Hypocrites", 11, "Medinan", 1.0f),
            SurahMeta(64, "التغابن", "At-Taghabun", "The Mutual Disillusion", 18, "Medinan", 1.0f),
            SurahMeta(65, "الطلاق", "At-Talaq", "The Divorce", 12, "Medinan", 1.0f),
            SurahMeta(66, "التحريم", "At-Tahrim", "The Prohibition", 12, "Medinan", 1.0f),
            SurahMeta(67, "الملك", "Al-Mulk", "The Sovereignty", 30, "Meccan", 1.0f),
            SurahMeta(68, "القلم", "Al-Qalam", "The Pen", 52, "Meccan", 1.1f),
            SurahMeta(69, "الحاقة", "Al-Haqqa", "The Reality", 52, "Meccan", 1.1f),
            SurahMeta(70, "المعارج", "Al-Ma'arij", "The Ascending Stairways", 44, "Meccan", 1.1f),
            SurahMeta(71, "نوح", "Nuh", "Noah", 28, "Meccan", 1.0f),
            SurahMeta(72, "الجن", "Al-Jinn", "The Jinn", 28, "Meccan", 1.0f),
            SurahMeta(73, "المزمل", "Al-Muzzammil", "The Enshrouded One", 20, "Meccan", 1.0f),
            SurahMeta(74, "المدثر", "Al-Muddathir", "The Cloaked One", 56, "Meccan", 1.1f),
            SurahMeta(75, "القيامة", "Al-Qiyama", "The Resurrection", 40, "Meccan", 1.0f),
            SurahMeta(76, "الإنسان", "Al-Insan", "The Human", 31, "Medinan", 1.0f),
            SurahMeta(77, "المرسلات", "Al-Mursalat", "The Emissaries", 50, "Meccan", 1.1f),
            SurahMeta(78, "النبأ", "An-Naba", "The Tidings", 40, "Meccan", 1.0f),
            SurahMeta(79, "النازعات", "An-Nazi'at", "Those Who Drag Forth", 46, "Meccan", 1.1f),
            SurahMeta(80, "عبس", "Abasa", "He Frowned", 42, "Meccan", 1.0f),
            SurahMeta(81, "التكوير", "At-Takwir", "The Overthrowing", 29, "Meccan", 1.0f),
            SurahMeta(82, "الانفطار", "Al-Infitar", "The Cleaving", 19, "Meccan", 1.0f),
            SurahMeta(83, "المطففين", "Al-Mutaffifin", "The Defrauding", 36, "Meccan", 1.0f),
            SurahMeta(84, "الانشقاق", "Al-Inshiqaq", "The Sundering", 25, "Meccan", 1.0f),
            SurahMeta(85, "البروج", "Al-Buruj", "The Mansions of the Stars", 22, "Meccan", 1.0f),
            SurahMeta(86, "الطارق", "At-Tariq", "The Night-Comer", 17, "Meccan", 1.0f),
            SurahMeta(87, "الأعلى", "Al-A'la", "The Most High", 19, "Meccan", 1.0f),
            SurahMeta(88, "الغاشية", "Al-Ghashiya", "The Overwhelming", 26, "Meccan", 1.0f),
            SurahMeta(89, "الفجر", "Al-Fajr", "The Dawn", 30, "Meccan", 1.0f),
            SurahMeta(90, "البلد", "Al-Balad", "The City", 20, "Meccan", 1.0f),
            SurahMeta(91, "الشمس", "Ash-Shams", "The Sun", 15, "Meccan", 1.0f),
            SurahMeta(92, "الليل", "Al-Layl", "The Night", 21, "Meccan", 1.0f),
            SurahMeta(93, "الضحى", "Ad-Duha", "The Morning Hours", 11, "Meccan", 0.9f),
            SurahMeta(94, "الشرح", "Ash-Sharh", "The Relief", 8, "Meccan", 0.9f),
            SurahMeta(95, "التين", "At-Tin", "The Fig", 8, "Meccan", 0.9f),
            SurahMeta(96, "العلق", "Al-Alaq", "The Clot", 19, "Meccan", 1.0f),
            SurahMeta(97, "القدر", "Al-Qadr", "The Power", 5, "Meccan", 0.8f),
            SurahMeta(98, "البينة", "Al-Bayyina", "The Clear Proof", 8, "Medinan", 0.9f),
            SurahMeta(99, "الزلزلة", "Az-Zalzala", "The Earthquake", 8, "Medinan", 0.9f),
            SurahMeta(100, "العاديات", "Al-Adiyat", "The Courser", 11, "Meccan", 0.9f),
            SurahMeta(101, "القارعة", "Al-Qari'a", "The Calamity", 11, "Meccan", 0.9f),
            SurahMeta(102, "التكاثر", "At-Takathur", "The Rivalry in World Increase", 8, "Meccan", 0.9f),
            SurahMeta(103, "العصر", "Al-Asr", "The Declining Day", 3, "Meccan", 0.8f),
            SurahMeta(104, "الهمزة", "Al-Humaza", "The Traducer", 9, "Meccan", 0.9f),
            SurahMeta(105, "الفيل", "Al-Fil", "The Elephant", 5, "Meccan", 0.8f),
            SurahMeta(106, "قريش", "Quraysh", "Quraysh", 4, "Meccan", 0.8f),
            SurahMeta(107, "الماعون", "Al-Ma'un", "The Small Kindnesses", 7, "Meccan", 0.9f),
            SurahMeta(108, "الكوثر", "Al-Kawthar", "The Abundance", 3, "Meccan", 0.8f),
            SurahMeta(109, "الكافرون", "Al-Kafirun", "The Disbelievers", 6, "Meccan", 0.9f),
            SurahMeta(110, "النصر", "An-Nasr", "The Divine Support", 3, "Medinan", 0.8f),
            SurahMeta(111, "المسد", "Al-Masad", "The Palm Fiber", 5, "Meccan", 0.8f),
            SurahMeta(112, "الإخلاص", "Al-Ikhlas", "The Sincerity", 4, "Meccan", 0.8f),
            SurahMeta(113, "الفلق", "Al-Falaq", "The Daybreak", 5, "Meccan", 0.8f),
            SurahMeta(114, "الناس", "An-Nas", "Mankind", 6, "Meccan", 0.8f)
        )
    }
}

/**
 * Internal helper data class for surah metadata.
 */
internal data class SurahMeta(
    val number: Int,
    val name: String,
    val english: String,
    val translation: String,
    val ayahs: Int,
    val type: String,
    val difficulty: Float
)
