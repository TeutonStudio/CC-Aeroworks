package de.teutonstudio.ccaeroworks.radarcompat.createradar;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.net.URL;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RadarRuntimeContractTest {
    private static final String ROOT = "com/happysg/radar/";

    @Test void absentModDoesNotLoadAnyOptionalClasses() {
        assertEquals(RadarRuntimeContract.State.ABSENT, RadarRuntimeContract.inspect(loader(Map.of())));
    }

    @Test void legacyMonitorEnablesIntegration() {
        assertEquals(RadarRuntimeContract.State.LEGACY_MONITOR,
            RadarRuntimeContract.inspect(loader(resources("getFilterTarget", "block/monitor/MonitorBlockEntity"))));
    }

    @Test void renamedMethodDisablesAllLegacyIntegration() {
        assertEquals(RadarRuntimeContract.State.UNSUPPORTED,
            RadarRuntimeContract.inspect(loader(resources("getTarget", "block/monitor/MonitorBlockEntity"))));
    }

    @Test void changedInstanceofOrdinalCannotModifyAnUnrelatedTarget() {
        assertEquals(RadarRuntimeContract.State.UNSUPPORTED,
            RadarRuntimeContract.inspect(loader(resources("getFilterTarget", "block/radar/bearing/RadarBearingBlockEntity"))));
    }

    @Test void relocatedRadarApiDisablesIntegration() {
        var resources = new java.util.HashMap<>(resources("getFilterTarget", "block/monitor/MonitorBlockEntity"));
        resources.remove(ROOT + "block/radar/behavior/IRadar.class");
        assertEquals(RadarRuntimeContract.State.UNSUPPORTED, RadarRuntimeContract.inspect(loader(resources)));
    }

    @Test void malformedOptionalArtifactCannotCrashMixinDiscovery() {
        var resources = new java.util.HashMap<>(resources("getFilterTarget", "block/monitor/MonitorBlockEntity"));
        resources.put(ROOT + "block/datalink/DataLinkBlockItem.class", new byte[0]);
        assertEquals(RadarRuntimeContract.State.UNSUPPORTED, RadarRuntimeContract.inspect(loader(resources)));
    }

    @Test void modernPublicRegistryAndNativeRendererEnableDedicatedAdapter() {
        assertEquals(RadarRuntimeContract.State.MODERN_MONITOR,
            RadarRuntimeContract.inspect(loader(modernResources())));
    }

    @Test void changedModernRendererOrPublicContactContractFailsClosed() {
        for (String owner : java.util.List.of("block/monitor/MonitorRenderer", "api/network/RadarNetworkApi", "api/monitor/MonitorRadarSnapshot")) {
            var resources = modernResources();
            resources.put(ROOT + owner + ".class", methodClass(owner, "changed", "()V"));
            assertEquals(RadarRuntimeContract.State.UNSUPPORTED, RadarRuntimeContract.inspect(loader(resources)));
        }
    }

    private static java.util.HashMap<String, byte[]> modernResources() {
        var resources = new java.util.HashMap<String, byte[]>();
        resources.put(ROOT + "block/behavior/networks/NetworkData.class", new byte[0]);
        resources.put(ROOT + "block/radar/behavior/IRadar.class", new byte[0]);
        resources.put(ROOT + "api/datalink/RadarDataLinkRegistry.class", methodClass("api/datalink/RadarDataLinkRegistry", "register",
            "(Lcom/happysg/radar/api/datalink/RadarDataLinkProvider;)V"));
        resources.put(ROOT + "api/network/RadarNetworkApi.class", methodClass("api/network/RadarNetworkApi", "getContacts",
            "(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;)Ljava/util/Collection;"));
        resources.put(ROOT + "block/monitor/MonitorBlockEntity.class", methodClass("block/monitor/MonitorBlockEntity", "getRadarSnapshots", "()Ljava/util/List;"));
        resources.put(ROOT + "api/monitor/MonitorRadarSnapshot.class", methodClass("api/monitor/MonitorRadarSnapshot", "sourceSublevelId", "()Ljava/util/UUID;"));
        resources.put(ROOT + "block/monitor/MonitorRenderer.class", methodClass("block/monitor/MonitorRenderer", "renderRadarDisplay",
            "(Lcom/happysg/radar/block/monitor/MonitorBlockEntity;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;F)V"));
        return resources;
    }

    private static byte[] methodClass(String owner, String name, String descriptor) {
        ClassWriter writer = new ClassWriter(0);
        writer.visit(Opcodes.V21, Opcodes.ACC_PUBLIC, ROOT + owner, null, "java/lang/Object", null);
        writer.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_ABSTRACT, name, descriptor, null, null).visitEnd();
        writer.visitEnd();
        return writer.toByteArray();
    }

    private static Map<String, byte[]> resources(String methodName, String target) {
        ClassWriter writer = new ClassWriter(0);
        writer.visit(Opcodes.V21, Opcodes.ACC_PUBLIC, ROOT + "block/datalink/DataLinkBlockItem", null, "java/lang/Object", null);
        var method = writer.visitMethod(Opcodes.ACC_STATIC, methodName,
            "(Lnet/minecraft/world/level/block/entity/BlockEntity;Lnet/minecraft/world/level/block/state/BlockState;)"
                + "Lcom/happysg/radar/block/datalink/DataLinkBlockItem$FilterTarget;", null, null);
        method.visitCode();
        method.visitVarInsn(Opcodes.ALOAD, 0);
        method.visitTypeInsn(Opcodes.INSTANCEOF, ROOT + target);
        method.visitInsn(Opcodes.POP);
        method.visitInsn(Opcodes.ACONST_NULL);
        method.visitInsn(Opcodes.ARETURN);
        method.visitMaxs(1, 2);
        method.visitEnd();
        writer.visitEnd();
        return Map.of(ROOT + "block/behavior/networks/NetworkData.class", new byte[0],
            ROOT + "block/radar/behavior/IRadar.class", new byte[0],
            ROOT + "block/datalink/DataLinkBlockItem.class", writer.toByteArray());
    }

    private static ClassLoader loader(Map<String, byte[]> resources) {
        return new ClassLoader(null) {
            @Override public URL getResource(String name) {
                if (!resources.containsKey(name)) return null;
                try {
                    return java.net.URI.create("file:/radar-contract-fixture").toURL();
                } catch (java.net.MalformedURLException impossible) {
                    throw new AssertionError(impossible);
                }
            }
            @Override public InputStream getResourceAsStream(String name) {
                byte[] bytes = resources.get(name);
                return bytes == null ? null : new ByteArrayInputStream(bytes);
            }
            @Override protected Class<?> loadClass(String name, boolean resolve) {
                throw new AssertionError("Contract inspection must not load " + name);
            }
        };
    }
}
