package com.asnik.photoexplorer
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.core.app.ApplicationProvider
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Color
import com.asnik.photoexplorer.data.*
import com.asnik.photoexplorer.ai.TesseractEngine
import org.junit.Test
import org.junit.Assert.*
import org.junit.runner.RunWith
@RunWith(AndroidJUnit4::class)
class IndexInstrumentedTest {
    @Test fun ftsScopeAndCleanup(){val c=ApplicationProvider.getApplicationContext<Context>();c.deleteDatabase("instrumented-fixture.db");IndexDb(c,"instrumented-fixture.db").use{db->
        val p=Photo("content://test/1","first.jpg","test","image/jpeg",123,1,0,100,100,"media",text="Договоров несколько",status="done",category="contract")
        db.save(p,"scan1");assertEquals(1,db.list(true,query="договор").size);assertEquals(0,db.list(false,query="договор").size);db.favorite(p.uri,true);assertEquals(1,db.list(true,"favorites").size);db.edit(p,"чертеж", "tag");assertEquals(0,db.list(true,query="договор").size);assertEquals(1,db.list(true,query="чертеж").size);db.cleanup("media","scan2");assertEquals(0L,db.count(true))};c.deleteDatabase("instrumented-fixture.db")}
    @Test fun bundledOcr(){val c=ApplicationProvider.getApplicationContext<Context>();val b=Bitmap.createBitmap(1200,300,Bitmap.Config.ARGB_8888);val canvas=Canvas(b);canvas.drawColor(Color.WHITE);val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply{color=Color.BLACK;textSize=80f};canvas.drawText("ДОГОВОР 123/25",30f,125f,paint);canvas.drawText("CONTRACT 2025",30f,230f,paint);try{TesseractEngine(c).use{val result=it.recognize(b);assertTrue(result.text.contains("123/25"));assertTrue(result.text.contains("2025"));assertTrue(result.confidence>0);assertTrue(result.text.contains("ДОГОВОР"))}}finally{b.recycle()}}
}
