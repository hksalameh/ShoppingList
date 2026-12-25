package com.hksalameh.shoppinglist

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable internal fun ShoppingPanel(content:@Composable ColumnScope.()->Unit){
 Surface(shape=RoundedCornerShape(20.dp),color=MaterialTheme.colorScheme.surface, border=BorderStroke(1.dp,MaterialTheme.colorScheme.outlineVariant),modifier=Modifier.fillMaxWidth()){
  Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp),content=content)
 }
}
@Composable internal fun StatusBadge(label:String,good:Boolean){
 Surface(color=if(good)MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.secondaryContainer,shape=RoundedCornerShape(30.dp)){
 Text(label,Modifier.padding(horizontal=10.dp,vertical=4.dp),style=MaterialTheme.typography.labelMedium,color=if(good)MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSecondaryContainer)
 }
}
@Composable internal fun CategoryChooser(category:String,onChange:(String)->Unit){
 var show by remember{mutableStateOf(false)}
 Box{OutlinedButton(onClick={show=true},modifier=Modifier.fillMaxWidth()){Text(category.ifBlank{"اختر القسم"},Modifier.weight(1f));Icon(Icons.Default.ExpandMore,null)}
 DropdownMenu(show,{show=false}){(ShoppingCategories.options+category).filter{it.isNotBlank()}.distinct().forEach{c->DropdownMenuItem(text={Text(c)},onClick={onChange(c);show=false})}}}
}
private fun aisleIcon(c:String):ImageVector=when(c){
 ShoppingCategories.FRESH->Icons.Default.LocalFlorist
 ShoppingCategories.DAIRY->Icons.Default.Kitchen
 ShoppingCategories.MEAT->Icons.Default.AcUnit
 ShoppingCategories.CANNED->Icons.Default.Inventory2
 ShoppingCategories.SPICES->Icons.Default.Restaurant
 ShoppingCategories.CLEANING->Icons.Default.CleaningServices
 else->Icons.Default.LocalGroceryStore
}
private fun dateLabel(t:Long)=SimpleDateFormat("dd MMM yyyy • HH:mm",Locale.forLanguageTag("ar-JO")).format(Date(t))
@OptIn(ExperimentalMaterial3Api::class)
@Composable internal fun ShoppingApp(vm:ShoppingViewModel,photo:PhotoImportViewModel,receipt:ReceiptReviewViewModel,themeMode:String,dark:Boolean,onTheme:(String)->Unit){
 var screen by rememberSaveable{mutableStateOf("home")}
 var aisle by rememberSaveable{mutableStateOf("")}
 var editId by rememberSaveable{mutableStateOf<String?>(null)}
 var add by rememberSaveable{mutableStateOf(false)}
 var activeTrip by rememberSaveable{mutableStateOf<String?>(null)}
 var finish by remember{mutableStateOf(false)}
 var themeMenu by remember{mutableStateOf(false)}
 val ctx=LocalContext.current
 var message by remember{mutableStateOf("")}
 var restore by remember{mutableStateOf<String?>(null)}
 val save=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")){u->if(u!=null)message=runCatching{ctx.contentResolver.openOutputStream(u)!!.use{it.write(vm.exportData().toByteArray())};"تم حفظ النسخة"}.getOrDefault("تعذر حفظ النسخة")}
 val open=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){u->if(u!=null)runCatching{ctx.contentResolver.openInputStream(u)!!.bufferedReader().use{it.readText()}}.onSuccess{restore=it}.onFailure{message="تعذر قراءة الملف"}}
 val tabs=listOf(Triple("home","اليوم",Icons.Default.Home),Triple("market","تسوّق",Icons.Default.ShoppingCart),Triple("catalog","الأصناف",Icons.Default.Inventory2),Triple("history","السجل",Icons.Default.History))
 val main=screen in tabs.map{it.first}
 val goBack={screen=if(screen in listOf("photo","receipt"))"market" else if(screen=="trip")"history" else "home"}
 BackHandler(!main||screen!="home",onBack=goBack)
 LaunchedEffect(photo.shareRequest){if(photo.shareRequest>0)screen="photo"}
 Scaffold(topBar={TopAppBar(title={Column{Text(when(screen){"home"->"مشترياتي";"market"->"تسوّق حسب القسم";"catalog"->"دليل المنتجات";"history"->"الرحلات السابقة";"photo"->"القائمة الورقية";"receipt"->"مراجعة الفاتورة";"trip"->"تفاصيل الجولة";else->"النسخ الاحتياطي"},fontWeight=FontWeight.Bold);if(screen=="home")Text("تسوّق بترتيب وراحة",style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)}},navigationIcon={if(!main)IconButton(onClick=goBack){Icon(Icons.Default.ArrowBack,"رجوع")}},actions={
  Box{
   IconButton(onClick={themeMenu=true}){Icon(if(dark)Icons.Default.LightMode else Icons.Default.DarkMode,"تغيير المظهر")}
   DropdownMenu(expanded=themeMenu,onDismissRequest={themeMenu=false}){
    listOf("light" to "نهاري","dark" to "ليلي","system" to "حسب الجهاز").forEach{(m,label)->
     DropdownMenuItem(text={Text(label)},onClick={onTheme(m);themeMenu=false},leadingIcon={if(themeMode==m)Icon(Icons.Default.Check,null) else Spacer(Modifier.size(24.dp))})
    }
   }
  }
  if(main)IconButton(onClick={screen="backup"}){Icon(Icons.Default.Settings,"النسخ الاحتياطي")}
 },colors=TopAppBarDefaults.topAppBarColors(containerColor=MaterialTheme.colorScheme.background))},
 bottomBar={if(main)NavigationBar(containerColor=MaterialTheme.colorScheme.surface){tabs.forEach{(id,label,icon)->NavigationBarItem(screen==id,{screen=id},icon={Icon(icon,null)},label={Text(label)})}}}){
  padding->Box(Modifier.fillMaxSize().padding(padding)){
   when(screen){
    "home"->HomeScreen(vm,{screen="market"},{screen="photo"},{screen="receipt"},{screen="catalog"},{activeTrip=it.id;screen="trip"})
    "market"->MarketScreen(vm,aisle,{aisle=it},{editId=it.id},{screen="catalog"},{screen="receipt"},{finish=true})
    "catalog"->CatalogScreen(vm,{add=true},{editId=it.id})
    "history"->HistoryScreen(vm){activeTrip=it.id;screen="trip"}
    "trip"->vm.history.firstOrNull{it.id==activeTrip}?.let{trip->TripDetail(trip){ids->vm.replay(trip,ids);aisle="";screen="market"}}
    "photo"->PhotoScreen(vm,photo,onOpenCart={aisle="";screen="market"})
    "receipt"->ReceiptScreen(vm,receipt,onDone={screen="market"})
    "backup"->Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){ShoppingPanel{Text("المظهر",style=MaterialTheme.typography.titleLarge);Row(horizontalArrangement=Arrangement.spacedBy(5.dp)){listOf("light" to "نهاري","dark" to "ليلي","system" to "تلقائي").forEach{(m,l)->FilterChip(themeMode==m,{onTheme(m)},{Text(l)})}}};ShoppingPanel{Text("بياناتك محفوظة على جهازك",style=MaterialTheme.typography.titleLarge);Text("احفظ نسخة في ملفات الهاتف أو Google Drive بالنقر على حفظ، واسترجعها عند الحاجة.");Button(onClick={save.launch("mushtariyati-backup.json")},modifier=Modifier.fillMaxWidth()){Text("حفظ نسخة")};OutlinedButton(onClick={open.launch(arrayOf("application/json","application/octet-stream","text/*"))},modifier=Modifier.fillMaxWidth()){Text("استرجاع نسخة")}};if(message.isNotBlank())Text(message)}
   }
   vm.loadError?.let{Surface(color=MaterialTheme.colorScheme.errorContainer,modifier=Modifier.align(Alignment.TopCenter)){Text(it,Modifier.padding(12.dp),color=MaterialTheme.colorScheme.onErrorContainer)}}
  }
 }
 val product=vm.items.firstOrNull{it.id==editId}
 if(add||product!=null)ProductEditor(product,{add=false;editId=null},{name,category,quantity,expected,actual->
  if(product==null){vm.addItem(name,category);vm.items.firstOrNull{itemKey(it.name)==itemKey(name)}?.let{vm.selectItem(it.id);vm.editCart(it.id,name,category,quantity,expected,actual)}}
  else vm.editCart(product.id,name,category,quantity,expected,actual)
  add=false;editId=null
 },if(product!=null){{vm.deleteItem(product.id);editId=null}}else null)
 if(finish)AlertDialog(onDismissRequest={finish=false},title={Text("إنهاء الجولة")},text={Text("تُحفظ المشتريات والأسعار في السجل. الأصناف التي لم تشترها تبقى للجولة القادمة.")},confirmButton={Button(onClick={if(vm.finishShopping(true))screen="history";finish=false}){Text("حفظ الجولة")}},dismissButton={TextButton(onClick={finish=false}){Text("إلغاء")}})
 restore?.let{raw->AlertDialog(onDismissRequest={restore=null},title={Text("استرجاع النسخة")},text={Text("سيتم استبدال القائمة والسجل الحاليين بالنسخة المختارة.")},confirmButton={Button(onClick={message=if(vm.importData(raw))"تم الاسترجاع" else "النسخة غير صالحة، لم تتغير البيانات";restore=null}){Text("استرجاع")}},dismissButton={TextButton(onClick={restore=null}){Text("إلغاء")}})}
}
@Composable private fun HomeScreen(vm:ShoppingViewModel,market:()->Unit,photo:()->Unit,receipt:()->Unit,catalog:()->Unit,trip:(ShoppingTrip)->Unit){
 LazyColumn(Modifier.fillMaxSize().padding(horizontal=16.dp),contentPadding=PaddingValues(vertical=12.dp),verticalArrangement=Arrangement.spacedBy(14.dp)){
 item{Surface(color=Color(0xFF115E59),shape=RoundedCornerShape(28.dp)){Column(Modifier.fillMaxWidth().padding(20.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
  Row(verticalAlignment=Alignment.CenterVertically){Text("جولة التسوّق اليوم",Modifier.weight(1f),style=MaterialTheme.typography.titleLarge,color=Color.White,fontWeight=FontWeight.Bold);Surface(color=Color(0xFF327872),shape=RoundedCornerShape(12.dp)){Text("${vm.purchasedCount}/${vm.selectedCount}",Modifier.padding(8.dp),color=Color.White)}}
  Text("باقي ${vm.remainingCount} أصناف",color=Color(0xFFD2ECE7));LinearProgressIndicator(progress={if(vm.selectedCount==0)0f else vm.purchasedCount.toFloat()/vm.selectedCount},modifier=Modifier.fillMaxWidth().height(6.dp),color=Color(0xFFFE932C),trackColor=Color(0xFF327872))
  Row{Column(Modifier.weight(1f)){Text("تكلفة القائمة",color=Color(0xFFD2ECE7));Text(money(vm.expectedTotal),color=Color.White,style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold)};Column(Modifier.weight(1f)){Text("المشتريات حتى الآن",color=Color(0xFFD2ECE7));Text(money(vm.purchasedTotal),color=Color.White,style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)}}
  if(vm.missingPrices>0)Text("${vm.missingPrices} أصناف بلا سعر • الإجمالي تقديري",color=Color(0xFFFFCB98),style=MaterialTheme.typography.labelMedium)
  Button(onClick=market,colors=ButtonDefaults.buttonColors(containerColor=Color.White,contentColor=Color(0xFF004541)),modifier=Modifier.fillMaxWidth().height(48.dp)){Icon(Icons.Default.ShoppingCart,null);Spacer(Modifier.width(8.dp));Text("ابدأ التسوّق")}
 }}}
 item{Text("ابدأ القائمة",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)}
 item{Row(horizontalArrangement=Arrangement.spacedBy(10.dp)){QuickAction("صوّر قائمة ورقية","قراءة ومراجعة",Icons.Default.CameraAlt,Modifier.weight(1f),true,photo);QuickAction("دليل المنتجات","اختر من المشتريات",Icons.Default.Inventory2,Modifier.weight(1f),false,catalog)}}
 item{ShoppingPanel{Row(verticalAlignment=Alignment.CenterVertically){Icon(Icons.Default.ReceiptLong,null,tint=MaterialTheme.colorScheme.primary,modifier=Modifier.size(34.dp));Column(Modifier.weight(1f).padding(horizontal=12.dp)){Text("دقّق الفاتورة",fontWeight=FontWeight.Bold);Text("قارن الأصناف والأسعار بعد الشراء",style=MaterialTheme.typography.bodySmall)};IconButton(receipt){Icon(Icons.Default.ChevronLeft,"فتح")}}}}
 item{Text("آخر جولة",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)}
 item{val last=vm.history.firstOrNull();if(last==null)ShoppingPanel{Text("ستظهر جولاتك هنا بعد حفظ أول عملية تسوّق.")}else ShoppingPanel{Text(dateLabel(last.timestamp),fontWeight=FontWeight.SemiBold);Text("${last.items.count{it.purchased}} أصناف • ${money(last.receiptTotal?:last.paidKnown)}");Button(onClick={trip(last)},modifier=Modifier.fillMaxWidth()){Text("اختر من الجولة السابقة")}}}
 }
}
@Composable private fun QuickAction(title:String,sub:String,icon:ImageVector,modifier:Modifier,accent:Boolean,click:()->Unit){
 Surface(onClick=click,modifier=modifier.heightIn(min=128.dp),shape=RoundedCornerShape(22.dp),color=if(accent)Color(0xFFFE932C)else MaterialTheme.colorScheme.surface,border=if(accent)null else BorderStroke(1.dp,MaterialTheme.colorScheme.outlineVariant)){
 Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){Icon(icon,null,tint=if(accent)Color(0xFF3D2200)else MaterialTheme.colorScheme.primary,modifier=Modifier.size(34.dp));Text(title,fontWeight=FontWeight.Bold,color=if(accent)Color(0xFF3D2200)else MaterialTheme.colorScheme.onSurface);Text(sub,style=MaterialTheme.typography.labelMedium,color=if(accent)Color(0xFF3D2200)else MaterialTheme.colorScheme.onSurfaceVariant)}
 }}
@Composable private fun MarketScreen(vm:ShoppingViewModel,aisle:String,choose:(String)->Unit,edit:(ShoppingItem)->Unit,catalog:()->Unit,receipt:()->Unit,finish:()->Unit){
 var hide by rememberSaveable{mutableStateOf(false)}
 val cart=vm.items.filter{it.selected};val categories=(ShoppingCategories.options+cart.map{it.category}).distinct().filter{c->cart.any{it.category==c}}
 val visible=cart.filter{(aisle.isBlank()||it.category==aisle)&&(!hide||!it.purchased)}
 Column(Modifier.fillMaxSize()){
 LazyColumn(Modifier.weight(1f).padding(horizontal=16.dp),contentPadding=PaddingValues(vertical=10.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
 item{Row(verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text("الأقسام",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold);Text("اختر القسم اللي أنت فيه",style=MaterialTheme.typography.bodySmall)};TextButton(catalog){Icon(Icons.Default.Add,null);Text("أصناف")}}}
 if(cart.isEmpty())item{ShoppingPanel{Text("قائمتك فارغة");Button(catalog){Text("اختر الأصناف")}}}
 if(cart.isNotEmpty())item{FilterChip(aisle.isBlank(),{choose("")},{Text("كل الأقسام • ${cart.size}")});}
 items(categories.chunked(2)){pair->Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){pair.forEach{c->val count=cart.count{it.category==c&&!it.purchased};Surface(onClick={choose(c)},modifier=Modifier.weight(1f),shape=RoundedCornerShape(16.dp),color=if(aisle==c)MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,border=BorderStroke(1.dp,if(aisle==c)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant)){Row(Modifier.padding(11.dp),verticalAlignment=Alignment.CenterVertically){Icon(aisleIcon(c),null,tint=if(aisle==c)MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.primary,modifier=Modifier.size(23.dp));Column(Modifier.padding(start=7.dp)){Text(c,style=MaterialTheme.typography.labelLarge,color=if(aisle==c)MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface);Text("باقي $count",style=MaterialTheme.typography.labelSmall,color=if(aisle==c)MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant)}}}};if(pair.size==1)Spacer(Modifier.weight(1f))}}
 item{Row(verticalAlignment=Alignment.CenterVertically){Text(if(aisle.isBlank())"كل المشتريات" else aisle,Modifier.weight(1f),style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold);Text("إخفاء المنجز",style=MaterialTheme.typography.labelMedium);Switch(hide,{hide=it})}}
 if(aisle.isBlank())visible.groupBy{it.category}.toSortedMap().forEach{(c,rows)->item{Text(c,fontWeight=FontWeight.Bold,color=MaterialTheme.colorScheme.primary)};items(rows,key={it.id}){p->CartRow(p,vm,edit)}} else items(visible,key={it.id}){p->CartRow(p,vm,edit)}
 }
 if(cart.isNotEmpty())Surface(shadowElevation=6.dp,color=MaterialTheme.colorScheme.surface){Column(Modifier.fillMaxWidth().padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){Row{Text("المجموع حتى الآن",Modifier.weight(1f));Text(money(vm.purchasedTotal),fontWeight=FontWeight.Bold,style=MaterialTheme.typography.titleLarge)};if(vm.missingPurchasedPrices>0)Text("${vm.missingPurchasedPrices} مشتريات بدون سعر",style=MaterialTheme.typography.labelMedium);Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){OutlinedButton(receipt,modifier=Modifier.weight(1f)){Text("الفاتورة")};Button(finish,enabled=vm.purchasedCount>0,modifier=Modifier.weight(1f)){Text("حفظ الجولة")}}}}
 }}
@Composable private fun CartRow(p:ShoppingItem,vm:ShoppingViewModel,edit:(ShoppingItem)->Unit){ShoppingPanel{Row(verticalAlignment=Alignment.CenterVertically){Checkbox(p.purchased,{vm.togglePurchased(p.id)});Column(Modifier.weight(1f).clickable{edit(p)}){Text(p.name,fontWeight=FontWeight.SemiBold);Text(if(p.quantity.isBlank())"الكمية غير محددة" else p.quantity,style=MaterialTheme.typography.bodySmall);if(p.purchased)Text("تم الشراء",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.primary)};Column(horizontalAlignment=Alignment.End){Text(money(p.actualPrice?:p.expectedPrice),fontWeight=FontWeight.SemiBold);TextButton(onClick={edit(p)}){Text("تعديل")}}}}}
@Composable private fun CatalogScreen(vm:ShoppingViewModel,add:()->Unit,edit:(ShoppingItem)->Unit){
 var query by rememberSaveable{mutableStateOf("")};var category by rememberSaveable{mutableStateOf("")}
 val v=vm.items.filter{(query.isBlank()||itemKey(it.name).contains(itemKey(query)))&&(category.isBlank()||it.category==category)}
 LazyColumn(Modifier.fillMaxSize().padding(horizontal=16.dp),contentPadding=PaddingValues(vertical=10.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
 item{Row(verticalAlignment=Alignment.CenterVertically){OutlinedTextField(query,{query=it},modifier=Modifier.weight(1f),label={Text("ابحث عن صنف")},leadingIcon={Icon(Icons.Default.Search,null)},singleLine=true);IconButton(add){Icon(Icons.Default.AddCircle,"إضافة صنف")}}}
 item{Row(verticalAlignment=Alignment.CenterVertically){Box(Modifier.weight(1f)){CategoryChooser(category.ifBlank{"كل الأقسام"}){category=if(it=="كل الأقسام")"" else it}};TextButton({category=""}){Text("الكل")}}}
 v.groupBy{it.category}.toList().sortedBy{ShoppingCategories.options.indexOf(it.first)}.forEach{(c,rows)->item{Text(c,style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold,color=MaterialTheme.colorScheme.primary)};items(rows,key={it.id}){p->ShoppingPanel{Row(verticalAlignment=Alignment.CenterVertically){Checkbox(p.selected,{vm.toggleSelected(p.id)});Column(Modifier.weight(1f).clickable{edit(p)}){Text(p.name,fontWeight=FontWeight.SemiBold);Text(if(p.lastPrice!=null)"آخر سعر: "+money(p.lastPrice)+(if(p.lastQuantity.isNotBlank())" • "+p.lastQuantity else "")else "اضغط للتعديل",style=MaterialTheme.typography.bodySmall)};IconButton({edit(p)}){Icon(Icons.Default.Edit,"تعديل الصنف")}}}}}
 }}
@Composable private fun ProductEditor(p:ShoppingItem?,dismiss:()->Unit,save:(String,String,String,Long?,Long?)->Unit,delete:(()->Unit)?){
 var name by remember{mutableStateOf(p?.name.orEmpty())};var category by remember{mutableStateOf(p?.category?:ShoppingCategories.OTHER)}
 var qty by remember{mutableStateOf(p?.quantity?.ifBlank{p.lastQuantity}.orEmpty())};var price by remember{mutableStateOf(priceInput(if(p?.selected==true)p.expectedPrice else p?.lastPrice))};var actual by remember{mutableStateOf(priceInput(p?.actualPrice))};var manual by remember{mutableStateOf(p!=null)};var confirmDelete by remember{mutableStateOf(false)}
 AlertDialog(onDismissRequest=dismiss,title={Text(if(p==null)"صنف جديد" else "تعديل الصنف")},text={Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)){OutlinedTextField(name,{name=it;if(!manual)category=ShoppingCategories.forName(it)},label={Text("اسم الصنف")},singleLine=true);CategoryChooser(category){category=it;manual=true};OutlinedTextField(qty,{if(!sameQuantity(qty,it)){price="";actual=""};qty=it},label={Text("الكمية (مثلاً ٢ كيلو)")},singleLine=true);OutlinedTextField(price,{price=it},label={Text("السعر لهذه الكمية (د.أ)")},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal),isError=price.isNotBlank()&&parseFils(price)==null,singleLine=true);if(p?.purchased==true||p?.actualPrice!=null)OutlinedTextField(actual,{actual=it},label={Text("السعر الفعلي")},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal),isError=actual.isNotBlank()&&parseFils(actual)==null,singleLine=true);if(delete!=null)TextButton({confirmDelete=true}){Text("حذف الصنف",color=MaterialTheme.colorScheme.error)}}},confirmButton={Button({save(name.trim(),category,qty,parseFils(price),parseFils(actual))},enabled=name.isNotBlank()&&(price.isBlank()||parseFils(price)!=null)&&(actual.isBlank()||parseFils(actual)!=null)){Text("حفظ")}},dismissButton={TextButton(dismiss){Text("إلغاء")}})
 if(confirmDelete)AlertDialog(onDismissRequest={confirmDelete=false},title={Text("حذف الصنف؟")},text={Text("السجل السابق سيبقى محفوظاً.")},confirmButton={TextButton({delete?.invoke()}){Text("حذف")}},dismissButton={TextButton({confirmDelete=false}){Text("إلغاء")}})
}
@Composable private fun HistoryScreen(vm:ShoppingViewModel,open:(ShoppingTrip)->Unit){LazyColumn(Modifier.fillMaxSize().padding(horizontal=16.dp),contentPadding=PaddingValues(vertical=12.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){if(vm.history.isEmpty())item{ShoppingPanel{Text("لا يوجد سجل بعد",fontWeight=FontWeight.Bold);Text("بعد التسوّق احفظ الجولة لتبقى الأسعار والأصناف مرجعاً.")}};items(vm.history,key={it.id}){t->ShoppingPanel{Row{Text(dateLabel(t.timestamp),Modifier.weight(1f),fontWeight=FontWeight.Bold);StatusBadge("محفوظة",true)};Text("${t.items.count{it.purchased}} مشتريات",style=MaterialTheme.typography.bodySmall);Text(money(t.receiptTotal?:t.paidKnown),style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold);Text(if(t.receiptTotal!=null)"الإجمالي من الفاتورة" else "مجموع الأسعار المعروفة",style=MaterialTheme.typography.labelSmall);Button({open(t)},modifier=Modifier.fillMaxWidth()){Text("التفاصيل وإعادة الاختيار")}}}}}
@Composable private fun TripDetail(t:ShoppingTrip,replay:(Set<String>)->Unit){
 val picked=remember(t.id){mutableStateListOf<String>().apply{addAll(t.items.filter{it.purchased}.map{it.productId})}}
 Column(Modifier.fillMaxSize()){LazyColumn(Modifier.weight(1f).padding(horizontal=16.dp),contentPadding=PaddingValues(vertical=12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){item{ShoppingPanel{Text(dateLabel(t.timestamp),fontWeight=FontWeight.Bold);Text("حدد أصنافاً لإعادة إضافتها. تُستخدم التصنيفات والأسعار المحفوظة الأحدث.")}};items(t.items.filter{it.purchased},key={it.productId}){p->ShoppingPanel{Row(verticalAlignment=Alignment.CenterVertically){Checkbox(p.productId in picked,{if(it)picked.add(p.productId)else picked.remove(p.productId)});Column(Modifier.weight(1f)){Text(p.name,fontWeight=FontWeight.Bold);Text(p.category+" • "+p.quantity,style=MaterialTheme.typography.bodySmall)};Text(money(p.actualPrice?:p.expectedPrice))}}}};Button({replay(picked.toSet())},enabled=picked.isNotEmpty(),modifier=Modifier.fillMaxWidth().padding(16.dp).height(52.dp)){Text("أضف ${picked.size} أصناف للجولة")}}
}
