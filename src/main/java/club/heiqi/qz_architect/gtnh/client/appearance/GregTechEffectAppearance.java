package club.heiqi.qz_architect.gtnh.client.appearance;

import java.io.IOException;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.util.IIcon;

import club.heiqi.qz_architect.client.PreviewPart;
import club.heiqi.qz_architect.client.appearance.AppearanceMesh;
import club.heiqi.qz_architect.client.appearance.AppearanceTransforms;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;
import club.heiqi.qz_architect.client.appearance.VanillaGhostTextures;
import club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation;
import club.heiqi.qz_architect.core.content.ContentRecord;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;
import club.heiqi.qz_architect.gtnh.client.model.ObjModelResources;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechEffectSemantics;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechEffectContent;
import club.heiqi.qz_architect.gtnh.client.appearance.GregTechEffectGeometry.Matrix;

/** 自有静态特效网格；只读资源和正式状态，不调用原生TESR、RenderBlocks或GL。 */
public final class GregTechEffectAppearance {
    private static final String ROOT = "gregtech:textures/model/";
    private GregTechEffectAppearance() {}
    public static void install(VanillaBlockAppearance models) {
        GregTechEffectResources.install();
        for (String identity : GregTechEffectSemantics.identities()) {
            models.registry().register(identity, GregTechEffectSemantics.PROVIDER, null, new VanillaBlockAppearance.Renderer() {
                public AppearanceMesh compile(PreviewPart part, PreviewPart.Cell cell, boolean terrain) {
                    return GregTechEffectAppearance.compile(part, cell, terrain, 65536);
                }
                public AppearanceMesh compile(PreviewPart part, PreviewPart.Cell cell, boolean terrain, int maximumFaces) {
                    return GregTechEffectAppearance.compile(part, cell, terrain, maximumFaces);
                }
                public String problem(PreviewPart part, PreviewPart.Cell cell) {
                    Interpretation value = part.contentStates.get(new PreviewPart.Key(cell.x, cell.y, cell.z));
                    return value == null ? "GT特效缺少正式外观状态" : GregTechEffectAppearance.problem(value.identity, value.state);
                }
            });
            AppearanceTransforms.registry().register(identity, GregTechEffectSemantics.PROVIDER, AppearanceTransforms.registry().find(identity) == null ? null : "qz:vanilla", GregTechEffectAppearance::transform);
        }
    }
    /** 成功网格保持可见，静态外观差距经共同预览提示与覆盖报告反馈。 */
    public static String problem(String identity, SemanticValue state) {
        String semantic = GregTechEffectSemantics.problem(identity, state);
        if (!semantic.isEmpty()) return semantic;
        if (GregTechEffectSemantics.LASER.equals(identity)) return SemanticFields.flag(state, "beam_active")
            ? "激光显示为静态快照，光束扫描和发光为静态近似" : "";
        if (GregTechEffectSemantics.WORMHOLE.equals(identity)) return "虫洞显示为静态快照，模型保持固定角度";
        if (GregTechEffectSemantics.BLACKHOLE.equals(identity)) return "黑洞显示为稳态快照，动态视角、颜色和光效有差异";
        return "纳米锻造显示为静态快照，持续旋转和透明光效有差异";
    }
    private static AppearanceTransforms.Result transform(PreviewPart part, PreviewPart.Key key, ContentRecord record, SpatialTransform transform) {
        Interpretation before = part.contentStates.get(key);
        if (before == null) return new AppearanceTransforms.Result(record, null, "GT特效缺少共同正式外观状态");
        try {
            Interpretation after = part.semantics.transform(before, transform);
            return new AppearanceTransforms.Result(record, part.appearanceData.get(key),
                after.semanticComplete ? null : after.problem, after);
        } catch (IOException failure) { throw new IllegalArgumentException("GT特效共同姿态变换失败", failure); }
    }
    private static AppearanceMesh compile(PreviewPart part, PreviewPart.Cell cell, boolean terrain, int maximumFaces) {
        Interpretation value = part.contentStates.get(new PreviewPart.Key(cell.x, cell.y, cell.z));
        if (value == null || !value.semanticComplete) throw new VanillaBlockAppearance.Unavailable("GT特效缺少完整共同正式外观状态");
        String semantic = GregTechEffectSemantics.problem(value.identity, value.state);
        if (!semantic.isEmpty()) throw new VanillaBlockAppearance.Unavailable(semantic);
        Object adapter = part.blockContent.adapter(value.identity);
        if (!(adapter instanceof GregTechEffectContent)) throw new VanillaBlockAppearance.Unavailable("GT特效缺少当前宿主版本快照");
        String host = ((GregTechEffectContent) adapter).problem(value.state);
        if (!host.isEmpty()) throw new VanillaBlockAppearance.Unavailable(host);
        long faces = faces(value.identity, value.state);
        if (maximumFaces < 0 || faces > maximumFaces)
            throw new VanillaBlockAppearance.BudgetUnavailable("GT特效真实模型超过当前共享面预算；需要" + faces + "面，可用" + maximumFaces + "面");
        AppearanceMesh.Builder output = AppearanceMesh.builder();
        int[] basis = GregTechEffectSemantics.basis(value.state);
        if (GregTechEffectSemantics.LASER.equals(value.identity)) laser(output, value.state, basis);
        else if (GregTechEffectSemantics.WORMHOLE.equals(value.identity)) wormhole(output, value.state, basis, (GregTechEffectContent) adapter);
        else if (GregTechEffectSemantics.BLACKHOLE.equals(value.identity)) blackhole(output, value.state, basis);
        else nanoforge(output, value.state, basis);
        return output.build();
    }
    private static long faces(String identity, SemanticValue state) {
        if (GregTechEffectSemantics.LASER.equals(identity)) return SemanticFields.flag(state, "beam_active") ? 10 : 6;
        if (GregTechEffectSemantics.WORMHOLE.equals(identity)) return n(state, "radius") == 0 ? 0 : 18;
        if (GregTechEffectSemantics.BLACKHOLE.equals(identity)) return (SemanticFields.flag(state, "growing")
            ? ObjModelResources.snapshot(ROOT + "blackhole.obj").faceCount() : 0L) + (SemanticFields.flag(state, "beam_active") ? 8 : 0);
        long faces = 0;
        for (String model : new String[] {"core", "shield", "ring-one", "ring-two", "ring-three"})
            faces = Math.addExact(faces, ObjModelResources.snapshot(ROOT + "nano-forge-render-" + model + ".obj").faceCount());
        return faces;
    }
    private static double n(SemanticValue state, String field) { return GregTechEffectSemantics.number(state, field); }
    private static float c(SemanticValue state, String field) { return (float) n(state, field); }
    private static IIcon[] icons(Block block) {
        if (block == null) throw new VanillaBlockAppearance.Unavailable("GT特效缺少真实模型方块");
        IIcon[] icons = new IIcon[6];
        for (int side = 0; side < 6; side++) icons[side] = block.getIcon(side, 0);
        return icons;
    }
    private static void laser(AppearanceMesh.Builder output, SemanticValue state, int[] basis) {
        Block plate = Block.getBlockFromName(GregTechEffectSemantics.LASER);
        if (plate == null || !"gregtech.common.blocks.BlockLaser".equals(plate.getClass().getName()))
            throw new VanillaBlockAppearance.Unavailable("GT Laser_Plate缺少265实际板材定义");
        // BlockLaser继承标准renderType=0、完整cube bounds，所有面使用LASER_PLATE图标。
        GregTechEffectGeometry.cube(output, icons(plate), new Matrix(), basis, 1, true);
        if (!SemanticFields.flag(state, "beam_active")) return;
        Matrix rotation = new Matrix().rotate(n(state, "rotation_degrees"), n(state, "rotation_axis_x"),
            n(state, "rotation_axis_y"), n(state, "rotation_axis_z"));
        // 原生扫描公式在world tick=1采样；方向轴是旋转前模型的+Y。
        double phase = .25;
        double x = .5 + .45*Math.sin(.5*Math.PI*phase), z = .5 + .45*Math.sin(2*Math.PI*phase);
        double topX = SemanticFields.flag(state, "beam_parallel") ? x : .5;
        double topZ = SemanticFields.flag(state, "beam_parallel") ? z : .5;
        float red = c(state, "beam_red"), green = c(state, "beam_green"), blue = c(state, "beam_blue");
        IIcon white = GregTechEffectResources.white();
        GregTechEffectGeometry.quad(output, white, rotation, basis,
            new double[][] {{topX-.03, 4, topZ}, {topX+.03, 4, topZ}, {x+.03, .5, z}, {x-.03, .5, z}}, red, green, blue, .7f, true);
        GregTechEffectGeometry.quad(output, white, rotation, basis,
            new double[][] {{topX, 4, topZ-.03}, {topX, 4, topZ+.03}, {x, .5, z+.03}, {x, .5, z-.03}}, red, green, blue, .7f, true);
    }
    private static void wormhole(AppearanceMesh.Builder output, SemanticValue state, int[] basis, GregTechEffectContent adapter) {
        double radius = n(state, "radius");
        if (radius == 0) return;
        if (radius > 128) throw new VanillaBlockAppearance.Unavailable("GT虫洞显示半径超过128格网格预算，正式DOUBLE值已保留");
        // 源renderer对外两层做负缩放形成内向表面，核心保持正向；静态采样角度为0。
        GregTechEffectGeometry.cube(output, icons(Blocks.quartz_block), new Matrix().scale(-radius), basis, 1);
        GregTechEffectGeometry.cube(output, icons(Blocks.coal_block), new Matrix().scale(-radius*.95), basis, .1f);
        String identity = adapter.dimensionCore(state);
        if (identity == null) throw new VanillaBlockAppearance.Unavailable("GT虫洞命名维度缺少当前核心方块模型");
        Block core = Block.getBlockFromName(identity);
        if (core == null || !identity.equals(Block.blockRegistry.getNameForObject(core)))
            throw new VanillaBlockAppearance.Unavailable("GT虫洞维度核心方块注册身份不可用");
        GregTechEffectGeometry.cube(output, icons(core), new Matrix().scale(radius*.95/Math.sqrt(3)), basis, 1);
    }
    private static IIcon texture(String file) {
        try { return VanillaGhostTextures.icon(ROOT + file); }
        catch (IllegalArgumentException | IllegalStateException unavailable) {
            throw new VanillaBlockAppearance.Unavailable("GT特效当前纹理不可用：" + file + "；" + unavailable.getMessage());
        }
    }
    private static void obj(AppearanceMesh.Builder output, String file, String texture, Matrix matrix, int[] basis,
        float red, float green, float blue, float alpha) {
        GregTechEffectGeometry.obj(output, ObjModelResources.snapshot(ROOT + file), texture(texture), matrix, basis, red, green, blue, alpha);
    }
    private static void blackhole(AppearanceMesh.Builder output, SemanticValue state, int[] basis) {
        if (SemanticFields.flag(state, "growing"))
            GregTechEffectGeometry.blackhole(output, ObjModelResources.snapshot(ROOT + "blackhole.obj"),
                texture("blackhole.png"), basis, n(state, "stability"));
        if (!SemanticFields.flag(state, "beam_active")) return;
        float red = c(state, "beam_red"), green = c(state, "beam_green"), blue = c(state, "beam_blue");
        IIcon icon = texture("laser.png");
        for (int axis = 0; axis < 2; axis++) for (int sign : new int[] {-1, 1})
            GregTechEffectGeometry.quad(output, icon, new Matrix().rotate(axis*90, 0, 1, 0), basis,
                new double[][] {{.5+sign*8.5, .5, .4}, {.5+sign*8.5, .5, .6},
                    {.5+sign, .5, .52}, {.5+sign, .5, .48}}, red, green, blue, 1, true);
    }
    private static void nanoforge(AppearanceMesh.Builder output, SemanticValue state, int[] basis) {
        double time = n(state, "animation_seconds");
        double chaos = Math.min(Math.max(time-25, 0)/75, 2), turn = time*(10+90*chaos), wobble = time*90*chaos;
        double t = time/50, major = Math.sin(t)+1.5*Math.sin(t*.5)+.5*Math.sin(t*.1);
        double minor = Math.sin(t)+1.5*Math.sin(t*.2)+.5*Math.sin(t*.1);
        double y = Math.sin(t*.3)+3*Math.sin(t)+.3*Math.sin(t*3);
        double z = 2*Math.sin(t*.4)+Math.sin(t*1.5)+1.2*Math.sin(t);
        Matrix core = new Matrix().scale(Math.min(Math.max(chaos, .05), 1)).rotate(turn,
            .3*Math.sin(t)+Math.sin(t*.5)+.5*Math.sin(t*3), y, z);
        obj(output, "nano-forge-render-core.obj", "Core.png", core, basis,
            c(state, "core_red"), c(state, "core_green"), c(state, "core_blue"), 1);
        Matrix one = new Matrix().rotate(turn, 0, .5+chaos, 0).rotate(wobble, major, 0, 0).rotate(wobble, 0, 0, minor);
        Matrix two = new Matrix().rotate(turn, .5+chaos, 0, 0).rotate(wobble, 0, 0, major).rotate(wobble, 0, minor, 0);
        Matrix three = new Matrix().rotate(turn, 0, 0, .5+chaos).rotate(wobble, 0, major, 0).rotate(wobble, minor, 0, 0);
        obj(output, "nano-forge-render-ring-one.obj", "RING.png", one, basis, 1, 1, 1, 1);
        obj(output, "nano-forge-render-ring-two.obj", "RING.png", two, basis, 1, 1, 1, 1);
        obj(output, "nano-forge-render-ring-three.obj", "RING.png", three, basis, 1, 1, 1, 1);
        Matrix shield = new Matrix().rotate(turn, 2*Math.sin(t)+Math.sin(t*.5)+.5*Math.sin(t*3), y,
            .5*Math.sin(t*.4)+Math.sin(t*1.5)+1.2*Math.sin(t));
        obj(output, "nano-forge-render-shield.obj", "Shield.png", shield, basis, 1, 1, 1, .4f);
    }
}
