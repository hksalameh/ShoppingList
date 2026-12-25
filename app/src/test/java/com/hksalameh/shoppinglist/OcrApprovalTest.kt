package com.hksalameh.shoppinglist
import org.junit.Assert.*
import org.junit.Test
class OcrApprovalTest {
 private val vocabulary=ShoppingVocabulary(listOf("لبنة تركية"))
 private fun decide(vararg reads:RecognizedLine):OcrApproval {
    val list=reads.toList()
    return assessOcrApproval(list,resolveShoppingOcr(list,vocabulary,true),vocabulary)
 }
 @Test fun exactCatalogItemDoesNotRequireIndividualConfirmation(){
    assertFalse(decide(RecognizedLine("حليب",.82f,null)).needsReview)
    assertFalse(decide(RecognizedLine("لبنة تركية",.65f,null),RecognizedLine("لبنه تركية",.62f,null)).needsReview)
 }
 @Test fun uncertainOrConflictingReadsRemainQuestions(){
    assertTrue(decide(RecognizedLine("عليب",.74f,null)).needsReview)
    assertTrue(decide(RecognizedLine("حليب",.88f,null),RecognizedLine("لبنة",.75f,null)).needsReview)
    assertTrue(decide(RecognizedLine("حليب ٢ لتر",.86f,null),RecognizedLine("حليب ٣ لتر",.70f,null)).needsReview)
    assertTrue(decide(RecognizedLine("بهارات دجاج + لحمة",.94f,null)).needsReview)
 }
 @Test fun strongCtcNeedsTwoPassesAndRawCorroboration(){
    val match=ShoppingCtcMatch("حليب",2f,6f)
    assertTrue(decide(RecognizedLine("عليب",.70f,match)).needsReview)
    assertFalse(decide(RecognizedLine("عليب",.64f,match),RecognizedLine("عليب",.61f,match)).needsReview)
 }
 @Test fun catalogueConfidenceScalesWithWordLengthAndRejectsWeakMargins(){
    val short=ShoppingCtcMatch("حليب",1.8f,12f)
    val second=ShoppingCtcMatch("حليب",2.4f,10f)
    assertFalse(decide(RecognizedLine("حليت",.66f,short),RecognizedLine("حليب",.62f,second)).needsReview)
    val long=ShoppingCtcMatch("سائل غسيل الملابس",5.8f,29f)
    val support=ShoppingCtcMatch("سائل غسيل الملابس",9.2f,22f)
    assertFalse(decide(RecognizedLine("سائل غسيل الملابى",.77f,long),RecognizedLine("سائل غسيل الملابم",.72f,support)).needsReview)
    val tied=ShoppingCtcMatch("حليب",2.2f,.6f)
    assertTrue(decide(RecognizedLine("عليب",.72f,tied),RecognizedLine("عليب",.69f,tied)).needsReview)
 }
 @Test fun quantityMustNotBeLost(){
    assertFalse(decide(RecognizedLine("حليب ٢ لتر",.88f,null)).needsReview)
    val result=decide(RecognizedLine("حليب ٢ لتر",.88f,null))
    assertEquals("٢ لتر",result.item.quantity)
 }
}
