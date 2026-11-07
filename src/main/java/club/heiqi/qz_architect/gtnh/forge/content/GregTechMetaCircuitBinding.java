package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import net.minecraft.inventory.IInventory;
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
    /** 父类工具接口可能继承到零槽仓；只有实际本地槽或所属模块的明确映射才能声明ghost。 */
    static int slot(Object prototype) {
        if (!(prototype instanceof IConfigurationCircuitSupport) || !((IConfigurationCircuitSupport) prototype).allowSelectCircuit()) return -1;
        int slot = ((IConfigurationCircuitSupport) prototype).getCircuitSlot();
        if (slot < 0) return -1;
        if (GregTechCompressedInputBinding.inputPrototype(prototype)) return slot;
        // 挤压仓注册原型少最后一个backing位，配置电路按所属fresh布局映射。
        if (GregTechExtrusionBinding.supported(prototype)) return GregTechExtrusionBinding.circuitSlot(prototype);
        return prototype instanceof IInventory && slot < ((IInventory) prototype).getSizeInventory() ? slot : -1;
    }
    public boolean probe(Object prototype) { return slot(prototype) >= 0; }
    @Override public boolean supportsLocalConfiguration(ForgeGregTechMachines.Definition definition) {
        return GregTechExtrusionBinding.parentConfigurationAvailable(definition);
    }
    public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound source, NBTTagCompound physical, int slots) throws IOException {
        boolean compressed=GregTechCompressedInputBinding.inputPrototype(definition.prototype());
        int rawSlot=compressed?0:definition.circuitSlot;
        if (definition.circuitSlot < 0 || !compressed && definition.circuitSlot >= slots) throw new ForgeBlockContent.HostEncodingGap("GT配置电路槽越界");
        NBTTagList original = source.getTagList("Inventory", 10), kept = new NBTTagList();
        SemanticValue selected = SemanticValue.properties();
        boolean seen = false;
        for (int i = 0; i < original.tagCount(); i++) {
            NBTTagCompound item = (NBTTagCompound) original.getCompoundTagAt(i).copy();
            if (!item.hasKey("IntSlot", 3)) throw new ForgeBlockContent.HostEncodingGap("GT配置库存项缺少INT槽位");
            if (item.getInteger("IntSlot") != rawSlot) {
                if(compressed)throw new ForgeBlockContent.HostEncodingGap("压缩总线底层只接受raw0 ghost，其它来源保raw");
                kept.appendTag(item); continue;
            }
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
        if(GregTechCompressedInputBinding.inputPrototype(definition.prototype())){
            if(definition.compressedInput==null)throw new ForgeBlockContent.HostEncodingGap("压缩总线电路缺固定映射事实");
            definition.compressedInput.shape(meta==null?definition.prototype():meta);
        }
        if (meta != null && (!(meta instanceof IInventory) || !(meta instanceof IConfigurationCircuitSupport) || !((IConfigurationCircuitSupport) meta).allowSelectCircuit()
            || ((IConfigurationCircuitSupport) meta).getCircuitSlot() != definition.circuitSlot))
            throw new ForgeBlockContent.HostEncodingGap("GT现场未开放目标配置电路槽");
    }
    public void apply(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException {
        preflight(definition, values, meta);
        // 已装GT265的原生setter为func_70299_a；编译期接口绑定交给reobf处理。
        ((IInventory) meta).setInventorySlotContents(definition.circuitSlot, GregTechMetaContent.circuit(definition, values));
        if(GregTechCompressedInputBinding.inputPrototype(definition.prototype())&&!ItemStack.areItemStacksEqual(GregTechMetaContent.circuit(definition,values),definition.compressedInput.ghost(meta)))throw new IOException("压缩总线logical电路setter未精确落raw0");
    }
    static void verify(ForgeGregTechMachines.Definition definition,SemanticValue state,Object meta)throws IOException {
        ItemStack expected=GregTechMetaContent.circuit(definition,club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles.values(state,club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles.CIRCUIT));
        if(!ItemStack.areItemStacksEqual(expected,definition.compressedInput.ghost(meta)))throw new IOException("压缩总线原load后raw0与logical电路不符");
    }
    public void write(ForgeGregTechMachines.Definition definition, SemanticValue values, NBTTagCompound tag) throws IOException {
        ItemStack selected = GregTechMetaContent.circuit(definition, values);
        boolean compressed=GregTechCompressedInputBinding.inputPrototype(definition.prototype());int rawSlot=compressed?0:definition.circuitSlot;
        NBTTagList original = tag.getTagList("Inventory", 10), kept = new NBTTagList();
        for (int i = 0; i < original.tagCount(); i++) if (!compressed&&original.getCompoundTagAt(i).getInteger("IntSlot") != rawSlot) kept.appendTag(original.getCompoundTagAt(i).copy());
        if (selected != null) {
            NBTTagCompound item = new NBTTagCompound(); selected.writeToNBT(item);
            item.setInteger("IntSlot", rawSlot); kept.appendTag(item);
        }
        tag.setTag("Inventory", kept);
    }
}
