package club.heiqi.qz_architect.building.client.multipart;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.util.IIcon;

import club.heiqi.qz_architect.building.multipart.MultipartBlocks;
import club.heiqi.qz_architect.building.multipart.MultipartSemantics;
import club.heiqi.qz_architect.building.multipart.MultipartState;
import club.heiqi.qz_architect.client.PreviewPart;
import club.heiqi.qz_architect.client.appearance.AppearanceMesh;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance.BudgetUnavailable;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance.Unavailable;
import club.heiqi.qz_architect.client.appearance.VanillaGhostGeometry;
import club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation;

public final class MultipartAppearance implements VanillaBlockAppearance.Renderer {
    private MultipartAppearance() {}

    public static void install(VanillaBlockAppearance models) {
        models.registry().register(MultipartSemantics.CONTRACT, MultipartSemantics.PROVIDER, null,
            new MultipartAppearance());
    }

    @Override
    public AppearanceMesh compile(PreviewPart part, PreviewPart.Cell cell, boolean terrain) {
        return compile(part, cell, terrain, Integer.MAX_VALUE);
    }

    @Override
    public AppearanceMesh compile(PreviewPart part, PreviewPart.Cell cell, boolean terrain, int maximumFaces) {
        if (maximumFaces < 1) {
            throw new BudgetUnavailable("同格部件暂无可用面额度");
        }
        Interpretation value = part.contentStates.get(new PreviewPart.Key(cell.x, cell.y, cell.z));
        if (value == null || !value.semanticComplete || !value.problem.isEmpty()) {
            throw new Unavailable("缺少同格部件解释");
        }
        MultipartState state = MultipartState.decode(value.state);
        if (state == null || MultipartBlocks.block() == null) {
            throw new Unavailable("同格部件或容器不可用");
        }
        AppearanceMesh.Builder output = AppearanceMesh.builder().limitQuads(maximumFaces);
        new MultipartGeometry(state).draw(output);
        return output.build();
    }

    // 图标只在本格编译期间持有，资源重载后由主体重新编译。
    static final class Surface {
        final Block block;
        final int meta;
        final boolean opaque;
        private final IIcon[] icons = new IIcon[6];
        private final float[] tint;

        Surface(String material) {
            ItemStack stack = MultipartBlocks.material(material);
            block = stack == null ? null : Block.getBlockFromItem(stack.getItem());
            if (block == null || block == Blocks.air) {
                throw new Unavailable("微方块材料不可用：" + material);
            }
            meta = stack.getItemDamage();
            opaque = block.isOpaqueCube();
            tint = VanillaGhostGeometry.color(block.getRenderColor(meta));
        }

        void face(AppearanceMesh.Builder output, int side, double[] low, double[] high) {
            if (icons[side] == null) {
                icons[side] = block.getIcon(side, meta);
                if (icons[side] == null || "missingno".equals(icons[side].getIconName())) {
                    throw new Unavailable("微方块缺少材质贴图：" + Block.blockRegistry.getNameForObject(block));
                }
            }
            float shade = VanillaGhostGeometry.shade(side);
            boolean tinted = block != Blocks.grass || side == 1;
            // 按整格投影，裁开的贴图在相邻矩形之间连续。
            VanillaGhostGeometry.blockFace(output, side, icons[side], 0, 0, 0, low[2], low[0], low[1],
                high[2], high[0], high[1], 0, side >= 4, tinted ? shade * tint[0] : shade,
                tinted ? shade * tint[1] : shade, tinted ? shade * tint[2] : shade);
        }
    }
}
