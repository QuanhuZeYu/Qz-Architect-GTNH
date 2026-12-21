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
import gregtech.api.enums.OrePrefixes;
import gregtech.api.enums.TextureSet;
import gregtech.api.enums.Textures;
import gregtech.api.interfaces.IIconContainer;
import club.heiqi.qz_architect.client.PreviewPart;
import club.heiqi.qz_architect.client.appearance.AppearanceMesh;
import club.heiqi.qz_architect.client.appearance.AppearanceTransforms;
import club.heiqi.qz_architect.client.appearance.BlockAccess;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;
import club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation;
import club.heiqi.qz_architect.core.content.ContentRecord;
import club.heiqi.qz_architect.core.space.SpatialTransform;
import club.heiqi.qz_architect.gtnh.client.appearance.GregTechMachineTextures.Layer;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechOreSemantics;
import club.heiqi.qz_architect.gtnh.forge.ContentMod;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechOreContent;

/** MIT；使用当前 GT 的矿石图标与颜色，网格由建筑师生成。 */
@SideOnly(Side.CLIENT)
public final class GregTechOreAppearance {
    private static final boolean PREFIX_TEXTURES = ContentMod.legacyOreTextures();
    private static final boolean ORE_GLOW = ContentMod.oreGlow();
    private static boolean transformsInstalled;
    private GregTechOreAppearance() {}

    public static void install(VanillaBlockAppearance models) {
        // 只固定宿主接口，图标和显示选项仍按本次编译的资源代次读取。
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
        if (!(adapter instanceof GregTechOreContent)) throw gap("当前宿主没有 GT 矿石编码快照");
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
            for (Layer layer : layers) {
                // stone与矿粒的stdOrient底面始终反转U，独立于机器fixedBottom选项。
                if (side == 0) layer.appendMirroredU(output, side);
                else layer.append(output, side);
            }
        AppearanceMesh mesh = output.build();
        requireRevision(revision);
        return mesh;
    }

    private static long resourceRevision() {
        // 显示选项的版本已经包含共享图集，未提供发光接口的宿主只依赖图集。
        return ORE_GLOW ? GregTechMachineResources.revision() : GregTechBlockResources.revision();
    }

    // beta-1 没有 hasGlowingOre，只有提供此接口的宿主才加载这一层。
    private static final class OreGlow {
        static boolean emissive(GregTechOreContent.Definition definition) {
            return definition.material.hasGlowingOre();
        }
    }

    private static IIconContainer grains(GregTechOreContent.Definition definition) {
        TextureSet set = definition.material.mIconSet;
        if (set == null) throw gap("当前矿物缺少纹理集");
        if (!PREFIX_TEXTURES) return StoneTextures.grains(set, definition);
        OrePrefixes prefix = definition.small ? OrePrefixes.oreSmall : OrePrefixes.ore;
        int index = prefix.getTextureIndex();
        IIconContainer[] textures = set.mTextures;
        if (textures == null || index < 0 || index >= textures.length) throw gap("矿粒前缀超出当前纹理集");
        return textures[index];
    }

    // 按母岩选择矿粒的接口从 beta-3 开始提供，旧版只读取上面的前缀表。
    private static final class StoneTextures {
        static IIconContainer grains(TextureSet set, GregTechOreContent.Definition definition) {
            return set.getOreTexture(definition.substrate, definition.small);
        }
    }

    private static void requireRevision(long revision) {
        if (revision != resourceRevision()) throw gap("矿石图集或发光选项在外观采样期间变化");
    }

    private static List<Layer> layers(GregTechOreContent.Definition definition) {
        long revision = resourceRevision();
        List<Layer> result = new ArrayList<>();
        // GTBlockOre.getTextures明确使用stoneType.getTexture(0)，六侧共享同一基底图标。
        result.add(new Layer(icon(definition.substrate.getIcon(0), "基底"), 0xFFFFFF, false));
        boolean emissive = ORE_GLOW && OreGlow.emissive(definition);
        // 原生关闭glow时跳过整个前景材质，包含白色overlay；基底始终保留普通面明暗。
        if (emissive && !GregTechMachineResources.glowEnabled()) {
            requireRevision(revision);
            return result;
        }
        IIconContainer container = grains(definition);
        if (container == null || !TextureMap.locationBlocksTexture.equals(container.getTextureFile())) throw gap("矿粒不在当前方块图集");
        // getIconPasses是图标数量，getRenderIconPass是世界不透明/透明pass，可由现有图层表达。
        int iconPasses = container.getIconPasses();
        if (iconPasses != 1) throw gap("矿粒图标pass数量尚未支持：" + iconPasses);
        int worldPass = container.getRenderIconPass();
        if ((worldPass != 0 && worldPass != 1) || !container.canRenderInPass(worldPass)
            || container.canRenderInPass(worldPass ^ 1)) throw gap("矿粒世界pass不是独占的不透明或透明层：" + worldPass);
        IIcon base = container.getIcon(), overlay = container.getOverlayIcon();
        if (base == null && overlay == null) throw gap("当前纹理集缺少矿粒图标");
        boolean hasBase = base != null && base != Textures.InvisibleIcon.INVISIBLE_ICON;
        boolean hasOverlay = overlay != null && overlay != Textures.InvisibleIcon.INVISIBLE_ICON;
        short[] rgba = definition.material.mRGBa;
        if (rgba == null || rgba.length != 4) throw gap("矿物颜色不是四通道");
        int rgb = (rgba[0] & 255) << 16 | (rgba[1] & 255) << 8 | rgba[2] & 255;
        // GTRenderedTexture只把RGB用于模型调制，透明度来自图集像素，overlay固定白色。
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
}
