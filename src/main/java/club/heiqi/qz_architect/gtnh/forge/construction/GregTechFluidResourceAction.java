package club.heiqi.qz_architect.gtnh.forge.construction;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import club.heiqi.qz_architect.core.construction.ConstructionCapability.Action;
import club.heiqi.qz_architect.core.construction.ConstructionCapability.Operation;
import club.heiqi.qz_architect.core.construction.ConstructionCapability.Placement;
import club.heiqi.qz_architect.core.construction.ConstructionCapability.Plan;
import club.heiqi.qz_architect.core.construction.ConstructionData.Actual;
import club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation;
import club.heiqi.qz_architect.core.construction.ConstructionData.Material;
import club.heiqi.qz_architect.core.construction.ConstructionData.Result;
import club.heiqi.qz_architect.core.construction.ConstructionData.Status;
import club.heiqi.qz_architect.core.construction.ConstructionStatus.Mode;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechEnergyMaterials;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechFluidMaterials;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaResources;
import club.heiqi.qz_architect.gtnh.forge.content.ForgeGregTechMachines;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechFluidStore;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechResourceOperations.LocalAction;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechResourceOperations.LocalContext;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechResourceOperations.Session;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechResourceOperations.WriteBoundary;

/** 同格资源共用一次预扣、全部只读准备、原生步骤及完整回证；材料仅用于计账。 */
final class GregTechFluidResourceAction implements LocalAction {
    private final GregTechFluidStore store;
    private final String name;
    GregTechFluidResourceAction(GregTechFluidStore store, String name) { this.store = store; this.name = name; }

    @Override public Plan quote(Actual actual, Mode mode, boolean force, ForgeBlockContent content) throws IOException {
        if (mode != Mode.SURVIVAL) return null;
        Interpretation target = actual.target.interpretation;
        if (!sameMachine(actual, target)) {
            try { store.preflightInstall(target.state); }
            catch (ForgeBlockContent.HostEncodingGap boundary) { return result(Status.UNSUPPORTED, boundary.getMessage()); }
            return null;
        }
        if (!target.semanticComplete || !target.problem.isEmpty() || !actual.problem.isEmpty())
            return result(Status.UNSUPPORTED, name + "资源需要完整目标与现场");
        if (!actual.members.isEmpty() || !actual.target.members.isEmpty()) return result(Status.UNSUPPORTED, name + "资源动作只受理本格");
        boolean fluidChanged = !fluids(target.state).equals(fluids(actual.state));
        boolean energy = fluidChanged && energyChanged(target.state, actual.state);
        if (!Objects.equals(remainder(target.comparisonState(), energy), remainder(actual.state, energy))) return null;
        store.require(target.state); store.require(actual.state);
        SemanticValue held = fluids(actual.state);
        if (!preserves(held, fluids(target.state))) return result(Status.CONFLICT, name + "保留空目标、超量或不同完整流体/tag的现场");
        final List<Material> materials;
        try {
            materials = new ArrayList<>(store.materials(target.state, held));
            if (energy) {
                Plan invalid = energyMaterials(target.state, actual.state, materials);
                if (invalid != null) return invalid;
            }
        } catch (ForgeBlockContent.HostEncodingGap boundary) { return result(Status.UNSUPPORTED, boundary.getMessage()); }
        // 是否有步骤由语义决定；零量身份等步骤也持有 INSTALL，不能用材料非空作标记。
        if (!fluidChanged && !energy) return result(Status.SATISFIED, name + "所属资源已满足");
        return new Plan(Result.of(Status.NEEDED, "一次预扣同格所属资源正差并执行全部语义步骤"),
            new Action(Operation.INSTALL, Collections.singletonList(new Placement(actual.target, actual.identity, target.state, true, actual)),
                force, materials, Collections.emptyList()));
    }
    private static boolean preserves(SemanticValue held, SemanticValue wanted) throws IOException {
        for (String slot : held.propertyValues().keySet()) {
            SemanticValue before = SemanticFields.get(held, slot), after = SemanticFields.get(wanted, slot);
            if (after == null || !Arrays.equals(GregTechFluidMaterials.data(before), GregTechFluidMaterials.data(after))
                || SemanticFields.integer(after, "amount", -1) < SemanticFields.integer(before, "amount", -1)) return false;
        }
        return true;
    }
    private boolean energyChanged(SemanticValue target, SemanticValue before) throws IOException {
        ForgeGregTechMachines.Definition definition = store.definition();
        if (definition.energyStore == null) return false;
        boolean steam = definition.energyStore.steamPowered();
        return GregTechMetaResources.resource(target, steam ? "stored_steam" : "stored_energy") != null
            && GregTechEnergyMaterials.amount(target, steam) != GregTechEnergyMaterials.amount(before, steam);
    }
    private Plan energyMaterials(SemanticValue target, SemanticValue before, List<Material> materials) throws IOException {
        ForgeGregTechMachines.Definition definition = store.definition();
        definition.energyStore.require(target);
        boolean steam = definition.energyStore.steamPowered();
        long wanted = GregTechEnergyMaterials.amount(target, steam), held = GregTechEnergyMaterials.amount(before, steam);
        if (wanted < held) return result(Status.CONFLICT, "同格资源保留现场多余能源");
        long capacity = steam ? definition.energyStore.nominalSteamCapacity() : definition.energyStore.nominalCapacity();
        if (wanted > held && held >= capacity) return result(Status.UNSUPPORTED, "能源写前余额已达额定，原增量拒绝");
        if (wanted > held) materials.add(GregTechEnergyMaterials.material(Math.subtractExact(wanted, held), steam));
        return null;
    }

    @Override public List<Session> prepare(LocalContext context) throws IOException {
        List<Session> sessions = new ArrayList<>();
        GregTechFluidStore.FillSession fill = store.prepareFill(context.meta, context.target());
        sessions.add(new Session() {
            public List<Material> materials() { return fill.materials(); }
            public void preflight() throws IOException { fill.preflight(); }
            public List<Material> write(WriteBoundary boundary) throws IOException {
                // 空材料也可能有身份setter；原生步骤在共同边界后自行重核所有权。
                boundary.check(); return fill.write(() -> { try { boundary.check(); return true; } catch (IOException failure) { return false; } }, boundary);
            }
        });
        if (energyChanged(context.target(), context.before.comparisonState())) sessions.add(GregTechEnergyConstruction.session(context));
        return sessions;
    }
    private static boolean sameMachine(Actual actual, Interpretation target) {
        return actual.tileEntity && actual.state != null && actual.identity.equals(target.identity)
            && Objects.equals(SemanticFields.text(target.state, "machine"), SemanticFields.text(actual.state, "machine"));
    }
    private SemanticValue remainder(SemanticValue state, boolean energy) {
        SemanticValue resources = SemanticFields.get(state, "resources");
        if (resources == null) return state;
        resources = SemanticFields.without(resources, "fluids");
        if (energy) resources = SemanticFields.without(resources, store.definition().energyStore.steamPowered() ? "stored_steam" : "stored_energy");
        return resources.propertyValues().isEmpty() ? SemanticFields.without(state, "resources") : SemanticFields.with(state, "resources", resources);
    }
    static SemanticValue fluids(SemanticValue state) {
        SemanticValue value = GregTechMetaResources.resource(state, "fluids");
        return value == null ? SemanticValue.properties() : value;
    }
    private static Plan result(Status status, String reason) { return new Plan(Result.of(status, reason), null); }
}
