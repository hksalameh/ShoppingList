package com.hksalameh.shoppinglist

import java.text.Normalizer

internal data class ShoppingComponent(
    val item: ImportItem,
    val suggestion: String? = null,
    val ambiguous: Boolean = false
)

internal data class CompoundOcrRow(
    val item: ImportItem,
    val suggestion: String?,
    val confidence: Float,
    val needsReview: Boolean
)

// Commas used as decimal separators must not split quantities.
private val explicitListSeparator = Regex("""[+＋&؛;]|(?<!\p{Nd})[,،]|[,،](?!\p{Nd})""")
private val conjunction = Regex("""\s+و(?:\s+|(?=\p{L}))""")
private val digits = Regex("\\p{Nd}")

/** Split a line by shopping-list syntax rather than treating a whole line as a product. */
internal fun splitShoppingComponents(raw: String, vocabulary: ShoppingVocabulary): List<ShoppingComponent>? {
    val text = Normalizer.normalize(raw, Normalizer.Form.NFC).trim()
    if (text.isEmpty()) return null
    val explicit = explicitListSeparator.split(text)
    val compound = explicit.flatMap { part -> splitConjunctions(part.trim(), vocabulary) }
        .mapNotNull(::parseSingleShoppingLine)
    val parts = if (compound.size >= 2) compound else {
        // OCR sometimes loses the plus sign. Only split an unmarked phrase if
        // the whole phrase is not known and there is a unique exact partition.
        if (explicit.size > 1 || digits.containsMatchIn(text)) return null
        exactPartition(text, vocabulary) ?: return null
    }
    if (parts.size < 2) return null

    val result = mutableListOf<ShoppingComponent>()
    var previousLabel: String? = null
    for (part in parts) {
        val exact = vocabulary.exactLabel(part.name)
        val head = previousLabel?.trim()?.split(Regex("\\s+"))?.dropLast(1)?.joinToString(" ")
            ?.takeIf { it.isNotBlank() }
        // Reuse a shared family prefix only if the expanded item actually exists.
        // Never invent an item or apply a shared quantity to every component.
        val inherited = head?.let { vocabulary.exactLabel("$it ${part.name}") }
            ?.takeIf { candidate -> itemKey(candidate) != itemKey(previousLabel.orEmpty()) }
        val alternative = inherited?.takeIf { exact != null && itemKey(it) != itemKey(exact) }
        val canonical = exact ?: inherited ?: part.name
        result.add(ShoppingComponent(
            part.copy(name = canonical),
            suggestion = alternative ?: if(exact==null && inherited==null) (head?.let{vocabulary.suggest("$it ${part.name}")} ?: vocabulary.suggest(part.name)) else null,
            ambiguous = alternative != null || (exact == null && inherited != null)
        ))
        previousLabel = if (inherited != null && exact == null) inherited else exact ?: canonical
    }
    return result
}

private fun splitConjunctions(text: String, vocabulary: ShoppingVocabulary): List<String> {
    if (text.isBlank()) return emptyList()
    val whole = parseSingleShoppingLine(text)
    if (whole != null && vocabulary.exactLabel(whole.name) != null) return listOf(text)
    val markers = conjunction.findAll(text).toList()
    if (markers.isEmpty()) return listOf(text)
    val parts = mutableListOf<String>()
    var start=0
    for ((index, mark) in markers.withIndex()){
        if(mark.range.first<start)continue
        val left=text.substring(start,mark.range.first).trim()
        val nextEnd=markers.getOrNull(index+1)?.range?.first?:text.length
        val right=text.substring(mark.range.last+1,nextEnd).trim()
        val before=parseSingleShoppingLine(left) ?: continue
        val after=parseSingleShoppingLine(right) ?: continue
        val standalone=mark.value.last().isWhitespace()
        val rightKnown=vocabulary.exactLabel(after.name)!=null
        val originalRight=text.substring(mark.range.first+1,nextEnd).trim()
        val originalKnown=parseSingleShoppingLine(originalRight)?.let{vocabulary.exactLabel(it.name)!=null}==true
        val leftKnown=vocabulary.exactLabel(before.name)!=null
        // Do not mistake the first letter of a known word (e.g. ورق) for a conjunction.
        if(standalone || rightKnown || (leftKnown && !originalKnown && after.name.count{it.isLetter()}>=3)){
            parts.add(left);start=mark.range.last+1
        }
    }
    if(parts.isEmpty())return listOf(text)
    parts.add(text.substring(start).trim());return parts
}

private fun exactPartition(text:String,vocabulary:ShoppingVocabulary):List<ImportItem>?{
    val whole=parseSingleShoppingLine(text)?:return null
    if(whole.quantity.isNotBlank()||vocabulary.exactLabel(whole.name)!=null)return null
    val words=whole.name.split(Regex("\\s+"))
    if(words.size !in 2..14)return null
    val memo=mutableMapOf<Int,List<List<ImportItem>>>()
    fun search(from:Int):List<List<ImportItem>>{
        if(from==words.size)return listOf(emptyList())
        memo[from]?.let{return it}
        val choices=mutableListOf<List<ImportItem>>()
        for(end in from+1..words.size){
            val phrase=words.subList(from,end).joinToString(" ")
            val exact=vocabulary.exactLabel(phrase)?:continue
            for(tail in search(end)){choices.add(listOf(ImportItem(exact))+tail);if(choices.size>=2)break}
            if(choices.size>=2)break
        }
        memo[from]=choices
        return choices
    }
    return search(0).singleOrNull()?.takeIf{it.size>=2}
}

/**
 * The OCR line may contain several products. Split before running the
 * single-product catalogue decoder; a whole-line CTC match is not proof
 * of any individual part. Compare pieces from both image passes.
 */
internal fun resolveCompoundShoppingOcr(
    reads: List<RecognizedLine>, vocabulary: ShoppingVocabulary
): List<CompoundOcrRow>? {
    data class ReadParts(val parts:List<ShoppingComponent>, val confidence:Float)
    val candidates=reads.mapNotNull{r->splitShoppingComponents(r.text,vocabulary)?.let{ReadParts(it,r.confidence)}}
    val best=candidates.maxWithOrNull(
        compareBy<ReadParts>{it.parts.size}
            .thenBy{it.parts.count{p->vocabulary.exactLabel(p.item.name)!=null}}
            .thenBy{it.confidence}
    )?:return null
    fun same(a:ImportItem,b:ImportItem):Boolean =
        itemKey(vocabulary.exactLabel(a.name)?:a.name)==itemKey(vocabulary.exactLabel(b.name)?:b.name) &&
            a.quantity.isBlank()==b.quantity.isBlank() && sameQuantity(a.quantity,b.quantity)
    return best.parts.mapIndexed{index,part->
        val other=candidates.filter{it!==best&&it.parts.size==best.parts.size}
        val corroborated=other.any{it.confidence>=.60f&&same(it.parts[index].item,part.item)}
        val conflict=other.any{it.confidence>=.65f&&!same(it.parts[index].item,part.item)} ||
            candidates.any{it!==best && it.parts.size!=best.parts.size && it.confidence>=.65f &&
                it.parts.none{p->same(p.item,part.item)}}
        val known=vocabulary.exactLabel(part.item.name)!=null
        val confidence=maxOf(best.confidence,other.filter{same(it.parts[index].item,part.item)}.maxOfOrNull{it.confidence}?:0f)
        val clear=known&&!part.ambiguous&&!conflict&&
            ((corroborated&&best.confidence>=.60f)||best.confidence>=.88f)
        CompoundOcrRow(part.item,part.suggestion,confidence,!clear)
    }
}
