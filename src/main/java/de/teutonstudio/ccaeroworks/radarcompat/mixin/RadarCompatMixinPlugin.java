package de.teutonstudio.ccaeroworks.radarcompat.mixin;

import java.util.List;
import java.util.Set;
import de.teutonstudio.ccaeroworks.radarcompat.createradar.RadarRuntimeContract;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/** Applies the legacy radar bridge only when its bytecode contract is present. */
public final class RadarCompatMixinPlugin implements IMixinConfigPlugin {
    private RadarRuntimeContract.State contract;

    @Override
    public void onLoad(String mixinPackage) {
        ClassLoader loader = RadarCompatMixinPlugin.class.getClassLoader();
        contract = RadarRuntimeContract.inspect(loader);
    }

    @Override public String getRefMapperConfig() { return null; }
    @Override public boolean shouldApplyMixin(String targetClassName, String mixinClassName) { return contract == RadarRuntimeContract.State.LEGACY_MONITOR
        || contract == RadarRuntimeContract.State.MODERN_MONITOR && mixinClassName.endsWith("ConsoleBlockEntityRadarMixin"); }
    @Override public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) { }
    @Override public List<String> getMixins() { return null; }
    @Override public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) { }
    @Override public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) { }
}
