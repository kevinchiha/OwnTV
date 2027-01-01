// KevBox Live fork only: this file does not exist upstream (ahXN00/OwnTV).
package tv.own.owntv.kevbox.live

import tv.own.owntv.features.epg.PageAction
import tv.own.owntv.features.epg.ProgrammeTime
import tv.own.owntv.features.epg.pageActions

private val RECORDING = setOf(PageAction.RECORD, PageAction.RECORD_SERIES, PageAction.RECORD_FROM_CATCHUP)

/** The buttons of the Program details / Archive page: upstream's, without recording, which KevBox Live does not do. */
internal fun programmePageActions(time: ProgrammeTime): List<PageAction> = pageActions(time).filterNot { it in RECORDING }
