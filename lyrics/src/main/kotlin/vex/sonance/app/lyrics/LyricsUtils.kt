package vex.sonance.app.lyrics

import android.text.format.DateUtils
import com.atilika.kuromoji.ipadic.Tokenizer
import com.github.promeg.pinyinhelper.Pinyin
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Suppress("RegExpRedundantEscape")
object LyricsUtils {
  val LINE_REGEX = "((\\[\\d{1,2}:\\d{2}(?:[.:]\\d{1,3})?\\] ?)+)(.+)".toRegex()
  val TIME_REGEX = "\\[(\\d{1,2}):(\\d{2})(?:[.:](\\d{1,3}))?\\]".toRegex()

  private val RICH_SYNC_LINE_REGEX = "\\[(\\d{1,2}):(\\d{2})(?:[.:](\\d{1,3}))?\\](.+)".toRegex()
  private val RICH_SYNC_WORD_REGEX = "<(\\d{1,2}):(\\d{2})(?:[.:](\\d{1,3}))?>\\s*([^<]+)".toRegex()
  private val OFFSET_TAG_REGEX = "^\\[offset:\\s*([+-]?\\d+)\\]$".toRegex(RegexOption.IGNORE_CASE)

  private val AGENT_REGEX = "\\{agent:([^}]+)\\}".toRegex()
  private val BACKGROUND_REGEX = "^\\{bg\\}".toRegex()

  private val KANA_ROMAJI_MAP: Map<String, String> =
    mapOf(
      "キャ" to "kya",
      "キュ" to "kyu",
      "キョ" to "kyo",
      "シャ" to "sha",
      "シュ" to "shu",
      "ショ" to "sho",
      "チャ" to "cha",
      "チュ" to "chu",
      "チョ" to "cho",
      "ニャ" to "nya",
      "ニュ" to "nyu",
      "ニョ" to "nyo",
      "ヒャ" to "hya",
      "ヒュ" to "hyu",
      "ヒョ" to "hyo",
      "ミャ" to "mya",
      "ミュ" to "myu",
      "ミョ" to "myo",
      "リャ" to "rya",
      "リュ" to "ryu",
      "リョ" to "ryo",
      "ギャ" to "gya",
      "ギュ" to "gyu",
      "ギョ" to "gyo",
      "ジャ" to "ja",
      "ジュ" to "ju",
      "ジョ" to "jo",
      "ヂャ" to "ja",
      "ヂュ" to "ju",
      "ヂョ" to "jo",
      "ビャ" to "bya",
      "ビュ" to "byu",
      "ビョ" to "byo",
      "ピャ" to "pya",
      "ピュ" to "pyu",
      "ピョ" to "pyo",
      "ア" to "a",
      "イ" to "i",
      "ウ" to "u",
      "エ" to "e",
      "オ" to "o",
      "カ" to "ka",
      "キ" to "ki",
      "ク" to "ku",
      "ケ" to "ke",
      "コ" to "ko",
      "サ" to "sa",
      "シ" to "shi",
      "ス" to "su",
      "セ" to "se",
      "ソ" to "so",
      "タ" to "ta",
      "チ" to "chi",
      "ツ" to "tsu",
      "テ" to "te",
      "ト" to "to",
      "ナ" to "na",
      "ニ" to "ni",
      "ヌ" to "nu",
      "ネ" to "ne",
      "ノ" to "no",
      "ハ" to "ha",
      "ヒ" to "hi",
      "フ" to "fu",
      "ヘ" to "he",
      "ホ" to "ho",
      "マ" to "ma",
      "ミ" to "mi",
      "ム" to "mu",
      "メ" to "me",
      "モ" to "mo",
      "ヤ" to "ya",
      "ユ" to "yu",
      "ヨ" to "yo",
      "ラ" to "ra",
      "リ" to "ri",
      "ル" to "ru",
      "レ" to "re",
      "ロ" to "ro",
      "ワ" to "wa",
      "ヲ" to "o",
      "ン" to "n",
      "ガ" to "ga",
      "ギ" to "gi",
      "グ" to "gu",
      "ゲ" to "ge",
      "ゴ" to "go",
      "ザ" to "za",
      "ジ" to "ji",
      "ズ" to "zu",
      "ゼ" to "ze",
      "ゾ" to "zo",
      "ダ" to "da",
      "ヂ" to "ji",
      "ヅ" to "zu",
      "デ" to "de",
      "ド" to "do",
      "バ" to "ba",
      "ビ" to "bi",
      "ブ" to "bu",
      "ベ" to "be",
      "ボ" to "bo",
      "パ" to "pa",
      "ピ" to "pi",
      "プ" to "pu",
      "ペ" to "pe",
      "ポ" to "po",
      "ー" to "",
    )

  private val HANGUL_ROMAJA_MAP: Map<String, Map<String, String>> =
    mapOf(
      "cho" to
        mapOf(
          "ᄀ" to "g",
          "ᄁ" to "kk",
          "ᄂ" to "n",
          "ᄃ" to "d",
          "ᄄ" to "tt",
          "ᄅ" to "r",
          "ᄆ" to "m",
          "ᄇ" to "b",
          "ᄈ" to "pp",
          "ᄉ" to "s",
          "ᄊ" to "ss",
          "ᄋ" to "",
          "ᄌ" to "j",
          "ᄍ" to "jj",
          "ᄎ" to "ch",
          "ᄏ" to "k",
          "ᄐ" to "t",
          "ᄑ" to "p",
          "ᄒ" to "h",
        ),
      "jung" to
        mapOf(
          "ᅡ" to "a",
          "ᅢ" to "ae",
          "ᅣ" to "ya",
          "ᅤ" to "yae",
          "ᅥ" to "eo",
          "ᅦ" to "e",
          "ᅧ" to "yeo",
          "ᅨ" to "ye",
          "ᅩ" to "o",
          "ᅪ" to "wa",
          "ᅫ" to "wae",
          "ᅬ" to "oe",
          "ᅭ" to "yo",
          "ᅮ" to "u",
          "ᅯ" to "wo",
          "ᅰ" to "we",
          "ᅱ" to "wi",
          "ᅲ" to "yu",
          "ᅳ" to "eu",
          "ᅴ" to "eui",
          "ᅵ" to "i",
        ),
      "jong" to
        mapOf(
          "ᆨ" to "k",
          "ᆨᄋ" to "g",
          "ᆨᄂ" to "ngn",
          "ᆨᄅ" to "ngn",
          "ᆨᄆ" to "ngm",
          "ᆨᄒ" to "kh",
          "ᆩ" to "kk",
          "ᆩᄋ" to "kg",
          "ᆩᄂ" to "ngn",
          "ᆩᄅ" to "ngn",
          "ᆩᄆ" to "ngm",
          "ᆩᄒ" to "kh",
          "ᆪ" to "k",
          "ᆪᄋ" to "ks",
          "ᆪᄂ" to "ngn",
          "ᆪᄅ" to "ngn",
          "ᆪᄆ" to "ngm",
          "ᆪᄒ" to "kch",
          "ᆫ" to "n",
          "ᆫᄅ" to "ll",
          "ᆬ" to "n",
          "ᆬᄋ" to "nj",
          "ᆬᄂ" to "nn",
          "ᆬᄅ" to "nn",
          "ᆬᄆ" to "nm",
          "ᆬㅎ" to "nch",
          "ᆭ" to "n",
          "ᆭᄋ" to "nh",
          "ᆭᄅ" to "nn",
          "ᆮ" to "t",
          "ᆮᄋ" to "d",
          "ᆮᄂ" to "nn",
          "ᆮᄅ" to "nn",
          "ᆮᄆ" to "nm",
          "ᆮᄒ" to "th",
          "ᆯ" to "l",
          "ᆯᄋ" to "r",
          "ᆯᄂ" to "ll",
          "ᆯᄅ" to "ll",
          "ᆰ" to "k",
          "ᆰᄋ" to "lg",
          "ᆰᄂ" to "ngn",
          "ᆰᄅ" to "ngn",
          "ᆰᄆ" to "ngm",
          "ᆰᄒ" to "lkh",
          "ᆱ" to "m",
          "ᆱᄋ" to "lm",
          "ᆱᄂ" to "mn",
          "ᆱᄅ" to "mn",
          "ᆱᄆ" to "mm",
          "ᆱᄒ" to "lmh",
          "ᆲ" to "p",
          "ᆲᄋ" to "lb",
          "ᆲᄂ" to "mn",
          "ᆲᄅ" to "mn",
          "ᆲᄆ" to "mm",
          "ᆲᄒ" to "lph",
          "ᆳ" to "t",
          "ᆳᄋ" to "ls",
          "ᆳᄂ" to "nn",
          "ᆳᄅ" to "nn",
          "ᆳᄆ" to "nm",
          "ᆳᄒ" to "lsh",
          "ᆴ" to "t",
          "ᆴᄋ" to "lt",
          "ᆴᄂ" to "nn",
          "ᆴᄅ" to "nn",
          "ᆴᄆ" to "nm",
          "ᆴᄒ" to "lth",
          "ᆵ" to "p",
          "ᆵᄋ" to "lp",
          "ᆵᄂ" to "mn",
          "ᆵᄅ" to "mn",
          "ᆵᄆ" to "mm",
          "ᆵᄒ" to "lph",
          "ᆶ" to "l",
          "ᆶᄋ" to "lh",
          "ᆶᄂ" to "ll",
          "ᆶᄅ" to "ll",
          "ᆶᄆ" to "lm",
          "ᆶᄒ" to "lh",
          "ᆷ" to "m",
          "ᆷᄅ" to "mn",
          "ᆸ" to "p",
          "ᆸᄋ" to "b",
          "ᆸᄂ" to "mn",
          "ᆸᄅ" to "mn",
          "ᆸᄆ" to "mm",
          "ᆸᄒ" to "ph",
          "ᆹ" to "p",
          "ᆹᄋ" to "ps",
          "ᆹᄂ" to "mn",
          "ᆹᄅ" to "mn",
          "ᆹᄆ" to "mm",
          "ᆹᄒ" to "psh",
          "ᆺ" to "t",
          "ᆺᄋ" to "s",
          "ᆺᄂ" to "nn",
          "ᆺᄅ" to "nn",
          "ᆺᄆ" to "nm",
          "ᆺᄒ" to "sh",
          "ᆻ" to "t",
          "ᆻᄋ" to "ss",
          "ᆻᄂ" to "tn",
          "ᆻᄅ" to "tn",
          "ᆻᄆ" to "nm",
          "ᆻᄒ" to "th",
          "ᆼ" to "ng",
          "ᆽ" to "t",
          "ᆽᄋ" to "j",
          "ᆽᄂ" to "nn",
          "ᆽᄅ" to "nn",
          "ᆽᄆ" to "nm",
          "ᆽᄒ" to "ch",
          "ᆾ" to "t",
          "ᆾᄋ" to "ch",
          "ᆾᄂ" to "nn",
          "ᆾᄅ" to "nn",
          "ᆾᄆ" to "nm",
          "ᆾᄒ" to "ch",
          "ᆿ" to "k",
          "ᆿᄋ" to "k",
          "ᆿᄂ" to "ngn",
          "ᆿᄅ" to "ngn",
          "ᆿᄆ" to "ngm",
          "ᆿᄒ" to "kh",
          "ᇀ" to "t",
          "ᇀᄋ" to "t",
          "ᇀᄂ" to "nn",
          "ᇀᄅ" to "nn",
          "ᇀᄆ" to "nm",
          "ᇀᄒ" to "th",
          "ᇁ" to "p",
          "ᇁᄋ" to "p",
          "ᇁᄂ" to "mn",
          "ᇁᄅ" to "mn",
          "ᇁᄆ" to "mm",
          "ᇁᄒ" to "ph",
          "ᇂ" to "t",
          "ᇂᄋ" to "h",
          "ᇂᄂ" to "nn",
          "ᇂᄅ" to "nn",
          "ᇂᄆ" to "mm",
          "ᇂᄒ" to "t",
          "ᇂᄀ" to "k",
        ),
    )

  private val DEVANAGARI_ROMAJI_MAP: Map<String, String> =
    mapOf(
      "अ" to "a",
      "आ" to "aa",
      "इ" to "i",
      "ई" to "ee",
      "उ" to "u",
      "ऊ" to "oo",
      "ऋ" to "ri",
      "ए" to "e",
      "ऐ" to "ai",
      "ओ" to "o",
      "औ" to "au",
      "क" to "k",
      "ख" to "kh",
      "ग" to "g",
      "घ" to "gh",
      "ङ" to "ng",
      "च" to "ch",
      "छ" to "chh",
      "ज" to "j",
      "झ" to "jh",
      "ञ" to "ny",
      "ट" to "t",
      "ठ" to "th",
      "ड" to "d",
      "ढ" to "dh",
      "ण" to "n",
      "त" to "t",
      "थ" to "th",
      "द" to "d",
      "ध" to "dh",
      "न" to "n",
      "प" to "p",
      "फ" to "ph",
      "ब" to "b",
      "भ" to "bh",
      "म" to "m",
      "य" to "y",
      "र" to "r",
      "ल" to "l",
      "व" to "v",
      "श" to "sh",
      "ष" to "sh",
      "स" to "s",
      "ह" to "h",
      "क्ष" to "ksh",
      "त्र" to "tr",
      "ज्ञ" to "gy",
      "श्र" to "shr",
      "ा" to "aa",
      "ि" to "i",
      "ी" to "ee",
      "ु" to "u",
      "ू" to "oo",
      "ृ" to "ri",
      "े" to "e",
      "ै" to "ai",
      "ो" to "o",
      "ौ" to "au",
      "ं" to "n",
      "ः" to "h",
      "ँ" to "n",
      "़" to "",
      "्" to "",
      "०" to "0",
      "१" to "1",
      "२" to "2",
      "३" to "3",
      "४" to "4",
      "५" to "5",
      "६" to "6",
      "७" to "7",
      "८" to "8",
      "९" to "9",
      "ॐ" to "Om",
      "ऽ" to "",
      "क़" to "q",
      "ख़" to "kh",
      "ग़" to "g",
      "ज़" to "z",
      "ड़" to "r",
      "ढ़" to "rh",
      "फ़" to "f",
      "य़" to "y",
      "क\u093C" to "q",
      "ख\u093C" to "kh",
      "ग\u093C" to "g",
      "ज\u093C" to "z",
      "ड\u093C" to "r",
      "ढ\u093C" to "rh",
      "फ\u093C" to "f",
      "य\u093C" to "y",
    )

  private val GURMUKHI_ROMAJI_MAP: Map<String, String> =
    mapOf(
      "ੳ" to "o",
      "ਅ" to "a",
      "ੲ" to "e",
      "ਸ" to "s",
      "ਹ" to "h",
      "ਕ" to "k",
      "ਖ" to "kh",
      "ਗ" to "g",
      "ਘ" to "gh",
      "ਙ" to "ng",
      "ਚ" to "ch",
      "ਛ" to "chh",
      "ਜ" to "j",
      "ਝ" to "jh",
      "ਞ" to "ny",
      "ਟ" to "t",
      "ਠ" to "th",
      "ਡ" to "d",
      "ਢ" to "dh",
      "ਣ" to "n",
      "ਤ" to "t",
      "ਥ" to "th",
      "ਦ" to "d",
      "ਧ" to "dh",
      "ਨ" to "n",
      "ਪ" to "p",
      "ਫ" to "ph",
      "ਬ" to "b",
      "ਭ" to "bh",
      "ਮ" to "m",
      "ਯ" to "y",
      "ਰ" to "r",
      "ਲ" to "l",
      "ਵ" to "v",
      "ੜ" to "r",
      "ਸ਼" to "sh",
      "ਖ਼" to "kh",
      "ਗ਼" to "g",
      "ਜ਼" to "z",
      "ਫ਼" to "f",
      "ਲ਼" to "l",
      "ਾ" to "aa",
      "ਿ" to "i",
      "ੀ" to "ee",
      "ੁ" to "u",
      "ੂ" to "oo",
      "ੇ" to "e",
      "ੈ" to "ai",
      "ੋ" to "o",
      "ੌ" to "au",
      "ੰ" to "n",
      "ਂ" to "n",
      "ੱ" to "",
      "੍" to "",
      "਼" to "",
      "ੴ" to "Ek Onkar",
      "੦" to "0",
      "੧" to "1",
      "੨" to "2",
      "੩" to "3",
      "੪" to "4",
      "੫" to "5",
      "੬" to "6",
      "੭" to "7",
      "੮" to "8",
      "੯" to "9",
    )

  private val GENERAL_CYRILLIC_ROMAJI_MAP: Map<String, String> =
    mapOf(
      "А" to "A",
      "Б" to "B",
      "В" to "V",
      "Г" to "G",
      "Ґ" to "G",
      "Д" to "D",
      "Ѓ" to "Ǵ",
      "Ђ" to "Đ",
      "Е" to "E",
      "Ё" to "Yo",
      "Є" to "Ye",
      "Ж" to "Zh",
      "З" to "Z",
      "Ѕ" to "Dz",
      "И" to "I",
      "І" to "I",
      "Ї" to "Yi",
      "Й" to "Y",
      "Ј" to "Y",
      "К" to "K",
      "Л" to "L",
      "Љ" to "Ly",
      "М" to "M",
      "Н" to "N",
      "Њ" to "Ny",
      "О" to "O",
      "П" to "P",
      "Р" to "R",
      "С" to "S",
      "Т" to "T",
      "Ћ" to "Ć",
      "У" to "U",
      "Ў" to "Ŭ",
      "Ф" to "F",
      "Х" to "Kh",
      "Ц" to "Ts",
      "Ч" to "Ch",
      "Џ" to "Dž",
      "Ш" to "Sh",
      "Щ" to "Shch",
      "Ъ" to "ʺ",
      "Ы" to "Y",
      "Ь" to "ʹ",
      "Э" to "E",
      "Ю" to "Yu",
      "Я" to "Ya",
      "Ѡ" to "O",
      "Ѣ" to "Ya",
      "Ѥ" to "Ye",
      "Ѧ" to "Ya",
      "Ѩ" to "Ya",
      "Ѫ" to "U",
      "Ѭ" to "Yu",
      "Ѯ" to "Ks",
      "Ѱ" to "Ps",
      "Ѳ" to "F",
      "Ѵ" to "I",
      "Ѷ" to "I",
      "Ғ" to "Gh",
      "Ҕ" to "G",
      "Җ" to "Zh",
      "Ҙ" to "Dz",
      "Қ" to "Q",
      "Ҝ" to "K",
      "Ҟ" to "K",
      "Ҡ" to "K",
      "Ң" to "Ng",
      "Ҥ" to "Ng",
      "Ҧ" to "P",
      "Ҩ" to "O",
      "Ҫ" to "S",
      "Ҭ" to "T",
      "Ү" to "U",
      "Ұ" to "U",
      "Ҳ" to "Kh",
      "Ҵ" to "Ts",
      "Ҷ" to "Ch",
      "Ҹ" to "Ch",
      "Һ" to "H",
      "Ҽ" to "Ch",
      "Ҿ" to "Ch",
      "Ќ" to "Ḱ",
      "Ө" to "Ö",
      "а" to "a",
      "б" to "b",
      "в" to "v",
      "г" to "g",
      "ґ" to "g",
      "д" to "d",
      "ѓ" to "ǵ",
      "ђ" to "đ",
      "е" to "e",
      "ё" to "yo",
      "є" to "ye",
      "ж" to "zh",
      "з" to "z",
      "ѕ" to "dz",
      "и" to "i",
      "і" to "i",
      "ї" to "yi",
      "й" to "y",
      "ј" to "y",
      "к" to "k",
      "л" to "l",
      "љ" to "ly",
      "м" to "m",
      "н" to "n",
      "њ" to "ny",
      "о" to "o",
      "п" to "p",
      "р" to "r",
      "с" to "s",
      "т" to "t",
      "ћ" to "ć",
      "у" to "u",
      "ў" to "ŭ",
      "ф" to "f",
      "х" to "kh",
      "ц" to "ts",
      "ч" to "ch",
      "џ" to "dž",
      "ш" to "sh",
      "щ" to "shch",
      "ъ" to "ʺ",
      "ы" to "y",
      "ь" to "ʹ",
      "э" to "e",
      "ю" to "yu",
      "я" to "ya",
      "ѡ" to "o",
      "ѣ" to "ya",
      "ѥ" to "ye",
      "ѧ" to "ya",
      "ѩ" to "ya",
      "ѫ" to "u",
      "ѭ" to "yu",
      "ѯ" to "ks",
      "ѱ" to "ps",
      "ѳ" to "f",
      "ѵ" to "i",
      "ѷ" to "i",
      "ғ" to "gh",
      "ҕ" to "g",
      "җ" to "zh",
      "ҙ" to "dz",
      "қ" to "q",
      "ҝ" to "k",
      "ҟ" to "k",
      "ҡ" to "k",
      "ң" to "ng",
      "ҥ" to "ng",
      "ҧ" to "p",
      "ҩ" to "o",
      "ҫ" to "s",
      "ҭ" to "t",
      "ү" to "u",
      "ұ" to "u",
      "ҳ" to "kh",
      "ҵ" to "ts",
      "ҷ" to "ch",
      "ҹ" to "ch",
      "һ" to "h",
      "ҽ" to "ch",
      "ҿ" to "ch",
      "ќ" to "ḱ",
      "ө" to "ö",
    )

  private val RUSSIAN_ROMAJI_MAP: Map<String, String> =
    mapOf("ого" to "ovo", "Ого" to "Ovo", "его" to "evo", "Его" to "Evo")

  private val UKRAINIAN_ROMAJI_MAP: Map<String, String> =
    mapOf(
      "Г" to "H",
      "г" to "h",
      "Ґ" to "G",
      "ґ" to "g",
      "Є" to "Ye",
      "є" to "ye",
      "І" to "I",
      "і" to "i",
      "Ї" to "Yi",
      "ї" to "yi",
    )

  private val SERBIAN_ROMAJI_MAP: Map<String, String> =
    mapOf(
      "Ж" to "Ž",
      "Љ" to "Lj",
      "Њ" to "Nj",
      "Ц" to "C",
      "Ч" to "Č",
      "Џ" to "Dž",
      "Ш" to "Š",
      "Х" to "H",
      "ж" to "ž",
      "љ" to "lj",
      "њ" to "nj",
      "ц" to "c",
      "ч" to "č",
      "џ" to "dž",
      "ш" to "š",
      "х" to "h",
    )

  private val BULGARIAN_ROMAJI_MAP: Map<String, String> =
    mapOf(
      "Ж" to "Zh",
      "Ц" to "Ts",
      "Ч" to "Ch",
      "Ш" to "Sh",
      "Щ" to "Sht",
      "Ъ" to "A",
      "Ь" to "Y",
      "Ю" to "Yu",
      "Я" to "Ya",
      "ж" to "zh",
      "ц" to "ts",
      "ч" to "ch",
      "ш" to "sh",
      "щ" to "sht",
      "ъ" to "a",
      "ь" to "y",
      "ю" to "yu",
      "я" to "ya",
    )

  private val BELARUSIAN_ROMAJI_MAP: Map<String, String> =
    mapOf("Г" to "H", "г" to "h", "Ў" to "W", "ў" to "w")

  private val KYRGYZ_ROMAJI_MAP: Map<String, String> =
    mapOf("Ү" to "Ü", "ү" to "ü", "Ы" to "Y", "ы" to "y")

  private val MACEDONIAN_ROMAJI_MAP: Map<String, String> =
    mapOf(
      "Ѓ" to "Gj",
      "Ѕ" to "Dz",
      "И" to "I",
      "Ј" to "J",
      "Љ" to "Lj",
      "Њ" to "Nj",
      "Ќ" to "Kj",
      "Џ" to "Dž",
      "Ч" to "Č",
      "Ш" to "Sh",
      "Ж" to "Zh",
      "Ц" to "C",
      "Х" to "H",
      "ѓ" to "gj",
      "ѕ" to "dz",
      "и" to "i",
      "ј" to "j",
      "љ" to "lj",
      "њ" to "nj",
      "ќ" to "kj",
      "џ" to "dž",
      "ч" to "č",
      "ш" to "sh",
      "ж" to "zh",
      "ц" to "c",
      "х" to "h",
    )

  private val RUSSIAN_CYRILLIC_LETTERS =
    setOf(
      "А",
      "Б",
      "В",
      "Г",
      "Д",
      "Е",
      "Ё",
      "Ж",
      "З",
      "И",
      "Й",
      "К",
      "Л",
      "М",
      "Н",
      "О",
      "П",
      "Р",
      "С",
      "Т",
      "У",
      "Ф",
      "Х",
      "Ц",
      "Ч",
      "Ш",
      "Щ",
      "Ъ",
      "Ы",
      "Ь",
      "Э",
      "Ю",
      "Я",
      "а",
      "б",
      "в",
      "г",
      "д",
      "е",
      "ё",
      "ж",
      "з",
      "и",
      "й",
      "к",
      "л",
      "м",
      "н",
      "о",
      "п",
      "р",
      "с",
      "т",
      "у",
      "ф",
      "х",
      "ц",
      "ч",
      "ш",
      "щ",
      "ъ",
      "ы",
      "ь",
      "э",
      "ю",
      "я",
    )

  private val UKRAINIAN_CYRILLIC_LETTERS =
    setOf(
      "А",
      "Б",
      "В",
      "Г",
      "Ґ",
      "Д",
      "Е",
      "Є",
      "Ж",
      "З",
      "И",
      "І",
      "Ї",
      "Й",
      "К",
      "Л",
      "М",
      "Н",
      "О",
      "П",
      "Р",
      "С",
      "Т",
      "У",
      "Ф",
      "Х",
      "Ц",
      "Ч",
      "Ш",
      "Щ",
      "Ь",
      "Ю",
      "Я",
      "а",
      "б",
      "в",
      "г",
      "ґ",
      "д",
      "е",
      "є",
      "ж",
      "з",
      "и",
      "і",
      "ї",
      "й",
      "к",
      "л",
      "м",
      "н",
      "о",
      "п",
      "р",
      "с",
      "т",
      "у",
      "ф",
      "х",
      "ц",
      "ч",
      "ш",
      "щ",
      "ь",
      "ю",
      "я",
    )

  private val SERBIAN_CYRILLIC_LETTERS =
    setOf(
      "А",
      "Б",
      "В",
      "Г",
      "Д",
      "Ђ",
      "Е",
      "Ж",
      "З",
      "И",
      "Ј",
      "К",
      "Л",
      "Љ",
      "М",
      "Н",
      "Њ",
      "О",
      "П",
      "Р",
      "С",
      "Т",
      "Ћ",
      "У",
      "Ф",
      "Х",
      "Ц",
      "Ч",
      "Џ",
      "Ш",
      "а",
      "б",
      "в",
      "г",
      "д",
      "ђ",
      "е",
      "ж",
      "з",
      "и",
      "ј",
      "к",
      "л",
      "љ",
      "м",
      "н",
      "њ",
      "о",
      "п",
      "р",
      "с",
      "т",
      "ћ",
      "у",
      "ф",
      "х",
      "ц",
      "ч",
      "џ",
      "ш",
    )

  private val BULGARIAN_CYRILLIC_LETTERS =
    setOf(
      "А",
      "Б",
      "В",
      "Г",
      "Д",
      "Е",
      "Ж",
      "З",
      "И",
      "Й",
      "К",
      "Л",
      "М",
      "Н",
      "О",
      "П",
      "Р",
      "С",
      "Т",
      "У",
      "Ф",
      "Х",
      "Ц",
      "Ч",
      "Ш",
      "Щ",
      "Ъ",
      "Ь",
      "Ю",
      "Я",
      "а",
      "б",
      "в",
      "г",
      "д",
      "е",
      "ж",
      "з",
      "и",
      "й",
      "к",
      "л",
      "м",
      "н",
      "о",
      "п",
      "р",
      "с",
      "т",
      "у",
      "ф",
      "х",
      "ц",
      "ч",
      "ш",
      "щ",
      "ъ",
      "ь",
      "ю",
      "я",
    )

  private val BELARUSIAN_CYRILLIC_LETTERS =
    setOf(
      "А",
      "Б",
      "В",
      "Г",
      "Д",
      "Е",
      "Ё",
      "Ж",
      "З",
      "І",
      "Й",
      "К",
      "Л",
      "М",
      "Н",
      "О",
      "П",
      "Р",
      "С",
      "Т",
      "У",
      "Ў",
      "Ф",
      "Х",
      "Ц",
      "Ч",
      "Ш",
      "Ь",
      "Ю",
      "Я",
      "Ы",
      "Э",
      "а",
      "б",
      "в",
      "г",
      "д",
      "е",
      "ё",
      "ж",
      "з",
      "і",
      "й",
      "к",
      "л",
      "м",
      "н",
      "о",
      "п",
      "р",
      "с",
      "т",
      "у",
      "ў",
      "ф",
      "х",
      "ц",
      "ч",
      "ш",
      "ь",
      "ю",
      "я",
      "ы",
      "э",
    )

  private val KYRGYZ_CYRILLIC_LETTERS =
    setOf(
      "А",
      "Б",
      "В",
      "Г",
      "Д",
      "Е",
      "Ё",
      "Ж",
      "З",
      "И",
      "Й",
      "К",
      "Л",
      "М",
      "Н",
      "Ң",
      "О",
      "Ө",
      "П",
      "Р",
      "С",
      "Т",
      "У",
      "Ү",
      "Ф",
      "Х",
      "Ц",
      "Ч",
      "Ш",
      "Щ",
      "Ъ",
      "Ы",
      "Ь",
      "Э",
      "Ю",
      "Я",
      "а",
      "б",
      "в",
      "г",
      "д",
      "е",
      "ё",
      "ж",
      "з",
      "и",
      "й",
      "к",
      "л",
      "м",
      "н",
      "ң",
      "о",
      "ө",
      "п",
      "р",
      "с",
      "т",
      "у",
      "ү",
      "ф",
      "х",
      "ц",
      "ч",
      "ш",
      "щ",
      "ъ",
      "ы",
      "ь",
      "э",
      "ю",
      "я",
    )

  private val MACEDONIAN_CYRILLIC_LETTERS =
    setOf(
      "А",
      "Б",
      "В",
      "Г",
      "Д",
      "Ѓ",
      "Е",
      "Ж",
      "З",
      "Ѕ",
      "И",
      "Ј",
      "К",
      "Л",
      "Љ",
      "М",
      "Н",
      "Њ",
      "О",
      "П",
      "Р",
      "С",
      "Т",
      "Ќ",
      "У",
      "Ф",
      "Х",
      "Ц",
      "Ч",
      "Џ",
      "Ш",
      "а",
      "б",
      "в",
      "г",
      "д",
      "ѓ",
      "е",
      "ж",
      "з",
      "ѕ",
      "и",
      "ј",
      "к",
      "л",
      "љ",
      "м",
      "н",
      "њ",
      "о",
      "п",
      "р",
      "с",
      "т",
      "ќ",
      "у",
      "ф",
      "х",
      "ц",
      "ч",
      "џ",
      "ш",
    )

  private val UKRAINIAN_SPECIFIC_CYRILLIC_LETTERS = setOf("Ґ", "ґ", "Є", "є", "І", "і", "Ї", "ї")

  private val SERBIAN_SPECIFIC_CYRILLIC_LETTERS =
    setOf("Ђ", "ђ", "Ј", "ј", "Љ", "љ", "Њ", "њ", "Ћ", "ћ", "Џ", "џ")

  private val BELARUSIAN_SPECIFIC_CYRILLIC_LETTERS = setOf("Ў", "ў", "І", "і")

  private val KYRGYZ_SPECIFIC_CYRILLIC_LETTERS = setOf("Ң", "ң", "Ө", "ө", "Ү", "ү")

  private val MACEDONIAN_SPECIFIC_CYRILLIC_LETTERS = setOf("Ѓ", "ѓ", "Ѕ", "ѕ", "Ќ", "ќ")

  private val kuromojiTokenizer: Tokenizer by lazy { Tokenizer() }

  private val HEX_ENTITY_REGEX = "&#x([0-9a-fA-F]+);".toRegex()
  private val DEC_ENTITY_REGEX = "&#(\\d+);".toRegex()
  private val WORD_SPLIT_REGEX = "((?<=\\s|[.,!?;])|(?=\\s|[.,!?;]))".toRegex()
  private val PUNCTUATION_REGEX = "[.,!?;]".toRegex()
  private val RICH_WORD_TAG_STRIP_REGEX = Regex("<\\d{1,2}:\\d{2}(?:[.:]\\d{1,3})?>\\s*")
  private val LATIN_PUNCT_SPACE_REGEX = Regex("\\s+([,.!?;:])")
  private val CJK_PUNCT_SPACE_REGEX = Regex("\\s+([，。！？；：、（）《》〈〉【】『』「」])")

  private fun decodeHtmlEntities(text: String): String =
    text
      .replace(HEX_ENTITY_REGEX) { decodeCodePoint(it, radix = 16) }
      .replace(DEC_ENTITY_REGEX) { decodeCodePoint(it, radix = 10) }
      .replace("&apos;", "'")
      .replace("&quot;", "\"")
      .replace("&lt;", "<")
      .replace("&gt;", ">")
      .replace("&nbsp;", " ")
      .replace("&amp;", "&")

  private fun decodeCodePoint(match: MatchResult, radix: Int): String =
    match.groupValues[1]
      .toIntOrNull(radix)
      ?.takeIf { it in 0..0x10FFFF }
      ?.let { String(Character.toChars(it)) } ?: match.value

  fun hasSyncedLyrics(lyrics: String): Boolean = parseLyrics(lyrics).any { it.time > 0L }

  fun hasWordSyncedLyrics(lyrics: String): Boolean =
    parseLyrics(lyrics).any { it.time > 0L && !it.words.isNullOrEmpty() }

  fun parseLyrics(lyrics: String): List<LyricsEntry> {
    val unescaped =
      lyrics
        .trim()
        .removePrefix("\"")
        .removeSuffix("\"")
        .replace("\\\\", "\\")
        .replace("\\n", "\n")
        .replace("\\r", "\r")
        .replace("\\t", "\t")

    val rawLines = decodeHtmlEntities(unescaped).lines()
    val offsetMs =
      rawLines
        .firstNotNullOfOrNull { OFFSET_TAG_REGEX.matchEntire(it.trim())?.groupValues?.get(1)?.toLongOrNull() }
        ?: 0L

    val lines =
      rawLines.filter {
        it.isNotBlank() && !it.trim().startsWith("[offset:", ignoreCase = true)
      }

    val isRichSync = lines.any { line ->
      RICH_SYNC_LINE_REGEX.matches(line.trim()) && RICH_SYNC_WORD_REGEX.containsMatchIn(line)
    }

    val parsed = if (isRichSync) parseRichSyncLyrics(lines) else parseStandardLyrics(lines)
    if (offsetMs == 0L || parsed.none { it.time > 0L }) return parsed

    val offsetSec = offsetMs / 1000.0
    return parsed
      .map { entry ->
        LyricsEntry(
          time = (entry.time - offsetMs).coerceAtLeast(0L),
          text = entry.text,
          words =
            entry.words?.map { w ->
              w.copy(
                startTime = (w.startTime - offsetSec).coerceAtLeast(0.0),
                endTime = (w.endTime - offsetSec).coerceAtLeast(0.0),
              )
            },
          agent = entry.agent,
          isBackground = entry.isBackground,
        )
      }
      .sorted()
  }

  private fun parseRichSyncLyrics(lines: List<String>): List<LyricsEntry> = buildList {
    lines.forEachIndexed { index, line ->
      val match = RICH_SYNC_LINE_REGEX.matchEntire(line.trim()) ?: return@forEachIndexed
      val lineTimeMs =
        parseTimestampMs(match.groupValues[1], match.groupValues[2], match.groupValues[3])
      val (content, agent, isBackground) = extractLineMetadata(match.groupValues[4].trimStart())
      val wordTimings = parseRichSyncWords(content, index, lines)
      val plainText = content.replace(RICH_WORD_TAG_STRIP_REGEX, "").trim()

      if (plainText.isNotBlank()) {
        add(
          LyricsEntry(
            time = lineTimeMs,
            text = plainText,
            words = wordTimings,
            agent = agent,
            isBackground = isBackground,
          )
        )
      }
    }
  }
    .sorted()

  private fun parseRichSyncWords(
    content: String,
    currentIndex: Int,
    allLines: List<String>,
  ): List<WordTimestamp>? {
    val wordMatches = RICH_SYNC_WORD_REGEX.findAll(content).toList()
    if (wordMatches.isEmpty()) return null

    val wordTimings = buildList {
      wordMatches.forEachIndexed { index, match ->
        val startSeconds =
          parseTimestampSeconds(match.groupValues[1], match.groupValues[2], match.groupValues[3])
        val wordText = match.groupValues[4].trim()
        val endSeconds =
          if (index < wordMatches.lastIndex) {
            val next = wordMatches[index + 1]
            parseTimestampSeconds(next.groupValues[1], next.groupValues[2], next.groupValues[3])
          } else {
            getNextLineStartTime(currentIndex, allLines) ?: (startSeconds + 0.5)
          }

        if (wordText.isNotBlank()) {
          add(WordTimestamp(wordText, startSeconds, endSeconds))
        }
      }
    }
    return wordTimings.ifEmpty { null }
  }

  private fun getNextLineStartTime(currentIndex: Int, allLines: List<String>): Double? {
    val nextLine = allLines.getOrNull(currentIndex + 1)?.trim() ?: return null
    val match = RICH_SYNC_LINE_REGEX.matchEntire(nextLine) ?: return null
    if (
      match.groupValues[1].toLongOrNull() == null || match.groupValues[2].toLongOrNull() == null
    ) {
      return null
    }
    return parseTimestampSeconds(match.groupValues[1], match.groupValues[2], match.groupValues[3])
  }

  private fun parseStandardLyrics(lines: List<String>): List<LyricsEntry> = buildList {
    for (i in lines.indices) {
      val trimmed = lines[i].trim()
      if (trimmed.startsWith("<") && trimmed.endsWith(">")) continue
      val entries = parseLine(lines[i], null) ?: continue
      val nextTrimmed = lines.getOrNull(i + 1)?.trim()
      val wordTimestamps =
        if (nextTrimmed != null && nextTrimmed.startsWith("<") && nextTrimmed.endsWith(">")) {
          parseWordTimestamps(nextTrimmed.removeSurrounding("<", ">"))
        } else {
          null
        }

      if (wordTimestamps != null) {
        entries.mapTo(this) { entry ->
          LyricsEntry(
            time = entry.time,
            text = entry.text,
            words = wordTimestamps,
            agent = entry.agent,
            isBackground = entry.isBackground,
          )
        }
      } else {
        addAll(entries)
      }
    }
  }
    .sorted()

  private fun parseWordTimestamps(data: String): List<WordTimestamp>? {
    if (data.isBlank()) return null
    return try {
      data.split("|").mapNotNull { wordData ->
        val parts = wordData.split(":")
        if (parts.size != 3) return@mapNotNull null
        WordTimestamp(
          text = parts[0],
          startTime = parts[1].toDoubleOrNull() ?: 0.0,
          endTime = parts[2].toDoubleOrNull() ?: 0.0,
        )
      }
    } catch (_: Exception) {
      null
    }
  }

  private fun parseLine(line: String, words: List<WordTimestamp>? = null): List<LyricsEntry>? {
    if (line.isEmpty()) return null
    val match = LINE_REGEX.matchEntire(line.trim()) ?: return null
    val times = match.groupValues[1]
    val (text, agent, isBackground) = extractLineMetadata(match.groupValues[3])

    return TIME_REGEX.findAll(times)
      .map { timeMatch ->
        val time =
          parseTimestampMs(
            timeMatch.groupValues[1],
            timeMatch.groupValues[2],
            timeMatch.groupValues[3],
          )
        LyricsEntry(time, text, words, agent = agent, isBackground = isBackground)
      }
      .toList()
  }

  private fun parseTimestampMs(minutesStr: String, secondsStr: String, fractionStr: String): Long {
    val minutes = minutesStr.toLongOrNull() ?: 0L
    val seconds = secondsStr.toLongOrNull() ?: 0L
    val fraction = fractionStr.toLongOrNull() ?: 0L
    val millis =
      when (fractionStr.length) {
        0 -> 0L
        1 -> fraction * 100L
        2 -> fraction * 10L
        else -> fraction
      }
    return minutes * DateUtils.MINUTE_IN_MILLIS + seconds * DateUtils.SECOND_IN_MILLIS + millis
  }

  private fun parseTimestampSeconds(
    minutesStr: String,
    secondsStr: String,
    fractionStr: String,
  ): Double {
    val minutes = minutesStr.toLongOrNull() ?: 0L
    val seconds = secondsStr.toLongOrNull() ?: 0L
    val fraction = fractionStr.toLongOrNull() ?: 0L
    val divisor =
      when (fractionStr.length) {
        0 -> 1.0
        1 -> 10.0
        2 -> 100.0
        else -> 1000.0
      }
    return minutes * 60.0 + seconds + fraction / divisor
  }

  private data class LineMetadata(
    val text: String,
    val agent: String?,
    val isBackground: Boolean,
  )

  private fun extractLineMetadata(rawText: String): LineMetadata {
    var cleaned = rawText
    val agentMatch = AGENT_REGEX.find(cleaned)
    val agent = agentMatch?.groupValues?.get(1)
    if (agentMatch != null) {
      cleaned = cleaned.replaceFirst(AGENT_REGEX, "")
    }
    val isBackground = BACKGROUND_REGEX.containsMatchIn(cleaned)
    if (isBackground) {
      cleaned = cleaned.replaceFirst(BACKGROUND_REGEX, "")
    }
    return LineMetadata(cleaned, agent, isBackground)
  }

  fun findCurrentLineIndex(
    lines: List<LyricsEntry>,
    position: Long,
  ): Int {
    for (index in lines.indices) {
      if (lines[index].time > position) {
        return index - 1
      }
    }
    return lines.lastIndex
  }

  fun katakanaToRomaji(katakana: String?): String =
    katakanaToRomajiInternal(katakana, nextKatakana = null, handleSokuon = false)

  suspend fun romanizeJapanese(text: String): String =
    withContext(Dispatchers.Default) {
      val tokens = kuromojiTokenizer.tokenize(text)
      tokens
        .mapIndexed { index, token ->
          val currentReading =
            token.reading?.takeIf { it.isNotEmpty() && it != "*" } ?: token.surface
          val nextTokenReading =
            tokens.getOrNull(index + 1)?.let { next ->
              next.reading?.takeIf { it.isNotEmpty() && it != "*" } ?: next.surface
            }
          katakanaToRomaji(currentReading, nextTokenReading)
        }
        .joinToString(" ")
    }

  fun katakanaToRomaji(katakana: String?, nextKatakana: String? = null): String =
    katakanaToRomajiInternal(katakana, nextKatakana, handleSokuon = true)

  private fun katakanaToRomajiInternal(
    katakana: String?,
    nextKatakana: String?,
    handleSokuon: Boolean,
  ): String {
    if (katakana.isNullOrEmpty()) return ""

    val builder = StringBuilder(katakana.length)
    var i = 0
    while (i < katakana.length) {
      val twoChar = if (i + 1 < katakana.length) katakana.substring(i, i + 2) else null
      val mappedTwoChar = twoChar?.let(KANA_ROMAJI_MAP::get)
      if (mappedTwoChar != null) {
        builder.append(mappedTwoChar)
        i += 2
        continue
      }

      if (handleSokuon && katakana[i] == 'ッ') {
        val nextChar = nextKatakana?.getOrNull(0)
        if (nextChar != null) {
          val nextRomaji =
            KANA_ROMAJI_MAP[nextChar.toString()]?.getOrNull(0)?.toString() ?: nextChar.toString()
          builder.append(nextRomaji.lowercase().trim())
        }
        i += 1
        continue
      }

      val oneChar = katakana[i].toString()
      builder.append(KANA_ROMAJI_MAP[oneChar] ?: oneChar)
      i += 1
    }
    return builder.toString().lowercase()
  }

  suspend fun romanizeKorean(text: String): String =
    withContext(Dispatchers.Default) {
      val romajaBuilder = StringBuilder()
      var prevFinal: String? = null
      val jongMap = HANGUL_ROMAJA_MAP["jong"]
      val choMap = HANGUL_ROMAJA_MAP["cho"]
      val jungMap = HANGUL_ROMAJA_MAP["jung"]

      for (char in text) {
        if (char in '\uAC00'..'\uD7A3') {
          val syllableIndex = char.code - 0xAC00
          val choIndex = syllableIndex / (21 * 28)
          val jungIndex = (syllableIndex % (21 * 28)) / 28
          val jongIndex = syllableIndex % 28

          val choChar = (0x1100 + choIndex).toChar().toString()
          val jungChar = (0x1161 + jungIndex).toChar().toString()
          val jongChar = if (jongIndex == 0) null else (0x11A7 + jongIndex).toChar().toString()

          if (prevFinal != null) {
            val jong = jongMap?.get(prevFinal + choChar) ?: jongMap?.get(prevFinal) ?: prevFinal
            romajaBuilder.append(jong)
          }

          romajaBuilder.append(choMap?.get(choChar) ?: choChar)
          romajaBuilder.append(jungMap?.get(jungChar) ?: jungChar)
          prevFinal = jongChar
        } else {
          if (prevFinal != null) {
            romajaBuilder.append(jongMap?.get(prevFinal) ?: prevFinal)
            prevFinal = null
          }
          romajaBuilder.append(char)
        }
      }

      if (prevFinal != null) {
        romajaBuilder.append(jongMap?.get(prevFinal) ?: prevFinal)
      }

      romajaBuilder.toString()
    }

  suspend fun romanizeChinese(text: String): String =
    withContext(Dispatchers.Default) {
      if (text.isEmpty()) return@withContext ""
      val builder = StringBuilder(text.length * 2)
      for (ch in text) {
        if (ch in '\u4E00'..'\u9FFF') {
          builder.append(Pinyin.toPinyin(ch).lowercase(Locale.getDefault())).append(' ')
        } else {
          builder.append(ch)
        }
      }

      builder
        .toString()
        .replace(LATIN_PUNCT_SPACE_REGEX, "$1")
        .replace(CJK_PUNCT_SPACE_REGEX, "$1")
        .trim()
    }

  suspend fun romanizeCyrillic(text: String): String? =
    withContext(Dispatchers.Default) {
      if (text.isEmpty()) return@withContext null

      val cyrillicChars = text.filter { it in '\u0400'..'\u04FF' }
      if (
        cyrillicChars.isEmpty() ||
          (cyrillicChars.length == 1 && (cyrillicChars[0] == 'е' || cyrillicChars[0] == 'Е'))
      ) {
        return@withContext null
      }

      when {
        isRussian(text) -> romanizeRussianInternal(text)
        isUkrainian(text) -> romanizeUkrainianInternal(text)
        isSerbian(text) -> romanizeCyrillicWithMap(text, SERBIAN_ROMAJI_MAP)
        isBulgarian(text) -> romanizeCyrillicWithMap(text, BULGARIAN_ROMAJI_MAP)
        isBelarusian(text) -> romanizeBelarusianInternal(text)
        isKyrgyz(text) -> romanizeCyrillicWithMap(text, KYRGYZ_ROMAJI_MAP)
        isMacedonian(text) -> romanizeCyrillicWithMap(text, MACEDONIAN_ROMAJI_MAP)
        else -> null
      }
    }

  private fun romanizeCyrillicWords(
    text: String,
    transformWord: (String, StringBuilder) -> Unit,
  ): String {
    val builder = StringBuilder(text.length)
    val words = text.split(WORD_SPLIT_REGEX).filter { it.isNotEmpty() }
    for (word in words) {
      if (word.matches(PUNCTUATION_REGEX) || word.isBlank()) {
        builder.append(word)
      } else {
        transformWord(word, builder)
      }
    }
    return builder.toString()
  }

  private fun romanizeCyrillicWithMap(text: String, specificMap: Map<String, String>): String =
    romanizeCyrillicWords(text) { word, builder ->
      for (ch in word) {
        val charStr = ch.toString()
        builder.append(specificMap[charStr] ?: GENERAL_CYRILLIC_ROMAJI_MAP[charStr] ?: charStr)
      }
    }

  private fun romanizeRussianInternal(text: String): String =
    romanizeCyrillicWords(text) { word, builder ->
      var i = 0
      while (i < word.length) {
        if (i + 2 < word.length) {
          val trigram = word.substring(i, i + 3)
          val mapped = RUSSIAN_ROMAJI_MAP[trigram]
          if (mapped != null) {
            builder.append(mapped)
            i += 3
            continue
          }
        }
        val charStr = word[i].toString()
        val isWordInitialIe =
          (charStr == "е" || charStr == "Е") && (i == 0 || word[i - 1].isWhitespace())
        builder.append(
          if (isWordInitialIe) {
            if (charStr == "е") "ye" else "Ye"
          } else {
            GENERAL_CYRILLIC_ROMAJI_MAP[charStr] ?: charStr
          }
        )
        i += 1
      }
    }

  private fun romanizeUkrainianInternal(text: String): String =
    romanizeCyrillicWords(text) { word, builder ->
      for (i in word.indices) {
        val charStr = word[i].toString()
        val afterConsonant = i > 0 && word[i - 1].isLetter() && !isCyrillicVowel(word[i - 1])
        val palatalized =
          if (afterConsonant) {
            when (charStr) {
              "Ю" -> "Iu"
              "ю" -> "iu"
              "Я" -> "Ia"
              "я" -> "ia"
              else -> null
            }
          } else {
            null
          }
        builder.append(
          palatalized
            ?: UKRAINIAN_ROMAJI_MAP[charStr]
            ?: GENERAL_CYRILLIC_ROMAJI_MAP[charStr]
            ?: charStr
        )
      }
    }

  private fun romanizeBelarusianInternal(text: String): String =
    romanizeCyrillicWords(text) { word, builder ->
      for (i in word.indices) {
        val charStr = word[i].toString()
        val isWordInitialIe =
          (charStr == "е" || charStr == "Е") && (i == 0 || word[i - 1].isWhitespace())
        builder.append(
          if (isWordInitialIe) {
            if (charStr == "е") "ye" else "Ye"
          } else {
            BELARUSIAN_ROMAJI_MAP[charStr] ?: GENERAL_CYRILLIC_ROMAJI_MAP[charStr] ?: charStr
          }
        )
      }
    }

  private fun matchesCyrillicScript(
    text: String,
    letters: Set<String>,
    specificLetters: Set<String> = emptySet(),
  ): Boolean {
    var hasMatchingLetter = false
    for (ch in text) {
      val s = ch.toString()
      val inScript = s in letters || s in specificLetters
      if (inScript) {
        hasMatchingLetter = true
      } else if (ch in '\u0400'..'\u04FF') {
        return false
      }
    }
    return hasMatchingLetter
  }

  fun isRussian(text: String): Boolean = matchesCyrillicScript(text, RUSSIAN_CYRILLIC_LETTERS)

  fun isUkrainian(text: String): Boolean =
    matchesCyrillicScript(text, UKRAINIAN_CYRILLIC_LETTERS, UKRAINIAN_SPECIFIC_CYRILLIC_LETTERS)

  fun isSerbian(text: String): Boolean =
    matchesCyrillicScript(text, SERBIAN_CYRILLIC_LETTERS, SERBIAN_SPECIFIC_CYRILLIC_LETTERS)

  fun isBulgarian(text: String): Boolean = matchesCyrillicScript(text, BULGARIAN_CYRILLIC_LETTERS)

  fun isBelarusian(text: String): Boolean =
    matchesCyrillicScript(text, BELARUSIAN_CYRILLIC_LETTERS, BELARUSIAN_SPECIFIC_CYRILLIC_LETTERS)

  fun isKyrgyz(text: String): Boolean =
    matchesCyrillicScript(text, KYRGYZ_CYRILLIC_LETTERS, KYRGYZ_SPECIFIC_CYRILLIC_LETTERS)

  fun isMacedonian(text: String): Boolean =
    matchesCyrillicScript(text, MACEDONIAN_CYRILLIC_LETTERS, MACEDONIAN_SPECIFIC_CYRILLIC_LETTERS)

  fun isJapanese(text: String): Boolean = text.any { ch ->
    ch in '\u3040'..'\u309F' || ch in '\u30A0'..'\u30FF' || ch in '\u4E00'..'\u9FFF'
  }

  fun isKorean(text: String): Boolean = text.any { ch -> ch in '\uAC00'..'\uD7A3' }

  fun isChinese(text: String): Boolean {
    if (text.isEmpty()) return false
    val cjkCharCount = text.count { ch -> ch in '\u4E00'..'\u9FFF' }
    val kanaCount = text.count { ch -> ch in '\u3040'..'\u309F' || ch in '\u30A0'..'\u30FF' }
    return cjkCharCount > 0 && (kanaCount.toDouble() / text.length.toDouble()) < 0.1
  }

  fun isHindi(text: String): Boolean = text.any { ch -> ch in '\u0900'..'\u097F' }

  suspend fun romanizeHindi(text: String): String =
    withContext(Dispatchers.Default) {
      romanizeWithDigraphMap(text, DEVANAGARI_ROMAJI_MAP)
    }

  fun isPunjabi(text: String): Boolean = text.any { ch -> ch in '\u0A00'..'\u0A7F' }

  suspend fun romanizePunjabi(text: String): String =
    withContext(Dispatchers.Default) {
      val sb = StringBuilder(text.length)
      var i = 0
      while (i < text.length) {
        val char = text[i]
        if (char == '\u0A71') {
          val nextMapped = text.getOrNull(i + 1)?.toString()?.let(GURMUKHI_ROMAJI_MAP::get)
          if (!nextMapped.isNullOrEmpty()) sb.append(nextMapped[0])
          i++
          continue
        }
        val twoChar = if (i + 1 < text.length) text.substring(i, i + 2) else null
        val mappedTwoChar = twoChar?.let(GURMUKHI_ROMAJI_MAP::get)
        if (mappedTwoChar != null) {
          sb.append(mappedTwoChar)
          i += 2
        } else {
          val str = char.toString()
          sb.append(GURMUKHI_ROMAJI_MAP[str] ?: str)
          i++
        }
      }
      sb.toString()
    }

  private fun romanizeWithDigraphMap(text: String, mapping: Map<String, String>): String {
    val sb = StringBuilder(text.length)
    var i = 0
    while (i < text.length) {
      val twoChar = if (i + 1 < text.length) text.substring(i, i + 2) else null
      val mappedTwoChar = twoChar?.let(mapping::get)
      if (mappedTwoChar != null) {
        sb.append(mappedTwoChar)
        i += 2
      } else {
        val charStr = text[i].toString()
        sb.append(mapping[charStr] ?: charStr)
        i += 1
      }
    }
    return sb.toString()
  }

  private fun isCyrillicVowel(char: Char): Boolean = "АаЕеЄєИиІіЇїОоУуЮюЯяЫыЭэ".contains(char)
}
