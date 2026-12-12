package club.heiqi.qz_architect.building.chisel;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

import club.heiqi.qz_architect.building.material.DecorativeBlocks;
import club.heiqi.qz_architect.building.material.DecorativeFamily;
import net.minecraft.block.Block;
import net.minecraft.item.Item;

/** 只在装配时读取 Chisel 公开雕刻表，世界读写及成品施工由通用装饰块适配器负责。 */
public final class ChiselBlocks {
    private static final Logger LOG = Logger.getLogger(ChiselBlocks.class.getName());
    private static volatile List<DecorativeFamily> active = Collections.emptyList();

    private ChiselBlocks() {}

    public static List<DecorativeFamily> active() {
        return active;
    }

    public static void install() {
        List<DecorativeFamily> installed = new ArrayList<>();
        for (DecorativeFamily family : ChiselMaterials.FAMILIES) {
            Block block = (Block) Block.blockRegistry.getObject(family.identity);
            if (block == null || !family.identity.equals(Block.blockRegistry.getNameForObject(block))) {
                continue;
            }
            Map<Integer, String> encoding;
            try {
                encoding = encoding(family, block);
            } catch (ReflectiveOperationException | LinkageError failure) {
                LOG.log(Level.WARNING, "无法核对 Chisel 雕刻表：" + family.identity, failure);
                continue;
            }
            if (DecorativeBlocks.install(family, block, encoding)) {
                installed.add(family);
            }
        }
        active = Collections.unmodifiableList(installed);
    }

    private static Map<Integer, String> encoding(DecorativeFamily family, Block block)
        throws ReflectiveOperationException {
        // 只接受原生整格类；楼梯、半砖及带方向的子类另有放置规则。
        String type = block.getClass().getName();
        if (!type.equals("team.chisel.block.BlockCarvable") && !type.equals("team.chisel.block.BlockCarvableGlass")) {
            return Collections.emptyMap();
        }
        Item item = Item.getItemFromBlock(block);
        if (item == null || !item.getClass().getName().equals("team.chisel.item.ItemCarvable")) {
            return Collections.emptyMap();
        }
        // 旧柱图案复用同一注册名和编号，含义不同，不能套用新版柱花色。
        if (family.identity.equals("chisel:marble_pillar")
            && Class.forName("team.chisel.config.Configurations").getField("oldPillars").getBoolean(null)) {
            return Collections.emptyMap();
        }

        // 直接读取两端共有的雕刻信息，不使用客户端图标、翻译文本或创造栏枚举。
        Object helper = block.getClass().getField("carverHelper").get(block);
        Method infoAt = helper.getClass().getMethod("getVariation", int.class);
        Method variation = infoAt.getReturnType().getMethod("getVariation");
        Class<?> entry = variation.getReturnType();
        Method owner = entry.getMethod("getBlock");
        Method worldMeta = entry.getMethod("getBlockMeta");
        Method itemMeta = entry.getMethod("getItemMeta");
        Map<Integer, String> encoding = new LinkedHashMap<>();
        for (int index = 0; index < family.variants.size(); index++) {
            int meta = metadata(family.identity, index);
            Object info = infoAt.invoke(helper, meta);
            if (info == null) {
                continue;
            }
            Object value = variation.invoke(info);
            if (value != null && owner.invoke(value) == block && Integer.valueOf(meta).equals(worldMeta.invoke(value))
                && Integer.valueOf(meta).equals(itemMeta.invoke(value))) {
                encoding.put(meta, family.variants.get(index));
            }
        }
        return encoding;
    }

    private static int metadata(String identity, int index) {
        switch (identity) {
            // 同雕刻组的原版成品不属于这些注册名；缺位不能让后续花色前移。
            case "chisel:glass":
            case "chisel:cobblestone":
            case "chisel:mossy_cobblestone":
            case "chisel:brickCustom":
            case "chisel:obsidian":
            case "chisel:nether_brick":
                return index + 1;
            case "chisel:porcelain":
                return index < 8 ? index : index + 1;
            default:
                return index;
        }
    }
}
