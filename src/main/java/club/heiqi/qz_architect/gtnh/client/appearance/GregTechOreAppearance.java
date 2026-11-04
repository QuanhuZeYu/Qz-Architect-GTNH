package club.heiqi.qz_architect.gtnh.client.appearance;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.util.IIcon;
import net.minecraftforge.common.util.ForgeDirection;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.enums.Textures;
import gregtech.api.interfaces.IIconContainer;
import club.heiqi.qz_architect.client.PreviewPart;
import club.heiqi.qz_architect.client.appearance.AppearanceMesh;
import club.heiqi.qz_architect.client.appearance.AppearanceTransforms;
import club.heiqi.qz_architect.client.appearance.BlockAccess;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;
import club.heiqi.qz_architect.client.appearance.VanillaGhostGeometry;
import club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation;
import club.heiqi.qz_architect.core.content.ContentRecord;
import club.heiqi.qz_architect.core.space.SpatialTransform;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechOreSemantics;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechOreContent;

/** MIT；只读265矿石的图标、颜色和完整cube规格，网格交给现有自有backend。 */
@SideOnly(Side.CLIENT)
public final class GregTechOreAppearance {
    private static boolean transformsInstalled;
    private GregTechOreAppearance() {}

    public static void install(VanillaBlockAppearance models) {
        // 共享方块图集与机器显示选项代次；不保留sprite或mesh缓存，每次编译取当前资料。
        GregTechBlockResources.install();
        VanillaBlockAppearance.Renderer renderer = new VanillaBlockAppearance.Renderer() {
            public AppearanceMesh compile(PreviewPart part, PreviewPart.Cell cell, boolean terrain) {
                return GregTechOreAppearance.compile(part, cell, terrain, Integer.MAX_VALUE);
            }
            public AppearanceMesh compile(PreviewPart part, PreviewPart.Cell cell, boolean terrain, int maximumFaces) {
                return GregTechOreAppearance.compile(part, cell, terrain, maximumFaces);
            }
            public String problem(PreviewPart part, PreviewPart.Cell cell) {
                try { layers(definition(part, cell)); }
                catch (VanillaBlockAppearance.Unavailable missing) { return missing.getMessage(); }
                return "当前显示矿石自身图集材质；原生不透明/透明分批与跨块透明面排序尚未完整复现"
                    + "；外部RenderOverlay与资源包连接纹理尚无对应上下文";
            }
        };
        for (String identity : GregTechOreSemantics.identities())
            models.registry().register(identity, GregTechOreSemantics.PROVIDER, null, renderer);
        installTransforms();
    }

    private static synchronized void installTransforms() {
        if (transformsInstalled) return;
        for (String identity : GregTechOreSemantics.identities())
            AppearanceTransforms.registry().register(identity, GregTechOreSemantics.PROVIDER, AppearanceTransforms.registry().find(identity) == null ? null : "qz:vanilla", GregTechOreAppearance::transform);
        transformsInstalled = true;
    }

    private static AppearanceTransforms.Result transform(PreviewPart part, PreviewPart.Key key, ContentRecord record,
        SpatialTransform transform) {
        Interpretation before = part.contentStates.get(key);
        if (before == null) return new AppearanceTransforms.Result(record, null, "GT矿石缺少共同正式状态");
        try {
            Interpretation after = part.semantics.transform(before, transform);
            return new AppearanceTransforms.Result(record, part.appearanceData.get(key), after.semanticComplete ? null : after.problem, after);
        } catch (IOException failure) { throw new IllegalArgumentException("GT矿石共同变换失败", failure); }
    }

    private static GregTechOreContent.Definition definition(PreviewPart part, PreviewPart.Cell cell) {
        Interpretation value = part.contentStates.get(new PreviewPart.Key(cell.x, cell.y, cell.z));
        if (value == null || !value.semanticComplete) throw gap("缺少完整命名矿石状态");
        Object adapter = part.blockContent.adapter(value.identity);
        if (!(adapter instanceof GregTechOreContent)) throw gap("当前宿主没有265矿石编码快照");
        try { return ((GregTechOreContent) adapter).definition(value.state); }
        catch (club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent.HostEncodingGap missing) { throw gap(missing.getMessage()); }
    }

    private static AppearanceMesh compile(PreviewPart part, PreviewPart.Cell cell, boolean terrain, int maximumFaces) {
        long revision = resourceRevision();
        List<Layer> layers = layers(definition(part, cell));
        boolean[] visible = new boolean[6];
        BlockAccess access = terrain ? new BlockAccess(part, true) : null;
        int x = terrain ? Math.toIntExact(cell.x) : 0, y = terrain ? Math.toIntExact(cell.y) : 0,
            z = terrain ? Math.toIntExact(cell.z) : 0;
        int count = 0;
        for (int side = 0; side < visible.length; side++) {
            ForgeDirection direction = ForgeDirection.getOrientation(side);
            visible[side] = !terrain || !access.getBlock(x + direction.offsetX, y + direction.offsetY, z + direction.offsetZ).isOpaqueCube();
            if (visible[side]) count = Math.addExact(count, layers.size());
        }
        if (count > maximumFaces) throw new VanillaBlockAppearance.BudgetUnavailable("GT矿石真实图层超过当前共享面预算：需要" + count + "，可用" + maximumFaces);
        AppearanceMesh.Builder output = AppearanceMesh.builder();
        for (int side = 0; side < visible.length; side++) if (visible[side])
            for (Layer layer : layers) layer.append(output, side);
        AppearanceMesh mesh = output.build();
        requireRevision(revision);
        return mesh;
    }

    private static long resourceRevision() {
        return Math.addExact(GregTechMachineResources.revision(), GregTechBlockResources.revision());
    }

    private static void requireRevision(long revision) {
        if (revision != resourceRevision()) throw gap("矿石图集或发光选项在外观采样期间变化");
    }

    private static List<Layer> layers(GregTechOreContent.Definition definition) {
        long revision = resourceRevision();
        List<Layer> result = new ArrayList<>();
        // GTBlockOre.getTextures明确使用stoneType.getTexture(0)，六侧共享同一基底图标。
        result.add(new Layer(icon(definition.substrate.getIcon(0), "基底"), 0xFFFFFF, false));
        boolean emissive = definition.material.hasGlowingOre();
        // 原生关闭glow时跳过整个前景材质，包含白色overlay；基底始终保留普通面明暗。
        if (emissive && !GregTechMachineResources.glowEnabled()) {
            requireRevision(revision);
            return result;
        }
        IIconContainer container = definition.material.mIconSet.getOreTexture(definition.substrate, definition.small);
        if (container == null || !TextureMap.locationBlocksTexture.equals(container.getTextureFile())) throw gap("矿粒不在当前方块图集");
        // getIconPasses是图标数量，getRenderIconPass是世界不透明/透明pass，可由现有图层表达。
        int iconPasses = container.getIconPasses();
        if (iconPasses != 1) throw gap("矿粒图标pass数量尚未支持：" + iconPasses);
        int worldPass = container.getRenderIconPass();
        if ((worldPass != 0 && worldPass != 1) || !container.canRenderInPass(worldPass)
            || container.canRenderInPass(worldPass ^ 1)) throw gap("矿粒世界pass不是独占的不透明或透明层：" + worldPass);
        IIcon base = container.getIcon(), overlay = container.getOverlayIcon();
        boolean hasBase = base != null && base != Textures.InvisibleIcon.INVISIBLE_ICON;
        boolean hasOverlay = overlay != null && overlay != Textures.InvisibleIcon.INVISIBLE_ICON;
        short[] rgba = definition.material.mRGBa;
        if (rgba == null || rgba.length != 4) throw gap("矿物颜色不是四通道");
        int rgb = (rgba[0] & 255) << 16 | (rgba[1] & 255) << 8 | rgba[2] & 255;
        // 265 GTRenderedTexture只把RGB用于模型调制，透明度来自图集像素，overlay固定白色。
        if (hasBase) result.add(new Layer(icon(base, "矿粒"), rgb, emissive));
        if (hasOverlay) result.add(new Layer(icon(overlay, "矿粒overlay"), 0xFFFFFF, emissive));
        requireRevision(revision);
        return result;
    }

    private static IIcon icon(IIcon icon, String layer) {
        TextureMap atlas = Minecraft.getMinecraft().getTextureMapBlocks();
        if (icon == null || icon.getIconName() == null || atlas.getAtlasSprite(icon.getIconName()) != icon
            || icon == atlas.getAtlasSprite("missingno")) throw gap("本轮图集缺少" + layer + "图标");
        return icon;
    }

    private static VanillaBlockAppearance.Unavailable gap(String reason) { return new VanillaBlockAppearance.Unavailable("GT矿石外观：" + reason); }

    private static final class Layer {
        final IIcon icon;
        final int rgb;
        final boolean emissive;
        Layer(IIcon icon, int rgb, boolean emissive) { this.icon = icon; this.rgb = rgb; this.emissive = emissive; }
        void append(AppearanceMesh.Builder output, int side) {
            float[] color = VanillaGhostGeometry.color(rgb);
            // 自有backend关闭GL_LIGHTING与lightmap，未衰减的顶点RGB直接表达原生全亮层。
            float shade = emissive ? 1F : VanillaGhostGeometry.shade(side);
            // stone与矿粒均由265 stdOrient材质给出：底面U=1-x，其余面沿共同cube约定。
            VanillaGhostGeometry.boundedFace(output, side, side == 0 ? new BottomIcon(icon) : icon,
                0, 0, 0, 0, 0, 0, 1, 1, 1, color[0] * shade, color[1] * shade, color[2] * shade);
        }
    }

    private static final class BottomIcon implements IIcon {
        private final IIcon source;
        BottomIcon(IIcon source) { this.source = source; }
        public int getIconWidth() { return source.getIconWidth(); }
        public int getIconHeight() { return source.getIconHeight(); }
        public float getMinU() { return source.getMaxU(); }
        public float getMaxU() { return source.getMinU(); }
        public float getMinV() { return source.getMinV(); }
        public float getMaxV() { return source.getMaxV(); }
        public float getInterpolatedU(double value) { return source.getInterpolatedU(16 - value); }
        public float getInterpolatedV(double value) { return source.getInterpolatedV(value); }
        public String getIconName() { return source.getIconName(); }
    }
}
