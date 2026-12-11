package de.teutonstudio.ccaeroworks.mixin.client

import de.teutonstudio.ccaeroworks.client.ConsoleResourcePacks
import net.minecraft.client.resources.model.ModelManager
import net.minecraft.server.packs.resources.PreparableReloadListener
import net.minecraft.server.packs.resources.ResourceManager
import net.minecraft.util.profiling.ProfilerFiller
import org.spongepowered.asm.mixin.Mixin
import org.spongepowered.asm.mixin.injection.At
import org.spongepowered.asm.mixin.injection.Inject
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable
import java.util.concurrent.CompletableFuture
import java.util.concurrent.Executor

@Mixin(ModelManager::class)
abstract class ModelManagerConsoleResourcesMixin {
    @Inject(method = ["reload"], at = [At("HEAD")])
    private fun ccaeroworks_captureConsoleResources(
        barrier: PreparableReloadListener.PreparationBarrier,
        resources: ResourceManager,
        preparationsProfiler: ProfilerFiller,
        reloadProfiler: ProfilerFiller,
        backgroundExecutor: Executor,
        gameExecutor: Executor,
        callback: CallbackInfoReturnable<CompletableFuture<Void>>
    ) {
        ConsoleResourcePacks.capture(resources)
    }
}
