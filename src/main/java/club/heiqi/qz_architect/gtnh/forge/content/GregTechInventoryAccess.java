package club.heiqi.qz_architect.gtnh.forge.content;

import java.util.Set;

import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;

import club.heiqi.qz_architect.platform.forge.construction.ForgeInventoryConstruction;

/**
 * 实物槽按实际 MTE 方法验收；仅 basic 的电池/special GUI 槽补足自动化校验所排除的入口。
 * 每次访问持有分派时的载体、MTE、用途Definition与隐藏槽引用，原生操作仍在各方法调用时执行。
 */
final class GregTechInventoryAccess implements ForgeInventoryConstruction.Access {
    private final TileEntity tile;
    private final Object meta;
    private final ForgeGregTechMachines.Definition fixed;
    private final Set<Integer> hidden;
    private final IInventory inventory;

    GregTechInventoryAccess(TileEntity tile, Object meta, ForgeGregTechMachines.Definition fixed, Set<Integer> hidden) {
        this.tile = tile;
        this.meta = meta;
        this.fixed = fixed;
        this.hidden = hidden;
        inventory = (IInventory) tile;
    }

    private Object call(String name, Class<?>[] types, Object... args) {
        try { return meta.getClass().getMethod(name, types).invoke(meta, args); }
        catch (ReflectiveOperationException error) { throw new IllegalStateException("GT库存能力调用失败：" + name, ForgeGregTechMachines.cause(error)); }
    }

    @Override
    public int size() { return inventory.getSizeInventory(); }

    @Override
    public ItemStack get(int slot) { return hidden.contains(slot) ? null : inventory.getStackInSlot(slot); }

    @Override
    public boolean accepts(int slot, ItemStack item) {
        if (hidden.contains(slot) || slot == fixed.circuitSlot || slot < 0 || slot >= size()) return false;
        if (inventory.isItemValidForSlot(slot, item)) return true;
        if (!fixed.family.equals("basic")) return false;
        int special = ((Number) call("getSpecialSlotIndex", new Class<?>[0])).intValue();
        if (slot == special) return true;
        for (String prefix : new String[] {"recharger", "decharger"}) {
            int start = ((Number) call(prefix + "SlotStartIndex", new Class<?>[0])).intValue();
            int count = ((Number) call(prefix + "SlotCount", new Class<?>[0])).intValue();
            if (slot >= start && slot < start + count) return true;
        }
        return false;
    }

    @Override
    public int limit(int slot, ItemStack item) {
        if(hidden.contains(slot))return 0;
        return ((Number) call("getStackSizeLimit", new Class<?>[] {int.class, ItemStack.class}, slot, item)).intValue();
    }

    @Override
    public void set(int slot, ItemStack item) {
        if (!accepts(slot, item) || item.stackSize > limit(slot, item)) throw new IllegalArgumentException("GT槽拒绝目标物品或堆叠数量");
        // 原生setter经reobf映射；保留MTE直接写槽，避免载体统一化物品。
        ((IInventory) meta).setInventorySlotContents(slot, item);
        tile.markDirty();
    }
}
