package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.lang.reflect.Method;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMachineModeProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 模式控制器的共同工作许可在盖板归属预检、归一后准备，配置完成后写回。 */
final class GregTechMetaCommonConfiguration {
    private GregTechMetaCommonConfiguration() {}

    static WorkPermission prepareWorkPermission(TileEntity tile, SemanticValue state, ForgeGregTechMachines.Definition definition)
        throws IOException {
        GregTechConfiguration.Declaration configuration = definition.profiles.configuration();
        if (!configuration.profileIds.contains(GregTechMachineModeProfile.ID) || !configuration.commonFields.contains("work_allowed")) return null;
        SemanticValue value = SemanticFields.get(state, "work_allowed");
        if (value == null) return null;
        if (value.type != SemanticValue.Type.BOOLEAN) throw new ForgeBlockContent.HostEncodingGap("GT工作许可须为BOOLEAN");
        boolean allowed = value.bits() != 0;
        try {
            Class<?> type = tile.getClass();
            Method getter = GregTechAbi.method(type, "isAllowedToWork", GregTechMetaFacts.BASE, boolean.class);
            Method setter = GregTechAbi.method(type, allowed ? "enableWorking" : "disableWorking", GregTechMetaFacts.BASE, void.class);
            return new WorkPermission(tile, allowed, getter, setter);
        } catch (ReflectiveOperationException | IOException | LinkageError failure) {
            throw GregTechAbi.expectedGap("GT工作许可原生ABI未准入", failure);
        }
    }

    static final class WorkPermission {
        private final TileEntity tile;
        private final boolean allowed;
        private final Method getter, setter;

        private WorkPermission(TileEntity tile, boolean allowed, Method getter, Method setter) {
            this.tile = tile;
            this.allowed = allowed;
            this.getter = getter;
            this.setter = setter;
        }

        void apply() throws IOException {
            if (read() == allowed) return;
            GregTechAbi.call(setter, tile);
            if (read() != allowed) throw new IOException("GT工作许可原生读回不符");
        }

        private boolean read() throws IOException { return (Boolean) GregTechAbi.call(getter, tile); }
    }
}
