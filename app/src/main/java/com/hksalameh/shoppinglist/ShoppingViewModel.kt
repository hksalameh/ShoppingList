package com.hksalameh.shoppinglist

import android.app.Application
import android.content.Context
import androidx.compose.runtime.*
import androidx.lifecycle.AndroidViewModel
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

class ShoppingViewModel(application: Application) : AndroidViewModel(application) {
 private val prefs=application.getSharedPreferences("shopping_list",Context.MODE_PRIVATE)
 val items=mutableStateListOf<ShoppingItem>()
 val history=mutableStateListOf<ShoppingTrip>()
 var receiptTotal by mutableStateOf<Long?>(null);private set
 var loadError by mutableStateOf<String?>(null);private set
 init{
  runCatching{
   val raw=prefs.getString("items",null)
   if(raw!=null){val rows=JSONArray(raw);for(i in 0 until rows.length())items.add(decodeItem(rows.getJSONObject(i)))}
   else items.addAll(defaultItems())
   val saved=prefs.getString("trip_history",null)
   if(saved!=null){val arr=JSONArray(saved);for(i in 0 until arr.length())history.add(decodeTrip(arr.getJSONObject(i)))}
   receiptTotal=if(prefs.contains("receipt_total"))prefs.getLong("receipt_total",0L)else null
  }.onFailure{loadError="تعذر قراءة البيانات الحالية؛ لن تُستبدل. استعد نسخة سليمة."}
 }
 val selectedCount get()=items.count{it.selected}
 val remainingCount get()=items.count{it.selected&&!it.purchased}
 val purchasedCount get()=items.count{it.selected&&it.purchased}
 val expectedTotal get()=items.filter{it.selected}.sumOf{it.expectedPrice?:0L}
 val purchasedTotal get()=items.filter{it.selected&&it.purchased}.sumOf{it.actualPrice?:it.expectedPrice?:0L}
 val actualTotal get()=items.filter{it.selected&&it.purchased}.sumOf{it.actualPrice?:0L}
 val missingPrices get()=items.count{it.selected&&it.expectedPrice==null}
 val missingPurchasedPrices get()=items.count{it.selected&&it.purchased&&it.actualPrice==null&&it.expectedPrice==null}
 fun toggleSelected(id:String)=update(id){item->if(item.selected)item.copy(selected=false,purchased=false,quantity="",expectedPrice=null,actualPrice=null)else item.copy(selected=true,purchased=false,quantity=item.lastQuantity,expectedPrice=item.lastPrice,actualPrice=null)}
 fun togglePurchased(id:String)=update(id){if(!it.selected)it else it.copy(purchased=!it.purchased)}
 fun saveMarketPrice(id:String, amount:Long, actual:Boolean) {
  if(amount !in 0L..1_000_000_000L)return
  update(id){i->if(!i.selected)i else if(actual)i.withActualPurchase(amount,now=System.currentTimeMillis()) else i.copy(expectedPrice=amount)}
 }
 fun addItem(name:String,category:String){if(loadError!=null||name.isBlank())return;val clean=name.trim();if(items.any{itemKey(it.name)==itemKey(clean)})return;items.add(ShoppingItem(UUID.randomUUID().toString(),clean,category.ifBlank{ShoppingCategories.forName(clean)},categoryManual=true));persist()}
 fun editItem(id:String,name:String,category:String){if(name.isBlank())return;update(id){it.copy(name=name.trim(),category=category.ifBlank{ShoppingCategories.OTHER},categoryManual=true)}}
 fun editCart(id:String,name:String,category:String,quantity:String,expected:Long?,actual:Long?){
  if(name.isBlank())return;update(id){i->i.copy(name=name.trim(),category=category.ifBlank{ShoppingCategories.OTHER},categoryManual=true,quantity=quantity.trim(),expectedPrice=expected,actualPrice=actual,lastPrice=if(i.selected&&i.purchased&&actual!=null)actual else if(!i.selected)expected else i.lastPrice,lastQuantity=if(i.selected&&i.purchased&&actual!=null||!i.selected)quantity.trim() else i.lastQuantity)}
 }
 fun selectItem(id:String){if(items.firstOrNull{it.id==id}?.selected==false)toggleSelected(id)}
 fun deleteItem(id:String){if(loadError!=null)return;items.removeAll{it.id==id};persist()}
 fun clearAllItems(){if(loadError!=null)return;items.clear();persist()}
 fun clearPurchasedFromCart(){finishShopping(keepRemaining=true)}
 fun finishShopping(keepRemaining:Boolean=false):Boolean{
  if(loadError!=null||items.none{it.selected&&it.purchased})return false
  val purchase=items.filter{it.selected&&it.purchased};val now=System.currentTimeMillis()
  history.add(0,ShoppingTrip(UUID.randomUUID().toString(),now,items.filter{it.selected}.map{TripItem(it.id,it.name,it.category,it.quantity,it.purchased,it.expectedPrice,it.actualPrice)},receiptTotal))
  for(index in items.indices){
   val i=items[index]
   if(i.selected&&i.purchased){
    items[index]=i.copy(selected=false,purchased=false,lastPrice=i.actualPrice?:i.expectedPrice?:i.lastPrice,lastQuantity=if(i.actualPrice!=null||i.expectedPrice!=null)i.quantity else i.lastQuantity,lastPurchasedAt=now,quantity="",expectedPrice=null,actualPrice=null)
   }else if(i.selected&&!keepRemaining){items[index]=i.copy(selected=false,purchased=false,quantity="",expectedPrice=null,actualPrice=null)}
  }
  receiptTotal=null;persist();return true
 }
 fun replay(trip:ShoppingTrip,selectedKeys:Set<String>){
  if(loadError!=null)return
  for(e in trip.items.filter{it.purchased&&it.productId in selectedKeys}){
   val ix=items.indexOfFirst{it.id==e.productId||itemKey(it.name)==itemKey(e.name)}
   if(ix>=0){val i=items[ix];if(!i.selected)items[ix]=i.copy(selected=true,purchased=false,quantity=e.quantity,expectedPrice=(i.lastPrice?.takeIf{sameQuantity(i.lastQuantity,e.quantity)}?:e.actualPrice?:e.expectedPrice),actualPrice=null)}
   else items.add(ShoppingItem(UUID.randomUUID().toString(),e.name,e.category,true,false,e.quantity,e.actualPrice?:e.expectedPrice,null,e.actualPrice?:e.expectedPrice,e.quantity,trip.timestamp,true))
  };persist()
 }
 internal fun selectImported(rows:List<ImportItem>):Int{
  if(loadError!=null)return 0
  var pending=0
  for(row in uniqueImportItems(rows)){
   val key=itemKey(row.name);val idx=items.indexOfFirst{itemKey(it.name)==key}
   if(idx>=0){val old=items[idx];if(old.selected&&old.purchased)continue;val quantity=row.quantity.ifBlank{if(old.selected)old.quantity else old.lastQuantity}
    val expected=if(old.selected&&sameQuantity(old.quantity,quantity))old.expectedPrice else old.lastPrice?.takeIf{sameQuantity(old.lastQuantity,quantity)}
    items[idx]=old.copy(selected=true,purchased=false,quantity=quantity,expectedPrice=expected,actualPrice=null,category=row.category?:old.category,categoryManual=old.categoryManual||row.category!=null)
   }else items.add(ShoppingItem(UUID.randomUUID().toString(),row.name,row.effectiveCategory,true,false,row.quantity,categoryManual=row.category!=null))
   pending++
  }
  if(pending>0)persist();return pending
 }
 internal fun applyReceipt(lines:List<ApprovedReceiptLine>,printedTotal:Long?):Boolean{
  if(loadError!=null||lines.isEmpty()||lines.any{it.amount<0||it.name.isBlank()})return false
  val used=lines.map{line->line.productId?:items.firstOrNull{itemKey(it.name)==itemKey(line.name)}?.id?:itemKey(line.name)};if(used.size!=used.toSet().size)return false
  // Validate all rows before the first change.
  if(lines.any{it.productId!=null&&items.none{i->i.id==it.productId&&i.selected}})return false
  for(line in lines){
   val index=if(line.productId!=null)items.indexOfFirst{it.id==line.productId}else items.indexOfFirst{itemKey(it.name)==itemKey(line.name)}
   if(index>=0){val i=items[index];items[index]=i.withActualPurchase(line.amount,line.quantity.ifBlank{i.quantity},System.currentTimeMillis())}
   else items.add(ShoppingItem(UUID.randomUUID().toString(),line.name,line.category,categoryManual=true).withActualPurchase(line.amount,line.quantity,System.currentTimeMillis()))
  }
  receiptTotal=printedTotal;persist();return true
 }
 private fun update(id:String,transform:(ShoppingItem)->ShoppingItem){if(loadError!=null)return;val index=items.indexOfFirst{it.id==id};if(index<0)return;items[index]=transform(items[index]);persist()}
 private fun putPrice(o:JSONObject,key:String,n:Long?):JSONObject=o.put(key,n?:JSONObject.NULL)
 private fun num(o:JSONObject,key:String)=if(o.isNull(key))null else o.optLong(key).takeIf{it>=0}
 private fun encodeItem(i:ShoppingItem)=JSONObject().put("id",i.id).put("name",i.name).put("category",i.category).put("selected",i.selected).put("purchased",i.purchased).put("quantity",i.quantity).put("expectedPrice",i.expectedPrice?:JSONObject.NULL).put("actualPrice",i.actualPrice?:JSONObject.NULL).put("lastPrice",i.lastPrice?:JSONObject.NULL).put("lastQuantity",i.lastQuantity).put("lastPurchasedAt",i.lastPurchasedAt).put("categoryManual",i.categoryManual)
 private fun decodeItem(o:JSONObject):ShoppingItem{
  val id=o.getString("id");val name=o.getString("name");val original=o.optString("category",ShoppingCategories.OTHER);val manual=o.optBoolean("categoryManual",false)
  val category=if(manual)original else ShoppingCategories.migrate(name,original,id.startsWith("seed-"))
  return ShoppingItem(id,name,category,o.optBoolean("selected"),o.optBoolean("purchased"),o.optString("quantity",""),num(o,"expectedPrice"),num(o,"actualPrice"),num(o,"lastPrice"),o.optString("lastQuantity"),o.optLong("lastPurchasedAt"),manual)
 }
 private fun encodeTrip(t:ShoppingTrip)=JSONObject().put("id",t.id).put("timestamp",t.timestamp).put("receiptTotal",t.receiptTotal?:JSONObject.NULL).put("items",JSONArray().apply{for(i in t.items)put(JSONObject().put("productId",i.productId).put("name",i.name).put("category",i.category).put("quantity",i.quantity).put("purchased",i.purchased).put("expectedPrice",i.expectedPrice?:JSONObject.NULL).put("actualPrice",i.actualPrice?:JSONObject.NULL))})
 private fun decodeTrip(o:JSONObject):ShoppingTrip{val arr=o.getJSONArray("items");val rows=(0 until arr.length()).map{val i=arr.getJSONObject(it);TripItem(i.getString("productId"),i.getString("name"),i.getString("category"),i.optString("quantity"),i.optBoolean("purchased"),num(i,"expectedPrice"),num(i,"actualPrice"))};return ShoppingTrip(o.getString("id"),o.getLong("timestamp"),rows,num(o,"receiptTotal"))}
 private fun persist(){if(loadError!=null)return;val json=JSONArray().apply{items.forEach{put(encodeItem(it))}};val trips=JSONArray().apply{history.forEach{put(encodeTrip(it))}};val edit=prefs.edit().putString("items",json.toString()).putString("trip_history",trips.toString());if(receiptTotal==null)edit.remove("receipt_total")else edit.putLong("receipt_total",receiptTotal!!);edit.apply()}
 fun exportData():String=JSONObject().put("format","shopping-list-v1").put("items",JSONArray().apply{items.forEach{put(encodeItem(it))}}).put("trips",JSONArray().apply{history.forEach{put(encodeTrip(it))}}).put("receiptTotal",receiptTotal?:JSONObject.NULL).toString()
 fun importData(raw:String):Boolean{
  return runCatching{
   val o=JSONObject(raw);require(o.optString("format")=="shopping-list-v1")
   val a=o.getJSONArray("items");val b=o.optJSONArray("trips")?:JSONArray();require(a.length()<=10000&&b.length()<=10000)
   val restored=(0 until a.length()).map{decodeItem(a.getJSONObject(it))};val trips=(0 until b.length()).map{decodeTrip(b.getJSONObject(it))}
   require(restored.all{it.name.isNotBlank()}&&restored.map{it.id}.toSet().size==restored.size)
   items.clear();items.addAll(restored);history.clear();history.addAll(trips);receiptTotal=num(o,"receiptTotal");loadError=null;persist();true
  }.getOrDefault(false)
 }
 private fun defaultItems():List<ShoppingItem>{
  val names=listOf("دجاج","لحمة","زنجر","سمك","لبنة تركية","بيض","جبنة موزاريلا","بازيلا معلبة","زبدة","زيتون","رز عادي","رز بسمتي","حليب","قهوة","عسل","مكرونة أشكال","جميد","فستق","زبيب","فطر","قشطة","تونة","ساردين","مية بندورة","فول أبيض","هيل","كمون","فلفل أسود","ملح","البهارات السبعة","سائل غسيل الملابس","سائل جلي","شامبو للشعر والجسم","محارم عادية","محارم مطبخ","محارم حمام","مشمعات سفرة","قصدير","ورق تغليف الطعام","كلور","معطر","فوط نسائية","مزيل عرق")
  return names.mapIndexed{i,n->ShoppingItem("seed-new-"+i,n,ShoppingCategories.forName(n))}
 }
}
