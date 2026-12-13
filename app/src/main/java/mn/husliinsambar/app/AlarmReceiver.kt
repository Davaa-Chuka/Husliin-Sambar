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

  val prefs = context.getSharedPreferences("wishboard", Context.MODE_PRIVATE)
  val alarms = JSONArray(prefs.getString("alarms_json", "[]"))
  var saved: JSONObject? = null
  for (i in 0 until alarms.length()) {
   val item = alarms.optJSONObject(i)
   if (item?.optInt("id") == alarmId) { saved = item; break }
  }

  // The saved alarm can be updated by the wish editor after its PendingIntent was scheduled.
  val isTest = action == ACTION_TEST && alarmId == TEST_ALARM_ID
  // Deleted alarms and stale broadcasts must not produce notifications.
  if (!isTest && (saved == null || !saved.optBoolean("enabled", true))) return
  val wish = saved?.optString("wish")?.takeIf { it.isNotBlank() }
   ?: intent.getStringExtra("wish") ?: "Миний хүсэл"
  // An explicitly emptied saved gratitude must not resurrect stale PendingIntent text.
  val customGratitude = if (isTest) "Энэ бол нэг удаагийн туршилтын мэдэгдэл."
   else if (saved != null) saved.optString("gratitude").trim()
   else intent.getStringExtra("gratitude")?.trim().orEmpty()
  val affirmation = if (customGratitude.isNotBlank()) {
   "Баярлалаа.\n" + wish.trim().trimEnd('.', '!', '?') +
    ".\n" + customGratitude + "\nБаярлалаа, баярлалаа, баярлалаа."
  } else {
   val gratitudeLines = buildGratitudeSet(wish)
   val rotationKey = "gratitude_rotation_${wish.hashCode()}"
   val start = ((prefs.getInt(rotationKey, 0) % gratitudeLines.size) / 3) * 3
   val shown = (0..2).map { gratitudeLines[(start + it) % gratitudeLines.size] }
   prefs.edit().putInt(rotationKey, (start + 3) % gratitudeLines.size).apply()
   "Баярлалаа.\n" + wish.trim().trimEnd('.', '!', '?') +
    ".\n" + shown.joinToString("\n") { "$it Баярлалаа." } +
    "\nБаярлалаа, баярлалаа, баярлалаа."
  }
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
   .setContentTitle(if (isTest) "Хүслийн самбар • Туршилт" else "Хүслийн самбар")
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
     .bigLargeIcon(null as android.graphics.Bitmap?).setSummaryText(affirmation.take(200)))
   }
  } catch (_: Exception) { }
  // A denied notification permission must not stop repeating alarms from being rescheduled.
  try { nm.notify(alarmId, builder.build()) } catch (_: SecurityException) { }

  // Buttons above dismiss/open only this notice; they do not change saved alarm settings.
  if (!isTest && saved != null && saved.optBoolean("enabled", true)) {
   val repeat = saved.optJSONArray("repeatDays")
   val hourly = saved.optBoolean("hourly", false)
   if (!hourly && (repeat == null || repeat.length() == 0)) {
    saved.put("enabled", false)
    for (i in 0 until alarms.length()) if (alarms.optJSONObject(i)?.optInt("id") == alarmId) { alarms.put(i, saved); break }
    prefs.edit().putString("alarms_json", alarms.toString()).apply()
   } else {
    val days = (0 until (repeat?.length() ?: 0)).mapNotNull { repeat?.optInt(it) }
    val calendar = AlarmSchedule.next(Calendar.getInstance(), saved.optInt("hour"), saved.optInt("minute"), days, hourly)
    val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    val nextIntent = Intent(context, AlarmReceiver::class.java).putExtra("wish", wish)
     .putExtra("gratitude", saved.optString("gratitude")).putExtra("alarmId", alarmId)
    val nextPi = PendingIntent.getBroadcast(context, alarmId, nextIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) return
    if (Build.VERSION.SDK_INT >= 23) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, calendar.timeInMillis, nextPi)
    else am.setExact(AlarmManager.RTC_WAKEUP, calendar.timeInMillis, nextPi)
   }
  }
 }

 private fun buildGratitudeSet(wish: String): List<String> {
  val title = wish.lowercase()
  val lines = when {
   "iphone" in title -> listOf(
    "Хайртай хүндээ баяр баясгалан бэлэглэх боломжтой байгаадаа талархаж байна",
    "Гэр бүлийнхээ хүслийг сонсож, биелүүлэхийг хичээж байгаадаа баярлалаа",
    "Хамтдаа сайхан дурсамж бүтээж байгаадаа баяртай байна",
    "Бэлгээ сэтгэлээсээ сонгох боломжтой байгаадаа талархаж байна",
    "Хань минь инээмсэглэх мөчүүд олширч байгаад баярлалаа",
    "Гэр бүлийнхээ баяр баясгаланд хувь нэмэр оруулж байгаадаа талархаж байна",
    "Хайр халамжаа үйлдлээрээ илэрхийлж байгаадаа баярлалаа",
    "Бидний хамтын амьдралд сайхан мөчүүд нэмэгдэж байгаад баяртай байна",
    "Бэлэг өгөхөөс илүү хамтдаа өнгөрүүлэх цаг үнэ цэнтэйг санаж байгаадаа баярлалаа",
    "Гэр бүлийнхээ хэрэгцээг анхаарч чаддагтаа талархаж байна",
    "Хайртай хүмүүсээ баярлуулах сэтгэл, боломж байгаад баярлалаа",
    "Өдөр тутмын жижиг баяр баясгаланг анзаарч байгаадаа талархаж байна"
   )
   "pocket option" in title -> listOf(
    "Арилжааны шийдвэрээ тайван, дүрмийн дагуу гаргахыг хичээж байгаадаа баярлалаа",
    "Алдаж болох хэмжээгээ урьдчилан тогтоож байгаадаа талархаж байна",
    "Зээлсэн мөнгөөр эрсдэл хийхгүй байх зарчим баримталж байгаадаа баярлалаа",
    "Ашиг хөөхөөс илүү эрсдэлээ хянахыг сурч байгаадаа талархаж байна",
    "Арилжааны тэмдэглэл хөтөлж, алдаанаасаа суралцах боломжтой байгаадаа баярлалаа",
    "Зогсох дүрмээ мөрдөх сахилга батдаа анхаарч байгаадаа талархаж байна",
    "Бодит үр дүнг баримтаар үнэлж байгаадаа баярлалаа",
    "Яаралгүй судалж, мэдлэгээ нэмэгдүүлж байгаадаа талархаж байна",
    "Нэг арилжаагаар бүхнийг шийдэхгүй гэдгээ санаж байгаадаа баярлалаа",
    "Санхүүгийн зорилгоо бусад хэрэгцээнээс тусад нь төлөвлөж байгаадаа талархаж байна",
    "Сэтгэл хөдлөлөөр бус төлөвлөгөөгөөр ажиллахыг зорьж байгаадаа баярлалаа",
    "Өөрийн хязгаарыг хүндэтгэж, аюулгүй байдлаа нэн тэргүүнд тавьж байгаадаа талархаж байна"
   )
   "binance" in title || "usdt" in title -> listOf(
    "Хөрөнгийн зорилгоо тодорхой төлөвлөж байгаадаа баярлалаа",
    "Дансны аюулгүй байдлаа анхаарч байгаадаа талархаж байна",
    "Эрсдэлийг ойлгож, шийдвэрээ судалгаанд тулгуурлуулахыг хичээж байгаадаа баярлалаа",
    "Хуримтлал болон хөрөнгө оруулалтаа ялгаж төлөвлөж байгаадаа талархаж байна",
    "Нууц үг, хамгаалалтын тохиргоогоо хариуцлагатай хадгалж байгаадаа баярлалаа",
    "Зах зээлийн хэлбэлзэлд тайван хандахыг санаж байгаадаа талархаж байна",
    "Боломжоо бодитоор үнэлж байгаадаа баярлалаа",
    "Алдаж болох хэмжээнээс илүү эрсдэл гаргахгүй байхыг зорьж байгаадаа талархаж байна",
    "Санхүүгийн мэдлэгээ тогтмол нэмэгдүүлж байгаадаа баярлалаа",
    "Урт хугацааны зорилгоо өдөр тутмын шийдвэртэйгээ холбож байгаадаа талархаж байна",
    "Хөрөнгийн бүртгэлээ нягталж хэвшиж байгаадаа баярлалаа",
    "Тэвчээртэй, хариуцлагатай байхыг сонгож байгаадаа талархаж байна"
   )
   "машин" in title || "төлбөр" in title && "эхнэр" in title -> listOf(
    "Гэр бүлийнхээ хэрэгцээнд нийцсэн шийдвэр гаргахыг хичээж байгаадаа баярлалаа",
    "Тээврийн хэрэгслийн төлбөр, бичиг баримтаа цэгцэлж байгаадаа талархаж байна",
    "Хамтын өмч хөрөнгөө хариуцлагатай зохицуулж байгаадаа баярлалаа",
    "Замд гарахдаа аюулгүй байдлаа анхаарч байгаадаа талархаж байна",
    "Гэр бүлийнхээ өдөр тутмын амьдралыг хөнгөвчлөх боломжтой байгаадаа баярлалаа",
    "Санхүүгийн үүргээ төлөвлөгөөтэй биелүүлэхийг зорьж байгаадаа талархаж байна",
    "Шаардлагатай бичиг баримтаа нягталж байгаадаа баярлалаа",
    "Хамтын шийдвэрээ ярилцаж гаргаж байгаадаа талархаж байна",
    "Эд хөрөнгөө гамтай, хариуцлагатай ашиглаж байгаадаа баярлалаа",
    "Гэр бүлийнхээ ая тухыг нэмэгдүүлэхийг хичээж байгаадаа талархаж байна",
    "Өдөр тутмын зорилгодоо нэг алхмаар ойртож байгаадаа баярлалаа",
    "Боломжоо тооцож, яаруу шийдвэрээс зайлсхийж байгаадаа талархаж байна"
   )
   "бөндөөлийн" in title || "payon" in title || "зээл" in title -> listOf(
    "Өр төлбөрөө цэгцлэх зорилго тавьж байгаадаа баярлалаа",
    "Төлбөрийн үлдэгдлээ тодруулж, бодит мэдээлэлд тулгуурлаж байгаадаа талархаж байна",
    "Санхүүгийн амлалтаа хариуцлагатай биелүүлэхийг зорьж байгаадаа баярлалаа",
    "Төлөлтийн баримтаа хадгалж, бүртгэлээ нягталж байгаадаа талархаж байна",
    "Зардлаа төлөвлөж, төлбөрөө дараалалтай зохицуулж байгаадаа баярлалаа",
    "Өр төлбөрөөс ангид тайван амьдрах зорилгынхоо төлөө ажиллаж байгаадаа талархаж байна",
    "Хэцүү асуудлыг алхам алхмаар шийдэх тэвчээртэй байгаадаа баярлалаа",
    "Санхүүгийн сахилга батаа сайжруулж байгаадаа талархаж байна",
    "Шаардлагатай үедээ тусламж, зөвлөгөө авч чаддагтаа баярлалаа",
    "Өөрийн боломжид тохирсон төлөвлөгөө гаргаж байгаадаа талархаж байна",
    "Ирээдүйн зардлаа урьдчилан тооцож байгаадаа баярлалаа",
    "Санхүүгийн тайван байдлаа бүтээхийн төлөө хичээж байгаадаа талархаж байна"
   )
   "48,234,000" in title || "банк" in title -> listOf(
    "Хуримтлал үүсгэх зорилгоо тууштай санаж байгаадаа баярлалаа",
    "Орлого, зарлагаа хянаж суралцаж байгаадаа талархаж байна",
    "Санхүүгийн нөөцөө хамгаалахыг чухалчилж байгаадаа баярлалаа",
    "Мөнгөнийхөө зарцуулалтыг ухамсартай сонгож байгаадаа талархаж байна",
    "Тогтмол хуримтлалын дадал бий болгохыг зорьж байгаадаа баярлалаа",
    "Гэнэтийн хэрэгцээнд зориулсан нөөцөө бодолцож байгаадаа талархаж байна",
    "Санхүүгийн зорилгоо хэмжиж, ахицаа шалгаж байгаадаа баярлалаа",
    "Боломждоо тохируулан төлөвлөж байгаадаа талархаж байна",
    "Хуримтлалынхаа аюулгүй байдлыг анхаарч байгаадаа баярлалаа",
    "Хэрэгцээ ба хүслээ ялгаж суралцаж байгаадаа талархаж байна",
    "Ирээдүйнхээ төлөө өнөөдөр зөв сонголт хийхийг хичээж байгаадаа баярлалаа",
    "Санхүүгийн тогтвортой байдлаа алхам алхмаар бүтээж байгаадаа талархаж байна"
   )
   else -> listOf(
    "Энэ хүсэл минь амьдралд минь утга учиртай өөрчлөлт авчирч байгаад баярлалаа",
    "Зорилгодоо хүрэхийн төлөө тууштай алхам хийж байгаадаа талархаж байна",
    "Надад хэрэгтэй боломж, дэмжлэгүүд байгаад баярлалаа",
    "Өдөр бүр бага багаар урагшилж байгаадаа талархаж байна",
    "Хөдөлмөр, хичээл зүтгэлийнхээ үр шимийг хүртэх боломжтой байгаадаа баярлалаа",
    "Сэтгэлдээ тээж явсан хүслээ бодит төлөвлөгөө болгож байгаадаа талархаж байна",
    "Сайхан өөрчлөлтийг анзаарч, үнэлж чаддагтаа баярлалаа",
    "Өөртөө итгэж, шинэ алхам хийх зоригтой байгаадаа талархаж байна",
    "Энэ зорилгын төлөө надад байгаа нөөц боломждоо баярлалаа",
    "Амжилтаа тайван, ухаалгаар хүлээн авахыг хичээж байгаадаа талархаж байна",
    "Өөрийн ахиц дэвшлийг үнэлж байгаадаа баярлалаа",
    "Өнөөдөр хийж чадах жижиг алхмаа сонгох боломжтой байгаадаа талархаж байна"
   )
  }
  return lines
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
  const val TEST_ALARM_ID = -7302
  const val ACTION_TEST = "mn.husliinsambar.app.ACTION_TEST_WISH_ALARM"
  const val ACTION_DISMISS = "mn.husliinsambar.app.ACTION_DISMISS_WISH_NOTICE"
  const val ACTION_CONTINUE = "mn.husliinsambar.app.ACTION_CONTINUE_WISH_NOTICE"
 }
}
