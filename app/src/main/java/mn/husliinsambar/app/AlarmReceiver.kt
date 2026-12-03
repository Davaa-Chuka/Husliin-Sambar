package mn.husliinsambar.app

import android.app.*
import android.content.*
import android.os.Build
import org.json.JSONArray
import java.util.Calendar

class AlarmReceiver : BroadcastReceiver() {
 override fun onReceive(context: Context, intent: Intent) {
  val wish=intent.getStringExtra("wish") ?: "Миний хүсэл"
  val alarmId=intent.getIntExtra("alarmId",wish.hashCode())
  val customGratitude=intent.getStringExtra("gratitude")?.trim().orEmpty()
  val gratitude=if(customGratitude.isNotBlank()) customGratitude else nextWishGratitude(context,wish,alarmId)
  val prefs=context.getSharedPreferences("wishboard",Context.MODE_PRIVATE)
  val alarms=JSONArray(prefs.getString("alarms_json","[]"))
  var saved: org.json.JSONObject? = null
  for(i in 0 until alarms.length()) { val item=alarms.optJSONObject(i); if(item?.optInt("id")==alarmId) { saved=item; break } }
  val channel="wish_alarm"
  val nm=context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
  if(Build.VERSION.SDK_INT>=26) nm.createNotificationChannel(NotificationChannel(channel,"Хүслийн сэрүүлэг",NotificationManager.IMPORTANCE_HIGH).apply { description="Хүслийн самбарын сэрүүлэг"; lockscreenVisibility=Notification.VISIBILITY_PUBLIC })
  val full=Intent(context,AlarmActivity::class.java).putExtra("wish",wish).putExtra("gratitude",gratitude).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
  val pi=PendingIntent.getActivity(context,alarmId,full,PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
  val n=Notification.Builder(context,channel).setSmallIcon(android.R.drawable.ic_lock_idle_alarm).setContentTitle("Хүслийн цаг боллоо").setContentText(wish).setCategory(Notification.CATEGORY_ALARM).setPriority(Notification.PRIORITY_MAX).setFullScreenIntent(pi,true).setContentIntent(pi).setAutoCancel(true).build()
  nm.notify(alarmId,n)
  if(saved != null && saved.optBoolean("enabled",true)) {
   val repeat=saved.optJSONArray("repeatDays")
   if(repeat == null || repeat.length() == 0) {
    // A one-time alarm is consumed after it fires, so reboot restoration cannot ring it again.
    saved.put("enabled", false)
    for(i in 0 until alarms.length()) {
     val item=alarms.optJSONObject(i)
     if(item?.optInt("id")==alarmId) { alarms.put(i, saved); break }
    }
    prefs.edit().putString("alarms_json", alarms.toString()).apply()
   } else {
    val days=(0 until repeat.length()).map { repeat.optInt(it) }
    val calendar=Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY,saved!!.optInt("hour")); set(Calendar.MINUTE,saved!!.optInt("minute")); set(Calendar.SECOND,0); set(Calendar.MILLISECOND,0) }
    val now=Calendar.getInstance()
    for(offset in 1..7) {
     val test=(calendar.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR,offset) }
     if(test.get(Calendar.DAY_OF_WEEK) in days) { calendar.timeInMillis=test.timeInMillis; break }
    }
    val am=context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    val nextIntent=Intent(context,AlarmReceiver::class.java).putExtra("wish",wish).putExtra("gratitude",saved!!.optString("gratitude")).putExtra("alarmId",alarmId)
    val nextPi=PendingIntent.getBroadcast(context,alarmId,nextIntent,PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    if(Build.VERSION.SDK_INT>=31 && !am.canScheduleExactAlarms()) return
    if(Build.VERSION.SDK_INT>=23) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,calendar.timeInMillis,nextPi) else am.setExact(AlarmManager.RTC_WAKEUP,calendar.timeInMillis,nextPi)
   }
   }
  }
 private fun nextWishGratitude(context: Context, wish: String, alarmId: Int): String {
  val title = wish.lowercase()
  val messages = when {
   listOf("аялал","гадаад","амралт","далай","уул").any { title.contains(it) } -> listOf("Би шинэ газар үзэж, ертөнцийг таних боломждоо талархаж байна.","Аяллын минь зам алхам бүрээр ойртож байна.","Би шинэ соёл, сайхан дурсамжийг баяртайгаар угтаж байна.","Миний хүссэн аялалд хүрэх боломжууд нээгдэж байна.","Өнөөдрийн жижиг алхам маргаашийн аяллын эхлэл юм.","Би амарч, эрч хүчээ сэлбэх эрхтэй.","Миний аялал баяр баясгалантай байг.","Би мөрөөдлийн аялалдаа итгэлтэй бэлтгэж байна.")
   listOf("гэр","байр","орон сууц","хашаа").any { title.contains(it) } -> listOf("Би дулаан, тайван гэр оронтой болох мөрөөдөлдөө талархаж байна.","Миний хүссэн гэрт хүрэх боломж өдөр бүр нэмэгдэж байна.","Би өөрийн гэсэн орон зайгаа бүтээх итгэлтэй байна.","Гэр бүлдээ амар амгалан орчин бүрдүүлэх алхмаа хийж байна.","Миний ирээдүйн гэр аз жаргалаар дүүрэн байна.","Би тав тухтай амьдралынхаа төлөө тууштай хөдөлмөрлөж байна.","Өнөөдрийн хичээл зүтгэл намайг гэрийн мөрөөдөлд ойртуулна.","Би сайхан орчин бүтээж чадна.")
   listOf("мөнгө","санхүү","орлого","бизнес","ажил","машин").any { title.contains(it) } -> listOf("Би санхүүгийн зорилгодоо хүрэх боломжуудыг анзаарч байна.","Миний хөдөлмөр үнэ цэн бүтээж байна.","Би мөнгөө ухаалгаар удирдаж сурах боломждоо талархаж байна.","Зорилгодоо хүрэхийн тулд өнөөдөр нэг бодит алхам хийнэ.","Би ур чадвараа хөгжүүлж, боломжоо тэлж байна.","Миний санаа төлөвлөгөө, тууштай үйлдлээр бодит болно.","Би элбэг дэлбэг байдлыг хариуцлагатайгаар бүтээж байна.","Өдөр бүрийн зөв сонголт ирээдүйг минь бататгана.")
   listOf("суралц","сургууль","шалгалт","англи","хэл","мэргэжил").any { title.contains(it) } -> listOf("Би суралцах, шинэ мэдлэг олж авах боломждоо талархаж байна.","Өдөр бүрийн багахан ахиц намайг зорилгод минь хүргэнэ.","Би алдаанаасаа суралцаж, улам чадварлаг болж байна.","Миний мэдлэг, ур чадвар өсөн нэмэгдэж байна.","Би өөрийн хурдаар урагшилж чадна.","Өнөөдөр сурсан зүйл маргаашийн боломж болно.","Би шинэ зүйл турших зоригтой.","Миний хичээл зүтгэл үр дүнгээ өгнө.")
   listOf("гэр бүл","хүүхэд","ээж","аав","хайр","хурим").any { title.contains(it) } -> listOf("Би хайртай хүмүүстэйгээ өнгөрүүлэх мөч бүртээ талархаж байна.","Манай гэр бүлд хайр, ойлголцол, амар амгалан дэлгэрч байна.","Би хайртай хүмүүстээ халамж зориулж чадна.","Бид хамтдаа сайхан дурсамж бүтээж байна.","Миний зүрх хайр, талархлаар дүүрэн байна.","Би сонсож, ойлгож, хайрлаж суралцсаар байна.","Гэр бүлийн аз жаргалд оруулах миний хувь нэмэр үнэ цэнтэй.","Бидний хамтын мөрөөдөл өдөр бүр ойртож байна.")
   else -> listOf("Би энэ хүсэлдээ хүрэх боломж, нөөц бололцоондоо талархаж байна.","Миний мөрөөдөл тодорхой зорилго, бодит алхмаар биелнэ.","Өнөөдөр хийсэн жижиг алхам намайг хүсэлдээ ойртуулна.","Би өөрийн хүсэл мөрөөдлийг бүтээх чадвартай.","Би тэвчээртэй, тууштайгаар урагшилж байна.","Миний амьдралд сайн боломжуудыг олж харах нүд нээлттэй байна.","Би өөрийн ахиц дэвшлийг үнэлж, өөртөө итгэж байна.","Өдөр бүр хүсэлдээ хүрэх шинэ боломж авчирдаг.","Би зорилгодоо нийцсэн сонголтыг өнөөдөр хийж чадна.","Миний хүсэл үнэ цэнтэй, түүндээ хүрэх алхам бүр үнэ цэнтэй.","Би өнөөдрийн боломждоо талархаж, маргаашдаа итгэж байна.","Би эхэлсэн зүйлээ тууштай үргэлжлүүлэх хүчтэй.")
  }
  val prefs=context.getSharedPreferences("wishboard",Context.MODE_PRIVATE)
  val key="gratitude_rotation_" + alarmId
  val index=prefs.getInt(key,0)
  prefs.edit().putInt(key,(index+1)%messages.size).apply()
  return messages[index % messages.size]
 }

 }
