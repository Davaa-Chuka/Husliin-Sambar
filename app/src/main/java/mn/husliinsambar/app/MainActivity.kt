package mn.husliinsambar.app

import android.app.*
import android.content.*
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject

class MainActivity : Activity() {
    data class Wish(val id: Long, val title: String, val category: String, val timeline: String, val feeling: String, val done: Boolean)
    private val prefs by lazy { getSharedPreferences("wishboard", MODE_PRIVATE) }
    private lateinit var list: LinearLayout
    private lateinit var search: EditText
    private var tab = 0
    private var filter = "Бүгд"
    private val green = 0xFF12392E.toInt()
    private val gold = 0xFFC7A45B.toInt()
    private val cream = 0xFFF6F1E7.toInt()
    private val muted = 0xFF777266.toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildScreen()
    }

    private fun load(): MutableList<Wish> {
        val raw = prefs.getString("wishes_json", null)
        if (raw == null) {
            val old = prefs.getString("wishes", "") ?: ""
            return old.split("\\n").filter { it.isNotBlank() }.map { Wish(System.nanoTime(), it, "Бусад", "Тодорхойгүй", "", false) }.toMutableList()
        }
        val arr = JSONArray(raw)
        val out = mutableListOf<Wish>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            out.add(Wish(o.optLong("id"), o.optString("title"), o.optString("category", "Бусад"), o.optString("timeline", "Тодорхойгүй"), o.optString("feeling"), o.optBoolean("done")))
        }
        return out
    }

    private fun save(items: List<Wish>) {
        val arr = JSONArray()
        items.forEach { w ->
            arr.put(JSONObject().put("id", w.id).put("title", w.title).put("category", w.category).put("timeline", w.timeline).put("feeling", w.feeling).put("done", w.done))
        }
        prefs.edit().putString("wishes_json", arr.toString()).apply()
    }

    private fun buildScreen() {
        val root = LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setBackgroundColor(cream); setPadding(18,18,18,12) }
        root.addView(TextView(this).apply { text="✦  ХҮСЛИЙН САМБАР"; textSize=25f; setTextColor(green); typeface=Typeface.create("serif",Typeface.BOLD); gravity=Gravity.CENTER; setPadding(0,12,0,3) })
        root.addView(TextView(this).apply { text="Мөрөөдлөө мэдэр. Зорилгоо бүтээ."; textSize=14f; setTextColor(muted); gravity=Gravity.CENTER; setPadding(0,0,0,15) })
        val tabs = LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL; gravity=Gravity.CENTER }
        listOf("Бүгд", "Хүслийн самбар", "16 хичээл").forEachIndexed { i, label ->
            val b = Button(this).apply { text=label; textSize=11f; setOnClickListener { tab=i; render() } }
            tabs.addView(b, LinearLayout.LayoutParams(0,-2,1f))
        }
        root.addView(tabs)
        search = EditText(this).apply { hint="Хүслээ хайх…"; setSingleLine(true); setTextColor(green); addTextChangedListener(SimpleWatcher { renderList() }) }
        root.addView(search)
        val add = Button(this).apply { text="+  Шинэ хүсэл нэмэх"; setTextColor(-1); setBackgroundTintList(android.content.res.ColorStateList.valueOf(green)); setOnClickListener { editWish(null) } }
        root.addView(add)
        val alarm = Button(this).apply { text="◷  Сэрүүлэг тохируулах"; setTextColor(green); setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFFE7D9B8.toInt())); setOnClickListener { chooseAlarm() } }
        root.addView(alarm)
        list = LinearLayout(this).apply { orientation=LinearLayout.VERTICAL }
        val scroll=ScrollView(this); scroll.addView(list); root.addView(scroll,LinearLayout.LayoutParams(-1,0,1f))
        setContentView(root)
        render()
    }

    private fun render() {
        search.visibility = if (tab == 2) android.view.View.GONE else android.view.View.VISIBLE
        renderList()
    }

    private fun renderList() {
        list.removeAllViews()
        if (tab == 2) {
            list.addView(TextView(this).apply { text="✧ 16 ХИЧЭЭЛ\n\nЭнэ хэсгийн бүрэн эхийг өмнөх эх хувилбараас нэмж оруулах шатандаа явж байна."; textSize=17f; setTextColor(green); setPadding(16,24,16,24) })
            return
        }
        if (tab == 1) {
            val declaration = EditText(this).apply { hint="Миний амьдралын тунхаглалыг энд бичнэ…"; minLines=3; setText(prefs.getString("declaration","")); setTextColor(green) }
            list.addView(TextView(this).apply { text="МИНИЙ ТУНХАГЛАЛ"; textSize=14f; setTextColor(gold); setPadding(4,12,4,4) })
            list.addView(declaration)
            list.addView(Button(this).apply { text="Тунхаглалыг хадгалах"; setOnClickListener { prefs.edit().putString("declaration",declaration.text.toString()).apply(); Toast.makeText(this@MainActivity,"Хадгаллаа",Toast.LENGTH_SHORT).show() } })
        }
        val query = search.text.toString().trim().lowercase()
        val items = load().filter { (query.isEmpty() || it.title.lowercase().contains(query) || it.category.lowercase().contains(query)) && (filter=="Бүгд" || (filter=="Биелсэн" && it.done) || (filter=="Хүлээгдэж буй" && !it.done)) }
        val filters = LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL }
        listOf("Бүгд","Хүлээгдэж буй","Биелсэн").forEach { f -> filters.addView(Button(this).apply { text=f; textSize=10f; setOnClickListener { filter=f; renderList() } }, LinearLayout.LayoutParams(0,-2,1f)) }
        list.addView(filters)
        items.forEach { w ->
            val card = LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(16,14,16,12); setBackgroundColor(0xFFFFFFFF.toInt()) }
            card.addView(TextView(this).apply { text=(if(w.done) "✓  " else "✧  ")+w.title; textSize=19f; typeface=Typeface.DEFAULT_BOLD; setTextColor(green) })
            card.addView(TextView(this).apply { text="${w.category}  •  ${w.timeline}\n${w.feeling}"; textSize=13f; setTextColor(muted); setPadding(0,6,0,6) })
            val actions=LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL }
            actions.addView(Button(this).apply { text=if(w.done) "Буцаах" else "Биелсэн"; textSize=10f; setOnClickListener { save(load().map { if(it.id==w.id) it.copy(done=!it.done) else it }); renderList() } })
            actions.addView(Button(this).apply { text="Засах"; textSize=10f; setOnClickListener { editWish(w) } })
            actions.addView(Button(this).apply { text="Устгах"; textSize=10f; setOnClickListener { AlertDialog.Builder(this@MainActivity).setMessage("Энэ хүслийг устгах уу?").setNegativeButton("Болих",null).setPositiveButton("Устгах"){_,_->save(load().filterNot{it.id==w.id});renderList()}.show() } })
            card.addView(actions)
            val lp=LinearLayout.LayoutParams(-1,-2); lp.setMargins(0,10,0,0); list.addView(card,lp)
        }
        if(items.isEmpty()) list.addView(TextView(this).apply { text="Одоогоор хүсэл алга. Шинэ хүсэл нэмээрэй."; textSize=15f; setTextColor(muted); gravity=Gravity.CENTER; setPadding(20,45,20,20) })
    }

    private fun editWish(old: Wish?) {
        val box=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(18,4,18,0) }
        val title=EditText(this).apply { hint="Хүслийн нэр"; setText(old?.title ?: "") }
        val category=Spinner(this).apply { adapter=ArrayAdapter(this@MainActivity,android.R.layout.simple_spinner_dropdown_item,listOf("Эрүүл мэнд","Гэр бүл","Санхүү","Ажил, бизнес","Аялал","Суралцах","Хувь хүний хөгжил","Бусад")); setSelection(listOf("Эрүүл мэнд","Гэр бүл","Санхүү","Ажил, бизнес","Аялал","Суралцах","Хувь хүний хөгжил","Бусад").indexOf(old?.category).coerceAtLeast(0)) }
        val timeline=EditText(this).apply { hint="Хэзээ биелүүлэх вэ?"; setText(old?.timeline ?: "") }
        val feeling=EditText(this).apply { hint="Биелэхэд ямар мэдрэмж төрөх вэ?"; setText(old?.feeling ?: ""); minLines=2 }
        box.addView(title); box.addView(TextView(this).apply{text="Ангилал";setTextColor(green)}); box.addView(category); box.addView(timeline); box.addView(feeling)
        AlertDialog.Builder(this).setTitle(if(old==null) "Шинэ хүсэл" else "Хүслээ засах").setView(box).setNegativeButton("Болих",null).setPositiveButton("Хадгалах"){_,_->
            val name=title.text.toString().trim()
            if(name.isNotEmpty()) {
                val all=load()
                val item=Wish(old?.id ?: System.currentTimeMillis(),name,category.selectedItem.toString(),timeline.text.toString().ifBlank{"Тодорхойгүй"},feeling.text.toString(),old?.done ?: false)
                if(old==null) all.add(item) else { val idx=all.indexOfFirst{it.id==old.id}; if(idx>=0) all[idx]=item }
                save(all); renderList()
            }
        }.show()
    }

    private fun chooseAlarm() {
        val a=load()
        if(a.isEmpty()){editWish(null);return}
        AlertDialog.Builder(this).setTitle("Сэрүүлэгт холбох хүслээ сонго").setItems(a.map{it.title}.toTypedArray()){_,i->scheduleFor(a[i].title)}.show()
    }
    private fun scheduleFor(wish:String) {
        val now=java.util.Calendar.getInstance()
        TimePickerDialog(this,{_,h,m->
            val c=java.util.Calendar.getInstance().apply { set(java.util.Calendar.HOUR_OF_DAY,h);set(java.util.Calendar.MINUTE,m);set(java.util.Calendar.SECOND,0); if(timeInMillis<=System.currentTimeMillis()) add(java.util.Calendar.DAY_OF_YEAR,1) }
            val intent=Intent(this,AlarmReceiver::class.java).putExtra("wish",wish)
            val pi=PendingIntent.getBroadcast(this,wish.hashCode(),intent,PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            val am=getSystemService(ALARM_SERVICE) as AlarmManager
            if(android.os.Build.VERSION.SDK_INT>=31 && !am.canScheduleExactAlarms()) {
                startActivity(Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,android.net.Uri.parse("package:$packageName")))
                Toast.makeText(this,"Яг цагийн сэрүүлгийн зөвшөөрөл өгөөд дахин тохируулна уу.",Toast.LENGTH_LONG).show()
            } else {
                if(android.os.Build.VERSION.SDK_INT>=23) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,c.timeInMillis,pi) else am.setExact(AlarmManager.RTC_WAKEUP,c.timeInMillis,pi)
                Toast.makeText(this,"Сэрүүлэг тохирлоо: $wish",Toast.LENGTH_LONG).show()
            }
        },now.get(java.util.Calendar.HOUR_OF_DAY),now.get(java.util.Calendar.MINUTE),true).show()
    }
}

private class SimpleWatcher(val changed: () -> Unit) : android.text.TextWatcher {
    override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
    override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { changed() }
    override fun afterTextChanged(s: android.text.Editable?) {}
}
