package club.heiqi.qz_architect.gtnh.content.etfuturum;

import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;

import club.heiqi.qz_architect.core.content.ContentRecord;
import club.heiqi.qz_architect.core.content.ContentSemantics;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.construction.ConstructionData;
import club.heiqi.qz_architect.core.space.EntityPose;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 空双座船是一个内容目标；派生座位属于宿主实现，任意乘员关系不在本合同内。 */
public final class EtFuturumBoats implements ContentSemantics.Capability {
    public static final String BOAT = "etfuturum:boat";

    public static void install() { ContentSemantics.register(BOAT, "qz:etfuturum_boat", null, new EtFuturumBoats()); }

    // 船体解释与姿态变换闭合，不调用其他语义能力。
    @Override public long interpretationWorkspaceBytes(ContentSemantics context, ContentRecord record) {
        return maximumInterpretationBytes();
    }

    @Override public ConstructionData.Interpretation interpret(ContentRecord record) throws IOException {
        SemanticValue state = SemanticFields.get(record.value, "data");
        if (state == null) state = record.value;
        state = SemanticFields.with(SemanticFields.without(state, "source"), "pose", EntityPose.fromRecord(record.value));
        String problem = SemanticFields.text(state, "semantic_gap");
        for (String key : state.propertyValues().keySet())
            if (!Arrays.asList("pose", "wood_domain", "wood_type", "passenger_seat", "semantic_gap").contains(key))
                problem = "双座船存在未解释的正式字段：" + key;
        if (!"minecraft".equals(SemanticFields.text(state, "wood_domain")) || !"oak".equals(SemanticFields.text(state, "wood_type"))
            || !SemanticValue.bool(true).equals(SemanticFields.get(state, "passenger_seat"))) problem = "双座船构型尚未声明生存安装能力";
        try { heading(SemanticFields.get(state, "pose")); }
        catch (IOException unsupported) { problem = unsupported.getMessage(); }
        return new ConstructionData.Interpretation(BOAT, state, false,
            Collections.singletonList(new ConstructionData.Material("minecraft:boat", 0, 1)), Collections.emptyList(), "", null,
            false, problem, state, new int[] { 1, 2, 3 }, Collections.emptyList(), SemanticValue.properties(), problem == null);
    }

    private static float heading(SemanticValue pose) throws IOException {
        float[] angles = EntityPose.yawPitch(pose);
        if (angles == null || angles[1] != 0) throw new IOException("车辆仅支持可精确表达的水平静止姿态");
        SemanticValue encoded = EntityPose.from(0, 0, 0, angles[0], 0);
        double[][] a = { EntityPose.right(pose), EntityPose.up(pose), EntityPose.forward(pose) }, b = { EntityPose.right(encoded), EntityPose.up(encoded), EntityPose.forward(encoded) };
        for (int axis = 0; axis < 3; axis++) for (int n = 0; n < 3; n++) if (a[axis][n] != b[axis][n]) throw new IOException("车辆仅支持可精确表达的水平静止姿态");
        return angles[0];
    }

    @Override public SemanticValue transform(ContentSemantics context, String identity, SemanticValue state, SpatialTransform transform) throws IOException {
        SemanticValue pose = SemanticFields.get(state, "pose");
        try { heading(pose); } catch (IOException unsupported) { return null; }
        double[] up = transform.direction(0, 1, 0);
        if (up[0] != 0 || up[1] != 1 || up[2] != 0) return null;
        double[] point = EntityPose.position(pose), forward = EntityPose.forward(pose);
        point = transform.point(point[0], point[1], point[2]);
        forward = transform.direction(forward[0], forward[1], forward[2]);
        float yaw = (float) Math.toDegrees(Math.atan2(-forward[0], forward[2]));
        return SemanticFields.with(state, "pose", EntityPose.from(point[0], point[1], point[2], yaw, 0));
    }
}
