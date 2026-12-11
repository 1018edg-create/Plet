package com.example.plet
import android.app.*
import android.content.*
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.*
import org.json.JSONArray

class MailCheckWorker(appContext: Context, workerParams: WorkerParameters) : CoroutineWorker(appContext, workerParams) {
    override suspend fun doWork(): Result {
        val prefs = applicationContext.getSharedPreferences("ProstoChatPrefs", Context.MODE_PRIVATE)
        val email = prefs.getString("email", null) ?: return Result.success()
        val pass = prefs.getString("pass", null) ?: return Result.success()
        val latest = YandexMailClient(email, pass).getLatestIncomingMessage() ?: return Result.success()
        val lastId = prefs.getString("lastNotifiedId", "")
        if (lastId.isNullOrEmpty()) {
            prefs.edit().putString("lastNotifiedId", latest.first).apply()
            return Result.success()
        }
        if (latest.first != lastId) {
            prefs.edit().putString("lastNotifiedId", latest.first).apply()
            val contacts = JSONArray(prefs.getString("contacts", "[]"))
            for (i in 0 until contacts.length()) {
                val obj = contacts.getJSONObject(i)
                if (obj.getString("email").equals(latest.second, ignoreCase = true)) {
                    showNotification(obj.getString("name"), latest.second)
                    break
                }
            }
        }
        return Result.success()
    }

    private fun showNotification(senderName: String, senderEmail: String) {
        val channelId = "plet_messages_channel"
        val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(channelId, "Новые письма Plet", NotificationManager.IMPORTANCE_HIGH)
            manager.createNotificationChannel(channel)
        }
        val intent = Intent(applicationContext, ChatActivity::class.java).apply {
            putExtra("contactName", senderName); putExtra("contactEmail", senderEmail)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(applicationContext, senderEmail.hashCode(), intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notif = NotificationCompat.Builder(applicationContext, channelId)
            .setSmallIcon(R.mipmap.ic_launcher).setContentTitle("Новое письмо в Plet")
            .setContentText("Вам написал(а): $senderName").setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_ALL).setAutoCancel(true).setContentIntent(pi).build()
        manager.notify(senderEmail.hashCode(), notif)
    }
}