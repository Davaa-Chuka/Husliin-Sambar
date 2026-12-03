package mn.husliinsambar.app

import android.app.*
import android.content.*
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar

class AlarmReceiver : BroadcastReceiver() {
 override fun onReceive(context: Context, intent: Intent) {
  val action = intent.action
  val alarmId = intent.getIntExtra("alarmId", 0)
  if (action == ACTION_DISMISS) {
   (context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancel(alarmId)
   return
  }
  if (action == ACTION_CONTINUE) {
   (context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancel(alarmId)
   val open = Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
   context.startActivity(open)
   return
  }

  val wish = intent.getStringExtra("wish") ?: "Миний хүсэл"
  val prefs = context.getSharedPreferences("wishboard", Context.MODE_PRIVATE)
  val alarms = JSONArray(prefs.getString("alarms_json", "[]"))
  var saved: JSONObject? = null
  for (i in 0 until alarms.length()) {
   val item = alarms.optJSONObject(i)
   if (item?.optInt("id") == alarmId) { saved = item; break }
  }

  val imageUri = findWishImage(context, wish)
  val affirmation = formatAffirmation(wish)
  val channel = "wish_alarm"
  val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
  if (Build.VERSION.SDK_INT >= 26) {
   nm.createNotificationChannel(NotificationChannel(channel, "Хүслийн самбар", NotificationManager.IMPORTANCE_HIGH).apply {
    description = "Хүслийн зураг болон баярлалаа гэсэн үгтэй сануулга"
    lockscreenVisibility = Notification.VISIBILITY_PUBLIC
   })
  }

  val full = Intent(context, AlarmActivity::class.java)
   .putExtra("wish", wish)
   .putExtra("affirmation", affirmation)
   .putExtra("imageUri", imageUri)
   .putExtra("alarmId", alarmId)
   .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
  val fullPi = PendingIntent.getActivity(context, alarmId, full, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

  val dismissIntent = Intent(context, AlarmReceiver::class.java).setAction(ACTION_DISMISS).putExtra("alarmId", alarmId)
  val dismissPi = PendingIntent.getBroadcast(context, alarmId + 200000, dismissIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
  val continueIntent = Intent(context, AlarmReceiver::class.java).setAction(ACTION_CONTINUE).putExtra("alarmId", alarmId)
  val continuePi = PendingIntent.getBroadcast(context, alarmId + 400000, continueIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

  val builder = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(context, channel) else Notification.Builder(context)
  builder.setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
   .setContentTitle("Хүслийн самбар · Хүсэл биеллээ")
   .setContentText(affirmation)
   .setStyle(Notification.BigTextStyle().bigText(affirmation))
   .setCategory(Notification.CATEGORY_ALARM)
   .setPriority(Notification.PRIORITY_MAX)
   .setVisibility(Notification.VISIBILITY_PUBLIC)
   .setContentIntent(fullPi)
   .setFullScreenIntent(fullPi, true)
   .setAutoCancel(true)
   .addAction(android.R.drawable.ic_menu_view, "ҮРГЭЛЖЛҮҮЛЭХ", continuePi)
   .addAction(android.R.drawable.ic_menu_close_clear_cancel, "УНТРААХ", dismissPi)

  if (!imageUri.isNullOrBlank()) {
   try {
    context.contentResolver.openInputStream(Uri.parse(imageUri))?.use { input ->
     val bitmap = BitmapFactory.decodeStream(input)
     if (bitmap != null) builder.setStyle(Notification.BigPictureStyle().bigPicture(bitmap).bigLargeIcon(null as android.graphics.Bitmap?).setSummaryText(affirmation))
    }
   } catch (_: Exception) { }
  }
  nm.notify(alarmId, builder.build())

  // The user's two notification buttons only affect this notification. The saved alarm schedule is untouched.
  if (saved != null && saved.optBoolean("enabled", true)) {
   val repeat = saved.optJSONArray("repeatDays")
   if (repeat == null || repeat.length() == 0) {
    saved.put("enabled", false)
    for (i in 0 until alarms.length()) {
     if (alarms.optJSONObject(i)?.optInt("id") == alarmId) { alarms.put(i, saved); break }
    }
    prefs.edit().putString("alarms_json", alarms.toString()).apply()
   } else {
    val days = (0 until repeat.length()).map { repeat.optInt(it) }
    val calendar = Calendar.getInstance().apply {
     set(Calendar.HOUR_OF_DAY, saved.optInt("hour"))
     set(Calendar.MINUTE, saved.optInt("minute"))
     set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }
    for (offset in 1..7) {
     val test = (calendar.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, offset) }
     if (test.get(Calendar.DAY_OF_WEEK) in days) { calendar.timeInMillis = test.timeInMillis; break }
    }
    val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    val nextIntent = Intent(context, AlarmReceiver::class.java)
     .putExtra("wish", wish).putExtra("alarmId", alarmId)
    val nextPi = PendingIntent.getBroadcast(context, alarmId, nextIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) return
    if (Build.VERSION.SDK_INT >= 23) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, calendar.timeInMillis, nextPi)
    else am.setExact(AlarmManager.RTC_WAKEUP, calendar.timeInMillis, nextPi)
   }
  }
 }

 private fun findWishImage(context: Context, title: String): String? {
  return try {
   val wishes = JSONArray(context.getSharedPreferences("wishboard", Context.MODE_PRIVATE).getString("wishes_json", "[]"))
   for (i in 0 until wishes.length()) {
    val item = wishes.optJSONObject(i) ?: continue
    if (item.optString("title") == title) {
     val images = item.optJSONArray("imageUris")
     if (images != null && images.length() > 0) return images.optString(0).takeIf { it.isNotBlank() }
    }
   }
   null
  } catch (_: Exception) { null }
 }

 private fun formatAffirmation(raw: String): String {
  val wish = raw.trim()
   .replace(Regex("(?i)\\s*баярлалаа[!.…]*\\s*$"), "")
   .trim().trimEnd('.', '!', '?')
  return "Баярлалаа. $wish. Баярлалаа, баярлалаа, баярлалаа."
 }

 companion object {
  const val ACTION_DISMISS = "mn.husliinsambar.app.ACTION_DISMISS_WISH_NOTICE"
  const val ACTION_CONTINUE = "mn.husliinsambar.app.ACTION_CONTINUE_WISH_NOTICE"
 }
}
