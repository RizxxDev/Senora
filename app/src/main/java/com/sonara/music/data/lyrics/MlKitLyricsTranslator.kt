package com.sonara.music.data.lyrics

import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * On-device offline lyrics translator powered by Google ML Kit Translation.
 * Downloads the compact ~30MB language model once, then runs 100% offline.
 */
@Singleton
class MlKitLyricsTranslator @Inject constructor() {

    suspend fun translateLines(
        lines: List<String>,
        targetLanguageCode: String = TranslateLanguage.INDONESIAN
    ): Result<List<String>> = withContext(Dispatchers.IO) {
        runCatching {
            val joinedSample = lines.take(8).joinToString(" ")
            val sourceLang = guessSourceLanguage(joinedSample, targetLanguageCode)
            if (sourceLang == targetLanguageCode) {
                return@runCatching lines
            }

            val options = TranslatorOptions.Builder()
                .setSourceLanguage(sourceLang)
                .setTargetLanguage(targetLanguageCode)
                .build()
            val translator = Translation.getClient(options)
            try {
                val conditions = DownloadConditions.Builder().build()
                translator.downloadModelIfNeeded(conditions).await()
                lines.map { line ->
                    if (line.isBlank()) "" else translator.translate(line).await()
                }
            } finally {
                translator.close()
            }
        }
    }

    private fun guessSourceLanguage(sample: String, targetLang: String): String {
        return when (ScriptRomanizer.detectScript(sample)) {
            ScriptRomanizer.DetectedScript.JAPANESE -> TranslateLanguage.JAPANESE
            ScriptRomanizer.DetectedScript.KOREAN -> TranslateLanguage.KOREAN
            ScriptRomanizer.DetectedScript.CHINESE -> TranslateLanguage.CHINESE
            else -> if (targetLang == TranslateLanguage.ENGLISH) {
                TranslateLanguage.INDONESIAN
            } else {
                TranslateLanguage.ENGLISH
            }
        }
    }
}
