package club.heiqi.qz_architect.gtnh.client.appearance;

import java.io.IOException;
import java.util.List;
import net.minecraft.block.Block;
import net.minecraftforge.common.util.ForgeDirection;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.enums.Dyes;
import gregtech.api.render.TextureFactory;
import club.heiqi.qz_architect.client.PreviewPart;
import club.heiqi.qz_architect.client.appearance.AppearanceMesh;
import club.heiqi.qz_architect.client.appearance.AppearanceStates;
import club.heiqi.qz_architect.client.appearance.AppearanceTransforms;
import club.heiqi.qz_architect.client.appearance.BlockAccess;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;
import club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation;
import club.heiqi.qz_architect.core.content.ContentRecord;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechFrameSemantics;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechFrameContent;

/** 现代FrameBox的原生cutout表面；固定盖板在其所在侧替换基底，不调用原生绘制器。 */
@SideOnly(Side.CLIENT)
public final class GregTechFrameAppearance {
    private GregTechFrameAppearance() {}
    public static void install(VanillaBlockAppearance models) {
        GregTechMachineResources.install();
        models.registry().register(GregTechFrameSemantics.CONTRACT, GregTechFrameSemantics.PROVIDER, null, new VanillaBlockAppearance.Renderer() {
            @Override public AppearanceMesh compile(PreviewPart part, PreviewPart.Cell cell, boolean terrain) { return GregTechFrameAppearance.compile(part, cell, terrain, Integer.MAX_VALUE); }
            @Override public AppearanceMesh compile(PreviewPart part, PreviewPart.Cell cell, boolean terrain, int maximumFaces) { return GregTechFrameAppearance.compile(part, cell, terrain, maximumFaces); }
            @Override public String problem(PreviewPart part, PreviewPart.Cell cell) {
                try { prepare(part, cell, Integer.MAX_VALUE); return GregTechMachineResources.contextProblem(); }
                catch (VanillaBlockAppearance.Unavailable gap) { return gap.getMessage(); }
            }
        });
        AppearanceTransforms.registry().register(GregTechFrameSemantics.CONTRACT, GregTechFrameSemantics.PROVIDER, AppearanceTransforms.registry().find(GregTechFrameSemantics.CONTRACT) == null ? null : "qz:vanilla", GregTechFrameAppearance::transform);
    }
    private static AppearanceTransforms.Result transform(PreviewPart part, PreviewPart.Key key, ContentRecord record, SpatialTransform transform) {
        Interpretation before = part.contentStates.get(key);
        if (before == null) return new AppearanceTransforms.Result(record, null, "GT框架缺少共同正式状态");
        try {
            Interpretation after = part.semantics.transform(before, transform);
            return new AppearanceTransforms.Result(record, part.appearanceData.get(key), after.semanticComplete ? null : after.problem, after);
        } catch (IOException invalid) { throw new IllegalArgumentException("GT框架共同旋镜失败", invalid); }
    }
    private static AppearanceMesh compile(PreviewPart part, PreviewPart.Cell cell, boolean terrain, int maximumFaces) {
        Prepared prepared = prepare(part, cell, maximumFaces);
        AppearanceMesh.Builder output = AppearanceMesh.builder();
        BlockAccess access = terrain ? new BlockAccess(part, true) : null;
        int x = terrain ? Math.toIntExact(cell.x) : 0, y = terrain ? Math.toIntExact(cell.y) : 0, z = terrain ? Math.toIntExact(cell.z) : 0;
        for (int side = 0; side < 6; side++) {
            ForgeDirection direction = ForgeDirection.getOrientation(side);
            if (terrain && !prepared.block.shouldSideBeRendered(access, x + direction.offsetX, y + direction.offsetY, z + direction.offsetZ, side)) continue;
            if (!prepared.covers.replacesSide(side)) for (GregTechMachineTextures.Layer layer : prepared.faces[side]) layer.append(output, side);
            prepared.covers.append(output, side);
        }
        if (prepared.revision != GregTechMachineResources.revision()) throw new VanillaBlockAppearance.Unavailable("GT框架编译期间图集或显示配置变化");
        return output.build();
    }
    private static Prepared prepare(PreviewPart part, PreviewPart.Cell cell, int maximumFaces) {
        try {
            long revision = GregTechMachineResources.revision();
            Interpretation target = part.contentStates.get(new PreviewPart.Key(cell.x, cell.y, cell.z));
            if (target == null || !target.semanticComplete || !target.problem.isEmpty()) throw gap("缺少完整共同正式状态");
            GregTechFrameContent adapter = GregTechFrameContent.from(part.blockContent);
            GregTechFrameContent.Binding binding = adapter.binding(target.state);
            BlockAccess.State block = AppearanceStates.resolve(part.blockContent, cell.record);
            if (block == null || block.block != adapter.block() || block.metadata != adapter.encode(target.state)) throw gap("实际宿主FrameBox编码不符");
            int color = SemanticFields.flag(target.state, "block_entity") ? SemanticFields.integer(target.state, "color", -1) : -1;
            if (binding.icon() == null) throw gap("固定材料缺少frameGt图标容器");
            Object texture = TextureFactory.of(binding.icon(), Dyes.getModulation(color, binding.rgba()));
            GregTechCoverAppearance.Prepared covers = GregTechCoverAppearance.prepare(target.state, true, adapter.covers(), maximumFaces);
            @SuppressWarnings("unchecked") List<GregTechMachineTextures.Layer>[] faces = (List<GregTechMachineTextures.Layer>[]) new List<?>[6];
            long count = covers.faceCount();
            for (int side = 0; side < 6; side++) {
                // 隐藏面也解释完整材质，未知层不得因地形裁面而被当作支持。
                faces[side] = GregTechMachineTextures.layers(new Object[] {texture}, side);
                if (!covers.replacesSide(side)) count = Math.addExact(count, faces[side].size());
            }
            if (maximumFaces < 0 || count > maximumFaces) throw new VanillaBlockAppearance.BudgetUnavailable("GT框架真实面层超出当前共享预算：需要" + count + "面");
            if (revision != GregTechMachineResources.revision()) throw gap("准备期间资源变化");
            return new Prepared(block.block, faces, covers, revision);
        } catch (IOException invalid) { throw gap(invalid.getMessage()); }
    }
    private static final class Prepared {
        final Block block; final List<GregTechMachineTextures.Layer>[] faces; final GregTechCoverAppearance.Prepared covers; final long revision;
        Prepared(Block block, List<GregTechMachineTextures.Layer>[] faces, GregTechCoverAppearance.Prepared covers, long revision) {
            this.block = block; this.faces = faces; this.covers = covers; this.revision = revision;
        }
    }
    private static VanillaBlockAppearance.Unavailable gap(String reason) { return new VanillaBlockAppearance.Unavailable("GT现代框架外观：" + reason); }
}
