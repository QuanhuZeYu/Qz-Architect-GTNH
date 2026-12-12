package club.heiqi.qz_architect.building.shape;

import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import net.minecraft.block.Block;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

import club.heiqi.qz_architect.core.construction.ConstructionData.Material;
import club.heiqi.qz_architect.core.instance.MaterialContainer;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent.HostEncodingGap;
import club.heiqi.qz_architect.platform.forge.instance.ForgeStoredItems;

/** 与原生拆下的成品一致：发光由物品身份区分，窗格与覆层分别计件。 */
final class ShapeMaterials {

    private static final String CLADDING = "ArchitectureCraft:cladding";

    private ShapeMaterials() {}

    private static Item cladding() {
        Object item = Item.itemRegistry.getObject(CLADDING);
        if (item == null || !CLADDING.equals(Item.itemRegistry.getNameForObject(item))
            || !"gcewing.architecture.common.item.ItemCladding".equals(item.getClass().getName())) {
            return null;
        }
        return (Item) item;
    }

    static String problem(Block block, ShapeState state) {
        Item product = Item.getItemFromBlock(block);
        if (product == null || !"gcewing.architecture.common.shape.ShapeItem".equals(product.getClass().getName())
            || Block.getBlockFromItem(product) != block) {
            return "建筑工艺异形成品物品不可用";
        }
        if (ShapeBlocks.material(state.base) == null) {
            return "缺少建筑工艺主材：" + state.base;
        }
        if (state.secondary == null) {
            return "";
        }
        Block secondary = ShapeBlocks.material(state.secondary);
        if (secondary == null) {
            return "缺少建筑工艺副材：" + state.secondary;
        }
        if (state.window()) {
            return Item.getItemFromBlock(secondary) == null ? "缺少建筑窗玻璃板物品" : "";
        }
        return cladding() == null ? "缺少建筑工艺饰面板物品" : "";
    }

    static List<Material> products(Block block, ShapeState state) throws IOException {
        ItemStack product = new ItemStack(block, 1, 0);
        NBTTagCompound tag = new NBTTagCompound();
        ShapeTags.product(tag, state);
        product.setTagCompound(tag);
        Material main = exact(product);
        if (state.secondary == null) {
            return Collections.singletonList(main);
        }
        ItemStack secondary;
        if (state.window()) {
            secondary = new ItemStack(ShapeBlocks.material(state.secondary), 1, state.secondaryMeta);
        } else {
            secondary = new ItemStack(cladding(), 1, state.secondaryMeta);
            NBTTagCompound cover = new NBTTagCompound();
            cover.setString("block", state.secondary);
            secondary.setTagCompound(cover);
        }
        return Arrays.asList(main, exact(secondary));
    }

    private static Material exact(ItemStack stack) throws IOException {
        MaterialContainer.Key key = ForgeStoredItems.key(stack);
        if (key == null || ForgeStoredItems.restore(key, 1) == null) {
            throw new HostEncodingGap("建筑工艺成品不能无损恢复");
        }
        return new Material(key.identity, key.damage, 1, key.tag());
    }
}
