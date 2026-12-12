package club.heiqi.qz_architect.building.ztones;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import cpw.mods.fml.common.Loader;
import net.minecraft.block.Block;
import net.minecraft.item.Item;

import club.heiqi.qz_architect.building.material.DecorativeBlocks;
import club.heiqi.qz_architect.building.material.DecorativeFamily;

/** 只给本次配置实际启用的原生方块安装编码器；离线声明不随配置裁剪。 */
public final class ZtonesBlocks {
    private static final String ROOT = "com.riciJak.Ztones.";
    private static List<DecorativeFamily> active = Collections.emptyList();

    private ZtonesBlocks() {}

    public static List<DecorativeFamily> active() {
        return active;
    }

    public static void install() {
        if (!Loader.isModLoaded("Ztones")) return;
        List<DecorativeFamily> available = new ArrayList<>();
        for (DecorativeFamily family : ZtonesMaterials.FAMILIES) {
            Block block = (Block) Block.blockRegistry.getObject(family.identity);
            if (block == null || !matches(family, block)) continue;
            if (DecorativeBlocks.install(family, block, encoding(family))) {
                available.add(family);
            }
        }
        active = Collections.unmodifiableList(available);
    }

    private static boolean matches(DecorativeFamily family, Block block) {
        String type = block.getClass().getName();
        String variant;
        switch (family.identity) {
            case "Ztones:lampf":
                variant = "LampFlat";
                break;
            case "Ztones:lampb":
                variant = "LampBlack";
                break;
            case "Ztones:lampt":
                variant = "LampTransparent";
                break;
            case "Ztones:stoneTile":
                variant = "StoneTile";
                break;
            case "Ztones:cleanDirt":
                variant = "CleanDirt";
                break;
            case "Ztones:auroraBlock":
                variant = "Aurora";
                break;
            default:
                Item item = Item.getItemFromBlock(block);
                if (item == null || !item.getClass().getName().equals(ROOT + "item.block.ItemDecoBlocks2")) {
                    return false;
                }
                if (family.identity.equals("Ztones:tile.glaxx")) {
                    return type.equals(ROOT + "block.VBlocks.BlockGlaxx");
                }
                String name = family.identity.substring("Ztones:tile.".length(),
                    family.identity.length() - "Block".length());
                return type.equals(ROOT + "block.MBlocks.Block" + Character.toUpperCase(name.charAt(0))
                    + name.substring(1));
        }
        return type.equals(ROOT + "block.VBlocks.Block" + variant);
    }

    private static Map<Integer, String> encoding(DecorativeFamily family) {
        Map<Integer, String> values = new LinkedHashMap<>();
        if (family.mounted) {
            // 记录支撑方位而非点击面的朝向。面板物品本身不区分安装方向。
            values.put(1, "west");
            values.put(2, "east");
            values.put(3, "north");
            values.put(4, "south");
            values.put(5, "down");
            values.put(6, "up");
        } else {
            for (int index = 0; index < family.variants.size(); index++) {
                values.put(index, family.variants.get(index));
            }
        }
        return values;
    }
}
