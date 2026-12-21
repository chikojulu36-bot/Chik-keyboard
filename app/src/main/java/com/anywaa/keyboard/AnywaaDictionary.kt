package com.anywaa.keyboard

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.text.Normalizer
import java.util.EnumMap
import java.util.Locale
import kotlin.math.abs
import kotlin.math.min

data class AnywaaSuggestion(
    val word: String,
    val isAutoCorrect: Boolean = false
)

data class PersonalWordEntry(
    val word: String,
    val note: String
)

/**
 * Lightweight, 100% on-device multilingual dictionary and bigram predictor
 * supporting Anywaa, English, and Amharic (አማርኛ):
 * 1. Prefix completion for Anywaa (ä, ë, ï, ö, ø, dh, th, nh, ng, ny, j), English, and Amharic.
 * 2. Diacritic-tolerant and edit-distance auto-correction for Anywaa and English,
 *    plus Fidel consonant-stem matching for Amharic (e.g., typing base "ሰ" predicts "ሰላም").
 * 3. Next-word prediction from curated phrases + local per-language user input patterns.
 * 4. On-device personal dictionary persistence synced with assets/anywaa_app_data.json.
 */
class AnywaaDictionary {

    data class WordEntry(
        val word: String,
        val baseRank: Int
    ) {
        val folded: String = foldToPlainLatin(word)
        val normalizedLower: String = normalizeLower(word)
        val amharicStem: String = toAmharicBaseStem(word)
    }

    companion object {
        private const val KEY_USER_DICTIONARY = "personal_dictionary_json"
        private const val KEY_BUNDLE_SEEDED = "bundle_asset_seeded_v1"

        fun normalizeLower(raw: String): String {
            return Normalizer.normalize(raw.trim(), Normalizer.Form.NFC)
                .lowercase(Locale.ROOT)
        }

        fun foldToPlainLatin(raw: String): String {
            val nfc = normalizeLower(raw)
            val sb = StringBuilder(nfc.length)
            for (ch in nfc) {
                when (ch) {
                    'ä' -> sb.append('a')
                    'ë' -> sb.append('e')
                    'ï' -> sb.append('i')
                    'ö', 'ø' -> sb.append('o')
                    else -> sb.append(ch)
                }
            }
            return sb.toString()
        }

        fun levenshteinDistance(a: String, b: String): Int {
            if (a == b) return 0
            if (a.isEmpty()) return b.length
            if (b.isEmpty()) return a.length
            if (abs(a.length - b.length) > 3) return 4

            var prev = IntArray(b.length + 1) { it }
            var curr = IntArray(b.length + 1)

            for (i in 1..a.length) {
                curr[0] = i
                for (j in 1..b.length) {
                    val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                    curr[j] = min(
                        min(curr[j - 1] + 1, prev[j] + 1),
                        prev[j - 1] + cost
                    )
                }
                val tmp = prev
                prev = curr
                curr = tmp
            }
            return prev[b.length]
        }

        val builtInWords: List<String> = listOf(
            "Anywaa", "Dha", "Køø", "Bëëttö", "Määt", "Wëël", "Lïng", "Mana", "Beer",
            "Jøøk", "Nyikang", "Gilo", "Baro", "Akobo", "Alwero", "Gambella", "Piny",
            "Kwaaro", "Nyieya", "Cïëng", "Othoo", "Këël", "Bääng", "Dïïl", "Gøøc",
            "Këëc", "Lëëc", "Mëëc", "Ngaat", "Nhiaal", "Nyïïr", "Thøøth", "Wïïc",
            "Yïïth", "Abïï", "Adøøng", "Agwäät", "Akëël", "Alëëng", "Amääl", "Apäät",
            "Atëëk", "Awäät", "Ayïïm", "Bäät", "Cääng", "Cïïth", "Dääng", "Dhääng",
            "Dhøøk", "Dïïr", "Gäät", "Gïïr", "Jääng", "Jïïr", "Kääl", "Kïïr",
            "Läät", "Lïïr", "Määng", "Mïïr", "Nääng", "Ngäät", "Nhääng", "Nyääng",
            "Päät", "Pïïr", "Räät", "Rïïr", "Täät", "Thääng", "Thïïr", "Wäät", "Yäät"
        )

        val longPressMap: Map<String, List<String>> = mapOf(
            "a" to listOf("ä", "á", "à", "â", "æ"),
            "ä" to listOf("a", "á", "à"),
            "e" to listOf("ë", "é", "è", "ê"),
            "ë" to listOf("e", "é", "è"),
            "i" to listOf("ï", "í", "ì", "î"),
            "ï" to listOf("i", "í", "ì"),
            "o" to listOf("ö", "ø", "ó", "ò", "ô"),
            "ö" to listOf("o", "ø", "ó"),
            "ø" to listOf("o", "ö", "ó"),
            "u" to listOf("ü", "ú", "ù", "û"),
            "d" to listOf("dh", "đ"),
            "dh" to listOf("d", "ð"),
            "t" to listOf("th", "þ"),
            "th" to listOf("t", "þ"),
            "n" to listOf("ng", "nh", "ny", "ñ"),
            "ng" to listOf("n", "nh", "ny"),
            "nh" to listOf("n", "ng", "ny"),
            "ny" to listOf("n", "ng", "nh"),
            "c" to listOf("ç", "č"),
            "s" to listOf("š", "ß"),
            "." to listOf(",", "?", "!", "'", "\"", ":", ";", "-", "/")
        )

        val amharicFamilies: Map<String, List<String>> = linkedMapOf(
            "ሀ" to listOf("ሀ", "ሁ", "ሂ", "ሃ", "ሄ", "ህ", "ሆ"),
            "ለ" to listOf("ለ", "ሉ", "ሊ", "ላ", "ሌ", "ል", "ሎ", "ሏ"),
            "ሐ" to listOf("ሐ", "ሑ", "ሒ", "ሓ", "ሔ", "ሕ", "ሖ", "ሗ"),
            "መ" to listOf("መ", "ሙ", "ሚ", "ማ", "ሜ", "ም", "ሞ", "ሟ"),
            "ሠ" to listOf("ሠ", "ሡ", "ሢ", "ሣ", "ሤ", "ሥ", "ሦ", "ሧ"),
            "ረ" to listOf("ረ", "ሩ", "ሪ", "ራ", "ሬ", "ር", "ሮ", "ሯ"),
            "ሰ" to listOf("ሰ", "ሱ", "ሲ", "ሳ", "ሴ", "ስ", "ሶ", "ሷ"),
            "ሸ" to listOf("ሸ", "ሹ", "ሺ", "ሻ", "ሼ", "ሽ", "ሾ", "ሿ"),
            "ቀ" to listOf("ቀ", "ቁ", "ቂ", "ቃ", "ቄ", "ቅ", "ቆ", "ቈ", "ቋ"),
            "በ" to listOf("በ", "ቡ", "ቢ", "ባ", "ቤ", "ብ", "ቦ", "ቧ"),
            "ቨ" to listOf("ቨ", "ቩ", "ቪ", "ቫ", "ቬ", "ቭ", "ቮ", "ቯ"),
            "ተ" to listOf("ተ", "ቱ", "ቲ", "ታ", "ቴ", "ት", "ቶ", "ቷ"),
            "ቸ" to listOf("ቸ", "ቹ", "ቺ", "ቻ", "ቼ", "ች", "ቾ", "ቿ"),
            "ኀ" to listOf("ኀ", "ኁ", "ኂ", "ኃ", "ኄ", "ኅ", "ኆ", "ኈ"),
            "ነ" to listOf("ነ", "ኑ", "ኒ", "ና", "ኔ", "ን", "ኖ", "ኗ"),
            "ኘ" to listOf("ኘ", "ኙ", "ኚ", "ኛ", "ኜ", "ኝ", "ኞ", "ኟ"),
            "አ" to listOf("አ", "ኡ", "ኢ", "ኣ", "ኤ", "እ", "ኦ", "ኧ"),
            "ከ" to listOf("ከ", "ኩ", "ኪ", "ካ", "ኬ", "ክ", "ኮ", "ኰ", "ኳ"),
            "ኸ" to listOf("ኸ", "ኹ", "ኺ", "ኻ", "ኼ", "ኽ", "ኾ"),
            "ወ" to listOf("ወ", "ዉ", "ዊ", "ዋ", "ዌ", "ው", "ዎ"),
            "ዐ" to listOf("ዐ", "ዑ", "ዒ", "ዓ", "ዔ", "ዕ", "ዖ"),
            "ዘ" to listOf("ዘ", "ዙ", "ዚ", "ዛ", "ዜ", "ዝ", "ዞ", "ዟ"),
            "ዠ" to listOf("ዠ", "ዡ", "ዢ", "ዣ", "ዤ", "ዥ", "ዦ", "ዧ"),
            "የ" to listOf("የ", "ዩ", "ዪ", "ያ", "ዬ", "ይ", "ዮ"),
            "ደ" to listOf("ደ", "ዱ", "ዲ", "ዳ", "ዴ", "ድ", "ዶ", "ዷ"),
            "ጀ" to listOf("ጀ", "ጁ", "ጂ", "ጃ", "ጄ", "ጅ", "ጆ", "ጇ"),
            "ገ" to listOf("ገ", "ጉ", "ጊ", "ጋ", "ጌ", "ግ", "ጎ", "ጐ", "ጓ"),
            "ጠ" to listOf("ጠ", "ጡ", "ጢ", "ጣ", "ጤ", "ጥ", "ጦ", "ጧ"),
            "ጨ" to listOf("ጨ", "ጩ", "ጪ", "ጫ", "ጬ", "ጭ", "ጮ", "ጯ"),
            "ጰ" to listOf("ጰ", "ጱ", "ጲ", "ጳ", "ጴ", "ጵ", "ጶ", "ጷ"),
            "ጸ" to listOf("ጸ", "ጹ", "ጺ", "ጻ", "ጼ", "ጽ", "ጾ", "ጿ"),
            "ፀ" to listOf("ፀ", "ፁ", "ፂ", "ፃ", "ፄ", "ፅ", "ፆ"),
            "ፈ" to listOf("ፈ", "ፉ", "ፊ", "ፋ", "ፌ", "ፍ", "ፎ", "ፏ"),
            "ፐ" to listOf("ፐ", "ፑ", "ፒ", "ፓ", "ፔ", "ፕ", "ፖ", "ፗ")
        )

        private val amharicCharToBase: Map<Char, Char> = buildMap {
            for ((base, variants) in amharicFamilies) {
                val baseChar = base.first()
                for (variant in variants) {
                    put(variant.first(), baseChar)
                }
            }
        }

        fun toAmharicBaseStem(raw: String): String {
            val clean = Normalizer.normalize(raw.trim(), Normalizer.Form.NFC)
            if (clean.isEmpty()) return ""
            val sb = StringBuilder(clean.length)
            for (ch in clean) {
                sb.append(amharicCharToBase[ch] ?: ch)
            }
            return sb.toString()
        }

        fun getSuggestions(prefix: String, customWords: List<String> = emptyList()): List<String> {
            val clean = prefix.trim()
            if (clean.isEmpty()) return listOf("Dha Anywaa", "Bëëttö", "Määt")

            val allWords = (customWords + builtInWords).distinctBy { it.lowercase(Locale.ROOT) }
            val matches = allWords.filter { it.startsWith(clean, ignoreCase = true) }
                .sortedWith(compareBy({ !it.equals(clean, ignoreCase = true) }, { it.length }))
                .take(3)
                .map { match ->
                    when {
                        clean.all { it.isUpperCase() } && clean.length > 1 -> match.uppercase(Locale.ROOT)
                        clean.first().isUpperCase() -> match.replaceFirstChar { it.titlecase(Locale.ROOT) }
                        else -> match
                    }
                }

            return matches.ifEmpty { listOf(clean) }
        }

        private val PRIMARY_CORE_WORDS: List<WordEntry> = listOf(
            "määthö", "Dha", "Anywaa", "bëët", "dhano", "nyilaal", "nyïm", "nhiääl",
            "ngøm", "øt", "pï", "cääm", "køø", "jï", "wää", "yï", "yïn", "an",
            "en", "wö", "gï", "mër", "nëën", "kää", "bøøt", "pääc", "cëëng",
            "piny", "tëëng", "dïër", "gøø", "lääm", "mar", "jök", "bä", "nø",
            "dhö", "thö", "ngää", "kï", "tïï", "wël", "kïï", "døø", "bøø",
            "lëë", "rëë", "møø", "pøø", "tøø", "wëë", "nyøø", "nhøø", "dhøø",
            "thøø", "gïï", "jïï", "akïëc", "acïël", "arïëw", "adäk", "angwëën",
            "abïïc", "abïcïël", "abïrïëw", "abïdäk", "abïngwëën", "apä̈r",
            "määc", "bëër", "cwïï", "dïït", "lëëc", "nyïï", "thïï", "ngïï",
            "wïï", "yïï", "rïï", "kïr", "pïï", "øø", "mïï"
        ).mapIndexed { idx, w ->
            WordEntry(word = Normalizer.normalize(w, Normalizer.Form.NFC), baseRank = 100 - idx)
        }

        private val CORE_WORDS: List<WordEntry> = (
            PRIMARY_CORE_WORDS + builtInWords.map { w ->
                WordEntry(word = Normalizer.normalize(w, Normalizer.Form.NFC), baseRank = 10)
            }
        ).distinctBy { it.folded }

        private val ENGLISH_CORE_WORDS: List<WordEntry> = listOf(
            "the", "be", "to", "of", "and", "a", "in", "that", "have", "I",
            "it", "for", "not", "on", "with", "he", "as", "you", "do", "at",
            "this", "but", "his", "by", "from", "they", "we", "say", "her", "she",
            "or", "an", "will", "my", "one", "all", "would", "there", "their", "what",
            "so", "up", "out", "if", "about", "who", "get", "which", "go", "me",
            "when", "make", "can", "like", "time", "no", "just", "him", "know", "take",
            "people", "into", "year", "your", "good", "some", "could", "them", "see", "other",
            "than", "then", "now", "look", "only", "come", "its", "over", "think", "also",
            "back", "after", "use", "two", "how", "our", "work", "first", "well", "way",
            "even", "new", "want", "because", "any", "these", "give", "day", "most", "us",
            "hello", "hi", "hey", "thanks", "thank", "please", "sorry", "yes", "okay", "morning",
            "afternoon", "evening", "night", "today", "tomorrow", "yesterday", "friend", "friends",
            "family", "home", "house", "school", "class", "teacher", "student", "water", "food",
            "coffee", "tea", "phone", "message", "text", "call", "send", "share", "write",
            "read", "type", "typing", "keyboard", "language", "Anywaa", "Amharic", "English",
            "Gambella", "Ethiopia", "great", "nice", "happy", "love", "welcome", "help", "need",
            "where", "why", "much", "very", "really", "here", "soon", "later", "right", "sure",
            "best", "hope", "stay", "safe", "bless", "meeting", "church", "market", "city",
            "town", "river", "book", "paper", "number", "name", "email", "photo", "video",
            "music", "don't", "can't", "won't", "I'm", "it's", "you're", "we're", "they're", "didn't"
        ).mapIndexed { idx, w ->
            WordEntry(word = w, baseRank = (200 - idx).coerceAtLeast(10))
        }

        private val AMHARIC_CORE_WORDS: List<WordEntry> = listOf(
            "ሰላም", "አማርኛ", "እንደምን", "ነህ", "ነሽ", "ናችሁ", "አለህ", "አለሽ", "አለሁ", "ደህና",
            "ነኝ", "አመሰግናለሁ", "በጣም", "ጥሩ", "መልካም", "ቀን", "ጠዋት", "ምሽት", "ሌሊት",
            "ኢትዮጵያ", "ጋምቤላ", "አዲስ", "አበባ", "ቤተሰብ", "ጓደኛ", "ጓደኞቼ", "እባክህ", "እባክሽ",
            "እባክዎ", "አዎ", "አይ", "እሺ", "ዛሬ", "ነገ", "ትናንት", "አሁን", "በኋላ", "ቶሎ", "ውሃ",
            "ምግብ", "እንጀራ", "ቡና", "ሻይ", "ፍቅር", "ሰው", "ሰዎች", "ልጅ", "ልጆች", "እናት", "አባት",
            "ወንድም", "እህት", "ቤት", "ስራ", "ትምህርት", "ትምህርትቤት", "መጽሐፍ", "ስልክ", "መልእክት",
            "ይቅርታ", "ምን", "ማን", "የት", "መቼ", "ለምን", "እንዴት", "ስንት", "እኔ", "አንተ", "አንቺ",
            "እሱ", "እሷ", "እኛ", "እናንተ", "እነሱ", "ይህ", "ያ", "እዚህ", "እዚያ", "ትንሽ", "ትልቅ",
            "ቆንጆ", "ደስ", "ይላል", "ነው", "ናት", "ናቸው", "አለ", "የለም", "ሆነ", "ሄደ", "መጣ",
            "ሰጠ", "ወሰደ", "ነገረ", "ጻፈ", "አነበበ", "ተማረ", "ፈለገ", "ወደደ", "ቻለ", "ገባ", "ወጣ",
            "ብር", "ብዙ", "ሁሉ", "ሁሉም", "ብቻ", "ጋር", "ውስጥ", "ላይ", "ታች", "ወንዝ", "ሀገር",
            "ከተማ", "መንገድ", "ሰዓት", "ዓመት", "ወር", "ሳምንት", "እግዚአብሔር", "ይመስገን", "አሜን",
            "እንኳን", "መጣህ", "መጣሽ", "ዋል", "እደር", "በላ", "ጠጣ", "አየ", "ሰማ", "አወቀ", "ኪቦርድ"
        ).mapIndexed { idx, w ->
            WordEntry(word = Normalizer.normalize(w, Normalizer.Form.NFC), baseRank = (200 - idx).coerceAtLeast(10))
        }

        private val NEXT_WORD_PATTERNS: Map<String, List<String>> = mapOf(
            "määthö" to listOf("jï", "bëët", "dhano", "Anywaa"),
            "dha" to listOf("Anywaa", "määthö", "pääc", "mar"),
            "anywaa" to listOf("bëët", "pääc", "køø", "lääm"),
            "an" to listOf("mër", "køø", "nëën", "cääm"),
            "yïn" to listOf("bëët", "køø", "nëën", "mër"),
            "en" to listOf("bëët", "køø", "cääm", "øt"),
            "wö" to listOf("wää", "køø", "bëët", "pääc"),
            "køø" to listOf("bëët", "pï", "cääm", "øt"),
            "wää" to listOf("pääc", "øt", "kää", "cääm"),
            "dhano" to listOf("bëët", "mër", "Anywaa", "pääc"),
            "nyilaal" to listOf("bëët", "køø", "nëën", "cääm"),
            "bëët" to listOf("pääc", "dhano", "määthö", "piny"),
            "jï" to listOf("yïn", "bëët", "Anywaa", "dhano"),
            "mër" to listOf("pääc", "dhano", "Anywaa", "bëët")
        )

        private val ENGLISH_NEXT_WORD_PATTERNS: Map<String, List<String>> = mapOf(
            "hello" to listOf("everyone", "friend", "there"),
            "hi" to listOf("there", "friend", "everyone"),
            "how" to listOf("are", "is", "do"),
            "are" to listOf("you", "we", "they"),
            "thank" to listOf("you", "everyone", "God"),
            "thanks" to listOf("so", "for", "everyone"),
            "good" to listOf("morning", "afternoon", "day"),
            "i" to listOf("am", "have", "will"),
            "see" to listOf("you", "soon", "them"),
            "please" to listOf("send", "help", "call"),
            "have" to listOf("a", "you", "to"),
            "a" to listOf("good", "great", "nice"),
            "on" to listOf("the", "my", "time"),
            "what" to listOf("is", "are", "do"),
            "where" to listOf("are", "is", "do"),
            "let" to listOf("me", "us", "them"),
            "my" to listOf("friend", "family", "phone")
        )

        private val AMHARIC_NEXT_WORD_PATTERNS: Map<String, List<String>> = mapOf(
            "ሰላም" to listOf("ነህ", "ነሽ", "ለሁሉም"),
            "እንደምን" to listOf("ነህ", "ነሽ", "አለህ"),
            "ደህና" to listOf("ነኝ", "ዋል", "እደር"),
            "በጣም" to listOf("ጥሩ", "አመሰግናለሁ", "ደስ"),
            "መልካም" to listOf("ቀን", "ጠዋት", "ምሽት"),
            "አዲስ" to listOf("አበባ", "ቀን", "ዓመት"),
            "እንኳን" to listOf("ደህና", "መጣህ", "መጣሽ"),
            "እግዚአብሔር" to listOf("ይመስገን", "አሜን", "ይርዳን"),
            "ዛሬ" to listOf("ቀን", "ጠዋት", "ምሽት"),
            "ነገ" to listOf("ጠዋት", "በኋላ", "ቀን"),
            "እባክህ" to listOf("ንገረኝ", "ላክልኝ", "ስጠኝ"),
            "እኔ" to listOf("ደህና", "ነኝ", "አለሁ"),
            "ደስ" to listOf("ይላል", "አለኝ", "ብሎኛል"),
            "ኢትዮጵያ" to listOf("ጋምቤላ", "አዲስ", "ውስጥ")
        )

        private val ENGLISH_TYPO_FIXES: Map<String, String> = mapOf(
            "teh" to "the",
            "hte" to "the",
            "adn" to "and",
            "nad" to "and",
            "taht" to "that",
            "wiht" to "with",
            "thansk" to "thanks",
            "thnaks" to "thanks",
            "helo" to "hello",
            "helllo" to "hello",
            "yuo" to "you",
            "oyu" to "you",
            "im" to "I'm",
            "dont" to "don't",
            "cant" to "can't",
            "wont" to "won't",
            "didnt" to "didn't",
            "youre" to "you're",
            "theyre" to "they're",
            "mesage" to "message",
            "keybord" to "keyboard",
            "langauge" to "language",
            "todya" to "today",
            "tomorow" to "tomorrow",
            "freind" to "friend",
            "famly" to "family",
            "plase" to "please",
            "plese" to "please"
        )

        private val DEFAULT_STARTERS = listOf("Määthö", "Dha", "Anywaa")
        private val ENGLISH_DEFAULT_STARTERS = listOf("Hello", "How", "Thank")
        private val AMHARIC_DEFAULT_STARTERS = listOf("ሰላም", "እንደምን", "በጣም")

        private fun isEthiopic(raw: String): Boolean {
            return raw.any { ch -> ch in '\u1200'..'\u137F' }
        }

        private fun isPlainAsciiWord(raw: String): Boolean {
            return raw.isNotEmpty() && raw.all { ch -> ch in 'a'..'z' || ch in 'A'..'Z' || ch == '\'' || ch == '’' }
        }
    }

    private val entriesByFolded = CORE_WORDS.associateBy { it.folded }.toMutableMap()
    private val englishEntriesByLower = ENGLISH_CORE_WORDS.associateBy { it.normalizedLower }.toMutableMap()
    private val amharicEntriesByWord = AMHARIC_CORE_WORDS.associateBy { it.word }.toMutableMap()

    private val wordFrequency: MutableMap<KeyboardLanguage, MutableMap<String, Int>> =
        EnumMap(KeyboardLanguage::class.java)
    private val bigramCounts: MutableMap<KeyboardLanguage, MutableMap<String, MutableMap<String, Int>>> =
        EnumMap(KeyboardLanguage::class.java)
    private val personalEntries = mutableListOf<PersonalWordEntry>()

    init {
        KeyboardLanguage.entries.forEach { lang ->
            wordFrequency[lang] = mutableMapOf()
            bigramCounts[lang] = mutableMapOf()
        }
    }

    /**
     * Loads unified initial settings & personal dictionary entries from assets/anywaa_app_data.json
     * into private SharedPreferences on first run, and merges saved user words into memory.
     */
    fun loadOnDeviceStore(context: Context) {
        val prefs = context.getSharedPreferences(AnywaaInputMethodService.PREFS_NAME, Context.MODE_PRIVATE)
        if (!prefs.getBoolean(KEY_BUNDLE_SEEDED, false)) {
            seedFromBundledAsset(context, prefs)
        }
        reloadPersonalEntries(context)
    }

    private fun seedFromBundledAsset(context: Context, prefs: android.content.SharedPreferences) {
        try {
            val raw = context.assets.open("anywaa_app_data.json").bufferedReader().use { it.readText() }
            val root = JSONObject(raw)
            val editor = prefs.edit()

            val settings = root.optJSONObject("settings")
            if (settings != null) {
                settings.optString("activeLanguage").takeIf { it.isNotBlank() }?.let {
                    editor.putString(AnywaaInputMethodService.KEY_LANGUAGE, it)
                }
                settings.optString("keyboardTheme").takeIf { it.isNotBlank() }?.let {
                    editor.putString(AnywaaInputMethodService.KEY_THEME, it)
                }
                if (settings.has("keyLabelFontSizePx")) {
                    editor.putInt(
                        AnywaaInputMethodService.KEY_FONT_SIZE_SP,
                        settings.optInt("keyLabelFontSizePx", 15).coerceIn(12, 22)
                    )
                }
                if (settings.has("hapticEnabled")) {
                    editor.putBoolean(AnywaaInputMethodService.KEY_HAPTIC, settings.optBoolean("hapticEnabled", true))
                }
                settings.optString("hapticIntensity").takeIf { it.isNotBlank() }?.let {
                    editor.putString(AnywaaInputMethodService.KEY_HAPTIC_INTENSITY, it)
                }
                if (settings.has("clickSoundEnabled")) {
                    editor.putBoolean(AnywaaInputMethodService.KEY_CLICK_SOUND, settings.optBoolean("clickSoundEnabled", true))
                }
                if (settings.has("autoCorrectEnabled")) {
                    editor.putBoolean(AnywaaInputMethodService.KEY_AUTO_CORRECT, settings.optBoolean("autoCorrectEnabled", true))
                }
            }

            val dictArray = root.optJSONArray("personalDictionary")
            if (dictArray != null) {
                editor.putString(KEY_USER_DICTIONARY, dictArray.toString())
            }
            editor.putBoolean(KEY_BUNDLE_SEEDED, true)
            editor.apply()
        } catch (_: Exception) {
            prefs.edit().putBoolean(KEY_BUNDLE_SEEDED, true).apply()
        }
    }

    fun reloadPersonalEntries(context: Context) {
        val prefs = context.getSharedPreferences(AnywaaInputMethodService.PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_USER_DICTIONARY, "[]") ?: "[]"
        personalEntries.clear()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val word = Normalizer.normalize(obj.optString("word").trim(), Normalizer.Form.NFC)
                val note = obj.optString("note", "Custom word")
                if (word.isNotEmpty()) {
                    personalEntries.add(PersonalWordEntry(word, note))
                    registerCustomTokens(word)
                }
            }
        } catch (_: Exception) {
        }
    }

    private fun registerCustomTokens(phrase: String) {
        for (token in phrase.split(Regex("\\s+"))) {
            val clean = Normalizer.normalize(token.trim(), Normalizer.Form.NFC)
            if (clean.length >= 2) {
                when {
                    isEthiopic(clean) -> amharicEntriesByWord[clean] = WordEntry(word = clean, baseRank = 240)
                    else -> {
                        entriesByFolded[foldToPlainLatin(clean)] = WordEntry(word = clean, baseRank = 140)
                        if (isPlainAsciiWord(clean)) {
                            englishEntriesByLower[normalizeLower(clean)] = WordEntry(word = clean, baseRank = 240)
                        }
                    }
                }
            }
        }
    }

    fun getPersonalEntries(): List<PersonalWordEntry> = personalEntries.toList()

    fun addPersonalEntry(context: Context, word: String, note: String = "Custom local word") {
        val clean = Normalizer.normalize(word.trim(), Normalizer.Form.NFC)
        if (clean.isEmpty()) return
        val cleanNote = note.trim().ifEmpty { "Custom local word" }

        personalEntries.removeAll { normalizeLower(it.word) == normalizeLower(clean) }
        personalEntries.add(0, PersonalWordEntry(clean, cleanNote))
        registerCustomTokens(clean)
        savePersonalEntries(context)
    }

    fun removePersonalEntry(context: Context, word: String) {
        personalEntries.removeAll { normalizeLower(it.word) == normalizeLower(word) }
        savePersonalEntries(context)
    }

    private fun savePersonalEntries(context: Context) {
        val arr = JSONArray()
        for (entry in personalEntries) {
            arr.put(JSONObject().apply {
                put("word", entry.word)
                put("note", entry.note)
            })
        }
        context.getSharedPreferences(AnywaaInputMethodService.PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_USER_DICTIONARY, arr.toString())
            .apply()
    }

    /**
     * Records a committed word and optional preceding word purely in memory on-device
     * to adapt next-word suggestions to the speaker's own vocabulary and phrasing.
     */
    fun recordUserWord(
        word: String,
        previousWord: String? = null,
        language: KeyboardLanguage = KeyboardLanguage.ANYWAA
    ) {
        val clean = Normalizer.normalize(word.trim(), Normalizer.Form.NFC)
        if (clean.length < 2) return

        val freqMap = wordFrequency.getOrPut(language) { mutableMapOf() }
        val langBigramMap = bigramCounts.getOrPut(language) { mutableMapOf() }

        val wordKey = if (language == KeyboardLanguage.AMHARIC) clean else normalizeLower(clean)
        freqMap[wordKey] = (freqMap[wordKey] ?: 0) + 1

        when (language) {
            KeyboardLanguage.ANYWAA -> {
                val folded = foldToPlainLatin(clean)
                if (!entriesByFolded.containsKey(folded)) {
                    entriesByFolded[folded] = WordEntry(word = clean, baseRank = 20)
                }
            }
            KeyboardLanguage.ENGLISH -> {
                if (!englishEntriesByLower.containsKey(wordKey)) {
                    englishEntriesByLower[wordKey] = WordEntry(word = clean, baseRank = 20)
                }
            }
            KeyboardLanguage.AMHARIC -> {
                if (!amharicEntriesByWord.containsKey(clean)) {
                    amharicEntriesByWord[clean] = WordEntry(word = clean, baseRank = 20)
                }
            }
        }

        val prevKey = previousWord
            ?.let { Normalizer.normalize(it.trim(), Normalizer.Form.NFC) }
            ?.takeIf { it.length >= 2 }
            ?.let { if (language == KeyboardLanguage.AMHARIC) it else normalizeLower(it) }

        if (prevKey != null) {
            val followers = langBigramMap.getOrPut(prevKey) { mutableMapOf() }
            followers[clean] = (followers[clean] ?: 0) + 1
        }
    }

    /**
     * Returns up to [maxResults] predictions in [language] (Anywaa, English, or Amharic).
     */
    fun suggestWords(
        currentPrefix: String,
        previousWord: String? = null,
        maxResults: Int = 3,
        language: KeyboardLanguage = KeyboardLanguage.ANYWAA
    ): List<AnywaaSuggestion> {
        val prefixTrimmed = Normalizer.normalize(currentPrefix.trim(), Normalizer.Form.NFC)
        if (prefixTrimmed.isEmpty()) {
            return suggestNextWords(previousWord, maxResults, language)
        }

        return when (language) {
            KeyboardLanguage.ANYWAA -> suggestAnywaaWords(prefixTrimmed, previousWord, maxResults)
            KeyboardLanguage.ENGLISH -> suggestEnglishWords(prefixTrimmed, previousWord, maxResults)
            KeyboardLanguage.AMHARIC -> suggestAmharicWords(prefixTrimmed, previousWord, maxResults)
        }
    }

    private fun suggestAnywaaWords(
        prefixTrimmed: String,
        previousWord: String?,
        maxResults: Int
    ): List<AnywaaSuggestion> {
        val prefixLower = normalizeLower(prefixTrimmed)
        val prefixFolded = foldToPlainLatin(prefixTrimmed)
        val freqMap = wordFrequency[KeyboardLanguage.ANYWAA].orEmpty()

        data class ScoredCandidate(val word: String, val score: Int, val isCorrection: Boolean)

        val candidates = mutableListOf<ScoredCandidate>()
        for (entry in entriesByFolded.values) {
            val freqBoost = (freqMap[entry.normalizedLower] ?: 0) * 18
            val nextBoost = if (previousWord != null &&
                NEXT_WORD_PATTERNS[normalizeLower(previousWord)]?.any {
                    normalizeLower(it) == entry.normalizedLower
                } == true
            ) 25 else 0

            when {
                entry.normalizedLower == prefixLower -> {
                    candidates.add(ScoredCandidate(entry.word, 1000 + entry.baseRank + freqBoost, false))
                }
                entry.folded == prefixFolded -> {
                    candidates.add(ScoredCandidate(entry.word, 950 + entry.baseRank + freqBoost + nextBoost, true))
                }
                entry.normalizedLower.startsWith(prefixLower) -> {
                    candidates.add(ScoredCandidate(entry.word, 800 + entry.baseRank + freqBoost + nextBoost, false))
                }
                entry.folded.startsWith(prefixFolded) -> {
                    candidates.add(ScoredCandidate(entry.word, 720 + entry.baseRank + freqBoost + nextBoost, true))
                }
                prefixFolded.length >= 3 -> {
                    val dist = levenshteinDistance(prefixFolded, entry.folded)
                    val maxAllowed = if (prefixFolded.length >= 5) 2 else 1
                    if (dist in 1..maxAllowed) {
                        val score = 500 - (dist * 110) + entry.baseRank + freqBoost + nextBoost
                        candidates.add(ScoredCandidate(entry.word, score, true))
                    }
                }
            }
        }

        return candidates
            .sortedByDescending { it.score }
            .distinctBy { normalizeLower(it.word) }
            .take(maxResults)
            .map { cand ->
                AnywaaSuggestion(
                    word = matchCasing(cand.word, prefixTrimmed),
                    isAutoCorrect = cand.isCorrection
                )
            }
    }

    private fun suggestEnglishWords(
        prefixTrimmed: String,
        previousWord: String?,
        maxResults: Int
    ): List<AnywaaSuggestion> {
        val prefixLower = normalizeLower(prefixTrimmed)
        val freqMap = wordFrequency[KeyboardLanguage.ENGLISH].orEmpty()

        data class ScoredCandidate(val word: String, val score: Int, val isCorrection: Boolean)

        val candidates = mutableListOf<ScoredCandidate>()
        ENGLISH_TYPO_FIXES[prefixLower]?.let { fixed ->
            candidates.add(ScoredCandidate(fixed, 1200, true))
        }

        val prevLower = previousWord?.let { normalizeLower(it) }
        val prevHints = prevLower?.let { ENGLISH_NEXT_WORD_PATTERNS[it] }.orEmpty()

        for (entry in englishEntriesByLower.values) {
            val freqBoost = (freqMap[entry.normalizedLower] ?: 0) * 18
            val nextBoost = if (prevHints.any { normalizeLower(it) == entry.normalizedLower }) 25 else 0

            when {
                entry.normalizedLower == prefixLower -> {
                    candidates.add(ScoredCandidate(entry.word, 1000 + entry.baseRank + freqBoost, false))
                }
                entry.normalizedLower.startsWith(prefixLower) -> {
                    candidates.add(
                        ScoredCandidate(
                            entry.word,
                            820 + entry.baseRank + freqBoost + nextBoost - entry.word.length,
                            false
                        )
                    )
                }
                prefixLower.length >= 3 -> {
                    val dist = levenshteinDistance(prefixLower, entry.normalizedLower)
                    val maxAllowed = if (prefixLower.length >= 5) 2 else 1
                    if (dist in 1..maxAllowed) {
                        val score = 520 - (dist * 120) + entry.baseRank + freqBoost + nextBoost
                        candidates.add(ScoredCandidate(entry.word, score, true))
                    }
                }
            }
        }

        val results = candidates
            .sortedByDescending { it.score }
            .distinctBy { normalizeLower(it.word) }
            .take(maxResults)
            .map { cand ->
                val cased = if (cand.word.contains("'")) cand.word else matchCasing(cand.word, prefixTrimmed)
                AnywaaSuggestion(word = cased, isAutoCorrect = cand.isCorrection)
            }
            .toMutableList()

        for (starter in ENGLISH_DEFAULT_STARTERS) {
            if (results.size >= maxResults) break
            if (results.none { normalizeLower(it.word) == normalizeLower(starter) }) {
                results.add(AnywaaSuggestion(word = starter, isAutoCorrect = false))
            }
        }
        return results
    }

    private fun suggestAmharicWords(
        prefixTrimmed: String,
        previousWord: String?,
        maxResults: Int
    ): List<AnywaaSuggestion> {
        val prefixStem = toAmharicBaseStem(prefixTrimmed)
        val freqMap = wordFrequency[KeyboardLanguage.AMHARIC].orEmpty()
        val prevHints = previousWord?.let { AMHARIC_NEXT_WORD_PATTERNS[it.trim()] }.orEmpty()

        data class ScoredCandidate(val word: String, val score: Int)

        val candidates = mutableListOf<ScoredCandidate>()
        for (entry in amharicEntriesByWord.values) {
            val freqBoost = (freqMap[entry.word] ?: 0) * 18
            val nextBoost = if (prevHints.contains(entry.word)) 25 else 0

            when {
                entry.word == prefixTrimmed -> {
                    candidates.add(ScoredCandidate(entry.word, 1100 + entry.baseRank + freqBoost))
                }
                entry.word.startsWith(prefixTrimmed) -> {
                    candidates.add(
                        ScoredCandidate(entry.word, 900 + entry.baseRank + freqBoost + nextBoost - entry.word.length)
                    )
                }
                prefixStem.isNotEmpty() && entry.amharicStem.startsWith(prefixStem) -> {
                    candidates.add(
                        ScoredCandidate(entry.word, 720 + entry.baseRank + freqBoost + nextBoost - entry.word.length)
                    )
                }
            }
        }

        val results = candidates
            .sortedByDescending { it.score }
            .distinctBy { it.word }
            .take(maxResults)
            .map { AnywaaSuggestion(word = it.word, isAutoCorrect = false) }
            .toMutableList()

        for (starter in AMHARIC_DEFAULT_STARTERS) {
            if (results.size >= maxResults) break
            if (results.none { it.word == starter }) {
                results.add(AnywaaSuggestion(word = starter, isAutoCorrect = false))
            }
        }
        return results
    }

    /**
     * Finds a high-confidence auto-correction when the user finishes a word
     * with Space or punctuation. Returns null if already valid or ambiguous.
     */
    fun findAutoCorrectCandidate(
        typedWord: String,
        previousWord: String? = null,
        language: KeyboardLanguage = KeyboardLanguage.ANYWAA
    ): String? {
        val clean = Normalizer.normalize(typedWord.trim(), Normalizer.Form.NFC)
        if (clean.length < 2 || language == KeyboardLanguage.AMHARIC) return null

        val lower = normalizeLower(clean)

        if (language == KeyboardLanguage.ENGLISH) {
            if (englishEntriesByLower.containsKey(lower)) return null
            ENGLISH_TYPO_FIXES[lower]?.let { fixed ->
                return if (fixed.contains("'")) fixed else matchCasing(fixed, clean)
            }
            if (lower.length >= 4) {
                val bestFuzzy = suggestWords(clean, previousWord, maxResults = 1, language = KeyboardLanguage.ENGLISH)
                    .firstOrNull { suggestion ->
                        suggestion.isAutoCorrect &&
                            levenshteinDistance(lower, normalizeLower(suggestion.word)) <= 1
                    }
                if (bestFuzzy != null && normalizeLower(bestFuzzy.word) != lower) {
                    return bestFuzzy.word
                }
            }
            return null
        }

        val folded = foldToPlainLatin(clean)
        if (entriesByFolded.values.any { it.normalizedLower == lower }) {
            return null
        }

        val diacriticMatch = entriesByFolded[folded]
        if (diacriticMatch != null && diacriticMatch.normalizedLower != lower) {
            return matchCasing(diacriticMatch.word, clean)
        }

        if (folded.length >= 4) {
            val bestFuzzy = suggestWords(clean, previousWord, maxResults = 1, language = KeyboardLanguage.ANYWAA)
                .firstOrNull { suggestion ->
                    suggestion.isAutoCorrect &&
                        levenshteinDistance(folded, foldToPlainLatin(suggestion.word)) <= 1
                }
            if (bestFuzzy != null && normalizeLower(bestFuzzy.word) != lower) {
                return bestFuzzy.word
            }
        }

        return null
    }

    private fun suggestNextWords(
        previousWord: String?,
        maxResults: Int,
        language: KeyboardLanguage
    ): List<AnywaaSuggestion> {
        val ordered = linkedSetOf<String>()
        val prevKey = previousWord
            ?.let { Normalizer.normalize(it.trim(), Normalizer.Form.NFC) }
            ?.takeIf { it.isNotEmpty() }
            ?.let { if (language == KeyboardLanguage.AMHARIC) it else normalizeLower(it) }

        val langBigrams = bigramCounts[language].orEmpty()
        val langFreqs = wordFrequency[language].orEmpty()

        if (prevKey != null) {
            langBigrams[prevKey]?.entries
                ?.sortedByDescending { it.value }
                ?.forEach { ordered.add(it.key) }

            when (language) {
                KeyboardLanguage.ANYWAA -> {
                    NEXT_WORD_PATTERNS[prevKey]?.forEach { ordered.add(it) }
                    val prevFolded = foldToPlainLatin(prevKey)
                    NEXT_WORD_PATTERNS.entries
                        .firstOrNull { foldToPlainLatin(it.key) == prevFolded }
                        ?.value
                        ?.forEach { ordered.add(it) }
                }
                KeyboardLanguage.ENGLISH -> {
                    ENGLISH_NEXT_WORD_PATTERNS[prevKey]?.forEach { ordered.add(it) }
                }
                KeyboardLanguage.AMHARIC -> {
                    AMHARIC_NEXT_WORD_PATTERNS[prevKey]?.forEach { ordered.add(it) }
                }
            }
        }

        langFreqs.entries
            .sortedByDescending { it.value }
            .forEach { (w, _) ->
                val canonical = when (language) {
                    KeyboardLanguage.ANYWAA -> entriesByFolded[foldToPlainLatin(w)]?.word ?: w
                    KeyboardLanguage.ENGLISH -> englishEntriesByLower[w]?.word ?: w
                    KeyboardLanguage.AMHARIC -> w
                }
                ordered.add(canonical)
            }

        when (language) {
            KeyboardLanguage.ANYWAA -> {
                DEFAULT_STARTERS.forEach { ordered.add(it) }
                CORE_WORDS.take(6).forEach { ordered.add(it.word) }
            }
            KeyboardLanguage.ENGLISH -> {
                ENGLISH_DEFAULT_STARTERS.forEach { ordered.add(it) }
                ENGLISH_CORE_WORDS.take(6).forEach { ordered.add(it.word) }
            }
            KeyboardLanguage.AMHARIC -> {
                AMHARIC_DEFAULT_STARTERS.forEach { ordered.add(it) }
                AMHARIC_CORE_WORDS.take(6).forEach { ordered.add(it.word) }
            }
        }

        return ordered
            .filter { cand ->
                prevKey == null ||
                    (if (language == KeyboardLanguage.AMHARIC) cand != prevKey else normalizeLower(cand) != prevKey)
            }
            .take(maxResults)
            .map { AnywaaSuggestion(word = it, isAutoCorrect = false) }
    }

    private fun matchCasing(target: String, sample: String): String {
        if (sample.isEmpty()) return target
        val firstChar = sample.first()
        val isAllUpper = sample.length > 1 && sample.all { !it.isLetter() || it.isUpperCase() }
        return when {
            isAllUpper -> target.uppercase(Locale.ROOT)
            firstChar.isUpperCase() -> target.replaceFirstChar { it.titlecase(Locale.ROOT) }
            else -> target
        }
    }
}
