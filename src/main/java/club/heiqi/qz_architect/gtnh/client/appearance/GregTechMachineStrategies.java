package club.heiqi.qz_architect.gtnh.client.appearance;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Function;
import java.util.function.IntFunction;
import java.util.function.Predicate;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import club.heiqi.qz_architect.client.appearance.AppearanceMesh;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechAlignmentProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaState;
import club.heiqi.qz_architect.gtnh.forge.content.ForgeGregTechMachines;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 客户端生命周期装载的固定贡献表。族拥有 matches 与准备；表只负责认领和优先级。
 * 专用策略优先于 fallback；同优先级重复认领是显式缺口，不以登记先后静默遮盖。
 * 仅首次遇到固定 Definition/合同组合扫描贡献；资源重载不重新扫描业务资格。
 */
@SideOnly(Side.CLIENT)
final class GregTechMachineStrategies {
    private enum Scope { BASIC, META, BOTH }
    private final GregTechStandardControllerTextures controllers = new GregTechStandardControllerTextures();
    private final Strategy[] contributions = {
        geometry("IceCream", Scope.BOTH, false, GregTechDynamicMachineTextures::matchesIceCream,
            i -> GregTechDynamicMachineTextures.prepareIceCream(i.definition, i.state)),
        dedicated("OwnerDetector", Scope.META, true, GregTechOwnerDetectorTextures::matches, i -> GregTechOwnerDetectorTextures.prepare(i.definition, i.state, i.color)),
        dedicated("Buck", Scope.META, true, GregTechBuckTextures::matches, i -> GregTechBuckTextures.prepare(i.definition, i.state, i.color, i.direction("facing"))),
        dedicated("Diode", Scope.META, true, GregTechDiodeTextures::matches, i -> GregTechDiodeTextures.prepare(i.definition, i.color, i.direction("facing"))),
        dedicated("BasicGenerator", Scope.META, true, GregTechBasicGeneratorTextures::matches, i -> GregTechBasicGeneratorTextures.prepare(i.definition, i.color, i.direction("facing"))),
        dedicated("ModificationTable", Scope.META, true, GregTechModificationTableTextures::matches, i -> GregTechModificationTableTextures.prepare(i.definition, i.color)),
        dedicated("Charging", Scope.META, true, GregTechChargingTextures::matches, i -> GregTechChargingTextures.prepare(i.definition, i.state, i.color, i.direction("facing"), i.content)),
        dedicated("ZeroSlotMachine", Scope.META, true, GregTechZeroSlotMachineTextures::matches, i -> GregTechZeroSlotMachineTextures.prepare(i.definition, i.state, i.color)),
        dedicated("WirelessCharger", Scope.META, true, GregTechWirelessChargerTextures::matches, i -> GregTechWirelessChargerTextures.prepare(i.definition, i.state, i.color, i.direction("facing"))),
        dedicated("Jukebox", Scope.BOTH, true, GregTechJukeboxTextures::matches, i -> GregTechJukeboxTextures.prepare(i.definition, i.color, i.direction("facing"))),
        dedicated("LongDistance", Scope.META, true, GregTechLongDistanceAppearance::matches, i -> GregTechLongDistanceAppearance.prepare(i.definition, i.color, i.direction("facing"))),
        dedicated("EnergyMode", Scope.META, true, GregTechEnergyModeTextures::matches, i -> GregTechEnergyModeTextures.prepare(i.definition, i.state, i.color, i.direction("facing"))),
        dedicated("Buffer", Scope.META, true, GregTechBufferTextures::matches, i -> GregTechBufferTextures.prepare(i.definition, i.color, i.direction("facing"))),
        dedicated("Storage", Scope.META, true, GregTechStorageTextures::matches, i -> GregTechStorageTextures.prepare(i.definition, i.color, i.direction("facing"))),
        dedicated("Vacuum", Scope.META, true, GregTechVacuumTextures::matches, i -> GregTechVacuumTextures.prepare(i.definition, i.state)),
        dedicated("LineOfSight", Scope.META, false, GregTechDynamicMachineTextures::matchesLineOfSight, i -> GregTechDynamicMachineTextures.prepareLineOfSight(i.definition, i.state, i.color, i.content)),
        dedicated("DroneCentre", Scope.META, true, GregTechDroneCentreTextures::matches, i -> GregTechDroneCentreTextures.prepare(i.definition, i.state)),
        dedicated("StandardController", Scope.META, true, controllers::matches,
            i -> controllers.prepare(i.definition, i.state)),
        dedicated("Maintenance", Scope.META, true, GregTechMaintenanceTextures::matches, i -> GregTechMaintenanceTextures.prepare(i.definition, i.state, i.color, -1, i.content)),
        dedicated("Coke", Scope.META, true, GregTechCokeTextures::matches, i -> GregTechCokeTextures.prepare(i.definition, i.state, i.color)),
        dedicated("Locker", Scope.META, false, GregTechLockerTextures::matches, i -> GregTechLockerTextures.prepare(i.definition, i.state, i.color, i.direction("facing"), i.content)),
        dedicated("GtppBus", Scope.META, false, GregTechGtppBusTextures::matches, i -> GregTechGtppBusTextures.prepare(i.definition, i.state, i.color, i.direction("facing"), i.content)),
        dedicated("TurbineHousing", Scope.META, false, GregTechTurbineHousingTextures::matches, i -> GregTechTurbineHousingTextures.prepare(i.definition, i.state, i.color, i.direction("facing"), i.content)),
        dedicated("RotorAssembly", Scope.META, false, GregTechRotorAssemblyTextures::matches, i -> GregTechRotorAssemblyTextures.prepare(i.definition, i.state, i.color, i.direction("facing"), i.content)),
        dedicated("TieredTank", Scope.META, false, GregTechTieredTankTextures::matches, i -> GregTechTieredTankTextures.prepare(i.definition, i.state, i.color, i.direction("facing"), i.content)),
        dedicated("DataEndpoint", Scope.META, false, GregTechDataEndpointTextures::matches, i -> GregTechDataEndpointTextures.prepare(i.definition, i.state, i.color, i.direction("facing"), i.content)),
        dedicated("AirIntake", Scope.META, false, GregTechAirIntakeTextures::matches, i -> GregTechAirIntakeTextures.prepare(i.definition, i.state, i.color, i.direction("facing"), i.content)),
        dedicated("NonConsumable", Scope.META, false, GregTechNonConsumableTextures::matches, i -> GregTechNonConsumableTextures.prepare(i.definition, i.state, i.color, i.direction("facing"), i.content)),
        dedicated("Rack", Scope.META, false, GregTechRackTextures::matches, i -> GregTechRackTextures.prepare(i.definition, i.state, i.color, i.direction("facing"), i.content)),
        dedicated("ObjectHolder", Scope.META, false, GregTechObjectHolderTextures::matches, i -> GregTechObjectHolderTextures.prepare(i.definition, i.state, i.color, i.direction("facing"), i.content)),
        dedicated("Uncertainty", Scope.META, false, GregTechUncertaintyTextures::matches, i -> GregTechUncertaintyTextures.prepare(i.definition, i.state, i.color, i.direction("facing"), i.content)),
        dedicated("BrickedBlastFurnace", Scope.META, false, GregTechBrickedBlastFurnaceTextures::matches, i -> GregTechBrickedBlastFurnaceTextures.prepare(i.definition, i.state, i.color, i.direction("facing"), i.content)),
        dedicated("CraftingInput", Scope.META, false, GregTechCraftingInputTextures::matches, i -> GregTechCraftingInputTextures.prepare(i.definition, i.state, i.color, i.direction("facing"), i.content)),
        dedicated("EnergyHatch", Scope.META, false, GregTechEnergyHatchTextures::matches, i -> GregTechEnergyHatchTextures.prepare(i.definition, i.state, i.color, i.direction("facing"), i.content)),
        dedicated("DroneDownlink", Scope.META, false, GregTechDroneDownlinkTextures::matches, i -> GregTechDroneDownlinkTextures.prepare(i.definition, i.state, i.color, i.direction("facing"), i.content)),
        dedicated("MEInput", Scope.META, false, GregTechMEInputTextures::matches, i -> GregTechMEInputTextures.prepare(i.definition, i.state, i.color, i.direction("facing"), i.content)),
        dedicated("MEOutput", Scope.META, false, GregTechMEOutputTextures::matches, i -> GregTechMEOutputTextures.prepare(i.definition, i.state, i.color, i.direction("facing"), i.content)),
        dedicated("DataAccess", Scope.META, false, GregTechDataAccessTextures::matches, i -> GregTechDataAccessTextures.prepare(i.definition, i.state, i.color, i.direction("facing"), i.content)),
        dedicated("PatternProvider", Scope.META, false, GregTechPatternProviderTextures::matches, i -> GregTechPatternProviderTextures.prepare(i.definition, i.state, i.color, i.direction("facing"), i.content)),
        dedicated("StandardItemInput", Scope.META, false, GregTechStandardHatchTextures::matchesItemInput, i -> GregTechStandardHatchTextures.prepareItemInput(i.definition, i.state, i.color, i.direction("facing"), i.content)),
        dedicated("StandardFluidInput", Scope.META, false, GregTechStandardHatchTextures::matchesFluidInput, i -> GregTechStandardHatchTextures.prepareFluidInput(i.definition, i.state, i.color, i.direction("facing"), i.content)),
        dedicated("StandardItemOutput", Scope.META, false, GregTechStandardHatchTextures::matchesItemOutput, i -> GregTechStandardHatchTextures.prepareItemOutput(i.definition, i.state, i.color, i.direction("facing"), i.content)),
        dedicated("StandardFluidOutput", Scope.META, false, GregTechStandardHatchTextures::matchesFluidOutput, i -> GregTechStandardHatchTextures.prepareFluidOutput(i.definition, i.state, i.color, i.direction("facing"), i.content)),
        dedicated("CompressedHatch", Scope.META, false, GregTechCompressedHatchTextures::matches, i -> GregTechCompressedHatchTextures.prepare(i.definition, i.state, i.color, i.direction("facing"), i.content)),
        dedicated("MultiInput", Scope.META, false, GregTechMultiInputTextures::matches, i -> GregTechMultiInputTextures.prepare(i.definition, i.state, i.color, i.direction("facing"), i.content)),
        dedicated("VoidHatch", Scope.META, false, GregTechVoidHatchTextures::matches, i -> GregTechVoidHatchTextures.prepare(i.definition, i.state, i.color, i.direction("facing"), i.content)),
        dedicated("LockedFluidHatch", Scope.META, false, GregTechLockedFluidHatchTextures::matches, i -> GregTechLockedFluidHatchTextures.prepare(i.definition, i.state, i.color, i.direction("facing"), i.content)),
        dedicated("Muffler", Scope.META, false, GregTechMufflerTextures::matches, i -> GregTechMufflerTextures.prepare(i.definition, i.state, i.color, i.direction("facing"), i.content)),
        dedicated("Lens", Scope.META, false, GregTechLensTextures::matches, i -> GregTechLensTextures.prepare(i.definition, i.state, i.color, i.direction("facing"), i.content)),
        dedicated("ChiselBus", Scope.META, false, GregTechChiselBusTextures::matches, i -> GregTechChiselBusTextures.prepare(i.definition, i.state, i.color, i.direction("facing"), i.content)),
        dedicated("Solidifier", Scope.META, false, GregTechSolidifierTextures::matches, i -> GregTechSolidifierTextures.prepare(i.definition, i.state, i.color, i.direction("facing"), i.content)),
        dedicated("AdvancedMuffler", Scope.META, false, GregTechAdvancedMufflerTextures::matches, i -> GregTechAdvancedMufflerTextures.prepare(i.definition, i.state, i.color, i.direction("facing"), i.content)),
        dedicated("Extrusion", Scope.META, false, GregTechExtrusionTextures::matches, i -> GregTechExtrusionTextures.prepare(i.definition, i.state, i.color, i.direction("facing"), i.content)),
        dedicated("HeatSensor", Scope.META, false, GregTechSensorHatchTextures.Heat::matches, i -> GregTechSensorHatchTextures.Heat.prepare(i.definition, i.state, i.color, i.direction("facing"), i.content)),
        dedicated("PHSensor", Scope.META, false, GregTechSensorHatchTextures.PH::matches, i -> GregTechSensorHatchTextures.PH.prepare(i.definition, i.state, i.color, i.direction("facing"), i.content)),
        dedicated("ToxicSensor", Scope.META, false, GregTechSensorHatchTextures.Toxic::matches, i -> GregTechSensorHatchTextures.Toxic.prepare(i.definition, i.state, i.color, i.direction("facing"), i.content)),
        dedicated("NeutronSensor", Scope.META, false, GregTechSensorHatchTextures.Neutron::matches, i -> GregTechSensorHatchTextures.Neutron.prepare(i.definition, i.state, i.color, i.direction("facing"), i.content)),
        dedicated("ElectrodeDetector", Scope.META, false, GregTechElectrodeDetectorTextures::matches, i -> GregTechElectrodeDetectorTextures.prepare(i.definition, i.state, i.color, i.direction("facing"), i.content)),
        dedicated("Magnet", Scope.META, false, GregTechMagnetTextures::matches, i -> GregTechMagnetTextures.prepare(i.definition, i.state, i.color, i.direction("facing"), i.content)),
        dedicated("PollutionDetector", Scope.META, false, GregTechPollutionDetectorTextures::matches, i -> GregTechPollutionDetectorTextures.prepare(i.definition, i.state, i.color, i.direction("facing"), i.content)),
        dedicated("Electrode", Scope.META, false, GregTechElectrodeTextures::matches, i -> GregTechElectrodeTextures.prepare(i.definition, i.state, i.color, i.direction("facing"), i.content)),
        dedicated("BlackHoleUtility", Scope.META, false, GregTechBlackHoleUtilityTextures::matches, i -> GregTechBlackHoleUtilityTextures.prepare(i.definition, i.state, i.color, i.direction("facing"), i.content)),
        fallback("BasicMachine", Scope.BASIC, GregTechBasicMachineTextures::prepare)
    };
    private final Map<ForgeGregTechMachines.Definition, Strategy[]> selections = new WeakHashMap<>();

    Prepared prepare(ForgeGregTechMachines.Definition definition,
        boolean basic, SemanticValue state, int color, ForgeBlockContent content) {
        Strategy strategy = select(definition, basic);
        if (!strategy.ownsAlignment && GregTechMetaProfiles.values(state, GregTechAlignmentProfile.ID) != null)
            throw gap("控制器forward/up/mirrored尚缺所属自有材质编码：" + strategy.name);
        GregTechMachineResources.Token token = GregTechMachineResources.token();
        Prepared prepared = strategy.prepare.apply(new Input(definition, state, color, content));
        token.requireCurrent(GregTechMachineStrategies::gap);
        prepared.requireCurrent();
        return prepared;
    }

    private synchronized Strategy select(ForgeGregTechMachines.Definition definition, boolean basic) {
        Strategy[] fixed = selections.computeIfAbsent(definition, ignored -> new Strategy[2]);
        int slot = basic ? 0 : 1;
        if (fixed[slot] != null) return fixed[slot];
        Strategy selected = null;
        for (Strategy candidate : contributions) {
            if (candidate.scope != Scope.BOTH && candidate.scope != (basic ? Scope.BASIC : Scope.META)
                || !candidate.matches.test(definition)) continue;
            if (selected == null || candidate.priority < selected.priority) selected = candidate;
            else if (candidate.priority == selected.priority)
                throw gap("外观策略重复认领：" + selected.name + " / " + candidate.name);
        }
        if (selected == null) throw gap("固定能力缺少机器外观策略");
        fixed[slot] = selected;
        return selected;
    }
    private static Strategy dedicated(String name, Scope scope, boolean ownsAlignment,
        Predicate<ForgeGregTechMachines.Definition> matches,
        Function<Input, IntFunction<List<GregTechMachineTextures.Layer>>> prepare) {
        return new Strategy(name, scope, 0, ownsAlignment, matches, input -> cube(prepare.apply(input)));
    }
    private static Strategy geometry(String name, Scope scope, boolean ownsAlignment,
        Predicate<ForgeGregTechMachines.Definition> matches, Function<Input, Geometry> prepare) {
        return new Strategy(name, scope, 0, ownsAlignment, matches,
            input -> new Prepared(side -> Collections.emptyList(), prepare.apply(input)));
    }
    private static Prepared cube(IntFunction<List<GregTechMachineTextures.Layer>> faces) {
        return new Prepared(faces, null);
    }
    private static Strategy fallback(String name, Scope scope,
        Function<Input, IntFunction<List<GregTechMachineTextures.Layer>>> prepare) {
        return new Strategy(name, scope, 1, false, definition -> !definition.pipe,
            input -> cube(prepare.apply(input)));
    }
    private static final class Strategy {
        final String name;
        final Scope scope;
        final int priority;
        final boolean ownsAlignment;
        final Predicate<ForgeGregTechMachines.Definition> matches;
        final Function<Input, Prepared> prepare;
        Strategy(String name, Scope scope, int priority, boolean ownsAlignment,
            Predicate<ForgeGregTechMachines.Definition> matches,
            Function<Input, Prepared> prepare) {
            this.name = name;
            this.scope = scope;
            this.priority = priority;
            this.ownsAlignment = ownsAlignment;
            this.matches = matches;
            this.prepare = prepare;
        }
    }
    /** 族内几何与六侧材质共同参与共享预算；资源版本由同一准备结果守卫。 */
    interface Geometry {
        int faceCount();
        void append(AppearanceMesh.Builder output);
        void requireCurrent();
    }
    static final class Prepared {
        private final GregTechMachineResources.Token resources;
        private final IntFunction<List<GregTechMachineTextures.Layer>> faces;
        private final Geometry geometry;

        private Prepared(IntFunction<List<GregTechMachineTextures.Layer>> faces, Geometry geometry) {
            this.resources = GregTechMachineResources.token();
            this.faces = GregTechResourceModels.faces(resources.revision, GregTechMachineStrategies::gap, faces);
            this.geometry = geometry;
        }

        List<GregTechMachineTextures.Layer> layers(int side) {
            requireCurrent();
            List<GregTechMachineTextures.Layer> layers = faces.apply(side);
            requireCurrent();
            return layers;
        }

        int geometryFaces() {
            requireCurrent();
            return geometry == null ? 0 : geometry.faceCount();
        }

        void appendGeometry(AppearanceMesh.Builder output) {
            requireCurrent();
            if (geometry != null) geometry.append(output);
            requireCurrent();
        }

        void requireCurrent() {
            resources.requireCurrent(GregTechMachineStrategies::gap);
            if (geometry != null) geometry.requireCurrent();
        }
    }
    static final class Input {
        final ForgeGregTechMachines.Definition definition;
        final SemanticValue state;
        final int color;
        final ForgeBlockContent content;
        Input(ForgeGregTechMachines.Definition definition, SemanticValue state, int color, ForgeBlockContent content) {
            this.definition = definition;
            this.state = state;
            this.color = color;
            this.content = content;
        }
        int direction(String field) {
            int side = GregTechMetaState.SIDES.indexOf(SemanticFields.text(state, field));
            if (side < 0) throw gap("缺少明确正式方向：" + field);
            return side;
        }
    }
    private static VanillaBlockAppearance.Unavailable gap(String reason) {
        return new VanillaBlockAppearance.Unavailable("GT机器外观：" + reason);
    }
}
