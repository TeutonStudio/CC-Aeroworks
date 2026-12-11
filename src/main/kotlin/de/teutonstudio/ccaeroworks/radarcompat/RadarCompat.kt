package de.teutonstudio.ccaeroworks.radarcompat

import de.teutonstudio.ccaeroworks.CCAeroworks
import de.teutonstudio.ccaeroworks.compat.computercraft.ControlDeskPeripheralFactory
import de.teutonstudio.ccaeroworks.computer.source.InformationSourceExtensions
import de.teutonstudio.ccaeroworks.radarcompat.compat.computercraft.RadarControlDeskPeripheral
import de.teutonstudio.ccaeroworks.radarcompat.computer.source.RadarInformationSources
import de.teutonstudio.ccaeroworks.radarcompat.display.RadarDisplayBindings
import de.teutonstudio.ccaeroworks.radarcompat.createradar.RadarRuntimeContract
import de.teutonstudio.ccaeroworks.radarcompat.network.RadarPayloads
import net.neoforged.api.distmarker.Dist
import net.neoforged.bus.api.IEventBus
import net.neoforged.fml.ModList
import net.neoforged.fml.common.Mod
import net.neoforged.fml.loading.FMLEnvironment

@Mod(RadarCompat.MOD_ID)
class RadarCompat(modEventBus: IEventBus) {
    init {
        val radarLoaded = ModList.get().isLoaded(CREATE_RADAR_MOD_ID)
        val contract = RadarRuntimeContract.inspect(RadarCompat::class.java.classLoader)
        if (radarLoaded && contract in setOf(RadarRuntimeContract.State.LEGACY_MONITOR, RadarRuntimeContract.State.MODERN_MONITOR)) {
            if (contract == RadarRuntimeContract.State.MODERN_MONITOR)
                de.teutonstudio.ccaeroworks.radarcompat.createradar.ModernRadarBridge.register()
            RadarDisplayBindings.register()
            RadarPayloads.register(modEventBus)
            ControlDeskPeripheralFactory.registerExtension(::RadarControlDeskPeripheral)
            InformationSourceExtensions.register(RadarInformationSources::sources)
            if (FMLEnvironment.dist == Dist.CLIENT) RadarCompatClient.register(modEventBus)
            CCAeroworks.LOGGER.info("[CC-Aeroworks Radar Compat] Create: Radars integration enabled")
        } else if (radarLoaded) {
            CCAeroworks.LOGGER.warn(
                "[CC-Aeroworks Radar Compat] Unsupported Create: Radars API; CC radar integration disabled. " +
                    "The cockpit radar bridge requires Create: Radars 0.4.9.4-1.21.1 or the 5.1.1 monitor API. " +
                    "Native radar blocks and other CC-Aeroworks functions remain available."
            )
        } else {
            CCAeroworks.LOGGER.info("[CC-Aeroworks Radar Compat] Create: Radars not present; integration disabled")
        }
    }

    companion object {
        const val MOD_ID = "cc_aeroworks_radarcompat"
        const val CREATE_RADAR_MOD_ID = "create_radar"
    }
}
