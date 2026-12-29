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
        "Egaro", "Baro", "Tero", "Choddo", "Ponero", "Sholo", "Sotero", "Atharo", "Unish", "Bish"
    )

    fun numberToBengaliWords(amount: Double): BengaliPhrase {
        var n = floor(abs(amount)).toLong()
        if (n == 0L) return BengaliPhrase("শূন্য", "Shunno")

        val bn = mutableListOf<String>()
        val rm = mutableListOf<String>()

        val crore = (n / 10_000_000L).toInt(); n %= 10_000_000L
        val lakh = (n / 100_000L).toInt(); n %= 100_000L
        val thousand = (n / 1_000L).toInt(); n %= 1_000L
        val hundred = (n / 100L).toInt(); n %= 100L
        val rem = n.toInt()

        if (crore > 0) {
            bn.add("${BN_ONES.getOrElse(crore) { crore.toString() }} কোটি")
            rm.add("${RM_ONES.getOrElse(crore) { crore.toString() }} koti")
        }
        if (lakh > 0) {
            bn.add("${BN_ONES.getOrElse(lakh) { lakh.toString() }} লক্ষ")
            rm.add("${RM_ONES.getOrElse(lakh) { lakh.toString() }} lakh")
        }
        if (thousand > 0) {
            bn.add("${BN_ONES.getOrElse(thousand) { thousand.toString() }} হাজার")
            rm.add("${RM_ONES.getOrElse(thousand) { thousand.toString() }} hazar")
        }
        if (hundred > 0) {
            bn.add("${BN_ONES.getOrElse(hundred) { hundred.toString() }} শত")
            rm.add("${RM_ONES.getOrElse(hundred) { hundred.toString() }} sho")
        }
        if (rem > 0) {
            bn.add(BN_ONES.getOrElse(rem) { rem.toString() })
            rm.add(RM_ONES.getOrElse(rem) { rem.toString() })
        }

        return BengaliPhrase(bn.joinToString(" "), rm.joinToString(" "))
    }

    fun paymentAnnouncement(amount: Double): BengaliPhrase {
        val w = numberToBengaliWords(amount)
        return BengaliPhrase("${w.bengali} টাকা দিলাম", "${w.roman} taka dilam")
    }
}
