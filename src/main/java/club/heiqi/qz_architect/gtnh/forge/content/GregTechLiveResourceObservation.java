package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.util.Map;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 固定声明的保存前证据；原生保存仍可执行自身持久化副作用。 */
final class GregTechLiveResourceObservation {
    final ForgeGregTechMachines.Definition definition;
    final Object meta;
    final SemanticValue resources;
    private GregTechLiveResourceObservation(ForgeGregTechMachines.Definition definition, Object meta, SemanticValue resources) {
        this.definition = definition; this.meta = meta; this.resources = resources;
    }
    static NBTTagCompound identity(TileEntity tile) throws IOException {
        try {
            NBTTagCompound identity = new NBTTagCompound();
            identity.setInteger("mID", ((Number) tile.getClass().getMethod("getMetaTileID").invoke(tile)).intValue());
            return identity;
        } catch (ReflectiveOperationException failure) { throw new IOException("GT保存前身份读取失败", ForgeGregTechMachines.cause(failure)); }
    }
    static GregTechLiveResourceObservation capture(TileEntity tile, Map<String, ForgeGregTechMachines.Definition> definitions, GregTechMachineNames names) throws IOException {
        String name = names.semantic(identity(tile).getInteger("mID"));
        return name == null ? null : capture(tile, definitions.get(name));
    }
    static GregTechLiveResourceObservation capture(TileEntity tile, ForgeGregTechMachines.Definition definition) throws IOException {
        if (definition == null) return null;
        try {
            if (!definition.matches(tile)) return null;
            Object meta = tile.getClass().getMethod("getMetaTileEntity").invoke(tile);
            if (meta == null) return null;
            return new GregTechLiveResourceObservation(definition, meta, definition.profiles.captureLiveResourceObservation(definition, meta));
        } catch (ReflectiveOperationException failure) { throw new IOException("GT保存前资源身份读取失败", ForgeGregTechMachines.cause(failure)); }
    }
    void requireCurrent(TileEntity tile, ForgeGregTechMachines.Definition actual) throws IOException {
        try {
            if (actual != definition || !definition.matches(tile) || tile.getClass().getMethod("getMetaTileEntity").invoke(tile) != meta)
                throw new ForgeBlockContent.HostEncodingGap("GT保存前后固定资源身份变化");
        } catch (ReflectiveOperationException failure) { throw new IOException("GT保存后资源身份复核失败", ForgeGregTechMachines.cause(failure)); }
    }
}
