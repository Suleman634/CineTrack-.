package com.example.cinetrack

// ---- Release reminders: shared by the app, the alarm and the boot receivers ------------
data class ReleaseEvent(
    val title: String,
    val date: String,
    val description: String,
    val type: String
)

object ReleaseReminders {
    const val CHANNEL_ID = "release_reminders"
    const val PERMISSION_REQUEST = 7001
    private const val PREFS = "CineTrackReleaseCalendar"

    private fun prefs(context: android.content.Context) =
        context.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE)

    fun isEnabled(context: android.content.Context): Boolean =
        prefs(context).getBoolean("remindersEnabled", false)

    fun setEnabled(context: android.content.Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("remindersEnabled", enabled).apply()
    }

    fun lastRefresh(context: android.content.Context): Long =
        prefs(context).getLong("lastRefresh", 0L)

    fun load(context: android.content.Context): List<ReleaseEvent> {
        val list = mutableListOf<ReleaseEvent>()
        try {
            val array = org.json.JSONArray(prefs(context).getString("events", "[]") ?: "[]")
            for (i in 0 until array.length()) {
                val item = array.getJSONObject(i)
                list.add(
                    ReleaseEvent(
                        item.optString("title"),
                        item.optString("date"),
                        item.optString("description"),
                        item.optString("type")
                    )
                )
            }
        } catch (_: Exception) {
            list.clear()
        }
        return list
    }

    // Stores the events in the same place the calendar page reads them from.
    fun save(context: android.content.Context, events: List<ReleaseEvent>) {
        val array = org.json.JSONArray()
        for (event in events) {
            array.put(
                org.json.JSONObject().apply {
                    put("title", event.title)
                    put("date", event.date)
                    put("description", event.description)
                    put("type", event.type)
                }
            )
        }
        prefs(context).edit()
            .putString("events", array.toString())
            .putLong("lastRefresh", System.currentTimeMillis())
            .apply()
        schedule(context)
    }

    // Replaces every scheduled reminder with one per upcoming event, at 9:00 on release day.
    fun schedule(context: android.content.Context) {
        val alarmManager = context.getSystemService(android.content.Context.ALARM_SERVICE) as android.app.AlarmManager
        val prefs = prefs(context)
        val immutable = android.app.PendingIntent.FLAG_IMMUTABLE

        // Cancel what was scheduled before.
        val old = prefs.getStringSet("scheduledCodes", emptySet()) ?: emptySet()
        for (code in old) {
            val requestCode = code.toIntOrNull() ?: continue
            val pending = android.app.PendingIntent.getBroadcast(
                context,
                requestCode,
                android.content.Intent(context, ReleaseReminderReceiver::class.java),
                android.app.PendingIntent.FLAG_NO_CREATE or immutable
            )
            if (pending != null) {
                alarmManager.cancel(pending)
                pending.cancel()
            }
        }

        val newCodes = mutableSetOf<String>()

        if (isEnabled(context)) {
            val now = System.currentTimeMillis()
            var count = 0

            for (event in load(context).sortedBy { it.date }) {
                if (count >= 100) break

                val date = try {
                    java.time.LocalDate.parse(event.date)
                } catch (_: Exception) {
                    continue
                }
                val triggerAt = date.atTime(9, 0)
                    .atZone(java.time.ZoneId.systemDefault())
                    .toInstant()
                    .toEpochMilli()
                if (triggerAt <= now) continue

                val requestCode = (event.title + event.date + event.type).hashCode()
                val intent = android.content.Intent(context, ReleaseReminderReceiver::class.java).apply {
                    putExtra("title", event.title)
                    putExtra("type", event.type)
                    putExtra("description", event.description)
                }
                val pending = android.app.PendingIntent.getBroadcast(
                    context,
                    requestCode,
                    intent,
                    android.app.PendingIntent.FLAG_UPDATE_CURRENT or immutable
                )

                alarmManager.setAndAllowWhileIdle(android.app.AlarmManager.RTC_WAKEUP, triggerAt, pending)
                newCodes.add(requestCode.toString())
                count++
            }
        }

        prefs.edit().putStringSet("scheduledCodes", newCodes).apply()
    }

    fun notify(context: android.content.Context, title: String, type: String, body: String) {
        if (android.os.Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission("android.permission.POST_NOTIFICATIONS") !=
            android.content.pm.PackageManager.PERMISSION_GRANTED
        ) return

        val manager = context.getSystemService(android.content.Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            manager.createNotificationChannel(
                android.app.NotificationChannel(
                    CHANNEL_ID,
                    "Release reminders",
                    android.app.NotificationManager.IMPORTANCE_DEFAULT
                ).apply { description = "Movies and episodes that come out today" }
            )
        }

        val isTV = type.contains("TV", ignoreCase = true)
        val headline = if (isTV) "New episode out today" else "Out today"
        val text = if (isTV && body.isNotBlank()) "$headline: $body" else headline

        val launch = context.packageManager.getLaunchIntentForPackage(context.packageName)
        val tap = launch?.let {
            android.app.PendingIntent.getActivity(
                context,
                0,
                it,
                android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT
            )
        }

        val builder = android.app.Notification.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_cinetrack)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(android.app.Notification.BigTextStyle().bigText(text))
            .setColor(android.graphics.Color.rgb(212, 180, 131))
            .setAutoCancel(true)
        if (tap != null) builder.setContentIntent(tap)

        manager.notify((title + type + body).hashCode(), builder.build())
    }
}

class ReleaseReminderReceiver : android.content.BroadcastReceiver() {
    override fun onReceive(context: android.content.Context, intent: android.content.Intent) {
        val title = intent.getStringExtra("title") ?: return
        ReleaseReminders.notify(
            context,
            title,
            intent.getStringExtra("type") ?: "",
            intent.getStringExtra("description") ?: ""
        )
    }
}

// Alarms do not survive a restart or an app update, so schedule them again.
class ReleaseBootReceiver : android.content.BroadcastReceiver() {
    override fun onReceive(context: android.content.Context, intent: android.content.Intent) {
        ReleaseReminders.schedule(context)
    }
}
