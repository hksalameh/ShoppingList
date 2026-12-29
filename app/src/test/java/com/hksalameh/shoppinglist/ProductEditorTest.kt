package com.hksalameh.shoppinglist

import org.junit.Assert.*
import org.junit.Test

class ProductEditorTest {
 private val bought=ShoppingItem("milk","حليب","ألبان",true,true,"٢ لتر",3400,4300,4300,"٢ لتر",100,true)
 private val rice=ShoppingItem("rice","رز","حبوب",true,false,"١ كغ",2000)
 private val catalogue=listOf(bought,rice)

 @Test fun duplicateAddNeverReusesPurchasedProduct(){
   assertNull(productEditorResult(catalogue,null,"new","  حَلِيب  ","قسم مختلف","١ لتر",1000,null))
   assertEquals(bought,catalogue.first())
   assertEquals(4300L,catalogue.first().actualPrice)
 }

 @Test fun duplicateRenameNeverChangesEitherItem(){
   assertNull(productEditorResult(catalogue,"rice","unused","حليب","حبوب","١ كغ",2000,null))
   assertEquals(listOf(bought,rice),catalogue)
 }

 @Test fun explicitUniqueEditKeepsIdentityAndPurchaseState(){
   val result=productEditorResult(catalogue,"milk","unused","حليب كامل الدسم","ألبان","٢ لتر",3400,4500)!!
   assertEquals("milk",result.id);assertTrue(result.selected);assertTrue(result.purchased)
   assertEquals(4500L,result.actualPrice);assertEquals(4500L,result.lastPrice)
   assertEquals(100L,result.lastPurchasedAt)
   assertEquals(bought,catalogue.first())
 }

 @Test fun uniqueNewProductAddedToCartWithoutOverwritingHistory(){
   val result=productEditorResult(catalogue,null,"honey","عسل","مواد غذائية","١ كغ",6200,null)!!
   assertEquals("honey",result.id);assertTrue(result.selected);assertFalse(result.purchased)
   assertEquals(6200L,result.expectedPrice);assertNull(result.actualPrice);assertNull(result.lastPrice)
   assertEquals(2,catalogue.size)
 }

 @Test fun invalidOrMissingProductDoesNotBecomeNewRecord(){
   assertNull(productEditorResult(catalogue,"missing","new","عسل","مواد","",null,null))
   assertNull(productEditorResult(catalogue,null,"new","   ","مواد","",null,null))
 }

 @Test fun oldDuplicatesCanBeRepairedButNotCreatedByRename(){
   val legacy=catalogue+bought.copy(id="milk-duplicate")
   val adjusted=productEditorResult(legacy,"milk","unused","حليب","ألبان","٢ لتر",3400,4500)
   assertEquals("milk",adjusted?.id)
   val repaired=productEditorResult(legacy,"milk-duplicate","unused","حليب قليل الدسم","ألبان","١ لتر",2000,null)
   assertEquals("حليب قليل الدسم",repaired?.name)
   assertNull(productEditorResult(legacy,"rice","unused","حليب","حبوب","",null,null))
 }
}
