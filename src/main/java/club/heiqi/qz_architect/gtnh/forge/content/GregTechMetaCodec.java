package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaState;
import club.heiqi.qz_architect.platform.forge.content.ForgeInventoryCodec;

/** 创造复原从正式目标编码 common 字段，不回填未经解释的六侧来源状态。 */
public final class GregTechMetaCodec {
    private GregTechMetaCodec() {}
    public static void write(SemanticValue state, NBTTagCompound tag, ForgeGregTechMachines.Definition definition) throws IOException {
        write(state, tag, definition, false);
    }
    static void write(SemanticValue state, NBTTagCompound tag, ForgeGregTechMachines.Definition definition, boolean existing) throws IOException {
        state = definition.profiles.normalize(state);
        if (SemanticFields.get(state, "color") != null) tag.setByte("mColor", (byte) (SemanticFields.integer(state, "color", -1) + 1));
        SemanticValue outputs = SemanticFields.get(state, "redstone_outputs");
        if (outputs != null) {
            byte[] values = new byte[6];
            for (int i = 0; i < 6; i++) values[i] = (byte) SemanticFields.integer(outputs, GregTechMetaState.SIDES.get(i), 0);
            tag.setByteArray("mRedstoneSided", values);
        }
        for (String[] field : new String[][] {{"strong_redstone", "mStrongRedstone"}, {"connections", "mConnections"}, {"input_disabled", "mDisableInput"}})
            if (SemanticFields.get(state, field[0]) != null && !(field[0].equals("connections")
                && club.heiqi.qz_architect.gtnh.content.gregtech.GregTechFluidPipeProfile.automaticTopology(state))) tag.setByte(field[1], (byte) (GregTechMetaState.bits(SemanticFields.get(state, field[0]))
                | (field[0].equals("connections") ? SemanticFields.integer(state, "connection_flags", 0) : 0)));
        // 收货历史不从目标编码；同TE保fresh当前值，新TE沿原生load默认。
        // profile先清理来源并编码命名配置；存储资源由正式resources独占，须在其后写回。
        definition.profiles.write(definition, state, tag, existing);
        definition.profiles.machineConfiguration().write(state, tag);
        for (String[] field : new String[][] {{"stored_energy", "mStoredEnergy"}, {"stored_steam", "mStoredSteam"}}) {
            SemanticValue value = club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaResources.resource(state, field[0]);
            if (value != null) tag.setLong(field[1], value.bits());
        }
        SemanticValue fluids = club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaResources.resource(state, "fluids");
        if (fluids != null && !GregTechFluidPipeBinding.supported(definition.prototype())) for (java.util.Map.Entry<String, SemanticValue> fluid : fluids.propertyValues().entrySet())
            tag.setTag(GregTechMetaContent.tankField(definition, fluid.getKey()), fluidTag(fluid.getValue()));
        if (SemanticFields.get(state, "covers") != null) tag.setTag("gt.covers", GregTechCoverContent.encodeForRestore(state, definition.covers));
    }

    static NBTTagCompound fluidTag(SemanticValue fluid) throws IOException {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setString("FluidName", SemanticFields.text(fluid, "fluid"));
        tag.setInteger("Amount", SemanticFields.integer(fluid, "amount", -1));
        SemanticValue extra = SemanticFields.get(fluid, "tag");
        if (extra != null) tag.setTag("Tag", club.heiqi.qz_architect.platform.forge.content.ForgeSemanticNbt.compound(extra));
        return tag;
    }
}
