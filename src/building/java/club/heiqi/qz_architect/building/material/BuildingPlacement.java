package club.heiqi.qz_architect.building.material;

import java.io.IOException;
import java.util.ArrayList;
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

/** 沿用共同施工裁决。按每个实际安装成员转换生存成品，需求、预扣与物品回执共用宿主映射。 */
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
        int count = value.pairing == null ? 1 : 2;
        if (action != null && (action.operation != Operation.INSTALL || action.placements.size() != count
            || !action.identity.equals(value.identity) || !action.state.equals(value.state))) {
            return unavailable("建筑构件安装成员与目标不符");
        }
        try {
            List<Material> products = content.materials(value);
            if (products.isEmpty()) return unavailable("建筑构件缺少可安装的成品");
            Result result = new Result(plan.result.status, products.get(0), plan.result.reason);
            if (action == null) return new Plan(result, null);
            if (value.pairing != null) return pair(action, value, result, products);
            return new Plan(result, new Action(action.placements, action.force, products, action.returned));
        } catch (ForgeBlockContent.HostEncodingGap gap) {
            return unavailable(gap.getMessage());
        } catch (IOException failure) {
            throw new IllegalStateException("建筑构件材料编码失败：" + value.identity, failure);
        }
    }

    private Plan pair(Action action, Interpretation main, Result result, List<Material> products) throws IOException {
        Interpretation member = action.placements.get(1).target.interpretation;
        if (!main.primary() || !main.matchesCompanion(member)) return unavailable("双格结构缺少配对成品");
        for (Placement placement : action.placements) {
            Actual site = placement.expected;
            if (!"minecraft:air".equals(site.identity) || site.tileEntity)
                return new Plan(new Result(Status.CONFLICT, result.material, "双格结构需要两处空位"), null);
        }
        List<Material> other = content.materials(member);
        if (other.isEmpty()) return unavailable("双格结构缺少从件成品");
        List<Material> all = new ArrayList<>(products);
        all.addAll(other);
        return new Plan(result, new Action(action.placements, action.force, all, action.returned));
    }

    private static Plan unavailable(String reason) {
        return new Plan(Result.of(Status.UNSUPPORTED, reason), null);
    }
}
