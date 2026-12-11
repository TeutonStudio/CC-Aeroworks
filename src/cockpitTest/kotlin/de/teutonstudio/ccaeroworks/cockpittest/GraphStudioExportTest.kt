package de.teutonstudio.ccaeroworks.cockpittest

import com.google.gson.GsonBuilder
import com.mred231.aeroworks.content.controls.console.ConsoleBlockEntity
import dan200.computercraft.api.filesystem.WritableMount
import dan200.computercraft.shared.ModRegistry
import dan200.computercraft.shared.computer.blocks.ComputerBlockEntity
import dan200.computercraft.shared.computer.core.ComputerFamily
import dan200.computercraft.shared.computer.core.ServerComputer
import dan200.computercraft.shared.peripheral.modem.wired.WiredModemFullBlockEntity
import de.teutonstudio.ccaeroworks.compat.aeroworks.AeroworksDeskAccess
import de.teutonstudio.ccaeroworks.compat.aeroworks.AeroworksDeskService
import de.teutonstudio.ccaeroworks.compat.aeroworks.AeroworksTypes
import de.teutonstudio.ccaeroworks.computer.ComputerConsoleVariant
import de.teutonstudio.ccaeroworks.computer.ConsoleComputers
import de.teutonstudio.ccaeroworks.computer.DeskDisplayInputDispatcher
import de.teutonstudio.ccaeroworks.display.DeskDisplayInput
import de.teutonstudio.ccaeroworks.display.DeskDisplayStrokeSample
import de.teutonstudio.ccaeroworks.display.DeskDisplayTouch
import de.teutonstudio.ccaeroworks.display.DisplayBinding
import de.teutonstudio.ccaeroworks.display.DisplayBindings
import de.teutonstudio.ccaeroworks.display.DisplayTouchAccess
import de.teutonstudio.ccaeroworks.registry.CCItems
import de.teutonstudio.ccaeroworks.registry.CCModuleTypes
import java.nio.ByteBuffer
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardOpenOption.*
import java.security.MessageDigest
import java.util.HexFormat
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.GameType
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.entity.BlockEntity
import net.minecraft.world.level.block.state.properties.BlockStateProperties
import net.neoforged.fml.ModList

/** Moves real browser exports into the two real CraftOS roots of a disposable world. */
object GraphStudioExportTest {
    private val exports = System.getProperty("ccaeroworks.graphstudioExports")?.let(Path::of)
    val enabled: Boolean get() = exports != null

    private class Desk(val block: ConsoleBlockEntity, val slot: Int, val computer: ServerComputer)
    private data class Run(val name: String, val embedded: Boolean, val packed: Boolean)
    private val runs = listOf(Run("wired-lua", false, false), Run("wired-graphpack", false, true),
        Run("embedded-lua", true, false), Run("embedded-graphpack", true, true))
    private lateinit var wired: Desk
    private lateinit var embedded: Desk
    private lateinit var scriptComputer: BlockEntity
    private lateinit var game: Path
    private var stage = 0
    private var ticks = 0
    private var scene: String? = null
    private var sceneAt = 0
    private var drawEndTick = 0
    private val results = linkedMapOf<String, Any>()
    @Volatile var screenshot: String? = null
        private set
    @Volatile var finished = false
        private set

    fun serverTick(level: ServerLevel, player: ServerPlayer) {
        if (finished) return
        if (!::game.isInitialized) {
            check(level.server.isSingleplayer)
            game = Path.of(System.getProperty("ccaeroworks.cockpitResultFile")).parent
            initialize(level, player)
            return
        }
        check(++ticks <= 450) { "GraphStudio: stage $stage timed out (end dispatch tick=$drawEndTick). Terminal: ${terminal(embedded.computer)}" }
        if (stage < runs.size) runExport(player, runs[stage])
        else runTouch(player)
    }

    private fun initialize(level: ServerLevel, player: ServerPlayer) {
        for (x in -2..9) for (z in -5..5) level.setBlockAndUpdate(BlockPos(x, 99, z), Blocks.SMOOTH_STONE.defaultBlockState())
        fun placeDesk(x: Int): Pair<ConsoleBlockEntity, Int> {
            val pos = BlockPos(x, 100, 0)
            val state = AeroworksTypes.controlDeskBlock(ComputerConsoleVariant.DESK.aeroworksPath).defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH)
            level.setBlockAndUpdate(pos, state)
            val desk = level.getBlockEntity(pos) as ConsoleBlockEntity
            val advanced = x != 0
            val type = if (advanced) CCModuleTypes.ADVANCED_THREE_DIGIT else CCModuleTypes.TWO_DIGIT
            val item = if (advanced) CCItems.ADVANCED_LARGE_DISPLAY else CCItems.SMALL_DISPLAY
            val slot = desk.freeMounts(type).first { it.target().socket() == 2 }.target().socket()
            check(desk.mount(slot, ItemStack(item.get())))
            return desk to slot
        }

        val (externalDesk, externalSlot) = placeDesk(0)
        val (embeddedDesk, embeddedSlot) = placeDesk(6)
        ConsoleComputers.install(embeddedDesk, ConsoleComputers.legacyItem(ItemStack.EMPTY, ComputerFamily.ADVANCED))
        embedded = Desk(embeddedDesk, embeddedSlot, checkNotNull(ConsoleComputers.get(embeddedDesk)).createServerComputer())

        val computerPos = BlockPos(0, 100, -3)
        val computerBlock = ModRegistry.Blocks.COMPUTER_NORMAL.get().defaultBlockState()
            .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH)
        level.setBlockAndUpdate(computerPos, computerBlock)
        val external = level.getBlockEntity(computerPos) as ComputerBlockEntity
        val modemBlock = ModRegistry.Blocks.WIRED_MODEM_FULL.get().defaultBlockState()
        val modemPos = BlockPos(0, 100, -1)
        level.setBlockAndUpdate(modemPos, modemBlock)
        level.setBlockAndUpdate(modemPos.north(), modemBlock)
        val modem = level.getBlockEntity(modemPos) as WiredModemFullBlockEntity
        player.setGameMode(GameType.CREATIVE)
        check(modem.use(player).consumesAction()) { "The desk-side modem did not activate" }
        val computerModem = level.getBlockEntity(modemPos.north()) as WiredModemFullBlockEntity
        modem.element.node.connectTo(computerModem.element.node)
        wired = Desk(externalDesk, externalSlot, external.createServerComputer())

        val scriptPos = BlockPos(9, 100, 4)
        val scriptBlock = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("ccvisual:script_computer"))
        check(scriptBlock != Blocks.AIR) { "CCVisual is required for the GraphPack run" }
        level.setBlockAndUpdate(scriptPos, scriptBlock.defaultBlockState())
        scriptComputer = checkNotNull(level.getBlockEntity(scriptPos))
        player.setGameMode(GameType.SPECTATOR)
        moveCamera(player, wired)
    }

    private fun runExport(player: ServerPlayer, run: Run) {
        val desk = if (run.embedded) embedded else wired
        val base = if (run.embedded) "typed-embedded" else "typed-wired"
        val mount = checkNotNull(desk.computer.createRootMount())
        if (ticks == 10) {
            moveCamera(player, desk)
            AeroworksDeskService.setDisplayNumber(desk.block, desk.slot, 0.0, false)
            if (mount.exists("graph-ready.txt")) mount.delete("graph-ready.txt")
            val artifact = exports!!.resolve(base + if (run.packed) ".graphpack" else ".lua")
            val sources = if (run.packed) publish(artifact) else Files.readAllBytes(artifact)
            if (run.name == "wired-lua") verifyLibrary()
            write(mount, "graph-export.lua", sources)
            write(mount, "startup.lua", observer(run.embedded).encodeToByteArray())
            if (desk.computer.isOn) desk.computer.reboot() else desk.computer.turnOn()
            results[run.name] = linkedMapOf("artifactSha256" to digest(Files.readAllBytes(artifact)), "luaSha256" to digest(sources))
        }
        if (ticks <= 25) return
        val verdict = read(mount, "graph-ready.txt")?.takeIf { it.isNotBlank() } ?: return
        check(verdict.startsWith("PASS 1;")) { "${run.name}: $verdict" }
        val live = desk.block.level?.getBlockEntity(desk.block.blockPos) as? ConsoleBlockEntity
        val text = live?.let { AeroworksDeskAccess.display(it, desk.slot)?.text?.trim() }
        check(text == "42") { "${run.name}: found display '$text' at ${desk.block.blockPos}; slot ${desk.slot}; $verdict" }
        if (capture(run.name)) {
            @Suppress("UNCHECKED_CAST")
            val details = results.getValue(run.name) as MutableMap<String, String>
            details.putAll(mapOf("result" to "PASS", "display" to text, "displayWrites" to "1", "screenshot" to "screenshots/${run.name}.png"))
            advance()
        }
    }

    private fun verifyLibrary() {
        val directory = checkNotNull(exports)
        val examples = Files.list(directory).use { entries ->
            entries.filter { it.fileName.toString().let { name -> name.endsWith(".graphpack") && !name.startsWith("typed-") } }.sorted().toList()
        }
        check(examples.size == 13)
        results["library"] = examples.associate { file ->
            val name = file.fileName.toString().removeSuffix(".graphpack")
            val lua = Files.readAllBytes(directory.resolve("$name.lua"))
            check(publish(file).contentEquals(lua)) { "Published Lua differs: $name" }
            name to digest(lua)
        }
    }

    private fun runTouch(player: ServerPlayer) {
        val desk = embedded
        val mount = checkNotNull(desk.computer.createRootMount())
        when (stage) {
            runs.size -> {
                if (ticks == 8) {
                    moveCamera(player, desk)
                    check(DisplayTouchAccess.enabled(desk.block))
                    val handler = publish(exports!!.resolve("touch-test.graphpack"))
                    check(handler.contentEquals(Files.readAllBytes(exports.resolve("touch-test.lua"))))
                    write(mount, "graph-touch.lua", handler)
                    // Startup passes real ROM events on to the bound-display dispatcher.
                    write(mount, "startup.lua", "while true do os.pullEvent() end\n".encodeToByteArray())
                    desk.computer.reboot()
                    AeroworksDeskService.setDisplayResolution(desk.block, desk.slot, 16)
                    AeroworksDeskService.clearDisplayPixels(desk.block, desk.slot)
                    check(DisplayBindings.set(desk.block, desk.slot, DisplayBinding.LuaHandler("graph-touch.lua")))
                    results["touchArtifact"] = mapOf("graphpackSha256" to digest(Files.readAllBytes(exports.resolve("touch-test.graphpack"))), "luaSha256" to digest(handler))
                }
                if (ticks == 55) {
                    val picture = checkNotNull(AeroworksDeskAccess.display(desk.block, desk.slot))
                    check(picture.pixels?.rows()?.none { row -> '1' in row } != false)
                    val tap = touch(5, 4)
                    DeskDisplayInputDispatcher.dispatch(desk.block, DeskDisplayInput("tap", tap, isEnd = true))
                }
                if (ticks <= 70 || !pixel(5, 4)) return
                val point = touch(5, 4)
                val displayed = terminal(desk.computer)
                check("TAP pixel=5,4 / ${point.width}x${point.height}" in displayed.replace("  ", " ")) { displayed }
                if (capture("embedded-touch-tap")) {
                    results["touchTap"] = "PASS x=5 y=4 width=${point.width} height=${point.height}"
                    advance()
                }
            }
            runs.size + 1 -> {
                if (ticks == 8) {
                    DeskDisplayInputDispatcher.dispatch(desk.block, DeskDisplayInput("draw", touch(2, 4), gestureId = 99L,
                        sequence = 0, startX = 2, startY = 4, deltaX = 0, deltaY = 0))
                }
                // Let the ROM dispatcher finish the first main-thread callback before the end event.
                if (drawEndTick == 0 && ticks > 18 && "seq=0" in terminal(desk.computer)) {
                    drawEndTick = ticks
                    val from = touch(2, 4)
                    val to = touch(9, 4)
                    val samples = listOf(from, to).map { point -> DeskDisplayStrokeSample(point.x, point.y, point.u, point.v, 0.0, 0.0, 0.0) }
                    DeskDisplayInputDispatcher.dispatch(desk.block, DeskDisplayInput("draw", to, gestureId = 99L,
                        sequence = 1, startX = 2, startY = 4, deltaX = 7, deltaY = 0, samples = samples, isEnd = true))
                }
                if (drawEndTick == 0 || ticks - drawEndTick < 10 || "seq=1" !in terminal(desk.computer)) return
                check((2..9).all { pixel(it, 4) }) { "Draw callback did not paint the expected row: ${terminal(desk.computer)}" }
                if (capture("embedded-touch-draw")) {
                    results["touchDraw"] = "PASS eight connected pixels"
                    val versions = listOf("minecraft", "neoforge", "computercraft", "ccvisual", "cc_aeroworks", "teutonlib").associateWith { id ->
                        ModList.get().getModContainerById(id).map { it.modInfo.version.toString() }.orElse("absent")
                    }
                    val report = mapOf("result" to "PASS", "versions" to versions, "runs" to results)
                    Files.writeString(game.resolve("graphstudio-exports.json"), GsonBuilder().setPrettyPrinting().create().toJson(report))
                    Files.writeString(game.resolve("cockpit-result.txt"), "PASS GraphStudio exports on wired and embedded CraftOS, live CCVisual publication, bound tap and draw")
                    finished = true
                }
            }
        }
    }

    private fun capture(name: String): Boolean {
        if (scene == null) {
            scene = name
            sceneAt = ticks
        }
        if (ticks - sceneAt < 12) return false
        screenshot = name
        return Files.exists(game.resolve("screenshots/$name.png"))
    }

    private fun advance() {
        stage++
        ticks = 0
        scene = null
        screenshot = null
    }

    private fun moveCamera(player: ServerPlayer, desk: Desk) {
        player.connection.teleport(desk.block.blockPos.x + 0.5, 100.8, 2.5, 180f, 34f)
    }

    private fun touch(x: Int, y: Int): DeskDisplayTouch {
        val data = AeroworksDeskService.getDisplay(embedded.block, embedded.slot)
        return DeskDisplayTouch(embedded.slot, data.getValue("socketName").toString(), data.getValue("id").toString(),
            x, y, data.getValue("pixelWidth") as Int, data.getValue("pixelHeight") as Int)
    }

    private fun terminal(computer: ServerComputer) = computer.terminalState.create().let { terminal ->
        (0 until terminal.height).joinToString("") { terminal.getLine(it).toString().trimEnd() }
    }

    private fun pixel(x: Int, y: Int) = AeroworksDeskService.getDisplayPixel(embedded.block, embedded.slot, x, y)

    // CCVisual is optional for the other cockpit fixtures. Use the same public import and
    // publication entry points as its editor, then read the live published Lua from the world data.
    private fun publish(path: Path): ByteArray {
        val blockType = scriptComputer.javaClass
        val loader = blockType.classLoader
        val packType = loader.loadClass("dev.teutonstudio.ccvisual.graphpack.GraphPack")
        val companion = packType.getField("Companion").get(null)
        val pack = companion.javaClass.getMethod("read", Path::class.java).invoke(companion, path)
        val store = blockType.getMethod("project").invoke(scriptComputer)
        val project = store.javaClass.getMethod("read").invoke(store)
        val imported = packType.getMethod("importInto", project.javaClass).invoke(pack, project)
        check(blockType.getMethod("publish", project.javaClass).invoke(scriptComputer, imported) == true) {
            "CCVisual publication failed for ${path.fileName}"
        }
        val bundle = checkNotNull(store.javaClass.getMethod("readPublished").invoke(store))
        val entry = bundle.javaClass.getMethod("getEntrypoint").invoke(bundle) as String
        val files = bundle.javaClass.getMethod("getFiles").invoke(bundle) as Map<*, *>
        return (files["project/$entry"] as String).encodeToByteArray()
    }

    private fun write(mount: WritableMount, name: String, data: ByteArray) {
        mount.openFile(name, setOf(CREATE, TRUNCATE_EXISTING, WRITE)).use { channel ->
            val bytes = ByteBuffer.wrap(data)
            while (bytes.hasRemaining()) channel.write(bytes)
        }
    }

    private fun read(mount: WritableMount, name: String): String? {
        if (!mount.exists(name)) return null
        return runCatching { mount.openForRead(name).use { channel ->
            val bytes = ByteBuffer.allocate(channel.size().toInt())
            while (bytes.hasRemaining() && channel.read(bytes) > 0) {
                // read until the root mount's file ends
            }
            bytes.array().decodeToString()
        } }.getOrNull()
    }

    private fun digest(bytes: ByteArray): String = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes))

    private fun observer(embedded: Boolean) = """
        local writes, observation = 0, ""
        local env = setmetatable({}, { __index = _ENV })
        env._G = env
        local function monitor(desk)
          if desk == nil then return nil end
          return setmetatable({setDisplayNumber = function(socket, value, ...)
            writes = writes + 1
            local info = desk.getInfo()
            local written = desk.setDisplayNumber(socket, value, ...)
            local current = desk.getDisplay(socket).text
            observation = string.format("x=%s; socket=%s; value=%s; returned=%s; read=%s",
              tostring(info.x), tostring(socket), tostring(value), tostring(written), tostring(current))
            return written
          end}, {__index = desk})
        end
        ${if (embedded) """
        env.require = function(name)
          local api = require(name)
          if name ~= "cc_aeroworks.peripherals" then return api end
          return setmetatable({getDesks = function()
            local desks = api.getDesks()
            for id, desk in pairs(desks) do desks[id] = monitor(desk) end
            return desks
          end}, {__index = api})
        end
        """ else """
        env.peripheral = setmetatable({find = function(kind)
          local desk = peripheral.find(kind)
          local name = peripheral.getName(assert(desk, "No ControlDesk on the wired network: " .. table.concat(peripheral.getNames(), ",")))
          assert(not ({left=true,right=true,front=true,back=true,top=true,bottom=true})[name], "Local side instead of wired address")
          return monitor(desk)
        end}, {__index = peripheral})
        """}
        local ok, problem = pcall(function() assert(loadfile("/graph-export.lua", "t", env))() end)
        local file = assert(fs.open("graph-ready.txt", "w"))
        file.write(ok and ("PASS " .. writes .. ";" .. observation) or ("FAIL " .. tostring(problem)))
        file.close()
        while true do os.pullEvent() end
    """.trimIndent()
}
