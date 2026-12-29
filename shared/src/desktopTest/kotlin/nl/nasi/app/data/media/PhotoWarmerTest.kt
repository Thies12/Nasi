package nl.nasi.app.data.media

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PhotoWarmerTest {
    private val done = HashSet<String>()
    private val asked = ArrayList<String>()
    private val failing = HashSet<String>()
    private var allowed = true
    private var busy = false
    private var charging = true

    private fun TestScope.start(photos: MutableStateFlow<List<String>>) {
        val warmer = PhotoWarmer<String>(
            isDone = { it in done },
            make = {
                asked.add(it)
                if (it !in failing) done.add(it)
            },
            mayRead = { allowed },
            busy = { busy },
            mayReadRest = { charging },
            newest = 2,
        )
        backgroundScope.launch { warmer.run(photos) }
        runCurrent()
    }

    @Test fun inOrderAndSkipsWhatIsStored() = runTest {
        done.add("b")
        start(MutableStateFlow(listOf("a", "b", "c")))
        assertEquals(listOf("a", "c"), asked)
    }

    @Test fun waitsWhileNotAllowedOrBusy() = runTest {
        allowed = false
        start(MutableStateFlow(listOf("a")))
        advanceTimeBy(60_000)
        assertEquals(emptyList<String>(), asked)
        allowed = true
        busy = true
        advanceTimeBy(60_000)
        assertEquals(emptyList<String>(), asked)
        busy = false
        advanceTimeBy(6_000)
        assertEquals(listOf("a"), asked)
    }

    @Test fun afterTheNewestOnesOnlyWhileCharging() = runTest {
        charging = false
        val photos = MutableStateFlow(listOf("a", "b", "c"))
        start(photos)
        advanceTimeBy(60_000)
        assertEquals(listOf("a", "b"), asked)
        // Een nieuwe foto hoort bij de nieuwste en wacht niet op de lader.
        photos.value = listOf("nieuw", "a", "b", "c")
        advanceTimeBy(6_000)
        assertEquals(listOf("a", "b", "nieuw"), asked)
        charging = true
        advanceTimeBy(6_000)
        assertEquals(listOf("a", "b", "nieuw", "c"), asked)
    }

    @Test fun newPhotosAreMadeWithoutDoingTheOldOnesAgain() = runTest {
        val photos = MutableStateFlow(listOf("a"))
        start(photos)
        photos.value = listOf("nieuw", "a")
        runCurrent()
        assertEquals(listOf("a", "nieuw"), asked)
    }

    @Test fun backsOffAfterFailuresAndGivesUpAfterThreeTries() = runTest {
        failing.addAll(listOf("a", "b"))
        start(MutableStateFlow(listOf("a", "b", "c")))
        assertEquals(listOf("a"), asked)
        advanceTimeBy(5_001)
        assertEquals(listOf("a", "b"), asked)
        advanceTimeBy(10_000)
        assertEquals(listOf("a", "b", "c"), asked.take(3))
        advanceTimeBy(60 * 60_000L)
        assertEquals(3, asked.count { it == "a" })
        assertEquals(3, asked.count { it == "b" })
        assertEquals(1, asked.count { it == "c" })
    }

    @Test fun waitingDoublesUpToFiveMinutes() {
        assertEquals(listOf(5_000L, 10_000L, 20_000L), (1..3).map(::backOff))
        assertEquals(300_000L, backOff(100))
    }
}
