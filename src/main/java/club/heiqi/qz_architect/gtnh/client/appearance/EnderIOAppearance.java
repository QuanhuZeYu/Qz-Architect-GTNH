package club.heiqi.qz_architect.gtnh.client.appearance;

import java.util.Locale;

import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.util.IIcon;
import net.minecraftforge.common.util.ForgeDirection;

import club.heiqi.qz_architect.client.PreviewPart;
import club.heiqi.qz_architect.client.appearance.AppearanceMesh;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance.Unavailable;
import club.heiqi.qz_architect.client.appearance.VanillaGhostGeometry;
import club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.enderio.channel.TransceiverSemantics;
import club.heiqi.qz_architect.gtnh.content.enderio.conduit.ConduitSemantics;
import club.heiqi.qz_architect.gtnh.content.enderio.machine.MachineSemantics;
import crazypants.enderio.ClientProxy;
import crazypants.enderio.machine.AbstractMachineBlock;

/** 只消费本轮共同解释和当前图集，不创建临时机器或加入原生网络。 */
public final class EnderIOAppearance implements VanillaBlockAppearance.Renderer {
    private static final String PROVIDER = "qz:enderio";

    public static void install(VanillaBlockAppearance models) {
        EnderIOAppearance renderer = new EnderIOAppearance();
        for (String identity : MachineSemantics.identities()) {
            models.registry().register(identity, PROVIDER, null, renderer);
        }
        models.registry().register(TransceiverSemantics.IDENTITY, PROVIDER, null, renderer);
        models.registry().register(ConduitSemantics.IDENTITY, PROVIDER, null, renderer);
    }

    @Override
    public AppearanceMesh compile(PreviewPart part, PreviewPart.Cell cell, boolean terrain) {
        return compile(part, cell, terrain, Integer.MAX_VALUE);
    }

    @Override
    public AppearanceMesh compile(PreviewPart part, PreviewPart.Cell cell, boolean terrain, int maximumFaces) {
        Interpretation target = part.contentStates.get(new PreviewPart.Key(cell.x, cell.y, cell.z));
        if (target == null || !target.semanticComplete || !target.problem.isEmpty()) {
            throw new Unavailable("Ender IO 缺少完整目标状态");
        }
        int metadata = part.blockContent.encode(target);
        String identity = part.blockContent.installationIdentity(target);
        if (metadata < 0 || !target.identity.equals(identity)) {
            throw new Unavailable("Ender IO 当前宿主无法表达目标：" + target.identity);
        }
        AppearanceMesh.Builder output = AppearanceMesh.builder().limitQuads(maximumFaces);
        if (ConduitSemantics.IDENTITY.equals(identity)) {
            EnderIOConduitMesh.draw(output, part, cell, target.state);
        } else {
            Object nativeBlock = Block.blockRegistry.getObject(identity);
            if (!(nativeBlock instanceof AbstractMachineBlock)) {
                throw new Unavailable("Ender IO 缺少原生机器：" + identity);
            }
            machine(output, (AbstractMachineBlock<?>) nativeBlock, metadata, target);
        }
        return output.build();
    }

    private static void machine(AppearanceMesh.Builder output, AbstractMachineBlock<?> block, int metadata,
        Interpretation target) {
        SemanticValue io = SemanticFields.get(target.state, "io");
        String front = SemanticFields.text(target.state, "facing");
        int facing = ForgeDirection.valueOf(front.toUpperCase(Locale.ROOT)).ordinal();
        boolean transceiver = TransceiverSemantics.IDENTITY.equals(target.identity);
        if (transceiver) {
            transceiver(output, block);
        }
        for (ForgeDirection direction : ForgeDirection.VALID_DIRECTIONS) {
            int side = direction.ordinal();
            if (!transceiver) {
                int local = ClientProxy.sideAndFacingToSpriteOffset[side][facing];
                face(output, side, block.getIcon(local, metadata), 0);
            }
            IIcon overlay = overlay(block, SemanticFields.text(io, name(direction)));
            if (overlay != null) {
                face(output, side, overlay, 0.001);
            }
        }
    }

    private static IIcon overlay(AbstractMachineBlock<?> block, String mode) {
        switch (mode) {
            case "PULL": return block.overlayIconPull;
            case "PUSH": return block.overlayIconPush;
            case "PUSH_PULL": return block.overlayIconPushPull;
            case "DISABLED": return block.overlayIconDisabled;
            case "NONE": return null;
            default: throw new Unavailable("Ender IO 未知端口：" + mode);
        }
    }

    private static void face(AppearanceMesh.Builder output, int side, IIcon icon, double margin) {
        float shade = VanillaGhostGeometry.shade(side);
        VanillaGhostGeometry.boundedFace(output, side, icon, 0, 0, 0, -margin, -margin, -margin,
            1 + margin, 1 + margin, 1 + margin, shade, shade, shade);
    }

    /** 收发器使用独立动态模型。投影只绘制静态核心、十二条机架边和真实端口。 */
    private static void transceiver(AppearanceMesh.Builder output, AbstractMachineBlock<?> block) {
        box(output, icon("tesseractPortal"), 0xFFFFFF, 2, 2, 2, 14, 14, 14);
        IIcon rail = block.getIcon(4, 0);
        for (int i = 0; i <= 13; i += 13) {
            for (int j = 0; j <= 13; j += 13) {
                box(output, rail, 0xFFFFFF, 0, i, j, 16, i + 3, j + 3);
                box(output, rail, 0xFFFFFF, i, 3, j, i + 3, 13, j + 3);
                box(output, rail, 0xFFFFFF, i, j, 3, i + 3, j + 3, 13);
            }
        }
    }

    static String name(ForgeDirection direction) {
        return direction.name().toLowerCase(Locale.ROOT);
    }

    static IIcon icon(String name) {
        TextureMap atlas = Minecraft.getMinecraft().getTextureMapBlocks();
        // 原生接头沿用大小写不同的 enderIO 域，其余图标来自 enderio。
        IIcon icon = atlas.getAtlasSprite(name.indexOf(':') < 0 ? "enderio:" + name : name);
        if (icon == null || icon == atlas.getAtlasSprite("missingno")) {
            throw new Unavailable("Ender IO 图集缺少：" + name);
        }
        return icon;
    }

    static void box(AppearanceMesh.Builder output, IIcon icon, int rgb, double x, double y, double z,
        double maxX, double maxY, double maxZ) {
        float[] color = VanillaGhostGeometry.color(rgb);
        for (int side = 0; side < 6; side++) {
            float shade = VanillaGhostGeometry.shade(side);
            VanillaGhostGeometry.boundedFace(output, side, icon, 0, 0, 0, x / 16, y / 16, z / 16,
                maxX / 16, maxY / 16, maxZ / 16, color[0] * shade, color[1] * shade, color[2] * shade);
        }
    }
}
