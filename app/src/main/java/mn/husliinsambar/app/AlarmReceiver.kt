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
   title.contains("ханьдаа 5,000,000") -> listOf(
    "Ханьдаа 5,000,000 төгрөг шилжүүлж, хайр халамжаа үйлдлээрээ илэрхийлж чадсандаа баярлалаа.",
    "Хайртай хүндээ санхүүгийн дэмжлэг үзүүлэх боломжтой болсондоо баярлалаа.",
    "Бид хоёр бие биедээ түшиг болж, хамтын амьдралаа бүтээж байгаадаа талархаж байна.",
    "Өөрийн хөдөлмөрийн үр шимээс ханьтайгаа хуваалцаж чадсандаа баярлалаа.",
    "Хань минь баяртай, сэтгэл амар байгааг харах сайхан байна. Баярлалаа.",
    "Гэр бүлийнхээ хэрэгцээг хамтдаа хангаж чаддагтаа талархаж байна.",
    "Хайр, итгэл, халамжаа бодит үйлдлээр харуулж чадсандаа баярлалаа.",
    "Орлогоо зөв төлөвлөж, хайртай хүндээ тусалж чадсандаа талархаж байна.",
    "Бидний харилцаанд харилцан дэмжлэг, ойлголцол байдагт баярлалаа.",
    "Ханьдаа зориулсан энэ сайхан үйлдлээ сэтгэл дүүрэн дурсаж байгаадаа баярлалаа.",
    "Миний хөдөлмөр гэр бүлийн аз жаргалд хувь нэмэр болж байгаад талархаж байна.",
    "Хайртай хүнээ баярлуулах боломж, хүч чадал надад байгаад баярлалаа."
   )
   title.contains("бөндөөлийн") -> listOf(
    "Бөндөөлийн 500,000 төгрөгийг өгч, амлалтаа биелүүлсэндээ баярлалаа.",
    "Хүлээсэн үүргээ биелүүлж чадсандаа сэтгэл хангалуун байна. Баярлалаа.",
    "Санхүүгийн асуудлаа нэг нэгээр нь цэгцэлж байгаадаа талархаж байна.",
    "Хүнд өгсөн үгээ биелүүлэх боломжтой байгаадаа баярлалаа.",
    "Төлбөрөө зохицуулж, санаа амар болсондоо баярлалаа.",
    "Хариуцлагатай шийдвэр гаргаж чадсандаа талархаж байна.",
    "Өөрийн санхүүгээ төлөвлөж, хэрэгтэй зүйлдээ зарцуулж чадсандаа баярлалаа.",
    "Итгэлцэл, шударга харилцаагаа хадгалж чадсандаа баярлалаа.",
    "Өр төлбөрөө дарааллаар нь барагдуулах чадвартай байгаадаа талархаж байна.",
    "Энэ төлбөрийг амжилттай дуусгасандаа өөрөөрөө бахархаж байна.",
    "Сэтгэлд байсан нэг ажлаа цэгцэлж дуусгасандаа баярлалаа.",
    "Миний хичээл зүтгэл бодит үр дүн авчирч байгаад талархаж байна."
   )
   title.contains("payon") -> listOf(
    "PayOn-ы хугацаа хэтэрсэн зээлээ бүрэн хааж дуусгасандаа баярлалаа.",
    "Өр төлбөрөө цэгцэлж, санхүүгийн дарамтаа багасгасандаа талархаж байна.",
    "Зээлийн үүргээ хариуцлагатайгаар биелүүлж чадсандаа баярлалаа.",
    "Санхүүгийн тайван байдалдаа нэг том алхам ойртсондоо баярлалаа.",
    "Төлбөрөө төлж, хаалтын мэдээллээ баталгаажуулах боломжтой байгаадаа талархаж байна.",
    "Мөнгөний урсгалаа илүү ухаалгаар удирдаж сурч байгаадаа баярлалаа.",
    "Хугацаа хэтэрсэн өрөө цэгцэлж, шинэ эхлэл хийж байгаадаа талархаж байна.",
    "Өөрийн санхүүгийн сахилга батыг сайжруулж чадсандаа баярлалаа.",
    "Санаа зовоож байсан нэг асуудлаа шийдвэрлэж дуусгасандаа талархаж байна.",
    "Ирээдүйн орлогоо илүү зөв төлөвлөх боломжтой болсондоо баярлалаа.",
    "Хариуцлагаас зугталгүй шийдвэрлэж чадсандаа өөртөө баярлалаа.",
    "Өргүй, тайван амьдралынхаа төлөө хийсэн энэ алхамдаа талархаж байна."
   )
   title.contains("машиныхаа төлбөр") || title.contains("машины төлбөр") -> listOf(
    "Машиныхаа төлбөрийг бүрэн төлж дуусгаад, эхнэр Эвшинхоролынхоо нэр дээр шилжүүлсэндээ баярлалаа.",
    "Машин маань бид хоёрын албан ёсны хөрөнгө болсонд талархаж байна.",
    "Ханьтайгаа хамт нэг зорилгод хүрч, үр дүнг нь хуваалцаж байгаадаа баярлалаа.",
    "Гэр бүлийнхээ хэрэгцээ, ая тухыг хангах унаатай болсондоо талархаж байна.",
    "Төлбөрөө бүрэн дуусгаж, өмчлөх эрхээ баталгаажуулсандаа баярлалаа.",
    "Бидний хамтын хөдөлмөр бодит хөрөнгө болж үлдсэнд баярлалаа.",
    "Эхнэрийнхээ нэр дээр өмчлөлөө шилжүүлж, гэр бүлийнхээ ирээдүйг баталгаажуулсандаа талархаж байна.",
    "Аюулгүй, тав тухтай зорчих боломжтой болсондоо баярлалаа.",
    "Хамтын шийдвэр, тэвчээр, хөдөлмөрийнхөө үр шимийг хүртэж байгаадаа талархаж байна.",
    "Машинтай холбоотой санхүүгийн үүргээ дуусгасандаа сэтгэл амар байна. Баярлалаа.",
    "Ханьтайгаа хамт баярлаж, дурсамж бүтээх боломжтой байгаадаа баярлалаа.",
    "Бид хоёрын хамтын өмч, хамтын амжилтдаа талархаж байна."
   )
   title.contains("дансанд") || title.contains("хуримтлал") -> listOf(
    "Миний хоёр банкны дансанд нийт 48,234,000 төгрөгийн үлдэгдэл байгаад баярлалаа.",
    "Хөдөлмөрлөж олсон орлогоо хуримтлал болгож чадсандаа талархаж байна.",
    "Санхүүгийн нөөцтэй болж, ирээдүйгээ илүү тайван төлөвлөж байгаадаа баярлалаа.",
    "Мөнгөө ухаалгаар удирдах дадалтай болж байгаадаа талархаж байна.",
    "Орлого, зарлагаа хянаж, хуримтлалаа хамгаалж чадсандаа баярлалаа.",
    "Гэр бүлийнхээ санхүүгийн аюулгүй байдлыг бэхжүүлж байгаадаа талархаж байна.",
    "Зорилгодоо хүрэхийн тулд тууштай хуримтлуулж чадсандаа баярлалаа.",
    "Миний хөдөлмөрийн үр дүн дансны үлдэгдэл болон хуримтлал болж байгаад талархаж байна.",
    "Гэнэтийн хэрэгцээнд зориулсан санхүүгийн нөөцтэй байгаадаа баярлалаа.",
    "Өнөөдрийн зөв сонголтууд ирээдүйн тогтвортой байдлыг минь бүтээж байгаад талархаж байна.",
    "Хуримтлалаа тогтмол шалгаж, зорилгоо санаж явдагтаа баярлалаа.",
    "Санхүүгийн хувьд илүү бие даасан болж байгаадаа талархаж байна."
   )
   title.contains("binance") || title.contains("usdt") -> listOf(
    "Binance дансандаа 10,000 USDT-ийн зорилтот үлдэгдэлтэй болсондоо баярлалаа.",
    "Крипто хөрөнгөө хариуцлагатай удирдах мэдлэгээ хөгжүүлж байгаадаа талархаж байна.",
    "Дансны аюулгүй байдлаа хамгаалж, хөрөнгөө хянаж чадсандаа баярлалаа.",
    "Зах зээлийн эрсдэлийг ойлгож, яаралгүй шийдвэр гаргаж байгаадаа талархаж байна.",
    "Хөрөнгө оруулалтын зорилгоо тодорхой болгож чадсандаа баярлалаа.",
    "Өөрийн боломж, эрсдэлийн хэмжээнд тохируулан төлөвлөж байгаадаа талархаж байна.",
    "Санхүүгийн мэдлэгээ өдөр бүр нэмэгдүүлж байгаадаа баярлалаа.",
    "Хөрөнгийн бүртгэл, сахилга батаа тогтмол хадгалж чадсандаа талархаж байна.",
    "Алдагдлын эрсдэлийг тооцож, хамгаалалтын дүрмээ баримталж байгаадаа баярлалаа.",
    "Тэвчээртэй байж, баталгаагүй амлалтад автахгүй байгаадаа талархаж байна.",
    "Урт хугацааны зорилгодоо төлөвлөгөөтэй ойртож байгаадаа баярлалаа.",
    "Хөрөнгөө хамгаалах нь өсгөхтэй адил чухал гэдгийг ухамсарлаж байгаадаа талархаж байна."
   )
   title.contains("pocket option") || title.contains("арилжаа") -> listOf(
    "Pocket Option арилжаандаа зориулсан 2,000 ам.долларын тусдаа төсөвтэй болсондоо баярлалаа.",
    "Арилжаанд зөвхөн алдаж болох хэмжээндээ эрсдэл хүлээх зарчим баримталж байгаадаа талархаж байна.",
    "Сэтгэл хөдлөлөөр бус, урьдчилан тогтоосон дүрмээр шийдвэр гаргаж байгаадаа баярлалаа.",
    "Арилжааны тэмдэглэл хөтөлж, алдаанаасаа суралцаж байгаадаа талархаж байна.",
    "Өдөр тутмын алдагдлын хязгаараа баримталж чадсандаа баярлалаа.",
    "Алдагдлаа нөхөх гэж яаралгүй, шаардлагатай үед зогсож чаддагтаа талархаж байна.",
    "Демо орчинд стратегиа туршиж, үр дүнг нь шалгаж байгаадаа баярлалаа.",
    "Эрсдэлийн удирдлагаа нэгдүгээрт тавьж байгаадаа талархаж байна.",
    "Арилжаа бүрт орох шаардлагагүйг ойлгож, тохиромжтой боломжийг хүлээж чадсандаа баярлалаа.",
    "Мөнгөнийхөө аюулгүй байдлыг хамгаалж, зээлсэн хөрөнгөөр арилжаалахгүй байгаадаа талархаж байна.",
    "Тэвчээр, сахилга бат, бодитой хүлээлтээ хөгжүүлж байгаадаа баярлалаа.",
    "Арилжааг баталгаатай орлого биш, өндөр эрсдэлтэй үйл ажиллагаа гэдгийг ухамсарлаж байгаадаа талархаж байна."
   )
   title.contains("iphone") -> listOf(
    "Ханьдаа iPhone 17 бэлэглэж, баярлуулж чадсандаа баярлалаа.",
    "Хайртай хүнийхээ инээмсэглэлийг харах аз жаргалдаа талархаж байна.",
    "Ханьдаа хүссэн бэлгийг нь авч өгөх боломжтой болсондоо баярлалаа.",
    "Хөдөлмөрийнхөө үр шимээр хайртай хүнээ баярлуулсандаа талархаж байна.",
    "Бид хоёрын дурсамжид нэг сайхан мөч нэмэгдсэнд баярлалаа.",
    "Хайр халамжаа бодит үйлдлээр илэрхийлж чадсандаа талархаж байна.",
    "Хань минь бэлгээ баяртайгаар хэрэглэж байгааг харах сайхан байна. Баярлалаа.",
    "Гэр бүлдээ баяр баясгалан нэмэх боломждоо талархаж байна.",
    "Бэлгээ сэтгэлээсээ сонгож, хайртай хүндээ зориулсандаа баярлалаа.",
    "Хамтдаа инээж, аз жаргалтай мөчүүдийг бүтээж байгаадаа талархаж байна.",
    "Бидний харилцаанд хайр, халамж, талархал байдагт баярлалаа.",
    "Ханьдаа баярлуулах зүйл хийж чаддагтаа өөртөө талархаж байна."
   )
   else -> listOf("Би хүсэлдээ хүрэх бодит алхмаа хийж чадсандаа баярлалаа.","Өнөөдрийн боломж, хөдөлмөр, ахиц дэвшилдээ талархаж байна.","Би зорилгодоо тууштай, хариуцлагатайгаар хүрч байгаадаа баярлалаа.")
  }
  val prefs=context.getSharedPreferences("wishboard",Context.MODE_PRIVATE)
  val key="gratitude_rotation_" + alarmId
  val index=prefs.getInt(key,0)
  prefs.edit().putInt(key,(index+1)%messages.size).apply()
  return messages[index % messages.size]
 }

 }
