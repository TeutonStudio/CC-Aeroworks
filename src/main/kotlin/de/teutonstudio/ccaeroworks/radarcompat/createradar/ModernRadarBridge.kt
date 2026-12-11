package de.teutonstudio.ccaeroworks.radarcompat.createradar

import com.mred231.aeroworks.content.controls.console.ConsoleBlockEntity
import de.teutonstudio.ccaeroworks.radarcompat.compat.aeroworks.RadarDeskAccess
import de.teutonstudio.ccaeroworks.radarcompat.display.RadarDisplaySnapshot
import de.teutonstudio.ccaeroworks.radarcompat.display.RadarLinkStatus
import net.minecraft.core.BlockPos
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.ListTag
import net.minecraft.nbt.Tag
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.entity.BlockEntity
import net.minecraft.world.level.block.entity.BlockEntityType
import java.lang.reflect.Method
import java.lang.reflect.Modifier
import java.lang.reflect.Proxy

/** 5.1.1 adapter. Native registries own links; native monitors own filtering and packet state. */
object ModernRadarBridge {
    private const val ROOT = "com.happysg.radar."
    private val loader get() = ModernRadarBridge::class.java.classLoader
    val enabled: Boolean by lazy { RadarRuntimeContract.inspect(loader) == RadarRuntimeContract.State.MODERN_MONITOR }

    fun register() {
        val provider = type("api.datalink.RadarDataLinkProvider")
        val endpoint = type("api.datalink.RadarDataLinkEndpoint")
        val endpointType = type("api.datalink.RadarDataLinkEndpointType")
        val monitor = endpointType.getField("MONITOR").get(null)
        val instance = Proxy.newProxyInstance(loader, arrayOf(provider)) { proxy, method, args ->
            when (method.name) {
                "find" -> {
                    val level = args!![0] as Level
                    val pos = args[1] as BlockPos
                    val desk = if (level.hasChunkAt(pos)) level.getBlockEntity(pos) as? ConsoleBlockEntity else null
                    if (desk != null && RadarDeskAccess.hasRadarCapableDisplay(desk)) {
                        endpoint.getConstructor(BlockPos::class.java, endpointType).newInstance(pos, monitor)
                    } else null
                }
                "toString" -> "CC-Aeroworks 5.1.1 monitor endpoints"
                "hashCode" -> System.identityHashCode(proxy)
                "equals" -> proxy === args?.firstOrNull()
                else -> null
            }
        }
        type("api.datalink.RadarDataLinkRegistry").getMethod("register", provider).invoke(null, instance)
    }

    fun newMonitor(level: Level, pos: BlockPos): BlockEntity {
        fun registry(owner: String): Any {
            val holder = type(owner).getField("MONITOR").get(null)
            return call(holder, "get")!!
        }
        val block = registry("registry.ModBlocks") as Block
        return (type("block.monitor.MonitorBlockEntity").getConstructor(
            BlockEntityType::class.java, BlockPos::class.java, net.minecraft.world.level.block.state.BlockState::class.java
        ).newInstance(registry("registry.ModBlockEntityTypes"), pos, block.defaultBlockState()) as BlockEntity).also { it.setLevel(level) }
    }

    /** No world insertion, link mutation or native monitor tick; all data remains a transient projection. */
    fun snapshot(level: ServerLevel, desk: ConsoleBlockEntity, filtererPos: BlockPos, group: Any, nativeEndpoint: Boolean): RadarDisplaySnapshot {
        val monitor = newMonitor(level, if (nativeEndpoint) desk.blockPos else filtererPos)
        val infos = call(monitor, "buildRadarInfos", level, group) as List<*>
        field(monitor, "radarInfos", infos)
        val detection = group.javaClass.getField("detectionTag").get(group) as CompoundTag
        field(monitor, "filter", static("block.behavior.networks.config.DetectionConfig", "fromTag", detection.copy()))
        field(monitor, "selectedEntity", group.javaClass.getField("selectedTargetId").get(group))
        field(monitor, "radarPos", infos.firstOrNull()?.let { call(it, "pos") })
        call(monitor, "updateCacheServerOrClient")
        val tag = CompoundTag()
        call(monitor, "write", tag, level.registryAccess(), true)
        tag.remove("Controller") // The virtual client monitor owns its display surface.
        tag.putInt("Size", 1)
        val tracks = tag.getCompound("tracks").copy()
        // Bound the native payload identically for legacy and modern consumers.
        val entries = tracks.getList("tracks", Tag.TAG_COMPOUND.toInt())
        if (entries.size > RadarDisplaySnapshot.MAX_SYNCED_TRACKS) {
            tracks.put("tracks", ListTag().also { bounded -> entries.take(RadarDisplaySnapshot.MAX_SYNCED_TRACKS).forEach { bounded.add(it.copy()) } })
            tag.put("tracks", tracks.copy())
        }
        val running = infos.filterNotNull().filter { call(it, "running") == true }
        val primary = running.firstOrNull() ?: infos.firstOrNull()
        val radarPos = primary?.let { call(it, "pos") as BlockPos }
        val range = running.filterNotNull().maxOfOrNull { (call(it, "range") as Number).toDouble() } ?: 0.0
        return RadarDisplaySnapshot(
            connected = true, operational = running.isNotEmpty() && range > 0,
            radarPos = radarPos, range = range, detectionTag = detection.copy(),
            selectedTrackId = tag.getString("SelectedEntity").takeIf(String::isNotEmpty),
            nativeTracks = tracks, trackCount = tracks.getList("tracks", Tag.TAG_COMPOUND.toInt()).size,
            updatedAt = level.gameTime,
            status = if (infos.isEmpty()) RadarLinkStatus.RADAR_NOT_ASSIGNED else if (running.isEmpty()) RadarLinkStatus.RADAR_STOPPED else RadarLinkStatus.ACTIVE,
            nativeMonitorState = tag
        )
    }

    fun hydrate(monitor: BlockEntity, state: CompoundTag) {
        call(monitor, "read", state.copy(), monitor.level!!.registryAccess(), true)
    }

    fun call(receiver: Any, name: String, vararg args: Any?): Any? = invoke(receiver.javaClass, receiver, name, args)
    fun static(owner: String, name: String, vararg args: Any?): Any? = invoke(type(owner), null, name, args)
    fun type(name: String): Class<*> = Class.forName(ROOT + name, true, loader)

    private fun invoke(type: Class<*>, receiver: Any?, name: String, args: Array<out Any?>): Any? {
        var current: Class<*>? = type
        while (current != null) {
            val method = current.declaredMethods.firstOrNull {
                it.name == name && Modifier.isStatic(it.modifiers) == (receiver == null) && it.parameterCount == args.size &&
                    it.parameterTypes.zip(args).all { (p, a) -> a == null && !p.isPrimitive || a != null && boxed(p).isInstance(a) }
            }
            if (method != null) {
                check(method.trySetAccessible()) { "Cannot access $method" }
                return try { method.invoke(receiver, *args) } catch (e: java.lang.reflect.InvocationTargetException) { throw e.targetException }
            }
            current = current.superclass
        }
        throw NoSuchMethodException("${type.name}.$name/${args.size}")
    }

    private fun boxed(type: Class<*>): Class<*> = when(type) {
        java.lang.Boolean.TYPE -> java.lang.Boolean::class.java
        java.lang.Integer.TYPE -> java.lang.Integer::class.java
        java.lang.Float.TYPE -> java.lang.Float::class.java
        java.lang.Double.TYPE -> java.lang.Double::class.java
        java.lang.Long.TYPE -> java.lang.Long::class.java
        else -> type
    }

    private fun field(receiver: Any, name: String, value: Any?) {
        val field = receiver.javaClass.getDeclaredField(name)
        check(field.trySetAccessible())
        field.set(receiver, value)
    }
}
