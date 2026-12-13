package mn.husliinsambar.app

import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WishBoardUiSmokeTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val prefs get() = instrumentation.targetContext.getSharedPreferences("wishboard", Context.MODE_PRIVATE)
    private val device get() = UiDevice.getInstance(instrumentation)

    @Before
    fun seedSyntheticWish() {
        val wish = JSONObject().put("id", 991L).put("title", "UI TEST WISH")
            .put("category", "Бусад").put("timeline", "Тест").put("feeling", "Тест")
            .put("actionSteps", JSONArray(listOf("TEST STEP ONE", "TEST STEP TWO")))
            .put("completedSteps", JSONArray())
        assertTrue(prefs.edit().clear()
            .putString("wishes_json", JSONArray().put(wish).toString()).commit())
    }

    private fun descendants(view: View): Sequence<View> = sequence {
        yield(view)
        if (view is ViewGroup) for (i in 0 until view.childCount) yieldAll(descendants(view.getChildAt(i)))
    }

    private fun assertLabel(activity: MainActivity, label: String) {
        assertTrue("Missing label: " + label, descendants(activity.window.decorView)
            .filterIsInstance<TextView>().any { it.text.toString().contains(label) })
    }

    private fun clickButton(activity: MainActivity, label: String) {
        val button = descendants(activity.window.decorView).filterIsInstance<Button>()
            .firstOrNull { it.text.toString().contains(label) }
        assertNotNull("Missing button: " + label, button)
        assertTrue(button!!.performClick())
    }

    private fun captureScreen(name: String, expectedLabel: String, previous: String? = null) {
        require(name.matches(Regex("[a-z-]+")))
        assertTrue("Expected screen not visible: " + expectedLabel,
            device.wait(Until.hasObject(By.textContains(expectedLabel)), 10000))
        instrumentation.waitForIdleSync()
        device.waitForIdle(2000)
        val dir = java.io.File(instrumentation.targetContext.filesDir, "ui-screens")
        check(dir.exists() || dir.mkdirs())
        val output = java.io.File(dir, name + ".png")
        val previousFile = previous?.let { java.io.File(dir, it + ".png") }
        val previousBitmap = previousFile?.let { android.graphics.BitmapFactory.decodeFile(it.absolutePath) }
        try {
            // The accessibility tree can update before the compositor presents the new frame.
            val deadline = android.os.SystemClock.elapsedRealtime() + 5000
            do {
                android.os.SystemClock.sleep(250)
                val bitmap = instrumentation.uiAutomation.takeScreenshot()
                if (bitmap != null) {
                    try {
                        if (previousBitmap == null || !bitmap.sameAs(previousBitmap)) {
                            output.outputStream().use {
                                assertTrue(bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it))
                            }
                            assertTrue("Screenshot file is empty", output.length() > 0)
                            return
                        }
                    } finally { bitmap.recycle() }
                }
            } while (android.os.SystemClock.elapsedRealtime() < deadline)
            fail("Screenshot did not advance to " + name)
        } finally { previousBitmap?.recycle() }
    }

    @Test
    fun wishListSearchAndScreenEvidence() {
        val second = JSONObject().put("id", 992L).put("title", "SECOND TEST WISH")
            .put("category", "Бусад").put("timeline", "Тест")
        val seed = JSONArray(prefs.getString("wishes_json", "[]")).put(second)
        assertTrue(prefs.edit().putString("wishes_json", seed.toString()).commit())
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            captureScreen("mobile-home", "МИНИЙ ХҮСЭЛ")
            scenario.onActivity { activity ->
                clickButton(activity, "Хүслүүд")
                assertLabel(activity, "БҮХ ХҮСЭЛ")
                assertTrue(descendants(activity.window.decorView).filterIsInstance<Button>()
                    .first { it.text.toString() == "♡  Хүслүүд" }.isSelected)
                assertLabel(activity, "SECOND TEST WISH")
            }
            captureScreen("mobile-wishes", "БҮХ ХҮСЭЛ", "mobile-home")
            scenario.onActivity { activity ->
                val search = descendants(activity.window.decorView).filterIsInstance<android.widget.EditText>()
                    .first { it.hint.toString().contains("Хүслээ хайх") }
                assertEquals(View.VISIBLE, search.visibility)
                search.setText("SECOND TEST")
                assertLabel(activity, "SECOND TEST WISH")
                assertFalse(descendants(activity.window.decorView).filterIsInstance<TextView>()
                    .any { it.text.toString().contains("UI TEST WISH") })
            }
            captureScreen("mobile-search", "SECOND TEST WISH", "mobile-wishes")
        }
    }

    @Test
    fun oldDesktopPreferenceMigratesWithoutChangingWishData() {
        val oldWishes = prefs.getString("wishes_json", "")
        assertTrue(prefs.edit().putBoolean("desktop_mode", true).commit())
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                assertLabel(activity, "ХҮСЛИЙН САМБАР")
                assertLabel(activity, "МИНИЙ ХҮСЭЛ")
                assertLabel(activity, "UI TEST WISH")
                assertFalse(descendants(activity.window.decorView).filterIsInstance<Button>()
                    .any { it.text.toString().contains("DESKTOP", true) || it.text.toString().contains("▣ MOBILE") })
            }
            assertFalse(prefs.contains("desktop_mode"))
            scenario.recreate()
            scenario.onActivity { activity -> assertLabel(activity, "МИНИЙ ХҮСЭЛ") }
            assertEquals(oldWishes, prefs.getString("wishes_json", ""))
        }
    }

    @Test
    fun mobileAiOpensConversationForSelectedWish() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val label = descendants(activity.window.decorView).filterIsInstance<TextView>()
                    .first { it.text.toString().contains("AI ҮЙЛДЛИЙН ЗӨВЛӨХ") }
                var candidate: View? = label
                while (candidate != null && !candidate.isClickable) candidate = candidate.parent as? View
                assertNotNull("AI card not clickable", candidate)
                assertTrue(candidate!!.performClick())
            }
            assertTrue("AI dialog did not open", device.wait(Until.hasObject(By.text("Хүслийн AI зөвлөх")), 10000))
            val settings = device.wait(Until.findObject(By.textContains("AI тохиргоо")), 10000)
            assertNotNull("Separate settings missing", settings)
            settings!!.click()
            assertTrue(device.wait(Until.hasObject(By.text("AI холболтын тохиргоо")), 10000))
            assertTrue(device.wait(Until.hasObject(By.textContains("HTTPS серверийн хаяг")), 10000))
            device.findObject(By.text("Болих")).click()
            assertTrue(device.wait(Until.hasObject(By.text("Хүслийн AI зөвлөх")), 10000))
            assertFalse(prefs.contains("wish_chat_server"))
            assertTrue("Send button absent", device.wait(Until.hasObject(By.text("Илгээх")), 10000) ||
                device.wait(Until.hasObject(By.textContains("AI-д асуултаа бичнэ үү")), 3000))
            device.pressBack()
            assertTrue("Wish editor not restored", device.wait(Until.hasObject(By.textContains("ХҮСЛЭЭ УРЛАХ")), 10000))
            device.pressBack()
            assertEquals("UI TEST WISH", JSONArray(prefs.getString("wishes_json", "[]")).getJSONObject(0).getString("title"))
        }
    }

    @Test
    fun aiProposalAcceptsStepsWithoutBlankOrInvalidOverwrite() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val fields = mapOf(
                    "title" to android.widget.EditText(activity).apply { setText("Original wish") },
                    "goal" to android.widget.EditText(activity).apply { setText("Original goal") },
                    "actionSteps" to android.widget.EditText(activity).apply { setText("Original step") }
                )
                val method = MainActivity::class.java.getDeclaredMethod("validatedWishProposal", JSONObject::class.java, Map::class.java).apply { isAccessible = true }
                val proposal = JSONObject().put("title", "").put("goal", "New goal")
                    .put("actionSteps", JSONArray(listOf("First step", "Second step")))
                    .put("unknown", "Ignored")
                val changes = method.invoke(activity, proposal, fields) as Map<*, *>
                assertEquals(mapOf("goal" to "New goal", "actionSteps" to "First step\nSecond step"), changes)
                assertEquals("Original wish", fields["title"]!!.text.toString())
                val invalid = JSONObject().put("goal", 42).put("actionSteps", JSONArray(listOf("Bad\nstep")))
                assertTrue((method.invoke(activity, invalid, fields) as Map<*, *>).isEmpty())
            }
        }
    }

    @Test
    fun lessonReadStatusCanBeSavedAndUndone() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                clickButton(activity, "Хичээл")
                assertLabel(activity, "0/16")
                val detail = MainActivity::class.java.getDeclaredMethod("showLessonDetail", Int::class.javaPrimitiveType!!).apply { isAccessible = true }
                detail.invoke(activity, 0)
            }
            val mark = device.wait(Until.findObject(By.text("Уншсан гэж тэмдэглэх")), 10000)
            assertNotNull("Read toggle missing", mark)
            mark!!.click()
            instrumentation.waitForIdleSync()
            assertTrue(prefs.getStringSet("read_lessons", emptySet())!!.contains("0"))
            val undo = device.wait(Until.findObject(By.textContains("Уншсан • Буцаах")), 10000)
            assertNotNull("Undo read toggle missing", undo)
            undo!!.click()
            instrumentation.waitForIdleSync()
            assertFalse(prefs.getStringSet("read_lessons", emptySet())!!.contains("0"))
            device.pressBack()
            scenario.onActivity { activity -> assertLabel(activity, "0/16") }
        }
    }

    @Test
    fun newWishAiEntryOpensDraftAndCancelKeepsSavedWishes() {
        val before = prefs.getString("wishes_json", "")
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                clickButton(activity, "Хүслүүд")
                clickButton(activity, "AI-аар шинэ хүсэл бүтээх")
            }
            assertTrue(device.wait(Until.hasObject(By.text("Хүслийн AI зөвлөх")), 10000))
            device.pressBack()
            assertTrue(device.wait(Until.hasObject(By.textContains("ШИНЭ ХҮСЭЛ")), 10000))
            device.pressBack()
            instrumentation.waitForIdleSync()
            assertEquals(before, prefs.getString("wishes_json", ""))
        }
    }

    @Test
    fun cancelledPhotoRemovalPreservesSavedPhoto() {
        val photo = java.io.File(instrumentation.targetContext.filesDir, "test-wish-photo.png")
        val bitmap = android.graphics.Bitmap.createBitmap(32,32,android.graphics.Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(android.graphics.Color.GREEN)
        photo.outputStream().use { assertTrue(bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)) }
        bitmap.recycle()
        val uri = android.net.Uri.fromFile(photo).toString()
        val wishes = JSONArray(prefs.getString("wishes_json","[]"))
        wishes.getJSONObject(0).put("imageUris", JSONArray(listOf(uri)))
        assertTrue(prefs.edit().putString("wishes_json", wishes.toString()).commit())
        try {
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                scenario.onActivity { activity ->
                    val load = MainActivity::class.java.getDeclaredMethod("load").apply { isAccessible = true }
                    @Suppress("UNCHECKED_CAST")
                    val item = (load.invoke(activity) as List<MainActivity.Wish>).first()
                    assertEquals(listOf(uri), item.imageUris)
                    val edit = MainActivity::class.java.getDeclaredMethod("editWish", MainActivity.Wish::class.java, Boolean::class.javaPrimitiveType!!).apply { isAccessible = true }
                    edit.invoke(activity, item, false)
                }
                val remove = device.wait(Until.findObject(By.textContains("Сонгосон зургаас хасах")), 10000)
                assertNotNull("Remove photo button missing", remove)
                remove!!.click()
                val first = device.wait(Until.findObject(By.text("1. Зураг")), 10000)
                assertNotNull(first)
                first!!.click()
                assertTrue(device.wait(Until.hasObject(By.textContains("0/5")),10000))
                device.pressBack()
                instrumentation.waitForIdleSync()
                assertEquals(uri, JSONArray(prefs.getString("wishes_json","[]")).getJSONObject(0).getJSONArray("imageUris").getString(0))
                assertTrue(photo.exists())
                val decoded = android.graphics.BitmapFactory.decodeFile(photo.absolutePath)
                assertNotNull(decoded)
                decoded?.recycle()
            }
        } finally { photo.delete() }
    }

    @Test
    fun actionPlanCheckboxPersistsProgress() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                clickButton(activity, "Бүх алхмыг нээх")
            }
            val step = device.wait(Until.findObject(By.textContains("TEST STEP ONE")), 10000)
            assertNotNull("Action step missing", step)
            step!!.click()
            instrumentation.waitForIdleSync()
            val saved = JSONArray(prefs.getString("wishes_json", "[]")).getJSONObject(0)
            assertEquals(0, saved.getJSONArray("completedSteps").getInt(0))
            device.pressBack()
            scenario.recreate()
            scenario.onActivity { activity -> assertLabel(activity, "50%") }
        }
    }

    @Test
    fun backupRestoresChatWithoutDuplicatingOrRemovingLocalMessages() {
        fun exchange(question: String, answer: String): JSONArray = JSONArray()
            .put(JSONObject().put("role", "user").put("content", question))
            .put(JSONObject().put("role", "assistant").put("content", answer))
        fun combine(first: JSONArray, second: JSONArray): JSONArray = JSONArray().apply {
            for (i in 0 until first.length()) put(first.getJSONObject(i))
            for (i in 0 until second.length()) put(second.getJSONObject(i))
        }
        val shared = exchange("TEST question", "TEST answer")
        val local = exchange("Local question", "Local answer")
        val imported = exchange("Imported question", "Imported answer")
        val key = "wish_chat_991"
        assertTrue(prefs.edit().putString(key, combine(shared, imported).toString()).commit())
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val create = MainActivity::class.java.getDeclaredMethod("createBackup").apply { isAccessible = true }
                val restore = MainActivity::class.java.getDeclaredMethod("restoreBackup", JSONObject::class.java).apply { isAccessible = true }
                val backup = create.invoke(activity) as JSONObject
                assertEquals(4, backup.getJSONObject("wishChats").getJSONArray("991").length())
                assertTrue(prefs.edit().putString(key, combine(shared, local).toString()).commit())
                restore.invoke(activity, backup)
                restore.invoke(activity, backup)
                val history = JSONArray(prefs.getString(key, "[]"))
                assertEquals(6, history.length())
                assertEquals("Local question", history.getJSONObject(2).getString("content"))
                assertEquals("Imported question", history.getJSONObject(4).getString("content"))
                assertEquals("UI TEST WISH", JSONArray(prefs.getString("wishes_json", "[]")).getJSONObject(0).getString("title"))
            }
        }
    }

    @Test
    fun alarmReceiverKeepsHourlyEnabledAndIgnoresDisabledOrDeleted() {
        val context = instrumentation.targetContext
        val manager = context.getSystemService(Context.ALARM_SERVICE) as android.app.AlarmManager
        val notices = context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
        fun entry(id: Int, enabled: Boolean, hourly: Boolean) = JSONObject()
            .put("id", id).put("wish", "SYNTHETIC ALARM").put("hour", 8)
            .put("minute", 15).put("enabled", enabled).put("hourly", hourly)
            .put("repeatDays", JSONArray()).put("gratitude", "Test")
        fun intent(id: Int) = android.content.Intent(context, AlarmReceiver::class.java)
            .putExtra("alarmId", id).putExtra("wish", "SYNTHETIC ALARM")
        fun pending(id: Int) = android.app.PendingIntent.getBroadcast(context, id, intent(id),
            android.app.PendingIntent.FLAG_NO_CREATE or android.app.PendingIntent.FLAG_IMMUTABLE)
        val hourlyId = 81001
        val oneTimeId = 81002
        val disabledId = 81003
        val deletedId = 81004
        val ids = listOf(hourlyId, oneTimeId, disabledId, deletedId)
        try {
            assertTrue(prefs.edit().putString("alarms_json", JSONArray()
                .put(entry(hourlyId, true, true)).put(entry(oneTimeId, true, false))
                .put(entry(disabledId, false, true)).toString()).commit())
            instrumentation.runOnMainSync {
                for (id in ids) AlarmReceiver().onReceive(context, intent(id))
            }
            instrumentation.waitForIdleSync()
            val saved = JSONArray(prefs.getString("alarms_json", "[]"))
            assertTrue("Hourly alarm stopped after first fire", saved.getJSONObject(0).getBoolean("enabled"))
            assertFalse("One-time alarm did not turn off", saved.getJSONObject(1).getBoolean("enabled"))
            assertFalse(saved.getJSONObject(2).getBoolean("enabled"))
            assertNotNull("Hourly next PendingIntent missing", pending(hourlyId))
            assertNull("Disabled alarm rescheduled", pending(disabledId))
            assertNull("Deleted alarm rescheduled", pending(deletedId))
            val visible = notices.activeNotifications.map { it.id }
            assertTrue("Hourly notification missing", hourlyId in visible)
            assertTrue("One-time notification missing", oneTimeId in visible)
            assertFalse("Disabled alarm produced notification", disabledId in visible)
            assertFalse("Deleted alarm produced notification", deletedId in visible)
        } finally {
            for (id in ids) {
                pending(id)?.let { manager.cancel(it); it.cancel() }
                notices.cancel(id)
            }
        }
    }

    @Test
    fun alarmPermissionsPanelReportsThreeCapabilities() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val method = MainActivity::class.java.getDeclaredMethod("showAlarms").apply { isAccessible = true }
                method.invoke(activity)
            }
            val button = device.wait(Until.findObject(By.desc("Сэрүүлгийн зөвшөөрөл нээх")), 10000)
            assertNotNull("Alarm permissions entry missing", button)
            assertTrue("Permission button label incorrect", button!!.text.equals("Зөвшөөрөл", ignoreCase = true))
            button.click()
            assertTrue(device.wait(Until.hasObject(By.text("Сэрүүлгийн зөвшөөрөл")), 10000))
            assertTrue(device.wait(Until.hasObject(By.textContains("Мэдэгдэл:")), 10000))
            assertTrue(device.wait(Until.hasObject(By.textContains("Яг цагийн сэрүүлэг:")), 10000))
            assertTrue(device.wait(Until.hasObject(By.textContains("Түгжээтэй дэлгэц:")), 10000))
            assertTrue(device.wait(Until.hasObject(By.textContains("Бодит ажиллагааг утсан дээр")), 10000))
            device.pressBack()
        }
    }

    @Test
    fun oneMinuteTestAlarmDoesNotChangeSavedSchedule() {
        val context = instrumentation.targetContext
        val manager = context.getSystemService(Context.ALARM_SERVICE) as android.app.AlarmManager
        val notices = context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
        val original = JSONArray().put(JSONObject().put("id", 9123).put("wish","UI TEST WISH")
            .put("hour",8).put("minute",15).put("enabled",false).put("repeatDays",JSONArray())).toString()
        assertTrue(prefs.edit().putString("alarms_json", original).commit())
        val intent = android.content.Intent(context, AlarmReceiver::class.java).setAction(AlarmReceiver.ACTION_TEST)
            .putExtra("alarmId", AlarmReceiver.TEST_ALARM_ID).putExtra("wish","UI TEST WISH")
        try {
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                scenario.onActivity { activity ->
                    val method = MainActivity::class.java.getDeclaredMethod("scheduleTestAlarm").apply { isAccessible = true }
                    assertEquals(true, method.invoke(activity))
                }
                val pending = android.app.PendingIntent.getBroadcast(context, AlarmReceiver.TEST_ALARM_ID, intent,
                    android.app.PendingIntent.FLAG_NO_CREATE or android.app.PendingIntent.FLAG_IMMUTABLE)
                assertNotNull("Test alarm was not scheduled", pending)
                pending?.let { manager.cancel(it); it.cancel() }
                instrumentation.runOnMainSync { AlarmReceiver().onReceive(context, intent) }
                assertEquals(original, prefs.getString("alarms_json",""))
                assertTrue("Test notification missing", notices.activeNotifications.any { it.id == AlarmReceiver.TEST_ALARM_ID })
                assertNull("Test alarm unexpectedly repeats", android.app.PendingIntent.getBroadcast(context,
                    AlarmReceiver.TEST_ALARM_ID, intent, android.app.PendingIntent.FLAG_NO_CREATE or android.app.PendingIntent.FLAG_IMMUTABLE))
            }
        } finally {
            android.app.PendingIntent.getBroadcast(context, AlarmReceiver.TEST_ALARM_ID, intent,
                android.app.PendingIntent.FLAG_NO_CREATE or android.app.PendingIntent.FLAG_IMMUTABLE)?.let { manager.cancel(it); it.cancel() }
            notices.cancel(AlarmReceiver.TEST_ALARM_ID)
        }
    }

    @Test
    fun editedWishRelinksOnlyItsExistingAlarm() {
        val alarm = JSONObject().put("id", 77).put("wish", "UI TEST WISH")
            .put("hour", 9).put("minute", 15).put("enabled", false)
            .put("repeatDays", JSONArray(listOf(2, 4))).put("gratitude", "Old")
        val other = JSONObject(alarm.toString()).put("id", 78).put("wish", "OTHER")
        assertTrue(prefs.edit().putString("alarms_json", JSONArray().put(alarm).put(other).toString()).commit())
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val load = MainActivity::class.java.getDeclaredMethod("load").apply { isAccessible = true }
                @Suppress("UNCHECKED_CAST")
                val before = load.invoke(activity) as List<MainActivity.Wish>
                val old = before.first()
                val updated = old.copy(title = "RENAMED WISH", gratitude = "New")
                val sync = MainActivity::class.java.getDeclaredMethod("syncEditedWishAlarms",
                    MainActivity.Wish::class.java, MainActivity.Wish::class.java, List::class.java).apply { isAccessible = true }
                sync.invoke(activity, old, updated, before)
                val saved = JSONArray(prefs.getString("alarms_json", "[]"))
                val linked = saved.getJSONObject(0)
                assertEquals("RENAMED WISH", linked.getString("wish"))
                assertEquals("New", linked.getString("gratitude"))
                assertEquals(77, linked.getInt("id"))
                assertEquals(9, linked.getInt("hour"))
                assertEquals(15, linked.getInt("minute"))
                assertFalse(linked.getBoolean("enabled"))
                assertEquals("[2,4]", linked.getJSONArray("repeatDays").toString())
                assertEquals("OTHER", saved.getJSONObject(1).getString("wish"))
            }
        }
    }
}
