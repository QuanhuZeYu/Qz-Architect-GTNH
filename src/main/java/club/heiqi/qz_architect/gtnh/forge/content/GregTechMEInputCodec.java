package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMEInputProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.content.ForgeInventoryCodec;
import club.heiqi.qz_architect.platform.forge.content.ForgeSemanticNbt;
import club.heiqi.qz_architect.platform.forge.content.InventoryCapture;

/** 只翻译玩家策略及手动config；extracted/数量镜像和proxy从不进入解析或目标编码。 */
final class GregTechMEInputCodec {
    private GregTechMEInputCodec() {}
    static String automaticKey(boolean item) { return item ? "autoStock" : "autoPull"; }
    static String minimumKey(boolean item) { return item ? "minAutoPullStackSize" : "minAmount"; }
    static SemanticValue read(GregTechMEInputProfile profile, boolean item, NBTTagCompound source) throws IOException {
        String problem = profile.sourceProblem(ForgeSemanticNbt.project(source));
        if (!problem.isEmpty()) throw gap(problem);
        boolean automatic = source.getBoolean(automaticKey(item));
        List<SemanticValue> templates = new ArrayList<>();
        if (!automatic) {
            if (!source.hasKey("slots", 9)) throw gap("ME手动模板来源缺slots列表");
            NBTTagList list = (NBTTagList) source.getTag("slots");
            if (list.tagCount() > 0 && list.func_150303_d() != 10) throw gap("ME手动slots不是compound列表");
            if (list.tagCount() > GregTechMEInputProfile.TEMPLATE_SLOTS) throw gap("ME手动模板超出原生布局");
            Map<Integer, SemanticValue> sorted = new TreeMap<>();
            java.util.Set<Integer> occupied = new java.util.HashSet<>();
            for (int at = 0; at < list.tagCount(); at++) {
                NBTTagCompound entry = list.getCompoundTagAt(at);
                int slot = entry.getInteger("index");
                if (!entry.hasKey("index", 3) || slot < 0 || slot >= GregTechMEInputProfile.TEMPLATE_SLOTS || !occupied.add(slot))
                    throw gap("ME手动模板index缺失/重复/越界");
                // 原保存跳过null Slot；保空模板意图而不回放index-only，避免Bus空config构造缺陷。
                if (!entry.hasKey("config")) continue;
                if (!entry.hasKey("config", 10)) throw gap("ME手动模板config不是compound");
                NBTTagCompound config = entry.getCompoundTag("config");
                if (config.hasNoTags()) continue;
                sorted.put(slot, item ? item(config) : fluid(config));
            }
            for (Map.Entry<Integer, SemanticValue> entry : sorted.entrySet()) templates.add(GregTechMEInputProfile.entry(entry.getKey(), entry.getValue()));
        }
        return GregTechMEInputProfile.value(profile.medium(), automatic, source.getInteger(minimumKey(item)),
            source.getInteger("refreshTime"), source.getBoolean("additionalConnection"), templates);
    }
    static SemanticValue item(NBTTagCompound raw) throws IOException {
        NBTTagCompound template = (NBTTagCompound) raw.copy(); template.setByte("Count", (byte) 1);
        SemanticValue value = InventoryCapture.item(template);
        if (value == null) throw gap("ME物品模板缺完整命名键");
        ItemStack nativeStack = ForgeInventoryCodec.stack(value);
        NBTTagCompound restored = new NBTTagCompound(); nativeStack.writeToNBT(restored);
        if (!template.equals(restored)) throw gap("ME物品模板含原生ItemStack不能保留的资料");
        return value;
    }
    static SemanticValue fluid(NBTTagCompound raw) throws IOException {
        if (!raw.hasKey("FluidName", 8)) throw gap("ME流体模板缺FluidName");
        for (Object key : raw.func_150296_c()) if (!java.util.Arrays.asList("FluidName", "Amount", "Tag").contains(key))
            throw gap("ME流体模板含原生不能保留的字段：" + key);
        Fluid fluid = FluidRegistry.getFluid(raw.getString("FluidName"));
        if (fluid == null) throw gap("ME流体模板没有原生注册引用");
        SemanticValue value = SemanticValue.properties(SemanticValue.property("fluid", SemanticValue.text(fluid.getName())),
            SemanticValue.property("amount", SemanticValue.intValue(1)));
        if (raw.hasKey("Tag")) {
            if (!raw.hasKey("Tag", 10)) throw gap("ME流体模板Tag不是compound");
            value = SemanticFields.with(value, "tag", ForgeSemanticNbt.project(raw.getCompoundTag("Tag")));
        }
        return value;
    }
    static FluidStack fluidStack(SemanticValue value) throws IOException {
        String name = SemanticFields.text(value, "fluid"); Fluid fluid = FluidRegistry.getFluid(name);
        if (fluid == null || !name.equals(fluid.getName())) throw gap("ME模板流体注册身份不可用：" + name);
        FluidStack stack = new FluidStack(fluid, 1);
        SemanticValue tag = SemanticFields.get(value, "tag");
        if (tag != null) stack.tag = ForgeSemanticNbt.compound(tag);
        return stack;
    }
    static Object template(boolean item, SemanticValue value) throws IOException {
        return value == null ? null : item ? ForgeInventoryCodec.stack(value) : fluidStack(value);
    }
    static SemanticValue[] templates(SemanticValue value) {
        SemanticValue[] result = new SemanticValue[GregTechMEInputProfile.TEMPLATE_SLOTS];
        for (SemanticValue entry : SemanticFields.get(value, "templates").list())
            result[SemanticFields.integer(entry, "slot", -1)] = SemanticFields.get(entry, "template");
        return result;
    }
    static void write(boolean item, SemanticValue value, NBTTagCompound tag) throws IOException {
        // 新建只编码正式玩家意图；原位角色由Binding.writeExisting显式负责。
        boolean automatic = SemanticFields.flag(value, "automatic");
        tag.setBoolean(automaticKey(item), automatic);
        tag.setInteger(minimumKey(item), SemanticFields.integer(value, "minimum", -1));
        tag.setInteger("refreshTime", SemanticFields.integer(value, "refresh_ticks", -1));
        tag.setBoolean("additionalConnection", SemanticFields.flag(value, "all_sides"));
        tag.setInteger("version", 1);
        // 新建只编码玩家意图；自动生成列表交原生装载/tick生命周期生成。
        NBTTagList next = new NBTTagList();
        if (automatic) { tag.setTag("slots", next); return; }
        SemanticValue[] templates = templates(value);
        for (int slot = 0; slot < templates.length; slot++) if (templates[slot] != null) {
            NBTTagCompound entry = new NBTTagCompound();
            NBTTagCompound config = new NBTTagCompound(); Object nativeTemplate = template(item, templates[slot]);
            if (item) ((ItemStack) nativeTemplate).writeToNBT(config); else ((FluidStack) nativeTemplate).writeToNBT(config);
            entry.setInteger("index", slot); entry.setTag("config", config); next.appendTag(entry);
        }
        tag.setTag("slots", next);
    }
    static ForgeBlockContent.HostEncodingGap gap(String message) { return new ForgeBlockContent.HostEncodingGap(message); }
}
