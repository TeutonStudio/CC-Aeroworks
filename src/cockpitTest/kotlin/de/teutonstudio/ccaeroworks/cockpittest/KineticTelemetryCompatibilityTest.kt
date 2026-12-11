package de.teutonstudio.ccaeroworks.cockpittest

import com.simibubi.create.api.registry.CreateBuiltInRegistries
import com.simibubi.create.content.kinetics.base.KineticBlockEntity
import com.simibubi.create.content.redstone.displayLink.DisplayLinkBlockEntity
import com.simibubi.create.content.redstone.displayLink.DisplayLinkContext
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ServerLevel
import net.minecraft.network.chat.Component
import net.minecraft.world.level.block.entity.BlockEntity
import net.minecraft.world.level.block.state.properties.BlockStateProperties

object KineticTelemetryCompatibilityTest {
    fun verify(level: ServerLevel) {
        val shaftPos = BlockPos(-5, 100, 8)
        level.setBlockAndUpdate(shaftPos, BuiltInRegistries.BLOCK.get(ResourceLocation.parse("create:speedometer")).defaultBlockState())
        val shaft = level.getBlockEntity(shaftPos) as KineticBlockEntity
        val linkPos = shaftPos.above()
        level.setBlockAndUpdate(linkPos, BuiltInRegistries.BLOCK.get(ResourceLocation.parse("create:display_link")).defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP))
        val link = level.getBlockEntity(linkPos) as DisplayLinkBlockEntity
        link.activeSource = CreateBuiltInRegistries.DISPLAY_SOURCE.get(ResourceLocation.fromNamespaceAndPath("create", "kinetic_speed"))
        check(link.activeSource != null)
        val context = DisplayLinkContext(level, link)
        check(context.sourceBlockEntity === shaft) { "Native Display Link did not resolve its kinetic source" }
        val target = level.getBlockEntity(BlockPos(-3, 100, 0))!!
        link.target(target.blockPos)
        val runtime = Class.forName("de.teutonstudio.ccaeroworks.telemetry.TelemetryRuntime")
        val instance = runtime.getField("INSTANCE").get(null)
        val accept = runtime.getMethod("accept", BlockEntity::class.java, DisplayLinkContext::class.java, List::class.java)
        val sources = runtime.getMethod("describeSources", BlockEntity::class.java)
        var previousId: Any? = null
        for (rpm in listOf(-128f, 0f, 64f)) {
            shaft.speed = rpm
            accept.invoke(instance, target, context, listOf(Component.literal("deliberately wrong formatted 999 RPM")))
            val source = (sources.invoke(instance, target) as Map<*, *>).values.single() as Map<*, *>
            check(source["sourceType"] == "create:kinetic_speed" && source["kind"] == "kinetic_speed")
            check(source["supported"] == true && source["stale"] == false && source["ageTicks"] == 0L)
            check((source["value"] as Map<*, *>)["rpm"] == rpm.toDouble())
            check(previousId == null || previousId == source["id"])
            previousId = source["id"]
        }
        // The Heli polls faster than Create's passive 100-tick refresh. Sampling a valid
        // native link must observe a changed shaft without accepting another text packet.
        (level.levelData as net.minecraft.world.level.storage.ServerLevelData).gameTime = level.gameTime + 20
        shaft.speed = -42f
        val polled = (sources.invoke(instance, target) as Map<*, *>).values.single() as Map<*, *>
        check(polled["id"] == previousId && (polled["ageTicks"] as Number).toLong() == 0L)
        check((polled["value"] as Map<*, *>)["rpm"] == -42.0)
        link.target(target.blockPos.offset(1, 0, 0))
        (level.levelData as net.minecraft.world.level.storage.ServerLevelData).gameTime = level.gameTime + 11
        val old = (sources.invoke(instance, target) as Map<*, *>).values.single() as Map<*, *>
        check((old["ageTicks"] as Number).toLong() == 11L)
    }
}
