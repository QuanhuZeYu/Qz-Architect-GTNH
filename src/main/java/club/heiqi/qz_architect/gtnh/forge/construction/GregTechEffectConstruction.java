package club.heiqi.qz_architect.gtnh.forge.construction;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import club.heiqi.qz_architect.core.construction.ConstructionCapability;
import club.heiqi.qz_architect.core.construction.ConstructionData.Actual;
import club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation;
import club.heiqi.qz_architect.core.construction.ConstructionData.Material;
import club.heiqi.qz_architect.core.construction.ConstructionData.Result;
import club.heiqi.qz_architect.core.construction.ConstructionData.Status;
import club.heiqi.qz_architect.core.construction.ConstructionStatus.Mode;
import club.heiqi.qz_architect.core.content.ContentRecord;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechEffectSemantics;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechEffectState;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechEffectContent;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 生存安装实际激光板；运行显示由控制器管理。创造沿正式状态复原。 */
public final class GregTechEffectConstruction implements ConstructionCapability {
    private final ConstructionCapability delegate;
    private final ForgeBlockContent content;
    private final GregTechEffectContent adapter;
    public GregTechEffectConstruction(ConstructionCapability delegate, ForgeBlockContent content, GregTechEffectContent adapter) {
        this.delegate = delegate; this.content = content; this.adapter = adapter;
    }
    public Result compare(ContentRecord target, Actual actual, Mode mode) { return plan(target, actual, mode, false).result; }
    public Plan plan(ContentRecord target, Actual actual, Mode mode, boolean force) { return evaluate(target, actual, mode, force, false); }
    public Plan planStatic(ContentRecord target, Actual actual, Mode mode, boolean force) { return evaluate(target, actual, mode, force, true); }
    private static Plan unsupported(String reason) { return new Plan(Result.of(Status.UNSUPPORTED, reason), null); }
    private Plan evaluate(ContentRecord target, Actual actual, Mode mode, boolean force, boolean planning) {
        Interpretation wanted = actual.target.interpretation;
        if (wanted == null) return unsupported("GT特效施工缺少共同正式解释");
        if (!wanted.semanticComplete || !wanted.problem.isEmpty()) return unsupported(wanted.problem);
        if (!actual.problem.isEmpty()) return unsupported(actual.problem);
        boolean plate = GregTechEffectSemantics.plate(wanted.identity);
        if (mode == Mode.SURVIVAL) {
            boolean observed = wanted.identity.equals(actual.identity) && actual.tileEntity && actual.state != null
                && GregTechEffectSemantics.problem(wanted.identity, actual.state).isEmpty();
            boolean matched = observed && wanted.comparisonState().equals(actual.state);
            if (matched) return new Plan(Result.of(Status.SATISFIED, "GT特效完整正式状态已在场"), null);
            if (!plate) return unsupported("GT纯显示块由所属控制器生成；当前缺少控制器生成该目标显示的生存动作");
            if (!defaultPlate(wanted.state)) return unsupported("Laser_Plate材料可生存安装；目标含控制器派生光束或非默认姿态，当前缺少分离该显示职责的生存安装动作");
        }
        Plan plan = planning ? delegate.planStatic(target, actual, mode, force) : delegate.plan(target, actual, mode, force);
        if (mode == Mode.CREATIVE && plan.result.status != Status.SATISFIED) {
            String problem = adapter.nativeProblem(wanted.state);
            if (!problem.isEmpty()) return unsupported(problem);
        }
        if (plan.action == null) return plan;
        try {
            List<Material> materials = mode == Mode.SURVIVAL ? content.materials(wanted) : Collections.emptyList();
            List<Placement> placements = new ArrayList<>();
            for (Placement placement : plan.action.placements) placements.add(new Placement(placement.target, placement.identity,
                placement.state, placement.tileEntity, placement.expected));
            Material first = materials.isEmpty() ? null : materials.get(0);
            return new Plan(new Result(plan.result.status, first, mode == Mode.SURVIVAL && plate
                ? "安装Laser_Plate实际板材；运行光束由工业激光控制器生成" : plan.result.reason),
                new Action(plan.action.operation, placements, plan.action.force, materials, plan.action.returned));
        } catch (IOException gap) { return unsupported(gap.getMessage()); }
    }
    private static boolean defaultPlate(SemanticValue state) {
        SemanticValue expected = installedPlate();
        for (String field : GregTechEffectSemantics.fields(GregTechEffectSemantics.LASER).keySet())
            if (!java.util.Objects.equals(SemanticFields.get(state, field), SemanticFields.get(expected, field))) return false;
        return true;
    }
    /** 板材自身不携带配方进度、光束开启状态或控制器运行配置。 */
    public static SemanticValue installedPlate() {
        SemanticValue state = GregTechEffectState.empty(GregTechEffectSemantics.LASER);
        for (GregTechEffectState.Field field : GregTechEffectState.fields(GregTechEffectSemantics.LASER)) {
            SemanticValue value = field.type == SemanticValue.Type.BOOLEAN ? SemanticValue.bool(false)
                : field.type == SemanticValue.Type.FLOAT ? SemanticValue.floatBits(0) : SemanticValue.doubleBits(0);
            state = SemanticFields.with(state, field.name, value);
        }
        return SemanticFields.with(state, "semantic_complete", SemanticValue.bool(true));
    }
}
