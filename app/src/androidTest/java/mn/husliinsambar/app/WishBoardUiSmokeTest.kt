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
        assertTrue(prefs.edit().clear().putBoolean("desktop_mode", false)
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

    @Test
    fun switchDesktopMobileAndRestoreMode() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                assertLabel(activity, "ХҮСЛИЙН САМБАР")
                assertLabel(activity, "UI TEST WISH")
                clickButton(activity, "DESKTOP")
                assertLabel(activity, "МИНИЙ САМБАР")
                assertLabel(activity, "AI ҮЙЛДЛИЙН ЗӨВЛӨХ")
            }
            assertTrue(prefs.getBoolean("desktop_mode", false))
            scenario.recreate()
            scenario.onActivity { activity ->
                assertLabel(activity, "МИНИЙ САМБАР")
                clickButton(activity, "MOBILE")
                assertLabel(activity, "МИНИЙ ХҮСЭЛ")
            }
            assertFalse(prefs.getBoolean("desktop_mode", true))
        }
    }

    @Test
    fun desktopAiOpensConversationForSelectedWish() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                clickButton(activity, "DESKTOP")
                clickButton(activity, "AI зөвлөх нээх")
            }
            assertTrue("AI dialog did not open", device.wait(Until.hasObject(By.text("Хүслийн AI зөвлөх")), 10000))
            assertTrue("Send button absent", device.wait(Until.hasObject(By.text("Илгээх")), 10000) ||
                device.wait(Until.hasObject(By.textContains("AI-д асуултаа бичнэ үү")), 3000))
            device.pressBack()
            assertTrue("Wish editor not restored", device.wait(Until.hasObject(By.textContains("ХҮСЛЭЭ УРЛАХ")), 10000))
            device.pressBack()
            assertEquals("UI TEST WISH", JSONArray(prefs.getString("wishes_json", "[]")).getJSONObject(0).getString("title"))
        }
    }
}
