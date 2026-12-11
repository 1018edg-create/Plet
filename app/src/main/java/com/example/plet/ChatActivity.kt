package com.example.plet
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.*
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.*
import java.text.SimpleDateFormat
import java.util.*

class ChatActivity : AppCompatActivity() {
    private lateinit var mailClient: YandexMailClient
    private lateinit var contactEmail: String
    private lateinit var messagesContainer: LinearLayout
    private lateinit var chatScrollView: ScrollView
    private var lastCount = -1

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_chat)
        val prefs = getSharedPreferences("ProstoChatPrefs", Context.MODE_PRIVATE)
        mailClient = YandexMailClient(prefs.getString("email", "") ?: "", prefs.getString("pass", "") ?: "")
        findViewById<TextView>(R.id.chatTitleText).text = intent.getStringExtra("contactName") ?: "Чат"
        contactEmail = intent.getStringExtra("contactEmail") ?: ""
        findViewById<Button>(R.id.backBtn).setOnClickListener { finish() }
        messagesContainer = findViewById(R.id.messagesContainer)
        chatScrollView = findViewById(R.id.chatScrollView)
        val input = findViewById<EditText>(R.id.messageInput)
        val sendBtn = findViewById<Button>(R.id.sendBtn)

        sendBtn.setOnClickListener {
            val txt = input.text.toString().trim(); if (txt.isEmpty()) return@setOnClickListener
            input.setText(""); sendBtn.isEnabled = false; sendBtn.text = "..."
            lifecycleScope.launch {
                val ok = mailClient.sendMessage(contactEmail, txt)
                sendBtn.isEnabled = true; sendBtn.text = "ОТПР."
                if (ok) refresh(true) else Toast.makeText(this@ChatActivity, "Не удалось отправить", Toast.LENGTH_SHORT).show()
            }
        }
        lifecycleScope.launch { while (isActive) { refresh(false); delay(4000) } }
    }

    private suspend fun refresh(force: Boolean) {
        val msgs = mailClient.loadMessagesWith(contactEmail)
        if (msgs.size != lastCount || force) {
            lastCount = msgs.size
            messagesContainer.removeAllViews()
            val fmt = SimpleDateFormat("HH:mm", Locale.getDefault())
            for (m in msgs) {
                val wrap = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = if (m.isMine) Gravity.END else Gravity.START; setPadding(0, 8, 0, 8) }
                val bg = GradientDrawable().apply { setColor(if (m.isMine) Color.parseColor("#DCEBFA") else Color.WHITE); setStroke(4, Color.parseColor("#1D1E3A")); cornerRadius = 24f }
                val bub = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; background = bg; setPadding(28, 20, 28, 16) }
                bub.addView(TextView(this).apply { text = m.text; textSize = 22f; setTextColor(Color.parseColor("#1D1E3A")) })
                bub.addView(TextView(this).apply { text = if (m.timestamp > 0) fmt.format(Date(m.timestamp)) else ""; textSize = 14f; setTextColor(Color.parseColor("#2878C8")); gravity = Gravity.END })
                wrap.addView(bub); messagesContainer.addView(wrap)
            }
            chatScrollView.post { chatScrollView.fullScroll(View.FOCUS_DOWN) }
        }
    }
}