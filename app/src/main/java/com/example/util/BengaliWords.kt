package com.example.util

import kotlin.math.abs
import kotlin.math.floor

data class BengaliPhrase(val bengali: String, val roman: String)

object BengaliWords {
    private val BN_ONES = arrayOf(
        "", "এক", "দুই", "তিন", "চার", "পাঁচ", "ছয়", "সাত", "আট", "নয়", "দশ",
        "এগারো", "বারো", "তেরো", "চোদ্দো", "পনেরো", "ষোলো", "সতেরো", "আঠারো", "উনিশ", "বিশ",
        "একুশ", "বাইশ", "তেইশ", "চব্বিশ", "পঁচিশ", "ছাব্বিশ", "সাতাশ", "আটাশ", "ঊনত্রিশ", "ত্রিশ",
        "একত্রিশ", "বত্রিশ", "তেত্রিশ", "চৌত্রিশ", "পঁয়ত্রিশ", "ছত্রিশ", "সাঁইত্রিশ", "আটত্রিশ", "ঊনচল্লিশ", "চল্লিশ",
        "একচল্লিশ", "বিয়াল্লিশ", "তেতাল্লিশ", "চুয়াল্লিশ", "পঁয়তাল্লিশ", "ছেচল্লিশ", "সাতচল্লিশ", "আটচল্লিশ", "ঊনপঞ্চাশ", "পঞ্চাশ",
        "একান্ন", "বায়ান্ন", "তিপ্পান্ন", "চুয়ান্ন", "পঞ্চান্ন", "ছাপ্পান্ন", "সাতান্ন", "আটান্ন", "ঊনষাট", "ষাট",
        "একষট্টি", "বাষট্টি", "তেষট্টি", "চৌষট্টি", "পঁয়ষট্টি", "ছেষট্টি", "সাতষট্টি", "আটষট্টি", "ঊনসত্তর", "সত্তর",
        "একাত্তর", "বাহাত্তর", "তিয়াত্তর", "চুয়াত্তর", "পঁচাত্তর", "ছিয়াত্তর", "সাতাত্তর", "আটাত্তর", "ঊনআশি", "আশি",
        "একাশি", "বিরাশি", "তিরাশি", "চুরাশি", "পঁচাশি", "ছিয়াশি", "সাতাশি", "আটাশি", "ঊননব্বই", "নব্বই",
        "একানব্বই", "বিরানব্বই", "তিরানব্বই", "চুরানব্বই", "পঁচানব্বই", "ছিয়ানব্বই", "সাতানব্বই", "আটানব্বই", "নিরানব্বই"
    )

    private val RM_ONES = arrayOf(
        "", "Ek", "Dui", "Tin", "Char", "Pach", "Chhoy", "Saat", "Aat", "Noy", "Dosh",
        "Egaro", "Baro", "Tero", "Choddo", "Ponero", "Sholo", "Sotero", "Atharo", "Unish", "Bish",
        "Ekush", "Baish", "Teish", "Chobbish", "Pochish", "Chhabbish", "Satash", "Atash", "Unotrish", "Trish",
        "Ektrish", "Botrish", "Tetrish", "Choutrish", "Poytrish", "Chhotrish", "Saitrish", "At-trish", "Unochollish", "Chollish",
        "Ekchollish", "Biyallish", "Tetallish", "Chuyallish", "Poytallish", "Chhechollish", "Satchollish", "Atchollish", "Unoponchash", "Ponchash",
        "Ekanno", "Bayanno", "Tippanno", "Chuyanno", "Ponchanno", "Chhappanno", "Satanno", "Atanno", "Unoshat", "Shat",
        "Ekshotti", "Bashotti", "Teshotti", "Choushotti", "Poyshotti", "Chheshotti", "Satshotti", "Atshotti", "Unoshottor", "Shottor",
        "Ekattor", "Bahattor", "Tiyattor", "Chuyattor", "Pochattor", "Chhiyattor", "Satattor", "Atattor", "Unoashi", "Ashi",
        "Ekashi", "Birashi", "Tirashi", "Churashi", "Pochashi", "Chhiyashi", "Satashi", "Atashi", "Unonobboi", "Nobboi",
        "Ekanobboi", "Biranobboi", "Tiranobboi", "Churanobboi", "Pochanobboi", "Chhiyanobboi", "Satanobboi", "Atanobboi", "Niranobboi"
    )

    fun numberToBengaliWords(amount: Double): BengaliPhrase {
        val n = floor(abs(amount)).toLong()
        if (n == 0L) return BengaliPhrase("শূন্য", "Shunno")

        val bn = mutableListOf<String>()
        val rm = mutableListOf<String>()

        val crore = n / 10_000_000L
        var remVal = n % 10_000_000L
        val lakh = (remVal / 100_000L).toInt(); remVal %= 100_000L
        val thousand = (remVal / 1_000L).toInt(); remVal %= 1_000L
        val hundred = (remVal / 100L).toInt(); remVal %= 100L
        val rem = remVal.toInt()

        if (crore > 0L) {
            val cw = if (crore < 100L) {
                BengaliPhrase(BN_ONES[crore.toInt()], RM_ONES[crore.toInt()])
            } else {
                numberToBengaliWords(crore.toDouble())
            }
            bn.add("${cw.bengali} কোটি")
            rm.add("${cw.roman} koti")
        }
        if (lakh > 0) {
            bn.add("${BN_ONES[lakh]} লক্ষ")
            rm.add("${RM_ONES[lakh]} lakh")
        }
        if (thousand > 0) {
            bn.add("${BN_ONES[thousand]} হাজার")
            rm.add("${RM_ONES[thousand]} hazar")
        }
        if (hundred > 0) {
            bn.add("${BN_ONES[hundred]} শত")
            rm.add("${RM_ONES[hundred]} sho")
        }
        if (rem > 0) {
            bn.add(BN_ONES[rem])
            rm.add(RM_ONES[rem])
        }

        return BengaliPhrase(bn.joinToString(" "), rm.joinToString(" "))
    }

    fun paymentAnnouncement(amount: Double): BengaliPhrase {
        val absAmount = abs(amount)
        val totalPaise = kotlin.math.round(absAmount * 100.0).toLong()
        val rupees = totalPaise / 100L
        val paise = (totalPaise % 100L).toInt()
        val rw = numberToBengaliWords(rupees.toDouble())
        return if (paise > 0) {
            val pw = numberToBengaliWords(paise.toDouble())
            BengaliPhrase(
                "${rw.bengali} টাকা ${pw.bengali} পয়সা দিলাম",
                "${rw.roman} taka ${pw.roman} poisha dilam"
            )
        } else {
            BengaliPhrase("${rw.bengali} টাকা দিলাম", "${rw.roman} taka dilam")
        }
    }

    fun paymentSelectAnnouncement(staffName: String): BengaliPhrase {
        val clean = staffName.trim().ifBlank { "Staff" }
        return BengaliPhrase(
            "$clean এর পেমেন্ট অ্যাড করা হচ্ছে",
            "$clean er payment add kora hochhe"
        )
    }

    fun paymentGivenAnnouncement(
        managerName: String,
        staffName: String,
        amount: Double,
        type: String
    ): BengaliPhrase {
        val mgr = managerName.trim().ifBlank { "ম্যানেজার" }
        val mgrRoman = managerName.trim().ifBlank { "Manager" }
        val recipient = staffName.trim().ifBlank { "Staff" }
        val absAmount = abs(amount)
        val totalPaise = kotlin.math.round(absAmount * 100.0).toLong()
        val rupees = totalPaise / 100L
        val paise = (totalPaise % 100L).toInt()
        val rw = numberToBengaliWords(rupees.toDouble())
        val amtBn = if (paise > 0) {
            "${rw.bengali} টাকা ${numberToBengaliWords(paise.toDouble()).bengali} পয়সা"
        } else {
            "${rw.bengali} টাকা"
        }
        val amtRm = if (paise > 0) {
            "${rw.roman} taka ${numberToBengaliWords(paise.toDouble()).roman} poisha"
        } else {
            "${rw.roman} taka"
        }
        return if (type.equals("credit", ignoreCase = true)) {
            BengaliPhrase(
                "ম্যানেজার $mgr, $recipient কে $amtBn ক্রেডিট দিলেন",
                "Manager $mgrRoman, $recipient ke $amtRm credit dilen"
            )
        } else {
            BengaliPhrase(
                "ম্যানেজার $mgr, $recipient কে $amtBn দিলেন",
                "Manager $mgrRoman, $recipient ke $amtRm dilen"
            )
        }
    }
}
