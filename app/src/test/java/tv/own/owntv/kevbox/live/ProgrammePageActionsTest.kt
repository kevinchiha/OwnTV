// KevBox Live fork only: this file does not exist upstream (ahXN00/OwnTV).
package tv.own.owntv.kevbox.live

import org.junit.Assert.assertEquals
import org.junit.Test
import tv.own.owntv.features.epg.PageAction
import tv.own.owntv.features.epg.ProgrammeTime

class ProgrammePageActionsTest {

    @Test
    fun noProgrammeOffersRecording() {
        assertEquals(listOf(PageAction.WATCH_FROM_START), programmePageActions(ProgrammeTime.PAST))
        assertEquals(listOf(PageAction.WATCH, PageAction.WATCH_FROM_START), programmePageActions(ProgrammeTime.NOW))
        assertEquals(listOf(PageAction.REMIND), programmePageActions(ProgrammeTime.LATER))
    }
}
