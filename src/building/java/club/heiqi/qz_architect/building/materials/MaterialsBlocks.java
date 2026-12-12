package club.heiqi.qz_architect.building.materials;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.block.Block;
import net.minecraft.item.Item;

import club.heiqi.qz_architect.building.material.DecorativeBlocks;
import club.heiqi.qz_architect.building.material.DecorativeFamily;

/** 只绑定已核对方块与成品类型的连续花色，旋转电梯不属于普通染色电梯。 */
public final class MaterialsBlocks {
    private static List<DecorativeFamily> active = Collections.emptyList();

    private MaterialsBlocks() {}

    public static List<DecorativeFamily> active() {
        return active;
    }

    public static void install() {
        List<DecorativeFamily> available = new ArrayList<>();
        bind(available, MaterialsSemantics.NATURA, "mods.natura.blocks.trees.Planks",
            "mods.natura.items.blocks.PlanksItem");
        bind(available, MaterialsSemantics.BIOMES, "biomesoplenty.common.blocks.BlockBOPPlank",
            "biomesoplenty.common.itemblocks.ItemBlockPlank");
        bind(available, MaterialsSemantics.BRICK, "tconstruct.tools.blocks.MultiBrick",
            "tconstruct.tools.itemblocks.MultiBrickItem");
        bind(available, MaterialsSemantics.FANCY, "tconstruct.tools.blocks.MultiBrickFancy",
            "tconstruct.tools.itemblocks.MultiBrickFancyItem");
        bind(available, MaterialsSemantics.METAL, "tconstruct.tools.blocks.MultiBrickMetal",
            "tconstruct.tools.itemblocks.MultiBrickMetalItem");
        bind(available, MaterialsSemantics.ELEVATOR, "openblocks.common.block.BlockElevator",
            "openblocks.common.item.ItemElevator");
        active = Collections.unmodifiableList(available);
    }

    private static void bind(List<DecorativeFamily> available, DecorativeFamily family,
        String blockType, String itemType) {
        Block block = (Block) Block.blockRegistry.getObject(family.identity);
        if (block == null || !blockType.equals(block.getClass().getName())) return;
        Item item = Item.getItemFromBlock(block);
        if (item == null || !itemType.equals(item.getClass().getName())) return;

        Map<Integer, String> encoding = new LinkedHashMap<>();
        for (int meta = 0; meta < family.variants.size(); meta++) {
            encoding.put(meta, family.variants.get(meta));
        }
        if (DecorativeBlocks.install(family, block, encoding)) {
            available.add(family);
        }
    }
}
