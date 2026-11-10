package club.heiqi.qz_architect.gtnh.forge.construction;

import java.io.IOException;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechResourceOperations.LocalAction;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechResourceOperations.LocalContext;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechResourceOperations.Session;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechResourceOperations.WriteBoundary;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechResourceOperations.Uncertain;
import java.util.Arrays;
import java.util.Collections;
import java.util.Objects;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.core.construction.ConstructionCapability.Action;
import club.heiqi.qz_architect.core.construction.ConstructionCapability.Plan;
import club.heiqi.qz_architect.core.construction.ConstructionCapability.Placement;
import club.heiqi.qz_architect.core.construction.ConstructionCapability.Operation;
import club.heiqi.qz_architect.core.construction.ConstructionData.Actual;
import club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation;
import club.heiqi.qz_architect.core.construction.ConstructionData.Material;
import club.heiqi.qz_architect.core.construction.ConstructionData.Result;
import club.heiqi.qz_architect.core.construction.ConstructionData.Status;
import club.heiqi.qz_architect.core.construction.ConstructionStatus.Mode;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechContracts;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechEnergyMaterials;
import club.heiqi.qz_architect.gtnh.forge.content.ForgeGregTechMachines;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** MIT；EU/steam 正差位于其它配置 wrapper 外，沿固定 Store 介质复用共同预扣与原生增量。 */
public final class GregTechEnergyConstruction {
    private GregTechEnergyConstruction() {}
    private static Plan local(Actual actual, Mode mode, boolean force, ForgeBlockContent content) {
        if (mode != Mode.SURVIVAL || actual == null || actual.target == null || actual.target.interpretation == null
            || !actual.tileEntity || actual.state == null) return null;
        Interpretation target = actual.target.interpretation;
        if (!(GregTechContracts.BASIC_MACHINE.equals(target.identity) || GregTechContracts.META_TILE.equals(target.identity))
            || !actual.identity.equals(target.identity)
            || !Objects.equals(SemanticFields.text(target.state, "machine"), SemanticFields.text(actual.state, "machine"))) return null;
        try {
            ForgeGregTechMachines.Definition definition = ForgeGregTechMachines.from(content, target.identity).definition(target.state);
            if (definition.energyStore == null || !definition.energyStore.supports(target.identity)) return null;
            boolean steam = definition.energyStore.steamPowered();
            if (club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaResources.resource(target.state, steam ? "stored_steam" : "stored_energy") == null) return null;
            long wanted = GregTechEnergyMaterials.amount(target.state, steam), held = GregTechEnergyMaterials.amount(actual.state, steam);
            if (wanted == 0 && held == 0) return null;
            if (!target.semanticComplete || !target.problem.isEmpty() || !actual.problem.isEmpty()) return unsupported("能源动作需要完整目标与现场解释");
            if (!actual.members.isEmpty() || !actual.target.members.isEmpty()) return unsupported("能源资源动作只受理已核单体原型");
            definition.energyStore.require(target.state);
            if (!Objects.equals(remainder(target.comparisonState(), steam), remainder(actual.state, steam))) return null;
            if (held > wanted) return new Plan(Result.of(Status.CONFLICT, "保留多于目标的现场能源，不抽走能源"), null);
            if (held == wanted) return new Plan(Result.of(Status.SATISFIED, "未裁剪能源余额已满足目标"), null);
            long capacity = steam ? definition.energyStore.nominalSteamCapacity() : definition.energyStore.nominalCapacity();
            if (held >= capacity) return unsupported("能源写前余额已满或 overcap，原增量拒绝且保留现场");
            Material material = GregTechEnergyMaterials.material(Math.subtractExact(wanted, held), steam);
            return new Plan(new Result(Status.NEEDED, material, "仅补齐已核原型能源正差量"),
                new Action(Operation.INSTALL, Collections.singletonList(new Placement(actual.target, actual.identity, target.state, true, actual)),
                    force, Collections.singletonList(material), Collections.emptyList()));
        } catch (IOException invalid) { return unsupported("能源能力或规范不可用：" + invalid.getMessage()); }
    }

    public static LocalAction action() { return LOCAL; }
    private static final LocalAction LOCAL = new LocalAction() {
        public java.util.Set<String> installationKeys(ForgeGregTechMachines.Definition definition) { return Collections.singleton(definition.energyStore.steamPowered() ? "stored_steam" : "stored_energy"); }
        public void preflightInstalled(ForgeGregTechMachines.Definition definition, SemanticValue target) throws IOException { definition.energyStore.require(target); }

        public void applyInstalled(TileEntity tile, SemanticValue target, ForgeGregTechMachines.Definition definition) throws IOException { GregTechEnergyConstruction.applyInstalled(tile, target, definition); }
        public Plan quote(Actual actual, Mode mode, boolean force, ForgeBlockContent content) { return local(actual, mode, force, content); }
        public java.util.List<Session> prepare(LocalContext context) throws IOException { return Collections.singletonList(session(context)); }
    };
    static Session session(LocalContext context) throws IOException {
        boolean steam = context.definition.energyStore.steamPowered();
        long delta = Math.subtractExact(GregTechEnergyMaterials.amount(context.target(), steam), GregTechEnergyMaterials.amount(context.before.comparisonState(), steam));
        return new Session() {
            public java.util.List<Material> materials() throws IOException { return Collections.singletonList(GregTechEnergyMaterials.material(delta, steam)); }
            public void preflight() throws IOException {
                if (steam) context.definition.energyStore.prepareSteam(context.tile, context.target(), delta);
                else context.definition.energyStore.prepare(context.tile, context.target(), delta);
            }
            public java.util.List<Material> write(WriteBoundary boundary) throws IOException {
                preflight(); boundary.begin();
                long delivered = steam ? context.definition.energyStore.writeSteam(context.tile, context.target(), delta)
                    : context.definition.energyStore.write(context.tile, context.target(), delta);
                if (delivered == 0) { boundary.rejected(); return Collections.emptyList(); }
                if (delivered != delta) throw new Uncertain("原生能源实际增量与预扣不符");
                return Collections.singletonList(GregTechEnergyMaterials.material(delivered, steam));
            }
        };
    }

    /** 空气中新机已付成品与整份所选能源；非空原余额不能静默抵扣共同预扣。 */
    public static void applyInstalled(TileEntity tile, SemanticValue state, ForgeGregTechMachines.Definition definition) throws IOException {
        if (definition.energyStore == null) {
            if (GregTechEnergyMaterials.amount(state) != 0 || GregTechEnergyMaterials.amount(state, true) != 0)
                throw new IOException("新机没有对应固定能源承载能力");
            return;
        }
        definition.energyStore.require(state);
        boolean steam = definition.energyStore.steamPowered();
        long amount = GregTechEnergyMaterials.amount(state, steam);
        if (amount != 0) {
            if (steam) definition.energyStore.prepareSteam(tile, state, amount);
            else definition.energyStore.prepare(tile, state, amount);
            long actualDelta = steam ? definition.energyStore.writeSteam(tile, state, amount) : definition.energyStore.write(tile, state, amount);
            if (actualDelta != amount) throw new IOException("新机原生能源实际增量不等整份预扣，安装已发生");
        }
        definition.energyStore.verifyRestored(tile, state);
        if (steam) definition.energyStore.verifySteamRestored(tile, state);
    }
    private static SemanticValue remainder(SemanticValue state, boolean steam) {
        SemanticValue resources = SemanticFields.get(state, "resources");
        return resources == null ? state : SemanticFields.with(state, "resources", SemanticFields.without(resources, steam ? "stored_steam" : "stored_energy"));
    }
    private static Plan unsupported(String reason) { return new Plan(Result.of(Status.UNSUPPORTED, reason), null); }
}
