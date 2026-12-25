package com.hksalameh.shoppinglist

import kotlin.math.abs
import kotlin.math.ln

internal data class ShoppingSpelling(val name: String, val text: String)

internal data class ShoppingCtcMatch(val name: String, val loss: Float, val margin: Float)

/** Compares catalog names against the actual sequence of OCR character probabilities. */
internal class ShoppingCtc(dictionary: List<String>, spellings: List<ShoppingSpelling>) {
    private data class Candidate(val name: String, val positions: IntArray)
    private val classes = dictionary.size
    private val known = dictionary.withIndex().associate { it.value to it.index }
    private val candidates = spellings.mapNotNull { variant ->
        val visual = logicalArabicText(variant.text)
        val ids = visual.map { known[it.toString()] ?: return@mapNotNull null }
        if (ids.size < 2 || ids.size > 44) return@mapNotNull null
        val positions = IntArray(ids.size * 2 + 1)
        for ((index, id) in ids.withIndex()) positions[index * 2 + 1] = id
        Candidate(variant.name, positions)
    }

    fun match(probabilities: FloatArray, length: Int): ShoppingCtcMatch? {
        if (length < 2 || probabilities.isEmpty() || probabilities.size % classes != 0) return null
        val steps = probabilities.size / classes
        val logProbs = FloatArray(probabilities.size)
        var greedy = 0f
        for (step in 0 until steps) {
            var peak = 0f
            for (i in step * classes until (step + 1) * classes) {
                val p = probabilities[i].coerceIn(1e-12f, 1f)
                peak = maxOf(peak, p)
                logProbs[i] = ln(p)
            }
            greedy += ln(peak)
        }
        val scores = mutableMapOf<String, Float>()
        for (candidate in candidates) {
            val count = candidate.positions.size / 2
            if (abs(count - length) > maxOf(3, length / 4) || count > steps) continue
            val likelihood = score(candidate.positions, logProbs, steps)
            val previous = scores[candidate.name]
            if (previous == null || likelihood > previous) scores[candidate.name] = likelihood
        }
        val sorted = scores.entries.sortedByDescending { it.value }
        val best = sorted.firstOrNull() ?: return null
        val margin = sorted.getOrNull(1)?.let { best.value - it.value } ?: return null
        return ShoppingCtcMatch(best.key, (greedy - best.value).coerceAtLeast(0f), margin)
    }

    private fun score(positions: IntArray, probabilities: FloatArray, steps: Int): Float {
        var previous = FloatArray(positions.size) { Float.NEGATIVE_INFINITY }
        var current = FloatArray(positions.size)
        previous[0] = 0f
        for (step in 0 until steps) {
            val offset = step * classes
            for (i in positions.indices) {
                val token = positions[i]
                var best = previous[i]
                if (i > 0) best = maxOf(best, previous[i - 1])
                if (i > 1 && token != 0 && token != positions[i - 2]) {
                    best = maxOf(best, previous[i - 2])
                }
                current[i] = best + probabilities[offset + token]
            }
            val swap = previous
            previous = current
            current = swap
        }
        return maxOf(previous.last(), previous[previous.lastIndex - 1])
    }
}

internal fun chooseShoppingCtc(matches: List<ShoppingCtcMatch>): String? {
    val ranked = matches.filter { it.loss.isFinite() }.sortedBy { it.loss }
    val strongest = ranked.firstOrNull() ?: return null
    val length = strongest.name.count { !it.isWhitespace() }
    val limit = (length * 0.9f + 2f).coerceIn(6f, 13f)
    val conflicting = ranked.drop(1).firstOrNull { itemKey(it.name) != itemKey(strongest.name) }
    if (strongest.loss > limit || strongest.margin < 2.8f ||
        conflicting != null && conflicting.loss - strongest.loss < 2.3f
    ) return null
    return strongest.name
}

internal data class RecognizedLine(
    val text: String, val confidence: Float, val catalogMatch: ShoppingCtcMatch?
)

internal data class ReviewedOcr(val item: ImportItem, val suggestion: String?)

internal fun resolveShoppingOcr(
    reads: List<RecognizedLine>, vocabulary: ShoppingVocabulary, handwriting: Boolean
): ReviewedOcr? {
    val candidates = reads.mapNotNull candidate@ { result ->
        val text = result.text
        val item = parseShoppingText(text).singleOrNull() ?: return@candidate null
        if (handwriting && text.count { it.isLetter() && Character.UnicodeScript.of(it.code) == Character.UnicodeScript.ARABIC } < 2) {
            return@candidate null
        }
        item to result.confidence
    }
    val best = candidates.map { (item, confidence) ->
        val suggestion = vocabulary.suggest(item.name)
        val match = when {
            confidence < 0.45f -> 0f
            vocabulary.isExact(item.name) -> 0.30f
            suggestion != null -> 0.12f
            else -> 0f
        }
        val mixedScript = handwriting && item.name.any { it in 'A'..'Z' || it in 'a'..'z' }
        val score = confidence + match - if (mixedScript) 0.10f else 0f
        Triple(item, suggestion, score)
    }.maxByOrNull { it.third }
    if (best == null && !handwriting) return null
    val raw = best?.first ?: ImportItem("")
    val hasExplicitAmount = raw.quantity.any { it.isLetter() } ||
        (raw.quantity.isNotBlank() && candidates.count { it.first.quantity == raw.quantity } > 1)
    val match = chooseShoppingCtc(reads.mapNotNull { it.catalogMatch })
    val item = if (match != null && !hasExplicitAmount &&
        (!vocabulary.isExact(raw.name) || itemKey(match) == itemKey(raw.name) ||
            vocabulary.suggest(raw.name) == match)
    ) ImportItem(match) else raw
    return ReviewedOcr(item, best?.second.takeIf { item == raw })
}


internal data class OcrApproval(val item: ImportItem, val needsReview: Boolean)

/**
 * Use observed agreement, not a fixed percentage alone. A guessed catalogue
 * match, conflicting label/quantity, multi-item line, or unknown ambiguous name
 * stays a question. This does not add anything until the user accepts the batch.
 */
internal fun assessOcrApproval(
    reads: List<RecognizedLine>, resolved: ReviewedOcr?, vocabulary: ShoppingVocabulary
): OcrApproval {
    val proposed = resolved?.item ?: ImportItem("")
    if (proposed.name.isBlank()) return OcrApproval(proposed, true)
    val canonical = vocabulary.exactLabel(proposed.name)
    val item = if (canonical != null) proposed.copy(name=canonical) else proposed
    if (item.name.any { it in 'A'..'Z' || it in 'a'..'z' } ||
        reads.any { it.text.contains('+') || it.text.contains('＋') })
        return OcrApproval(item,true)
    val parsed = reads.mapNotNull { r ->
        parseShoppingText(r.text).singleOrNull()?.let { it to r.confidence }
    }
    fun quantityMatches(a:String,b:String) = (a.isBlank()==b.isBlank()) && sameQuantity(a,b)
    fun label(i:ImportItem)=vocabulary.exactLabel(i.name)
    val matching = parsed.filter { (i,_) ->
        (if(canonical!=null)label(i)==canonical else itemKey(i.name)==itemKey(item.name)) &&
            quantityMatches(i.quantity,item.quantity)
    }
    val conflict=parsed.any{(i,c)-> c>=.58f && (
        if(canonical!=null) ((label(i)!=null&&label(i)!=canonical) ||
            (label(i)==canonical&&!quantityMatches(i.quantity,item.quantity)))
        else (itemKey(i.name)!=itemKey(item.name)||!quantityMatches(i.quantity,item.quantity))
    )}
    if(conflict)return OcrApproval(item,true)
    val direct = if(canonical!=null)
        matching.any{it.second>=.78f} || matching.count{it.second>=.57f}>=2
    else matching.count{it.second>=.90f}>=2 && item.name.count{it.isLetter()}>=4
    if(direct)return OcrApproval(item,false)
    // The catalogue decoder compares probabilities for every glyph, including
    // second-choice characters. On handwriting, greedy text may have several
    // substitutions despite a convincing full-word catalogue match. Compare
    // loss per character and margin versus the next label on both image passes.
    if(canonical!=null&&item.quantity.isBlank()&&parsed.none{it.first.quantity.isNotBlank()}){
        val consensus=reads.mapNotNull{it.catalogMatch}.filter{
            vocabulary.exactLabel(it.name)==canonical && it.loss.isFinite()
        }.sortedBy{it.loss}
        if(consensus.size>=2){
            val best=consensus[0];val supporting=consensus[1]
            val letters=canonical.count{it.isLetter()}.coerceAtLeast(1)
            val leadingLoss=best.loss/letters;val supportingLoss=supporting.loss/letters
            val separated=best.margin>=maxOf(5f,best.loss*.7f) &&
                supporting.margin>=maxOf(5f,supporting.loss*.7f)
            val rawNear=parsed.count{(i,c)->c>=.60f&&
                (label(i)==canonical||vocabulary.suggest(i.name)==canonical)}
            val phraseWords=itemKey(canonical).split(' ').filter{it.length>=4}
            val partial=phraseWords.any{w->parsed.any{(i,c)->c>=.60f&&itemKey(i.name).split(' ').contains(w)}}
            // Two very strong readings are sufficient even when greedy text is
            // corrupted. Otherwise require corroboration of the name or phrase.
            val decisive=leadingLoss<=.65f&&supportingLoss<=1.20f&&
                (best.margin>=8f||supporting.margin>=8f)
            val supported=(rawNear>=1||partial||minOf(best.margin,supporting.margin)>=12f)&&
                leadingLoss<=.95f&&supportingLoss<=1.45f
            val veryCloseTwice=rawNear>=2&&leadingLoss<=1.25f&&supportingLoss<=1.5f&&
                minOf(best.margin,supporting.margin)>=8f
            if(separated&&(decisive||supported||veryCloseTwice))return OcrApproval(item,false)
        }
    }
    return OcrApproval(item,true)
}
