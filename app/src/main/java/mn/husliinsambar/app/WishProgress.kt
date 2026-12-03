package mn.husliinsambar.app

/**
 * Pure progress calculation shared by the home dashboard and wish cards.
 * Invalid and duplicate completed-step indexes are ignored.
 */
object WishProgress {
    fun percent(totalSteps: Int, completedIndexes: List<Int>): Int {
        if (totalSteps <= 0) return 0
        val completedCount = completedIndexes.filter { it in 0 until totalSteps }.toSet().size
        return (completedCount * 100) / totalSteps
    }
}
