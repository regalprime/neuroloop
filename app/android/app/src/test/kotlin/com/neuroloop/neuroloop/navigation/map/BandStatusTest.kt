package com.neuroloop.neuroloop.navigation.map

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BandStatusTest {

    private fun input(
        link: BandLinkState? = BandLinkState.READY,
        open: Boolean? = null,
        running: Boolean = false,
        preview: Boolean = false,
        installing: String? = null,
        forceStop: Boolean = false,
        hasKey: Boolean = true,
    ) = BandStatusInput(
        link = link,
        linkDetail = null,
        bandAppOpen = open,
        running = running,
        hasPreview = preview,
        status = "Đang dẫn đường",
        installing = installing,
        waitingForceStop = forceStop,
        hasKey = hasKey,
    )

    @Test
    fun connectedIdleWithClosedAppShowsWatchFaceAndOffersLaunch() {
        val h = BandStatus.hero(input(open = null))
        assertEquals(StatusTone.GOOD, h.tone)
        assertEquals(BandScreenKind.WATCH_FACE, h.screen)
        assertEquals(HeroAction.LAUNCH_ON_BAND, h.primary)
    }

    @Test
    fun connectedIdleWithOpenAppMirrorsWaitScreen() {
        val h = BandStatus.hero(input(open = true))
        assertEquals(BandScreenKind.WAITING, h.screen)
        assertEquals(HeroAction.NONE, h.primary)
    }

    @Test
    fun runningWithPreviewShowsLiveFrameAndStop() {
        val h = BandStatus.hero(input(running = true, preview = true, open = true))
        assertEquals(BandScreenKind.LIVE, h.screen)
        assertEquals(HeroAction.STOP, h.primary)
        assertEquals(HeroAction.NONE, h.secondary)
    }

    @Test
    fun runningButUserLeftBandAppOffersReopen() {
        val h = BandStatus.hero(input(running = true, preview = true, open = false))
        assertEquals(BandScreenKind.WATCH_FACE, h.screen)
        assertEquals(HeroAction.STOP, h.primary)
        assertEquals(HeroAction.LAUNCH_ON_BAND, h.secondary)
        assertEquals(StatusTone.WORKING, h.tone)
    }

    @Test
    fun runningBeforeFirstFrameShowsBandWaitScreen() {
        val h = BandStatus.hero(input(running = true, preview = false, open = true))
        assertEquals(BandScreenKind.WAITING, h.screen)
    }

    @Test
    fun runningWithoutLinkIsAProblem() {
        val h = BandStatus.hero(input(link = BandLinkState.NO_DEVICE, running = true, preview = true))
        assertEquals(StatusTone.PROBLEM, h.tone)
        assertEquals(BandScreenKind.OFF, h.screen)
        assertEquals(HeroAction.STOP, h.primary)
    }

    @Test
    fun notInstalledInstallsWhenKeyKnownElsePicksLog() {
        assertEquals(HeroAction.INSTALL, BandStatus.hero(input(link = BandLinkState.APP_NOT_INSTALLED)).primary)
        val noKey = BandStatus.hero(input(link = BandLinkState.APP_NOT_INSTALLED, hasKey = false))
        assertEquals(HeroAction.PICK_LOG, noKey.primary)
        assertEquals(BandScreenKind.NOT_INSTALLED, noKey.screen)
    }

    @Test
    fun disconnectedOpensMiFitness() {
        for (link in listOf(BandLinkState.NO_DEVICE, BandLinkState.NEED_PERMISSION, BandLinkState.ERROR)) {
            val h = BandStatus.hero(input(link = link))
            assertEquals(link.name, HeroAction.OPEN_MI_FITNESS, h.primary)
            assertEquals(HeroAction.RECHECK, h.secondary)
            assertEquals(BandScreenKind.OFF, h.screen)
            assertEquals(StatusTone.PROBLEM, h.tone)
        }
    }

    @Test
    fun checkingShowsConnectingWithoutActions() {
        for (link in listOf(null, BandLinkState.CONNECTING)) {
            val h = BandStatus.hero(input(link = link))
            assertEquals(BandScreenKind.CONNECTING, h.screen)
            assertEquals(HeroAction.NONE, h.primary)
            assertEquals(StatusTone.WORKING, h.tone)
        }
    }

    @Test
    fun installAndForceStopTakePriorityOverLink() {
        val busy = BandStatus.hero(input(link = BandLinkState.READY, installing = "Đang cài… 40%"))
        assertEquals(HeroAction.NONE, busy.primary)
        assertEquals("Đang cài… 40%", busy.detail)
        val stop = BandStatus.hero(input(link = BandLinkState.READY, forceStop = true))
        assertEquals(HeroAction.FORCE_STOP, stop.primary)
        assertEquals(HeroAction.INSTALL, stop.secondary)
    }

    @Test
    fun directLinkProblemsPointToTheRightFix() {
        assertEquals(HeroAction.PICK_LOG, BandStatus.hero(input(link = BandLinkState.NEED_KEY)).primary)
        assertEquals(HeroAction.PICK_LOG, BandStatus.hero(input(link = BandLinkState.AUTH_FAILED)).primary)
        assertEquals(HeroAction.FORCE_STOP, BandStatus.hero(input(link = BandLinkState.BAND_BUSY)).primary)
    }
}

class SetupChecklistTest {

    @Test
    fun bandStepsFollowLinkState() {
        val notInstalled = SetupChecklist.steps(true, true, true, BandLinkState.APP_NOT_INSTALLED)
        assertTrue(notInstalled.first { it.kind == SetupKind.BAND_CONNECTED }.done)
        assertFalse(notInstalled.first { it.kind == SetupKind.BAND_APP }.done)
        assertEquals(4, notInstalled.count { it.done })
        assertTrue(SetupChecklist.visible(notInstalled, BandLinkState.APP_NOT_INSTALLED))
    }

    @Test
    fun hiddenWhenEverythingDone() {
        val all = SetupChecklist.steps(true, true, true, BandLinkState.READY)
        assertTrue(all.all { it.done })
        assertFalse(SetupChecklist.visible(all, BandLinkState.READY))
    }

    @Test
    fun noFlickerWhileStillChecking() {
        val checking = SetupChecklist.steps(true, true, true, BandLinkState.CONNECTING)
        assertFalse("band check in progress must not pop the checklist", SetupChecklist.visible(checking, BandLinkState.CONNECTING))
        val missingPermission = SetupChecklist.steps(false, true, true, null)
        assertTrue(SetupChecklist.visible(missingPermission, null))
    }
}
