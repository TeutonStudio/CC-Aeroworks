package de.teutonstudio.ccaeroworks.cockpittest

import com.mred231.aeroworks.content.controls.console.ConsoleBlockEntity
import de.teutonstudio.ccaeroworks.radarcompat.access.RadarDeskStateAccess
import de.teutonstudio.ccaeroworks.radarcompat.createradar.ModernRadarBridge as Bridge
import de.teutonstudio.ccaeroworks.radarcompat.display.*
import de.teutonstudio.ccaeroworks.display.DisplayBindings
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.component.DataComponents
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.nbt.CompoundTag
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.InteractionHand
import net.minecraft.world.entity.EntityType
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.component.CustomData
import net.minecraft.world.item.context.UseOnContext
import net.minecraft.world.level.block.entity.BlockEntity
import net.minecraft.world.level.block.state.properties.BlockStateProperties
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.Vec3
import net.neoforged.neoforge.common.util.FakePlayerFactory
import net.neoforged.neoforge.items.ItemStackHandler

/** Exercises original 5.1.1 native links, two radars, scanning, filtering and monitor packet state. */
object ModernRadarCompatibilityTest {
    fun verify(level: ServerLevel): String {
        de.teutonstudio.ccaeroworks.config.CCServerConfig.debugRadar.set(true)
        val desk = level.getBlockEntity(BlockPos(3, 100, 0)) as ConsoleBlockEntity
        val filterPos = BlockPos(8, 100, 4)
        val radarPositions = listOf(BlockPos(12, 100, -8), BlockPos(20, 100, -8))
        val filterer = place(level, filterPos, "network_filterer")
        val radars = radarPositions.map { place(level, it, "plane_radar") }
        radars.forEach { link(level, filterPos, it.blockPos) }
        link(level, filterPos, desk.blockPos)
        val registryEndpoint = Bridge.static("api.datalink.RadarDataLinkRegistry", "find", level, desk.blockPos)
        check(registryEndpoint != null && Bridge.call(registryEndpoint, "type").toString() == "MONITOR")
        val network = Bridge.static("block.behavior.networks.NetworkData", "get", level)!!
        check(Bridge.call(network, "getFiltererForEndpoint", level.dimension(), desk.blockPos) == filterPos)
        val group = Bridge.call(network, "getGroup", level.dimension(), filterPos)!!
        check((Bridge.static("api.network.RadarNetworkApi", "getRadarPositions", level, desk.blockPos) as Collection<*>).size == 2)
        val inventory = Bridge.call(filterer, "getItemHandler") as ItemStackHandler
        val settings = CompoundTag().apply {
            listOf("animal", "mob", "autoTarget", "lineSight").forEach { putBoolean(it, true) }
            listOf("player", "contraption", "sable", "projectile", "item").forEach { putBoolean(it, false) }
        }
        val filter = item("radar_filter_item")
        filter.set(DataComponents.CUSTOM_DATA, CustomData.of(CompoundTag().apply { put("detection", settings) }))
        inventory.setStackInSlot(0, filter)
        Bridge.call(filterer, "applyFiltersToNetwork")
        for (x in -2..2) for (z in -4..2) {
            level.setChunkForced(x, z, true)
            level.getChunk(x, z)
        }
        val target = EntityType.PIG.create(level)!!
        target.setNoAi(true); target.setNoGravity(true)
        target.setPos(16.0, 101.0, -36.0)
        check(level.addFreshEntity(target))
        check(level.getEntitiesOfClass(net.minecraft.world.entity.Entity::class.java, target.boundingBox.inflate(2.0)).contains(target)) { "Fixture target chunk was not accessible to native radar scanning" }
        var snapshot: RadarDisplaySnapshot? = null
        repeat(80) {
            (level.levelData as net.minecraft.world.level.storage.ServerLevelData).gameTime = level.gameTime + 1
            radars.forEach { Bridge.call(it, "tick") }
            Bridge.static("block.controller.networkcontroller.NetworkFiltererBlockEntity", "tick", level, filterPos, filterer.blockState, filterer)
            snapshot = Bridge.snapshot(level, desk, filterPos, group, true)
        }
        val active = checkNotNull(snapshot)
        check(active.operational) { "Modern radar snapshot not operational: $active" }
        check(active.nativeMonitorState!!.getList("Radars", 10).size == 2) { "Both radar states must survive native serialization" }
        check(active.trackCount > 0) { "Real radars did not produce filtered tracks: native=${radars.map { Bridge.call(it, "getTracks") }} public=${Bridge.static("api.network.RadarNetworkApi", "getContacts", level, desk.blockPos)} packet=${active.nativeMonitorState}" }
        val contacts = Bridge.static("api.network.RadarNetworkApi", "getContacts", level, desk.blockPos) as Collection<*>
        val contact = contacts.filterNotNull().first { Bridge.call(it, "getId") == target.stringUUID }
        val track = Bridge.static("block.radar.track.RadarContactTrackAdapter", "toTrack", contact, level.gameTime)!!
        Bridge.call(filterer, "receiveSelectedTargetFromMonitor", track, emptyList<Any>())
        snapshot = Bridge.snapshot(level, desk, filterPos, group, true)
        check(snapshot!!.selectedTrackId == target.stringUUID)
        val virtual = Bridge.newMonitor(level, desk.blockPos)
        val facingProperty = virtual.blockState.properties.first { it.name == "facing" }
        @Suppress("UNCHECKED_CAST")
        virtual.blockState = virtual.blockState.setValue(facingProperty as net.minecraft.world.level.block.state.properties.Property<Direction>, RadarDisplayOrientation.effectiveFacing(desk, 2))
        Bridge.hydrate(virtual, snapshot!!.nativeMonitorState!!)
        check((Bridge.call(virtual, "getRadarSnapshots") as List<*>).size == 2)
        val projection = Bridge.static("block.monitor.MonitorProjection", "create", virtual)!!
        val point = Bridge.call(projection, "project", target.position())!!
        check((Bridge.call(point, "xOffset") as Number).toDouble().isFinite())
        (desk as RadarDeskStateAccess).ccaeroworks_setRadarSnapshot(snapshot)
        DisplayBindings.set(desk, 2, RadarDisplayBindings.binding(RadarSourceKey(level.dimension().location(), desk.blockPos)))
        Bridge.call(filterer, "receiveSelectedTargetFromMonitor", null, emptyList<Any>())
        val displayType = RadarDisplayType.LARGE
        val u = .5 + (Bridge.call(point, "xOffset") as Number).toDouble() * displayType.nativeSurfaceScale / (displayType.displayType.surfaceWidthParts / 16.0)
        val v = .5 + (Bridge.call(point, "zOffset") as Number).toDouble() * displayType.nativeSurfaceScale / (displayType.displayType.surfaceHeightParts / 16.0)
        RadarTargetSelection.handle(desk, RadarSourceKey(level.dimension().location(), desk.blockPos), de.teutonstudio.ccaeroworks.display.DeskDisplayInput(
            action = de.teutonstudio.ccaeroworks.network.DisplayPointerAction.TAP.eventName,
            touch = de.teutonstudio.ccaeroworks.display.DeskDisplayTouch(2, "display", "test", 1, 1, 100, 100, u, v), isEnd = true))
        check((Bridge.static("api.network.RadarNetworkApi", "getSelectedContact", level, desk.blockPos) as java.util.Optional<*>).isPresent) { "Native projected touch did not select contact" }
        desk.notifyUpdate()
        // Native link teardown must remove the endpoint without a parallel CC link table.
        level.setBlockAndUpdate(desk.blockPos.above(), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState())
        check(Bridge.call(network, "getFiltererForEndpoint", level.dimension(), desk.blockPos) == null)
        // Restore the physical link so the real client can render and compare the snapshot.
        link(level, filterPos, desk.blockPos)
        // A second screen shares the ingress across the real desk multiblock. Its
        // surface stays visible while the native physical Data Link sits on the ingress.
        val blank = de.teutonstudio.ccaeroworks.registry.CCBlocks.COMPUTER_CONTROL_DESK.get().defaultBlockState()
            .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH)
        level.setBlockAndUpdate(BlockPos(4, 100, 0), blank)
        level.setBlockAndUpdate(BlockPos(5, 100, 0), blank)
        val observer = level.getBlockEntity(BlockPos(5, 100, 0)) as ConsoleBlockEntity
        val assembly = de.teutonstudio.ccaeroworks.multiblock.ConsoleAssemblyRuntime.id(level, desk.blockPos) ?: java.util.UUID.randomUUID()
        for (x in 3..5) {
            checkNotNull(de.teutonstudio.ccaeroworks.multiblock.ConsoleAssemblyRuntime.access(level, BlockPos(x, 100, 0)))
                .ccaeroworks_setAssemblyId(assembly)
            (level.getBlockEntity(BlockPos(x, 100, 0)) as ConsoleBlockEntity).notifyUpdate()
        }
        de.teutonstudio.ccaeroworks.multiblock.ConsoleMultiblockManager.invalidate(level)
        check(observer.mount(2, ItemStack(de.teutonstudio.ccaeroworks.registry.CCItems.ADVANCED_LARGE_DISPLAY.get())))
        check(DisplayBindings.set(observer, 2, RadarDisplayBindings.binding(RadarSourceKey(level.dimension().location(), desk.blockPos))))
        check(RadarSourceRegistry.resolveSnapshot(observer, RadarSourceKey(level.dimension().location(), desk.blockPos)) != null)
        observer.notifyUpdate()
        return "native 5.1.1 links, two radars, scanning, filtering, projected touch selection, packet hydration and cleanup"
    }
    private fun item(id: String) = ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("create_radar", id)))
    private fun place(level: ServerLevel, pos: BlockPos, id: String): BlockEntity {
        var state = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("create_radar", id)).defaultBlockState()
        if (state.hasProperty(BlockStateProperties.FACING)) state = state.setValue(BlockStateProperties.FACING, Direction.SOUTH)
        else if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) state = state.setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH)
        level.setBlockAndUpdate(pos, state)
        return checkNotNull(level.getBlockEntity(pos)).also { it.onLoad() }
    }
    private fun link(level: ServerLevel, source: BlockPos, target: BlockPos) {
        val player = FakePlayerFactory.getMinecraft(level)
        player.setItemInHand(InteractionHand.MAIN_HAND, item("data_link"))
        player.isShiftKeyDown = false
        for (pos in listOf(source, target)) {
            player.setPos(pos.center.add(0.0, 2.0, 0.0))
            check(player.mainHandItem.useOn(UseOnContext(player, InteractionHand.MAIN_HAND,
                BlockHitResult(pos.center.add(0.0, 0.5, 0.0), Direction.UP, pos, false))).consumesAction())
        }
        check(level.getBlockEntity(target.above()) != null)
    }
}
