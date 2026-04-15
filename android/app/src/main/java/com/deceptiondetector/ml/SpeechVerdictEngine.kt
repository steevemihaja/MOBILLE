package com.deceptiondetector.ml

import java.text.Normalizer
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max

class SpeechVerdictEngine {
    private val positiveWords = setOf(
        "bien",
        "bonne",
        "bon",
        "merci",
        "bonjour",
        "respect",
        "amour",
        "aide",
        "utile",
        "constructif",
        "calme",
        "clair",
        "solution",
        "propre",
        "gentil",
        "sincere",
        "positif",
        "excellent",
        "parfait",
        "reussi",
        "reussir",
        "encourage",
        "encourager",
        "solidarite",
        "important",
        "plaisir",
        "joli",
        "bravo"
    )

    private val connectorWords = setOf(
        "et",
        "mais",
        "car",
        "donc",
        "alors",
        "avec",
        "pour",
        "que",
        "qui",
        "dans",
        "sur",
        "sans",
        "si",
        "quand",
        "comme",
        "parce",
        "puis",
        "apres",
        "avant"
    )

    private val nonsenseWords = setOf(
        "blabla",
        "blah",
        "machin",
        "truc",
        "n",
        "importe",
        "nimporte",
        "nawak",
        "baratin",
        "pipo",
        "bidon",
        "xxx",
        "zzz",
        "lol",
        "mdr",
        "random",
        "test"
    )

    fun inspect(text: String): TextAnalysisSnapshot {
        val words = tokenize(text)
        if (words.isEmpty()) {
            return TextAnalysisSnapshot.EMPTY
        }

        val uniqueCount = words.distinct().size
        val positiveCount = words.count { it in positiveWords }
        val connectorCount = words.count { it in connectorWords }
        val nonsenseCount = countNonsenseWords(words, text)
        val wordCount = words.size
        val uniqueWordRatio = uniqueCount.toFloat() / wordCount.toFloat()
        val nonsenseRatio = nonsenseCount.toFloat() / wordCount.toFloat()
        val averageWordLength = words.sumOf { it.length }.toFloat() / wordCount.toFloat()
        val structureScore = (wordCount.toFloat() / 5f).coerceIn(0f, 1f)
        val varietyScore = uniqueWordRatio.coerceIn(0f, 1f)
        val lengthScore = sentenceLengthScore(averageWordLength)
        val positivityScore = (positiveCount.toFloat() / max(wordCount, 1).toFloat()).coerceIn(0f, 1f)
        val connectorScore = (connectorCount.toFloat() / max(wordCount, 1).toFloat()).coerceIn(0f, 1f)

        val coherenceScore = (
            structureScore * 0.35f +
                varietyScore * 0.20f +
                lengthScore * 0.25f +
                positivityScore * 0.10f +
                connectorScore * 0.10f -
                nonsenseRatio.coerceIn(0f, 1f) * 0.65f
            ).coerceIn(0f, 1f)

        return TextAnalysisSnapshot(
            wordCount = wordCount,
            uniqueWordRatio = uniqueWordRatio.coerceIn(0f, 1f),
            positiveWordCount = positiveCount,
            connectorCount = connectorCount,
            nonsenseRatio = nonsenseRatio.coerceIn(0f, 1f),
            averageWordLength = averageWordLength,
            coherenceScore = coherenceScore
        )
    }

    fun analyze(text: String, threshold: Float): DetectionResult {
        val normalizedText = text.trim().replace(WHITESPACE_REGEX, " ")
        val snapshot = inspect(normalizedText)
        val isGood = snapshot.wordCount >= 2 &&
            snapshot.nonsenseRatio < 0.45f &&
            snapshot.coherenceScore >= threshold.coerceIn(0.35f, 0.95f)

        val label = if (isGood) "Vrai" else "Faux"
        val subtitle = when {
            normalizedText.isBlank() -> "Aucun mot reconnu."
            snapshot.wordCount < 2 -> "Phrase trop courte pour etre fiable."
            snapshot.nonsenseRatio >= 0.45f -> "Le texte ressemble a du bruit ou a des mots repetes."
            isGood -> "Phrase coherente et constructive reconnue."
            else -> "La phrase est trop confuse ou trop vague."
        }

        return DetectionResult(
            score = snapshot.coherenceScore,
            label = label,
            subtitle = subtitle,
            isLie = !isGood,
            mode = AnalysisMode.DEMO,
            sourceText = normalizedText,
            textStats = snapshot
        )
    }

    private fun tokenize(text: String): List<String> {
        val normalized = normalizeText(text)
        if (normalized.isBlank()) return emptyList()
        return WORD_REGEX.findAll(normalized)
            .map { it.value }
            .toList()
    }

    private fun normalizeText(text: String): String {
        val lower = text.lowercase(Locale.getDefault())
        val normalized = Normalizer.normalize(lower, Normalizer.Form.NFD)
        return DIACRITICS_REGEX.replace(normalized, "")
    }

    private fun countNonsenseWords(words: List<String>, text: String): Int {
        val normalizedPhrase = normalizePhrase(text)
        if (EXPLICIT_NONSENSE_PHRASES.any { phrase -> normalizedPhrase.contains(phrase) }) {
            return words.size
        }

        return words.count { it in nonsenseWords || looksGibberish(it) }
    }

    private fun normalizePhrase(text: String): String {
        val normalized = normalizeText(text)
        val lettersAndSpaces = NON_LETTER_REGEX.replace(normalized, " ")
        return WHITESPACE_REGEX.replace(lettersAndSpaces, " ").trim()
    }

    private fun sentenceLengthScore(averageWordLength: Float): Float {
        val distanceFromIdeal = abs(averageWordLength - IDEAL_WORD_LENGTH)
        return (1f - (distanceFromIdeal / IDEAL_WORD_LENGTH)).coerceIn(0f, 1f)
    }

    private fun looksGibberish(word: String): Boolean {
        if (word.length <= 1) return true
        if (word.all { it.isDigit() }) return true
        if (REPEATED_CHAR_REGEX.containsMatchIn(word)) return true

        val vowelCount = word.count { it in VOWELS }
        if (word.length >= 4 && vowelCount == 0) return true

        val letterCount = word.count { it.isLetter() }
        if (letterCount == 0) return true
        val letterRatio = letterCount.toFloat() / word.length.toFloat()
        return letterRatio < 0.6f
    }

    private companion object {
        val WORD_REGEX = Regex("\\p{L}+")
        val DIACRITICS_REGEX = Regex("\\p{Mn}+")
        val NON_LETTER_REGEX = Regex("[^\\p{L}\\s]+")
        val WHITESPACE_REGEX = Regex("\\s+")
        val REPEATED_CHAR_REGEX = Regex("(.)\\1{2,}")
        val VOWELS = setOf('a', 'e', 'i', 'o', 'u', 'y')
        val EXPLICIT_NONSENSE_PHRASES = setOf(
            "n importe quoi",
            "blabla",
            "machin truc",
            "nawak",
            "baratin",
            "pipo",
            "bidon"
        )
        const val IDEAL_WORD_LENGTH = 4.5f
    }
}
