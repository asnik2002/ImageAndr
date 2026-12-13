package com.asnik.photoexplorer.core

import java.util.Locale
import java.math.BigDecimal
import java.security.MessageDigest
import java.io.InputStream

object Search {
    fun normalize(s: String) = s.lowercase(Locale.ROOT).replace('ё','е')
    fun words(s: String) = Regex("[\\p{L}\\p{N}]+").findAll(normalize(s)).map { it.value }.toList()
    private val stop = setOf("найди","покажи","фото","фотографии","все","документы","документ","содержащие","содержащий","слово","за","год","find","show","all","photos","images","containing","the","of","in")
    private val synonyms = mapOf("договора" to "договор", "договоров" to "договор", "договоры" to "договор", "контракт" to "договор", "contracts" to "contract", "чеков" to "чек", "чеки" to "чек", "receipts" to "receipt", "паспорта" to "паспорт", "паспортов" to "паспорт", "чертежей" to "чертеж", "чертежи" to "чертеж", "скриншоты" to "скриншот")
    data class Query(val terms: List<String>, val year: Int?, val exclude: List<String>, val minAmount: BigDecimal?, val literal: String?)
    fun parse(input: String): Query {
        val s = normalize(input).take(512)
        val literal = Regex("[\"«]([^\"»]+)[\"»]").find(s)?.groupValues?.get(1) ?: Regex("[0-9]+[/][0-9]+").find(s)?.value
        val without = Regex("(?:\\bwithout\\b|(?<![\\p{L}])без)\\s+([\\p{L}\\p{N}]+)").find(s)
        val amount = Regex("(?:более|свыше|over|above)\\s*([0-9][0-9 \\u00a0]*(?:[.,][0-9]{1,2})?)").find(s)
        val year = Regex("(?:за|in|year)\\s+((?:19|20)[0-9]{2})(?![0-9])|((?:19|20)[0-9]{2})\\s*(?:год|year)").find(s)?.groupValues?.drop(1)?.firstOrNull{it.isNotEmpty()}?.toIntOrNull()
        var rest = s
        listOfNotNull(without?.value, amount?.value, literal?.let { "\"$it\"" }, year?.toString()).forEach { rest = rest.replace(it, " ") }
        if(literal != null) rest = rest.replace(literal," ")
        val terms = words(rest).filterNot { it in stop || it in setOf("на","сумму","рублей","руб","amount","number","номер","года","year") }.map { synonyms[it] ?: it }.distinct().take(12)
        return Query(terms,year,without?.groupValues?.get(1)?.let(::words) ?: emptyList(),amount?.groupValues?.get(1)?.replace(" ","")?.replace("\u00a0","")?.replace(',','.')?.toBigDecimalOrNull(),literal)
    }
    fun fts(q: Query): String? = q.terms.takeIf { it.isNotEmpty() }?.joinToString(" AND ") { "\"$it*\"" }
    fun distance(a: String,b: String): Int {
        var row = IntArray(b.length+1){it}
        for (i in a.indices) { val next = IntArray(b.length+1); next[0]=i+1; for(j in b.indices) next[j+1]=minOf(next[j]+1,row[j+1]+1,row[j]+if(a[i]==b[j]) 0 else 1); row=next }; return row.last()
    }
    fun match(term:String, tokens:List<String>) = tokens.any { it.startsWith(term) || (term.length >= 5 && kotlin.math.abs(it.length-term.length)<=1 && distance(it,term)<=1) }
    fun sha256(input: InputStream): String { val md=MessageDigest.getInstance("SHA-256"); val b=ByteArray(128*1024); while(true){ val n=input.read(b); if(n<0)break; if(n>0)md.update(b,0,n) }; return md.digest().joinToString(""){ "%02x".format(it) } }
    fun hamming(a:Long,b:Long)=java.lang.Long.bitCount(a xor b)
    fun csv(s:String):String { val safe=if(s.trimStart().firstOrNull() in listOf('=','+','-','@','\t','\r')) "'$s" else s; return "\"${safe.replace("\"","\"\"")}\"" }
}

data class Field(val name:String,val value:String,val confidence:Double)
object Documents {
    val rules = linkedMapOf(
        "contract" to listOf("договор","contract","соглашение"), "equipment_passport" to listOf("паспорт оборудования","технический паспорт","equipment passport"),
        "passport" to listOf("паспорт","passport"), "receipt" to listOf("кассовый чек","receipt","фискальный","итого"), "invoice" to listOf("счет на оплату","счет-фактура","invoice"),
        "act" to listOf("акт приема","акт выполненных","acceptance certificate"),"waybill" to listOf("накладная","waybill"), "certificate" to listOf("справка","certificate"),
        "application" to listOf("заявление","application form"),"letter" to listOf("уважаемый","исх. №","dear"), "medical" to listOf("медицинский","диагноз","medical"),
        "insurance" to listOf("страховой полис","insurance"),"bank" to listOf("банковский","расчетный счет","bank statement"),"warranty" to listOf("гарантийный талон","warranty"),
        "manual" to listOf("руководство по эксплуатации","инструкция","user manual"), "pid" to listOf("p&id","кипиа","трубопровод"),"electrical" to listOf("электрическая схема","однолинейная","circuit diagram"),
        "drawing" to listOf("чертеж","drawing","масштаб 1:","формат а"),"specification" to listOf("спецификация","ведомость оборудования","bill of materials"),
        "plan" to listOf("генеральный план","план помещения","floor plan"),"standard" to listOf("гост"," iso "," iec ","сп  " ),"label" to listOf("serial no","серийный номер","s/n","шильдик"))
    fun category(text:String):String { val s=Search.normalize(text); return rules.entries.firstOrNull { (_,keys)->keys.any{s.contains(it)} }?.key ?: if(s.isBlank()) "photo" else "other_text" }
    fun engineering(category:String)=category in setOf("equipment_passport","pid","electrical","drawing","specification","plan","standard","label")
    private val patterns = linkedMapOf("number" to Regex("(?:№|номер|no\\.?)[ \\t]*([A-ZА-Яа-яa-z0-9][A-ZА-Яа-яa-z0-9/._-]{1,40})",RegexOption.IGNORE_CASE),"date" to Regex("\\b(\\d{2}[.\\-/]\\d{2}[.\\-/]\\d{4})\\b"),"inn" to Regex("(?:ИНН|INN)\\s*[: ]?\\s*(\\d{12}|\\d{10})(?!\\d)",RegexOption.IGNORE_CASE),"email" to Regex("([A-Za-z0-9._%+\\-]+@[A-Za-z0-9.\\-]+\\.[A-Za-z]{2,})"),"serial" to Regex("(?:серийный номер|serial no\\.?|s/n)\\s*[:№]?\\s*([A-Za-zА-Яа-я0-9._/-]+)",RegexOption.IGNORE_CASE),"standard" to Regex("((?:ГОСТ(?: Р)?|ISO|IEC|СП)\\s*\\d+[\\d.\\-:]*)",RegexOption.IGNORE_CASE),"amount" to Regex("(?:итого|total|к оплате)\\s*[: ]?\\s*([0-9][0-9 \\u00a0]*(?:[.,][0-9]{1,2})?)",RegexOption.IGNORE_CASE))
    fun fields(text:String, confidence:Int):List<Field> = patterns.flatMap { (name,re)->re.findAll(text).take(20).map { Field(name,it.groupValues[1].trim(), (confidence.coerceIn(0,100)/100.0)*0.75) }.toList() }
    fun amount(fields:List<Field>):BigDecimal? = fields.firstOrNull{it.name=="amount"}?.value?.replace(" ","")?.replace("\u00a0","")?.replace(',','.')?.toBigDecimalOrNull()
}
