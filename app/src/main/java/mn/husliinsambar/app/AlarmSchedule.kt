package mn.husliinsambar.app
import java.util.Calendar

object AlarmSchedule {
    fun next(now: Calendar, hour: Int, minute: Int, days: List<Int>, hourly: Boolean): Calendar {
        require(hour in 0..23 && minute in 0..59)
        val candidate = (now.clone() as Calendar).apply {
            if (!hourly) set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (hourly) {
            if (candidate.timeInMillis <= now.timeInMillis) candidate.add(Calendar.HOUR_OF_DAY, 1)
            return candidate
        }
        for (offset in 0..7) {
            val test = (candidate.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, offset) }
            if ((days.isEmpty() || test.get(Calendar.DAY_OF_WEEK) in days) && test.timeInMillis > now.timeInMillis) return test
        }
        throw IllegalArgumentException("Invalid repeat days")
    }
}
