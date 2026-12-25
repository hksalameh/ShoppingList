package com.hksalameh.shoppinglist
import org.junit.Assert.*
import org.junit.Test
class ShoppingDomainTest {
 @Test fun jordanianPricesAreExact(){assertEquals(3400L,parseFils("٣.٤٠"));assertEquals(4300L,parseFils("٤٫٣"));assertEquals(7700L,parseFils("3.40")!!+parseFils("4.3")!!);assertEquals(1L,parseFils("0.001"));assertNull(parseFils("3.4001"));assertNull(parseFils("-5"));assertNull(parseFils("1 2"))}
 @Test fun quantitiesMustMatchForOldPrices(){assertTrue(sameQuantity("٢ كيلو","2 كيلو"));assertFalse(sameQuantity("2 كيلو","1 كيلو"))}
 @Test fun receiptRequiresHumanReviewOnAmbiguity(){val one=receiptCandidate("رز ٤٫٣٠",.95f)!!;assertEquals(4300L,one.price);assertFalse(one.uncertain);assertTrue(receiptCandidate("رز 2.0 4.0",.95f)!!.uncertain);assertTrue(receiptCandidate("رز 4.0",.6f)!!.uncertain);assertNull(receiptCandidate("رز 1234567",.95f)!!.price);assertTrue(receiptCandidate("المجموع ٤.٣٠",.95f)!!.total)}
 @Test fun totalsPreferActualAndExcludeNotPurchased(){val trip=ShoppingTrip("a",0,listOf(TripItem("1","رز","أرز","2",true,3400,4300),TripItem("2","حليب","ألبان","1",true,1500,null),TripItem("3","شاي","مواد","1",false,2000,null)));assertEquals(5800L,trip.paidKnown);assertEquals(4300L,trip.confirmedActual)}
 @Test fun legacyCategoriesPreserveCustomPlacement(){assertEquals(ShoppingCategories.CANNED,ShoppingCategories.migrate("تونة","مواد غذائية",true));assertEquals("ممر ٤",ShoppingCategories.migrate("تونة","ممر ٤",false))}
}
