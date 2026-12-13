package club.heiqi.qz_architect.gtnh.forge.content.enderio.conduit;

import static club.heiqi.qz_architect.core.content.SemanticFields.get;
import static club.heiqi.qz_architect.core.content.SemanticFields.text;

import java.util.Map;
import java.util.TreeMap;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;

import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.enderio.conduit.ConduitSemantics;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent.HostEncodingGap;

/** 普通管的锁定和末影管的过滤都是种类选择。只恢复命名流体，模板和管内的数量均不是材料。 */
final class ConduitFluids {
    private ConduitFluids() {}

    static String lock(NBTTagCompound body) throws HostEncodingGap {
        if (!ConduitCodec.flag(body, "fluidLocked")) return "";
        return name(body.getCompoundTag("tank"));
    }

    static SemanticValue filter(NBTTagCompound body, String key) throws HostEncodingGap {
        if (body.hasKey(key) && !body.hasKey(key, 10)) throw new HostEncodingGap("流体过滤器不是复合标签");
        NBTTagCompound filter = body.getCompoundTag(key);
        boolean blacklist = ConduitCodec.flag(filter, "isBlacklist");
        Map<String, SemanticValue> slots = new TreeMap<>();
        if (filter.hasKey("fluidFilter") || filter.hasKey("fluidStackFilter") && !filter.hasKey("fluidStackFilter", 9))
            throw new HostEncodingGap("流体过滤器需要当前版本的命名槽");
        if (filter.hasKey("fluidStackFilter")) {
            NBTTagList entries = (NBTTagList) filter.getTag("fluidStackFilter");
            if (entries.tagCount() > ConduitSemantics.FILTER_SLOTS || entries.tagCount() > 0 && entries.func_150303_d() != 10)
                throw new HostEncodingGap("流体过滤器槽数或元素类型无效");
            for (int i = 0; i < entries.tagCount(); i++) {
                NBTTagCompound slot = entries.getCompoundTagAt(i);
                int index = slot.getInteger("index");
                if (!slot.hasKey("index", 3) || index < 0 || index >= ConduitSemantics.FILTER_SLOTS
                    || slots.put(Integer.toString(index), SemanticValue.text(name(slot))) != null)
                    throw new HostEncodingGap("流体过滤器槽位越界或重复");
            }
        }
        // 原生载入只保留非空过滤器。空槽两种开关均表示不过滤，捕获与写后回读使用同一表示。
        return SemanticValue.properties(
            SemanticValue.property("blacklist", SemanticValue.bool(blacklist && !slots.isEmpty())),
            SemanticValue.property("slots", SemanticFields.value(slots)));
    }

    private static String name(NBTTagCompound stack) throws HostEncodingGap {
        String name = stack.getString("FluidName");
        if (name.isEmpty() || stack.hasKey("Tag")) throw new HostEncodingGap("流体选择需要无附加标签的命名流体");
        return name;
    }

    static void writeLock(NBTTagCompound body, String name) throws HostEncodingGap {
        if (name.isEmpty()) return;
        body.setBoolean("fluidLocked", true);
        body.setTag("tank", template(name));
    }

    static void writeFilter(NBTTagCompound body, String key, SemanticValue filter) throws HostEncodingGap {
        SemanticValue slots = get(filter, "slots");
        boolean blacklist = SemanticFields.flag(filter, "blacklist");
        if (slots.propertyValues().isEmpty()) return;
        NBTTagCompound result = new NBTTagCompound();
        result.setBoolean("isBlacklist", blacklist);
        NBTTagList list = new NBTTagList();
        for (String index : slots.propertyValues().keySet()) {
            NBTTagCompound slot = template(text(slots, index));
            slot.setInteger("index", Integer.parseInt(index));
            list.appendTag(slot);
        }
        result.setTag("fluidStackFilter", list);
        body.setTag(key, result);
    }

    private static NBTTagCompound template(String name) throws HostEncodingGap {
        Fluid fluid = FluidRegistry.getFluid(name);
        if (fluid == null || !name.equals(FluidRegistry.getFluidName(fluid)))
            throw new HostEncodingGap("当前宿主缺少导管使用的命名流体：" + name);
        return new FluidStack(fluid, 0).writeToNBT(new NBTTagCompound());
    }
}
