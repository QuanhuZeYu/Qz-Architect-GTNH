package club.heiqi.qz_architect.building.client.catwalks;

import java.util.LinkedHashMap;
import java.util.Map;

import net.minecraft.block.Block;
import net.minecraftforge.common.util.ForgeDirection;

import club.heiqi.qz_architect.building.catwalks.CatwalkBlocks;
import club.heiqi.qz_architect.building.catwalks.CatwalkSemantics;
import club.heiqi.qz_architect.building.catwalks.CatwalkState;
import club.heiqi.qz_architect.client.PreviewPart;
import club.heiqi.qz_architect.client.appearance.AppearanceMesh;
import club.heiqi.qz_architect.client.appearance.BlockAccess;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance.Unavailable;
import club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation;

/** 开口由解释结果决定，邻域仅负责接驳、支柱延伸和遮挡。 */
public final class CatwalkAppearance implements VanillaBlockAppearance.Renderer {

    private final Map<String, Block> blocks;

    private CatwalkAppearance(Map<String, Block> blocks) {
        this.blocks = blocks;
    }

    public static void install(VanillaBlockAppearance models) {
        Map<String, Block> blocks = new LinkedHashMap<>();
        for (String identity : CatwalkSemantics.identities()) {
            Block block = CatwalkBlocks.block(identity);
            if (block != null) {
                blocks.put(identity, block);
            }
        }
        CatwalkAppearance renderer = new CatwalkAppearance(blocks);
        for (String identity : blocks.keySet()) {
            models.registry().register(identity, CatwalkSemantics.PROVIDER, null, renderer);
        }
    }

    @Override
    public AppearanceMesh compile(PreviewPart part, PreviewPart.Cell cell, boolean terrain) {
        return compile(part, cell, terrain, Integer.MAX_VALUE);
    }

    @Override
    public AppearanceMesh compile(PreviewPart part, PreviewPart.Cell cell, boolean terrain, int maximumFaces) {
        Neighborhood area = new Neighborhood(part, cell, terrain);
        CatwalkState state = area.at(ForgeDirection.UNKNOWN, 0);
        if (state == null) {
            throw new Unavailable("缺少完整的 Catwalks 解释");
        }
        // 笼梯旋转会改变注册名，不能再用来源方块选图。
        Block block = blocks.get(state.identity);
        if (block == null) {
            throw new Unavailable("缺少 Catwalks 方块：" + state.identity);
        }
        AppearanceMesh.Builder output = AppearanceMesh.builder().limitQuads(maximumFaces);
        if (state.column) {
            SupportMesh.draw(output, block, state, area, terrain);
        } else {
            new WalkwayMesh(output, block, state).draw(area, terrain);
        }
        return output.build();
    }

    static final class Neighborhood {

        private final BlockAccess access;
        private final PreviewPart.Cell cell;

        Neighborhood(PreviewPart part, PreviewPart.Cell cell, boolean terrain) {
            access = new BlockAccess(part, terrain);
            this.cell = cell;
        }

        CatwalkState at(ForgeDirection side, int dy) {
            return at(side, ForgeDirection.UNKNOWN, dy);
        }

        CatwalkState at(ForgeDirection side, ForgeDirection edge, int dy) {
            PreviewPart.Key key = new PreviewPart.Key(cell.x + side.offsetX + edge.offsetX,
                cell.y + side.offsetY + dy, cell.z + side.offsetZ + edge.offsetZ);
            Interpretation value = access.part.contentStates.get(key);
            if (value == null || !value.semanticComplete || !value.problem.isEmpty()) {
                return null;
            }
            return CatwalkState.decode(value.identity, value.state);
        }

        boolean solid(ForgeDirection side, int dy, ForgeDirection face) {
            long x = cell.x + side.offsetX;
            long y = cell.y + side.offsetY + dy;
            long z = cell.z + side.offsetZ;
            // 超过原生坐标域的邻格没有可用于遮挡的原生面。
            if ((int) x != x || (int) y != y || (int) z != z) {
                return false;
            }
            return access.isSideSolid((int) x, (int) y, (int) z, face, false);
        }

        boolean joinsFloor(CatwalkState state, ForgeDirection offset, ForgeDirection opening) {
            if (state.bottom) {
                return true;
            }
            CatwalkState below = at(offset, -1);
            return below != null && !below.column && !below.open(opening.ordinal());
        }
    }
}
