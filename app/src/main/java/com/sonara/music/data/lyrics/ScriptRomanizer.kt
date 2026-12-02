package com.sonara.music.data.lyrics

/**
 * Lightweight 100% offline phonetic romanizer for Korean Hangul (Revised Romanization)
 * and Japanese Kana (Hepburn), plus script detection for ML Kit translation source hints.
 */
object ScriptRomanizer {

    enum class DetectedScript {
        LATIN,
        KOREAN,
        JAPANESE,
        CHINESE,
        OTHER
    }

    fun detectScript(text: String): DetectedScript {
        var hangul = 0
        var kana = 0
        var han = 0
        var latin = 0
        for (ch in text) {
            val code = ch.code
            when {
                code in 0xAC00..0xD7A3 || code in 0x1100..0x11FF || code in 0x3130..0x318F -> hangul++
                code in 0x3040..0x309F || code in 0x30A0..0x30FF -> kana++
                code in 0x4E00..0x9FFF -> han++
                ch in 'A'..'Z' || ch in 'a'..'z' -> latin++
            }
        }
        return when {
            hangul >= 2 -> DetectedScript.KOREAN
            kana >= 2 -> DetectedScript.JAPANESE
            han >= 3 -> DetectedScript.CHINESE
            latin > 0 -> DetectedScript.LATIN
            else -> DetectedScript.OTHER
        }
    }

    fun needsRomanization(text: String): Boolean {
        val script = detectScript(text)
        return script == DetectedScript.KOREAN || script == DetectedScript.JAPANESE
    }

    fun romanizeLine(line: String): String? {
        if (!needsRomanization(line)) return null
        val sb = StringBuilder(line.length * 2)
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            val code = ch.code
            when {
                // Korean Hangul syllable block decomposition (U+AC00..U+D7A3)
                code in 0xAC00..0xD7A3 -> {
                    val syllableIndex = code - 0xAC00
                    val lead = syllableIndex / (21 * 28)
                    val vowel = (syllableIndex % (21 * 28)) / 28
                    val tail = syllableIndex % 28
                    sb.append(HANGUL_LEAD[lead])
                    sb.append(HANGUL_VOWEL[vowel])
                    sb.append(HANGUL_TAIL[tail])
                    i++
                }
                // Small tsu gemination (っ / ッ)
                ch == 'っ' || ch == 'ッ' -> {
                    val nextRom = if (i + 1 < line.length) lookupKana(line, i + 1)?.first else null
                    val firstConsonant = nextRom?.firstOrNull()?.takeIf { it.isLetter() }
                    if (firstConsonant != null) {
                        sb.append(if (firstConsonant == 'c') 't' else firstConsonant)
                    }
                    i++
                }
                // Long vowel mark (ー)
                ch == 'ー' -> {
                    val prev = sb.lastOrNull()
                    if (prev != null && prev in "aeiou") sb.append(prev)
                    i++
                }
                // Japanese Hiragana / Katakana (2-char digraphs first, then 1-char)
                code in 0x3040..0x30FF -> {
                    val match = lookupKana(line, i)
                    if (match != null) {
                        sb.append(match.first)
                        i += match.second
                    } else {
                        sb.append(ch)
                        i++
                    }
                }
                else -> {
                    sb.append(ch)
                    i++
                }
            }
        }
        val result = sb.toString().replace(Regex("\\s+"), " ").trim()
        return result.takeIf { it.isNotBlank() && it != line }
    }

    private fun lookupKana(text: String, index: Int): Pair<String, Int>? {
        val h1 = toHiragana(text[index])
        if (index + 1 < text.length) {
            val h2 = toHiragana(text[index + 1])
            val pair = "$h1$h2"
            KANA_DIGRAPHS[pair]?.let { return it to 2 }
        }
        KANA_SINGLE[h1]?.let { return it to 1 }
        return null
    }

    private fun toHiragana(ch: Char): Char {
        val code = ch.code
        return if (code in 0x30A1..0x30F6) (code - 0x60).toChar() else ch
    }

    private val HANGUL_LEAD = arrayOf(
        "g", "kk", "n", "d", "tt", "r", "m", "b", "pp",
        "s", "ss", "", "j", "jj", "ch", "k", "t", "p", "h"
    )

    private val HANGUL_VOWEL = arrayOf(
        "a", "ae", "ya", "yae", "eo", "e", "yeo", "ye", "o", "wa", "wae",
        "oe", "yo", "u", "wo", "we", "wi", "yu", "eu", "ui", "i"
    )

    private val HANGUL_TAIL = arrayOf(
        "", "k", "k", "k", "n", "n", "n", "t", "l", "k", "m", "l", "l", "l",
        "l", "l", "m", "p", "p", "t", "t", "ng", "t", "t", "k", "t", "p", "t"
    )

    private val KANA_DIGRAPHS = mapOf(
        "きゃ" to "kya", "きゅ" to "kyu", "きょ" to "kyo",
        "しゃ" to "sha", "しゅ" to "shu", "しょ" to "sho",
        "ちゃ" to "cha", "ちゅ" to "chu", "ちょ" to "cho",
        "にゃ" to "nya", "にゅ" to "nyu", "にょ" to "nyo",
        "ひゃ" to "hya", "ひゅ" to "hyu", "ひょ" to "hyo",
        "みゃ" to "mya", "みゅ" to "myu", "みょ" to "myo",
        "りゃ" to "rya", "りゅ" to "ryu", "りょ" to "ryo",
        "ぎゃ" to "gya", "ぎゅ" to "gyu", "ぎょ" to "gyo",
        "じゃ" to "ja", "じゅ" to "ju", "じょ" to "jo",
        "びゃ" to "bya", "びゅ" to "byu", "びょ" to "byo",
        "ぴゃ" to "pya", "ぴゅ" to "pyu", "ぴょ" to "pyo",
        "ふぁ" to "fa", "ふぃ" to "fi", "ふぇ" to "fe", "ふぉ" to "fo",
        "てぃ" to "ti", "でぃ" to "di", "ゔぁ" to "va", "ゔぃ" to "vi"
    )

    private val KANA_SINGLE = mapOf(
        'あ' to "a", 'い' to "i", 'う' to "u", 'え' to "e", 'お' to "o",
        'か' to "ka", 'き' to "ki", 'く' to "ku", 'け' to "ke", 'こ' to "ko",
        'さ' to "sa", 'し' to "shi", 'す' to "su", 'せ' to "se", 'そ' to "so",
        'た' to "ta", 'ち' to "chi", 'つ' to "tsu", 'て' to "te", 'と' to "to",
        'な' to "na", 'に' to "ni", 'ぬ' to "nu", 'ね' to "ne", 'の' to "no",
        'は' to "ha", 'ひ' to "hi", 'ふ' to "fu", 'へ' to "he", 'ほ' to "ho",
        'ま' to "ma", 'み' to "mi", 'む' to "mu", 'め' to "me", 'も' to "mo",
        'や' to "ya", 'ゆ' to "yu", 'よ' to "yo",
        'ら' to "ra", 'り' to "ri", 'る' to "ru", 'れ' to "re", 'ろ' to "ro",
        'わ' to "wa", 'を' to "wo", 'ん' to "n",
        'が' to "ga", 'ぎ' to "gi", 'ぐ' to "gu", 'げ' to "ge", 'ご' to "go",
        'ざ' to "za", 'じ' to "ji", 'ず' to "zu", 'ぜ' to "ze", 'ぞ' to "zo",
        'だ' to "da", 'ぢ' to "ji", 'づ' to "zu", 'デ' to "de", 'で' to "de", 'ど' to "do",
        'ば' to "ba", 'び' to "bi", 'ぶ' to "bu", 'べ' to "be", 'ぼ' to "bo",
        'ぱ' to "pa", 'ぴ' to "pi", 'ぷ' to "pu", 'ぺ' to "pe", 'ぽ' to "po",
        'ぁ' to "a", 'ぃ' to "i", 'ぅ' to "u", 'ぇ' to "e", 'ぉ' to "o",
        'ゃ' to "ya", 'ゅ' to "yu", 'ょ' to "yo", 'ゔ' to "vu"
    )
}
