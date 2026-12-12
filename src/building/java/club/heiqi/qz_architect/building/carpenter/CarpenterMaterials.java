package club.heiqi.qz_architect.building.carpenter;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.BlockDirectional;
import net.minecraft.block.BlockQuartz;
import net.minecraft.block.BlockRotatedPillar;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;

import club.heiqi.qz_architect.building.carpenter.CarpenterNative.Kind;
import club.heiqi.qz_architect.building.carpenter.CarpenterState.Part;
import club.heiqi.qz_architect.core.construction.ConstructionData.Material;
import club.heiqi.qz_architect.core.instance.MaterialContainer;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent.HostEncodingGap;
import club.heiqi.qz_architect.platform.forge.instance.ForgeStoredItems;

/** 属性槽保存实际装上的物品；可旋转覆盖物的放置姿态不是背包中的品种。 */
public final class CarpenterMaterials {
    private CarpenterMaterials() {}

    public static ItemStack stack(Part part) throws HostEncodingGap {
        if (part == null) {
            return null;
        }
        Item item = (Item) Item.itemRegistry.getObject(part.item);
        if (item == null || !part.item.equals(Item.itemRegistry.getNameForObject(item))) {
            throw new HostEncodingGap("缺少木匠装饰物品：" + part.item);
        }
        ItemStack stack = new ItemStack(item, 1, part.meta);
        if (stack.getItemDamage() != part.meta || stack.hasTagCompound()) {
            throw new HostEncodingGap("木匠装饰物品状态不能无损重建：" + part.item);
        }
        return stack;
    }

    static List<Material> products(CarpenterNative api, CarpenterState state) throws IOException {
        Block block = CarpenterBlocks.block(state.contract);
        Item item = block == null ? null : Item.getItemFromBlock(block);
        if (!(item instanceof ItemBlock) || Block.getBlockFromItem(item) != block
            || !state.contract.equals(Item.itemRegistry.getNameForObject(item))
            || CarpenterSemantics.SLOPE.equals(state.contract)
                && !"com.carpentersblocks.block.ItemBlockCarpentersSlope".equals(item.getClass().getName())) {
            throw new HostEncodingGap("木匠方块缺少匹配的成品：" + state.contract);
        }
        List<Material> result = new ArrayList<>();
        result.add(exact(new ItemStack(item, 1, state.mainMeta())));
        Part body = state.cover(CarpenterState.BODY);
        if (CarpenterSemantics.SLOPE.equals(state.contract) && body != null) {
            Block base = Block.getBlockFromItem(stack(body).getItem());
            if (base == null || !base.isOpaqueCube()) {
                for (int side = 0; side < CarpenterState.BODY; side++) {
                    if (state.cover(side) != null) throw new HostEncodingGap("透明主材的木匠坡不允许安装侧盖");
                }
            }
        }
        for (int side = 0; side <= CarpenterState.BODY; side++) {
            api.checkDesign(state.design(side));
            add(result, api, Kind.COVER, side, state.cover(side));
            add(result, api, Kind.DYE, side, state.dye(side));
            add(result, api, Kind.OVERLAY, side, state.overlay(side));
        }
        add(result, api, Kind.LIGHT, CarpenterState.BODY, state.illuminator);
        return result;
    }

    private static void add(List<Material> result, CarpenterNative api, Kind kind, int side, Part part)
        throws IOException {
        if (part == null) {
            return;
        }
        ItemStack stack = stack(part);
        if (kind == Kind.COVER) {
            Block block = Block.getBlockFromItem(stack.getItem());
            if (!(stack.getItem() instanceof ItemBlock) || block == null
                || Item.getItemFromBlock(block) != stack.getItem()) {
                throw new HostEncodingGap("木匠覆盖物没有对应方块：" + part.item);
            }
            boolean rotates = block instanceof BlockQuartz || block instanceof BlockRotatedPillar
                || block instanceof BlockDirectional;
            if (rotates && !part.item.startsWith("minecraft:")) {
                throw new HostEncodingGap("木匠覆盖物缺少已知方向映射：" + part.item);
            }
            if (rotates && block.getItemDropped(part.meta, new Random(0), 0) == stack.getItem()) {
                stack.setItemDamage(block.damageDropped(part.meta));
            }
        }
        api.check(kind, side, stack);
        result.add(exact(stack));
    }

    private static Material exact(ItemStack stack) throws IOException {
        MaterialContainer.Key key = ForgeStoredItems.key(stack);
        if (key == null || ForgeStoredItems.restore(key, 1) == null) {
            throw new HostEncodingGap("木匠成品无法按实际物品取料");
        }
        return new Material(key.identity, key.damage, 1, key.tag());
    }
}
