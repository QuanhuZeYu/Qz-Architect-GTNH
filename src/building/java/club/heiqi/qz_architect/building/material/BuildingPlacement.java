package club.heiqi.qz_architect.building.material;

import java.io.IOException;
import java.util.List;

import club.heiqi.qz_architect.core.construction.ConstructionCapability;
import club.heiqi.qz_architect.core.construction.ConstructionData;
import club.heiqi.qz_architect.core.construction.ConstructionData.Actual;
import club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation;
import club.heiqi.qz_architect.core.construction.ConstructionData.Material;
import club.heiqi.qz_architect.core.construction.ConstructionData.Result;
import club.heiqi.qz_architect.core.construction.ConstructionData.Status;
import club.heiqi.qz_architect.core.construction.ConstructionStatus.Mode;
import club.heiqi.qz_architect.core.content.ContentRecord;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 单格建材沿用共同施工裁决。只转换生存成品，需求、预扣与物品回执共用固定宿主映射。 */
public final class BuildingPlacement implements ConstructionCapability {
    private final ConstructionCapability delegate;
    private final ForgeBlockContent content;

    private BuildingPlacement(ConstructionCapability delegate, ForgeBlockContent content) {
        this.delegate = delegate;
        this.content = content;
    }

    public static ConstructionData.Capability wrap(ConstructionData.Capability delegate, ForgeBlockContent content) {
        if (!(delegate instanceof ConstructionCapability)) {
            throw new IllegalStateException("建筑构件缺少共同施工计划");
        }
        return new BuildingPlacement((ConstructionCapability) delegate, content);
    }

    @Override
    public Result compare(ContentRecord target, Actual actual, Mode mode) {
        return plan(target, actual, mode, false).result;
    }

    @Override
    public Plan plan(ContentRecord target, Actual actual, Mode mode, boolean force) {
        return quote(delegate.plan(target, actual, mode, force), actual, mode);
    }

    @Override
    public Plan planStatic(ContentRecord target, Actual actual, Mode mode, boolean force) {
        return quote(delegate.planStatic(target, actual, mode, force), actual, mode);
    }

    private Plan quote(Plan plan, Actual actual, Mode mode) {
        Action action = plan.action;
        if (mode != Mode.SURVIVAL || (action == null && plan.result.material == null)) return plan;
        Interpretation value = actual.target.interpretation;
        if (value == null || !value.semanticComplete) return unavailable("建筑构件缺少完整目标");
        if (action != null && (action.operation != Operation.INSTALL || action.placements.size() != 1
            || !action.identity.equals(value.identity) || !action.state.equals(value.state))) {
            return unavailable("建筑构件要求单格安装计划");
        }
        try {
            List<Material> products = content.materials(value);
            if (products.isEmpty()) return unavailable("建筑构件缺少可安装的成品");
            Result result = new Result(plan.result.status, products.get(0), plan.result.reason);
            Action installation = action == null ? null
                : new Action(action.placements, action.force, products, action.returned);
            return new Plan(result, installation);
        } catch (ForgeBlockContent.HostEncodingGap gap) {
            return unavailable(gap.getMessage());
        } catch (IOException failure) {
            throw new IllegalStateException("建筑构件材料编码失败：" + value.identity, failure);
        }
    }

    private static Plan unavailable(String reason) {
        return new Plan(Result.of(Status.UNSUPPORTED, reason), null);
    }
}
