package club.heiqi.qz_architect.building.client;

import java.io.IOException;
import java.util.List;

import net.minecraft.block.Block;

import club.heiqi.qz_architect.building.chisel.ChiselBlocks;
import club.heiqi.qz_architect.building.material.DecorativeBlocks;
import club.heiqi.qz_architect.building.material.DecorativeFamily;
import club.heiqi.qz_architect.building.ztones.ZtonesBlocks;
import club.heiqi.qz_architect.client.ClientPlacementCapabilities;
import club.heiqi.qz_architect.client.ClientPlacementCapabilities.Plan;
import club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation;
import club.heiqi.qz_architect.core.construction.ConstructionData.Material;
import club.heiqi.qz_architect.core.material.MaterialDemand;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 只提交普通整格成品的选择计划。准星、支撑面、物品匹配及右键仍走宿主玩家交互。 */
final class DecorativeAssist {
    private DecorativeAssist() {}

    static void install() {
        for (DecorativeFamily family : ChiselBlocks.active()) register(family);
        for (DecorativeFamily family : ZtonesBlocks.active()) register(family);
    }

    private static void register(DecorativeFamily family) {
        if (!family.mounted) {
            ClientPlacementCapabilities.register(family.identity, family.provider, null, DecorativeAssist::plan);
        }
    }

    private static Plan plan(Interpretation target, ForgeBlockContent content) throws IOException {
        if (!(content.adapter(target.identity) instanceof DecorativeBlocks) || !target.returned.isEmpty()
            || !target.identity.equals(content.installationIdentity(target))) return null;
        int meta = content.encode(target);
        if (meta < 0 || !content.installationProblem(target, meta, false).isEmpty()) return null;
        // 核心花色名不是物品注册名；使用这次交互固定的宿主映射取得实际成品。
        List<Material> items = content.materials(target);
        if (items.size() != 1) return null;
        Material item = items.get(0);
        if (item.count != 1 || item.damage != meta || item.data() != null || !target.identity.equals(item.identity)) {
            return null;
        }
        Block block = (Block) Block.blockRegistry.getObject(target.identity);
        return new Plan(block, meta, new MaterialDemand.Row(item.identity, item.damage, item.count));
    }
}
