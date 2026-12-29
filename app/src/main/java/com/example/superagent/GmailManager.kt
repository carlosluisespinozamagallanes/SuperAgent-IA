package com.example.superagent

import android.content.Context
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.Properties
import javax.mail.AuthenticationFailedException
import javax.mail.Authenticator
import javax.mail.Flags
import javax.mail.Folder
import javax.mail.Message
import javax.mail.Multipart
import javax.mail.PasswordAuthentication
import javax.mail.Session
import javax.mail.Transport
import javax.mail.internet.InternetAddress
import javax.mail.internet.MimeMessage
import javax.mail.search.FlagTerm

class GmailManager(context: Context) {
    private val store = ApiKeyStore(context)

    private fun credentials(): Pair<String, String>? {
        val email = store.getGmailEmail().trim()
        val pass = store.getGmailPassword().replace(" ", "").trim()
        if (email.isBlank() || pass.isBlank()) return null
        return email to pass
    }

    private fun notConfiguredMessage(): String =
        "Gmail no está configurado. Pide al usuario que abra Ajustes (⚙️) y agregue su correo Gmail " +
            "y una contraseña de aplicación de Google (en myaccount.google.com/apppasswords, requiere " +
            "verificación en 2 pasos). También puedes abrir la app de Gmail con openApp de paquete " +
            "com.google.android.gm."

    fun readGmail(count: Int, unreadOnly: Boolean): String {
        val (email, password) = credentials() ?: return notConfiguredMessage()
        val n = count.coerceIn(1, 12)
        return try {
            val props = Properties().apply {
                put("mail.store.protocol", "imaps")
                put("mail.imaps.host", "imap.gmail.com")
                put("mail.imaps.port", "993")
                put("mail.imaps.ssl.enable", "true")
                put("mail.imaps.connectiontimeout", "15000")
                put("mail.imaps.timeout", "20000")
                put("mail.imaps.writetimeout", "15000")
            }
            val session = Session.getInstance(props)
            val storeObj = session.getStore("imaps")
            storeObj.connect("imap.gmail.com", 993, email, password)
            try {
                val folder = storeObj.getFolder("INBOX")
                folder.open(Folder.READ_ONLY)
                try {
                    val selected: List<Message> = if (unreadOnly) {
                        val unread = folder.search(FlagTerm(Flags(Flags.Flag.SEEN), false))
                        unread.takeLast(n).reversed()
                    } else {
                        val total = folder.messageCount
                        if (total <= 0) emptyList()
                        else folder.getMessages(maxOf(1, total - n + 1), total).reversed().toList()
                    }
                    if (selected.isEmpty()) {
                        if (unreadOnly) "No tienes correos sin leer en Gmail ($email)."
                        else "La bandeja de entrada de Gmail ($email) está vacía."
                    } else {
                        val sb = StringBuilder()
                        sb.append("Correos de Gmail de $email (${selected.size} más recientes")
                        if (unreadOnly) sb.append(", solo no leídos")
                        sb.append("):\n\n")
                        val fmt = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
                        selected.forEachIndexed { i, msg ->
                            val from = try {
                                msg.from?.joinToString(", ") { addr ->
                                    if (addr is InternetAddress) {
                                        addr.personal?.takeIf { it.isNotBlank() } ?: addr.address
                                    } else {
                                        addr.toString()
                                    }
                                } ?: "Desconocido"
                            } catch (_: Exception) {
                                "Desconocido"
                            }
                            val subject = try { msg.subject ?: "(sin asunto)" } catch (_: Exception) { "(sin asunto)" }
                            val date = try {
                                val d = msg.sentDate ?: msg.receivedDate ?: Date()
                                fmt.format(d)
                            } catch (_: Exception) {
                                "?"
                            }
                            val body = bodyText(msg, 350)
                            sb.append("${i + 1}. De: ${from.take(90)}\n")
                            sb.append("   Asunto: ${subject.take(120)}\n")
                            sb.append("   Fecha: $date\n")
                            if (body.isNotBlank()) sb.append("   Contenido: $body\n")
                            sb.append("\n")
                        }
                        sb.toString().trim()
                    }
                } finally {
                    try { folder.close(false) } catch (_: Exception) {}
                }
            } finally {
                try { storeObj.close() } catch (_: Exception) {}
            }
        } catch (e: AuthenticationFailedException) {
            "Error de autenticación con Gmail. Revisa el correo y la contraseña de aplicación en Ajustes (${e.message})."
        } catch (e: Exception) {
            "Error leyendo Gmail: ${e.message}"
        }
    }

    fun sendEmail(to: String, subject: String, body: String): String {
        val (email, password) = credentials() ?: return notConfiguredMessage()
        val recipients = to.split(",", ";")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        if (recipients.isEmpty()) return "Error: destinatario vacío."
        return try {
            val props = Properties().apply {
                put("mail.smtp.host", "smtp.gmail.com")
                put("mail.smtp.port", "465")
                put("mail.smtp.ssl.enable", "true")
                put("mail.smtp.auth", "true")
                put("mail.smtp.connectiontimeout", "15000")
                put("mail.smtp.timeout", "20000")
                put("mail.smtp.writetimeout", "15000")
            }
            val session = Session.getInstance(props, object : Authenticator() {
                override fun getPasswordAuthentication(): PasswordAuthentication {
                    return PasswordAuthentication(email, password)
                }
            })
            val msg = MimeMessage(session).apply {
                setFrom(InternetAddress(email))
                setRecipients(Message.RecipientType.TO, InternetAddress.parse(recipients.joinToString(",")))
                setSubject(subject.ifBlank { "(sin asunto)" }, "UTF-8")
                setText(body, "UTF-8")
                saveChanges()
            }
            Transport.send(msg)
            "Correo enviado desde $email a ${recipients.joinToString(", ")} con asunto '${subject.ifBlank { "(sin asunto)" }}'."
        } catch (e: AuthenticationFailedException) {
            "Error de autenticación con Gmail al enviar. Revisa la contraseña de aplicación en Ajustes (${e.message})."
        } catch (e: Exception) {
            "Error enviando correo: ${e.message}"
        }
    }

    private fun bodyText(msg: Message, maxChars: Int): String {
        return try {
            val raw = when (val c = msg.content) {
                is String -> c
                is Multipart -> collectPart(c)
                else -> ""
            }
            val cleaned = cleanupBody(raw)
            if (cleaned.length > maxChars) cleaned.take(maxChars).trim() + "…" else cleaned
        } catch (_: Exception) {
            ""
        }
    }

    private fun collectPart(mp: Multipart): String {
        val plain = StringBuilder()
        val html = StringBuilder()
        for (i in 0 until mp.count) {
            val part = try { mp.getBodyPart(i) } catch (_: Exception) { null }
            if (part == null) continue
            val disp = try { part.disposition } catch (_: Exception) { null }
            if (disp != null && disp.equals("attachment", true)) continue
            val content = try { part.content } catch (_: Exception) { null }
            when (content) {
                is String -> {
                    val ct = try {
                        part.contentType?.lowercase(Locale.ROOT).orEmpty()
                    } catch (_: Exception) {
                        ""
                    }
                    if (ct.contains("text/html")) {
                        html.append(stripHtml(content)).append("\n")
                    } else {
                        plain.append(content).append("\n")
                    }
                }
                is Multipart -> plain.append(collectPart(content)).append("\n")
            }
        }
        return plain.toString().ifBlank { html.toString() }
    }

    private fun cleanupBody(raw: String): String {
        val quotedRegex = Regex("(?i)^el .+ escribió:$")
        return raw.lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith(">") && !quotedRegex.matches(it) }
            .joinToString(" ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun stripHtml(html: String): String {
        return html
            .replace(Regex("(?is)<(script|style)[^>]*>.*?</\\1>"), " ")
            .replace(Regex("(?i)<br\\s*/?>"), "\n")
            .replace(Regex("(?i)</p>"), "\n")
            .replace(Regex("<[^>]+>"), " ")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace(Regex("[ \\t]+"), " ")
            .replace(Regex("\\n\\s*\\n+"), "\n")
            .trim()
    }
}
