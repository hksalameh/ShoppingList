package com.hksalameh.shoppinglist

import org.junit.Assert.*
import org.junit.Test

class ShoppingCompoundTest {
    private val vocabulary=ShoppingVocabulary(listOf("شامبو للشعر والجسم","قهوة عربية","ورق تغليف الطعام"))

    @Test fun plusSeparatesThreeDifferentProductsOfSameFamily(){
        val items=parseShoppingText("محارم + محارم مطبخ + محارم حمام",vocabulary)
        assertEquals(listOf("محارم عادية","محارم مطبخ","محارم حمام"),items.map{it.name})
        assertEquals(3,uniqueImportItems(items).size)
        assertTrue(items.all{it.effectiveCategory==ShoppingCategories.CLEANING})
    }

    @Test fun mixedItemsGetIndependentDepartmentsAndQuantities(){
        val items=parseShoppingText("حليب ٢ لتر + تونة ٣ علب + هيل",vocabulary)
        assertEquals(listOf("٢ لتر","٣ علب",""),items.map{it.quantity})
        assertEquals(listOf(ShoppingCategories.DAIRY,ShoppingCategories.CANNED,ShoppingCategories.SPICES),items.map{it.effectiveCategory})
        assertEquals(listOf("١،٥ كيلو","٢ لتر"),parseShoppingText("رز ١،٥ كيلو، حليب ٢ لتر",vocabulary).map{it.quantity})
    }

    @Test fun attachedAndStandaloneConjunctionsWhilePreservingKnownNames(){
        assertEquals(listOf("حليب","بيض","تونة"),parseShoppingText("حليب وبيض و تونة",vocabulary).map{it.name})
        assertEquals(listOf("محارم عادية","محارم مطبخ","محارم حمام"),parseShoppingText("محارم ومحارم مطبخ ومحارم حمام",vocabulary).map{it.name})
        assertEquals(listOf("شامبو للشعر والجسم"),parseShoppingText("شامبو للشعر والجسم",vocabulary).map{it.name})
        assertEquals(listOf("ورق تغليف الطعام"),parseShoppingText("ورق تغليف الطعام",vocabulary).map{it.name})
        assertEquals(listOf("حليب","ورق تغليف الطعام"),parseShoppingText("حليب ورق تغليف الطعام",vocabulary).map{it.name})
        assertEquals(listOf("زيت زيتون"),parseShoppingText("زيت زيتون",vocabulary).map{it.name})
    }

    @Test fun implicitKnownItemsCanSeparateWithoutAPunctuationMark(){
        assertEquals(listOf("حليب","بيض","تونة"),parseShoppingText("حليب بيض تونة",vocabulary).map{it.name})
        assertEquals(listOf("محارم مطبخ","محارم حمام"),parseShoppingText("محارم مطبخ محارم حمام",vocabulary).map{it.name})
    }

    @Test fun inheritedFamilyUsesKnownCatalogueAndAmbiguityIsNotSilentlyResolved(){
        val names=splitShoppingComponents("محارم مطبخ + حمام",vocabulary)!!
        assertEquals(listOf("محارم مطبخ","محارم حمام"),names.map{it.item.name})
        assertTrue(names[1].ambiguous)
        val ambiguity=splitShoppingComponents("بهارات دجاج + لحمة",vocabulary)!!
        assertEquals("لحمة",ambiguity[1].item.name)
        assertEquals("بهارات لحمة",ambiguity[1].suggestion)
        assertTrue(ambiguity[1].ambiguous)
    }

    @Test fun compoundOcrUsesSeparateRowsAndPreservesUnclearPieces(){
        val result=resolveCompoundShoppingOcr(listOf(
            RecognizedLine("محارم + محارم مطبخ + محارم حمام",.90f,null),
            RecognizedLine("محارم ومحارم مطبخ ومحارم حمام",.82f,null)
        ),vocabulary)!!
        assertEquals(3,result.size)
        assertFalse(result.any{it.needsReview})
        val imperfect=resolveCompoundShoppingOcr(listOf(
            RecognizedLine("حليب + علبهشى + هيل",.81f,null),
            RecognizedLine("حليب + علبهنا + هيل",.76f,null)
        ),vocabulary)!!
        assertEquals(3,imperfect.size)
        assertFalse(imperfect[0].needsReview)
        assertTrue(imperfect[1].needsReview)
        assertFalse(imperfect[2].needsReview)
    }

    @Test fun disagreementAndMissingProductStayInReview(){
        val result=resolveCompoundShoppingOcr(listOf(
            RecognizedLine("حليب + بيض + تونة",.92f,null),
            RecognizedLine("حليب + بيض",.83f,null)
        ),vocabulary)!!
        assertEquals(3,result.size)
        assertFalse(result[0].needsReview)
        assertFalse(result[1].needsReview)
        assertTrue(result[2].needsReview)
    }
}
