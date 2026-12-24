package com.example.util

import android.content.Context
import android.net.Uri
import com.example.data.RegisteredVehicle
import com.example.data.normalizePlate
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.tasks.await

data class PlateVerificationResult(
    val detectedText: String,
    val candidatePlates: List<String>,
    val matchedVehicle: RegisteredVehicle?,
    val exactMatch: Boolean
)

object PlateMatcher {

    suspend fun verifyImage(
        context: Context,
        imageUri: Uri,
        registry: List<RegisteredVehicle>
    ): Result<PlateVerificationResult> = runCatching {
        val image = InputImage.fromFilePath(context, imageUri)
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        val result = try {
            recognizer.process(image).await()
        } finally {
            recognizer.close()
        }

        val rawText = result.text
        val candidates = extractPlateCandidates(rawText)
        val match = findBestMatch(candidates, rawText, registry)
        PlateVerificationResult(
            detectedText = rawText.trim(),
            candidatePlates = candidates,
            matchedVehicle = match?.first,
            exactMatch = match?.second ?: false
        )
    }

    fun verifyManualPlate(
        rawPlate: String,
        registry: List<RegisteredVehicle>
    ): PlateVerificationResult {
        val norm = normalizePlate(rawPlate)
        val exact = registry.firstOrNull { it.normalizedPlate == norm }
        val fuzzy = if (exact == null && norm.length >= 4) {
            registry.firstOrNull { levenshtein(it.normalizedPlate, norm) <= 1 }
        } else null
        val matched = exact ?: fuzzy
        return PlateVerificationResult(
            detectedText = rawPlate.uppercase(),
            candidatePlates = listOfNotNull(norm.takeIf { it.isNotBlank() }),
            matchedVehicle = matched,
            exactMatch = exact != null
        )
    }

    private fun extractPlateCandidates(text: String): List<String> {
        val regex = Regex("[A-Z0-9]{2}[\\s-]?[0-9A-Z]{1,2}[\\s-]?[A-Z]{0,3}[\\s-]?[0-9]{3,4}")
        val lineMatches = text.uppercase().lines().mapNotNull { line ->
            val norm = normalizePlate(line)
            if (norm.length in 5..12 && norm.any { it.isDigit() } && norm.any { it.isLetter() }) norm else null
        }
        val regexMatches = regex.findAll(text.uppercase()).map { normalizePlate(it.value) }.filter { it.length in 5..12 }.toList()
        return (lineMatches + regexMatches).distinct()
    }

    private fun findBestMatch(
        candidates: List<String>,
        fullText: String,
        registry: List<RegisteredVehicle>
    ): Pair<RegisteredVehicle, Boolean>? {
        val flattened = normalizePlate(fullText)
        // Exact candidate or substring match first
        for (veh in registry) {
            if (veh.normalizedPlate.isBlank()) continue
            if (candidates.contains(veh.normalizedPlate) || flattened.contains(veh.normalizedPlate)) {
                return veh to true
            }
        }
        // Tolerate 1 OCR substitution for dirty/angled plates
        for (veh in registry) {
            for (cand in candidates) {
                if (cand.length >= 5 && levenshtein(cand, veh.normalizedPlate) <= 1) {
                    return veh to false
                }
            }
        }
        return null
    }

    private fun levenshtein(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        val dp = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            var prev = dp[0]
            dp[0] = i
            for (j in 1..b.length) {
                val temp = dp[j]
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                dp[j] = minOf(dp[j] + 1, dp[j - 1] + 1, prev + cost)
                prev = temp
            }
        }
        return dp[b.length]
    }
}
