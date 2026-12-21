package com.example.utils

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import java.security.SecureRandom

object OnlineSigningHelper {
    const val SIGNING_PAGE_BASE_URL = "https://kont-premysl-sliva.github.io/mini-Sklady-2027/podpis.html"
    private const val TOKEN_CHARS = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789"
    private val secureRandom = SecureRandom()

    fun generateSecureToken(length: Int = 32): String {
        val sb = StringBuilder(length)
        repeat(length) {
            sb.append(TOKEN_CHARS[secureRandom.nextInt(TOKEN_CHARS.length)])
        }
        return sb.toString()
    }

    fun buildSigningUrl(token: String): String = "$SIGNING_PAGE_BASE_URL?t=$token"

    fun buildSigningMessage(
        customerName: String,
        contractNo: String,
        kojeLabel: String,
        signingUrl: String
    ): String {
        val greeting = if (customerName.isNotBlank()) "Dobrý den, $customerName," else "Dobrý den,"
        val unitInfo = if (kojeLabel.isNotBlank()) " ke kóji $kojeLabel" else ""
        return "$greeting\n\nzasíláme Vám nájemní smlouvu MiniSklady ($contractNo$unitInfo) k jednoduchému online podpisu prstem na mobilu.\n\nOtevřete prosím odkaz, potvrďte přečtení VOP a podepište smlouvu:\n$signingUrl\n\nPo odeslání si můžete ihned uložit podepsanou kopii.\n\nS pozdravem\nmini SKLADY, s.r.o."
    }

    fun sendLinkViaWhatsApp(context: Context, phone: String, message: String) {
        val digits = phone.replace(Regex("[^0-9]"), "").let { d ->
            when {
                d.startsWith("00") -> d.drop(2)
                d.length == 9 -> "420$d"
                else -> d
            }
        }
        val url = if (digits.length >= 9) {
            "https://wa.me/$digits?text=${Uri.encode(message)}"
        } else {
            "https://wa.me/?text=${Uri.encode(message)}"
        }
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            context.startActivity(intent)
        } catch (_: Exception) {
            shareLinkGeneric(context, message, "Odeslat odkaz k podpisu (WhatsApp)")
        }
    }

    fun sendLinkViaEmail(context: Context, email: String, subject: String, body: String) {
        try {
            val mailtoUri = Uri.parse(
                "mailto:${Uri.encode(email.trim())}?subject=${Uri.encode(subject)}&body=${Uri.encode(body)}"
            )
            val intent = Intent(Intent.ACTION_SENDTO, mailtoUri)
            if (intent.resolveActivity(context.packageManager) != null) {
                context.startActivity(intent)
            } else {
                val fallback = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    if (email.isNotBlank()) putExtra(Intent.EXTRA_EMAIL, arrayOf(email.trim()))
                    putExtra(Intent.EXTRA_SUBJECT, subject)
                    putExtra(Intent.EXTRA_TEXT, body)
                }
                context.startActivity(Intent.createChooser(fallback, "Odeslat odkaz k podpisu e-mailem"))
            }
        } catch (_: Exception) {
            shareLinkGeneric(context, body, "Odeslat odkaz k podpisu")
        }
    }

    fun shareLinkGeneric(context: Context, text: String, chooserTitle: String = "Sdílet odkaz k podpisu") {
        try {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, text)
            }
            context.startActivity(Intent.createChooser(intent, chooserTitle))
        } catch (e: Exception) {
            Toast.makeText(context, "Nelze sdílet odkaz: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
        }
    }

    fun copyToClipboard(context: Context, label: String, text: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        cm?.setPrimaryClip(ClipData.newPlainText(label, text))
        Toast.makeText(context, "Odkaz k podpisu zkopírován do schránky", Toast.LENGTH_SHORT).show()
    }
}
