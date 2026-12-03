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
  val gratitude=intent.getStringExtra("gratitude") ?: ""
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
 }
