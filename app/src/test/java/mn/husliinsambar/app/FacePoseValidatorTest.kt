package mn.husliinsambar.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FacePoseValidatorTest {
    @Test fun acceptsFaceAtMinimumUsefulSize() {
        assertTrue(FacePoseValidator.isLargeEnough(200, 200, 500, 500))
    }

    @Test fun rejectsFaceThatIsTooSmallInFrame() {
        assertFalse(FacePoseValidator.isLargeEnough(100, 100, 500, 500))
    }

    @Test fun rejectsInvalidDimensions() {
        assertFalse(FacePoseValidator.isLargeEnough(0, 100, 500, 500))
        assertFalse(FacePoseValidator.isLargeEnough(100, 100, 0, 500))
    }
}
