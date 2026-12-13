package com.asnik.photoexplorer.ui

import android.Manifest
import android.os.Build
import android.os.Bundle
import android.content.Intent
import android.content.Context
import android.net.Uri
import android.graphics.Bitmap
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.work.WorkManager
import com.asnik.photoexplorer.ai.decode
import com.asnik.photoexplorer.data.*
import com.asnik.photoexplorer.core.*
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject

class MainActivity:ComponentActivity(){
    private val resumed=mutableIntStateOf(0)
    override fun onResume(){super.onResume();resumed.intValue++}
    override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);window.addFlags(WindowManager.LayoutParams.FLAG_SECURE);setContent{Explorer(resumed.intValue)}}
}
private fun export(c:Context,uri:Uri,rows:List<Photo>,format:String){val out=c.contentResolver.openOutputStream(uri,"wt")?:error("Export failed");out.bufferedWriter(Charsets.UTF_8).use{w->when(format){"JSON"->w.write(JSONArray().apply{rows.forEach{put(JSONObject().put("name",it.name).put("category",it.category).put("text",it.text).put("fields",JSONArray(it.fields)).put("sha256",it.hash))}}.toString(2));"TXT"->rows.forEach{w.appendLine(it.name);w.appendLine(it.text);w.appendLine("---")};else->{w.appendLine("name,category,text,sha256");rows.forEach{w.appendLine(listOf(it.name,it.category,it.text,it.hash).joinToString(",",transform=Search::csv))}}}}}
@Composable private fun Thumb(p:Photo,modifier:Modifier=Modifier,maxSide:Int=320){val c=LocalContext.current;var bitmap by remember(p.uri,maxSide){mutableStateOf<Bitmap?>(null)};LaunchedEffect(p.uri,maxSide){bitmap=withContext(Dispatchers.IO){try{decode(c,Uri.parse(p.uri),maxSide)}catch(_:Exception){null}}};val b=bitmap;if(b!=null)Image(b.asImageBitmap(),p.name,modifier,contentScale=ContentScale.Fit)else Box(modifier){Text("—")}}
private fun evidence(p:Photo,query:String):String {
    val q=Search.parse(query);val sources=linkedMapOf("OCR" to p.text,"File" to p.name,"Folder" to p.folder,"Category" to p.category,"QR" to p.barcode,"Tags" to p.tags,"Color" to p.color)
    return sources.mapNotNull{(label,value)-> val tokens=Search.words(value);val hits=q.terms.filter{Search.match(it,tokens)}.toMutableList();q.literal?.let{if(Search.normalize(value).contains(it))hits.add(it)};if(hits.isEmpty())null else "$label: ${hits.distinct().joinToString(", ")}"}.joinToString(" • ")
}
@Composable private fun HighlightedOcr(text:String,query:String){
    val color=MaterialTheme.colorScheme.primaryContainer;val q=Search.parse(query);val snippet=text.take(4000);val annotated=buildAnnotatedString{append(snippet);Regex("[\\p{L}\\p{N}]+").findAll(snippet).forEach{m->if(q.terms.any{Search.match(it,listOf(Search.normalize(m.value)))})addStyle(SpanStyle(background=color,fontWeight=FontWeight.Bold),m.range.first,m.range.last+1)};q.literal?.let{literal->val hay=Search.normalize(snippet);var from=0;while(from<hay.length){val i=hay.indexOf(literal,from);if(i<0)break;if(i+literal.length<=snippet.length)addStyle(SpanStyle(background=color,fontWeight=FontWeight.Bold),i,i+literal.length);from=i+literal.length}}};SelectionContainer{Text(annotated)}
}
@OptIn(ExperimentalMaterial3Api::class)
@Composable fun Explorer(resume:Int){
    val c=LocalContext.current;val prefs=remember{c.getSharedPreferences("settings",Context.MODE_PRIVATE)};val db=remember{IndexDb(c.applicationContext)};DisposableEffect(db){onDispose{db.close()}}
    var ru by remember{mutableStateOf(prefs.getBoolean("ru",true))};var theme by remember{mutableStateOf(prefs.getString("theme","dark")?:"dark")};var ocrLanguage by remember{mutableStateOf(prefs.getString("ocr_language","rus+eng")?:"rus+eng")};var charging by remember{mutableStateOf(prefs.getBoolean("charging",false))};fun tr(r:String,e:String)=if(ru)r else e
    var full by remember{mutableStateOf(fullPermission(c))};var section by remember{mutableStateOf("all")};var query by remember{mutableStateOf("")};var activeQuery by remember{mutableStateOf("")};var page by remember{mutableIntStateOf(0)};var grid by remember{mutableStateOf(true)};var refresh by remember{mutableIntStateOf(0)};var rows by remember{mutableStateOf<List<Photo>>(emptyList())};var count by remember{mutableLongStateOf(0)};var stats by remember{mutableStateOf<List<Pair<String,Long>>>(emptyList())};var albums by remember{mutableStateOf<List<Pair<String,String>>>(emptyList())};var history by remember{mutableStateOf<List<String>>(emptyList())};var selected by remember{mutableStateOf<Photo?>(null)};var similar by remember{mutableStateOf<List<Photo>?>(null)};var info by remember{mutableStateOf("")};var busy by remember{mutableStateOf(false)};var clearConfirm by remember{mutableStateOf(false)};var albumName by remember{mutableStateOf("")};var showAlbum by remember{mutableStateOf(false)};var format by remember{mutableStateOf("CSV")};var exportRows by remember{mutableStateOf<List<Photo>>(emptyList())};val scope=rememberCoroutineScope()
    val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()){full=fullPermission(c);refresh++}
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()){uris->var accepted=0;uris.forEach{uri->try{c.contentResolver.takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION);accepted++}catch(_:Exception){}};info=tr("Выбрано: $accepted","Selected: $accepted");if(accepted>0)IndexWorker.start(c,charging);refresh++}
    val save=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")){uri->if(uri!=null){val snapshot=exportRows;val kind=format;scope.launch{try{withContext(Dispatchers.IO){export(c,uri,snapshot,kind)};info=tr("Экспорт завершён","Export complete")}catch(_:Exception){info=tr("Ошибка экспорта","Export failed")}}}}
    LaunchedEffect(resume){full=fullPermission(c);selected=null;similar=null;rows=emptyList();refresh++}
    LaunchedEffect(Unit){while(true){val state=withContext(Dispatchers.IO){WorkManager.getInstance(c).getWorkInfosForUniqueWork(IndexWorker.NAME).get().let{list->list.firstOrNull{!it.state.isFinished}?:list.firstOrNull()}};val was=busy;busy=state?.state?.isFinished==false;if(busy){val p=state?.progress;info="${state?.state}: ${p?.getInt("processed",0)?:0} + ${p?.getInt("skipped",0)?:0} / ${tr("ошибки","errors")} ${p?.getInt("errors",0)?:0}"};if(was&&!busy){info="${state?.state}: ${state?.outputData?.getInt("processed",0)?:0} / ${tr("ошибки","errors")} ${state?.outputData?.getInt("errors",0)?:0} ${state?.outputData?.getString("error").orEmpty()}";refresh++};delay(2000)}}
    LaunchedEffect(full,section,activeQuery,page,refresh){val f=full;val s=section;val q=activeQuery;val offset=page*100;try{val result=withContext(Dispatchers.IO){db.prunePicked(c.contentResolver.persistedUriPermissions.filter{it.isReadPermission}.map{it.uri.toString()}.toSet());db.list(f,s,offset,100,q)};rows=result;count=withContext(Dispatchers.IO){db.count(f)};stats=withContext(Dispatchers.IO){db.stats(f)};albums=withContext(Dispatchers.IO){db.albums()};history=withContext(Dispatchers.IO){db.history()}}catch(_:Exception){info=tr("Ошибка индекса","Index error")}}
    val colors=when(theme){"light"->lightColorScheme();"blue"->darkColorScheme(primary=androidx.compose.ui.graphics.Color(0xFF82B8FF));else->darkColorScheme()}
    MaterialTheme(colorScheme=colors){Scaffold(topBar={TopAppBar(title={Text("Photo Explorer Pro")})}){padding->Column(Modifier.padding(padding).padding(horizontal=12.dp).fillMaxSize()){
        Text(tr("Локальный индекс: $count • без интернета","Local index: $count • offline"),style=MaterialTheme.typography.labelLarge)
        if(!full)Text(tr("Полный доступ не выдан. Доступны только явно выбранные файлы.","Full access not granted. Explicitly selected files only."))
        Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){Button(onClick={permission.launch(if(Build.VERSION.SDK_INT>=34)arrayOf(Manifest.permission.READ_MEDIA_IMAGES,Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)else if(Build.VERSION.SDK_INT>=33)arrayOf(Manifest.permission.READ_MEDIA_IMAGES)else arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE))}){Text(tr("Доступ","Access"))};OutlinedButton(onClick={picker.launch(arrayOf("image/*"))}){Text(tr("Выбрать файлы","Pick files"))};Button(onClick={IndexWorker.start(c,charging);info=tr("Индексация запрошена","Index requested")},enabled=!busy){Text(tr("Индексировать","Index"))};OutlinedButton(onClick={IndexWorker.pause(c)},enabled=busy){Text(tr("Пауза","Pause"))};OutlinedButton(onClick={refresh++}){Text(tr("Обновить","Refresh"))}}
        if(info.isNotBlank())Text(info,style=MaterialTheme.typography.bodySmall)
        val tabs=listOf("all" to tr("Все","All"),"documents" to tr("Документы","Documents"),"engineering" to tr("САПР","Engineering"),"duplicates" to tr("Дубликаты","Duplicates"),"favorites" to tr("Избранное","Favorites"),"albums" to tr("Альбомы","Albums"),"history" to tr("История","History"),"analytics" to tr("Аналитика","Analytics"),"settings" to tr("Настройки","Settings"),"help" to tr("Справка","Help"))
        Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(5.dp)){tabs.forEach{(id,label)->FilterChip(selected=section==id,onClick={section=id;page=0;similar=null},label={Text(label)})}}
        when(section){
            "settings"->Column(Modifier.verticalScroll(rememberScrollState())){Row{Text(tr("Русский язык","Russian language"));Switch(checked=ru,onCheckedChange={ru=it;prefs.edit().putBoolean("ru",it).apply()})};Row{Text(tr("Только на зарядке","Charging only"));Switch(checked=charging,onCheckedChange={charging=it;prefs.edit().putBoolean("charging",it).apply()})};Row{listOf("dark","light","blue").forEach{t->FilterChip(selected=theme==t,onClick={theme=t;prefs.edit().putString("theme",t).apply()},label={Text(t)})}};Text(tr("Язык OCR (изменение применяется к новой обработке; старый индекс нужно перестроить)","OCR language (new processing only; rebuild existing index)"));Row{listOf("rus","eng","rus+eng").forEach{lang->FilterChip(selected=ocrLanguage==lang,onClick={ocrLanguage=lang;prefs.edit().putString("ocr_language",lang).apply()},enabled=!busy,label={Text(lang)})}};Button(enabled=!busy,onClick={clearConfirm=true}){Text(tr("Очистить локальный индекс","Clear local index"))};Text(tr("Оригиналы не изменяются. Индекс не зашифрован отдельно; защищён песочницей Android. Экспорт содержит чувствительные данные.","Originals unchanged. Index is not separately encrypted; Android sandbox protects it. Export may contain sensitive data."))}
            "analytics"->LazyColumn{item{Text(tr("Категории (эвристические)","Categories (heuristic)"),style=MaterialTheme.typography.titleLarge)};items(stats){(k,v)->Text("$k: $v",Modifier.padding(8.dp))}}
            "history"->LazyColumn{items(history){h->Text(h,Modifier.fillMaxWidth().clickable{query=h;activeQuery=h;section="all";page=0}.padding(12.dp))}}
            "albums"->LazyColumn{items(albums){(n,q)->Text("$n — $q",Modifier.fillMaxWidth().clickable{query=q;activeQuery=q;section="all";page=0}.padding(12.dp))}}
            "help"->Text(tr("1. Разрешите доступ или выберите изображения. 2. Запустите индексирование. 3. Ищите текст, номер, категорию или цвет. Например: договор 123/25, «САПР», чеки более 10000. Семантические модели пока не подключены. Границы нечёткого поиска: 1000 недавних записей, максимум 3000 кандидатов. Ничего не удаляется автоматически.","1. Grant access or select images. 2. Index. 3. Search text, number, category or color. Examples: contract 123/25, receipt over 10000. Semantic models not connected. Fuzzy search: 1000 recent records, at most 3000 candidates. No automatic deletion."))
            else->{OutlinedTextField(query,{query=it.take(512)},label={Text(tr("Текст, имя, номер, цвет, год","Text, name, number, color, year"))},modifier=Modifier.fillMaxWidth(),singleLine=true);Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){Button(onClick={activeQuery=query;page=0;similar=null;scope.launch{withContext(Dispatchers.IO){db.history(query)};refresh++}}){Text(tr("Найти","Search"))};OutlinedButton(onClick={query="";activeQuery="";page=0;similar=null}){Text(tr("Сброс","Reset"))};OutlinedButton(onClick={grid=!grid}){Text(if(grid)tr("Список","List")else tr("Плитки","Grid"))};OutlinedButton(onClick={showAlbum=true}){Text(tr("Сохранить запрос","Save query"))}}
            val visible=similar?:rows
            Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(5.dp)){listOf("CSV","JSON","TXT").forEach{kind->OutlinedButton(onClick={format=kind;exportRows=visible;save.launch("photo-results.${kind.lowercase()}")},enabled=visible.isNotEmpty()){Text(kind)}};Text(tr("Экспорт страницы","Export page"),Modifier.padding(top=12.dp))}
            if(similar!=null)Text(tr("Визуальное сходство dHash","Visual dHash similarity"));if(grid)LazyVerticalGrid(GridCells.Adaptive(120.dp),Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(6.dp),horizontalArrangement=Arrangement.spacedBy(6.dp)){items(visible,key={it.uri}){p->Card(onClick={selected=p}){Thumb(p,Modifier.fillMaxWidth().height(110.dp));Text(p.name,maxLines=1,modifier=Modifier.padding(4.dp));Text("${p.category} • ${p.status}",style=MaterialTheme.typography.labelSmall,modifier=Modifier.padding(4.dp))}}}else LazyColumn(Modifier.weight(1f)){items(visible,key={it.uri}){p->Row(Modifier.fillMaxWidth().clickable{selected=p}.padding(6.dp)){Thumb(p,Modifier.size(72.dp));Column(Modifier.weight(1f).padding(8.dp)){Text(p.name);Text(p.text.take(160),maxLines=2);Text(p.category)}}}}
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){OutlinedButton(onClick={page--},enabled=page>0&&similar==null){Text("←")};Text("${page+1}",Modifier.padding(12.dp));OutlinedButton(onClick={page++},enabled=rows.size==100&&similar==null){Text("→")}}
            }
        }
    }}}
    if(showAlbum)AlertDialog(onDismissRequest={showAlbum=false},title={Text(tr("Имя альбома","Album name"))},text={OutlinedTextField(albumName,{albumName=it})},confirmButton={TextButton(onClick={scope.launch{withContext(Dispatchers.IO){db.album(albumName,activeQuery)};refresh++};showAlbum=false}){Text(tr("Сохранить","Save"))}},dismissButton={TextButton(onClick={showAlbum=false}){Text(tr("Отмена","Cancel"))}})
    if(clearConfirm)AlertDialog(onDismissRequest={clearConfirm=false},title={Text(tr("Удалить индекс?","Clear index?"))},text={Text(tr("Будут удалены OCR, теги, альбомы и история. Оригиналы сохранятся.","OCR, tags, albums and history will be removed. Originals stay intact."))},confirmButton={TextButton(onClick={clearConfirm=false;scope.launch{withContext(Dispatchers.IO){IndexWorker.indexMutex.withLock{db.clear()}};refresh++}}){Text(tr("Очистить","Clear"))}},dismissButton={TextButton(onClick={clearConfirm=false}){Text(tr("Отмена","Cancel"))}})
    selected?.let{p->var edited by remember(p.uri){mutableStateOf(p.text)};var tags by remember(p.uri){mutableStateOf(p.tags)};AlertDialog(onDismissRequest={selected=null},title={Text(p.name)},text={Column(Modifier.verticalScroll(rememberScrollState())){Thumb(p,Modifier.fillMaxWidth().height(220.dp),1200);SelectionContainer{Text("${p.folder}\n${p.width} × ${p.height} • ${p.size} B\n${p.category} • OCR ${p.confidence}%\nSHA-256 ${p.hash}\n${p.barcode}\n${p.fields}")};OutlinedTextField(edited,{edited=it},label={Text("OCR")});OutlinedTextField(tags,{tags=it},label={Text(tr("Теги","Tags"))});if(activeQuery.isNotBlank()){Text(tr("Совпадения: ","Matches: ")+evidence(p,activeQuery));HighlightedOcr(p.text,activeQuery)};Text(tr("Категория — эвристика.","Category is heuristic."));Row{TextButton(onClick={scope.launch{withContext(Dispatchers.IO){db.favorite(p.uri,!p.favorite)};refresh++};selected=null}){Text(if(p.favorite)"★ −" else "☆ +")};TextButton(onClick={scope.launch{similar=withContext(Dispatchers.IO){db.similar(full,p)};section="all";selected=null}}){Text(tr("Похожие","Similar"))}}}},confirmButton={TextButton(onClick={scope.launch{withContext(Dispatchers.IO){db.edit(p,edited,tags)};refresh++};selected=null}){Text(tr("Сохранить OCR","Save OCR"))}},dismissButton={TextButton(onClick={selected=null}){Text(tr("Закрыть","Close"))}})}
}
