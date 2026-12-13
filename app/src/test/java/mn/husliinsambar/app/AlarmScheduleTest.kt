package mn.husliinsambar.app
import java.util.Calendar
import java.util.TimeZone
import org.junit.Assert.*
import org.junit.Test

class AlarmScheduleTest {
    private fun at(day: Int, hour: Int, minute: Int, second: Int = 0) =
        Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear(); set(2026, Calendar.DECEMBER, day, hour, minute, second)
        }
    @Test fun hourlyBeforeMinuteStaysInHour() {
        assertEquals(at(13,10,30).timeInMillis, AlarmSchedule.next(at(13,10,20),0,30,emptyList(),true).timeInMillis)
    }
    @Test fun hourlyCrossesMidnight() {
        assertEquals(at(14,0,15).timeInMillis, AlarmSchedule.next(at(13,23,15,1),0,15,emptyList(),true).timeInMillis)
    }
    @Test fun oneTimeKeepsExistingBehavior() {
        assertEquals(at(14,9,0).timeInMillis, AlarmSchedule.next(at(13,10,0),9,0,emptyList(),false).timeInMillis)
    }
    @Test fun weeklySelectsFutureDay() {
        assertEquals(at(15,9,0).timeInMillis, AlarmSchedule.next(at(13,10,0),9,0,listOf(Calendar.TUESDAY),false).timeInMillis)
    }
    @Test fun hourlyNeverReturnsCurrentMinute() {
        assertEquals(at(13,11,0).timeInMillis, AlarmSchedule.next(at(13,10,0),0,0,emptyList(),true).timeInMillis)
    }
}
