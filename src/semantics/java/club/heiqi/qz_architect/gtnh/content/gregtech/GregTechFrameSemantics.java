package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation;
import club.heiqi.qz_architect.core.construction.ConstructionData.Material;
import club.heiqi.qz_architect.core.content.ContentRecord;
import club.heiqi.qz_architect.core.content.ContentSemantics;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.instance.InstanceFacts;
import club.heiqi.qz_architect.core.space.SpatialState;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 现代框架的两种原生承载；只消费固定盖板语义，不注册全局变更监听器。 */
public final class GregTechFrameSemantics implements ContentSemantics.Capability {
    private static final java.util.regex.Pattern MATERIAL_PATTERN =
        java.util.regex.Pattern.compile("gregtech:[A-Za-z_][A-Za-z0-9_]*");
    private static final java.util.regex.Pattern MACHINE_PATTERN =
        java.util.regex.Pattern.compile("[a-z0-9_./-]+");
    public static final String CONTRACT = "gregtech:gt.blockframes", PROVIDER = "qz:gregtech-frame";
    private final GregTechCoverProfiles.Snapshot covers;
    public GregTechFrameSemantics(GregTechCoverProfiles.Snapshot covers) {
        this.covers = Objects.requireNonNull(covers);
        maximumInterpretationBytes();
    }
    public static GregTechFrameSemantics prepare(GregTechCoverProfiles.Snapshot covers) { return new GregTechFrameSemantics(covers); }
    public GregTechCoverProfiles.Snapshot coverProfiles() { return covers; }
    @Override public long maximumInterpretationBytes() { return Math.addExact(1024 * 1024, covers.budget().maximumBytes()); }

    // 本地解释/变换闭合；六侧盖板的额外费用固定在同一快照，旧扩展继续保留全局额度。
    @Override public long interpretationWorkspaceBytes(ContentSemantics context, ContentRecord record) {
        return covers.budget().fullyQuoted() ? maximumInterpretationBytes() : context.maximumInterpretationBytes();
    }

    @Override public SemanticValue projectConnections(ContentRecord record, InstanceFacts instance) {
        return GregTechChannel.project(record, instance, covers);
    }

    @Override public Interpretation interpret(ContentRecord record) throws IOException { return observation(record, null); }
    /** 先校验真实框架，再按目标投影；初装控制盖板前现场仍持有独立许可。 */
    public Interpretation observation(ContentRecord record, SemanticValue target) throws IOException {
        SemanticValue state = normalize(record.value);
        String problem = problemNormalized(state), material = SemanticFields.text(state, "material");
        // 纯语义给命名需求；完整盖板item仍在正式state，宿主materials负责物品根NBT编码。
        List<Material> demand = new ArrayList<>();
        if (material != null) demand.add(new Material("gregtech:frame/" + material, 0, 1));
        SemanticValue attachments = SemanticFields.get(state, "covers");
        if (attachments != null && attachments.type == SemanticValue.Type.PROPERTIES)
            for (SemanticValue cover : attachments.propertyValues().values()) {
                SemanticValue item = SemanticFields.get(cover, "item");
                if (GregTechCoverState.itemProblem(item).isEmpty()) demand.add(new Material(
                    "gregtech:cover/" + SemanticFields.text(item, "identity"), SemanticFields.integer(item, "damage", 0), 1));
            }
        String conflict = GregTechCoverState.retainedOutputProblem(target, state);
        if (problem.isEmpty()) problem = conflict;
        state = GregTechCoverState.observation(state, target);
        return new Interpretation(CONTRACT, state, SemanticFields.flag(state, "block_entity"), demand,
            Collections.emptyList(), "", null, false, problem, state, new int[] {1, 2, 3},
            ContentSemantics.components(record), SemanticValue.properties(), problem.isEmpty());
    }

    /** 解释与宿主写入共用Frame正式状态；合法旧输出只在正式图缺席时提升。 */
    public static SemanticValue normalize(SemanticValue state) {
        return GregTechCoverState.normalize(GregTechCoverState.promoteRedstoneSource(state));
    }
    public String problem(SemanticValue state) { return problemNormalized(normalize(state)); }

    private String problemNormalized(SemanticValue state) {
        if (state == null || state.type != SemanticValue.Type.PROPERTIES) return "GT框架缺少正式状态";
        String material = SemanticFields.text(state, "material");
        if (material == null || !MATERIAL_PATTERN.matcher(material).matches()) return "GT框架缺少命名材料";
        SemanticValue entity = SemanticFields.get(state, "block_entity");
        if (entity == null || entity.type != SemanticValue.Type.BOOLEAN) return "GT框架必须明确原生TE承载";
        SemanticValue complete = SemanticFields.get(state, "semantic_complete"), gap = SemanticFields.get(state, "semantic_gap");
        if (complete != null && (complete.type != SemanticValue.Type.BOOLEAN || complete.bits() == 0)) return "GT框架正式状态明确不完整";
        if (gap != null && gap.type != SemanticValue.Type.TEXT) return "GT框架缺口字段类型无效";
        if (gap != null && !gap.text().isEmpty()) return gap.text();
        for (String key : state.propertyValues().keySet())
            if (!Arrays.asList("material", "block_entity", "machine", "color", "work_allowed", "connections", "connection_flags",
                "strong_redstone", "redstone_outputs", "covers", "properties", "semantic_complete", "semantic_gap").contains(key))
                return "GT框架含未声明正式字段：" + key;
        if (entity.bits() == 0) {
            for (String key : Arrays.asList("machine", "color", "work_allowed", "connections", "connection_flags", "strong_redstone", "redstone_outputs", "covers", "properties"))
                if (SemanticFields.get(state, key) != null) return "GT普通框架不承载TE配置：" + key;
            return "";
        }
        String machine = SemanticFields.text(state, "machine");
        if (machine == null || !MACHINE_PATTERN.matcher(machine).matches()) return "GT框架缺少实际命名MTE构造";
        SemanticValue color = SemanticFields.get(state, "color"), work = SemanticFields.get(state, "work_allowed"), flags = SemanticFields.get(state, "connection_flags");
        if (color == null || color.type != SemanticValue.Type.INT || color.bits() < -1 || color.bits() > 15) return "GT框架染色索引无效";
        if (work == null ? !GregTechCoverState.hasWorkController(state) : work.type != SemanticValue.Type.BOOLEAN)
            return "GT框架独立工作许可需要BOOLEAN；工作控制盖板拥有时可缺席";
        if (flags == null || flags.type != SemanticValue.Type.INT || (flags.bits() & ~192L) != 0) return "GT框架非方向连接标志无效";
        for (String key : Arrays.asList("connections", "strong_redstone")) {
            SemanticValue sides = SemanticFields.get(state, key);
            String problem = GregTechSides.setProblem(sides, key, "GT框架缺少侧面集合：", "GT框架侧面重复或未知：");
            if (!problem.isEmpty()) return problem;
        }
        SemanticValue outputs = SemanticFields.get(state, "redstone_outputs");
        String redstoneProblem = GregTechSides.redstoneProblem(outputs, GregTechCoverState.derivedRedstoneSides(state), "GT框架缺少独立侧红石输出", "GT框架红石强度无效：");
        if (!redstoneProblem.isEmpty()) return redstoneProblem;
        if (SemanticFields.get(state, "covers") == null) return "GT框架缺少命名盖板观察";
        return GregTechCoverState.problemNormalized(state, covers);
    }

    @Override public SemanticValue transform(String identity, SemanticValue state, SpatialTransform transform) throws IOException {
        state = normalize(state);
        String problem = problemNormalized(state);
        if (!problem.isEmpty()) return state;
        SemanticValue next = SpatialState.transform(state, transform);
        if (next == null || !SemanticFields.flag(state, "block_entity")) return next;
        // 已校验命名六侧；带符号轴置换保持六侧闭合。
        for (String key : Arrays.asList("connections", "strong_redstone")) {
            SemanticValue sides = GregTechSides.transformSet(SemanticFields.get(state, key), transform);
            next = SemanticFields.with(next, key, sides);
        }
        SemanticValue outputs = GregTechSides.transformValues(SemanticFields.get(state, "redstone_outputs"), transform);
        return GregTechCoverState.transformValidated(SemanticFields.with(next, "redstone_outputs", outputs), transform, covers);
    }
}
