package club.heiqi.qz_architect.gtnh.content.enderio.channel;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation;
import club.heiqi.qz_architect.core.construction.ConstructionData.Material;
import club.heiqi.qz_architect.core.content.ContentRecord;
import club.heiqi.qz_architect.core.content.ContentSemantics;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.instance.InstanceFacts;
import club.heiqi.qz_architect.core.space.SpatialTransform;
import club.heiqi.qz_architect.gtnh.content.enderio.machine.MachineControls;

/** 跨维度收发器由单个主体、机器控制、内置过滤器和选区内的频道关系组成。 */
public final class TransceiverSemantics implements ContentSemantics.Capability {
    public static final String IDENTITY = "EnderIO:blockTransceiver";
    public static final String PROVIDER = "qz:enderio";
    private static final List<String> FIELDS = Arrays.asList("block_entity", "semantic_complete", "facing", "up",
        "io", "redstone", "buffer_stacks", TransceiverFilter.SEND, TransceiverFilter.RECEIVE, ChannelLinks.LINKS,
        ChannelLinks.SCOPE, ChannelLinks.PRIVATE_KEY);

    private TransceiverSemantics() {}

    public static void install() {
        ContentSemantics.register(IDENTITY, PROVIDER, null, new TransceiverSemantics());
    }

    public static String problem(SemanticValue state) {
        String gap = SemanticFields.text(state, "semantic_gap");
        if (gap != null && !gap.isEmpty()) return gap;
        if (!SemanticFields.flag(state, "block_entity") || !SemanticFields.flag(state, "semantic_complete")) {
            return "收发器缺少完整的块实体配置";
        }
        for (String key : state.propertyValues().keySet()) {
            if (!FIELDS.contains(key)) return "收发器存在未声明的配置字段";
        }
        SemanticValue buffer = SemanticFields.get(state, "buffer_stacks");
        if (buffer == null || buffer.type != SemanticValue.Type.BOOLEAN) return "收发器缺少堆叠缓冲开关";
        String problem = MachineControls.problem(state);
        if (problem.isEmpty()) problem = TransceiverFilter.problem(SemanticFields.get(state, TransceiverFilter.SEND));
        if (problem.isEmpty()) problem = TransceiverFilter.problem(SemanticFields.get(state, TransceiverFilter.RECEIVE));
        if (problem.isEmpty()) problem = ChannelLinks.problem(state);
        return problem;
    }

    @Override
    public long interpretationWorkspaceBytes(ContentSemantics context, ContentRecord record) {
        // 端口列表只读共享；投影只派生固定长度的实例域和顶层字段表。
        return maximumInterpretationBytes();
    }

    @Override
    public SemanticValue projectConnections(ContentRecord record, InstanceFacts instance) {
        return ChannelLinks.project(record.value, instance);
    }

    @Override
    public Interpretation interpret(ContentRecord record) {
        String problem = problem(record.value);
        return new Interpretation(IDENTITY, record.value, true, Collections.singletonList(new Material(IDENTITY, 0, 1)),
            Collections.emptyList(), null, null, false, problem, record.value, new int[] { 1, 2, 3 },
            Collections.emptyList(), SemanticValue.properties(), problem.isEmpty());
    }

    @Override
    public SemanticValue transform(ContentSemantics context, String identity, SemanticValue state, SpatialTransform transform) {
        if (!problem(state).isEmpty()) return state;
        return MachineControls.transform(state, transform);
    }

    @Override
    public SemanticValue fitOrientation(ContentSemantics context, String identity, SemanticValue source,
        SpatialTransform transform, SemanticValue exact) {
        if (exact == null || !problem(source).isEmpty()) {
            return null;
        }
        return MachineControls.fitUpright(source, transform, exact);
    }
}
