package de.teutonstudio.ccaeroworks.radarcompat.createradar;

import java.io.IOException;
import java.io.InputStream;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TypeInsnNode;

/** Probes class bytes without loading optional radar or client classes during Mixin discovery. */
public final class RadarRuntimeContract {
    public enum State { ABSENT, LEGACY_MONITOR, MODERN_MONITOR, UNSUPPORTED }

    private static final String ROOT = "com/happysg/radar/";
    private static final String TARGET_DESCRIPTOR =
        "(Lnet/minecraft/world/level/block/entity/BlockEntity;"
        + "Lnet/minecraft/world/level/block/state/BlockState;)"
        + "Lcom/happysg/radar/block/datalink/DataLinkBlockItem$FilterTarget;";

    private RadarRuntimeContract() { }

    public static State inspect(ClassLoader loader) {
        if (loader.getResource(ROOT + "block/behavior/networks/NetworkData.class") == null) {
            return State.ABSENT;
        }
        if (loader.getResource(ROOT + "block/radar/behavior/IRadar.class") == null) {
            return State.UNSUPPORTED;
        }
        if (supportsModernMonitor(loader)) return State.MODERN_MONITOR;
        try (InputStream input = loader.getResourceAsStream(ROOT + "block/datalink/DataLinkBlockItem.class")) {
            if (input == null) return State.UNSUPPORTED;
            return supportsMonitorClassification(input.readAllBytes()) ? State.LEGACY_MONITOR : State.UNSUPPORTED;
        } catch (IOException | RuntimeException failure) {
            return State.UNSUPPORTED;
        }
    }

    private static boolean supportsModernMonitor(ClassLoader loader) {
        return hasMethod(loader, "api/datalink/RadarDataLinkRegistry", "register", "(Lcom/happysg/radar/api/datalink/RadarDataLinkProvider;)V")
            && hasMethod(loader, "api/network/RadarNetworkApi", "getContacts", "(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;)Ljava/util/Collection;")
            && hasMethod(loader, "block/monitor/MonitorBlockEntity", "getRadarSnapshots", "()Ljava/util/List;")
            && hasMethod(loader, "api/monitor/MonitorRadarSnapshot", "sourceSublevelId", "()Ljava/util/UUID;")
            && hasMethod(loader, "block/monitor/MonitorRenderer", "renderRadarDisplay", "(Lcom/happysg/radar/block/monitor/MonitorBlockEntity;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;F)V");
    }

    private static boolean hasMethod(ClassLoader loader, String owner, String name, String descriptor) {
        try (InputStream input = loader.getResourceAsStream(ROOT + owner + ".class")) {
            if (input == null) return false;
            ClassNode node = new ClassNode();
            new ClassReader(input).accept(node, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
            return node.methods.stream().anyMatch(method -> method.name.equals(name) && method.desc.equals(descriptor));
        } catch (IOException | RuntimeException failure) { return false; }
    }

    static boolean supportsMonitorClassification(byte[] bytecode) {
        ClassNode node = new ClassNode();
        new ClassReader(bytecode).accept(node, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        for (MethodNode method : node.methods) {
            if (!method.name.equals("getFilterTarget") || !method.desc.equals(TARGET_DESCRIPTOR)
                || (method.access & Opcodes.ACC_STATIC) == 0) continue;
            for (var instruction : method.instructions) {
                if (instruction instanceof TypeInsnNode type && type.getOpcode() == Opcodes.INSTANCEOF) {
                    // MixinExtras ordinal 0 must still classify the native monitor.
                    return type.desc.equals(ROOT + "block/monitor/MonitorBlockEntity");
                }
            }
        }
        return false;
    }
}
