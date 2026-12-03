package mn.husliinsambar.app

import android.app.*
import android.content.*
import android.os.Build

class AlarmReceiver : BroadcastReceiver() {
 override fun onReceive(context: Context, intent: Intent) {
  val wish=intent.getStringExtra("wish") ?: "Миний хүсэл"
  val channel="wish_alarm"
  val nm=context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
  if(Build.VERSION.SDK_INT>=26) nm.createNotificationChannel(NotificationChannel(channel,"Хүслийн сэрүүлэг",NotificationManager.IMPORTANCE_HIGH).apply { description="Хүслийн самбарын сэрүүлэг"; lockscreenVisibility=Notification.VISIBILITY_PUBLIC })
  val full=Intent(context,AlarmActivity::class.java).putExtra("wish",wish).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
  val pi=PendingIntent.getActivity(context,wish.hashCode(),full,PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
  val n=Notification.Builder(context,channel).setSmallIcon(android.R.drawable.ic_lock_idle_alarm).setContentTitle("Хүслийн цаг боллоо").setContentText(wish).setCategory(Notification.CATEGORY_ALARM).setPriority(Notification.PRIORITY_MAX).setFullScreenIntent(pi,true).setContentIntent(pi).setAutoCancel(true).build()
  nm.notify(wish.hashCode(),n)
 }
}
