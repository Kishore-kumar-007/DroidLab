package com.nammagamingtamil.droidlab.feature.home

import com.nammagamingtamil.droidlab.R
import com.nammagamingtamil.droidlab.core.designsystem.LabBadgeTone
import com.nammagamingtamil.droidlab.feature.archlink.ArchDeviceCard
import com.nammagamingtamil.droidlab.feature.archlink.ArchStatus
import com.nammagamingtamil.droidlab.feature.archlink.ArchViewState
import com.nammagamingtamil.droidlab.feature.audioscope.AudioDevice
import com.nammagamingtamil.droidlab.feature.audioscope.AudioLink
import com.nammagamingtamil.droidlab.feature.audioscope.AudioScopeState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DashboardStateTest {

    @Test fun dashboardGridColumnsFollowWidthBreakpoint() {
        assertEquals(1, dashboardGridColumns(320f))
        assertEquals(1, dashboardGridColumns(360f))
        assertEquals(1, dashboardGridColumns(499f))
        assertEquals(2, dashboardGridColumns(500f))
        assertEquals(2, dashboardGridColumns(520f))
        assertEquals(2, dashboardGridColumns(840f))
    }

    @Test fun mapArchLinkPassiveUiCoversAllStatesAndActions() {
        val off = mapArchLinkPassiveUi(ArchViewState(status = ArchStatus.Off), serviceActive = false)
        assertEquals(R.string.ds_al_off, off.badgeTextRes)
        assertEquals(LabBadgeTone.Neutral, off.tone)
        assertEquals(QuickActionKind.StartArchLink, off.quickAction)
        assertEquals(R.string.ds_al_start, off.quickActionLabelRes)

        val starting = mapArchLinkPassiveUi(ArchViewState(status = ArchStatus.Starting), serviceActive = true)
        assertEquals(R.string.ds_al_starting, starting.badgeTextRes)
        assertEquals(LabBadgeTone.Accent, starting.tone)
        assertEquals(QuickActionKind.StopArchLink, starting.quickAction)
        assertEquals(R.string.ds_al_stop, starting.quickActionLabelRes)

        val runningIdle = mapArchLinkPassiveUi(ArchViewState(status = ArchStatus.Running), serviceActive = true)
        assertEquals(R.string.ds_al_running_idle, runningIdle.badgeTextRes)
        assertEquals(LabBadgeTone.Accent, runningIdle.tone)
        assertEquals(QuickActionKind.StopArchLink, runningIdle.quickAction)

        val runningWithPeers = mapArchLinkPassiveUi(
            state = ArchViewState(
                status = ArchStatus.Running,
                devices = listOf(
                    ArchDeviceCard(id = "p1", name = "Desktop", reachable = true, paired = true),
                    ArchDeviceCard(id = "p2", name = "Laptop", reachable = false, paired = true),
                    ArchDeviceCard(id = "p3", name = "Guest", reachable = true, paired = false),
                ),
            ),
            serviceActive = true,
        )
        assertEquals(R.string.ds_al_running_peers, runningWithPeers.badgeTextRes)
        assertEquals(2, runningWithPeers.badgeArg1)
        assertEquals(2, runningWithPeers.badgeArg2)
        assertEquals(LabBadgeTone.Active, runningWithPeers.tone)
        assertEquals(QuickActionKind.StopArchLink, runningWithPeers.quickAction)
        assertEquals(R.string.ds_al_stop, runningWithPeers.quickActionLabelRes)

        val noNetwork = mapArchLinkPassiveUi(ArchViewState(status = ArchStatus.NoNetwork), serviceActive = true)
        assertEquals(R.string.ds_al_no_network, noNetwork.badgeTextRes)
        assertEquals(LabBadgeTone.Warning, noNetwork.tone)
        assertEquals(QuickActionKind.StopArchLink, noNetwork.quickAction)

        val failed = mapArchLinkPassiveUi(ArchViewState(status = ArchStatus.Failed), serviceActive = false)
        assertEquals(R.string.ds_al_failed, failed.badgeTextRes)
        assertEquals(LabBadgeTone.Error, failed.tone)
        assertEquals(QuickActionKind.StartArchLink, failed.quickAction)
    }

    @Test fun mapAudioScopePassiveUiCoversReadyPermissionAndPassiveStates() {
        val ready = mapAudioScopePassiveUi(
            AudioScopeState(
                status = AudioLink.Ready,
                selected = AudioDevice("1", "Buds", audioConnected = true, supportedCandidate = true),
            ),
        )
        assertEquals(R.string.ds_as_connected, ready.badgeTextRes)
        assertEquals("Buds", ready.badgeArgStr)
        assertEquals(LabBadgeTone.Active, ready.tone)
        assertEquals(QuickActionKind.OpenRoute, ready.quickAction)
        assertEquals(R.string.ds_as_open, ready.quickActionLabelRes)

        val permissionNeeded = mapAudioScopePassiveUi(AudioScopeState(permissionNeeded = true))
        assertEquals(R.string.ds_as_permission, permissionNeeded.badgeTextRes)
        assertEquals(LabBadgeTone.Warning, permissionNeeded.tone)
        assertEquals(QuickActionKind.OpenRoute, permissionNeeded.quickAction)

        val connecting = mapAudioScopePassiveUi(AudioScopeState(status = AudioLink.Connecting))
        assertEquals(R.string.ds_as_connecting, connecting.badgeTextRes)
        assertEquals(LabBadgeTone.Accent, connecting.tone)
        assertEquals(QuickActionKind.OpenRoute, connecting.quickAction)

        val disconnected = mapAudioScopePassiveUi(AudioScopeState(status = AudioLink.Disconnected))
        assertEquals(R.string.ds_as_disconnected, disconnected.badgeTextRes)
        assertEquals(LabBadgeTone.Neutral, disconnected.tone)

        val error = mapAudioScopePassiveUi(AudioScopeState(status = AudioLink.Error))
        assertEquals(R.string.ds_as_disconnected, error.badgeTextRes)
        assertEquals(LabBadgeTone.Error, error.tone)

        val idle = mapAudioScopePassiveUi(AudioScopeState(status = AudioLink.Idle))
        assertEquals(R.string.ds_as_idle, idle.badgeTextRes)
        assertEquals(LabBadgeTone.Neutral, idle.tone)
    }

    @Test fun mapFileLabPassiveUiReflectsAuthorizedFolderCount() {
        val none = mapFileLabPassiveUi(0)
        assertEquals(R.string.ds_fl_no_folders, none.badgeTextRes)
        assertNull(none.badgeArg1)
        assertEquals(LabBadgeTone.Neutral, none.tone)
        assertEquals(QuickActionKind.OpenRoute, none.quickAction)
        assertEquals(R.string.ds_fl_open, none.quickActionLabelRes)

        val three = mapFileLabPassiveUi(3)
        assertEquals(R.string.ds_fl_folders_count, three.badgeTextRes)
        assertEquals(3, three.badgeArg1)
        assertEquals(LabBadgeTone.Active, three.tone)
        assertEquals(QuickActionKind.OpenRoute, three.quickAction)
        assertEquals(R.string.ds_fl_open, three.quickActionLabelRes)
    }

    @Test fun mapSystemLabPassiveUiReflectsChargingLevelAndUnavailable() {
        val charging = mapSystemLabPassiveUi(82, isCharging = true)
        assertEquals(R.string.ds_battery_charging, charging.badgeTextRes)
        assertEquals(82, charging.badgeArg1)
        assertEquals(LabBadgeTone.Active, charging.tone)
        assertEquals(QuickActionKind.OpenRoute, charging.quickAction)
        assertEquals(R.string.ds_sl_inspect, charging.quickActionLabelRes)

        val discharging = mapSystemLabPassiveUi(64, isCharging = false)
        assertEquals(R.string.ds_battery_level, discharging.badgeTextRes)
        assertEquals(64, discharging.badgeArg1)
        assertEquals(LabBadgeTone.Neutral, discharging.tone)

        val lowBattery = mapSystemLabPassiveUi(12, isCharging = false)
        assertEquals(R.string.ds_battery_level, lowBattery.badgeTextRes)
        assertEquals(12, lowBattery.badgeArg1)
        assertEquals(LabBadgeTone.Warning, lowBattery.tone)

        val unavailable = mapSystemLabPassiveUi(null, isCharging = false)
        assertEquals(R.string.ds_battery_unavailable, unavailable.badgeTextRes)
        assertNull(unavailable.badgeArg1)
        assertEquals(LabBadgeTone.Neutral, unavailable.tone)
        assertEquals(QuickActionKind.OpenRoute, unavailable.quickAction)
    }

    @Test fun mapNotiFlowAndFocusOsQuickActionsArePureAndSafe() {
        assertEquals(QuickActionKind.GrantNotiAccess, mapNotiFlowQuickAction(false, true))
        assertEquals(QuickActionKind.GrantNotiAccess, mapNotiFlowQuickAction(false, null))
        assertEquals(QuickActionKind.ToggleNotiCapture, mapNotiFlowQuickAction(true, false))
        assertEquals(QuickActionKind.ToggleNotiCapture, mapNotiFlowQuickAction(true, true))
        assertEquals(QuickActionKind.None, mapNotiFlowQuickAction(true, null))

        assertEquals(QuickActionKind.OpenRoute, mapFocusOsQuickAction(false))
        assertEquals(QuickActionKind.ToggleFocusPause, mapFocusOsQuickAction(true))
    }
}
