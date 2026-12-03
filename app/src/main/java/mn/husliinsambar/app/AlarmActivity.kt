package mn.husliinsambar.app

import android.app.Activity
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.widget.*
import android.graphics.Typeface

class AlarmActivity : Activity() {
 override fun onCreate(savedInstanceState: Bundle?) {
  super.onCreate(savedInstanceState)
  window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or android.view.WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or android.view.WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
  val wish = intent.getStringExtra("wish") ?: "Миний хүсэл"
  val affirmation = intent.getStringExtra("affirmation") ?: "Баярлалаа. $wish. Баярлалаа, баярлалаа, баярлалаа."
  val imageUri = intent.getStringExtra("imageUri")
  val alarmId = intent.getIntExtra("alarmId", wish.hashCode())
  val root = LinearLayout(this).apply {
   orientation = LinearLayout.VERTICAL
   gravity = Gravity.CENTER
   setPadding(24, 24, 24, 24)
   setBackgroundColor(0xFF080A1B.toInt())
  }
  root.addView(TextView(this).apply {
   text = "✦  ХҮСЛИЙН САМБАР  ✦"; textSize = 19f
   setTextColor(0xFFFFD66B.toInt()); gravity = Gravity.CENTER
   typeface = Typeface.create("serif", Typeface.BOLD)
  })
  if (!imageUri.isNullOrBlank()) {
   try {
    contentResolver.openInputStream(Uri.parse(imageUri))?.use { input ->
     val bitmap = BitmapFactory.decodeStream(input)
     if (bitmap != null) root.addView(ImageView(this).apply {
      setImageBitmap(bitmap); scaleType = ImageView.ScaleType.CENTER_CROP
      adjustViewBounds = true
      maxHeight = (resources.displayMetrics.heightPixels * 0.34f).toInt()
      setPadding(0, 18, 0, 18)
     }, LinearLayout.LayoutParams(-1, (resources.displayMetrics.heightPixels * 0.34f).toInt()))
    }
   } catch (_: Exception) { }
  }
  root.addView(TextView(this).apply {
   text = wish; textSize = 25f; typeface = Typeface.create("serif", Typeface.BOLD)
   setTextColor(-1); gravity = Gravity.CENTER; setPadding(0, 12, 0, 16)
  })
  root.addView(TextView(this).apply {
   text = affirmation; textSize = 19f; setTextColor(0xFFF2E9FF.toInt())
   gravity = Gravity.CENTER; setLineSpacing(8f, 1f); setPadding(0, 12, 0, 28)
  })
  root.addView(Button(this).apply {
   text = "ҮРГЭЛЖЛҮҮЛЭХ"
   setOnClickListener {
    val nm = getSystemService(NOTIFICATION_SERVICE) as android.app.NotificationManager
    nm.cancel(alarmId)
    startActivity(Intent(this@AlarmActivity, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP))
    finish()
   }
  })
  root.addView(Button(this).apply {
   text = "УНТРААХ"
   setOnClickListener {
    val nm = getSystemService(NOTIFICATION_SERVICE) as android.app.NotificationManager
    nm.cancel(alarmId)
    finish()
   }
  })
  setContentView(root)
 }
}
