package de.teutonstudio.ccaeroworks.cockpittest

import net.minecraft.client.Minecraft
import net.minecraft.client.Screenshot
import net.neoforged.api.distmarker.Dist
import net.neoforged.bus.api.SubscribeEvent
import net.neoforged.fml.common.EventBusSubscriber
import net.neoforged.neoforge.client.event.ClientTickEvent

@EventBusSubscriber(modid = "cockpit_compat_test", value = [Dist.CLIENT])
object CockpitClientTest {
    private var ticks = 0
    private var captured: String? = null

    @SubscribeEvent @JvmStatic fun tick(event: ClientTickEvent.Post) {
        val mc = Minecraft.getInstance()
        if (GraphStudioExportTest.enabled) {
            if (mc.level == null || mc.player == null) return
            mc.mouseHandler.releaseMouse()
            mc.options.hideGui = true
            val requested = GraphStudioExportTest.screenshot
            if (requested != null && requested != captured) {
                captured = requested
                Screenshot.grab(mc.gameDirectory, "$requested.png", mc.mainRenderTarget) {}
            }
            if (GraphStudioExportTest.finished) mc.stop()
            return
        }
        if (!CockpitCompatibilityTest.clientReady) return
        if (mc.level == null || mc.player == null) return
        mc.mouseHandler.releaseMouse()
        if (ConsolePackClientTest.enabled) {
            ConsolePackClientTest.tick(mc)
            return
        }
        mc.player!!.yRot = 180f
        mc.player!!.xRot = if (ticks >= 160) 34f else 28f
        if (++ticks == 100) {
            mc.options.hideGui = true
            mc.setScreen(null)
            val backend = dev.engine_room.flywheel.impl.BackendManagerImpl.getBackendString()
            if (java.lang.Boolean.getBoolean("ccaeroworks.cockpitFlywheelOff")) check(backend == "flywheel:off")
            java.nio.file.Files.writeString(mc.gameDirectory.toPath().resolve("cockpit-renderer.txt"),
                "backend=$backend; camera=${mc.player!!.position()}; yaw=${mc.player!!.yRot}; pitch=${mc.player!!.xRot}")
        }
        if (ticks == 140) Screenshot.grab(mc.gameDirectory, "cockpit-42.png", mc.mainRenderTarget) {}
        if (ticks == 160) mc.singleplayerServer!!.execute {
            mc.singleplayerServer!!.playerList.players.first().connection.teleport(1.5, 100.8, 2.5, 180f, 34f)
        }
        if (ticks == 220) Screenshot.grab(mc.gameDirectory, "cockpit-42-close.png", mc.mainRenderTarget) {}
        if (ticks == 240) mc.singleplayerServer!!.execute {
            val desk = mc.singleplayerServer!!.overworld().getBlockEntity(net.minecraft.core.BlockPos(1, 100, 0))
                as com.mred231.aeroworks.content.controls.console.ConsoleBlockEntity
            de.teutonstudio.ccaeroworks.compat.aeroworks.AeroworksDeskService.setDisplayColor(desk, 2, 0xFF00FF)
        }
        if (ticks == 280) Screenshot.grab(mc.gameDirectory, "cockpit-42-color.png", mc.mainRenderTarget) {}
        if (ticks == 300) mc.singleplayerServer!!.execute {
            mc.singleplayerServer!!.playerList.players.first().connection.teleport(5.5, 100.8, 2.5, 180f, 34f)
        }
        if (ticks == 360) Screenshot.grab(mc.gameDirectory, "cockpit-radar-native.png", mc.mainRenderTarget) {}
        if (ticks == 400) mc.stop()
    }
}
