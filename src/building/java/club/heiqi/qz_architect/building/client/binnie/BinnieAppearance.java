package club.heiqi.qz_architect.building.client.binnie;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

import net.minecraft.block.Block;
import net.minecraft.util.IIcon;
import net.minecraftforge.common.util.ForgeDirection;

import club.heiqi.qz_architect.building.binnie.BinnieBlocks;
import club.heiqi.qz_architect.building.binnie.BinnieSemantics;
import club.heiqi.qz_architect.client.PreviewPart;
import club.heiqi.qz_architect.client.appearance.AppearanceMesh;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance.BudgetUnavailable;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance.Unavailable;
import club.heiqi.qz_architect.client.appearance.VanillaGhostGeometry;
import club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent.HostEncodingGap;

/** 只查询当前图集的分层图标，不触碰原生渲染器的全局层号。 */
public final class BinnieAppearance implements VanillaBlockAppearance.Renderer {
    private final String identity;

    private BinnieAppearance(String identity) {
        this.identity = identity;
    }

    public static void install(VanillaBlockAppearance models) {
        for (String id : BinnieSemantics.identities()) {
            models.registry().register(id, BinnieSemantics.PROVIDER, null, new BinnieAppearance(id));
        }
    }

    @Override
    public AppearanceMesh compile(PreviewPart part, PreviewPart.Cell cell, boolean terrain) {
        return compile(part, cell, terrain, Integer.MAX_VALUE);
    }

    @Override
    public AppearanceMesh compile(PreviewPart part, PreviewPart.Cell cell, boolean terrain, int maximumFaces) {
        Interpretation value = part.contentStates.get(new PreviewPart.Key(cell.x, cell.y, cell.z));
        if (value == null || !identity.equals(value.identity) || !value.semanticComplete || !value.problem.isEmpty()) {
            throw new Unavailable("缺少完整的 Binnie 纹样");
        }
        boolean brick = BinnieSemantics.BRICK.equals(identity);
        boolean designed = BinnieSemantics.designed(identity);
        int layers = brick ? 3 : designed ? 2 : 1;
        if (maximumFaces < layers * 6) throw new BudgetUnavailable("Binnie 纹样面额度不足");
        AppearanceMesh.Builder mesh = AppearanceMesh.builder().limitQuads(maximumFaces);
        try {
            int raw = BinnieBlocks.appearance(value);
            Block block = (Block) Block.blockRegistry.getObject(identity);
            if (designed) {
                design(mesh, block, raw);
            } else if (brick) {
                brick(mesh, raw);
            } else {
                layer(mesh, block.getIcon(0, raw), block.getRenderColor(raw));
            }
            return mesh.build();
        } catch (ReflectiveOperationException | LinkageError | HostEncodingGap missing) {
            throw new Unavailable("无法解析 Binnie 分层材质：" + identity, missing);
        }
    }

    private void design(AppearanceMesh.Builder mesh, Block block, int raw) throws ReflectiveOperationException {
        boolean panel = BinnieSemantics.PANEL.equals(identity);
        Class<?> api = Class.forName("binnie.extratrees.api.IDesignSystem");
        Class<?> factory = Class.forName("binnie.extratrees.carpentry.ModuleCarpentry");
        Object system = block.getClass().getMethod("getDesignSystem").invoke(block);
        String method = panel ? "getCarpentryPanel" : "getDesignBlock";
        Object design = factory.getMethod(method, api, int.class).invoke(null, system, raw);
        Class<?> type = design.getClass();
        if ((int) type.getMethod("getBlockMetadata", api).invoke(design, system) != raw) {
            throw new Unavailable("Binnie 纹样与原生注册表不一致");
        }
        ForgeDirection[] faces = (ForgeDirection[]) block.getClass().getField("RENDER_DIRECTIONS").get(null);
        int normal = panel ? raw >>> 28 : -1;
        for (String part : new String[] { "Primary", "Secondary" }) {
            Method icon = type.getMethod("get" + part + "Icon", api, ForgeDirection.class);
            int rgb = (int) type.getMethod("get" + part + "Colour").invoke(design);
            for (int side = 0; side < 6; side++) {
                face(mesh, side, normal, (IIcon) icon.invoke(design, system, faces[side]), rgb);
            }
        }
    }

    private static void brick(AppearanceMesh.Builder mesh, int raw) throws ReflectiveOperationException {
        Class<?> type = Class.forName("binnie.botany.ceramic.BlockCeramicBrick$TileType");
        Object tile = type.getMethod("get", int.class).invoke(null, raw >>> 16);
        Field field = type.getDeclaredField("icons");
        field.setAccessible(true);
        IIcon[] icons = (IIcon[]) field.get(tile);
        if (icons == null || icons.length != 3) throw new Unavailable("陶瓷砖分层纹理缺失");
        Class<?> color = Class.forName("binnie.botany.genetics.EnumFlowerColor");
        Method tint = color.getMethod("getColor", boolean.class);
        Object[] colors = color.getEnumConstants();
        layer(mesh, icons[0], 0xffffff);
        layer(mesh, icons[1], (int) tint.invoke(colors[raw & 255], false));
        layer(mesh, icons[2], (int) tint.invoke(colors[(raw >>> 8) & 255], false));
    }

    private static void layer(AppearanceMesh.Builder mesh, IIcon icon, int rgb) {
        for (int side = 0; side < 6; side++) {
            face(mesh, side, -1, icon, rgb);
        }
    }

    private static void face(AppearanceMesh.Builder mesh, int side, int normal, IIcon icon, int rgb) {
        if (icon == null || "missingno".equals(icon.getIconName())) throw new Unavailable("Binnie 纹理缺失");
        float shade = VanillaGhostGeometry.shade(side);
        float[] color = VanillaGhostGeometry.color(rgb);
        VanillaGhostGeometry.boundedFace(mesh, side, icon, 0, 0, 0,
            normal == 4 ? 0.9375 : 0, normal == 0 ? 0.9375 : 0, normal == 2 ? 0.9375 : 0,
            normal == 5 ? 0.0625 : 1, normal == 1 ? 0.0625 : 1, normal == 3 ? 0.0625 : 1,
            shade * color[0], shade * color[1], shade * color[2]);
    }
}
