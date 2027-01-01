package shiroikuma.sosa.sk

import org.junit.Assert.assertEquals
import org.junit.Test

/** The order of the pills in the share dialog. */
class ShareTest {
    @Test fun aNewDestinationTakesThePlaceOfTheOldOne() {
        assertEquals(listOf("a", "new", "c"), SkShareTargets.moved(listOf("a", "old", "c"), "old", "new"))
        assertEquals(listOf("a", "new"), SkShareTargets.moved(listOf("new", "a", "old"), "old", "new"))
        assertEquals(listOf("a", "b"), SkShareTargets.moved(listOf("a", "b"), "b", "b"))
    }

    @Test fun theAccessIsAskedForAtAStartByHand() {
        val main = "android.intent.action.MAIN"; val view = "android.intent.action.VIEW"
        assertEquals(listOf(true, false, true, false), listOf(
            startedByHand(anew = false, firstInProcess = true, action = main), // the launcher
            startedByHand(anew = false, firstInProcess = true, action = view), // a PDF from another app
            startedByHand(anew = true, firstInProcess = true, action = view), // the recent apps, after the process has ended
            startedByHand(anew = true, firstInProcess = false, action = main), // a screen made anew
        ))
    }

    @Test fun aNewTargetStandsFirst() = assertEquals(listOf("new", "a", "b"), SkShareTargets.moved(listOf("a", "new", "b"), null, "new"))

    @Test fun whatIsNotShownNowKeepsItsPlace() {
        // "x" and "y" do not take what is shared now: "x" stays first, "y" behind the one it followed
        assertEquals(listOf("x", "c", "a", "y", "b"), SkShareTargets.merged(listOf("x", "a", "y", "b", "c"), listOf("c", "a", "b")))
        assertEquals(listOf("a", "b"), SkShareTargets.merged(emptyList(), listOf("a", "b")))
    }
}
