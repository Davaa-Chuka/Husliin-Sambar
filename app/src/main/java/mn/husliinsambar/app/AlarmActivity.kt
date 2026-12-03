package mn.husliinsambar.app

import android.app.Activity
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

class AlarmActivity : Activity() {
 override fun onCreate(savedInstanceState: Bundle?) {
  super.onCreate(savedInstanceState)
  window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
   android.view.WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
   android.view.WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
  if (android.os.Build.VERSION.SDK_INT >= 30) {
   window.setDecorFitsSystemWindows(false)
   window.insetsController?.let { controller ->
    controller.hide(WindowInsets.Type.statusBars() or WindowInsets.Type.navigationBars())
    controller.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
   }
  } else {
   @Suppress("DEPRECATION")
   window.decorView.systemUiVisibility = (View.SYSTEM_UI_FLAG_FULLSCREEN or
    View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
    View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or
    View.SYSTEM_UI_FLAG_LAYOUT_STABLE)
  }

  val wish = intent.getStringExtra("wish") ?: "Миний хүсэл"
  val affirmation = intent.getStringExtra("affirmation") ?: "Баярлалаа. $wish. Баярлалаа, баярлалаа, баярлалаа."
  val imageUri = intent.getStringExtra("imageUri")
  val alarmId = intent.getIntExtra("alarmId", wish.hashCode())

  // The wish image is the main experience: it covers the entire screen.
  val root = FrameLayout(this).apply { setBackgroundColor(Color.rgb(8,10,27)) }
  val image = ImageView(this).apply {
   scaleType = ImageView.ScaleType.CENTER_CROP
   contentDescription = "Миний биелсэн хүсэл"
  }
  var imageLoaded = false
  if (!imageUri.isNullOrBlank()) {
   try {
    contentResolver.openInputStream(Uri.parse(imageUri))?.use { input ->
     val bitmap = BitmapFactory.decodeStream(input)
     if (bitmap != null) { image.setImageBitmap(bitmap); imageLoaded = true }
    }
   } catch (_: Exception) { }
  }
  if (!imageLoaded) {
   image.setBackgroundColor(0xFF17152E.toInt())
   image.setImageResource(android.R.drawable.ic_menu_gallery)
   image.setColorFilter(0x66FFD66B)
  }
  root.addView(image, FrameLayout.LayoutParams(-1, -1))

  // A compact dark glass panel keeps the affirmation readable without shrinking the picture.
  val bottomPanel = LinearLayout(this).apply {
   orientation = LinearLayout.VERTICAL
   gravity = Gravity.CENTER
   setPadding(14, 14, 14, 12)
   background = GradientDrawable(
    GradientDrawable.Orientation.TOP_BOTTOM,
    intArrayOf(0xD9080A1B.toInt(), 0xF5080A1B.toInt())
   ).apply { cornerRadii = floatArrayOf(18f,18f,18f,18f,0f,0f,0f,0f) }
  }
  bottomPanel.addView(TextView(this).apply {
   text = "✦  $wish"
   textSize = 17f
   typeface = Typeface.create("serif", Typeface.BOLD)
   setTextColor(0xFFFFD66B.toInt())
   gravity = Gravity.CENTER
   maxLines = 2
   setPadding(4, 0, 4, 5)
  })
  bottomPanel.addView(TextView(this).apply {
   text = affirmation
   textSize = 14f
   setTextColor(0xFFFFF8E8.toInt())
   gravity = Gravity.CENTER
   maxLines = 5
   ellipsize = android.text.TextUtils.TruncateAt.END
   setLineSpacing(2f, 1f)
   setPadding(4, 0, 4, 10)
  })

  val actions = LinearLayout(this).apply {
   orientation = LinearLayout.HORIZONTAL
   gravity = Gravity.CENTER
  }
  val continueButton = Button(this).apply {
   text = "ҮРГЭЛЖЛҮҮЛЭХ"
   textSize = 11f
   isAllCaps = false
   setTextColor(0xFF171326.toInt())
   background = GradientDrawable().apply {
    setColor(0xFFFFD66B.toInt()); cornerRadius = 10f
   }
   minHeight = 0; minimumHeight = 0
   setPadding(4, 0, 4, 0)
   setOnClickListener {
    (getSystemService(NOTIFICATION_SERVICE) as android.app.NotificationManager).cancel(alarmId)
    startActivity(Intent(this@AlarmActivity, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP))
    finish()
   }
  }
  val dismissButton = Button(this).apply {
   text = "УНТРААХ"
   textSize = 11f
   isAllCaps = false
   setTextColor(0xFFFFE9B0.toInt())
   background = GradientDrawable().apply {
    setColor(0xFF29243F.toInt())
    setStroke(1, 0xFFFFD66B.toInt())
    cornerRadius = 10f
   }
   minHeight = 0; minimumHeight = 0
   setPadding(4, 0, 4, 0)
   setOnClickListener {
    (getSystemService(NOTIFICATION_SERVICE) as android.app.NotificationManager).cancel(alarmId)
    finish()
   }
  }
  actions.addView(continueButton, LinearLayout.LayoutParams(0, 42, 1f).apply { marginEnd = 5 })
  actions.addView(dismissButton, LinearLayout.LayoutParams(0, 42, 1f).apply { marginStart = 5 })
  bottomPanel.addView(actions)
  root.addView(bottomPanel, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))
  setContentView(root)
 }
}
