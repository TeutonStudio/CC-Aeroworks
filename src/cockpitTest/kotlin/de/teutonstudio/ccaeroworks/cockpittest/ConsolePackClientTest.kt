package de.teutonstudio.ccaeroworks.cockpittest

import com.mred231.aeroworks.content.controls.console.ConsoleBlockEntity
import com.mred231.aeroworks.content.controls.console.ConsoleScreen
import dan200.computercraft.shared.computer.core.ComputerFamily
import de.teutonstudio.ccaeroworks.compat.aeroworks.AeroworksTypes
import de.teutonstudio.ccaeroworks.computer.ComputerConsoleVariant
import de.teutonstudio.ccaeroworks.computer.ConsoleComputers
import de.teutonstudio.ccaeroworks.multiblock.ConsoleAssemblyRuntime
import de.teutonstudio.ccaeroworks.multiblock.ConsoleMultiblockManager
import de.teutonstudio.ccaeroworks.multiblock.ConsoleMultiblockSkin
import de.teutonstudio.ccaeroworks.multiblock.ConsoleMultiblockSkinState
import de.teutonstudio.ccaeroworks.multiblock.ConsoleMultiblockSkinUpdater
import de.teutonstudio.ccaeroworks.registry.CCBlocks
import net.minecraft.client.Minecraft
import net.minecraft.client.Screenshot
import net.minecraft.client.resources.model.BakedModel
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ServerLevel
import net.minecraft.util.RandomSource
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.properties.BlockStateProperties
import net.neoforged.neoforge.client.model.data.ModelData
import java.awt.image.BufferedImage
import java.nio.file.Files
import java.nio.file.Path
import java.util.UUID
import java.util.concurrent.CompletableFuture
import javax.imageio.ImageIO

object ConsolePackClientTest {
    val enabled: Boolean = java.lang.Boolean.getBoolean("ccaeroworks.cockpitOverlayTest")
    private val stand = ComputerConsoleVariant.STAND
    private val previewAnchor = BlockPos(0, 100, 3)
    private val customStand = BlockPos(3, 100, 3)
    private val marker = ResourceLocation.fromNamespaceAndPath("cc_aeroworks", "block/console_pack_audit")
    private val nativeMarker = ResourceLocation.fromNamespaceAndPath("cc_aeroworks", "block/console_pack_native_audit")
    private const val DESK_PACK = "console-audit-desk"
    private const val MODEL_PACK = "console-audit-model"

    private enum class Phase(val pack: String?) {
        DEFAULT(null),
        DESK_TEXTURE(DESK_PACK),
        STAND_MODEL(MODEL_PACK),
        RESTORED(null)
    }

    private var phase = Phase.DEFAULT
    private var ticks = 0
    private var reload = CompletableFuture.completedFuture<Void>(null)
    private var originalPacks: Collection<String> = emptyList()

    fun placeConsoles(level: ServerLevel) {
        fun place(
            pos: BlockPos,
            variant: ComputerConsoleVariant,
            family: ComputerFamily,
            installComputer: Boolean = true
        ) {
            val block = AeroworksTypes.controlDeskBlock(variant.aeroworksPath)
            level.setBlockAndUpdate(pos, block.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH))
            if (installComputer) {
                val desk = level.getBlockEntity(pos) as ConsoleBlockEntity
                ConsoleComputers.install(desk, ConsoleComputers.legacyItem(ItemStack.EMPTY, family))
            }
        }
        place(previewAnchor, ComputerConsoleVariant.DESK, ComputerFamily.NORMAL)
        place(previewAnchor.east(), ComputerConsoleVariant.DESK, ComputerFamily.NORMAL, installComputer = false)
        place(BlockPos(-2, 100, 3), ComputerConsoleVariant.COPYCAT_DESK, ComputerFamily.ADVANCED)
        place(BlockPos(-4, 100, 3), stand, ComputerFamily.NORMAL)
        place(customStand, stand, ComputerFamily.NORMAL)
        place(BlockPos(5, 100, 3), ComputerConsoleVariant.COPYCAT_STAND, ComputerFamily.ADVANCED)

        val assembly = UUID.randomUUID()
        for (pos in listOf(previewAnchor, previewAnchor.east())) {
            checkNotNull(ConsoleAssemblyRuntime.access(level, pos)).ccaeroworks_setAssemblyId(assembly)
            (level.getBlockEntity(pos) as ConsoleBlockEntity).notifyUpdate()
        }
        ConsoleMultiblockManager.invalidate(level)
        ConsoleMultiblockSkinUpdater.scheduleRefresh(level, previewAnchor)
    }

    fun tick(mc: Minecraft) {
        if (!reload.isDone || mc.overlay != null) return
        reload.join()
        when (++ticks) {
            20 -> {
                if (phase == Phase.DEFAULT) {
                    originalPacks = mc.resourcePackRepository.selectedIds.toList()
                    createPacks(mc.gameDirectory.toPath().resolve("resourcepacks"))
                }
                verifyModels(mc)
                mc.options.hideGui = true
                mc.player!!.yRot = 180f
                mc.player!!.xRot = 28f
            }
            28 -> Screenshot.grab(mc.gameDirectory, "console-${phase.name.lowercase()}-world.png", mc.mainRenderTarget) {}
            31 -> {
                val level = checkNotNull(mc.level)
                check(ConsoleMultiblockManager.resolve(level, previewAnchor).segmentPositions.size > 1)
                mc.options.hideGui = false
                mc.setScreen(ConsoleScreen(level.getBlockEntity(previewAnchor) as ConsoleBlockEntity))
            }
            40 -> Screenshot.grab(mc.gameDirectory, "console-${phase.name.lowercase()}-preview.png", mc.mainRenderTarget) {}
            50 -> {
                mc.setScreen(null)
                if (phase == Phase.RESTORED) {
                    Files.writeString(mc.gameDirectory.toPath().resolve("console-pack-result.txt"),
                        "PASS default skins, Aeroworks desk texture, CC stand block/item model, reload restores skins")
                    mc.stop()
                } else {
                    phase = Phase.entries[phase.ordinal + 1]
                    ticks = 0
                    val repository = mc.resourcePackRepository
                    repository.reload()
                    val packId = phase.pack?.let { "file/$it" }
                    check(packId == null || repository.availableIds.contains(packId))
                    repository.setSelected(originalPacks + listOfNotNull(packId))
                    reload = mc.reloadResourcePacks()
                }
            }
        }
    }

    private fun verifyModels(mc: Minecraft) {
        for (variant in ComputerConsoleVariant.entries) {
            for (family in listOf(ComputerFamily.NORMAL, ComputerFamily.ADVANCED)) {
                val blockState = state(variant, family)
                val stack = ItemStack(blockState.block)
                val world = sprites(mc.blockRenderer.getBlockModel(blockState), blockState)
                val item = mc.itemRenderer.getModel(stack, mc.level, mc.player, 0)
                    .getRenderPasses(stack, false).flatMap { sprites(it, null) }.toSet()
                for ((renderPath, actual) in listOf("block" to world, "item" to item)) {
                    val custom = phase == Phase.STAND_MODEL && variant == stand &&
                        (renderPath == "item" || family == ComputerFamily.NORMAL)
                    // Copycats resolve their camo material in their own renderer.
                    val native = phase == Phase.STAND_MODEL && variant == stand && !custom
                    val overlayExpected = when (phase) {
                        Phase.DESK_TEXTURE -> variant.standGeometry
                        Phase.STAND_MODEL -> !variant.standGeometry
                        else -> true
                    }
                    val geometry = if (variant.standGeometry) "stand" else "desk"
                    val tier = if (family == ComputerFamily.ADVANCED) "advanced_" else ""
                    val overlay = ResourceLocation.fromNamespaceAndPath("cc_aeroworks", "block/${tier}computer_control_${geometry}_multiblock")
                    check((overlay in actual) == overlayExpected && (marker in actual) == custom &&
                        (nativeMarker in actual) == native) {
                        "$phase / $variant / $family / $renderPath: expected overlay=$overlayExpected, CC model=$custom, native model=$native, got $actual"
                    }
                }
            }
        }
        if (phase == Phase.DESK_TEXTURE) {
            val resource = ResourceLocation.fromNamespaceAndPath("aeroworks", "textures/block/controls/consoles/controldesk.png")
            check(mc.resourceManager.getResourceOrThrow(resource).sourcePackId() == "file/$DESK_PACK")
        }
        val level = checkNotNull(mc.level)
        val deskState = level.getBlockState(previewAnchor)
        check(deskState.getValue(ConsoleMultiblockSkinState.SKIN) == ConsoleMultiblockSkin.COMPUTER)
        val deskSprites = sprites(mc.blockRenderer.getBlockModel(deskState), deskState)
        val deskOverlay = ResourceLocation.fromNamespaceAndPath("cc_aeroworks", "block/computer_control_desk_multiblock")
        check((deskOverlay in deskSprites) == (phase != Phase.DESK_TEXTURE))
        val standState = level.getBlockState(customStand)
        check(standState.getValue(ConsoleMultiblockSkinState.SKIN) == ConsoleMultiblockSkin.COMPUTER)
        check((nativeMarker in sprites(mc.blockRenderer.getBlockModel(standState), standState)) == (phase == Phase.STAND_MODEL))
    }

    private fun sprites(model: BakedModel, state: BlockState?): Set<ResourceLocation> =
        (listOf<Direction?>(null) + Direction.entries).flatMap { side ->
            model.getQuads(state, side, RandomSource.create(42), ModelData.EMPTY, null)
                .map { it.sprite.contents().name() }
        }.toSet()

    private fun state(variant: ComputerConsoleVariant, family: ComputerFamily): BlockState =
        CCBlocks.computerConsole(variant, family).get().defaultBlockState().setValue(
            ConsoleMultiblockSkinState.SKIN,
            if (family == ComputerFamily.ADVANCED) ConsoleMultiblockSkin.ADVANCED else ConsoleMultiblockSkin.COMPUTER
        )

    private fun createPacks(folder: Path) {
        fun file(pack: String, path: String): Path = folder.resolve(pack).resolve(path).also {
            Files.createDirectories(it.parent)
        }
        for (id in listOf(DESK_PACK, MODEL_PACK)) {
            Files.writeString(file(id, "pack.mcmeta"), """{"pack":{"pack_format":34,"description":"Console overlay test"}}""")
        }
        fun texture(pack: String, path: String, size: Int, argb: Int) {
            val image = BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB)
            image.setRGB(0, 0, size, size, IntArray(size * size) { argb }, 0, size)
            ImageIO.write(image, "png", file(pack, path).toFile())
        }
        texture(DESK_PACK, "assets/aeroworks/textures/block/controls/consoles/controldesk.png", 64, 0xff27a6bc.toInt())
        texture(MODEL_PACK, "assets/cc_aeroworks/textures/block/console_pack_audit.png", 16, 0xff8c44db.toInt())
        texture(MODEL_PACK, "assets/cc_aeroworks/textures/block/console_pack_native_audit.png", 16, 0xff59b35b.toInt())
        Files.writeString(file(MODEL_PACK, "assets/aeroworks/models/block/controls/consoles/control_stand.json"),
            """{"parent":"minecraft:block/cube_all","textures":{"all":"$nativeMarker"}}""")
        for (path in listOf("block/computer_control_stand.json", "item/advanced_computer_control_stand.json")) {
            Files.writeString(file(MODEL_PACK, "assets/cc_aeroworks/models/$path"),
                """{"parent":"minecraft:block/cube_all","textures":{"all":"$marker"}}""")
        }
    }
}
