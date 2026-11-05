package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation;
import club.heiqi.qz_architect.core.construction.ConstructionData.Material;
import club.heiqi.qz_architect.core.content.ContentRecord;
import club.heiqi.qz_architect.core.content.ContentSemantics;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialState;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 现代框架的两种原生承载；只消费固定盖板语义，不注册全局变更监听器。 */
public final class GregTechFrameSemantics implements ContentSemantics.Capability {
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

    @Override public Interpretation interpret(ContentRecord record) throws IOException {
        SemanticValue state = GregTechCoverState.normalize(record.value);
        String problem = problem(state), material = SemanticFields.text(state, "material");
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
        return new Interpretation(CONTRACT, state, SemanticFields.flag(state, "block_entity"), demand,
            Collections.emptyList(), "", null, false, problem, state, new int[] {1, 2, 3},
            ContentSemantics.components(record), SemanticValue.properties(), problem.isEmpty());
    }

    public String problem(SemanticValue state) {
        if (state == null || state.type != SemanticValue.Type.PROPERTIES) return "GT框架缺少正式状态";
        String material = SemanticFields.text(state, "material");
        if (material == null || !material.matches("gregtech:[A-Za-z_][A-Za-z0-9_]*")) return "GT框架缺少命名材料";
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
        if (machine == null || !machine.matches("[a-z0-9_./-]+")) return "GT框架缺少实际命名MTE构造";
        SemanticValue color = SemanticFields.get(state, "color"), work = SemanticFields.get(state, "work_allowed"), flags = SemanticFields.get(state, "connection_flags");
        if (color == null || color.type != SemanticValue.Type.INT || color.bits() < -1 || color.bits() > 15) return "GT框架染色索引无效";
        if (work == null || work.type != SemanticValue.Type.BOOLEAN) return "GT框架工作许可需要BOOLEAN";
        if (flags == null || flags.type != SemanticValue.Type.INT || (flags.bits() & ~192L) != 0) return "GT框架非方向连接标志无效";
        for (String key : Arrays.asList("connections", "strong_redstone")) {
            SemanticValue sides = SemanticFields.get(state, key);
            if (sides == null || sides.type != SemanticValue.Type.LIST) return "GT框架缺少侧面集合：" + key;
            java.util.Set<String> seen = new java.util.HashSet<>();
            for (SemanticValue side : sides.list())
                if (side.type != SemanticValue.Type.TEXT || !GregTechMetaState.SIDES.contains(side.text()) || !seen.add(side.text()))
                    return "GT框架侧面重复或未知：" + key;
        }
        SemanticValue outputs = SemanticFields.get(state, "redstone_outputs");
        if (outputs == null || outputs.type != SemanticValue.Type.PROPERTIES || outputs.propertyValues().size() != 6) return "GT框架缺少六侧红石输出";
        for (String side : GregTechMetaState.SIDES) {
            SemanticValue strength = SemanticFields.get(outputs, side);
            if (strength == null || strength.type != SemanticValue.Type.INT || strength.bits() < 0 || strength.bits() > 15) return "GT框架红石强度无效：" + side;
        }
        if (SemanticFields.get(state, "covers") == null) return "GT框架缺少命名盖板观察";
        String coverProblem = GregTechCoverState.problem(state, covers);
        return coverProblem.isEmpty() ? sourceProblem(state) : coverProblem;
    }

    private String sourceProblem(SemanticValue state) {
        SemanticValue raw = GregTechCoverState.remainingSource(state, SemanticFields.get(state, "properties"), covers);
        if (raw == null) return "";
        if (raw.type != SemanticValue.Type.PROPERTIES) return "GT框架来源不是compound";
        for (Map.Entry<String, SemanticValue> field : raw.propertyValues().entrySet()) {
            String key = field.getKey(); SemanticValue value = field.getValue();
            if (key.equals("id")) {
                if (value.type != SemanticValue.Type.TEXT || !value.text().equals("BaseMetaPipeEntity")) return "GT框架来源TE身份无效";
            } else if (Arrays.asList("x", "y", "z", "mID", "nbtVersion").contains(key)) {
                if (value.type != SemanticValue.Type.INT) return "GT框架来源需要INT：" + key;
            } else if (key.equals("mColor")) {
                if (value.type != SemanticValue.Type.BYTE || value.bits() < 0 || value.bits() > 16) return "GT框架来源染色无效";
            } else if (key.equals("mWorks")) {
                if (value.type != SemanticValue.Type.BYTE || value.bits() != 0 && value.bits() != 1) return "GT框架来源工作许可无效";
            } else if (key.equals("mConnections")) {
                if (value.type != SemanticValue.Type.BYTE) return "GT框架来源连接不是BYTE";
            } else if (key.equals("mStrongRedstone")) {
                if (value.type != SemanticValue.Type.BYTE || value.bits() < 0 || value.bits() > 63) return "GT框架来源强红石无效";
            } else if (key.equals("mRedstoneSided")) {
                if (value.type != SemanticValue.Type.BYTES || value.bytes().length != 6) return "GT框架来源红石不是六侧BYTE数组";
                for (byte strength : value.bytes()) if (strength < 0 || strength > 15) return "GT框架来源红石强度无效";
            } else if (key.equals("Inventory")) {
                SemanticValue values = SemanticFields.get(value, "values"), type = SemanticFields.get(value, "element_type");
                if (!GregTechCoverState.only(value, "qz:nbt_kind", "values", "element_type") || value.propertyValues().size() != 3
                    || !"list".equals(SemanticFields.text(value, "qz:nbt_kind")) || values == null || values.type != SemanticValue.Type.LIST
                    || !values.list().isEmpty() || type == null || type.type != SemanticValue.Type.INT || type.bits() != 0 && type.bits() != 10)
                    return "GT框架原生没有库存，来源库存不可丢弃";
            } else return "GT框架来源含未声明字段：" + key;
        }
        return "";
    }

    @Override public SemanticValue transform(String identity, SemanticValue state, SpatialTransform transform) throws IOException {
        state = GregTechCoverState.normalize(state);
        String problem = problem(state);
        if (!problem.isEmpty()) return state;
        SemanticValue next = SpatialState.transform(state, transform);
        if (next == null || !SemanticFields.flag(state, "block_entity")) return next;
        for (String key : Arrays.asList("connections", "strong_redstone")) {
            List<SemanticValue> sides = new ArrayList<>();
            for (SemanticValue side : SemanticFields.get(state, key).list()) sides.add(SemanticValue.text(SpatialState.direction(side.text(), transform)));
            sides.sort((a, b) -> Integer.compare(GregTechMetaState.SIDES.indexOf(a.text()), GregTechMetaState.SIDES.indexOf(b.text())));
            next = SemanticFields.with(next, key, SemanticValue.list(sides));
        }
        SemanticValue outputs = SemanticValue.properties();
        for (Map.Entry<String, SemanticValue> side : SemanticFields.get(state, "redstone_outputs").propertyValues().entrySet())
            outputs = SemanticFields.with(outputs, SpatialState.direction(side.getKey(), transform), side.getValue());
        return GregTechCoverState.transform(SemanticFields.with(next, "redstone_outputs", outputs), transform, covers);
    }
}
