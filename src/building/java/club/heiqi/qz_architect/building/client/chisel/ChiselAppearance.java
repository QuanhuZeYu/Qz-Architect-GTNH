package club.heiqi.qz_architect.building.client.chisel;

import net.minecraft.block.Block;
import net.minecraft.util.IIcon;
import net.minecraftforge.common.util.ForgeDirection;

import club.heiqi.qz_architect.building.chisel.ChiselBlocks;
import club.heiqi.qz_architect.building.material.DecorativeFamily;
import club.heiqi.qz_architect.client.PreviewPart;
import club.heiqi.qz_architect.client.appearance.AppearanceMesh;
import club.heiqi.qz_architect.client.appearance.BlockAccess;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance.Compiled;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance.Unavailable;
import club.heiqi.qz_architect.client.appearance.VanillaGhostGeometry;

/** 注册范围由本轮可用的装饰方块决定；变体及邻块都由宿主固定的预览状态解释。 */
public final class ChiselAppearance implements VanillaBlockAppearance.Renderer {

    private final ChiselTextures textures;
    private final Throwable failure;

    private ChiselAppearance(ChiselTextures textures, Throwable failure) {
        this.textures = textures;
        this.failure = failure;
    }

    public void install(VanillaBlockAppearance models) {
        for (DecorativeFamily family : ChiselBlocks.active()) {
            models.registry().register(family.identity, family.provider, null, this);
        }
    }

    public static ChiselAppearance bind() {
        if (ChiselBlocks.active().isEmpty()) return null;
        try {
            return new ChiselAppearance(new ChiselTextures(), null);
        } catch (ReflectiveOperationException | LinkageError failure) {
            return new ChiselAppearance(null, failure);
        }
    }

    public boolean publishResources() {
        return textures != null && textures.publishResources();
    }

    @Override
    public AppearanceMesh compile(PreviewPart part, PreviewPart.Cell cell, boolean terrain) {
        return compile(part, cell, terrain, Integer.MAX_VALUE);
    }

    @Override
    public AppearanceMesh compile(PreviewPart part, PreviewPart.Cell cell, boolean terrain, int maximumFaces) {
        return preview(part, cell, terrain, maximumFaces).mesh;
    }

    @Override
    public Compiled preview(PreviewPart part, PreviewPart.Cell cell, boolean terrain, int maximumFaces) {
        if (failure != null) throw new Unavailable("Chisel 2.17.34 材质接口缺失", failure);
        BlockAccess access = new BlockAccess(part, terrain);
        BlockAccess.State state = access.resolve(cell.record);
        try {
            Object variation = textures.variation(state);
            String type = textures.type(variation);
            int x = Math.toIntExact(cell.x);
            int y = Math.toIntExact(cell.y);
            int z = Math.toIntExact(cell.z);
            AppearanceMesh.Builder output = AppearanceMesh.builder().limitQuads(maximumFaces);
            Block block = state.block;
            float[] color = VanillaGhostGeometry.color(block.colorMultiplier(access, x, y, z));
            boolean connected = textures.connected();
            ConnectedFace.Neighborhood neighbors = null;
            IIcon base = null;
            IIcon atlas = null;
            if (connected && "CTMX".equals(type)) {
                base = textures.face(variation, access, x, y, z, 0);
                atlas = ChiselTextures.connectedAtlas(base);
                neighbors = new ConnectedFace.Neighborhood(access, state, x, y, z, textures.connectInside());
            }
            for (ForgeDirection face : ForgeDirection.VALID_DIRECTIONS) {
                int side = face.ordinal();
                // 与宿主一致：地形模式裁掉内部面，逐块模式保留完整主体。玻璃只裁同种同色邻面。
                if (terrain && !block.shouldSideBeRendered(access, x + face.offsetX, y + face.offsetY,
                    z + face.offsetZ, side)) {
                    continue;
                }
                if (neighbors != null) {
                    new ConnectedFace(face, output, color).append(neighbors, base, atlas);
                    continue;
                }
                IIcon icon = !connected && type.startsWith("CTM")
                    ? ChiselTextures.requireIcon(block.getIcon(side, state.metadata), side)
                    : textures.face(variation, access, x, y, z, side);
                float shade = VanillaGhostGeometry.shade(side);
                VanillaGhostGeometry.boundedFace(output, side, icon, 0, 0, 0, 0, 0, 0, 1, 1, 1,
                    shade * color[0], shade * color[1], shade * color[2]);
            }
            return new Compiled(output.build(), difference(block, type));
        } catch (ReflectiveOperationException failure) {
            throw ChiselTextures.unavailable(failure);
        }
    }

    @Override
    public String problem(PreviewPart part, PreviewPart.Cell cell) {
        if (failure != null) return "Chisel 2.17.34 材质接口缺失";
        BlockAccess.State state = new BlockAccess(part, false).resolve(cell.record);
        try {
            Object variation = textures.variation(state);
            return difference(state.block, textures.type(variation));
        } catch (ReflectiveOperationException failure) {
            return ChiselTextures.unavailable(failure).getMessage();
        } catch (Unavailable failure) {
            return failure.getMessage();
        }
    }

    private static String difference(Block block, String type) {
        switch (block.getClass().getSimpleName()) {
            case "BlockCarvableLayered":
            case "BlockCarvableGlow":
            case "BlockCarvableGlowie":
            case "BlockCarvableAntiBlock":
                return "Chisel 仅显示基础材质，未叠加特殊图层或全亮效果";
            default:
                break;
        }
        if ("CUSTOM".equals(type)) {
            return "Chisel 自定义材质仅显示基础图标，未叠加专用效果";
        }
        if ("CTMV".equals(type)) {
            return "Chisel 柱纹按竖向连接，未切换横置柱轴";
        }
        if ("V4".equals(type) || "V9".equals(type) || "R4".equals(type) || "R9".equals(type) || "R16".equals(type)) {
            return "Chisel 位置纹理按投影局部坐标选图，可能与落地位置不同";
        }
        return "";
    }
}
