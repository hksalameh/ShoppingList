package com.hksalameh.shoppinglist

import java.math.BigDecimal
import java.util.Locale

fun parseFils(raw:String):Long? {
    val s=raw.trim().map{c->when(c){in '٠'..'٩'->('0'.code+c.code-'٠'.code).toChar();in '۰'..'۹'->('0'.code+c.code-'۰'.code).toChar();'٫',','->'.';else->c}}.joinToString("")
    if(!s.matches(Regex("""\d+(?:\.\d{1,3})?""")))return null
    return runCatching{BigDecimal(s).movePointRight(3).longValueExact().takeIf{it in 0L..1_000_000_000L}}.getOrNull()
}
fun money(value:Long?):String=value?.let{BigDecimal.valueOf(it,3).toPlainString()+" د.أ"}?:"غير محدد"
fun priceInput(value:Long?):String=value?.let{BigDecimal.valueOf(it,3).toPlainString()}.orEmpty()
internal fun sameQuantity(a:String,b:String):Boolean {
    fun key(s:String)=s.trim().ifBlank{"1"}.map{c->if(c in '٠'..'٩')('0'.code+c.code-'٠'.code).toChar()else c}.joinToString("").replace(Regex("\\s+")," ").lowercase(Locale.ROOT)
    return key(a)==key(b)
}
data class ShoppingItem(
 val id:String,val name:String,val category:String,val selected:Boolean=false,val purchased:Boolean=false,val quantity:String="",
 val expectedPrice:Long?=null,val actualPrice:Long?=null,val lastPrice:Long?=null,val lastQuantity:String="",val lastPurchasedAt:Long=0,
 val categoryManual:Boolean=false
)

/** Create or edit one cart product without silently reusing a different catalogue ID. */
internal fun productEditorResult(
 items:List<ShoppingItem>,id:String?,newId:String,name:String,category:String,quantity:String,expected:Long?,actual:Long?
):ShoppingItem? {
 val clean=name.trim();val key=itemKey(clean)
 if(key.isBlank())return null
 val previous=id?.let{target->items.firstOrNull{it.id==target}}
 if(id!=null&&previous==null)return null
 // A legacy duplicate can still be edited or renamed, but no new normalized-name collision is allowed.
 if(previous?.let{itemKey(it.name)}!=key&&items.any{it.id!=id&&itemKey(it.name)==key})return null
 val section=category.ifBlank{ShoppingCategories.OTHER};val qty=quantity.trim()
 if(previous==null)return ShoppingItem(newId,clean,section,selected=true,quantity=qty,expectedPrice=expected,actualPrice=actual,categoryManual=true)
 return previous.copy(name=clean,category=section,categoryManual=true,quantity=qty,expectedPrice=expected,actualPrice=actual,
   lastPrice=if(previous.selected&&previous.purchased&&actual!=null)actual else if(!previous.selected)expected else previous.lastPrice,
   lastQuantity=if(previous.selected&&previous.purchased&&actual!=null||!previous.selected)qty else previous.lastQuantity)
}

data class TripItem(val productId:String,val name:String,val category:String,val quantity:String,val purchased:Boolean,val expectedPrice:Long?,val actualPrice:Long?)
data class ShoppingTrip(val id:String,val timestamp:Long,val items:List<TripItem>,val receiptTotal:Long?=null){
 val paidKnown:Long get()=items.filter{it.purchased}.sumOf{it.actualPrice?:it.expectedPrice?:0}
 val confirmedActual:Long get()=items.filter{it.purchased}.sumOf{it.actualPrice?:0}
}
internal data class ReceiptCandidate(val name:String,val price:Long?,val raw:String,val confidence:Float,val total:Boolean=false,val uncertain:Boolean=true)
internal fun receiptCandidate(raw:String,confidence:Float):ReceiptCandidate?{
 val norm=raw.trim().map{c->when(c){in '٠'..'٩'->('0'.code+c.code-'٠'.code).toChar();in '۰'..'۹'->('0'.code+c.code-'۰'.code).toChar();'٫'->'.';else->c}}.joinToString("")
 if(norm.isBlank())return null
 val tokens=Regex("""(?<!\d)\d+[.,]\d{1,3}(?!\d)""").findAll(norm).toList()
 val key=itemKey(norm)
 val total=Regex("""(?:^|\s)(الاجمالي|المجموع|اجمالي|الصافي|المبلغ النهائي|grand total|total)(?:\s|$)""",RegexOption.IGNORE_CASE).containsMatchIn(key)&&!key.contains("subtotal")&&!key.contains("الفرعي")
 // A receipt line must have a decimal price; integers may instead be quantities or barcodes.
 // Multiple decimals are reviewed explicitly (unit price versus line total).
 val last=tokens.lastOrNull()
 val price=last?.let{parseFils(it.value)}
 val name=norm.replace(Regex("""(?<!\d)\d+[.,]\d{1,3}(?!\d)""")," ").replace(Regex("""\b\d{6,}\b""")," ").replace(Regex("""\s+""")," ").trim(' ','-','|',':')
 return ReceiptCandidate(name,price,raw,confidence.coerceIn(0f,1f),total,price==null||tokens.size!=1||confidence<.85f)
}
internal data class ApprovedReceiptLine(val productId:String?,val name:String,val category:String,val amount:Long,val quantity:String="")

/** Fast search is deliberately global within the current cart; clearing it restores the aisle selection. */
internal fun marketItems(cart:List<ShoppingItem>, aisles:Set<String>, query:String, hidePurchased:Boolean, missingActual:Boolean):List<ShoppingItem>{
 val terms=itemKey(query).split(" ").filter{it.isNotBlank()}.map{it.replace('ة','ه')}
 return cart.filter{p->
  val name=itemKey(p.name).replace('ة','ه')
  val category=itemKey(p.category).replace('ة','ه')
  val matches=terms.all{term->name.contains(term)||category.contains(term)}
  matches&&(terms.isNotEmpty()||aisles.isEmpty()||p.category in aisles)&&
    (terms.isNotEmpty()||!hidePurchased||!p.purchased)&&(!missingActual||p.actualPrice==null)
 }
}
internal fun toggleAisle(current:List<String>, category:String):ArrayList<String> =
 ArrayList(if(category in current)current.filterNot{it==category}else current+category)
internal fun ShoppingItem.withActualPurchase(amount:Long, qty:String=quantity, now:Long):ShoppingItem =
 copy(selected=true,purchased=true,quantity=qty,actualPrice=amount,lastPrice=amount,lastQuantity=qty,lastPurchasedAt=now)

internal fun receiptTotalStatus(printed:Long,lines:Long):Int=when(kotlin.math.abs(printed-lines)){0L->0;1L->1;else->2}
