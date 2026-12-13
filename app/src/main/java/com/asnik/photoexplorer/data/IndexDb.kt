package com.asnik.photoexplorer.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.asnik.photoexplorer.core.*
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar

data class Photo(val uri:String,val name:String,val folder:String,val mime:String,val size:Long,val modified:Long,val taken:Long,val width:Int,val height:Int,val source:String,val hash:String="",val visual:Long=0,val color:String="",val text:String="",val confidence:Int=0,val category:String="photo",val fields:String="[]",val barcode:String="",val status:String="pending",val favorite:Boolean=false,val tags:String="")
class IndexDb(context:Context,name:String="photo-index.db"):SQLiteOpenHelper(context,name,null,1){
    init { setWriteAheadLoggingEnabled(true) }
    override fun onConfigure(db:SQLiteDatabase){db.rawQuery("PRAGMA secure_delete=ON", null).use { cursor -> check(cursor.moveToFirst() && cursor.getInt(0) == 1) { "SQLite secure_delete unavailable" } }}
    override fun onCreate(db:SQLiteDatabase){
        db.execSQL("CREATE TABLE photos(id INTEGER PRIMARY KEY, uri TEXT UNIQUE NOT NULL, name TEXT NOT NULL, folder TEXT NOT NULL, mime TEXT NOT NULL, bytes INTEGER NOT NULL, modified INTEGER NOT NULL, taken INTEGER NOT NULL, width INTEGER NOT NULL, height INTEGER NOT NULL, source TEXT NOT NULL, hash TEXT NOT NULL DEFAULT '', visual INTEGER NOT NULL DEFAULT 0, color TEXT NOT NULL DEFAULT '', text TEXT NOT NULL DEFAULT '', confidence INTEGER NOT NULL DEFAULT 0, category TEXT NOT NULL DEFAULT 'photo', fields TEXT NOT NULL DEFAULT '[]', barcode TEXT NOT NULL DEFAULT '', status TEXT NOT NULL DEFAULT 'pending', favorite INTEGER NOT NULL DEFAULT 0, tags TEXT NOT NULL DEFAULT '', seen TEXT NOT NULL DEFAULT '')")
        db.execSQL("CREATE VIRTUAL TABLE search_index USING fts4(name,folder,text,category,barcode,tags,color, tokenize=unicode61)")
        db.execSQL("CREATE INDEX photos_hash ON photos(hash)")
        db.execSQL("CREATE INDEX photos_status ON photos(status,source)")
        db.execSQL("CREATE INDEX photos_date ON photos(taken DESC,id DESC)")
        db.execSQL("CREATE TABLE albums(name TEXT PRIMARY KEY, query TEXT NOT NULL)")
        db.execSQL("CREATE TABLE history(query TEXT PRIMARY KEY, timestamp INTEGER NOT NULL)")
    }
    override fun onUpgrade(db:SQLiteDatabase,oldVersion:Int,newVersion:Int){ error("No migration $oldVersion -> $newVersion") }
    fun same(p:Photo):Boolean=readableDatabase.rawQuery("SELECT 1 FROM photos WHERE uri=? AND modified=? AND bytes=? AND name=? AND folder=? AND status='done'",arrayOf(p.uri,p.modified.toString(),p.size.toString(),p.name,p.folder)).use{it.moveToFirst()}
    fun markSeen(uri:String,seen:String){ writableDatabase.execSQL("UPDATE photos SET seen=? WHERE uri=?",arrayOf(seen,uri)) }
    fun save(p:Photo,seen:String="") { val db=writableDatabase; db.beginTransaction(); try {
        val values=ContentValues().apply { put("uri",p.uri);put("name",p.name);put("folder",p.folder);put("mime",p.mime);put("bytes",p.size);put("modified",p.modified);put("taken",p.taken);put("width",p.width);put("height",p.height);put("source",p.source);put("hash",p.hash);put("visual",p.visual);put("color",p.color);put("text",p.text);put("confidence",p.confidence);put("category",p.category);put("fields",p.fields);put("barcode",p.barcode);put("status",p.status);put("seen",seen) }
        val changed=db.update("photos",values,"uri=?",arrayOf(p.uri)); if(changed==0)db.insertOrThrow("photos",null,values)
        db.rawQuery("SELECT id,tags FROM photos WHERE uri=?",arrayOf(p.uri)).use{c->c.moveToFirst();val id=c.getLong(0); db.execSQL("DELETE FROM search_index WHERE docid=?",arrayOf(id)); db.execSQL("INSERT INTO search_index(docid,name,folder,text,category,barcode,tags,color) VALUES(?,?,?,?,?,?,?,?)",arrayOf(id,Search.normalize(p.name),Search.normalize(p.folder),Search.normalize(p.text),p.category,Search.normalize(p.barcode),Search.normalize(c.getString(1)),p.color)) }
        db.setTransactionSuccessful()
    } finally {db.endTransaction()} }
    fun cleanup(source:String,seen:String){val db=writableDatabase;db.beginTransaction();try{db.execSQL("DELETE FROM search_index WHERE docid IN (SELECT id FROM photos WHERE source=? AND seen<>?)",arrayOf(source,seen));db.delete("photos","source=? AND seen<>?",arrayOf(source,seen));db.setTransactionSuccessful()}finally{db.endTransaction()}}
    private fun Cursor.photo():Photo { fun s(k:String)=getString(getColumnIndexOrThrow(k))
        fun l(k:String)=getLong(getColumnIndexOrThrow(k))
        return Photo(s("uri"),s("name"),s("folder"),s("mime"),l("bytes"),l("modified"),l("taken"),l("width").toInt(),l("height").toInt(),s("source"),s("hash"),l("visual"),s("color"),s("text"),l("confidence").toInt(),s("category"),s("fields"),s("barcode"),s("status"),l("favorite")!=0L,s("tags")) }
    private fun scope(full:Boolean)=if(full) "1=1" else "source='picked'"
    fun prunePicked(granted:Set<String>){ val db=writableDatabase;db.beginTransaction();try{val revoked=db.rawQuery("SELECT uri FROM photos WHERE source='picked'",null).use{c->buildList{while(c.moveToNext()){val u=c.getString(0);if(u !in granted)add(u)}}};for(u in revoked){db.execSQL("DELETE FROM search_index WHERE docid=(SELECT id FROM photos WHERE uri=?)",arrayOf(u));db.delete("photos","uri=?",arrayOf(u))};db.setTransactionSuccessful()}finally{db.endTransaction()} }
    fun count(full:Boolean):Long=readableDatabase.rawQuery("SELECT count(*) FROM photos WHERE ${scope(full)}",null).use{it.moveToFirst();it.getLong(0)}
    fun stats(full:Boolean):List<Pair<String,Long>> = readableDatabase.rawQuery("SELECT category,count(*) FROM photos WHERE ${scope(full)} GROUP BY category ORDER BY count(*) DESC",null).use{c->buildList{while(c.moveToNext())add(c.getString(0) to c.getLong(1))}}
    fun list(full:Boolean,filter:String="all",offset:Int=0,limit:Int=100,query:String=""):List<Photo>{
        val q=Search.parse(query);val args=mutableListOf<String>();var where=scope(full)
        where+=when(filter){"documents"->" AND category NOT IN ('photo','other_text')";"engineering"->" AND category IN ('equipment_passport','pid','electrical','drawing','specification','plan','standard','label')";"favorites"->" AND favorite=1";"duplicates"->" AND hash<>'' AND hash IN (SELECT hash FROM photos WHERE ${scope(full)} AND hash<>'' GROUP BY hash HAVING count(*)>1)";else->""}
        if(q.year!=null){val cal=Calendar.getInstance().apply{clear();set(q.year!!,0,1)};val start=cal.timeInMillis;cal.add(Calendar.YEAR,1);where+=" AND taken>=? AND taken<?";args.add(start.toString());args.add(cal.timeInMillis.toString())}
        val fts=Search.fts(q)
        // Fuzzy fallback is bounded to recent 1000 rows; exact FTS searches whole index.
        val fuzzy=if(fts!=null) " AND id IN (SELECT docid FROM search_index WHERE search_index MATCH ? UNION SELECT id FROM (SELECT id FROM photos WHERE ${scope(full)} ORDER BY taken DESC,id DESC LIMIT 1000))" else ""
        if(fts!=null)args.add(fts)
        val constrained=fts!=null || q.literal!=null || q.exclude.isNotEmpty() || q.minAmount!=null
        val rows=readableDatabase.rawQuery("SELECT * FROM photos WHERE $where$fuzzy ORDER BY ${if(filter=="duplicates") "hash," else ""} taken DESC,id DESC LIMIT ? OFFSET ?",(args+listOf((if(constrained) 3000 else limit).toString(),(if(constrained)0 else offset).toString())).toTypedArray()).use{c->buildList{while(c.moveToNext())add(c.photo())}}
        if(!constrained)return rows
        return rows.mapNotNull { p-> val body=Search.normalize(listOf(p.name,p.folder,p.text,p.category,p.barcode,p.tags,p.color).joinToString(" "));val tokens=Search.words(body);val matched=q.terms.all{Search.match(it,tokens)};val fields=JSONArray(p.fields);val amount=(0 until fields.length()).map{fields.getJSONObject(it)}.firstOrNull{it.optString("name")=="amount"}?.optString("value")?.replace(" ","")?.replace("\u00a0","")?.replace(',','.')?.toBigDecimalOrNull(); if(!matched || q.literal?.let{!body.contains(it)}==true || q.exclude.any{Search.match(it,tokens)} || q.minAmount?.let{amount==null || amount<=it}==true)null else p to q.terms.count{t->tokens.contains(t)} }.sortedByDescending{it.second}.drop(offset).take(limit).map{it.first}
    }
    fun favorite(uri:String,enabled:Boolean){writableDatabase.execSQL("UPDATE photos SET favorite=? WHERE uri=?",arrayOf(if(enabled)1 else 0,uri))}
    fun edit(p:Photo,text:String,tags:String){val db=writableDatabase; db.beginTransaction();try{db.execSQL("UPDATE photos SET text=?,tags=?,category=?,fields=? WHERE uri=?",arrayOf(text,tags,Documents.category(text),encodeFields(Documents.fields(text, p.confidence)),p.uri));db.execSQL("UPDATE search_index SET text=?,tags=?,category=? WHERE docid=(SELECT id FROM photos WHERE uri=?)",arrayOf(Search.normalize(text),Search.normalize(tags),Documents.category(text),p.uri));db.setTransactionSuccessful()}finally{db.endTransaction()}}
    fun history(query:String){if(query.isNotBlank())writableDatabase.execSQL("INSERT OR REPLACE INTO history VALUES(?,?)",arrayOf(query.take(512),System.currentTimeMillis()))}
    fun history():List<String> = readableDatabase.rawQuery("SELECT query FROM history ORDER BY timestamp DESC LIMIT 100",null).use{c->buildList{while(c.moveToNext())add(c.getString(0))}}
    fun album(name:String,query:String){if(name.isNotBlank())writableDatabase.execSQL("INSERT OR REPLACE INTO albums VALUES(?,?)",arrayOf(name.take(100),query.take(512)))}
    fun albums():List<Pair<String,String>> = readableDatabase.rawQuery("SELECT name,query FROM albums ORDER BY name",null).use{c->buildList{while(c.moveToNext())add(c.getString(0) to c.getString(1))}}
    fun similar(full:Boolean,p:Photo):List<Photo> = readableDatabase.rawQuery("SELECT * FROM photos WHERE ${scope(full)} AND status='done' AND visual<>0 AND uri<>? ORDER BY taken DESC LIMIT 5000",arrayOf(p.uri)).use{c->buildList{while(c.moveToNext())add(c.photo())}}.filter{p.visual!=0L && Search.hamming(p.visual,it.visual)<=10}.sortedBy{Search.hamming(p.visual,it.visual)}.take(100)
    fun clear(){val db=writableDatabase;db.beginTransaction();try{listOf("search_index","photos","albums","history").forEach{db.delete(it,null,null)};db.setTransactionSuccessful()}finally{db.endTransaction()};db.rawQuery("PRAGMA wal_checkpoint(TRUNCATE)",null).use{it.moveToFirst()};db.execSQL("VACUUM")}
    companion object { fun encodeFields(fields:List<Field>)=JSONArray().apply{fields.forEach{put(JSONObject().put("name",it.name).put("value",it.value).put("confidence",it.confidence))}}.toString() }
}
