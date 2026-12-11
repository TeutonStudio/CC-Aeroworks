package de.teutonstudio.ccaeroworks.client

import de.teutonstudio.ccaeroworks.CCAeroworks
import de.teutonstudio.ccaeroworks.computer.ComputerConsoleVariant
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.packs.resources.ResourceManager
import net.neoforged.neoforge.resource.ResourcePackLoader

internal class ConsoleResourcePacks private constructor(private val overrides: Set<ResourceLocation>) {
    fun replacesBase(variant: ComputerConsoleVariant): Boolean =
        baseResources.getValue(variant).any { it in overrides }

    fun replacesBlock(id: ResourceLocation): Boolean =
        id.prefixed("blockstates/", ".json") in overrides ||
            id.prefixed("models/block/", ".json") in overrides

    fun replacesItem(id: ResourceLocation): Boolean =
        id.prefixed("models/item/", ".json") in overrides

    fun replacesOverlay(id: ResourceLocation): Boolean = id.prefixed("textures/", ".png") in overrides

    companion object {
        private val baseResources = ComputerConsoleVariant.entries.associateWith { variant ->
            val model = if (variant.standGeometry) "control_stand" else "control_desk"
            val texture = if (variant.standGeometry) "control_stand" else "controldesk"
            buildList {
                add(aeroworks("blockstates/${variant.aeroworksPath}.json"))
                add(aeroworks("textures/block/controls/consoles/$texture.png"))
                for (suffix in listOf("", "_east", "_west", "_both")) {
                    add(aeroworks("models/block/controls/consoles/$model$suffix.json"))
                }
            }
        }

        private val trackedResources = buildSet {
            addAll(baseResources.values.flatten())
            for (variant in ComputerConsoleVariant.entries) {
                add(aeroworks("models/item/${variant.aeroworksPath}.json"))
                for (advanced in listOf(false, true)) {
                    val prefix = if (advanced) "advanced_" else ""
                    val id = CCAeroworks.id("$prefix${variant.itemPath}")
                    add(id.prefixed("blockstates/", ".json"))
                    add(id.prefixed("models/block/", ".json"))
                    add(id.prefixed("models/item/", ".json"))
                    add(overlayId(variant.standGeometry, advanced).prefixed("textures/", ".png"))
                }
            }
        }

        // Model baking runs on a worker. Publish only the resolved resource IDs from the reload,
        // so the model event never needs to query Minecraft's active resource manager.
        @Volatile
        var current = ConsoleResourcePacks(emptySet())
            private set

        fun capture(resources: ResourceManager) {
            current = ConsoleResourcePacks(trackedResources.filterTo(mutableSetOf()) { id ->
                val resource = resources.getResource(id).orElse(null) ?: return@filterTo false
                val source = resource.sourcePackId()
                val modPack = resource.knownPackInfo().orElse(null)?.namespace() == "neoforge"
                source != "vanilla" && source != ResourcePackLoader.MOD_RESOURCES_ID && !modPack
            })
        }

        fun overlayId(stand: Boolean, advanced: Boolean): ResourceLocation {
            val prefix = if (advanced) "advanced_" else ""
            val geometry = if (stand) "stand" else "desk"
            return CCAeroworks.id("block/${prefix}computer_control_${geometry}_multiblock")
        }

        private fun aeroworks(path: String) = ResourceLocation.fromNamespaceAndPath("aeroworks", path)
    }
}

private fun ResourceLocation.prefixed(prefix: String, suffix: String): ResourceLocation =
    withPath("$prefix$path$suffix")
