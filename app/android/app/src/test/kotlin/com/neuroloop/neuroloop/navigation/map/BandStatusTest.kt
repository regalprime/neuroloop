package com.neuroloop.neuroloop.navigation.map

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BandStatusTest {

    // Mi Fitness quốc tế không cho app chưa được Xiaomi duyệt dùng kênh interconnect → nối thẳng
    // Chưa có key + Mi Fitness không đưa vòng tay → đường duy nhất là file log (không bắt người dùng chờ Mi Fitness mãi)
    @Test
    fun miFitnessRefusalWithoutKeyAsksForLog() {
        for (link in listOf(BandLinkState.NO_DEVICE, BandLinkState.NEED_PERMISSION, BandLinkState.ERROR)) {
            val h = BandStatus.hero(input(link = link, hasKey = false))
            assertEquals(link.name, HeroAction.PICK_LOG, h.primary)
            assertEquals(link.name, HeroAction.RECHECK, h.secondary)
            assertTrue(h.detail!!, h.detail!!.contains("file log"))
        }
    }

    @Test
    fun directModeBusyBandExplainsForceStop() {
        val h = BandStatus.hero(input(link = BandLinkState.BAND_BUSY, direct = true))
        assertEquals("Mi Fitness đang giữ vòng tay", h.title)
        assertEquals(HeroAction.FORCE_STOP, h.primary)
        assertEquals(HeroAction.RECHECK, h.secondary)
        assertTrue(h.detail!!.contains("Buộc dừng"))
    }

    @Test
    fun busyBandDuringNavigationOffersForceStop() {
        val h = BandStatus.hero(input(link = BandLinkState.BAND_BUSY, running = true, direct = true))
        assertEquals(HeroAction.STOP, h.primary)
        assertEquals(HeroAction.FORCE_STOP, h.secondary)
    }

    @Test
    fun directReadyIdleOffersReopeningMiFitness() {
        val h = BandStatus.hero(input(link = BandLinkState.READY, direct = true))
        assertEquals(HeroAction.LAUNCH_ON_BAND, h.primary)
        assertEquals(HeroAction.OPEN_MI_FITNESS, h.secondary)
    }

    private fun input(
        link: BandLinkState? = BandLinkState.READY,
        open: Boolean? = null,
        running: Boolean = false,
        preview: Boolean = false,
        installing: String? = null,
        forceStop: Boolean = false,
        hasKey: Boolean = true,
        direct: Boolean = false,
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
        directMode = direct,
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
    fun directModeConnectStepAsksToForceStopMiFitness() {
        val steps = SetupChecklist.steps(true, true, true, BandLinkState.BAND_BUSY, "bận", direct = true)
        val connect = steps.first { it.kind == SetupKind.BAND_CONNECTED }
        assertEquals("Buộc dừng Mi Fitness", connect.actionLabel)
        assertTrue(connect.detail, connect.detail.contains("nối thẳng"))
        assertTrue(steps.first { it.kind == SetupKind.BAND_APP }.blocked)
    }

    @Test
    fun withoutKeyConnectStepPicksLogInsteadOfWaitingForMiFitness() {
        val steps = SetupChecklist.steps(true, true, true, BandLinkState.NO_DEVICE, "Mi Fitness chưa kết nối vòng tay", hasKey = false)
        val connect = steps.first { it.kind == SetupKind.BAND_CONNECTED }
        assertEquals("Chọn file log Mi Fitness", connect.actionLabel)
        assertEquals(SetupChecklist.NEED_LOG_DETAIL, connect.detail)
        assertEquals("the Mi Fitness hint is misleading here", null, connect.hint)
        assertTrue(SetupChecklist.needsLog(BandLinkState.NO_DEVICE, hasKey = false, direct = false))
        assertFalse(SetupChecklist.needsLog(BandLinkState.NO_DEVICE, hasKey = true, direct = false))
        assertFalse(SetupChecklist.needsLog(BandLinkState.CONNECTING, hasKey = false, direct = false))
        assertFalse(SetupChecklist.needsLog(BandLinkState.READY, hasKey = false, direct = false))
    }

    @Test
    fun miFitnessModeKeepsDefaultConnectStep() {
        val connect = SetupChecklist.steps(true, true, true, BandLinkState.NO_DEVICE).first { it.kind == SetupKind.BAND_CONNECTED }
        assertEquals(null, connect.actionLabel)
        assertEquals(SetupKind.BAND_CONNECTED.detail, connect.detail)
    }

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

    @Test
    fun connectStepShowsReasonAndInstallWaitsForIt() {
        val steps = SetupChecklist.steps(true, true, true, BandLinkState.NO_DEVICE, "Mi Fitness chưa kết nối vòng tay")
        val connect = steps.first { it.kind == SetupKind.BAND_CONNECTED }
        val install = steps.first { it.kind == SetupKind.BAND_APP }
        assertEquals("Mi Fitness chưa kết nối vòng tay", connect.hint)
        assertTrue("install cannot work before the band is reachable", install.blocked)
        assertFalse(connect.blocked)
    }

    @Test
    fun installStepOpensOnceBandIsReachable() {
        val steps = SetupChecklist.steps(true, true, true, BandLinkState.APP_NOT_INSTALLED, "x")
        val install = steps.first { it.kind == SetupKind.BAND_APP }
        assertFalse(install.blocked)
        assertEquals(null, steps.first { it.kind == SetupKind.BAND_CONNECTED }.hint)
    }
}

class LinkRouteTest {

    @Test
    fun miFitnessRefusalWithKeyFallsBackToDirect() {
        for (s in listOf(BandLinkState.NO_DEVICE, BandLinkState.NEED_PERMISSION, BandLinkState.ERROR)) {
            assertTrue(s.name, LinkRoute.shouldFallBackToDirect(s, hasKey = true, viaMiFitness = true))
        }
    }

    @Test
    fun noFallbackWithoutKeyOrWhenAlreadyDirectOrWorking() {
        assertFalse(LinkRoute.shouldFallBackToDirect(BandLinkState.NO_DEVICE, hasKey = false, viaMiFitness = true))
        assertFalse(LinkRoute.shouldFallBackToDirect(BandLinkState.NO_DEVICE, hasKey = true, viaMiFitness = false))
        for (s in listOf(BandLinkState.READY, BandLinkState.APP_NOT_INSTALLED, BandLinkState.CONNECTING)) {
            assertFalse(s.name, LinkRoute.shouldFallBackToDirect(s, hasKey = true, viaMiFitness = true))
        }
    }

    @Test
    fun directUsedWhenUserChoseItOrMiFitnessRefused() {
        assertTrue(LinkRoute.useDirect(hasKey = true, userDirect = true, miFitnessBlocked = false))
        assertTrue(LinkRoute.useDirect(hasKey = true, userDirect = false, miFitnessBlocked = true))
        assertFalse(LinkRoute.useDirect(hasKey = true, userDirect = false, miFitnessBlocked = false))
        assertFalse(LinkRoute.useDirect(hasKey = false, userDirect = true, miFitnessBlocked = true))
    }
}
