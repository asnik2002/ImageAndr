package com.asnik.photoexplorer.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.graphics.Color
import android.net.Uri
import com.googlecode.tesseract.android.TessBaseAPI
import com.google.zxing.*
import com.google.zxing.common.HybridBinarizer
import java.io.File
import kotlin.math.max

data class OcrResult(val text:String,val confidence:Int)
interface OcrEngine:AutoCloseable { fun recognize(bitmap:Bitmap):OcrResult }
class TesseractEngine(context:Context,languages:String="rus+eng"):OcrEngine {
    private val api=TessBaseAPI()
    init { try { val root=File(context.filesDir,"ocr"); val dir=File(root,"tessdata").apply{mkdirs()}; for(lang in listOf("eng","rus")){ val file=File(dir,"$lang.traineddata"); if(!file.exists()){val temp=File(dir,"$lang.tmp"); context.assets.open("tessdata/$lang.traineddata").use{input->temp.outputStream().use{input.copyTo(it)}};check(temp.renameTo(file))} };check(api.init(root.absolutePath,languages.takeIf{it in setOf("rus","eng","rus+eng")}?:"rus+eng")){"OCR initialization failed"} } catch(e:Throwable){api.recycle();throw e} }
    override fun recognize(bitmap:Bitmap):OcrResult {api.setImage(bitmap);return OcrResult(api.getUTF8Text().orEmpty(),api.meanConfidence().coerceIn(0,100))}
    override fun close(){api.recycle()}
}
fun decode(context:Context,uri:Uri,maxSide:Int):Bitmap=ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver,uri)){decoder,info,_->val w=info.size.width;val h=info.size.height;val scale=minOf(1.0,maxSide.toDouble()/max(w,h));decoder.setTargetSize((w*scale).toInt().coerceAtLeast(1),(h*scale).toInt().coerceAtLeast(1));decoder.allocator=ImageDecoder.ALLOCATOR_SOFTWARE;decoder.isMutableRequired=false}
fun gray(c:Int)=(Color.red(c)*299+Color.green(c)*587+Color.blue(c)*114)/1000
fun visualHash(bitmap:Bitmap):Long {val small=Bitmap.createScaledBitmap(bitmap,9,8,true);var hash=0L;for(y in 0..7)for(x in 0..7){hash=hash shl 1;if(gray(small.getPixel(x,y))>gray(small.getPixel(x+1,y)))hash=hash or 1L};if(small!==bitmap)small.recycle();return hash}
fun dominant(bitmap:Bitmap):String {val small=Bitmap.createScaledBitmap(bitmap,32,32,true);val counts=mutableMapOf<String,Int>();val hsv=FloatArray(3);for(y in 0..31)for(x in 0..31){Color.colorToHSV(small.getPixel(x,y),hsv);val name=when{hsv[2]<.18f->"black черный";hsv[1]<.14f->if(hsv[2]>.8f)"white белый" else "gray серый";hsv[0]<15||hsv[0]>=345->"red красный";hsv[0]<45->"orange оранжевый";hsv[0]<70->"yellow желтый";hsv[0]<165->"green зеленый";hsv[0]<255->"blue синий";else->"purple фиолетовый"};counts[name]=(counts[name]?:0)+1};if(small!==bitmap)small.recycle();return counts.maxByOrNull{it.value}?.key.orEmpty()}
fun barcode(bitmap:Bitmap):String {val scaled=if(max(bitmap.width,bitmap.height)>1200){val factor=1200.0/max(bitmap.width,bitmap.height);Bitmap.createScaledBitmap(bitmap,(bitmap.width*factor).toInt().coerceAtLeast(1),(bitmap.height*factor).toInt().coerceAtLeast(1),true)}else bitmap;try{val pixels=IntArray(scaled.width*scaled.height);scaled.getPixels(pixels,0,scaled.width,0,0,scaled.width,scaled.height);return try{MultiFormatReader().decode(BinaryBitmap(HybridBinarizer(RGBLuminanceSource(scaled.width,scaled.height,pixels)))).text}catch(_:ReaderException){""}}finally{if(scaled!==bitmap)scaled.recycle()}}
