package mn.husliinsambar.app

import android.app.*
import android.content.*
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.*

class MainActivity : Activity() {
    private val prefs by lazy { getSharedPreferences("wishboard", MODE_PRIVATE) }
    private lateinit var list: LinearLayout
    private val green = 0xFF12392E.toInt()
    private val gold = 0xFFC7A45B.toInt()
    private val cream = 0xFFF6F1E7.toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED)
            requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 10)
        buildScreen()
    }

    private fun buildScreen() {
        val root = LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setBackgroundColor(cream); setPadding(22,24,22,18) }
        val title = TextView(this).apply { text="✦  ХҮСЛИЙН САМБАР"; textSize=25f; setTextColor(green); typeface=Typeface.create("serif",Typeface.BOLD); gravity=Gravity.CENTER; setPadding(0,12,0,4) }
        val sub = TextView(this).apply { text="Мөрөөдлөө мэдэр. Зорилгоо бүтээ."; textSize=14f; setTextColor(0xFF7D796C.toInt()); gravity=Gravity.CENTER; setPadding(0,0,0,22) }
        val add = Button(this).apply { text="+  Шинэ хүсэл нэмэх"; setTextColor(-1); setBackgroundTintList(android.content.res.ColorStateList.valueOf(green)); setOnClickListener { addWish() } }
        val alarm = Button(this).apply { text="◷  Сэрүүлэг тохируулах"; setTextColor(green); setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFFE7D9B8.toInt())); setOnClickListener { chooseAlarm() } }
        list = LinearLayout(this).apply { orientation=LinearLayout.VERTICAL }
        root.addView(title); root.addView(sub); root.addView(add); root.addView(alarm)
        val scroll=ScrollView(this); scroll.addView(list); root.addView(scroll,LinearLayout.LayoutParams(-1,0,1f))
        setContentView(root); renderWishes()
    }

    private fun wishes(): MutableList<String> = prefs.getString("wishes","")!!.split("\\n").filter{it.isNotBlank()}.toMutableList()
    private fun save(items: List<String>) { prefs.edit().putString("wishes",items.joinToString("\\n")).apply() }
    private fun addWish() {
        val input=EditText(this).apply { hint="Хүслийнхээ нэрийг бичээрэй" }
        AlertDialog.Builder(this).setTitle("Шинэ хүсэл").setView(input).setNegativeButton("Болих",null).setPositiveButton("Хадгалах"){_,_-> val s=input.text.toString().trim(); if(s.isNotEmpty()){ val a=wishes(); a.add(s); save(a); renderWishes() } }.show()
    }
    private fun renderWishes() {
        list.removeAllViews()
        wishes().forEachIndexed { i,w ->
            val card=TextView(this).apply { text="✧  $w\n\nХүслийнхээ нэр дээр удаан дарж үйлдэл сонгоно."; textSize=17f; setTextColor(green); setPadding(18,22,12,22); setBackgroundColor(0xFFFFFFFF.toInt()); setOnLongClickListener { AlertDialog.Builder(this@MainActivity).setItems(arrayOf("Сэрүүлэг тохируулах","Устгах")){_,which-> if(which==0) scheduleFor(w) else {val a=wishes();a.removeAt(i);save(a);renderWishes()} }.show(); true } }
            val lp=LinearLayout.LayoutParams(-1,-2); lp.setMargins(0,10,0,0); list.addView(card,lp)
        }
        if(wishes().isEmpty()) list.addView(TextView(this).apply{text="Энд өөрийн хүсэл мөрөөдлөө нэмээрэй.";textSize=15f;setTextColor(0xFF777266.toInt());gravity=Gravity.CENTER;setPadding(20,50,20,20)})
    }
    private fun chooseAlarm() {
        val a=wishes()
        if(a.isEmpty()){addWish();return}
        AlertDialog.Builder(this).setTitle("Сэрүүлэгт холбох хүслээ сонго").setItems(a.toTypedArray()){_,i->scheduleFor(a[i])}.show()
    }
    private fun scheduleFor(wish:String) {
        val now=java.util.Calendar.getInstance()
        TimePickerDialog(this,{_,h,m->
            val c=java.util.Calendar.getInstance().apply { set(java.util.Calendar.HOUR_OF_DAY,h);set(java.util.Calendar.MINUTE,m);set(java.util.Calendar.SECOND,0); if(timeInMillis<=System.currentTimeMillis()) add(java.util.Calendar.DAY_OF_YEAR,1) }
            val intent=Intent(this,AlarmReceiver::class.java).putExtra("wish",wish)
            val pi=PendingIntent.getBroadcast(this, wish.hashCode(), intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            val am=getSystemService(ALARM_SERVICE) as AlarmManager
            if(Build.VERSION.SDK_INT>=31 && !am.canScheduleExactAlarms()) {
                startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:$packageName")))
                Toast.makeText(this,"Яг цагийн сэрүүлгийн зөвшөөрөл өгөөд дахин тохируулна уу.",Toast.LENGTH_LONG).show()
            } else {
                if(Build.VERSION.SDK_INT>=23) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,c.timeInMillis,pi) else am.setExact(AlarmManager.RTC_WAKEUP,c.timeInMillis,pi)
                Toast.makeText(this,"Сэрүүлэг тохирлоо: $wish",Toast.LENGTH_LONG).show()
            }
        },now.get(java.util.Calendar.HOUR_OF_DAY),now.get(java.util.Calendar.MINUTE),true).show()
    }
}
