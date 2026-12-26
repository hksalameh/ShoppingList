package com.hksalameh.shoppinglist

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.runtime.*
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.*
import java.io.File
import org.json.JSONObject

internal data class ReceiptReviewRow(val id:Int,val name:String,val raw:String,val confidence:Float?,val image:Bitmap?,val productId:String?,val price:String,val category:String,val approved:Boolean=false,val uncertain:Boolean=true,val quantity:String="")
internal class ReceiptReviewViewModel(app:Application):AndroidViewModel(app){
 val rows=mutableStateListOf<ReceiptReviewRow>()
 var busy by mutableStateOf(false);private set
 var message by mutableStateOf<String?>(null);private set
 var totalText by mutableStateOf("");private set
 private val ocr=PhotoOcr(app)
 private var nextId=0
 fun scan(uri:Uri,known:List<ShoppingItem>,temp:File?=null){
  if(busy){temp?.delete();return}
  busy=true;message=null
  viewModelScope.launch{
   try{
    val result=withContext(Dispatchers.IO){ocr.recognizeReceipt(uri)}
    if(result.isEmpty()){message="ما قدرنا نقرأ الفاتورة. صوّرها بشكل أوضح أو أدخل السطور يدويًا.";return@launch}
    for(line in result){
     val r=line.candidate
     if(r.total&&r.price!=null){if(totalText.isBlank())totalText=priceInput(r.price);else if(parseFils(totalText)!=r.price)message="أكثر من مجموع محتمل، راجع المجموع المطبوع.";line.image.recycle();continue}
     val matched=match(r.name,known)
     rows.add(ReceiptReviewRow(nextId++,matched?.name?:r.name,r.raw,r.confidence,line.image,matched?.id,priceInput(r.price),matched?.category?:ShoppingCategories.forName(r.name),false,r.uncertain||matched==null))
    }
    if(rows.isEmpty())message="لم تظهر سطور أصناف واضحة. أضفها يدويًا أو أعد التصوير."
   }catch(e:CancellationException){throw e}catch(e:Exception){message="تعذر قراءة الفاتورة. حاول صورة أوضح أو أدخلها يدويًا."}catch(e:LinkageError){message="قارئ الصور غير متاح على هذا الجهاز."}
   finally{temp?.delete();busy=false}
  }
 }
 fun loadVerifiedFile(raw:String,known:List<ShoppingItem>):Boolean {
  if(busy||rows.isNotEmpty())return false
  return runCatching{
   require(raw.length<=500_000)
   val doc=JSONObject(raw);require(doc.optString("format")=="shopping-receipt-v1")
   val list=doc.getJSONArray("items");require(list.length() in 1..1000)
   val staged=(0 until list.length()).map{index->
    val line=list.getJSONObject(index)
    val name=line.getString("name").trim();val qty=line.optString("quantity").trim()
    val amount=line.getLong("amountFils");require(name.isNotBlank()&&name.length<=200&&qty.length<=100&&amount in 0..1_000_000_000L)
    val key=line.optString("matchName",name)
    val proposed=match(key,known)
    val exact=proposed!=null&&itemKey(proposed.name)==itemKey(key)
    ReceiptReviewRow(nextId+index,proposed?.name?:name,name,null,null,proposed?.id,priceInput(amount),proposed?.category?:ShoppingCategories.forName(name),false,!exact,qty)
   }
   val total=if(doc.isNull("totalFils"))null else doc.getLong("totalFils").also{require(it in 0..1_000_000_000L)}
   val counts=staged.mapNotNull{it.productId}.groupingBy{it}.eachCount()
   rows.addAll(staged.map{r->if(!r.uncertain&&r.productId!=null&&counts[r.productId]==1)r.copy(approved=true)else r.copy(uncertain=true)})
   nextId+=staged.size;totalText=priceInput(total)
   message="تم تحميل النتائج. طابق الأصناف غير الواضحة قبل الاعتماد."
   true
  }.getOrDefault(false)
 }
 fun approveClearMatches(){
  val used=rows.filter{it.productId!=null}.groupingBy{it.productId}.eachCount()
  for(i in rows.indices){val r=rows[i];if(!r.uncertain&&r.productId!=null&&used[r.productId]==1&&parseFils(r.price)!=null)rows[i]=r.copy(approved=true)}
 }
 private fun match(name:String,known:List<ShoppingItem>):ShoppingItem?{
  val k=itemKey(name)
  if(k.length<3)return null
  val candidates=known.filter{it.selected}
  val exact=candidates.filter{itemKey(it.name)==k};if(exact.size==1)return exact[0]
  val contained=candidates.filter{itemKey(it.name).length>=3&&k.contains(itemKey(it.name))};return contained.singleOrNull()
 }
 fun edit(id:Int,transform:(ReceiptReviewRow)->ReceiptReviewRow){val i=rows.indexOfFirst{it.id==id};if(i>=0)rows[i]=transform(rows[i]).copy(approved=false)}
 fun approve(id:Int,value:Boolean){val i=rows.indexOfFirst{it.id==id};if(i>=0&&rows[i].name.isNotBlank()&&parseFils(rows[i].price)!=null)rows[i]=rows[i].copy(approved=value)}
 fun setTotal(value:String){totalText=value}
 fun add(){rows.add(ReceiptReviewRow(nextId++,"","",null,null,null,"",ShoppingCategories.OTHER))}
 fun discard(id:Int){rows.removeAll{it.id==id}}
 fun clear(){rows.clear();message=null;totalText=""}
 fun showMessage(s:String){message=s}
}
