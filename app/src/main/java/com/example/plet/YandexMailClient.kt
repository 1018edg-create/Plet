package com.example.plet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Properties
import javax.mail.*
import javax.mail.internet.InternetAddress
import javax.mail.internet.MimeMessage
import javax.mail.search.SubjectTerm

data class ChatMessage(val senderEmail: String, val text: String, val isMine: Boolean, val timestamp: Long)

class YandexMailClient(private val myEmail: String, private val appPassword: String) {
    private val chatTag = "[Plet]"

    suspend fun checkConnection(): Boolean = withContext(Dispatchers.IO) {
        try { val store = getImapStore(); store.close(); true } catch (e: Exception) { false }
    }

    suspend fun sendMessage(toEmail: String, text: String): Boolean = withContext(Dispatchers.IO) {
        try {
            val props = Properties().apply {
                put("mail.smtp.host", "smtp.yandex.ru"); put("mail.smtp.port", "465")
                put("mail.smtp.auth", "true"); put("mail.smtp.ssl.enable", "true")
            }
            val session = Session.getInstance(props, object : Authenticator() {
                override fun getPasswordAuthentication() = PasswordAuthentication(myEmail, appPassword)
            })
            val message = MimeMessage(session).apply {
                setFrom(InternetAddress(myEmail))
                setRecipients(Message.RecipientType.TO, InternetAddress.parse(toEmail))
                subject = chatTag; setText(text, "UTF-8")
            }
            Transport.send(message); true
        } catch (e: Exception) { false }
    }

    suspend fun loadMessagesWith(contactEmail: String): List<ChatMessage> = withContext(Dispatchers.IO) {
        val list = mutableListOf<ChatMessage>()
        try {
            val store = getImapStore()
            val inbox = store.getFolder("INBOX"); inbox.open(Folder.READ_ONLY)
            for (msg in inbox.search(SubjectTerm(chatTag))) {
                val from = (msg.from?.firstOrNull() as? InternetAddress)?.address ?: ""
                if (from.equals(contactEmail, ignoreCase = true)) {
                    list.add(ChatMessage(from, msg.content.toString().trim(), false, msg.sentDate?.time ?: 0L))
                }
            }
            inbox.close(false)
            val sent = store.getFolder("Sent")
            if (sent.exists()) {
                sent.open(Folder.READ_ONLY)
                for (msg in sent.search(SubjectTerm(chatTag))) {
                    val to = (msg.allRecipients?.firstOrNull() as? InternetAddress)?.address ?: ""
                    if (to.equals(contactEmail, ignoreCase = true)) {
                        list.add(ChatMessage(myEmail, msg.content.toString().trim(), true, msg.sentDate?.time ?: 0L))
                    }
                }
                sent.close(false)
            }
            store.close()
        } catch (e: Exception) {}
        list.sortedBy { it.timestamp }
    }

    suspend fun getLatestIncomingMessage(): Pair<String, String>? = withContext(Dispatchers.IO) {
        try {
            val store = getImapStore()
            val inbox = store.getFolder("INBOX"); inbox.open(Folder.READ_ONLY)
            val latest = inbox.search(SubjectTerm(chatTag)).maxByOrNull { it.sentDate?.time ?: 0L }
            val res = if (latest != null) {
                val from = (latest.from?.firstOrNull() as? InternetAddress)?.address ?: ""
                Pair("${latest.sentDate?.time}_${from}", from)
            } else null
            inbox.close(false); store.close(); res
        } catch (e: Exception) { null }
    }

    private fun getImapStore(): Store {
        val props = Properties().apply {
            put("mail.store.protocol", "imaps"); put("mail.imaps.host", "imap.yandex.ru")
            put("mail.imaps.port", "993"); put("mail.imaps.ssl.enable", "true")
        }
        val store = Session.getInstance(props).getStore("imaps")
        store.connect("imap.yandex.ru", myEmail, appPassword)
        return store
    }
}