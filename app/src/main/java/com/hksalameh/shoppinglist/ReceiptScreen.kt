package com.hksalameh.shoppinglist

import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import java.io.File

@Composable internal fun ReceiptScreen(vm:ShoppingViewModel,review:ReceiptReviewViewModel,onDone:()->Unit){
 val ctx=LocalContext.current;val folder=File(ctx.cacheDir,"shopping_photos")
 var cameraName by rememberSaveable{mutableStateOf<String?>(null)}
 val gallery=rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()){uri->if(uri!=null)review.scan(uri,vm.items.toList())}
 val fileImport=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->
  if(uri!=null){val ok=runCatching{ctx.contentResolver.openInputStream(uri)!!.bufferedReader().use{reader->
   val chars=CharArray(500_001);var n=0;while(n<chars.size){val k=reader.read(chars,n,chars.size-n);if(k<0)break;n+=k};require(n<=500_000);review.loadVerifiedFile(String(chars,0,n),vm.items.toList())
  }}.getOrDefault(false);if(!ok)review.showMessage("الملف غير صالح، أو توجد مراجعة حالية. لم تتغير مشترياتك.")}
 }
 val camera=rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()){saved->val f=cameraName?.let{File(folder,it)};cameraName=null;if(f!=null){if(saved)review.scan(FileProvider.getUriForFile(ctx,"${ctx.packageName}.photos",f),vm.items.toList(),f)else f.delete()}}
 val approved=review.rows.filter{it.approved}
 val approvedTotal=approved.sumOf{parseFils(it.price)?:0}
 val printed=parseFils(review.totalText)
 val missing=vm.items.filter{it.selected&&approved.none{r->r.productId==it.id||itemKey(r.name)==itemKey(it.name)}}
 var confirm by remember{mutableStateOf(false)}
 LazyColumn(Modifier.fillMaxSize().padding(horizontal=16.dp),contentPadding=PaddingValues(vertical=12.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
 item{Surface(color=MaterialTheme.colorScheme.primaryContainer,shape=RoundedCornerShape(24.dp)){Column(Modifier.fillMaxWidth().padding(20.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){Text("تدقيق الفاتورة",style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold,color=MaterialTheme.colorScheme.onPrimaryContainer);Text("صوّر الفاتورة، وقارن الأسعار والأصناف بالسلة قبل اعتمادها.",color=MaterialTheme.colorScheme.onPrimaryContainer);Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){Button(onClick={try{folder.mkdirs();val f=File.createTempFile("receipt-",".jpg",folder);cameraName=f.name;camera.launch(FileProvider.getUriForFile(ctx,"${ctx.packageName}.photos",f))}catch(e:Exception){review.showMessage("الكاميرا غير متاحة، استخدم المعرض.")}},enabled=!review.busy,modifier=Modifier.weight(1f)){Icon(Icons.Default.CameraAlt,null);Spacer(Modifier.width(6.dp));Text("تصوير")};OutlinedButton(onClick={gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))},enabled=!review.busy,modifier=Modifier.weight(1f)){Icon(Icons.Default.PhotoLibrary,null);Spacer(Modifier.width(6.dp));Text("المعرض")}};OutlinedButton(onClick={fileImport.launch(arrayOf("application/json","application/octet-stream","text/*"))},enabled=!review.busy&&review.rows.isEmpty(),modifier=Modifier.fillMaxWidth()){Text("استيراد ملف فاتورة مدققة")};if(review.busy)LinearProgressIndicator(Modifier.fillMaxWidth());review.message?.let{Text(it,color=MaterialTheme.colorScheme.onPrimaryContainer)}}}}
 item{ShoppingPanel{Text("مقارنة المجاميع",fontWeight=FontWeight.SemiBold);Row(horizontalArrangement=Arrangement.spacedBy(12.dp)){Column(Modifier.weight(1f)){Text("السلة المتوقعة",style=MaterialTheme.typography.labelMedium);Text(money(vm.expectedTotal),style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)};Column(Modifier.weight(1f)){Text("المعتمد من الفاتورة",style=MaterialTheme.typography.labelMedium);Text(money(approvedTotal),style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)}};OutlinedTextField(review.totalText,review::setTotal,label={Text("الإجمالي المطبوع (د.أ)")},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal),singleLine=true,modifier=Modifier.fillMaxWidth());if(printed!=null)Text(when(receiptTotalStatus(printed,approvedTotal)){0->"المجاميع متطابقة";1->"فرق فلس واحد قد يكون من تقريب الأسعار";else->"الفرق عن الفاتورة: "+money(kotlin.math.abs(printed-approvedTotal))},color=if(receiptTotalStatus(printed,approvedTotal)<2)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,fontWeight=FontWeight.SemiBold)}}
 if(missing.isNotEmpty())item{ShoppingPanel{Text("أصناف بالسلة لم تُطابق بعد: "+missing.size,fontWeight=FontWeight.SemiBold,color=MaterialTheme.colorScheme.error);Text(missing.joinToString("، "){it.name},style=MaterialTheme.typography.bodySmall)}}
 item{Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){Text("سطور الفاتورة",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold);TextButton(onClick=review::add){Text("إضافة سطر")}};if(review.rows.isNotEmpty())OutlinedButton(review::approveClearMatches,modifier=Modifier.fillMaxWidth()){Text("اعتماد المطابقات الواضحة دفعة واحدة")}}
 items(review.rows,key={it.id}){row->
  val product=vm.items.firstOrNull{it.id==row.productId}
  val actual=parseFils(row.price)
  val label=if(row.approved)"معتمد" else if(product==null)"إضافي أو غير واضح" else if(product.expectedPrice!=null&&actual!=null&&product.expectedPrice!=actual)"فرق سعر" else if(row.uncertain)"راجع القراءة" else "مطابقة مقترحة"
  var dropdown by remember(row.id){mutableStateOf(false)}
  ShoppingPanel{
   Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){StatusBadge(label,row.approved||(!row.uncertain&&product!=null));if(row.confidence!=null)Text("ثقة "+(row.confidence*100).toInt()+"٪",style=MaterialTheme.typography.labelSmall)}
   row.image?.let{Surface(color=Color.White,shape=RoundedCornerShape(8.dp)){Image(it.asImageBitmap(),"سطر الفاتورة",Modifier.fillMaxWidth().height(48.dp).padding(4.dp))}}
   OutlinedTextField(row.name,{v->review.edit(row.id){it.copy(name=v,productId=null,category=ShoppingCategories.forName(v))}},label={Text("اسم الصنف")},singleLine=true,modifier=Modifier.fillMaxWidth())
   Box{OutlinedButton(onClick={dropdown=true},modifier=Modifier.fillMaxWidth()){Text(product?.let{"مرتبط بـ "+it.name}?:"ربط بصنف من السلة أو إضافي")};DropdownMenu(expanded=dropdown,onDismissRequest={dropdown=false}){DropdownMenuItem(text={Text("صنف إضافي")},onClick={review.edit(row.id){it.copy(productId=null)};dropdown=false});vm.items.filter{it.selected}.forEach{i->DropdownMenuItem(text={Text(i.name)},onClick={review.edit(row.id){it.copy(name=i.name,productId=i.id,category=i.category)};dropdown=false})}}}
   Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){Column(Modifier.weight(1f)){Text("متوقع",style=MaterialTheme.typography.labelMedium);Text(money(product?.expectedPrice),fontWeight=FontWeight.SemiBold)};OutlinedTextField(row.price,{v->review.edit(row.id){it.copy(price=v)}},label={Text("فعلي للسطر")},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal),singleLine=true,modifier=Modifier.weight(1.2f))}
   OutlinedTextField(row.quantity,{v->review.edit(row.id){it.copy(quantity=v)}},label={Text("الكمية الفعلية (اختياري)")},placeholder={Text(product?.quantity.orEmpty())},singleLine=true,modifier=Modifier.fillMaxWidth())
   if(product==null)CategoryChooser(row.category){v->review.edit(row.id){it.copy(category=v)}}
   Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Checkbox(row.approved,{review.approve(row.id,it)},enabled=row.name.isNotBlank()&&actual!=null);Text("اعتماد السطر",Modifier.weight(1f));TextButton(onClick={review.discard(row.id)}){Text("تجاهل")}}
  }
 }
 item{Button(onClick={confirm=true},enabled=approved.isNotEmpty()&&!review.busy,modifier=Modifier.fillMaxWidth().height(52.dp)){Text("اعتماد "+approved.size+" أسطر وتحديث الأسعار")};TextButton(onClick={review.clear()},modifier=Modifier.fillMaxWidth()){Text("إلغاء المراجعة")}}
 }
 if(confirm)AlertDialog(onDismissRequest={confirm=false},title={Text("اعتماد الفاتورة")},text={Text("سيتم تسجيل الأسعار الفعلية للأسطر المؤكدة فقط. "+if(printed!=null&&receiptTotalStatus(printed,approvedTotal)==2)"المجموع لا يتطابق؛ راجع الفاتورة قبل المتابعة."else "تأكد من الأصناف والمبالغ.")},confirmButton={Button(onClick={val lines=approved.map{ApprovedReceiptLine(it.productId,it.name,it.category,parseFils(it.price)!!,it.quantity)};if(vm.applyReceipt(lines,printed)){confirm=false;review.clear();onDone()}else{confirm=false;review.showMessage("يوجد صنف مكرر أو غير صالح؛ اجمع قيمه أو صحح الربط قبل الاعتماد.")}}){Text("تأكيد")}},dismissButton={TextButton(onClick={confirm=false}){Text("مراجعة")}})
}
