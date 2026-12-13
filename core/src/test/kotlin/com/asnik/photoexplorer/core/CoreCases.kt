package com.asnik.photoexplorer.core
import java.math.BigDecimal
import java.io.ByteArrayInputStream
object CoreCases {
    fun cases(): List<Pair<String,()->Unit>> = listOf(
        "RU normalization" to {check(Search.normalize("ЧЕРТЁЖ") == "чертеж")},
        "RU inflection and year" to {val q=Search.parse("Найди фотографии договоров за 2025 год");check(q.terms==listOf("договор"));check(q.year==2025)},
        "English query" to {check(Search.parse("Find all contracts in 2025").terms==listOf("contract"))},
        "amount 10000" to {check(Search.parse("Покажи чеки на сумму более 10 000 рублей").minAmount==BigDecimal("10000"))},
        "amount 2025 not year" to {val q=Search.parse("чеки более 2025 рублей");check(q.year==null);check(q.minAmount==BigDecimal("2025"))},
        "literal Cyrillic" to {check(Search.parse("Покажи скриншоты содержащие слово «САПР»").literal=="сапр")},
        "exact contract ID" to {val q=Search.parse("Найди документ номер договора 123/25");check(q.literal=="123/25");check(q.terms==listOf("договор"))},
        "negative" to {check(Search.parse("дом без людей").exclude==listOf("людей"))},
        "FTS prefix" to {check(Search.fts(Search.parse("договор"))=="\"договор*\"")},
        "FTS injection tokenization" to {check(Search.fts(Search.parse("\" OR *"))=="\"or*\"")},
        "edit distance" to {check(Search.distance("договор","договр")==1)},
        "fuzzy match" to {check(Search.match("договр",listOf("договор")))},
        "contract classification" to {check(Documents.category("ДОГОВОР № 123/25") == "contract")},
        "equipment passport classification" to {check(Documents.category("Технический паспорт") == "equipment_passport")},
        "engineering classification" to {check(Documents.engineering(Documents.category("Электрическая схема")))},
        "field extraction" to {val f=Documents.fields("Договор № 123/25 ИНН 1234567890 info@example.com",90);check(f.any{it.name=="number"&&it.value=="123/25"});check(f.any{it.name=="inn"});check(f.any{it.name=="email"});check(f.all{it.confidence in 0.0..1.0})},
        "receipt amount" to {check(Documents.amount(Documents.fields("ИТОГО: 10 123,45",85))==BigDecimal("10123.45"))},
        "SHA256" to {check(Search.sha256(ByteArrayInputStream("abc".toByteArray()))=="ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad")},
        "Hamming" to {check(Search.hamming(0L,-1L)==64)},
        "CSV formula injection" to {check(Search.csv("=1+1") == "\"'=1+1\"")},
        "CSV quotes" to {check(Search.csv("a\"b") == "\"a\"\"b\"")}
    )
}
