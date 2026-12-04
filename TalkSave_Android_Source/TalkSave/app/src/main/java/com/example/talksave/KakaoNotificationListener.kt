package com.example.talksave

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.os.Bundle
import android.net.Uri
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class KakaoNotificationListener : NotificationListenerService() {
    private val prefs by lazy { getSharedPreferences("talksave", MODE_PRIVATE) }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        // Package filter: do not collect notifications from unrelated apps.
        if (sbn.packageName != "com.kakao.talk") return
        val n = sbn.notification ?: return
        val extras = n.extras ?: Bundle()
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
            ?: extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val category = when {
            extras.getParcelableArray(Notification.EXTRA_MESSAGES) != null -> "메시지/첨부 알림"
            n.category == Notification.CATEGORY_MESSAGE -> "메시지"
            else -> "알림"
        }
        if (title.isBlank() && text.isBlank()) return

        val record = JSONObject().apply {
            put("id", "${sbn.postTime}-${sbn.id}")
            put("sender", title)
            put("text", text)
            put("type", category)
            put("time", SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.KOREA).format(Date(sbn.postTime)))
            put("mediaStatus", "알림에서 원본 미디어 URI 확인 불가")
            put("package", sbn.packageName)
        }
        synchronized(this) {
            val arr = try { JSONArray(prefs.getString("records", "[]")) } catch (_: Exception) { JSONArray() }
            arr.put(record)
            // Keep the most recent 3000 entries.
            val trimmed = JSONArray()
            val start = (arr.length() - 3000).coerceAtLeast(0)
            for (i in start until arr.length()) trimmed.put(arr.get(i))
            prefs.edit().putString("records", trimmed.toString()).apply()
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        // Removal of a notification does not prove that a KakaoTalk message was deleted.
        // Existing captured notification content remains stored.
    }
}
