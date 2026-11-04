package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import gregtech.api.interfaces.IConfigurationCircuitSupport;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.content.InventoryCapture;

/** 只认领配置电路的IntSlot；实际物品库存仍由公共InventoryConstruction负责。 */
final class GregTechMetaCircuitBinding implements GregTechMetaBindings.Binding {
    public boolean probe(Object prototype) { return prototype instanceof IConfigurationCircuitSupport && ((IConfigurationCircuitSupport) prototype).allowSelectCircuit(); }
    public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound source, NBTTagCompound physical, int slots) throws IOException {
        if (definition.circuitSlot < 0 || definition.circuitSlot >= slots) throw new ForgeBlockContent.HostEncodingGap("GT配置电路槽越界");
        NBTTagList original = source.getTagList("Inventory", 10), kept = new NBTTagList();
        SemanticValue selected = SemanticValue.properties();
        boolean seen = false;
        for (int i = 0; i < original.tagCount(); i++) {
            NBTTagCompound item = (NBTTagCompound) original.getCompoundTagAt(i).copy();
            if (!item.hasKey("IntSlot", 3)) throw new ForgeBlockContent.HostEncodingGap("GT配置库存项缺少INT槽位");
            if (item.getInteger("IntSlot") != definition.circuitSlot) { kept.appendTag(item); continue; }
            if (seen || !item.hasKey("Count", 1) || item.getByte("Count") != 0) throw new ForgeBlockContent.HostEncodingGap("GT电路槽不是唯一零数量幽灵项");
            seen = true;
            item.removeTag("IntSlot"); item.setByte("Count", (byte) 1);
            SemanticValue value = InventoryCapture.item(item);
            if (value == null) throw new ForgeBlockContent.HostEncodingGap("GT幽灵电路缺少完整命名物品");
            selected = SemanticValue.properties(SemanticValue.property("slot", SemanticValue.intValue(definition.circuitSlot)), SemanticValue.property("item", value));
        }
        GregTechMetaContent.circuit(definition, selected);
        physical.setTag("Inventory", kept);
        return selected;
    }
    public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException {
        GregTechMetaContent.circuit(definition, values);
        if (meta != null && (!(meta instanceof IConfigurationCircuitSupport) || !((IConfigurationCircuitSupport) meta).allowSelectCircuit()
            || ((IConfigurationCircuitSupport) meta).getCircuitSlot() != definition.circuitSlot))
            throw new ForgeBlockContent.HostEncodingGap("GT现场未开放目标配置电路槽");
    }
    public void apply(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException {
        preflight(definition, values, meta);
        try { meta.getClass().getMethod("setInventorySlotContents", int.class, ItemStack.class).invoke(meta, definition.circuitSlot, GregTechMetaContent.circuit(definition, values)); }
        catch (ReflectiveOperationException error) { throw new IOException("GT配置电路写入失败", ForgeGregTechMachines.cause(error)); }
    }
    public void write(ForgeGregTechMachines.Definition definition, SemanticValue values, NBTTagCompound tag) throws IOException {
        ItemStack selected = GregTechMetaContent.circuit(definition, values);
        NBTTagList original = tag.getTagList("Inventory", 10), kept = new NBTTagList();
        for (int i = 0; i < original.tagCount(); i++) if (original.getCompoundTagAt(i).getInteger("IntSlot") != definition.circuitSlot) kept.appendTag(original.getCompoundTagAt(i).copy());
        if (selected != null) {
            NBTTagCompound item = new NBTTagCompound(); selected.writeToNBT(item);
            item.setInteger("IntSlot", definition.circuitSlot); kept.appendTag(item);
        }
        tag.setTag("Inventory", kept);
    }
}
