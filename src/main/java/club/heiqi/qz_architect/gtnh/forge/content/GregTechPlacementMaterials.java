package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.util.Collections;
import java.util.List;
import club.heiqi.qz_architect.core.construction.ConstructionCapability;
import club.heiqi.qz_architect.core.construction.ConstructionData;
import club.heiqi.qz_architect.core.construction.ConstructionData.Actual;
import club.heiqi.qz_architect.core.construction.ConstructionStatus.Mode;
import club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation;
import club.heiqi.qz_architect.core.construction.ConstructionData.Material;
import club.heiqi.qz_architect.core.construction.ConstructionData.Result;
import club.heiqi.qz_architect.core.construction.ConstructionData.Status;
import club.heiqi.qz_architect.core.content.ContentRecord;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 命名方块的需求与共同INSTALL共用固定宿主成品映射，预扣和回执使用同一完整物品键。 */
public final class GregTechPlacementMaterials implements ConstructionCapability {
    private final ConstructionCapability delegate;
    private final ForgeBlockContent content;
    private GregTechPlacementMaterials(ConstructionCapability delegate, ForgeBlockContent content) {
        this.delegate = delegate;
        this.content = content;
    }
    public static ConstructionData.Capability wrap(ConstructionData.Capability delegate, ForgeBlockContent content) {
        if (!(delegate instanceof ConstructionCapability)) throw new IllegalStateException("GT命名方块缺少共同INSTALL计划能力");
        return new GregTechPlacementMaterials((ConstructionCapability) delegate, content);
    }
    @Override public Result compare(ContentRecord target, Actual actual, Mode mode) {
        return plan(target, actual, mode, false).result;
    }
    @Override public Plan plan(ContentRecord target, Actual actual, Mode mode, boolean force) {
        return adapt(delegate.plan(target, actual, mode, force), actual);
    }
    @Override public Plan planStatic(ContentRecord target, Actual actual, Mode mode, boolean force) {
        return adapt(delegate.planStatic(target, actual, mode, force), actual);
    }
    private Plan adapt(Plan plan, Actual actual) {
        if (plan.action == null && plan.result.material == null) return plan;
        try {
            Interpretation value = actual.target.interpretation;
            if (value == null || !value.semanticComplete)
                return new Plan(Result.of(Status.UNSUPPORTED, "GT命名方块目标正式状态不完整"), null);
            List<Material> exact = content.materials(value);
            Result result = plan.result.material == null ? plan.result
                : new Result(plan.result.status, exact.isEmpty() ? null : exact.get(0), plan.result.reason);
            if (plan.action == null) return new Plan(result, null);
            Action action = plan.action;
            if (action.operation != Operation.INSTALL || action.placements.size() != 1
                || !value.identity.equals(action.identity) || !value.state.equals(action.state))
                return new Plan(Result.of(Status.UNSUPPORTED, "GT命名方块仅声明共同单格INSTALL动作"), null);
            // 创造动作沿用空预扣；生存动作把抽象材料替换为需求端已使用的真实成品。
            if (!action.materials.isEmpty() && exact.isEmpty())
                return new Plan(Result.of(Status.UNSUPPORTED, "GT命名方块没有宿主成品材料"), null);
            return new Plan(result, new Action(action.operation, action.placements, action.force,
                action.materials.isEmpty() ? Collections.emptyList() : exact, action.returned));
        } catch (ForgeBlockContent.HostEncodingGap gap) {
            return new Plan(Result.of(Status.UNSUPPORTED, gap.getMessage()), null);
        } catch (IOException failure) {
            throw new IllegalArgumentException("GT命名方块施工材料编码失败", failure);
        }
    }
}
