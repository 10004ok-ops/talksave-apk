package com.example.talksave

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import org.json.JSONArray

class MainActivity : Activity() {
    private lateinit var web: WebView
    private val prefs by lazy { getSharedPreferences("talksave", MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        web = WebView(this)
        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true
        web.webViewClient = WebViewClient()
        web.webChromeClient = WebChromeClient()
        web.addJavascriptInterface(Bridge(), "TalkSave")
        setContentView(web)
        web.loadUrl("file:///android_asset/index.html")
    }

    inner class Bridge {
        @JavascriptInterface fun getRecords(): String =
            prefs.getString("records", "[]") ?: "[]"

        @JavascriptInterface fun openNotificationSettings() {
            runOnUiThread {
                startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            }
        }

        @JavascriptInterface fun chooseArchiveFolder() {
            runOnUiThread {
                val intent = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE)
                startActivityForResult(intent, 4102)
            }
        }

        @JavascriptInterface fun exportBackup(): String {
            // User-triggered JSON backup is saved to app-specific Documents.
            return try {
                val dir = getExternalFilesDir(android.os.Environment.DIRECTORY_DOCUMENTS)
                    ?: filesDir
                val out = java.io.File(dir, "talksave-backup-${System.currentTimeMillis()}.json")
                out.writeText(getRecords(), Charsets.UTF_8)
                "저장 완료: ${out.absolutePath}"
            } catch (e: Exception) {
                "백업 실패: ${e.message}"
            }
        }

        @JavascriptInterface fun getStatus(): String {
            val enabled = android.provider.Settings.Secure.getString(
                contentResolver, "enabled_notification_listeners"
            )?.contains(packageName) == true
            return if (enabled) "알림 접근 허용됨" else "알림 접근 권한 필요"
        }

        @JavascriptInterface fun toast(message: String) {
            runOnUiThread { Toast.makeText(this@MainActivity, message, Toast.LENGTH_LONG).show() }
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 4102 && resultCode == RESULT_OK && data?.data != null) {
            val uri: Uri = data.data!!
            contentResolver.takePersistableUriPermission(
                uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
            prefs.edit().putString("archive_tree", uri.toString()).apply()
            web.evaluateJavascript("folderSelected()", null)
        }
    }
}
