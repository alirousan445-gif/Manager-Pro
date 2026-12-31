package com.example.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.example.data.StaffMetrics
import java.net.URLEncoder

object MessageHelper {

    fun cleanDigits(rawPhone: String): String =
        rawPhone.filter { it.isDigit() }

    /**
     * Converts common 10-digit Indian mobile numbers to E.164 digits (e.g. 919876543210)
     * so https://wa.me/ links open directly to the recipient chat.
     */
    fun toWhatsAppNumber(rawPhone: String): String {
        val digits = cleanDigits(rawPhone)
        return when {
            digits.length == 10 -> "91$digits"
            digits.length == 11 && digits.startsWith("0") -> "91${digits.drop(1)}"
            else -> digits
        }
    }

    fun buildPaymentReceiptMessage(
        companyName: String,
        managerName: String,
        staffName: String,
        amount: Double,
        type: String,
        date: String,
        note: String = "",
        balance: Double? = null
    ): String {
        val isCredit = type.equals("credit", ignoreCase = true)
        val typeLabel = if (isCredit) "CREDIT (Bonus / Extra)" else "DEBIT (Paid / Advance)"
        val actionWord = if (isCredit) "credit diyechen" else "diyechhen"
        val mgr = managerName.trim().ifBlank { "Manager" }
        val comp = companyName.trim().ifBlank { "Business Manager Pro" }

        return buildString {
            appendLine("*$comp*")
            appendLine("Payment Receipt ($typeLabel)")
            appendLine("--------------------")
            appendLine("Date: $date")
            appendLine("Manager: $mgr")
            appendLine("Name: $staffName")
            appendLine("Amount: ${Formatters.money(amount)}")
            if (note.isNotBlank()) {
                appendLine("Note: ${note.trim()}")
            }
            if (balance != null) {
                val balLabel = when {
                    balance > 0.004 -> "Balance Due (Payable): ${Formatters.money(balance)}"
                    balance < -0.004 -> "Advance Given: ${Formatters.money(-balance)}"
                    else -> "Balance: ₹0 (Settled)"
                }
                appendLine(balLabel)
            }
            appendLine("--------------------")
            append("Manager $mgr apnake ${Formatters.money(amount)} $actionWord.")
        }
    }

    fun buildBalanceMessage(
        companyName: String,
        staffName: String,
        metrics: StaffMetrics
    ): String {
        val comp = companyName.trim().ifBlank { "Business Manager Pro" }
        val totalCredit = metrics.earned + metrics.credit
        val balLabel = when {
            metrics.due > 0.004 -> "Balance Due (Payable): ${Formatters.money(metrics.due)}"
            metrics.due < -0.004 -> "Advance: ${Formatters.money(-metrics.due)}"
            else -> "Balance: ₹0 (Settled)"
        }
        return buildString {
            appendLine("*$comp*")
            appendLine("Staff Ledger Summary: $staffName")
            appendLine("--------------------")
            appendLine("Present: ${metrics.presentDays} | Half-Day: ${metrics.halfDays} | Absent: ${metrics.absentDays}")
            appendLine("Payable Days: ${Formatters.qty(metrics.days)} × ${Formatters.money(metrics.rate)}/day")
            appendLine("Total Credit: ${Formatters.money(totalCredit)}")
            appendLine("Total Debit (Paid): ${Formatters.money(metrics.paid)}")
            appendLine(balLabel)
        }
    }

    fun sendWhatsApp(context: Context, phone: String, message: String) {
        val waNumber = toWhatsAppNumber(phone)
        val encoded = try {
            URLEncoder.encode(message, "UTF-8")
        } catch (_: Exception) {
            message
        }
        try {
            if (waNumber.isNotBlank()) {
                val uri = Uri.parse("https://wa.me/$waNumber?text=$encoded")
                val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            } else {
                // No phone saved — open WhatsApp / Share sheet so manager can pick contact
                val share = Intent(Intent.ACTION_SEND).apply {
                    this.type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, message)
                    setPackage("com.whatsapp")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                try {
                    context.startActivity(share)
                } catch (_: Exception) {
                    val generic = Intent(Intent.ACTION_SEND).apply {
                        this.type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, message)
                    }
                    context.startActivity(Intent.createChooser(generic, "Send receipt via"))
                }
            }
        } catch (_: Exception) {
            Toast.makeText(context, "WhatsApp khola jachhe na. Share / SMS try korun.", Toast.LENGTH_SHORT).show()
        }
    }

    fun sendSms(context: Context, phone: String, message: String) {
        val digits = cleanDigits(phone)
        try {
            val uri = Uri.parse(if (digits.isNotBlank()) "smsto:$digits" else "smsto:")
            val intent = Intent(Intent.ACTION_SENDTO, uri).apply {
                putExtra("sms_body", message)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) {
            Toast.makeText(context, "SMS app khola jachhe na.", Toast.LENGTH_SHORT).show()
        }
    }
}
