package com.hksalameh.shoppinglist
import org.junit.Assert.*
import org.junit.Test
class ShoppingDomainTest {
 @Test fun jordanianPricesAreExact(){assertEquals(3400L,parseFils("٣.٤٠"));assertEquals(4300L,parseFils("٤٫٣"));assertEquals(7700L,parseFils("3.40")!!+parseFils("4.3")!!);assertEquals(1L,parseFils("0.001"));assertNull(parseFils("3.4001"));assertNull(parseFils("-5"));assertNull(parseFils("1 2"))}
 @Test fun quantitiesMustMatchForOldPrices(){assertTrue(sameQuantity("٢ كيلو","2 كيلو"));assertFalse(sameQuantity("2 كيلو","1 كيلو"))}
 @Test fun receiptRequiresHumanReviewOnAmbiguity(){val one=receiptCandidate("رز ٤٫٣٠",.95f)!!;assertEquals(4300L,one.price);assertFalse(one.uncertain);assertTrue(receiptCandidate("رز 2.0 4.0",.95f)!!.uncertain);assertTrue(receiptCandidate("رز 4.0",.6f)!!.uncertain);assertNull(receiptCandidate("رز 1234567",.95f)!!.price);assertTrue(receiptCandidate("المجموع ٤.٣٠",.95f)!!.total)}
 @Test fun totalsPreferActualAndExcludeNotPurchased(){val trip=ShoppingTrip("a",0,listOf(TripItem("1","رز","أرز","2",true,3400,4300),TripItem("2","حليب","ألبان","1",true,1500,null),TripItem("3","شاي","مواد","1",false,2000,null)));assertEquals(5800L,trip.paidKnown);assertEquals(4300L,trip.confirmedActual)}
 @Test fun legacyCategoriesPreserveCustomPlacement(){assertEquals(ShoppingCategories.CANNED,ShoppingCategories.migrate("تونة","مواد غذائية",true));assertEquals("ممر ٤",ShoppingCategories.migrate("تونة","ممر ٤",false))}

 @Test fun marketMultiSelectAndGlobalArabicSearch(){
   val cart=listOf(ShoppingItem("1","رز بسمتي","حبوب",true),ShoppingItem("2","لبنة تركية","ألبان",true),ShoppingItem("3","بيض","ألبان",true,true,actualPrice=2500),ShoppingItem("4","تونة","معلبات",true))
   val selected=toggleAisle(toggleAisle(emptyList(),"حبوب"),"ألبان")
   assertEquals(setOf("1","2","3"),marketItems(cart,selected.toSet(),"",false,false).map{it.id}.toSet())
   assertEquals(listOf("4"),marketItems(cart,selected.toSet(),"تونه",true,false).map{it.id})
   assertEquals(listOf("3"),marketItems(cart,selected.toSet(),"بيض",true,false).map{it.id})
   assertEquals(listOf("1","2"),marketItems(cart,selected.toSet(),"",false,true).map{it.id})
   assertEquals(listOf("2"),marketItems(cart,selected.toSet(),"تركيه لبنه",false,false).map{it.id})
   assertEquals(listOf("حبوب"),toggleAisle(selected,"ألبان"))
 }
 @Test fun actualPriceRecordsReferenceImmediately(){
   val old=ShoppingItem("1","رز","حبوب",true,false,"2 كغ",3400)
   val changed=old.withActualPurchase(4300,now=10)
   assertTrue(changed.purchased);assertEquals(4300L,changed.actualPrice);assertEquals(3400L,changed.expectedPrice)
   assertEquals(4300L,changed.lastPrice);assertEquals("2 كغ",changed.lastQuantity);assertEquals(10L,changed.lastPurchasedAt)
 }
 @Test fun distinguishesReceiptRoundingFromDiscrepancy(){assertEquals(0,receiptTotalStatus(500,500));assertEquals(1,receiptTotalStatus(500,501));assertEquals(2,receiptTotalStatus(500,505))}
}
