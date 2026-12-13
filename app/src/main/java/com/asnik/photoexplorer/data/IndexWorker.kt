package com.asnik.photoexplorer.data

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.work.*
import com.asnik.photoexplorer.ai.*
import com.asnik.photoexplorer.core.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.ensureActive
import kotlin.coroutines.coroutineContext
import java.util.UUID
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

fun fullPermission(c:Context):Boolean=c.checkSelfPermission(if(Build.VERSION.SDK_INT>=33)Manifest.permission.READ_MEDIA_IMAGES else Manifest.permission.READ_EXTERNAL_STORAGE)==PackageManager.PERMISSION_GRANTED
fun readPicked(c:Context,uri:Uri):Photo? {val cr=c.contentResolver;return cr.query(uri,arrayOf(OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE),null,null,null)?.use{if(!it.moveToFirst())null else Photo(uri.toString(),it.getString(0)?:"image","Selected",cr.getType(uri)?:"image/*",it.getLong(1),0,0,0,0,"picked")}}
class IndexWorker(context:Context,params:WorkerParameters):CoroutineWorker(context,params){
    override suspend fun doWork():Result=withContext(Dispatchers.IO){ indexMutex.withLock { runIndex() } }
    private suspend fun runIndex():Result=withContext(Dispatchers.IO){
        val c=applicationContext;val start=SystemClock.elapsedRealtime();val db=IndexDb(c);var processed=0;var errors=0;var skipped=0;var engine:OcrEngine?=null
        try {
            engine=TesseractEngine(c,c.getSharedPreferences("settings",Context.MODE_PRIVATE).getString("ocr_language","rus+eng")?:"rus+eng")
            val seen=UUID.randomUUID().toString();val pm=c.getSystemService(PowerManager::class.java)
            suspend fun process(p:Photo){coroutineContext.ensureActive();if(p.source=="media" && db.same(p)){db.markSeen(p.uri,seen);skipped++;return};try{val uri=Uri.parse(p.uri);val hash=c.contentResolver.openInputStream(uri)?.use{Search.sha256(it)}?:error("Unreadable image");val bitmap=decode(c,uri,2400);try{val ocr=engine!!.recognize(bitmap);val category=Documents.category(ocr.text);val result=p.copy(width=if(p.width>0)p.width else bitmap.width,height=if(p.height>0)p.height else bitmap.height,hash=hash,visual=visualHash(bitmap),color=dominant(bitmap),text=ocr.text.take(100000),confidence=ocr.confidence,category=if(category=="photo" && p.folder.contains("screenshot",true))"screenshot" else category,fields=IndexDb.encodeFields(Documents.fields(ocr.text,ocr.confidence)),barcode=barcode(bitmap),status="done");coroutineContext.ensureActive();db.save(result,seen);processed++}finally{bitmap.recycle()}}catch(e:kotlinx.coroutines.CancellationException){throw e}catch(e:Exception){errors++;db.save(p.copy(status="error"),seen)};setProgress(workDataOf("processed" to processed,"errors" to errors,"skipped" to skipped))}
            fun defer()=SystemClock.elapsedRealtime()-start>7*60*1000 || pm.currentThermalStatus>=PowerManager.THERMAL_STATUS_SEVERE
            for(grant in c.contentResolver.persistedUriPermissions.filter{it.isReadPermission}){if(defer())return@withContext Result.retry();val uri=grant.uri;val p=try{readPicked(c,uri)}catch(_:Exception){null};if(p!=null)process(p)}
            db.cleanup("picked",seen)
            if(fullPermission(c)){
                val collection=MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
                val cols=arrayOf("_id","_display_name","relative_path","mime_type","_size","date_modified","datetaken","width","height","volume_name")
                val cursor=c.contentResolver.query(collection,cols,null,null,"date_modified DESC")?:return@withContext Result.retry()
                cursor.use{while(it.moveToNext()){coroutineContext.ensureActive();if(defer())return@withContext Result.retry();if(!fullPermission(c))return@withContext Result.failure();val uri=ContentUris.withAppendedId(MediaStore.Images.Media.getContentUri(it.getString(9)?:MediaStore.VOLUME_EXTERNAL),it.getLong(0));val p=Photo(uri.toString(),it.getString(1)?:"image",it.getString(2)?:"",it.getString(3)?:"image/*",it.getLong(4),it.getLong(5),it.getLong(6).takeIf{v->v>0}?:it.getLong(5)*1000,it.getInt(7),it.getInt(8),"media");process(p)}}
                if(fullPermission(c))db.cleanup("media",seen)
            }
            Result.success(workDataOf("processed" to processed,"errors" to errors,"skipped" to skipped))
        }catch(e:kotlinx.coroutines.CancellationException){throw e}catch(e:Exception){Result.failure(workDataOf("error" to (e.javaClass.simpleName)))}finally{engine?.close();db.close()}
    }
    companion object {
        const val NAME="photo-index"
        val indexMutex=Mutex()
        fun start(c:Context,charging:Boolean){val constraints=Constraints.Builder().setRequiresCharging(charging).setRequiresBatteryNotLow(true).setRequiresStorageNotLow(true).build();WorkManager.getInstance(c).enqueueUniqueWork(NAME,ExistingWorkPolicy.KEEP,OneTimeWorkRequestBuilder<IndexWorker>().setConstraints(constraints).build())}
        fun pause(c:Context){WorkManager.getInstance(c).cancelUniqueWork(NAME)}
    }
}
