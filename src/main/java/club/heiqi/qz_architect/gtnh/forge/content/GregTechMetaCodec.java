package club.heiqi.qz_architect.gtnh.forge.content;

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
    public static void write(SemanticValue state, NBTTagCompound tag) throws IOException {
        state = GregTechMetaState.normalize(state);
        if (SemanticFields.get(state, "color") != null) tag.setByte("mColor", (byte) (SemanticFields.integer(state, "color", -1) + 1));
        SemanticValue outputs = SemanticFields.get(state, "redstone_outputs");
        if (outputs != null) {
            byte[] values = new byte[6];
            for (int i = 0; i < 6; i++) values[i] = (byte) SemanticFields.integer(outputs, GregTechMetaState.SIDES.get(i), 0);
            tag.setByteArray("mRedstoneSided", values);
        }
        for (String[] field : new String[][] {{"strong_redstone", "mStrongRedstone"}, {"connections", "mConnections"}, {"input_disabled", "mDisableInput"}, {"last_received_sides", "mLastReceivedFrom"}})
            if (SemanticFields.get(state, field[0]) != null) tag.setByte(field[1], (byte) (GregTechMetaState.bits(SemanticFields.get(state, field[0]))
                | (field[0].equals("connections") ? SemanticFields.integer(state, "connection_flags", 0) : 0)));
        String last = SemanticFields.text(state, "last_received_facing");
        if (last != null) tag.setByte("mLastReceivedFrom", (byte) (last.equals("none") ? 6 : GregTechMetaState.SIDES.indexOf(last)));
        for (String[] field : new String[][] {{"stored_energy", "mStoredEnergy"}, {"stored_steam", "mStoredSteam"}}) {
            SemanticValue value = club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaResources.resource(state, field[0]);
            if (value != null) tag.setLong(field[1], value.bits());
        }
        SemanticValue fluids = club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaResources.resource(state, "fluids");
        if (fluids != null) for (java.util.Map.Entry<String, SemanticValue> fluid : fluids.propertyValues().entrySet())
            tag.setTag(GregTechMetaContent.tankField(GregTechMetaContent.definition(SemanticFields.text(state, "machine")), fluid.getKey()), fluidTag(fluid.getValue()));
        SemanticValue ghost = SemanticFields.get(state, "ghost_circuit");
        if (ghost != null && SemanticFields.get(ghost, "item") != null) {
            NBTTagList items = tag.getTagList("Inventory", 10);
            NBTTagCompound item = new NBTTagCompound();
            GregTechMetaContent.circuit(GregTechMetaContent.definition(SemanticFields.text(state, "machine")), ghost).writeToNBT(item);
            item.setInteger("IntSlot", SemanticFields.integer(ghost, "slot", -1));
            items.appendTag(item);
            tag.setTag("Inventory", items);
        }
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
