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
   (context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancel(alarmId); return
  }
  if (action == ACTION_CONTINUE) {
   (context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancel(alarmId)
   context.startActivity(Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)); return
  }

  val wish = intent.getStringExtra("wish") ?: "Миний хүсэл"
  val prefs = context.getSharedPreferences("wishboard", Context.MODE_PRIVATE)
  val alarms = JSONArray(prefs.getString("alarms_json", "[]"))
  var saved: JSONObject? = null
  for (i in 0 until alarms.length()) {
   val item = alarms.optJSONObject(i)
   if (item?.optInt("id") == alarmId) { saved = item; break }
  }

  // Every wish receives its own set of 12 tailored gratitude lines. Show only 3 per reminder.
  val gratitudeLines = buildGratitudeSet(wish)
  val rotationKey = "gratitude_rotation_${wish.hashCode()}"
  val start = ((prefs.getInt(rotationKey, 0) % gratitudeLines.size) / 3) * 3
  val shown = (0..2).map { gratitudeLines[(start + it) % gratitudeLines.size] }
  prefs.edit().putInt(rotationKey, (start + 3) % gratitudeLines.size).apply()
  val affirmation = "Баярлалаа.\n" + wish.trim().trimEnd('.', '!', '?') +
   ".\n" + shown.joinToString("\n") { "$it Баярлалаа." } +
   "\nБаярлалаа, баярлалаа, баярлалаа."
  val imageUri = findWishImage(context, wish)
  val channel = "wish_alarm"
  val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
  if (Build.VERSION.SDK_INT >= 26) nm.createNotificationChannel(NotificationChannel(channel, "Хүслийн самбар", NotificationManager.IMPORTANCE_HIGH).apply {
   description = "Хүслийн зураг болон тухайн хүсэлд тохирсон баярлалаа үгс"
   lockscreenVisibility = Notification.VISIBILITY_PUBLIC
  })

  val full = Intent(context, AlarmActivity::class.java).putExtra("wish", wish)
   .putExtra("affirmation", affirmation).putExtra("imageUri", imageUri).putExtra("alarmId", alarmId)
   .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
  val fullPi = PendingIntent.getActivity(context, alarmId, full, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
  val dismissPi = PendingIntent.getBroadcast(context, alarmId + 200000,
   Intent(context, AlarmReceiver::class.java).setAction(ACTION_DISMISS).putExtra("alarmId", alarmId),
   PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
  val continuePi = PendingIntent.getBroadcast(context, alarmId + 400000,
   Intent(context, AlarmReceiver::class.java).setAction(ACTION_CONTINUE).putExtra("alarmId", alarmId),
   PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

  val builder = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(context, channel) else Notification.Builder(context)
  builder.setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
   .setContentTitle("Хүслийн самбар")
   .setContentText("Баярлалаа · ${wish.take(90)}")
   .setStyle(Notification.BigTextStyle().bigText(affirmation))
   .setCategory(Notification.CATEGORY_ALARM).setPriority(Notification.PRIORITY_MAX)
   .setVisibility(Notification.VISIBILITY_PUBLIC).setContentIntent(fullPi)
   .setFullScreenIntent(fullPi, true).setAutoCancel(true)
   .addAction(android.R.drawable.ic_menu_view, "ҮРГЭЛЖЛҮҮЛЭХ", continuePi)
   .addAction(android.R.drawable.ic_menu_close_clear_cancel, "УНТРААХ", dismissPi)

  if (!imageUri.isNullOrBlank()) try {
   context.contentResolver.openInputStream(Uri.parse(imageUri))?.use { input ->
    val bitmap = BitmapFactory.decodeStream(input)
    if (bitmap != null) builder.setStyle(Notification.BigPictureStyle().bigPicture(bitmap)
     .bigLargeIcon(null as android.graphics.Bitmap?).setSummaryText(shown.joinToString(" · ")))
   }
  } catch (_: Exception) { }
  nm.notify(alarmId, builder.build())

  // Buttons above dismiss/open only this notice; they do not change saved alarm settings.
  if (saved != null && saved.optBoolean("enabled", true)) {
   val repeat = saved.optJSONArray("repeatDays")
   if (repeat == null || repeat.length() == 0) {
    saved.put("enabled", false)
    for (i in 0 until alarms.length()) if (alarms.optJSONObject(i)?.optInt("id") == alarmId) { alarms.put(i, saved); break }
    prefs.edit().putString("alarms_json", alarms.toString()).apply()
   } else {
    val days = (0 until repeat.length()).map { repeat.optInt(it) }
    val calendar = Calendar.getInstance().apply {
     set(Calendar.HOUR_OF_DAY, saved.optInt("hour")); set(Calendar.MINUTE, saved.optInt("minute"))
     set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }
    for (offset in 1..7) {
     val test = (calendar.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, offset) }
     if (test.get(Calendar.DAY_OF_WEEK) in days) { calendar.timeInMillis = test.timeInMillis; break }
    }
    val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    val nextIntent = Intent(context, AlarmReceiver::class.java).putExtra("wish", wish).putExtra("alarmId", alarmId)
    val nextPi = PendingIntent.getBroadcast(context, alarmId, nextIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) return
    if (Build.VERSION.SDK_INT >= 23) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, calendar.timeInMillis, nextPi)
    else am.setExact(AlarmManager.RTC_WAKEUP, calendar.timeInMillis, nextPi)
   }
  }
 }

 private fun buildGratitudeSet(wish: String): List<String> {
  val clean = wish.trim().trimEnd('.', '!', '?')
   .replace(Regex("(?i)^баярлалаа[,.! ]*"), "")
   .replace(Regex("(?i)[,.! ]*баярлалаа$"), "")
  return listOf(
   "Энэ хүсэл минь биелж, амьдралд минь сайхан өөрчлөлт авчирсанд баярлалаа",
   "Зорьсон зүйлдээ хүрч, үр дүнг нь хүртэж байгаадаа баярлалаа",
   "Энэ сайхан боломж миний амьдралд бүрдсэнд баярлалаа",
   "Хүссэн зүйлээ бодит амьдрал дээрээ харж байгаадаа баярлалаа",
   "Өөрийн зорилгодоо хүрэх зам минь нээгдсэнд баярлалаа",
   "Надад хэрэгтэй боломж, дэмжлэгүүд учирч байгаад баярлалаа",
   "Хөдөлмөр, хичээл зүтгэлийнхээ үр шимийг хүртэж байгаадаа баярлалаа",
   "Сэтгэлдээ тээж явсан хүслээ биелүүлсэндээ баярлалаа",
   "Амьдралдаа хүссэн өөрчлөлтөө бүтээж чадсандаа баярлалаа",
   "Энэ амжилтаа тайван, баяртайгаар хүлээн авч байгаадаа баярлалаа",
   "Өдөр бүр зорилгодоо ойртож, итгэлтэй урагшилж байгаадаа баярлалаа",
   "Миний хүсэл биелсэн энэ мөчийг мэдэрч байгаадаа баярлалаа"
  ).map { line ->
   if (clean.isNotBlank()) "$line. $clean" else line
  }
 }

 private fun findWishImage(context: Context, title: String): String? {
  return try {
   val wishes = JSONArray(context.getSharedPreferences("wishboard", Context.MODE_PRIVATE).getString("wishes_json", "[]"))
   var result: String? = null
   for (i in 0 until wishes.length()) {
    val item = wishes.optJSONObject(i) ?: continue
    if (item.optString("title") == title) {
     val images = item.optJSONArray("imageUris")
     if (images != null && images.length() > 0) {
      result = images.optString(0).takeIf { it.isNotBlank() }
      break
     }
    }
   }
   result
  } catch (_: Exception) { null }
 }

 companion object {
  const val ACTION_DISMISS = "mn.husliinsambar.app.ACTION_DISMISS_WISH_NOTICE"
  const val ACTION_CONTINUE = "mn.husliinsambar.app.ACTION_CONTINUE_WISH_NOTICE"
 }
}
