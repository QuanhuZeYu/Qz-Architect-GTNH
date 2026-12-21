package club.heiqi.qz_architect.gtnh.client.appearance;

import net.minecraft.block.Block;
import net.minecraft.util.IIcon;
import club.heiqi.qz_architect.client.PreviewPart;
import club.heiqi.qz_architect.client.appearance.AppearanceMesh;
import club.heiqi.qz_architect.client.appearance.AppearanceStates;
import club.heiqi.qz_architect.client.appearance.BlockAccess;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;
import club.heiqi.qz_architect.client.appearance.VanillaGhostGeometry;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechBlockSemantics;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechBlockContent;

/** GT 普通方块的自有网格；只读取块定义与当前图标，不调用原模组绘制器。 */
public final class GregTechBlockAppearance {
    private GregTechBlockAppearance() {}
    public static void install(VanillaBlockAppearance models) {
        GregTechBlockResources.install();
        for (String identity : GregTechBlockSemantics.identities())
            models.registry().register(identity, "qz:gregtech-block", null,
                (part, cell, terrain) -> compile(models, part, cell, terrain));
    }
    private static AppearanceMesh compile(VanillaBlockAppearance models, PreviewPart part, PreviewPart.Cell cell, boolean terrain) {
        BlockAccess.State state = AppearanceStates.resolve(part.blockContent, cell.record);
        if (state == null) throw new VanillaBlockAppearance.Unavailable("GT普通方块缺少当前宿主命名编码");
        Block block = state.block;
        String identity = (String) Block.blockRegistry.getNameForObject(block);
        if (!GregTechBlockContent.supportsBlock(identity, block))
            throw new VanillaBlockAppearance.Unavailable("GT普通方块与当前宿主发布的类型不符");
        if (!identity.equals("gregtech:gt.blockglass1") && !identity.equals("gregtech:gt.blocktintedglass")
            && !identity.equals("gregtech:gt.block.longdistancepipe") && !identity.startsWith("gregtech:gt.blockcasings")) {
            // 普通块模型与金属围栏邻接均走宿主自有网格；围栏仍按真实栏杆形状连接目标邻格。
            AppearanceMesh mesh = models.vanilla(part, cell, terrain);
            if (mesh == null) throw new VanillaBlockAppearance.Unavailable("GT普通方块缺少已实现的静态形状");
            return mesh;
        }
        BlockAccess access = new BlockAccess(part, terrain);
        int x = Math.toIntExact(cell.x), y = Math.toIntExact(cell.y), z = Math.toIntExact(cell.z);
        // 265 的复制方块材质固定白色调制，玻璃透明度来自图集纹理。
        float[] rgb = VanillaGhostGeometry.color(0xFFFFFF);
        AppearanceMesh.Builder output = AppearanceMesh.builder();
        int[][] offsets = { { 0, -1, 0 }, { 0, 1, 0 }, { 0, 0, -1 }, { 0, 0, 1 }, { -1, 0, 0 }, { 1, 0, 0 } };
        for (int side = 0; side < 6; side++) {
            int[] offset = offsets[side];
            // 与265玻璃规则一致：同块同变体的内部面省略，异变体保留边界。
            if (terrain && !block.shouldSideBeRendered(access, x + offset[0], y + offset[1], z + offset[2], side)) continue;
            IIcon icon = block.getIcon(side, state.metadata);
            if (icon == null) throw new VanillaBlockAppearance.Unavailable("GT普通方块图集缺少面：" + side);
            // 完整立方体的 U：北=1-x、南=x、西=z、东=1-z。
            // 265 复制材质北/东的 field_152631_f 只重取边界；0..1 边界与此相同。
            float shade = VanillaGhostGeometry.shade(side);
            VanillaGhostGeometry.boundedFace(output, side, icon, 0, 0, 0, 0, 0, 0, 1, 1, 1,
                rgb[0] * shade, rgb[1] * shade, rgb[2] * shade);
        }
        return output.build();
    }
}
