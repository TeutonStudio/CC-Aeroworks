package de.teutonstudio.ccaeroworks.radarcompat.display

import net.minecraft.core.BlockPos
import net.minecraft.nbt.CompoundTag
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RadarDisplaySnapshotTest {
    @Test fun modernNativeStateIsCopiedAndAffectsContentIdentity() {
        val native = CompoundTag().apply { putString("SelectedEntity", "target"); putInt("RadarCount", 2) }
        val original = RadarDisplaySnapshot(true, true, BlockPos.ZERO, 128.0, CompoundTag(), "target",
            CompoundTag(), 0, 20, RadarLinkStatus.ACTIVE, nativeMonitorState = native)
        val received = RadarDisplaySnapshot.fromTag(original.toTag(), 22)
        assertEquals(native, received.nativeMonitorState)
        assertTrue(original.sameContentAs(received))
        received.nativeMonitorState!!.putInt("RadarCount", 3)
        assertFalse(original.sameContentAs(received))
        assertEquals(2, native.getInt("RadarCount"))
    }

    @Test
    fun roundTripUsesClientReceiptTimeInsteadOfComparingServerAndClientClocks() {
        val original = RadarDisplaySnapshot(
            true, true, BlockPos(17, 69, 19), 20.0, CompoundTag(), null,
            CompoundTag(), 0, 25_000L, RadarLinkStatus.ACTIVE
        )
        val received = RadarDisplaySnapshot.fromTag(original.toTag(), 100L)
        assertEquals(original.radarPos, received.radarPos)
        assertTrue(received.sameContentAs(original))
        assertTrue(RadarDisplaySnapshot.isFresh(received, 120L))
        assertFalse(RadarDisplaySnapshot.isFresh(received, 121L))
        assertFalse(RadarDisplaySnapshot.isFresh(received, 99L))
    }

    @Test
    fun inactiveSnapshotSurvivesSynchronizationWithoutBecomingActive() {
        val original = RadarDisplaySnapshot.disconnected(25_000L, RadarLinkStatus.RADAR_NOT_ASSIGNED)
        val received = RadarDisplaySnapshot.fromTag(original.toTag(), 100L)
        assertEquals(RadarLinkStatus.RADAR_NOT_ASSIGNED, received.status)
        assertFalse(RadarDisplaySnapshot.isFresh(received, 100L))
    }
}
