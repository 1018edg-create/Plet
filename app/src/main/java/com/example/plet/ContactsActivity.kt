package com.example.plet
import android.Manifest
import android.app.AlertDialog
import android.content.*
import android.content.pm.PackageManager
import android.graphics.*
import android.os.*
import android.view.Gravity
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.work.*
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.google.zxing.*
import com.google.zxing.qrcode.QRCodeWriter
import org.json.*
import java.util.concurrent.TimeUnit

class ContactsActivity : AppCompatActivity() {
    private lateinit var contactsContainer: LinearLayout
    private lateinit var myEmail: String

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_contacts)
        val prefs = getSharedPreferences("ProstoChatPrefs", Context.MODE_PRIVATE)
        myEmail = prefs.getString("email", "") ?: ""
        contactsContainer = findViewById(R.id.contactsContainer)
        findViewById<Button>(R.id.myQrBtn).setOnClickListener { showMyQrDialog() }
        findViewById<Button>(R.id.addContactBtn).setOnClickListener { showAddContactDialog() }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 101)
        }
        val work = PeriodicWorkRequestBuilder<MailCheckWorker>(15, TimeUnit.MINUTES).build()
        WorkManager.getInstance(this).enqueueUniquePeriodicWork("PletMailCheck", ExistingPeriodicWorkPolicy.KEEP, work)
        renderContacts()
    }

    private fun showMyQrDialog() {
        val bm = generateQrCode(myEmail, 650)
        val layout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setPadding(32, 32, 32, 32) }
        layout.addView(ImageView(this).apply { setImageBitmap(bm) })
        layout.addView(TextView(this).apply { text = "Ваша почта:\n$myEmail"; textSize = 20f; gravity = Gravity.CENTER; setTextColor(Color.parseColor("#1D1E3A")); setPadding(0, 24, 0, 0) })
        AlertDialog.Builder(this).setTitle("Покажите этот код собеседнику").setView(layout).setPositiveButton("Закрыть", null).show()
    }

    private fun showAddContactDialog(prefilled: String = "") {
        val layout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(32, 24, 32, 16) }
        val scanBtn = Button(this).apply { text = "📷 Сканировать QR-код"; textSize = 18f; setBackgroundColor(Color.parseColor("#DCEBFA")); setTextColor(Color.parseColor("#1D1E3A")) }
        val nameInput = EditText(this).apply { hint = "Имя (например: Сын Саша)"; textSize = 20f }
        val emailInput = EditText(this).apply { hint = "Почта (например: sasha@yandex.ru)"; textSize = 20f; setText(prefilled) }
        layout.addView(scanBtn); layout.addView(nameInput); layout.addView(emailInput)
        val dlg = AlertDialog.Builder(this).setTitle("Новый собеседник").setView(layout)
            .setPositiveButton("Сохранить") { _, _ ->
                val n = nameInput.text.toString().trim(); val e = emailInput.text.toString().trim()
                if (n.isNotEmpty() && e.isNotEmpty()) {
                    val prefs = getSharedPreferences("ProstoChatPrefs", Context.MODE_PRIVATE)
                    val arr = JSONArray(prefs.getString("contacts", "[]"))
                    arr.put(JSONObject().apply { put("name", n); put("email", e) })
                    prefs.edit().putString("contacts", arr.toString()).apply()
                    renderContacts()
                }
            }.setNegativeButton("Отмена", null).create()
        scanBtn.setOnClickListener {
            dlg.dismiss()
            GmsBarcodeScanning.getClient(this).startScan().addOnSuccessListener { b ->
                val v = b.rawValue ?: ""; if (v.contains("@")) showAddContactDialog(v)
            }
        }
        dlg.show()
    }

    private fun renderContacts() {
        contactsContainer.removeAllViews()
        val prefs = getSharedPreferences("ProstoChatPrefs", Context.MODE_PRIVATE)
        val arr = JSONArray(prefs.getString("contacts", "[]"))
        if (arr.length() == 0) {
            contactsContainer.addView(TextView(this).apply {
                text = "Пока нет собеседников.\nНажмите «+ Добавить» внизу экрана."; textSize = 22f
                setTextColor(Color.parseColor("#1D1E3A")); gravity = Gravity.CENTER; setPadding(16, 64, 16, 16)
            }); return
        }
        contactsContainer.addView(TextView(this).apply {
            text = "Нажмите на имя, чтобы написать. Удерживайте, чтобы удалить."; textSize = 15f
            setTextColor(Color.parseColor("#2878C8")); setPadding(4, 0, 4, 12)
        })
        for (i in 0 until arr.length()) {
            val item = arr.getJSONObject(i)
            val name = item.getString("name"); val email = item.getString("email")
            contactsContainer.addView(Button(this).apply {
                text = "✉️  $name"; textSize = 24f; isAllCaps = false; gravity = Gravity.START or Gravity.CENTER_VERTICAL
                setPadding(36, 36, 36, 36); setBackgroundResource(R.drawable.bg_envelope_card); setTextColor(Color.parseColor("#1D1E3A"))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { setMargins(0, 0, 0, 20) }
                setOnClickListener {
                    startActivity(Intent(this@ContactsActivity, ChatActivity::class.java).apply { putExtra("contactName", name); putExtra("contactEmail", email) })
                }
                setOnLongClickListener {
                    AlertDialog.Builder(this@ContactsActivity).setTitle("Удалить собеседника?").setMessage("Убрать «$name» из списка?")
                        .setPositiveButton("Да, удалить") { _, _ ->
                            val newArr = JSONArray(); for (j in 0 until arr.length()) if (j != i) newArr.put(arr.getJSONObject(j))
                            prefs.edit().putString("contacts", newArr.toString()).apply(); renderContacts()
                        }.setNegativeButton("Отмена", null).show(); true
                }
            })
        }
    }

    private fun generateQrCode(text: String, size: Int): Bitmap {
        val m = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, size, size)
        val bm = Bitmap.createBitmap(size, size, Bitmap.Config.RGB_565)
        for (x in 0 until size) for (y in 0 until size) bm.setPixel(x, y, if (m[x, y]) Color.parseColor("#1D1E3A") else Color.WHITE)
        return bm
    }
}