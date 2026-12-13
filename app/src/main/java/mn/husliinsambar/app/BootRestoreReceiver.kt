package mn.husliinsambar.app

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import org.json.JSONArray
import java.util.Calendar

class BootRestoreReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED && intent.action != AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED) return
        val prefs = context.getSharedPreferences("wishboard", Context.MODE_PRIVATE)
        val alarms = JSONArray(prefs.getString("alarms_json", "[]"))
        val manager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        for (i in 0 until alarms.length()) {
            val item = alarms.optJSONObject(i) ?: continue
            if (!item.optBoolean("enabled", true)) continue
            val id = item.optInt("id")
            val wish = item.optString("wish", "Миний хүсэл")
            val gratitude = item.optString("gratitude", "")
            val alarmIntent = Intent(context, AlarmReceiver::class.java).putExtra("wish", wish).putExtra("gratitude", gratitude).putExtra("alarmId", id)
            val pending = PendingIntent.getBroadcast(context, id, alarmIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            if (Build.VERSION.SDK_INT >= 31 && !manager.canScheduleExactAlarms()) continue
            val repeat = item.optJSONArray("repeatDays")
            val days = (0 until (repeat?.length() ?: 0)).mapNotNull { j -> repeat?.optInt(j) }
            val calendar = AlarmSchedule.next(Calendar.getInstance(), item.optInt("hour"), item.optInt("minute"), days, item.optBoolean("hourly", false))
            if (Build.VERSION.SDK_INT >= 23) manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, calendar.timeInMillis, pending)
            else manager.setExact(AlarmManager.RTC_WAKEUP, calendar.timeInMillis, pending)
        }
    }
}
