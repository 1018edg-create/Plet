package com.example.plet
import android.content.*
import android.os.Bundle
import android.view.View
import android.webkit.*
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("ProstoChatPrefs", Context.MODE_PRIVATE)
        if (!prefs.getString("email", null).isNullOrEmpty() && !prefs.getString("pass", null).isNullOrEmpty()) {
            startActivity(Intent(this, ContactsActivity::class.java)); finish(); return
        }
        setContentView(R.layout.activity_main)
        val welcomeLayout = findViewById<ScrollView>(R.id.welcomeLayout)
        val setupLayout = findViewById<LinearLayout>(R.id.setupLayout)
        val webViewLayout = findViewById<LinearLayout>(R.id.webViewLayout)
        val emailInput = findViewById<EditText>(R.id.emailInput)
        val passwordInput = findViewById<EditText>(R.id.passwordInput)
        val loginBtn = findViewById<Button>(R.id.loginBtn)
        val yandexWebView = findViewById<WebView>(R.id.yandexWebView)

        findViewById<Button>(R.id.startSetupBtn).setOnClickListener { welcomeLayout.visibility = View.GONE; setupLayout.visibility = View.VISIBLE }
        findViewById<Button>(R.id.showHelpBtn).setOnClickListener { setupLayout.visibility = View.GONE; welcomeLayout.visibility = View.VISIBLE }

        yandexWebView.settings.javaScriptEnabled = true
        yandexWebView.settings.domStorageEnabled = true
        yandexWebView.webViewClient = WebViewClient()

        findViewById<Button>(R.id.openYandexBtn).setOnClickListener {
            setupLayout.visibility = View.GONE; webViewLayout.visibility = View.VISIBLE
            yandexWebView.loadUrl("https://id.yandex.ru/security/app-passwords")
        }
        findViewById<Button>(R.id.doneWebBtn).setOnClickListener {
            webViewLayout.visibility = View.GONE; setupLayout.visibility = View.VISIBLE; pasteFromClipboard(passwordInput)
        }
        findViewById<Button>(R.id.pasteBtn).setOnClickListener { pasteFromClipboard(passwordInput) }

        loginBtn.setOnClickListener {
            val email = emailInput.text.toString().trim()
            val pass = passwordInput.text.toString().trim()
            if (email.isEmpty() || pass.isEmpty()) {
                Toast.makeText(this, "Напишите почту и вставьте код", Toast.LENGTH_LONG).show(); return@setOnClickListener
            }
            loginBtn.isEnabled = false; loginBtn.text = "ПРОВЕРЯЕМ..."
            lifecycleScope.launch {
                if (YandexMailClient(email, pass).checkConnection()) {
                    prefs.edit().putString("email", email).putString("pass", pass).apply()
                    startActivity(Intent(this@MainActivity, ContactsActivity::class.java)); finish()
                } else {
                    loginBtn.isEnabled = true; loginBtn.text = "ВОЙТИ В PLET"
                    Toast.makeText(this@MainActivity, "Не подошло. Проверьте почту и скопированный код", Toast.LENGTH_LONG).show()
                }
            }
        }
    }
    private fun pasteFromClipboard(target: EditText) {
        val cb = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val txt = cb.primaryClip?.getItemAt(0)?.text?.toString()
        if (!txt.isNullOrEmpty()) { target.setText(txt.trim()); Toast.makeText(this, "Код вставлен!", Toast.LENGTH_SHORT).show() }
    }
}