package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import club.heiqi.qz_architect.core.content.ContentRegistry;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 配置profile只依赖核心；稳定命名负载直接表达配置，不使用原生位域。 */
public final class GregTechMetaProfiles {
    public static final String CIRCUIT = "gregtech:configuration_circuit", INPUT_BUS = "gregtech:input_bus";
    public interface Profile {
        /** 所属历史形状的有界、幂等归一；坏数据保原值，由validate反馈。 */
        default SemanticValue normalizeValue(SemanticValue value) { return value; }
        String validate(SemanticValue values);
        /** 已有正式主体身份约束等级、布局等所属配置域；默认沿独立值合同。 */
        default String validate(SemanticValue values, SemanticValue state) { return validate(values); }
        SemanticValue transform(SemanticValue values, SpatialTransform transform);
        /** 局部旋转依赖共同front时，仍由所属profile消费同一原状态。 */
        default SemanticValue transform(SemanticValue values, SpatialTransform transform, SemanticValue state) { return transform(values, transform); }
        /** 本profile消费的原生配置根；来源捕获只投影这些有界事实。 */
        Set<String> sourceFields();
        /** 完整调用额外工作区上界，含保留输出；-1表示旧扩展未报价，沿 Core 全局保守额度。 */
        default long maximumInterpretationBytes() { return -1; }
        /** 同一固定profile声明其成品资源；旧配置默认不拥有资源。 */
        default Set<String> resourceKeys() { return Collections.emptySet(); }
        /** 资源所属原根与配置根分离；缺席目标时普通配置须保留现场原根。 */
        default Set<String> resourceSourceFields() { return Collections.emptySet(); }
        /** owner 决定该资源是否属于本次初装；默认是真实配置附件，不随普通存量开关变化。 */
        default boolean initialResource(String key, club.heiqi.qz_architect.core.construction.ConstructionConfig.InitialContents contents) { return true; }
        /** 滤芯等配置实物仍沿 Host 库存收费，独立于普通初装库存。 */
        default boolean configurationInventory() { return false; }
        default String resourceProblem(SemanticValue resources) { return ""; }
        default java.util.List<club.heiqi.qz_architect.core.construction.ConstructionData.Material> resourceMaterials(SemanticValue resources) { return Collections.emptyList(); }
    }
    private static final ContentRegistry<Profile> REGISTRY = new ContentRegistry<>("gregtech:configuration_semantics");
    private static final ContentRegistry<Profile> DEFAULTS;
    private static volatile Set<String> PROFILE_NAMES = new LinkedHashSet<>();
    static {
        builtin(GregTechVoidProfile.ID, GregTechVoidProfile.INSTANCE);
        builtin(GregTechDiodeProfile.ID, GregTechDiodeProfile.INSTANCE);
        builtin(GregTechHiAmpProfile.ID, GregTechHiAmpProfile.INSTANCE);
        builtin(GregTechBuckProfile.ID, GregTechBuckProfile.INSTANCE);
        builtin(GregTechOwnerDetectorProfile.ID, GregTechOwnerDetectorProfile.INSTANCE);
        builtin(CIRCUIT, new Circuit());
        builtin(INPUT_BUS, new InputBus());
        builtin(GregTechAlignmentProfile.ID, new GregTechAlignmentProfile());
        builtin(GregTechMultiblockProfile.ID, new GregTechMultiblockProfile());
        builtin(GregTechMachineModeProfile.ID, GregTechMachineModeProfile.INSTANCE);
        builtin(GregTechControllerAnimationProfile.ID, GregTechControllerAnimationProfile.INSTANCE);
        builtin(GregTechTurbineFittingProfile.ID, GregTechTurbineFittingProfile.INSTANCE);
        builtin(GregTechNanoModuleProfile.ID, GregTechNanoModuleProfile.INSTANCE);
        builtin(GregTechModernTurbineResourceProfile.ID, GregTechModernTurbineResourceProfile.INSTANCE);
        builtin(GregTechOreFactoryProfile.ID, GregTechOreFactoryProfile.INSTANCE);
        builtin(GregTechNeutralizationProfile.ID, GregTechNeutralizationProfile.INSTANCE);
        builtin(GregTechNeutralizationResources.ID, GregTechNeutralizationResources.INSTANCE);
        builtin(GregTechWormholeProfile.ID, GregTechWormholeProfile.INSTANCE);
        builtin(GregTechWormholeProfile.Network.ID, GregTechWormholeProfile.Network.INSTANCE);
        builtin(GregTechWormholeResourceProfile.ID, GregTechWormholeResourceProfile.INSTANCE);
        builtin(GregTechExoFoundryProfile.ID, GregTechExoFoundryProfile.INSTANCE);
        builtin(GregTechExoFoundryProfile.Processing.ID, GregTechExoFoundryProfile.Processing.INSTANCE);
        builtin(GregTechMolecularAssemblerProfile.ID, GregTechMolecularAssemblerProfile.INSTANCE);
        builtin(GregTechMolecularAssemblerProfile.Network.ID, GregTechMolecularAssemblerProfile.Network.INSTANCE);
        builtin(GregTechMolecularAssemblerProfile.Resources.ID, GregTechMolecularAssemblerProfile.Resources.INSTANCE);
        builtin(GregTechBaseFacingProfile.ID, GregTechBaseFacingProfile.INSTANCE);
        builtin(GregTechColliderModeProfile.ID, GregTechColliderModeProfile.INSTANCE);
        builtin(GregTechBeamControllerProfile.ID, GregTechBeamControllerProfile.INSTANCE);
        builtin(GregTechBeamResourceProfile.ID, GregTechBeamResourceProfile.INSTANCE);
        builtin(GregTechNanoComplexProfile.ID, GregTechNanoComplexProfile.INSTANCE);
        builtin(GregTechNanoComplexProfile.Resources.ID, GregTechNanoComplexProfile.Resources.INSTANCE);
        builtin(GregTechNanoBoardProcessorProfile.ID, GregTechNanoBoardProcessorProfile.INSTANCE);
        builtin(GregTechNanoBoardProcessorProfile.Resources.ID, GregTechNanoBoardProcessorProfile.Resources.INSTANCE);
        builtin(GregTechPCBConfigurationProfile.ID, GregTechPCBConfigurationProfile.INSTANCE);
        builtin(GregTechFlotationMaterialLockProfile.ID, GregTechFlotationMaterialLockProfile.INSTANCE);
        builtin(GregTechHIPCompressorResources.ID, GregTechHIPCompressorResources.INSTANCE);
        builtin(GregTechBlackHoleCompressorProfile.ID, GregTechBlackHoleCompressorProfile.INSTANCE);
        builtin(GregTechBlackHoleCompressorResources.ID, GregTechBlackHoleCompressorResources.INSTANCE);
        builtin(GregTechPlasmaForgeProfile.ID, GregTechPlasmaForgeProfile.INSTANCE);
        builtin(GregTechPlasmaForgeResources.ID, GregTechPlasmaForgeResources.INSTANCE);
        builtin(GregTechTtFuelControllerProfile.ID, GregTechTtFuelControllerProfile.INSTANCE);
        builtin(GregTechTtFuelResourceProfile.ID, GregTechTtFuelResourceProfile.INSTANCE);
        builtin(GregTechPowerSubstationProfile.ID, GregTechPowerSubstationProfile.INSTANCE);
        builtin(GregTechSpinmatronProfile.ID, GregTechSpinmatronProfile.INSTANCE);
        builtin(GregTechSpinmatronResources.ID, GregTechSpinmatronResources.INSTANCE);
        builtin(GregTechDecayModeProfile.ID, GregTechDecayModeProfile.INSTANCE);
        builtin(GregTechDecayWarehouseResourceProfile.ID, GregTechDecayWarehouseResourceProfile.INSTANCE);
        builtin(GregTechQuantumForceProfile.ID, GregTechQuantumForceProfile.INSTANCE);
        builtin(GregTechQuantumForceProfile.Resources.ID, GregTechQuantumForceProfile.Resources.INSTANCE);
        builtin(GregTechPurificationProfile.ID, GregTechPurificationProfile.INSTANCE);
        builtin(GregTechPurificationResources.ID, GregTechPurificationResources.INSTANCE);
        builtin(GregTechPlasmaMixerProfile.ID, GregTechPlasmaMixerProfile.INSTANCE);
        builtin(GregTechNanoSplitterProfile.ID, GregTechNanoSplitterProfile.INSTANCE);
        builtin(GregTechResearchAspectProfile.ID, GregTechResearchAspectProfile.INSTANCE);
        builtin(GregTechAirFilterProfile.ID, GregTechAirFilterProfile.INSTANCE);
        builtin(GregTechAirFilterResources.ID, GregTechAirFilterResources.INSTANCE);
        builtin(GregTechRocketFuelProfile.ID, GregTechRocketFuelProfile.INSTANCE);
        builtin(GregTechDrillerProfile.ID, GregTechDrillerProfile.INSTANCE);
        builtin(GregTechSteamStructureProfile.ID, GregTechSteamStructureProfile.INSTANCE);
        builtin(GregTechControllerBoostProfile.ID, GregTechControllerBoostProfile.INSTANCE);
        builtin(GregTechLongDistanceProfile.ID, GregTechLongDistanceProfile.INSTANCE);
        builtin(GregTechHeatSensorProfile.ID, GregTechHeatSensorProfile.INSTANCE);
        builtin(GregTechPHSensorProfile.ID, GregTechPHSensorProfile.INSTANCE);
        builtin(GregTechToxicSensorProfile.ID, GregTechToxicSensorProfile.INSTANCE);
        builtin(GregTechNeutronSensorProfile.ID, GregTechNeutronSensorProfile.INSTANCE);
        builtin(GregTechMEInputProfile.ITEM_ID, GregTechMEInputProfile.ITEM);
        builtin(GregTechMEInputProfile.FLUID_ID, GregTechMEInputProfile.FLUID);
        builtin(GregTechMEOutputProfile.ITEM_ID, GregTechMEOutputProfile.ITEM);
        builtin(GregTechMEOutputProfile.FLUID_ID, GregTechMEOutputProfile.FLUID);
        builtin(GregTechDataAccessProfile.ID, GregTechDataAccessProfile.INSTANCE);
        builtin(GregTechDataEndpointProfile.ID, GregTechDataEndpointProfile.INSTANCE);
        builtin(GregTechMaintenanceProfile.ID, GregTechMaintenanceProfile.INSTANCE);
        builtin(GregTechPatternProviderProfile.ID, GregTechPatternProviderProfile.INSTANCE);
        builtin(GregTechHatchProfiles.APPEARANCE_ID, GregTechHatchProfiles.APPEARANCE);
        builtin(GregTechHatchProfiles.FLUID_OUTPUT_ID, GregTechHatchProfiles.FLUID_OUTPUT);
        builtin(GregTechHatchProfiles.ITEM_OUTPUT_ID, GregTechHatchProfiles.ITEM_OUTPUT);
        builtin(GregTechHatchProfiles.FLUID_INPUT_ID, GregTechHatchProfiles.FLUID_INPUT);
        builtin(GregTechBufferProfile.ID, GregTechBufferProfile.INSTANCE);
        builtin(GregTechDistributorProfile.ID, GregTechDistributorProfile.INSTANCE);
        builtin(GregTechRegulatorProfile.ID, GregTechRegulatorProfile.INSTANCE);
        builtin(GregTechCompressedInputProfile.ID, GregTechCompressedInputProfile.INSTANCE);
        builtin(GregTechMultiInputProfile.ID, GregTechMultiInputProfile.INSTANCE);
        builtin(GregTechEnergyModeProfiles.WET_ID, GregTechEnergyModeProfiles.WET);
        builtin(GregTechEnergyModeProfiles.BUFFER_ID, GregTechEnergyModeProfiles.BUFFER);
        builtin(GregTechEnergyModeProfiles.TRANSFORMER_ID, GregTechEnergyModeProfiles.TRANSFORMER);
        builtin(GregTechAutomationFilterProfiles.FILTER_ID, GregTechAutomationFilterProfiles.FILTER);
        builtin(GregTechAutomationFilterProfiles.TYPE_ID, GregTechAutomationFilterProfiles.TYPE);
        builtin(GregTechAutomationFilterProfiles.RECIPE_ID, GregTechAutomationFilterProfiles.RECIPE);
        builtin(GregTechDigitalChestProfile.ID, new GregTechDigitalChestProfile());
        builtin(GregTechNonConsumableProfile.ID, GregTechNonConsumableProfile.INSTANCE);
        builtin(GregTechDigitalTankProfile.ID, new GregTechDigitalTankProfile());
        builtin(GregTechDroneProfiles.CENTRE_ID, GregTechDroneProfiles.CENTRE);
        builtin(GregTechDroneProfiles.DOWNLINK_ID, GregTechDroneProfiles.DOWNLINK);
        builtin(GregTechChiselBusProfile.ID, GregTechChiselBusProfile.INSTANCE);
        builtin(GregTechSolidifierProfile.ID, GregTechSolidifierProfile.INSTANCE);
        builtin(GregTechAdvancedMufflerProfile.ID, GregTechAdvancedMufflerProfile.INSTANCE);
        builtin(GregTechFluidPipeProfile.ID, GregTechFluidPipeProfile.INSTANCE);
        builtin(GregTechAutoChiselProfile.ID, GregTechAutoChiselProfile.INSTANCE);
        builtin(GregTechJukeboxProfile.ID, GregTechJukeboxProfile.INSTANCE);
        builtin(GregTechMiningProfile.MINER_ID, GregTechMiningProfile.MINER);
        builtin(GregTechMiningProfile.PUMP_ID, GregTechMiningProfile.PUMP);
        builtin(GregTechIndustrialApiaryProfile.ID, GregTechIndustrialApiaryProfile.INSTANCE);
        builtin(GregTechGtppCableProfile.ID, GregTechGtppCableProfile.INSTANCE);
        builtin(GregTechCraftingInputProfile.MASTER_ID, GregTechCraftingInputProfile.MASTER);
        builtin(GregTechCraftingInputProfile.SLAVE_ID, GregTechCraftingInputProfile.SLAVE);
        builtin(GregTechLockerProfile.ID, GregTechLockerProfile.INSTANCE);
        builtin(GregTechGtppBusProfile.ID, GregTechGtppBusProfile.INSTANCE);
        builtin(GregTechLockedFluidHatchProfile.ID, GregTechLockedFluidHatchProfile.INSTANCE);
        builtin(GregTechTieredTankProfile.ID, GregTechTieredTankProfile.INSTANCE);
        builtin(GregTechAirIntakeProfile.ID, GregTechAirIntakeProfile.INSTANCE);
        builtin(GregTechRackProfile.ID, GregTechRackProfile.INSTANCE);
        builtin(GregTechObjectHolderProfile.ID, GregTechObjectHolderProfile.INSTANCE);
        builtin(GregTechUncertaintyProfile.ID, GregTechUncertaintyProfile.INSTANCE);
        builtin(GregTechCokeProfile.ID, GregTechCokeProfile.INSTANCE);
        builtin(GregTechBrickedBlastFurnaceProfile.ID, GregTechBrickedBlastFurnaceProfile.INSTANCE);
        builtin(GregTechLensProfile.ID, GregTechLensProfile.INSTANCE);
        builtin(GregTechExtrusionProfile.ID, GregTechExtrusionProfile.INSTANCE);
        builtin(GregTechNameRemoverProfile.ID, GregTechNameRemoverProfile.INSTANCE);
        builtin(GregTechWorldAcceleratorProfile.ID, GregTechWorldAcceleratorProfile.INSTANCE);
        builtin(GregTechMonsterRepellentProfile.ID, GregTechMonsterRepellentProfile.INSTANCE);
        builtin(GregTechMagLevPylonProfile.ID, GregTechMagLevPylonProfile.INSTANCE);
        builtin(GregTechWirelessChargerProfile.ID, GregTechWirelessChargerProfile.INSTANCE);
        builtin(GregTechTurbineHousingProfile.ID, GregTechTurbineHousingProfile.INSTANCE);
        builtin(GregTechRotorAssemblyProfile.ID, GregTechRotorAssemblyProfile.INSTANCE);
        builtin(GregTechMagicalAbsorberProfile.ID, GregTechMagicalAbsorberProfile.INSTANCE);
        builtin(GregTechNaquadahReactorProfile.ID, GregTechNaquadahReactorProfile.INSTANCE);
        builtin(GregTechGasTurbineProfile.ID, GregTechGasTurbineProfile.INSTANCE);
        builtin(GregTechModificationTableProfile.ID, GregTechModificationTableProfile.INSTANCE);
        builtin(GregTechAtmosphericReconditionerProfile.ID, GregTechAtmosphericReconditionerProfile.INSTANCE);
        builtin(GregTechChargingProfile.ID, GregTechChargingProfile.INSTANCE);
        builtin(GregTechElectrodeDetectorProfile.ID, GregTechElectrodeDetectorProfile.INSTANCE);
        builtin(GregTechMagnetProfile.ID, GregTechMagnetProfile.INSTANCE);
        builtin(GregTechPollutionDetectorProfile.ID, GregTechPollutionDetectorProfile.INSTANCE);
        builtin(GregTechElectrodeProfile.ID, GregTechElectrodeProfile.INSTANCE);
        builtin(GregTechMaceratorProfile.ID, GregTechMaceratorProfile.INSTANCE);
        builtin(GregTechTargetEndpointProfile.ID, GregTechTargetEndpointProfile.INSTANCE);
        builtin(GregTechBlackHoleUtilityProfile.ID, GregTechBlackHoleUtilityProfile.INSTANCE);
        PROFILE_NAMES = Collections.unmodifiableSet(new LinkedHashSet<>(PROFILE_NAMES));
        DEFAULTS = REGISTRY.snapshot();
    }
    private GregTechMetaProfiles() {}
    /** 内建条目与解释目录同源；预算和资源归属不再维护第二份型号清单。 */
    private static void builtin(String id, Profile profile) {
        REGISTRY.register(id, "qz:gregtech", null, profile);
        PROFILE_NAMES.add(id);
    }
    /** 纯注册只消费Core类锁，合法Provider装配期间也不会反向调用Forge。 */
    public static void register(String id, String provider, String replaces, Profile profile) {
        synchronized (club.heiqi.qz_architect.core.content.ContentSemantics.class) {
            ContentRegistry<Profile> next = REGISTRY.snapshot();
            next.register(id, provider, replaces, profile);
            Set<String> names = new LinkedHashSet<>(PROFILE_NAMES);
            names.add(id);
            // 新费用与全部owner在发布前验证，溢出或非法声明保持旧能力有效。
            GregTechMetaSemantics.validateProfileBudget(budget(next, names).maximumBytes());
            REGISTRY.register(id, provider, replaces, profile);
            PROFILE_NAMES = Collections.unmodifiableSet(names);
            GregTechMetaSemantics.profilesChanged(next);
        }
    }
    /** 历史便捷入口使用固定内建语义，正式消费者显式传入所属能力快照。 */
    public static ContentRegistry<Profile> defaults() { return DEFAULTS.snapshot(); }
    /** 目录与注册表共用发布锁，禁止取得已含新条目、但尚未发布其目录的半轮快照。 */
    public static ContentRegistry<Profile> snapshot() {
        synchronized (club.heiqi.qz_architect.core.content.ContentSemantics.class) { return REGISTRY.snapshot(); }
    }
    public static long revision() { return REGISTRY.revision(); }

    static GregTechProfileBudget budget(ContentRegistry<Profile> profiles) { return budget(profiles, PROFILE_NAMES); }
    static GregTechProfileBudget unconditionalBudget(ContentRegistry<Profile> profiles) { return budget(profiles, PROFILE_NAMES, false); }
    private static GregTechProfileBudget budget(ContentRegistry<Profile> profiles, Set<String> names) { return budget(profiles, names, true); }
    private static GregTechProfileBudget budget(ContentRegistry<Profile> profiles, Set<String> names, boolean includeResourceOnly) {
        resourceOwners(profiles, names);
        GregTechProfileBudget budget = new GregTechProfileBudget();
        for (String name : names) {
            Profile profile = profiles.find(name);
            if (profile != null && (includeResourceOnly || !(profile instanceof ResourceOnlyProfile))) budget.include(profile.maximumInterpretationBytes());
        }
        return budget;
    }

    /** 名称目录只增不减且copy-on-write；能力事实只来自传入快照，新目录名在旧快照中为null。 */
    public static java.util.Map<String, Profile> resourceOwners(ContentRegistry<Profile> profiles) { return resourceOwners(profiles, PROFILE_NAMES); }
    private static java.util.Map<String, Profile> resourceOwners(ContentRegistry<Profile> profiles, Set<String> names) {
        java.util.Map<String, Profile> owners = new java.util.LinkedHashMap<>();
        for (String id : names) {
            Profile profile = profiles.find(id); if (profile == null) continue;
            for (String key : profile.resourceKeys()) {
                if (Arrays.asList("fluids", "stored_energy", "stored_steam").contains(key) || owners.put(key, profile) != null)
                    throw new IllegalStateException("GT正式资源owner重复声明：" + key);
            }
        }
        return Collections.unmodifiableMap(owners);
    }
    public static SemanticValue normalize(SemanticValue state) { return normalize(state, DEFAULTS); }
    public static SemanticValue normalize(SemanticValue state, ContentRegistry<Profile> snapshot) {
        state = GregTechFluidPipeProfile.normalize(state, snapshot);
        state = GregTechHatchObservation.normalize(state, snapshot);
        state = GregTechRecipeContext.normalize(state, snapshot);
        state = GregTechOwnerDetectorProfile.normalizeObservation(state, snapshot);
        state = GregTechModificationTableProfile.normalizeFacing(state, snapshot);
        SemanticValue legacy = SemanticFields.get(state, "ghost_circuit");
        if (legacy == null) return normalizeValues(GregTechAlignmentProfile.normalize(state), snapshot);
        SemanticValue profiles = SemanticFields.get(state, "profiles");
        if (profiles != null && profiles.type != SemanticValue.Type.PROPERTIES)
            return SemanticFields.with(state, "semantic_gap", SemanticValue.text("GT配置profiles不是compound"));
        SemanticValue current = SemanticFields.get(profiles, CIRCUIT);
        if (current != null && !current.equals(legacy))
            state = SemanticFields.with(state, "semantic_gap", SemanticValue.text("GT新旧电路配置冲突"));
        if (current == null) profiles = SemanticFields.with(profiles, CIRCUIT, legacy);
        return normalizeValues(GregTechAlignmentProfile.normalize(SemanticFields.with(SemanticFields.without(state, "ghost_circuit"), "profiles", profiles)), snapshot);
    }
    private static SemanticValue normalizeValues(SemanticValue state, ContentRegistry<Profile> snapshot) {
        SemanticValue values = SemanticFields.get(state, "profiles");
        if (values == null || values.type != SemanticValue.Type.PROPERTIES) return state;
        SemanticValue next = values;
        for (java.util.Map.Entry<String, SemanticValue> entry : values.propertyValues().entrySet()) {
            Profile profile = snapshot.find(entry.getKey());
            if (profile == null) continue;
            SemanticValue normalized = profile.normalizeValue(entry.getValue());
            if (normalized == null) return SemanticFields.with(state, "semantic_gap", SemanticValue.text("GT配置归一返回空值：" + entry.getKey()));
            if (normalized != entry.getValue()) next = SemanticFields.with(next, entry.getKey(), normalized);
        }
        return next == values ? state : SemanticFields.with(state, "profiles", next);
    }
    /** 只投影正式值；历史迁移由normalize或带用途快照的重载显式执行。 */
    public static SemanticValue values(SemanticValue state, String id) {
        return SemanticFields.get(SemanticFields.get(state, "profiles"), id);
    }
    public static SemanticValue values(SemanticValue state, String id, ContentRegistry<Profile> snapshot) {
        return SemanticFields.get(SemanticFields.get(normalize(state, snapshot), "profiles"), id);
    }

    public static String problem(SemanticValue state, ContentRegistry<Profile> snapshot) {
        return problemNormalized(normalize(state, snapshot), snapshot);
    }
    /** 消费 MetaState 已归一的本用途状态，避免再次调用扩展归一能力。 */
    static String problemNormalized(SemanticValue state, ContentRegistry<Profile> snapshot) {
        String observedProblem = GregTechHatchAppearance.problemNormalized(state, snapshot);
        if (!observedProblem.isEmpty()) return observedProblem;
        observedProblem = GregTechRecipeContext.problemNormalized(state, snapshot);
        if (!observedProblem.isEmpty()) return observedProblem;
        SemanticValue profiles = SemanticFields.get(state, "profiles");
        if (GregTechBuckProfile.nativeId(SemanticFields.text(state, "machine")) >= 0 && values(state, GregTechBuckProfile.ID) == null) return "Buck缺完整正式四字段profile";
        if (GregTechOwnerDetectorProfile.MACHINE.equals(SemanticFields.text(state, "machine")) && values(state, GregTechOwnerDetectorProfile.ID) == null) return "玩家检测器缺完整模式profile";
        if (profiles == null) return "";
        if (profiles.type != SemanticValue.Type.PROPERTIES) return "GT配置profiles不是compound";
        for (String id : profiles.propertyValues().keySet()) {
            Profile profile = snapshot.find(id);
            if (profile == null) return "GT未知配置profile：" + id;
            String problem = profile.validate(SemanticFields.get(profiles, id), state);
            if (!problem.isEmpty()) return id + ":" + problem;
        }
        return "";
    }
    /** 历史直接调用把输入state同时作为来源上下文；MetaState明确分开原始来源与已变换输出。 */
    public static SemanticValue transform(SemanticValue state, SpatialTransform transform, ContentRegistry<Profile> snapshot) {
        return transform(state, transform, snapshot, state);
    }
    public static SemanticValue transform(SemanticValue state, SpatialTransform transform, ContentRegistry<Profile> snapshot, SemanticValue sourceState) {
        return transformNormalized(normalize(state, snapshot), transform, snapshot, sourceState);
    }
    /** MetaState 已归一共同状态，变换只消费原始上下文与当前正式输出。 */
    static SemanticValue transformNormalized(SemanticValue state, SpatialTransform transform, ContentRegistry<Profile> snapshot, SemanticValue sourceState) {
        state = GregTechHatchObservation.transform(state, transform, snapshot, sourceState);
        if (state == null) return null;
        SemanticValue values = SemanticFields.get(state, "profiles");
        if (values == null) return state;
        if (values.type != SemanticValue.Type.PROPERTIES) return null;
        SemanticValue child = transformProfileValues(values, transform, snapshot, sourceState);
        if (child == null) return null;
        return SemanticFields.with(state, "profiles", child);
    }
    private static SemanticValue transformProfileValues(SemanticValue originalValues, SpatialTransform transform, ContentRegistry<Profile> snapshot, SemanticValue sourceState) {
        java.util.Map<String, SemanticValue> transformed = null;
        // 原键唯一且每轮只替换当前键，后续回调仍读取原值及原始来源上下文。
        for (String id : originalValues.propertyValues().keySet()) {
            Profile profile = snapshot.find(id);
            if (profile == null) return null;
            SemanticValue next = profile.transform(SemanticFields.get(originalValues, id), transform, sourceState);
            if (next == null) return null;
            if (transformed == null) transformed = new java.util.TreeMap<>(originalValues.propertyValues());
            transformed.put(id, next);
        }
        return transformed == null ? originalValues : SemanticFields.value(transformed);
    }
    /** 按本用途固定快照与合法正式配置认领来源字段，原来源树保持原文。 */
    static SourceClaims claimedSourceFieldsNormalized(SemanticValue state, ContentRegistry<Profile> snapshot) {
        SourceClaims claimed = new SourceClaims();
        SemanticValue source = SemanticFields.get(state, "properties"), profiles = SemanticFields.get(state, "profiles");
        if (source != null && source.type != SemanticValue.Type.PROPERTIES || GregTechRecipeContext.ambiguous(state)) return claimed;
        claimed.fields.addAll(GregTechHatchObservation.claimedSourceFieldsNormalized(state, snapshot));
        if (profiles == null || profiles.type != SemanticValue.Type.PROPERTIES) return claimed;
        for (String id : profiles.propertyValues().keySet()) {
            Profile profile = snapshot.find(id);
            if (profile == null || !profile.validate(SemanticFields.get(profiles, id)).isEmpty()) continue;
            for (String field : profile.sourceFields())
                if (!claimed.fields.add(field) && claimed.problem.isEmpty()) claimed.problem = "GT profile来源字段重复认领：" + field;
        }
        return claimed;
    }
    /** 同一记录的配置组合可能冲突，作为单项缺口交付；注册表自身的不变量仍在注册时校验。 */
    static final class SourceClaims {
        final Set<String> fields = new LinkedHashSet<>();
        String problem = "";
    }

    public static SemanticValue observation(SemanticValue observed, SemanticValue target) {
        observed = GregTechFluidPipeProfile.observation(observed, target);
        SemanticValue current = SemanticFields.get(observed, "profiles"), wanted = SemanticFields.get(target, "profiles");
        if (wanted == null) return SemanticFields.without(observed, "profiles");
        if (current == null || current.type != SemanticValue.Type.PROPERTIES) return observed;
        java.util.Map<String, SemanticValue> fields = new java.util.TreeMap<>(current.propertyValues());
        fields.keySet().retainAll(wanted.propertyValues().keySet());
        return SemanticFields.with(observed, "profiles", SemanticFields.value(fields));
    }

    private static final class Circuit implements GregTechInvariantProfile {
        // 内建配置校验只读、变换复用值；已有父固定项及 Core 线性包络覆盖包装。
        @Override public long maximumInterpretationBytes() { return 0; }
        public String validate(SemanticValue value) {
            if (value == null || value.type != SemanticValue.Type.PROPERTIES) return "电路配置不是compound";
            if (value.propertyValues().isEmpty()) return "";
            SemanticValue item = SemanticFields.get(value, "item"), slot = SemanticFields.get(value, "slot");
            return value.propertyValues().size() == 2 && slot != null && slot.type == SemanticValue.Type.INT && slot.bits() >= 0
                && item != null && SemanticFields.text(item, "identity") != null && SemanticFields.integer(item, "count", -1) == 1
                ? "" : "电路配置必须为明确槽位和单件命名物品";
        }
        public Set<String> sourceFields() { return Collections.emptySet(); }
    }
    /** 旧五字段必须确为原背景别名；其它额外字段不能借迁移被删掉。 */
    static String inputBusProblem(SemanticValue value) {
        if (value == null || value.type != SemanticValue.Type.PROPERTIES) return "输入总线配置不是compound";
        boolean legacy = SemanticFields.get(value, "hatch_appearance") != null;
        Set<String> names = new LinkedHashSet<>(Arrays.asList("sorting_enabled", "filter_enabled", "stack_limit_enabled"));
        boolean recipe = SemanticFields.get(value, "recipe_map") != null;
        if (recipe) names.add("recipe_map");
        if (legacy) names.add("hatch_appearance");
        if (legacy && !recipe || !value.propertyValues().keySet().equals(names)) return "输入总线需要三个开关，旧四/五字段仅可多配方表及背景别名";
        for (String key : Arrays.asList("sorting_enabled", "filter_enabled", "stack_limit_enabled")) {
            SemanticValue flag = SemanticFields.get(value, key);
            if (flag == null || flag.type != SemanticValue.Type.BOOLEAN) return "输入总线开关不是BOOLEAN：" + key;
        }
        if (recipe && SemanticFields.text(value, "recipe_map") == null) return "输入总线旧配方表必须为TEXT，空文本表示未绑定";
        if (!legacy) return "";
        SemanticValue appearance = SemanticFields.get(value, "hatch_appearance");
        if (appearance.type == SemanticValue.Type.PROPERTIES && !GregTechHatchAppearance.CASING.equals(SemanticFields.text(appearance, "context")))
            return "输入总线旧默认背景必须为TEXT tier_default";
        return GregTechHatchAppearance.validate(appearance);
    }
    private static final class InputBus implements GregTechInvariantProfile {
        @Override public long maximumInterpretationBytes() { return 0; }
        private static final Set<String> SOURCE = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList("disableSort", "disableFilter", "disableLimited", "recipeMap", "migrationCircuitSlot")));
        public String validate(SemanticValue value) {
            String problem = inputBusProblem(value);
            if (!problem.isEmpty()) return problem;
            return value.propertyValues().size() == 3 ? "" : "输入总线正式配置只含三个玩家开关";
        }
        public Set<String> sourceFields() { return SOURCE; }
    }
}