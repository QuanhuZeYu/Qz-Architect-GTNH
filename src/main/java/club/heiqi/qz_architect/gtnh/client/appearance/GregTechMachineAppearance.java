package club.heiqi.qz_architect.gtnh.client.appearance;

import java.io.IOException;
import java.util.List;

import net.minecraft.block.Block;
import net.minecraftforge.common.util.ForgeDirection;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import club.heiqi.qz_architect.client.PreviewPart;
import club.heiqi.qz_architect.client.appearance.AppearanceMesh;
import club.heiqi.qz_architect.client.appearance.AppearanceTransforms;
import club.heiqi.qz_architect.client.appearance.BlockAccess;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;
import club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation;
import club.heiqi.qz_architect.core.content.ContentRecord;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechContracts;
import club.heiqi.qz_architect.gtnh.forge.content.ForgeGregTechMachines;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/**
 * MIT；GTNH2.9.0/GT5.09.54.265的机器外观按机族策略准备六侧材质与自有几何。
 * 只读取同一ForgeBlockContent快照的Definition原型；标准cube来自公共渲染定义，未知覆写逐项拒绝。
 * 客户端外部覆盖层与资源包CTM的范围由problem公开报告，主控覆盖统计须合并该结果。
 */
@SideOnly(Side.CLIENT)
public final class GregTechMachineAppearance {
    private static final String PROVIDER = "qz:gregtech-machine";
    private static final String[] IDENTITIES = {GregTechContracts.BASIC_MACHINE, ForgeGregTechMachines.HOST,
        GregTechContracts.META_TILE, GregTechContracts.META_PIPE};
    private static boolean transformsInstalled;
    private static final VanillaBlockAppearance.Renderer PIPE_RENDERER = GregTechPipeAppearance.renderer();
    // 贡献声明在客户端注册模型时装配。原型选择和纹理解析仍按实际定义及当前图集延迟执行。
    private static final GregTechMachineStrategies STRATEGIES = new GregTechMachineStrategies();

    private GregTechMachineAppearance() {}

    public static void install(VanillaBlockAppearance models) {
        GregTechMachineResources.install();
        VanillaBlockAppearance.Renderer renderer = new VanillaBlockAppearance.Renderer() {
            public AppearanceMesh compile(PreviewPart part, PreviewPart.Cell cell, boolean terrain) {
                return compile(part, cell, terrain, Integer.MAX_VALUE);
            }
            public AppearanceMesh compile(PreviewPart part, PreviewPart.Cell cell, boolean terrain, int maximumFaces) {
                return preview(part, cell, terrain, maximumFaces).mesh;
            }
            public VanillaBlockAppearance.Compiled preview(PreviewPart part, PreviewPart.Cell cell, boolean terrain,
                int maximumFaces) {
                if (pipe(part, cell)) return PIPE_RENDERER.preview(part, cell, terrain, maximumFaces);
                return GregTechMachineAppearance.compile(part, cell, terrain, maximumFaces);
            }
            public String problem(PreviewPart part, PreviewPart.Cell cell) {
                return pipe(part, cell) ? PIPE_RENDERER.problem(part, cell) : GregTechMachineAppearance.problem(part, cell);
            }
        };
        for (String identity : IDENTITIES) models.registry().register(identity, PROVIDER, null, renderer);
        installTransforms();
    }

    /** 内容族来自同一part的正式解释，连接及外观资格由对应提供者分别核对。 */
    private static boolean pipe(PreviewPart part, PreviewPart.Cell cell) {
        Interpretation value = part.contentStates.get(new PreviewPart.Key(cell.x, cell.y, cell.z));
        String family = value == null ? null : SemanticFields.text(value.state, "family");
        return "cable".equals(family) || "fluid_pipe".equals(family) || "item_pipe".equals(family);
    }

    private static synchronized void installTransforms() {
        if (transformsInstalled) return;
        for (String identity : IDENTITIES)
            AppearanceTransforms.registry().register(identity, PROVIDER, AppearanceTransforms.registry().find(identity) == null ? null : "qz:vanilla", GregTechMachineAppearance::transform);
        transformsInstalled = true;
    }

    private static AppearanceTransforms.Result transform(PreviewPart part, PreviewPart.Key key, ContentRecord record,
        SpatialTransform transform) {
        Interpretation before = part.contentStates.get(key);
        if (before == null) return new AppearanceTransforms.Result(record, null, "GT机器缺少共同正式内容状态");
        try {
            Interpretation after = part.semantics.transform(before, transform);
            return new AppearanceTransforms.Result(record, part.appearanceData.get(key),
                after.semanticComplete ? null : after.problem, after);
        } catch (IOException error) { throw new IllegalArgumentException("GT机器共同姿态变换失败", error); }
    }

    /**
     * 供覆盖报告消费；空网格或成功编译均不代表外部客户端覆盖层已被捕获。
     * 实际材质缺口优先返回，随后报告不属于机器自身状态的上下文差距。
     */
    public static String problem(PreviewPart part, PreviewPart.Cell cell) {
        try {
            Prepared prepared = prepare(part, cell);
            for (int side = 0; side < 6; side++) prepared.layers(side);
            GregTechCoverAppearance.prepare(prepared.state, false, prepared.host.coverTable(), Integer.MAX_VALUE);
            prepared.requireCurrent();
            return prepared.problem();
        } catch (VanillaBlockAppearance.Unavailable gap) { return gap.getMessage(); }
    }

    private static VanillaBlockAppearance.Compiled compile(PreviewPart part, PreviewPart.Cell cell, boolean terrain,
        int maximumFaces) {
        Prepared prepared = prepare(part, cell);
        @SuppressWarnings("unchecked")
        List<GregTechMachineTextures.Layer>[] faces = (List<GregTechMachineTextures.Layer>[]) new List<?>[6];
        BlockAccess access = terrain ? new BlockAccess(part, true) : null;
        int x = terrain ? Math.toIntExact(cell.x) : 0, y = terrain ? Math.toIntExact(cell.y) : 0,
            z = terrain ? Math.toIntExact(cell.z) : 0;
        long count = prepared.model.geometryFaces();
        for (int side = 0; side < 6; side++) {
            // 先解释六侧材质：隐藏面上的未知材质也保留准确的整机能力缺口。
            List<GregTechMachineTextures.Layer> layers = prepared.layers(side);
            ForgeDirection direction = ForgeDirection.getOrientation(side);
            // BlockMachines继承Block的完整cube规则；直接读取邻格，避开共享Block的临时bounds。
            if (terrain && access.getBlock(x + direction.offsetX, y + direction.offsetY, z + direction.offsetZ).isOpaqueCube()) continue;
            faces[side] = layers;
            count += layers.size();
        }
        if (maximumFaces < 0 || count > maximumFaces)
            throw new VanillaBlockAppearance.BudgetUnavailable("GT机器真实材质层超过当前共享面预算；需要" + count + "面，可用" + maximumFaces + "面");
        // 附件只有六侧合计面数；隐藏侧保守计入预算，实际只追加可见侧。
        GregTechCoverAppearance.Prepared covers = GregTechCoverAppearance.prepare(prepared.state, false,
            prepared.host.coverTable(), maximumFaces - (int) count);
        AppearanceMesh.Builder output = AppearanceMesh.builder();
        prepared.model.appendGeometry(output);
        for (int side = 0; side < 6; side++) if (faces[side] != null) {
            if (!covers.replacesSide(side))
                for (GregTechMachineTextures.Layer layer : faces[side]) layer.append(output, side);
            covers.append(output, side);
        }
        prepared.requireCurrent();
        return new VanillaBlockAppearance.Compiled(output.build(), prepared.problem());
    }

    private static Prepared prepare(PreviewPart part, PreviewPart.Cell cell) {
        Interpretation value = part.contentStates.get(new PreviewPart.Key(cell.x, cell.y, cell.z));
        if (value == null || !value.semanticComplete) throw gap("缺少完整共同正式内容状态");
        boolean basic = GregTechContracts.BASIC_MACHINE.equals(value.identity);
        if (!basic && !GregTechContracts.META_TILE.equals(value.identity))
            throw gap("当前标准cube材质尚未声明该正式合同：" + value.identity);
        SemanticValue state = value.state;
        // Core 仅在正式变换无法表达时保留此回退标记；不能把来源朝向当成已变换外观。
        SemanticValue basis = SemanticFields.get(state, "local_basis");
        if (basis != null) throw gap("当前姿态无法由该GT机器配置表达，请取消镜像或恢复支持的姿态"
            + "（identity=" + value.identity + "，local_basis=" + basis + "）");
        int color = SemanticFields.integer(state, "color", -1);
        if (color < -1 || color > 15) throw gap("染色索引超出-1..15");
        ForgeGregTechMachines host = ForgeGregTechMachines.from(part.blockContent, value.identity);
        ForgeGregTechMachines.Definition definition;
        try { definition = host.definition(state); }
        catch (ForgeBlockContent.HostEncodingGap error) { throw gap(error.getMessage()); }
        String identity = part.blockContent.installationIdentity(value);
        Block block = Block.getBlockFromName(identity);
        if (!ForgeGregTechMachines.HOST.equals(identity)
            || block == null || !identity.equals(Block.blockRegistry.getNameForObject(block))
            || !"gregtech.common.blocks.BlockMachines".equals(block.getClass().getName()))
            throw gap("宿主缺少265实际BlockMachines定义");
        return new Prepared(host, definition, state,
            STRATEGIES.prepare(definition, basic, state, color, part.blockContent));
    }

    private static VanillaBlockAppearance.Unavailable gap(String reason) {
        return new VanillaBlockAppearance.Unavailable("GT机器外观：" + reason);
    }

    private static final class Prepared {
        final ForgeGregTechMachines host;
        final ForgeGregTechMachines.Definition definition;
        final SemanticValue state;
        final GregTechMachineStrategies.Prepared model;
        Prepared(ForgeGregTechMachines host, ForgeGregTechMachines.Definition definition, SemanticValue state,
            GregTechMachineStrategies.Prepared model) {
            this.host = host;
            this.definition = definition;
            this.state = state;
            this.model = model;
        }
        String problem() {
            String dynamic = GregTechDynamicMachineTextures.problem(definition, state);
            String context = GregTechMachineResources.contextProblem();
            return dynamic.isEmpty() ? context : dynamic + " " + context;
        }

        void requireCurrent() {
            model.requireCurrent();
        }
        List<GregTechMachineTextures.Layer> layers(int side) { return model.layers(side); }
    }
}
