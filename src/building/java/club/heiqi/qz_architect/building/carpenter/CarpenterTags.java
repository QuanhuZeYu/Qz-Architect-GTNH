package club.heiqi.qz_architect.building.carpenter;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.tileentity.TileEntity;

import club.heiqi.qz_architect.building.carpenter.CarpenterState.Part;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent.HostEncodingGap;

/** 3.7.3 的三个方块共用 TEBase。物品按注册名跨存档，数字 ID 仅在写入当前世界时生成。 */
final class CarpenterTags {
    private static final String TYPE = "TileEntityCarpentersBlock";
    private static final Set<String> KEYS = new HashSet<>(Arrays.asList(
        "id", "x", "y", "z", "cbOwner", "cbAttrList", "cbMetadata", "cbDesign",
        "cbChiselDesign_0", "cbChiselDesign_1", "cbChiselDesign_2", "cbChiselDesign_3",
        "cbChiselDesign_4", "cbChiselDesign_5", "cbChiselDesign_6"));

    private CarpenterTags() {}

    static boolean nativeTile(TileEntity tile) {
        return tile != null && !tile.isInvalid()
            && "com.carpentersblocks.tileentity.TEBase".equals(tile.getClass().getName());
    }

    static CarpenterState read(String identity, NBTTagCompound tag) throws HostEncodingGap {
        if (tag == null || !TYPE.equals(tag.getString("id")) || !tag.hasKey("cbMetadata", 3)
            || !tag.hasKey("cbAttrList", 9) || !tag.hasKey("cbOwner", 8)) {
            throw new HostEncodingGap("木匠方块实体资料不完整");
        }
        for (Object key : tag.func_150296_c()) {
            if (!KEYS.contains(key)) {
                throw new HostEncodingGap("木匠方块含未知字段：" + key);
            }
        }
        if (!tag.hasKey("cbDesign", 8) || !tag.getString("cbDesign").isEmpty()) {
            throw new HostEncodingGap("木匠载体含未支持的主体图样");
        }
        String[] designs = new String[7];
        for (int side = 0; side <= CarpenterState.BODY; side++) {
            String key = "cbChiselDesign_" + side;
            if (!tag.hasKey(key, 8)) {
                throw new HostEncodingGap("木匠雕刻槽缺失：" + side);
            }
            designs[side] = tag.getString(key);
        }
        NBTTagList list = (NBTTagList) tag.getTag("cbAttrList");
        if (list.tagCount() > 22 || list.tagCount() > 0 && list.func_150303_d() != 10) {
            throw new HostEncodingGap("木匠装饰列表无效");
        }
        Part[] slots = new Part[22];
        for (int i = 0; i < list.tagCount(); i++) {
            NBTTagCompound entry = list.getCompoundTagAt(i);
            if (entry.func_150296_c().size() != 5 || !entry.hasKey("cbAttribute", 1)
                || !entry.hasKey("cbUniqueId", 8) || !entry.hasKey("id", 2) || !entry.hasKey("Damage", 2)
                || !entry.hasKey("Count", 1) || entry.getByte("Count") != 1) {
                throw new HostEncodingGap("木匠装饰含额外物品数据或数量异常");
            }
            int slot = entry.getByte("cbAttribute");
            if (slot < 0 || slot >= slots.length || slots[slot] != null) {
                throw new HostEncodingGap("木匠装饰槽未知或重复：" + slot);
            }
            slots[slot] = new Part(entry.getString("cbUniqueId"), entry.getShort("Damage"));
        }
        CarpenterState state = new CarpenterState(identity, tag.getInteger("cbMetadata"),
            Arrays.copyOfRange(slots, 0, 7), Arrays.copyOfRange(slots, 7, 14),
            Arrays.copyOfRange(slots, 14, 21), slots[21], designs);
        String problem = state.problem();
        if (!problem.isEmpty()) {
            throw new HostEncodingGap(problem);
        }
        return state;
    }

    static void write(NBTTagCompound tag, CarpenterState state) throws HostEncodingGap {
        // 创造来源可含历史所有者、旧版迁移键和任意物品；整份重建，不把来源当默认值。
        tag.func_150296_c().clear();
        tag.setString("id", TYPE);
        tag.setString("cbOwner", "");
        tag.setInteger("cbMetadata", state.shape);
        tag.setString("cbDesign", "");
        NBTTagList list = new NBTTagList();
        for (int side = 0; side <= CarpenterState.BODY; side++) {
            tag.setString("cbChiselDesign_" + side, state.design(side));
            append(list, side, state.cover(side));
            append(list, 7 + side, state.dye(side));
            append(list, 14 + side, state.overlay(side));
        }
        append(list, 21, state.illuminator);
        tag.setTag("cbAttrList", list);
    }

    private static void append(NBTTagList list, int slot, Part part) throws HostEncodingGap {
        if (part == null) {
            return;
        }
        ItemStack stack = CarpenterMaterials.stack(part);
        NBTTagCompound entry = stack.writeToNBT(new NBTTagCompound());
        entry.setByte("cbAttribute", (byte) slot);
        entry.setString("cbUniqueId", part.item);
        list.appendTag(entry);
    }

    static void verify(TileEntity tile, CarpenterState expected, String owner) throws HostEncodingGap {
        if (!nativeTile(tile)) {
            throw new HostEncodingGap("木匠方块安装主体不是 TEBase");
        }
        NBTTagCompound actual = new NBTTagCompound();
        tile.writeToNBT(actual);
        if (!owner.equals(actual.getString("cbOwner"))
            || !expected.value().equals(read(expected.contract, actual).value())) {
            throw new HostEncodingGap("木匠方块形状、装饰或施工作者核对失败");
        }
    }
}
