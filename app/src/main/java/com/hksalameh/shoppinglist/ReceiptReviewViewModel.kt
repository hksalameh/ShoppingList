package com.hksalameh.shoppinglist

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.runtime.*
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.*
import java.io.File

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
