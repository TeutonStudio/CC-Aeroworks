package de.teutonstudio.ccaeroworks.client

import com.mojang.blaze3d.vertex.PoseStack
import de.teutonstudio.ccaeroworks.CCAeroworks
import de.teutonstudio.ccaeroworks.compat.aeroworks.AeroworksTypes
import de.teutonstudio.ccaeroworks.computer.ComputerConsoleVariant
import de.teutonstudio.ccaeroworks.multiblock.ConsoleMultiblockSkin
import de.teutonstudio.ccaeroworks.multiblock.ConsoleMultiblockSkinState
import de.teutonstudio.ccaeroworks.registry.CCBlocks
import de.teutonstudio.ccaeroworks.train.TrainControlConsoleGeometry
import de.teutonstudio.ccaeroworks.train.TrainControlConsoleIntegration
import de.teutonstudio.ccaeroworks.train.ConsoleControlKind
import dan200.computercraft.shared.computer.core.ComputerFamily
import com.mred231.aeroworks.content.controls.console.ConsoleDeskBlock
import com.simibubi.create.content.contraptions.actors.trainControls.ControlsBlock
import net.minecraft.client.renderer.RenderType
import net.minecraft.client.renderer.block.BlockModelShaper
import net.minecraft.client.renderer.block.model.BakedQuad
import net.minecraft.client.renderer.block.model.ItemOverrides
import net.minecraft.client.renderer.block.model.ItemTransforms
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite
import net.minecraft.client.renderer.texture.TextureAtlas
import net.minecraft.client.renderer.texture.TextureAtlasSprite
import net.minecraft.client.resources.model.BakedModel
import net.minecraft.client.resources.model.Material
import net.minecraft.client.resources.model.ModelResourceLocation
import net.minecraft.core.Direction
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.resources.ResourceLocation
import net.minecraft.util.RandomSource
import net.minecraft.world.item.ItemDisplayContext
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.properties.BlockStateProperties
import net.minecraft.world.level.block.state.properties.BooleanProperty
import net.minecraft.world.level.block.state.properties.DirectionProperty
import net.neoforged.neoforge.client.ChunkRenderTypeSet
import net.neoforged.neoforge.client.RenderTypeHelper
import net.neoforged.neoforge.client.event.ModelEvent
import net.neoforged.neoforge.client.model.BakedModelWrapper
import net.neoforged.neoforge.client.model.data.ModelData
import java.util.concurrent.ConcurrentHashMap

object ConsoleMultiblockModels {
    private val COMPUTER_SKIN_MODEL = ModelResourceLocation.standalone(
        CCAeroworks.id("block/multiblock_skin_computer")
    )
    private val ADVANCED_SKIN_MODEL = ModelResourceLocation.standalone(
        CCAeroworks.id("block/multiblock_skin_advanced")
    )
    private val COMPUTER_STAND_SKIN_MODEL = ModelResourceLocation.standalone(
        CCAeroworks.id("block/multiblock_skin_computer_stand")
    )
    private val ADVANCED_STAND_SKIN_MODEL = ModelResourceLocation.standalone(
        CCAeroworks.id("block/multiblock_skin_advanced_stand")
    )
    private val TRAIN_CONTROLS_INSERTS = Direction.Plane.HORIZONTAL.associateWith { facing ->
        ModelResourceLocation.standalone(
            CCAeroworks.id("block/train_controls_insert_closed_${facing.name.lowercase()}")
        )
    }
    private val CONTRAPTION_CONTROLS_INSERTS = listOf(
        TrainControlConsoleGeometry.DESK,
        TrainControlConsoleGeometry.STAND
    ).associateWith { geometry ->
        Direction.Plane.HORIZONTAL.associateWith { facing ->
            ModelResourceLocation.standalone(
                CCAeroworks.id(
                    "block/contraption_controls_insert_${geometry.serializedName}_${facing.name.lowercase()}"
                )
            )
        }
    }

    fun registerAdditional(event: ModelEvent.RegisterAdditional) {
        event.register(COMPUTER_SKIN_MODEL)
        event.register(ADVANCED_SKIN_MODEL)
        event.register(COMPUTER_STAND_SKIN_MODEL)
        event.register(ADVANCED_STAND_SKIN_MODEL)
        TRAIN_CONTROLS_INSERTS.values.forEach(event::register)
        CONTRAPTION_CONTROLS_INSERTS.values.flatMap { it.values }.forEach(event::register)
    }

    fun modifyBakingResult(event: ModelEvent.ModifyBakingResult) {
        val packs = ConsoleResourcePacks.current
        val baseBlocks = try {
            ComputerConsoleVariant.entries.associateWith {
                AeroworksTypes.controlDeskBlock(it.aeroworksPath)
            }
        } catch (error: IllegalStateException) {
            CCAeroworks.LOGGER.error(
                "[CC-Aeroworks] Could not locate the Aeroworks control desk model",
                error
            )
            return
        }

        val originalModels = HashMap(event.models)
        val overlays = baseBlocks.keys.associateWith { variant ->
            if (packs.replacesBase(variant)) {
                ConsoleOverlays(null, null)
            } else {
                ConsoleOverlays(
                    loadOverlay(event, packs, variant.standGeometry, advanced = false),
                    loadOverlay(event, packs, variant.standGeometry, advanced = true)
                )
            }
        }

        baseBlocks.forEach { (variant, baseBlock) ->
            val skins = overlays.getValue(variant)
            val targetBlocks = listOf(
                baseBlock,
                CCBlocks.computerConsole(variant, ComputerFamily.NORMAL).get(),
                CCBlocks.computerConsole(variant, ComputerFamily.ADVANCED).get()
            )
            targetBlocks.forEach blockLoop@{ block ->
                val isBaseBlock = block === baseBlock
                if (!isBaseBlock && packs.replacesBlock(BuiltInRegistries.BLOCK.getKey(block))) return@blockLoop

                block.stateDefinition.possibleStates.forEach stateLoop@{ targetState ->
                    if (!targetState.hasProperty(ConsoleMultiblockSkinState.SKIN)) return@stateLoop

                    val baseState = copyConsoleShape(targetState, baseBlock.defaultBlockState())
                    val baseLocation = BlockModelShaper.stateToModelLocation(baseState)
                    val originalModel = originalModels[baseLocation] ?: return@stateLoop
                    val targetLocation = BlockModelShaper.stateToModelLocation(targetState)

                    val sprite = skins.forSkin(targetState.getValue(ConsoleMultiblockSkinState.SKIN))
                    event.models[targetLocation] = when {
                        sprite != null -> OverlayConsoleModel(originalModel, baseState, sprite)
                        isBaseBlock && targetLocation == baseLocation -> originalModel
                        else -> InheritedConsoleModel(originalModel, baseState)
                    }
                }
            }

            inheritItemModels(event, originalModels, packs, variant, baseBlock, skins)
        }
        replaceIntegratedCreateControls(event, originalModels, overlays)
    }

    private fun loadOverlay(
        event: ModelEvent.ModifyBakingResult,
        packs: ConsoleResourcePacks,
        stand: Boolean,
        advanced: Boolean
    ): TextureAtlasSprite? {
        val id = ConsoleResourcePacks.overlayId(stand, advanced)
        if (packs.replacesOverlay(id)) return null
        return event.textureGetter.apply(Material(TextureAtlas.LOCATION_BLOCKS, id))
            .takeUnless { it.contents().name() == MissingTextureAtlasSprite.getLocation() }
    }

    private fun replaceIntegratedCreateControls(
        event: ModelEvent.ModifyBakingResult,
        originalModels: Map<ModelResourceLocation, BakedModel>,
        overlays: Map<ComputerConsoleVariant, ConsoleOverlays>
    ) {
        val controls = listOf(
            ConsoleControlKind.TRAIN to ResourceLocation.fromNamespaceAndPath("create", "controls"),
            ConsoleControlKind.CONTRAPTION to ResourceLocation.fromNamespaceAndPath("create", "contraption_controls")
        )
        controls.forEach { (kind, id) ->
            val block = BuiltInRegistries.BLOCK.get(id)
            if (TrainControlConsoleIntegration.kind(block.defaultBlockState()) != kind) {
                CCAeroworks.LOGGER.error("[CC-Aeroworks] Create controls block {} has unexpected class {}", id, block.javaClass.name)
                return@forEach
            }
            block.stateDefinition.possibleStates.forEach stateLoop@{ state ->
                if (!TrainControlConsoleIntegration.isIntegrated(state) || state.getValue(ControlsBlock.VIRTUAL)) return@stateLoop
                val geometry = state.getValue(TrainControlConsoleIntegration.GEOMETRY)
                val copycat = state.getValue(TrainControlConsoleIntegration.COPYCAT)
                val variant = when {
                    geometry == TrainControlConsoleGeometry.STAND && copycat -> ComputerConsoleVariant.COPYCAT_STAND
                    geometry == TrainControlConsoleGeometry.STAND -> ComputerConsoleVariant.STAND
                    copycat -> ComputerConsoleVariant.COPYCAT_DESK
                    else -> ComputerConsoleVariant.DESK
                }
                val baseBlock = runCatching { AeroworksTypes.controlDeskBlock(variant.aeroworksPath) }.getOrNull() ?: return@stateLoop
                var baseState = baseBlock.defaultBlockState()
                    .setValue(BlockStateProperties.HORIZONTAL_FACING, state.getValue(BlockStateProperties.HORIZONTAL_FACING))
                    .setValue(ConsoleDeskBlock.OPEN_EAST, state.getValue(ConsoleDeskBlock.OPEN_EAST))
                    .setValue(ConsoleDeskBlock.OPEN_WEST, state.getValue(ConsoleDeskBlock.OPEN_WEST))
                val ceiling = baseState.properties.filterIsInstance<BooleanProperty>().firstOrNull { it.name == "ceiling" }
                if (ceiling != null) baseState = baseState.setValue(ceiling, false)
                val base = originalModels[BlockModelShaper.stateToModelLocation(baseState)] ?: return@stateLoop
                val overlaySprite = overlays.getValue(variant).forSkin(state.getValue(ConsoleMultiblockSkinState.SKIN))
                val chassis = if (overlaySprite == null) {
                    InheritedConsoleModel(base, baseState)
                } else {
                    OverlayConsoleModel(base, baseState, overlaySprite)
                }
                val target = BlockModelShaper.stateToModelLocation(state)
                val original = originalModels[target] ?: base
                val inserts = if (kind == ConsoleControlKind.CONTRAPTION) {
                    CONTRAPTION_CONTROLS_INSERTS.getValue(geometry)
                } else {
                    TRAIN_CONTROLS_INSERTS
                }
                val insert = inserts[state.getValue(BlockStateProperties.HORIZONTAL_FACING)]?.let(event.models::get)
                event.models[target] = IntegratedTrainControlsModel(
                    chassis,
                    if (kind == ConsoleControlKind.TRAIN && state.getValue(ControlsBlock.OPEN)) null else insert,
                    original
                )
            }
        }
    }

    private fun inheritItemModels(
        event: ModelEvent.ModifyBakingResult,
        originalModels: Map<ModelResourceLocation, BakedModel>,
        packs: ConsoleResourcePacks,
        variant: ComputerConsoleVariant,
        baseBlock: Block,
        skins: ConsoleOverlays
    ) {
        val normalState = baseBlock.defaultBlockState()
        val normalBlockLocation = BlockModelShaper.stateToModelLocation(normalState)
        val normalBlockModel = originalModels[normalBlockLocation] ?: run {
            CCAeroworks.LOGGER.error(
                "[CC-Aeroworks] Could not locate the Aeroworks control desk block model for items"
            )
            return
        }

        val baseItemId = BuiltInRegistries.ITEM.getKey(baseBlock.asItem())
        val normalItemLocation = ModelResourceLocation.inventory(baseItemId)
        val normalItemModel = originalModels[normalItemLocation] ?: run {
            CCAeroworks.LOGGER.error(
                "[CC-Aeroworks] Could not locate the Aeroworks control desk item model"
            )
            return
        }

        fun inherit(targetId: ResourceLocation, sprite: TextureAtlasSprite?) {
            if (packs.replacesItem(targetId)) return
            val target = ModelResourceLocation.inventory(targetId)
            if (packs.replacesBlock(targetId)) {
                val targetBlock = BuiltInRegistries.BLOCK.get(targetId)
                val targetState = copyConsoleShape(normalState, targetBlock.defaultBlockState())
                val packModel = originalModels[BlockModelShaper.stateToModelLocation(targetState)] ?: return
                event.models[target] = ControlDeskItemModel(packModel, targetState, normalItemModel, null)
                return
            }
            event.models[target] = if (packs.replacesItem(baseItemId)) normalItemModel else {
                ControlDeskItemModel(normalBlockModel, normalState, normalItemModel, sprite)
            }
        }
        inherit(CCAeroworks.id(variant.itemPath), skins.normal)
        inherit(CCAeroworks.id("advanced_${variant.itemPath}"), skins.advanced)
    }

    private fun copyConsoleShape(source: BlockState, initialTarget: BlockState): BlockState {
        var target = initialTarget
        target = copyDirectionProperty(source, target, "facing")
        target = copyBooleanProperty(source, target, "ceiling")
        target = copyBooleanProperty(source, target, "open_east")
        target = copyBooleanProperty(source, target, "open_west")
        return target
    }

    private fun copyDirectionProperty(
        source: BlockState,
        target: BlockState,
        name: String
    ): BlockState {
        val sourceProperty = source.properties
            .filterIsInstance<DirectionProperty>()
            .firstOrNull { it.name == name }
            ?: return target
        val targetProperty = target.properties
            .filterIsInstance<DirectionProperty>()
            .firstOrNull { it.name == name }
            ?: return target
        return target.setValue(targetProperty, source.getValue(sourceProperty))
    }

    private fun copyBooleanProperty(
        source: BlockState,
        target: BlockState,
        name: String
    ): BlockState {
        val sourceProperty = source.properties
            .filterIsInstance<BooleanProperty>()
            .firstOrNull { it.name == name }
            ?: return target
        val targetProperty = target.properties
            .filterIsInstance<BooleanProperty>()
            .firstOrNull { it.name == name }
            ?: return target
        return target.setValue(targetProperty, source.getValue(sourceProperty))
    }
}

private data class ConsoleOverlays(val normal: TextureAtlasSprite?, val advanced: TextureAtlasSprite?) {
    fun forSkin(skin: ConsoleMultiblockSkin): TextureAtlasSprite? = when (skin) {
        ConsoleMultiblockSkin.DEFAULT -> null
        ConsoleMultiblockSkin.COMPUTER -> normal
        ConsoleMultiblockSkin.ADVANCED -> advanced
    }
}

private class InheritedConsoleModel(
    private val delegate: BakedModel,
    private val sourceState: BlockState
) : BakedModelWrapper<BakedModel>(delegate) {
    override fun getQuads(
        state: BlockState?,
        side: Direction?,
        random: RandomSource
    ): List<BakedQuad> = delegate.getQuads(sourceState, side, random)

    override fun getQuads(
        state: BlockState?,
        side: Direction?,
        random: RandomSource,
        modelData: ModelData,
        renderType: RenderType?
    ): List<BakedQuad> = delegate.getQuads(sourceState, side, random, modelData, renderType)

    override fun getRenderTypes(
        state: BlockState,
        random: RandomSource,
        modelData: ModelData
    ): ChunkRenderTypeSet = delegate.getRenderTypes(sourceState, random, modelData)
}

private class IntegratedTrainControlsModel(
    private val chassis: BakedModel,
    private val insert: BakedModel?,
    presentation: BakedModel
) : BakedModelWrapper<BakedModel>(presentation) {
    override fun getQuads(
        state: BlockState?,
        side: Direction?,
        random: RandomSource
    ): List<BakedQuad> = buildList {
        addAll(chassis.getQuads(state, side, random))
        insert?.let { addAll(it.getQuads(state, side, random)) }
    }

    override fun getQuads(
        state: BlockState?,
        side: Direction?,
        random: RandomSource,
        modelData: ModelData,
        renderType: RenderType?
    ): List<BakedQuad> = buildList {
        addAll(chassis.getQuads(state, side, random, modelData, renderType))
        insert?.let { addAll(it.getQuads(state, side, random, modelData, renderType)) }
    }

    override fun getRenderTypes(
        state: BlockState,
        random: RandomSource,
        modelData: ModelData
    ): ChunkRenderTypeSet {
        val chassisTypes = chassis.getRenderTypes(state, random, modelData)
        val insertTypes = insert?.getRenderTypes(state, random, modelData) ?: return chassisTypes
        return ChunkRenderTypeSet.union(chassisTypes, insertTypes)
    }

    override fun getParticleIcon(): TextureAtlasSprite = chassis.particleIcon

    override fun getParticleIcon(data: ModelData): TextureAtlasSprite = chassis.getParticleIcon(data)
}

private class OverlayConsoleModel(
    private val delegate: BakedModel,
    private val sourceState: BlockState,
    overlaySprite: TextureAtlasSprite
) : BakedModelWrapper<BakedModel>(delegate) {
    private val overlay = OverlayQuadFactory(overlaySprite)

    override fun getQuads(
        state: BlockState?,
        side: Direction?,
        random: RandomSource
    ): List<BakedQuad> {
        val baseQuads = delegate.getQuads(sourceState, side, random)
        return baseQuads + overlay.create(baseQuads)
    }

    override fun getQuads(
        state: BlockState?,
        side: Direction?,
        random: RandomSource,
        modelData: ModelData,
        renderType: RenderType?
    ): List<BakedQuad> {
        if (renderType == null) {
            val baseQuads = delegate.getQuads(sourceState, side, random, modelData, null)
            return baseQuads + overlay.create(baseQuads)
        }

        if (renderType != RenderType.translucent()) {
            return delegate.getQuads(sourceState, side, random, modelData, renderType)
        }

        val baseRenderTypes = delegate.getRenderTypes(
            sourceState,
            RandomSource.create(OVERLAY_RANDOM_SEED),
            modelData
        )
        val translucentBase = if (baseRenderTypes.contains(RenderType.translucent())) {
            delegate.getQuads(sourceState, side, random, modelData, renderType)
        } else {
            emptyList()
        }
        val overlaySource = delegate.getQuads(
            sourceState,
            side,
            RandomSource.create(OVERLAY_RANDOM_SEED),
            modelData,
            null
        )
        return translucentBase + overlay.create(overlaySource)
    }

    override fun getRenderTypes(
        state: BlockState,
        random: RandomSource,
        modelData: ModelData
    ): ChunkRenderTypeSet = ChunkRenderTypeSet.union(
        delegate.getRenderTypes(sourceState, random, modelData),
        OVERLAY_BLOCK_RENDER_TYPES
    )

    override fun getParticleIcon(): TextureAtlasSprite = delegate.particleIcon

    override fun getParticleIcon(data: ModelData): TextureAtlasSprite =
        delegate.getParticleIcon(data)
}

/**
 * Uses the reliable baked block model for geometry while retaining the normal
 * Aeroworks item's camera transforms and presentation flags. In particular,
 * this deliberately disables the custom-renderer flag inherited from some
 * Create/Aeroworks item models, because CC-Aeroworks has no matching BEWLR for
 * these two BlockItems.
 */
private class ControlDeskItemModel(
    private val geometry: BakedModel,
    private val sourceState: BlockState,
    private val presentation: BakedModel,
    private val overlaySprite: TextureAtlasSprite?
) : BakedModelWrapper<BakedModel>(geometry) {
    private val basePass = ControlDeskItemBasePass(geometry, sourceState)
    private val passes = listOfNotNull(
        basePass,
        overlaySprite?.let { ControlDeskItemOverlayPass(geometry, sourceState, it) }
    )

    override fun getRenderPasses(itemStack: ItemStack, fabulous: Boolean): List<BakedModel> =
        passes

    override fun applyTransform(
        transformType: ItemDisplayContext,
        poseStack: PoseStack,
        applyLeftHandTransform: Boolean
    ): BakedModel {
        val transformedPresentation = presentation.applyTransform(
            transformType,
            poseStack,
            applyLeftHandTransform
        )
        return if (transformedPresentation === presentation) {
            this
        } else {
            ControlDeskItemModel(
                geometry,
                sourceState,
                transformedPresentation,
                overlaySprite
            )
        }
    }

    override fun getTransforms(): ItemTransforms = presentation.transforms

    override fun getOverrides(): ItemOverrides = presentation.overrides

    override fun isGui3d(): Boolean = presentation.isGui3d

    override fun usesBlockLight(): Boolean = presentation.usesBlockLight()

    override fun useAmbientOcclusion(): Boolean = geometry.useAmbientOcclusion()

    override fun isCustomRenderer(): Boolean = false

    override fun getParticleIcon(): TextureAtlasSprite = geometry.particleIcon

    override fun getParticleIcon(data: ModelData): TextureAtlasSprite =
        geometry.getParticleIcon(data)
}

private class ControlDeskItemBasePass(
    private val geometry: BakedModel,
    private val sourceState: BlockState
) : BakedModelWrapper<BakedModel>(geometry) {
    override fun getQuads(
        state: BlockState?,
        side: Direction?,
        random: RandomSource
    ): List<BakedQuad> = geometry.getQuads(sourceState, side, random)

    override fun getQuads(
        state: BlockState?,
        side: Direction?,
        random: RandomSource,
        modelData: ModelData,
        renderType: RenderType?
    ): List<BakedQuad> = geometry.getQuads(sourceState, side, random, modelData, renderType)

    override fun getRenderTypes(
        state: BlockState,
        random: RandomSource,
        modelData: ModelData
    ): ChunkRenderTypeSet = geometry.getRenderTypes(sourceState, random, modelData)

    override fun getRenderTypes(itemStack: ItemStack, fabulous: Boolean): List<RenderType> =
        listOf(RenderTypeHelper.getFallbackItemRenderType(itemStack, this, fabulous))

    override fun isCustomRenderer(): Boolean = false
}

private class ControlDeskItemOverlayPass(
    private val geometry: BakedModel,
    private val sourceState: BlockState,
    overlaySprite: TextureAtlasSprite
) : BakedModelWrapper<BakedModel>(geometry) {
    private val overlay = OverlayQuadFactory(overlaySprite)

    override fun getQuads(
        state: BlockState?,
        side: Direction?,
        random: RandomSource
    ): List<BakedQuad> = overlay.create(geometry.getQuads(sourceState, side, random))

    override fun getQuads(
        state: BlockState?,
        side: Direction?,
        random: RandomSource,
        modelData: ModelData,
        renderType: RenderType?
    ): List<BakedQuad> = overlay.create(
        geometry.getQuads(sourceState, side, random, modelData, null)
    )

    override fun getRenderTypes(itemStack: ItemStack, fabulous: Boolean): List<RenderType> =
        listOf(RenderTypeHelper.getEntityRenderType(RenderType.translucent(), fabulous))

    override fun isCustomRenderer(): Boolean = false

    override fun getParticleIcon(): TextureAtlasSprite = geometry.particleIcon

    override fun getParticleIcon(data: ModelData): TextureAtlasSprite =
        geometry.getParticleIcon(data)
}

private class OverlayQuadFactory(
    private val sprite: TextureAtlasSprite
) {
    private val cache = ConcurrentHashMap<BakedQuad, BakedQuad>()

    fun create(quads: List<BakedQuad>): List<BakedQuad> = quads.mapNotNull(::create)

    private fun create(originalQuad: BakedQuad): BakedQuad? {
        val vertices = originalQuad.vertices
        if (vertices.size % 4 != 0 || vertices.size / 4 <= 5) return null

        return cache.computeIfAbsent(originalQuad) { source ->
            val copiedVertices = source.vertices.clone()
            val stride = copiedVertices.size / 4
            val direction = source.direction

            repeat(4) { vertexIndex ->
                val base = vertexIndex * stride
                copiedVertices[base] = (
                    Float.fromBits(copiedVertices[base]) +
                        direction.stepX * OVERLAY_OFFSET
                    ).toRawBits()
                copiedVertices[base + 1] = (
                    Float.fromBits(copiedVertices[base + 1]) +
                        direction.stepY * OVERLAY_OFFSET
                    ).toRawBits()
                copiedVertices[base + 2] = (
                    Float.fromBits(copiedVertices[base + 2]) +
                        direction.stepZ * OVERLAY_OFFSET
                    ).toRawBits()

                val uIndex = base + 4
                val vIndex = base + 5
                val oldU = Float.fromBits(copiedVertices[uIndex])
                val oldV = Float.fromBits(copiedVertices[vIndex])
                copiedVertices[uIndex] = sprite
                    .getU(source.sprite.getUOffset(oldU))
                    .toRawBits()
                copiedVertices[vIndex] = sprite
                    .getV(source.sprite.getVOffset(oldV))
                    .toRawBits()
            }

            BakedQuad(
                copiedVertices,
                source.tintIndex,
                source.direction,
                sprite,
                source.isShade,
                source.hasAmbientOcclusion()
            )
        }
    }
}

private val OVERLAY_BLOCK_RENDER_TYPES = ChunkRenderTypeSet.of(RenderType.translucent())
private const val OVERLAY_RANDOM_SEED: Long = 42L
private const val OVERLAY_OFFSET: Float = 0.0005F
