package club.heiqi.qz_architect.gtnh.client.appearance;

import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.block.Block;
import net.minecraft.util.IIcon;
import net.minecraftforge.common.util.ForgeDirection;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.render.TextureFactory;
import gregtech.common.render.GTBlockTextureBuilder;
import club.heiqi.qz_architect.client.PreviewPart;
import club.heiqi.qz_architect.client.appearance.AppearanceMesh;
import club.heiqi.qz_architect.client.appearance.AppearanceTransforms;
import club.heiqi.qz_architect.client.appearance.BlockAccess;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;
import club.heiqi.qz_architect.client.appearance.VanillaGhostGeometry;
import club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation;
import club.heiqi.qz_architect.core.content.ContentRecord;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechActiveCasingSemantics;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechActiveCasingContent;

/** 活跃观测只选择当前可视纹理，不参与材料/安装；倾斜姿态也生成真实面向的自有模型。 */
@SideOnly(Side.CLIENT)
public final class GregTechActiveCasingAppearance {
    private static final Map<GregTechActiveCasingContent, Method> TEXTURES = new WeakHashMap<>();
    private GregTechActiveCasingAppearance() {}
    public static void install(VanillaBlockAppearance models) {
        GregTechActiveCasingResources.install();
        VanillaBlockAppearance.Renderer renderer = new VanillaBlockAppearance.Renderer() {
            @Override public AppearanceMesh compile(PreviewPart part, PreviewPart.Cell cell, boolean terrain) { return GregTechActiveCasingAppearance.compile(part, cell, terrain, Integer.MAX_VALUE); }
            @Override public AppearanceMesh compile(PreviewPart part, PreviewPart.Cell cell, boolean terrain, int maximumFaces) { return GregTechActiveCasingAppearance.compile(part, cell, terrain, maximumFaces); }
            @Override public String problem(PreviewPart part, PreviewPart.Cell cell) {
                try { prepare(part, cell, Integer.MAX_VALUE); return GregTechMachineResources.contextProblem(); }
                catch (VanillaBlockAppearance.Unavailable invalid) { return invalid.getMessage(); }
            }
        };
        for (String identity : GregTechActiveCasingSemantics.identities()) {
            models.registry().register(identity, GregTechActiveCasingSemantics.PROVIDER, null, renderer);
            AppearanceTransforms.registry().register(identity, GregTechActiveCasingSemantics.PROVIDER, AppearanceTransforms.registry().find(identity) == null ? null : "qz:vanilla", GregTechActiveCasingAppearance::transform);
        }
    }
    private static AppearanceTransforms.Result transform(PreviewPart part, PreviewPart.Key key, ContentRecord record, SpatialTransform transform) {
        Interpretation before = part.contentStates.get(key);
        if (before == null) return new AppearanceTransforms.Result(record, null, "GT机壳缺少共同正式状态");
        try {
            Interpretation after = part.semantics.transform(before, transform);
            String invalid = GregTechActiveCasingSemantics.problem(after.identity, after.state);
            return new AppearanceTransforms.Result(record, part.appearanceData.get(key), invalid.isEmpty() ? null : invalid, after);
        } catch (IOException invalid) { throw new IllegalArgumentException("GT机壳共同旋镜失败", invalid); }
    }
    private static AppearanceMesh compile(PreviewPart part, PreviewPart.Cell cell, boolean terrain, int maximumFaces) {
        Prepared prepared = prepare(part, cell, maximumFaces);
        AppearanceMesh.Builder output = AppearanceMesh.builder();
        BlockAccess access = terrain ? new BlockAccess(part, true) : null;
        int x = terrain ? Math.toIntExact(cell.x) : 0, y = terrain ? Math.toIntExact(cell.y) : 0, z = terrain ? Math.toIntExact(cell.z) : 0;
        for (int sourceSide = 0; sourceSide < 6; sourceSide++) {
            int worldSide = GregTechEffectGeometry.side(prepared.basis, sourceSide);
            ForgeDirection direction = ForgeDirection.getOrientation(worldSide);
            if (terrain && !prepared.block.shouldSideBeRendered(access, x + direction.offsetX, y + direction.offsetY, z + direction.offsetZ, worldSide)) continue;
            for (GregTechMachineTextures.Layer layer : prepared.faces[sourceSide]) {
                AppearanceMesh.Builder face = AppearanceMesh.builder();
                float[] rgb = VanillaGhostGeometry.color(layer.rgb()); float shade = layer.shade(worldSide);
                IIcon icon = layer.icon();
                VanillaGhostGeometry.boundedFace(face, sourceSide, icon, 0, 0, 0, 0, 0, 0, 1, 1, 1, rgb[0] * shade, rgb[1] * shade, rgb[2] * shade);
                AppearanceMesh source = face.build();
                GregTechEffectGeometry.append(output, source, prepared.basis);
            }
        }
        if (prepared.options != GregTechActiveCasingResources.revision() || prepared.resources != GregTechMachineResources.revision()) throw gap("编译期间图集或线圈选项变化");
        return output.build();
    }
    private static Prepared prepare(PreviewPart part, PreviewPart.Cell cell, int maximumFaces) {
        long resources = GregTechMachineResources.revision(), options = GregTechActiveCasingResources.revision();
        Interpretation value = part.contentStates.get(new PreviewPart.Key(cell.x, cell.y, cell.z));
        if (value == null || !value.semanticComplete || !value.problem.isEmpty()) throw gap("缺少完整共同正式结构状态");
        Object adapter = part.blockContent.adapter(value.identity);
        if (!(adapter instanceof GregTechActiveCasingContent)) throw gap("当前宿主缺少固定机壳编码表");
        GregTechActiveCasingContent host = (GregTechActiveCasingContent) adapter;
        String invalid = host.appearanceProblem(value.state);
        if (!invalid.isEmpty()) throw gap(invalid);
        if (GregTechActiveCasingSemantics.COIL.equals(value.identity)) GregTechActiveCasingResources.requireAvailable();
        Object[] nativeFaces = textures(host, value);
        if (nativeFaces.length != 6) throw gap("原生材质缺少六面定义");
        @SuppressWarnings("unchecked") List<GregTechMachineTextures.Layer>[] faces = (List<GregTechMachineTextures.Layer>[]) new List<?>[6];
        long count = 0;
        for (int side = 0; side < 6; side++) {
            if (!(nativeFaces[side] instanceof Object[])) throw gap("原生机壳面不是ITexture层数组");
            faces[side] = GregTechMachineTextures.layers((Object[]) nativeFaces[side], side);
            count = Math.addExact(count, faces[side].size());
        }
        if (maximumFaces < 0 || count > maximumFaces) throw new VanillaBlockAppearance.BudgetUnavailable("GT机壳真实面层超过当前共享预算：需要" + count + "面");
        if (resources != GregTechMachineResources.revision() || options != GregTechActiveCasingResources.revision()) throw gap("准备期间资源或线圈选项变化");
        return new Prepared(host.block(), faces, basis(GregTechActiveCasingSemantics.defaults(value.identity, value.state)), resources, options);
    }
    private static Method textureMethod(GregTechActiveCasingContent host) throws NoSuchMethodException {
        synchronized (TEXTURES) {
            if (TEXTURES.containsKey(host)) return TEXTURES.get(host);
            Class<?> type = host.block().getClass();
            if (!type.getName().equals(GregTechActiveCasingContent.expectedClass(host.identity()))) throw gap("原生机壳精确类不符");
            Method method;
            try {
                method = type.getMethod("getTextures", int.class);
                if (method.getDeclaringClass() != type || !method.getReturnType().getName().equals("[[Lgregtech.api.interfaces.ITexture;"))
                    throw gap("原生getTextures声明或返回型不符");
            } catch (NoSuchMethodException absent) {
                if (!GregTechActiveCasingSemantics.CASING.equals(host.identity())) throw absent;
                method = null;
            }
            TEXTURES.put(host, method);
            return method;
        }
    }
    private static Object[][] staticFaces(Block block, int metadata) {
        // 旧 BlockCasings1 逐面复制基础图标，向 getIcon 传活跃偏移会误取钢壳。
        if (metadata < 0 || metadata > 15) throw gap("静态机壳基础metadata越界");
        GTBlockTextureBuilder builder = TextureFactory.blockBuilder().setFromBlock(block, metadata).noWorldCoord();
        Object[][] faces = new Object[6][1];
        for (ForgeDirection side : ForgeDirection.VALID_DIRECTIONS) {
            faces[side.ordinal()][0] = builder.setFromSide(side).build();
        }
        return faces;
    }
    private static Object[] textures(GregTechActiveCasingContent host, Interpretation value) {
        int metadata = host.appearanceMetadata(value.state);
        try {
            Method method = textureMethod(host);
            if (method == null) return staticFaces(host.block(), metadata);
            if (GregTechActiveCasingContent.sensitive(host.identity(), metadata)) {
                // 正式观测随localState保存，不从当前世界、原始NBT或缺省值回洗。
                Boolean active = GregTechActiveCasingSemantics.active(value.localState);
                if (active == null) throw gap("缺少已保存的gregtech:coil_active观测，无法确定真实活跃材质");
                if (active) metadata += 16;
            }
            Object faces = method.invoke(host.block(), metadata);
            if (!(faces instanceof Object[])) throw gap("原生机壳没有有效六面材质");
            return ((Object[]) faces).clone();
        } catch (InvocationTargetException invalid) {
            throw new IllegalStateException("GT活跃机壳getTextures执行失败：identity=" + host.identity() + "，metadata=" + metadata, invalid.getCause());
        }
        catch (ReflectiveOperationException | LinkageError invalid) { throw gap("原生材质ABI不可用：" + invalid.getClass().getSimpleName()); }
    }
    private static int[] basis(SemanticValue state) {
        String up = SemanticFields.text(state, "up"), axis = SemanticFields.text(state, "axis");
        if (up == null) up = "x".equals(axis) ? "east" : "z".equals(axis) ? "south" : "up";
        return GregTechEffectGeometry.basis(up);
    }
    private static final class Prepared {
        final Block block; final List<GregTechMachineTextures.Layer>[] faces; final int[] basis; final long resources, options;
        Prepared(Block block, List<GregTechMachineTextures.Layer>[] faces, int[] basis, long resources, long options) {
            this.block = block; this.faces = faces; this.basis = basis; this.resources = resources; this.options = options;
        }
    }
    private static VanillaBlockAppearance.Unavailable gap(String reason) { return new VanillaBlockAppearance.Unavailable("GT活跃机壳外观：" + reason); }
}
