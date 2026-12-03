package mn.husliinsambar.app

import android.app.Activity
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.widget.*
import android.graphics.Typeface

class AlarmActivity : Activity() {
 override fun onCreate(savedInstanceState:Bundle?) {
  super.onCreate(savedInstanceState)
  window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or android.view.WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or android.view.WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
  val wish=intent.getStringExtra("wish") ?: "Миний хүсэл"
  val gratitude=intent.getStringExtra("gratitude").orEmpty().ifBlank { "Би хүсэлдээ талархаж байна.\nБи зорилгодоо итгэлтэй алхаж байна.\nМиний хүсэл биелэх боломж өдөр бүр нэмэгдэж байна." }
  val root=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL;gravity=Gravity.CENTER;setPadding(28,35,28,35);setBackgroundColor(0xFF12392E.toInt()) }
  root.addView(TextView(this).apply{text="✦";textSize=58f;setTextColor(0xFFC7A45B.toInt());gravity=Gravity.CENTER})
  root.addView(TextView(this).apply{text="ӨНӨӨДӨР МИНИЙ ХҮСЭЛ";textSize=15f;setTextColor(0xFFE7D9B8.toInt());gravity=Gravity.CENTER})
  root.addView(TextView(this).apply{text=wish;textSize=30f;typeface=Typeface.create("serif",Typeface.BOLD);setTextColor(-1);gravity=Gravity.CENTER;setPadding(0,22,0,22)})
  root.addView(TextView(this).apply{text=gratitude;textSize=18f;setTextColor(0xFFF6EAD0.toInt());gravity=Gravity.CENTER;setLineSpacing(12f,1f);setPadding(0,18,0,35)})
  root.addView(Button(this).apply{text="УНТРААХ";setOnClickListener{finish()}})
  root.addView(Button(this).apply{text="5 МИНУТЫН ДАРАА САНУУЛАХ";setOnClickListener{scheduleSnooze(wish,gratitude)}})
  root.addView(Button(this).apply{text="ҮРГЭЛЖЛҮҮЛЭХ";setOnClickListener{Toast.makeText(this@AlarmActivity,"Хүслээ мэдэрч, өнөөдрийн нэг алхмаа сонгоорой.",Toast.LENGTH_LONG).show();finish()}})
  setContentView(root)
 }

 private fun scheduleSnooze(wish:String, gratitude:String) {
  try {
   val alarmManager=getSystemService(ALARM_SERVICE) as AlarmManager
   val snoozeId=(System.currentTimeMillis() % Int.MAX_VALUE).toInt()
   val alarmIntent=Intent(this,AlarmReceiver::class.java)
    .putExtra("wish",wish)
    .putExtra("gratitude",gratitude)
    .putExtra("alarmId",snoozeId)
   val pending=PendingIntent.getBroadcast(this,snoozeId,alarmIntent,PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
   val triggerAt=System.currentTimeMillis()+5*60*1000L
   if(Build.VERSION.SDK_INT>=31 && !alarmManager.canScheduleExactAlarms()) {
    if(Build.VERSION.SDK_INT>=23) alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,triggerAt,pending)
    else alarmManager.set(AlarmManager.RTC_WAKEUP,triggerAt,pending)
   } else if(Build.VERSION.SDK_INT>=23) {
    alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,triggerAt,pending)
   } else {
    alarmManager.setExact(AlarmManager.RTC_WAKEUP,triggerAt,pending)
   }
   Toast.makeText(this,"5 минутын дараа дахин сануулна.",Toast.LENGTH_LONG).show()
   finish()
  } catch (e:Exception) {
   Toast.makeText(this,"Дахин сануулах боломжгүй байна: ${e.message}",Toast.LENGTH_LONG).show()
  }
 }
}
