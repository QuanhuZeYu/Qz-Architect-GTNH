package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechInventoryLayout;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 将原始槽号映射到固定布局；只检查来源，不改写显示资料或决定现场物品准入。 */
final class GregTechInventorySourceLayout {
    private GregTechInventorySourceLayout() {}

    /** 显示项是否保留由机族显式决定；保留时仅核槽号，不解释其物品资料。 */
    static void check(NBTTagCompound raw, int slots, GregTechInventoryLayout layout, boolean retainDisplay, String label) throws IOException {
        if (slots != layout.backingSlots()) throw gap(label, "来源库存backing槽数变化");
        NBTTagList entries = entries(raw, label);
        if (entries == null) return;
        boolean[] seen = new boolean[layout.backingSlots()];
        for (int at = 0; at < entries.tagCount(); at++) {
            checkEntry(entries.getCompoundTagAt(at), layout, seen, retainDisplay, label);
        }
    }

    private static void checkEntry(NBTTagCompound entry, GregTechInventoryLayout layout, boolean[] seen, boolean retainDisplay, String label) throws IOException {
        int slot = checkIndex(entry, seen, label);
        if (layout.reservedSlot(slot)) throw gap(label, "来源保留槽存在实物");
        if (layout.displaySlot(slot) && !retainDisplay) throw gap(label, "来源显示槽资料保留原文，不作为收费实物回放");
        if (layout.realSlot(slot) && !layout.acceptsCount(slot, entry.hasKey("Count", 1) ? entry.getByte("Count") : -1))
            throw gap(label, "来源实物槽须为单件物品");
    }

    /** 模板解码前先核完整索引；未分类的 backing 槽仍交所属 Host，不附加角色或数量约束。 */
    static NBTTagList checkIndices(NBTTagCompound raw, int slots, String label) throws IOException {
        NBTTagList entries = entries(raw, label);
        if (entries == null) return null;
        boolean[] seen = new boolean[slots];
        for (int at = 0; at < entries.tagCount(); at++) checkIndex(entries.getCompoundTagAt(at), seen, label);
        return entries;
    }

    private static NBTTagList entries(NBTTagCompound raw, String label) throws IOException {
        if (!raw.hasKey("Inventory")) return null;
        if (!raw.hasKey("Inventory", 9)) throw gap(label, "来源库存不是列表");
        NBTTagList entries = (NBTTagList) raw.getTag("Inventory");
        if (entries.tagCount() > 0 && entries.func_150303_d() != 10) throw gap(label, "来源库存项不是compound");
        return entries;
    }

    private static int checkIndex(NBTTagCompound entry, boolean[] seen, String label) throws IOException {
        if (!entry.hasKey("IntSlot", 3)) throw gap(label, "来源库存缺少INT槽号");
        int slot = entry.getInteger("IntSlot");
        if (slot < 0 || slot >= seen.length || seen[slot]) throw gap(label, "来源库存槽号越界或重复");
        seen[slot] = true;
        return slot;
    }

    private static IOException gap(String label, String detail) { return new ForgeBlockContent.HostEncodingGap(label + "：" + detail); }
}
