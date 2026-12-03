package mn.husliinsambar.app

import org.junit.Assert.assertEquals
import org.junit.Test

class WishProgressTest {
    @Test fun emptyPlanHasZeroProgress() {
        assertEquals(0, WishProgress.percent(0, listOf(0, 1)))
    }

    @Test fun noCompletedStepsHasZeroProgress() {
        assertEquals(0, WishProgress.percent(5, emptyList()))
    }

    @Test fun partialProgressIsCalculated() {
        assertEquals(40, WishProgress.percent(5, listOf(0, 2)))
    }

    @Test fun duplicateAndInvalidIndexesAreIgnored() {
        assertEquals(40, WishProgress.percent(5, listOf(0, 0, 2, -1, 7)))
    }

    @Test fun completedPlanIsOneHundredPercent() {
        assertEquals(100, WishProgress.percent(5, listOf(0, 1, 2, 3, 4)))
    }
}
