package de.teutonstudio.ccaeroworks.cockpittest

import com.mred231.aeroworks.content.controls.console.ConsoleBlockEntity
import de.teutonstudio.ccaeroworks.compat.aeroworks.AeroworksDeskAccess
import de.teutonstudio.ccaeroworks.compat.aeroworks.AeroworksDeskService
import de.teutonstudio.ccaeroworks.radarcompat.access.RadarDeskStateAccess
import de.teutonstudio.ccaeroworks.radarcompat.createradar.RadarRuntimeContract
import de.teutonstudio.ccaeroworks.registry.CCBlocks
import de.teutonstudio.ccaeroworks.registry.CCItems
import de.teutonstudio.ccaeroworks.registry.CCModuleTypes
import net.minecraft.commands.Commands
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.network.chat.Component
import net.minecraft.server.MinecraftServer
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.GameType
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.state.properties.BlockStateProperties
import net.neoforged.bus.api.SubscribeEvent
import net.neoforged.fml.ModList
import net.neoforged.fml.common.Mod
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.event.RegisterCommandsEvent
import net.neoforged.neoforge.event.tick.ServerTickEvent
import java.nio.file.Files

/** Explicit opt-in fixtures, usable only in disposable development game directories. */
@Mod("cockpit_compat_test")
class CockpitCompatibilityTest {
    private var serverChecked = false
    init {
        check(java.lang.Boolean.getBoolean("ccaeroworks.cockpitTests"))
        NeoForge.EVENT_BUS.register(this)
    }

    @SubscribeEvent fun commands(event: RegisterCommandsEvent) {
        event.dispatcher.register(Commands.literal("cockpit_compat_test").requires { it.hasPermission(4) }.executes {
            val result = verify(it.source.server)
            it.source.sendSuccess({ Component.literal(result) }, false)
            1
        })
    }

    @SubscribeEvent fun tick(event: ServerTickEvent.Post) {
        if (java.lang.Boolean.getBoolean("ccaeroworks.cockpitServerTest") && !serverChecked) {
            check(!event.server.isSingleplayer)
            val result = verify(event.server)
            Files.writeString(java.nio.file.Path.of(System.getProperty("ccaeroworks.cockpitResultFile")), result)
            serverChecked = true
            event.server.halt(false)
            return
        }
        if (GraphStudioExportTest.enabled) {
            val player = event.server.playerList.players.firstOrNull() ?: return
            GraphStudioExportTest.serverTick(event.server.overworld(), player)
            return
        }
        if (!java.lang.Boolean.getBoolean("ccaeroworks.cockpitClientTest") || clientReady) return
        val player = event.server.playerList.players.firstOrNull() ?: return
        check(event.server.isSingleplayer)
        val result = verify(event.server)
        if (java.lang.Boolean.getBoolean("ccaeroworks.cockpitOverlayTest")) {
            ConsolePackClientTest.placeConsoles(event.server.overworld())
        }
        player.setGameMode(GameType.SPECTATOR)
        player.connection.teleport(0.5, 102.5, 7.5, 180f, 28f)
        Files.writeString(java.nio.file.Path.of(System.getProperty("ccaeroworks.cockpitResultFile")), result)
        clientReady = true
    }

    companion object {
        @Volatile var clientReady = false

        fun verify(server: MinecraftServer): String {
            val level = server.overworld()
            val contract = RadarRuntimeContract.inspect(CockpitCompatibilityTest::class.java.classLoader)
            val items = listOf(CCItems.SMALL_DISPLAY, CCItems.LARGE_DISPLAY,
                CCItems.ADVANCED_SMALL_DISPLAY, CCItems.ADVANCED_LARGE_DISPLAY)
            val types = listOf(CCModuleTypes.TWO_DIGIT, CCModuleTypes.THREE_DIGIT,
                CCModuleTypes.ADVANCED_TWO_DIGIT, CCModuleTypes.ADVANCED_THREE_DIGIT)
            for (x in -6..6) for (z in -2..8) {
                level.setBlockAndUpdate(BlockPos(x, 99, z), Blocks.SMOOTH_STONE.defaultBlockState())
            }
            for (i in items.indices) {
                val pos = BlockPos(-3 + i * 2, 100, 0)
                level.setChunkForced(pos.x shr 4, pos.z shr 4, true)
                level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState())
                val state = CCBlocks.COMPUTER_CONTROL_DESK.get().defaultBlockState()
                    .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH)
                level.setBlockAndUpdate(pos, state)
                val desk = level.getBlockEntity(pos) as ConsoleBlockEntity
                val slot = desk.freeMounts(types[i]).first { it.target().socket() == 2 }.target().socket()
                check(desk.mount(slot, ItemStack(items[i].get())))
                check(AeroworksDeskService.setDisplayNumber(desk, slot, 42.0, false).trim() == "42")
                check(AeroworksDeskAccess.display(desk, slot)!!.text.trim() == "42")
                if (contract == RadarRuntimeContract.State.LEGACY_MONITOR) {
                    check(desk is RadarDeskStateAccess)
                    val cls = Class.forName("com.happysg.radar.block.datalink.DataLinkBlockItem")
                    val method = cls.declaredMethods.single { it.name == "getFilterTarget" }.also { it.isAccessible = true }
                    val target = method.invoke(null, desk, state)
                    if (i >= 2) {
                        val kind = checkNotNull(target).javaClass.getDeclaredField("kind").also { it.isAccessible = true }
                        check(kind.get(target).toString() == "MONITOR") { "Unexpected native target for variant $i" }
                    } else {
                        check(target == null) { "Normal displays must not become radar endpoints" }
                    }
                } else if (contract == RadarRuntimeContract.State.MODERN_MONITOR) {
                    check(desk is RadarDeskStateAccess)
                    val endpoint = de.teutonstudio.ccaeroworks.radarcompat.createradar.ModernRadarBridge.static(
                        "api.datalink.RadarDataLinkRegistry", "find", level, pos)
                    check((endpoint != null) == (i >= 2)) { "Modern endpoint tier classification failed" }
                } else {
                    check(desk !is RadarDeskStateAccess) { "Legacy radar mixin applied to unsupported API" }
                }
                val saved = desk.saveWithoutMetadata(level.registryAccess())
                level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState())
                level.setBlockAndUpdate(pos, state)
                val restored = level.getBlockEntity(pos) as ConsoleBlockEntity
                restored.loadWithComponents(saved, level.registryAccess())
                check(AeroworksDeskAccess.display(restored, slot)!!.text.trim() == "42")
                restored.notifyUpdate()
            }
            KineticTelemetryCompatibilityTest.verify(level)
            val modern = if (contract == RadarRuntimeContract.State.MODERN_MONITOR) ModernRadarCompatibilityTest.verify(level) else ""
            val versions = listOf("teutonlib", "sable", "simulated", "create_radar").associateWith {
                ModList.get().getModContainerById(it).map { mod -> mod.modInfo.version.toString() }.orElse("absent")
            }
            return "PASS actual signed rotor RPM/freshness; four display variants: mount, setDisplayNumber(42), NBT reload; radar=$contract; $modern; $versions"
        }
    }
}
