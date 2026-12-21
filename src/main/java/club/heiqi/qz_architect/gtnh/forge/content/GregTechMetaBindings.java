package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.platform.forge.construction.ForgeInventoryConstruction;
import club.heiqi.qz_architect.core.content.ContentRegistry;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechHatchProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechDroneProfiles;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 本仓宿主binding在loadComplete按实际类能力组合为不可变快照。 */
public final class GregTechMetaBindings {
    /** 本仓用途依赖派生；原型ABI及注册声明仍由原Binding固定。 */
    interface UseBinding extends Binding {
        Binding bindUse(Object prototype, GregTechFluidFacts fluids, GregTechItemNames items);
    }
    /** 本仓资源载体保护独立于配置维度与重载角色授权。 */
    interface CarrierResourceGuard {
        void requireResourceTarget(ForgeGregTechMachines.Definition definition, SemanticValue state, Object meta) throws IOException;
        void writeCarrierResources(ForgeGregTechMachines.Definition definition, SemanticValue state, NBTTagCompound tag, boolean existing) throws IOException;
        void preflightResourceReload(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta, GregTechConfiguration.Role role) throws IOException;
        void verifyResourceReload(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta, GregTechConfiguration.Role role) throws IOException;
    }
    /** 仅正常成品放置成功后的配置初值；安装角色由施工入口持有，不从现场状态猜测。 */
    interface InstalledConfigurationInitializer {
        void initializeInstalledConfiguration(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException;
    }
    public interface Binding {
        /** 所属绑定声明已核的目标侧许可；null表示沿共同基类事实。 */
        default GregTechCoverContent.SidePolicy coverSidePolicy(Object prototype) { return null; }
        /** 由所属模块声明已核的单格原生默认回调；普通物品放置仍负责执行。 */
        default boolean permitsLocalDefaultModes(ForgeGregTechMachines.Definition definition, String declaringOwner) { return false; }
        /** 所属载体的正常移除资格；只读检查先于原生失效回调。 */
        default void preflightCarrierRemoval(ForgeGregTechMachines.Definition definition, TileEntity tile) throws IOException {}
        /** 完整恢复的新载体仍未挂世界；所属正常初始化不改变旧现场。 */
        default void prepareNewCarrier(ForgeGregTechMachines.Definition definition, TileEntity tile, net.minecraft.entity.player.EntityPlayer actor) throws IOException {}
        /** bindEntry之后固定配置维度；null表示继续沿既有模块合同。 */
        default GregTechConfiguration.Declaration configurationDeclaration() { return null; }
        /** 仅投影配置预检所需的所属资源目标与保留义务；其它正式字段不变，不改物理存量、不调度phase。 */
        default SemanticValue configurationState(ForgeGregTechMachines.Definition definition, SemanticValue state, Object meta) throws IOException { return state; }
        /** 原生load之前的所属只读检查；状态为完整目标，role已由入口固定。 */
        default void preflightReload(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta, GregTechConfiguration.Role role) throws IOException {}
        /** 正常configure及资源恢复之后的所属完整回证。 */
        default void verifyReload(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta, GregTechConfiguration.Role role) throws IOException {}
        /** 本地玩家配置由所属固定模块声明，共同施工不维护具体型号名单。 */
        default boolean supportsLocalConfiguration(ForgeGregTechMachines.Definition definition) { return false; }
        /** 仅配置所属profile不隐含共同字段或空载体初始化资格；既有完整配置模块自动具备此资格。 */
        default boolean supportsProfileConfiguration(ForgeGregTechMachines.Definition definition) { return supportsLocalConfiguration(definition); }
        /** 创造原位仅允许该固定profile使用同一原生MTE的配置写入和回证。 */
        default boolean supportsCreativeDirectConfiguration(ForgeGregTechMachines.Definition definition) { return false; }
        default String localConfigurationProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) { return ""; }
        /** -1表示未接管；meta为null时只给来源的固定布局，现场只读本地形状。接管失败须交付缺口。 */
        default int captureInventorySlots(ForgeGregTechMachines.Definition definition, Object meta) throws IOException { return -1; }
        /** 与布局声明配对，避免虚拟库存或代理库存回退到通用IInventory。 */
        default ForgeInventoryConstruction.Access localInventory(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta) throws IOException { return null; }
        /** 仅传本次请求的操作者身份；需要玩家的物品规则在世界线程实时解析，不缓存玩家。 */
        default ForgeInventoryConstruction.Access localInventory(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta, java.util.UUID actor) throws IOException { return localInventory(definition, state, tile, meta); }
        /** 仅保留所属decoder检查的异常/历史原根作为来源证据；不授予配置清理、资源写入或恢复资格。 */
        default boolean retainsSourceEvidence(String root) { return false; }
        /** 所属模块可限制通用流体枚举；网络镜像和ghost不成为真实本地资源。 */
        default boolean localFluidSource(ForgeGregTechMachines.Definition definition, String root) { return true; }
        /** 所属真实资源的施工/恢复能力；同一固定原型只允许一个owner接管。 */
        default GregTechResourceOperations resourceOperations(ForgeGregTechMachines.Definition definition) throws IOException { return null; }
        /** 仅已支持的本族同格执行；用途组合后由三个入口共用固定引用。 */
        default GregTechResourceOperations.LocalAction localResourceAction(ForgeGregTechMachines.Definition definition) { return null; }
        /** bindEntry返回后的单罐所属声明在快照生命周期固定；共同Tank复用原生操作，固有配置与准入归模块。 */
        default GregTechFluidContent.SingleTank singleTank() { return null; }
        /** 纯声明只提供profileId和capacityOwner，不读取来源或操作资格。 */
        default GregTechFluidContent.SingleTank singleTankDeclaration(Object prototype) { return null; }
        /** 原始发电机声明仅提供原生容量归属与持液策略，不依赖当前用途的来源资格。 */
        default GregTechEnergyContent.GeneratorDeclaration generatorEnergyDeclaration(Object prototype) { return null; }
        default GregTechEnergyContent.EnergyQualification energyQualification()throws IOException { return null; }
        /** 固定所属模块声明原生构造会生成的精确运行类；共同身份仍由注册ID和原生名验证。 */
        default boolean acceptsRuntimeClass(ForgeGregTechMachines.Definition definition, Class<?> actual) { return false; }
        boolean probe(Object prototype);
        /** 型号必需声明与ABI探测分离；内建声明随注册保留，替换不能静默移除既有能力。 */
        default boolean requiredFor(Object prototype) { return probe(prototype); }
        default boolean requiresConfiguration() { return false; }
        /** 原始型号不变量独立于可替换的用途操作；声明负责跨Profile、布局与固定事实完整性。 */
        default String requiredStateProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) { return ""; }
        /** 所属模块在固定原型上冻结事实；旧实现沿用既有probe，新模块无需向Definition追加型号字段。 */
        default Binding bindEntry(Object prototype) { return probe(prototype) ? this : null; }
        /** 原声明的必需事实独立于替换操作固定；默认保留既有根声明，所属模块可复用已绑定事实。 */
        default Binding bindRequiredEntry(Object prototype, Binding operation) { return this; }
        /** 需要世界资料的真实物品准入，在主体写入之前由所属模块核对。 */
        default void preflightLocalInventory(ForgeGregTechMachines.Definition definition, SemanticValue state, net.minecraft.world.World world) throws IOException {}
        default void preflightLocalInventory(ForgeGregTechMachines.Definition definition, SemanticValue state, net.minecraft.world.World world, java.util.UUID actor) throws IOException { preflightLocalInventory(definition, state, world); }
        default SemanticValue captureResources(ForgeGregTechMachines.Definition definition, NBTTagCompound source) throws IOException { return SemanticValue.properties(); }
        /** 已知资源与来源缺口共同交付；旧扩展继续使用既有资源捕获入口。 */
        default ResourceCapture captureResourceResult(ForgeGregTechMachines.Definition definition, NBTTagCompound source) throws IOException {
            SemanticValue resources = captureResources(definition, source);
            if (resources == null) throw new ForgeBlockContent.HostEncodingGap("GT profile资源不是compound");
            return new ResourceCapture(resources, "");
        }
        default SemanticValue captureLiveResources(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
            NBTTagCompound source = new NBTTagCompound();
            try { meta.getClass().getMethod("saveNBTData", NBTTagCompound.class).invoke(meta, source); }
            catch (ReflectiveOperationException failure) { throw new IOException("GT资源写前原生读回失败", ForgeGregTechMachines.cause(failure)); }
            return captureResources(definition, source);
        }
        /** 现场值与来源资格共同交付；旧模块保留既有只读hook，新模块可由同一现场快照附带诊断。 */
        default ResourceCapture captureLiveResourceResult(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
            return new ResourceCapture(captureLiveResources(definition, meta), "");
        }
        default void writeResources(ForgeGregTechMachines.Definition definition, SemanticValue resources, NBTTagCompound tag) throws IOException {}
        /** 已知非物理位独立于配置完整性；坏ghost仍保来源与gap，不可转成收费实物。 */
        default Set<Integer> hiddenInventorySlots(ForgeGregTechMachines.Definition definition) { return Collections.emptySet(); }
        default Set<Integer> ownedInventorySlots(ForgeGregTechMachines.Definition definition, SemanticValue resources) throws IOException { return Collections.emptySet(); }
        default void preflightResources(ForgeGregTechMachines.Definition definition, SemanticValue resources) throws IOException {}
        /** 现有profile默认完整重编码；拥有派生运行态的配置可保留未改变的现场字段。 */
        default void clearSource(GregTechMetaProfiles.Profile profile, NBTTagCompound tag) { for (String key : profile.sourceFields()) tag.removeTag(key); }
        SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound source, NBTTagCompound physical, int slots) throws IOException;
        /** null 走持久来源；空 Optional 表示该项只接受现场观察，且本次没有可用证据。 */
        default Optional<SemanticValue> captureObserved(ForgeGregTechMachines.Definition definition, SemanticValue observations) throws IOException { return null; }
        /** 原保存入口可能在首次tick前省略配置；现场读回由同一固定模块提供。 */
        default SemanticValue observeConfiguration(ForgeGregTechMachines.Definition definition, Object meta, SemanticValue values) throws IOException { return values; }
        void preflight(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException;
        default void preflightTarget(ForgeGregTechMachines.Definition definition, SemanticValue state) throws IOException {}
        /** 生存新机的正常物品放置前检查；所属固定操作裁决构造缺省，不授权资源写入。 */
        default void preflightSurvivalInstallation(ForgeGregTechMachines.Definition definition, SemanticValue state) throws IOException {}
        default void writeTarget(ForgeGregTechMachines.Definition definition, SemanticValue state, NBTTagCompound tag) throws IOException {}
        default Object recipeMapForLock(ForgeGregTechMachines.Definition definition, SemanticValue mode, NBTTagCompound source) throws IOException {
            throw new ForgeBlockContent.HostEncodingGap("固定模式绑定未提供具体配方锁所需的配方表");
        }
        void apply(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException;
        /** 工具配置消费本次施工的真实操作者；旧模块继续沿既有非玩家配置入口。 */
        default void apply(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta, net.minecraft.entity.player.EntityPlayer actor) throws IOException { apply(definition, values, meta); }
        /** 世界写入前核工具操作者；meta 缺席表达即将正常初始化的新 MTE。 */
        default void preflightActor(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta, net.minecraft.entity.player.EntityPlayer actor) throws IOException {}
        void write(ForgeGregTechMachines.Definition definition, SemanticValue values, NBTTagCompound tag) throws IOException;
        /** 同TE的预编码角色由施工入口传入；拥有原生失效动作的模块可保原配置，交apply执行正常setter。 */
        default void writeExisting(ForgeGregTechMachines.Definition definition, SemanticValue values, NBTTagCompound tag) throws IOException { write(definition, values, tag); }
    }
    private static final ContentRegistry<Binding> REGISTRY = new ContentRegistry<>("gregtech:configuration_host");
    private static final Set<String> IDS = new LinkedHashSet<>();
    private static final Map<String, Binding> REQUIREMENTS = new LinkedHashMap<>();
    static {
        // 内建条目在类初始化期间直接装配，不发出重发布回调。
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechBuckProfile.ID, new GregTechBuckBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechOwnerDetectorProfile.ID, new GregTechOwnerDetectorBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMagLevPylonProfile.ID, new GregTechMagLevPylonBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechWirelessChargerProfile.ID, new GregTechWirelessChargerBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechTurbineHousingProfile.ID, new GregTechTurbineHousingBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechRotorAssemblyProfile.ID, new GregTechRotorAssemblyBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMagicalAbsorberProfile.ID, new GregTechMagicalAbsorberBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechNaquadahReactorProfile.ID, new GregTechNaquadahReactorBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechGasTurbineProfile.ID, new GregTechGasTurbineBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechModificationTableProfile.ID, new GregTechModificationTableBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechAtmosphericReconditionerProfile.ID, new GregTechAtmosphericReconditionerBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechHiAmpProfile.ID, new GregTechHiAmpBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechDiodeProfile.ID, new GregTechDiodeBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechAutoChiselProfile.ID, new GregTechAutoChiselBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechJukeboxProfile.ID, new GregTechJukeboxBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMiningProfile.MINER_ID, new GregTechMiningBinding(false));
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMiningProfile.PUMP_ID, new GregTechMiningBinding(true));
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechIndustrialApiaryProfile.ID, new GregTechIndustrialApiaryBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechGtppCableProfile.ID, new GregTechGtppCableBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechCraftingInputProfile.MASTER_ID, new GregTechCraftingInputBinding(false));
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechCraftingInputProfile.SLAVE_ID, new GregTechCraftingInputBinding(true));
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechLockerProfile.ID, new GregTechLockerBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechGtppBusProfile.ID, new GregTechGtppBusBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechLockedFluidHatchProfile.ID, new GregTechLockedFluidHatchBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechTieredTankProfile.ID, new GregTechTieredTankBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechDataEndpointProfile.ID, new GregTechDataEndpointBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMaintenanceProfile.ID, new GregTechMaintenanceBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechFluidPipeProfile.ID, new GregTechFluidPipeBinding());
        builtin(GregTechMetaProfiles.CIRCUIT, new GregTechMetaCircuitBinding());
        builtin(GregTechMetaProfiles.INPUT_BUS, new GregTechMetaInputBusBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechAlignmentProfile.ID, new GregTechAlignmentBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMultiblockProfile.ID, new GregTechMultiblockBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMachineModeProfile.ID, new GregTechMachineModeBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechControllerAnimationProfile.ID, new GregTechControllerAnimationBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechTurbineFittingProfile.ID, new GregTechTurbineFittingBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechNanoModuleProfile.ID, new GregTechNanoModuleBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechModernTurbineResourceProfile.ID, new GregTechModernTurbineResourceBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechOreFactoryProfile.ID, new GregTechOreFactoryBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechNeutralizationProfile.ID, new GregTechNeutralizationBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechNeutralizationResources.ID, new GregTechNeutralizationResourceBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechWormholeProfile.ID, new GregTechWormholeBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechWormholeProfile.Network.ID, new GregTechWormholeResourceBinding.NetworkBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechWormholeResourceProfile.ID, new GregTechWormholeResourceBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechExoFoundryProfile.ID, new GregTechExoFoundryBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechExoFoundryProfile.Processing.ID, new GregTechExoFoundryBinding.ProcessingBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMolecularAssemblerProfile.ID, new GregTechMolecularAssemblerBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMolecularAssemblerProfile.Network.ID, new GregTechMolecularAssemblerBinding.NetworkBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMolecularAssemblerProfile.Resources.ID, new GregTechMolecularAssemblerResourceBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechBaseFacingProfile.ID, new GregTechBaseFacingBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechColliderModeProfile.ID, new GregTechColliderModeBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechBeamControllerProfile.ID, new GregTechBeamControllerBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechBeamResourceProfile.ID, new GregTechBeamResourceBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechNanoComplexProfile.ID, new GregTechNanoComplexBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechNanoComplexProfile.Resources.ID, new GregTechNanoComplexBinding.ResourceBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechNanoBoardProcessorProfile.ID, new GregTechNanoBoardProcessorBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechNanoBoardProcessorProfile.Resources.ID, new GregTechNanoBoardProcessorBinding.ResourceBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechPCBConfigurationProfile.ID, new GregTechPCBConfigurationBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechFlotationMaterialLockProfile.ID, new GregTechFlotationMaterialLockBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechHIPCompressorResources.ID, new GregTechHIPCompressorResourceBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechBlackHoleCompressorProfile.ID, new GregTechBlackHoleCompressorBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechBlackHoleCompressorResources.ID, new GregTechBlackHoleCompressorResourceBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechPlasmaForgeProfile.ID, new GregTechPlasmaForgeBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechPlasmaForgeResources.ID, new GregTechPlasmaForgeResourceBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechTtFuelControllerProfile.ID, new GregTechTtFuelControllerBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechTtFuelResourceProfile.ID, new GregTechTtFuelResourceBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechPowerSubstationProfile.ID, new GregTechPowerSubstationBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechSpinmatronProfile.ID, new GregTechSpinmatronBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechSpinmatronResources.ID, new GregTechSpinmatronResourceBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechDecayModeProfile.ID, new GregTechDecayModeBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechDecayWarehouseResourceProfile.ID, new GregTechDecayWarehouseResourceBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechQuantumForceProfile.ID, new GregTechQuantumForceBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechQuantumForceProfile.Resources.ID, new GregTechQuantumForceResourceBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechPurificationProfile.ID, new GregTechPurificationBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechPurificationResources.ID, new GregTechPurificationResourceBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechPlasmaMixerProfile.ID, new GregTechPlasmaMixerBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechNanoSplitterProfile.ID, new GregTechNanoSplitterBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechResearchAspectProfile.ID, new GregTechResearchAspectBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechAirFilterProfile.ID, new GregTechAirFilterBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechAirFilterResources.ID, new GregTechAirFilterResourceBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechRocketFuelProfile.ID, new GregTechRocketFuelBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechDrillerProfile.ID, new GregTechDrillerBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechSteamStructureProfile.ID, new GregTechSteamStructureBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechControllerBoostProfile.ID, new GregTechControllerBoostBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechVoidProfile.ID, new GregTechVoidBinding());
        builtin(GregTechHatchProfiles.APPEARANCE_ID, GregTechHatchBindings.appearance());
        builtin(GregTechHatchProfiles.FLUID_OUTPUT_ID, GregTechHatchBindings.fluidOutput());
        builtin(GregTechHatchProfiles.ITEM_OUTPUT_ID, GregTechHatchBindings.itemOutput());
        builtin(GregTechHatchProfiles.FLUID_INPUT_ID, GregTechHatchBindings.fluidInput());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechBufferProfile.ID, new GregTechBufferBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechDistributorProfile.ID, new GregTechDistributorBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechRegulatorProfile.ID, new GregTechRegulatorBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechCompressedInputProfile.ID, new GregTechCompressedInputBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechLongDistanceProfile.ID, new GregTechLongDistanceBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechHeatSensorProfile.ID, new GregTechHeatSensorBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechPHSensorProfile.ID, new GregTechPHSensorBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechToxicSensorProfile.ID, new GregTechToxicSensorBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechNeutronSensorProfile.ID, new GregTechNeutronSensorBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMEInputProfile.ITEM_ID, new GregTechMEInputBinding(true));
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMEInputProfile.FLUID_ID, new GregTechMEInputBinding(false));
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMEOutputProfile.ITEM_ID, new GregTechMEOutputBinding(true));
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMEOutputProfile.FLUID_ID, new GregTechMEOutputBinding(false));
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechDataAccessProfile.ID, new GregTechDataAccessBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechPatternProviderProfile.ID, new GregTechPatternProviderBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechChiselBusProfile.ID, new GregTechChiselBusBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechSolidifierProfile.ID, new GregTechSolidifierBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechAdvancedMufflerProfile.ID, new GregTechAdvancedMufflerBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMultiInputProfile.ID, new GregTechMultiInputBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechEnergyModeProfiles.WET_ID, new GregTechEnergyModeBindings(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechEnergyModeProfiles.Kind.WET));
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechEnergyModeProfiles.BUFFER_ID, new GregTechEnergyModeBindings(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechEnergyModeProfiles.Kind.GTPLUS));
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechEnergyModeProfiles.TRANSFORMER_ID, new GregTechEnergyModeBindings(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechEnergyModeProfiles.Kind.TRANSFORMER));
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechAutomationFilterProfiles.FILTER_ID, new GregTechAutomationFilterBinding(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechAutomationFilterProfiles.Kind.ITEM));
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechAutomationFilterProfiles.TYPE_ID, new GregTechAutomationFilterBinding(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechAutomationFilterProfiles.Kind.TYPE));
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechAutomationFilterProfiles.RECIPE_ID, new GregTechAutomationFilterBinding(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechAutomationFilterProfiles.Kind.RECIPE));
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechDigitalChestProfile.ID, new GregTechDigitalChestBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechNonConsumableProfile.ID, new GregTechNonConsumableBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechDigitalTankProfile.ID, new GregTechDigitalTankBinding());
        builtin(GregTechDroneProfiles.CENTRE_ID, new GregTechDroneBinding(true));
        builtin(GregTechDroneProfiles.DOWNLINK_ID, new GregTechDroneBinding(false));
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechAirIntakeProfile.ID, new GregTechAirIntakeBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechRackProfile.ID, new GregTechRackBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechObjectHolderProfile.ID, new GregTechObjectHolderBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechUncertaintyProfile.ID, new GregTechUncertaintyBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechCokeProfile.ID, new GregTechCokeBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechBrickedBlastFurnaceProfile.ID, new GregTechBrickedBlastFurnaceBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechLensProfile.ID, new GregTechLensBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechExtrusionProfile.ID, new GregTechExtrusionBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechNameRemoverProfile.ID, new GregTechNameRemoverBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechWorldAcceleratorProfile.ID, new GregTechWorldAcceleratorBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMonsterRepellentProfile.ID, new GregTechMonsterRepellentBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechChargingProfile.ID, new GregTechChargingBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechElectrodeDetectorProfile.ID, new GregTechElectrodeDetectorBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMagnetProfile.ID, new GregTechMagnetBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechPollutionDetectorProfile.ID, new GregTechPollutionDetectorBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechElectrodeProfile.ID, new GregTechElectrodeBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMaceratorProfile.ID, new GregTechMaceratorBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechTargetEndpointProfile.ID, new GregTechTargetEndpointBinding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechBlackHoleUtilityProfile.ID, new GregTechBlackHoleUtilityBinding());
    }
    private GregTechMetaBindings() {}
    private static void builtin(String id, Binding binding) {
        REGISTRY.register(id, "qz:gregtech", null, binding); IDS.add(id); REQUIREMENTS.put(id, binding);
    }
    /** 注册事件先验证完整新组合，再提交并重发宿主revision，热路径只使用已绑定快照。 */
    public static void register(String id, String provider, String replaces, Binding binding) {
        synchronized (ForgeBlockContent.class) {
            ContentRegistry<Binding> next = REGISTRY.snapshot();
            next.register(id, provider, replaces, binding);
            Set<String> names = new LinkedHashSet<>(IDS); names.add(id);
            Catalog catalog = new Catalog(next, names, club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaSemantics.profilesSnapshot());
            ForgeGregTechMachines prepared = ForgeGregTechMachines.recompose(catalog);
            REGISTRY.register(id, provider, replaces, binding); IDS.add(id);
            ForgeGregTechMachines.publishReplacement(prepared);
        }
    }
    static Catalog catalog(ContentRegistry<GregTechMetaProfiles.Profile> semantics) { return new Catalog(REGISTRY.snapshot(), IDS, semantics); }
    /** 普通块表重发进入原机器发布链；旧Catalog和Definition持有的背景表保持不变。 */
    static void publishBlockTable() {
        synchronized (ForgeBlockContent.class) {
            ForgeGregTechMachines.publishReplacement(ForgeGregTechMachines.recompose(
                catalog(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaSemantics.profilesSnapshot())));
        }
    }
    static final class Catalog {
        final ContentRegistry<Binding> host;
        final ContentRegistry<GregTechMetaProfiles.Profile> semantics;
        final Set<String> names;
        final GregTechHatchContext hatchContext;
        Catalog(ContentRegistry<Binding> host, Set<String> names, ContentRegistry<GregTechMetaProfiles.Profile> semantics) {
            this(host, names, semantics, new GregTechHatchContext(GregTechBlockContent.namedBlocks()));
        }
        private Catalog(ContentRegistry<Binding> host, Set<String> names, ContentRegistry<GregTechMetaProfiles.Profile> semantics, GregTechHatchContext hatchContext) {
            this.host = host.snapshot(); this.semantics = semantics.snapshot(); this.hatchContext = hatchContext;
            this.names = Collections.unmodifiableSet(new LinkedHashSet<>(names));
        }
        Catalog withProfiles(ContentRegistry<GregTechMetaProfiles.Profile> profiles) { return new Catalog(host, names, profiles, hatchContext); }
        Snapshot compose(Object prototype) {
            return compose(prototype, GregTechMetaContent.bindMachineConfiguration(prototype));
        }
        Snapshot compose(Object prototype, GregTechMetaContent.MachineConfigurationFacts machineConfiguration) {
            List<Entry> values = new ArrayList<>();
            Set<String> fields = new LinkedHashSet<>(java.util.Arrays.asList("mInputDisabled", "mOutputDisabled", "mMuffler"));
            Set<String> resources = new LinkedHashSet<>(java.util.Arrays.asList("fluids", "stored_energy", "stored_steam"));
            for (String id : names) {
                Binding declaration = REQUIREMENTS.get(id);
                boolean required = declaration != null && declaration.requiredFor(prototype);
                Binding binding = host.find(id).bindEntry(prototype);
                if (binding == null) {
                    if (required) throw new IllegalStateException("GT型号缺少必需的固定宿主能力：" + id);
                    continue;
                }
                GregTechConfiguration.Declaration configuration = binding.configurationDeclaration();
                GregTechConfiguration.Declaration requiredConfiguration = required ? declaration.configurationDeclaration() : null;
                if (requiredConfiguration != null && (configuration == null || !configuration.satisfies(requiredConfiguration)))
                    throw new IllegalStateException("GT型号缺少必需的固定配置声明：" + id);
                GregTechMetaProfiles.Profile profile = semantics.find(id);
                if (profile == null) throw new IllegalStateException("GT宿主profile缺少纯语义：" + id);
                for (String field : profile.sourceFields()) if (!fields.add(field)) throw new IllegalStateException("GT配置来源字段重复认领：" + field);
                for (String key : profile.resourceKeys()) if (!resources.add(key)) throw new IllegalStateException("GT配置资源重复认领：" + key);
                Binding fixedDeclaration = required ? java.util.Objects.requireNonNull(declaration.bindRequiredEntry(prototype, binding)) : declaration;
                values.add(new Entry(id, binding, profile, fixedDeclaration,
                    declaration == null ? binding.singleTank() : declaration.singleTankDeclaration(prototype),
                    declaration == null ? binding.generatorEnergyDeclaration(prototype) : declaration.generatorEnergyDeclaration(prototype),
                    declaration != null && declaration.requiresConfiguration() || binding.requiresConfiguration(), configuration));
            }
            GregTechCoverContent.SidePolicy policy = null;
            for (Entry entry : values) {
                GregTechCoverContent.SidePolicy own = entry.binding.coverSidePolicy(prototype);
                if (own == null) continue;
                if (policy != null && policy != own) throw new IllegalStateException("GT盖板侧许可被固定模块重复声明");
                policy = own;
            }
            return new Snapshot(values, host.revision(), semantics, hatchContext, machineConfiguration,
                policy == null ? GregTechCoverContent.bindCommonSidePolicy(prototype) : policy);
        }
    }
    private static final class Entry {
        final String id;
        final Binding binding;
        final GregTechMetaProfiles.Profile profile;
        final boolean requiresConfiguration;
        final GregTechConfiguration.Declaration configuration;
        final Binding declaration;
        final GregTechFluidContent.SingleTank tankDeclaration;
        final GregTechEnergyContent.GeneratorDeclaration generatorDeclaration;
        Entry(String id, Binding binding, GregTechMetaProfiles.Profile profile, Binding declaration, GregTechFluidContent.SingleTank tankDeclaration, GregTechEnergyContent.GeneratorDeclaration generatorDeclaration, boolean requiresConfiguration, GregTechConfiguration.Declaration configuration) {
            this.id = id; this.binding = binding; this.profile = profile; this.declaration = declaration; this.tankDeclaration = tankDeclaration; this.generatorDeclaration = generatorDeclaration; this.requiresConfiguration = requiresConfiguration; this.configuration = configuration;
        }
        void preflightRetainedResources(ForgeGregTechMachines.Definition definition, SemanticValue state, Object meta) throws IOException {
            if (profile.resourceKeys().isEmpty()) return;
            SemanticValue resources = binding.captureLiveResources(definition, meta);
            for (String key : profile.resourceKeys()) {
                SemanticValue desired = club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaResources.resource(state, key);
                if (desired != null && !desired.equals(SemanticFields.get(resources, key)))
                    throw new ForgeBlockContent.HostEncodingGap("GT所属资源更改尚无供给/返还能力：" + key);
            }
        }
        void preflight(ForgeGregTechMachines.Definition definition, SemanticValue state, SemanticValue value, Object meta) throws IOException {
            String problem = profile.validate(value, state);
            if (!problem.isEmpty()) throw new ForgeBlockContent.HostEncodingGap(problem);
            SemanticValue owned = club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaResources.owned(SemanticFields.get(state, "resources"), profile);
            if (!owned.propertyValues().isEmpty()) binding.preflightResources(definition, owned);
            binding.preflight(definition, value, meta);
        }
        void write(ForgeGregTechMachines.Definition definition, SemanticValue state, NBTTagCompound tag, boolean existing) throws IOException {
            SemanticValue value = GregTechMetaProfiles.values(state, id);
            if (value == null) return;
            SemanticValue owned = club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaResources.owned(SemanticFields.get(state, "resources"), profile);
            boolean resourceTarget = !owned.propertyValues().isEmpty();
            // 单项内先保留fresh资源根，再清配置和编码；各条目沿固定顺序独立完成。
            NBTTagCompound retained = new NBTTagCompound();
            if (!resourceTarget) for (String root : profile.resourceSourceFields())
                if (tag.hasKey(root)) retained.setTag(root, tag.getTag(root).copy());
            binding.clearSource(profile, tag);
            if (existing) binding.writeExisting(definition, value, tag);
            else binding.write(definition, value, tag);
            if (resourceTarget) binding.writeResources(definition, owned, tag);
            else for (String root : profile.resourceSourceFields()) {
                if (retained.hasKey(root)) tag.setTag(root, retained.getTag(root));
                else tag.removeTag(root);
            }
        }
    }
    /** 来源缺口独立于已知资源，不能被合法的部分资源值掩盖。 */
    public static final class ResourceCapture {
        public final SemanticValue resources;
        public final String problem;
        public ResourceCapture(SemanticValue resources, String problem) {
            this.resources = java.util.Objects.requireNonNull(resources);
            this.problem = java.util.Objects.requireNonNull(problem);
        }
    }
    static final class Captured {
        final SemanticValue profiles, resources;
        final String problem;
        Captured(SemanticValue profiles, SemanticValue resources, String problem) { this.profiles = profiles; this.resources = resources; this.problem = problem; }
    }
    public static final class Snapshot {
        public final long hostRevision, semanticRevision;
        private final GregTechConfiguration.Declaration configuration;
        private final boolean declaredConfiguration;
        public GregTechConfiguration.Declaration configuration() { return configuration; }
        /** 声明身份独立于字段集合；空profile或仅共同字段的声明也受所属角色约束。 */
        public boolean hasConfigurationDeclaration() { return declaredConfiguration; }
        public String creativeDirectProfile(ForgeGregTechMachines.Definition definition) {
            String result = null;
            for (Entry entry : entries) if (entry.binding.supportsCreativeDirectConfiguration(definition)) {
                if (result != null) throw new IllegalStateException("GT同一型号声明了多个创造直配profile");
                result = entry.id;
            }
            return result;
        }
        /** 无显式声明的旧模块沿原重载路径；声明存在时统一遵守固定角色交集。 */
        public boolean permitsReload(GregTechConfiguration.Role role) {
            return !declaredConfiguration || configuration.reloadRoles.contains(role);
        }
        private final Map<String, Entry> entriesById;
        private final Collection<Entry> entries;
        private final ContentRegistry<GregTechMetaProfiles.Profile> semantics;
        private final GregTechHatchContext hatchContext;
        private final GregTechMetaContent.MachineConfigurationFacts machineConfiguration;
        private final Set<String> sourceFields, resourceSourceFields;
        private final GregTechFluidContent.SingleTank singleTank;
        private final IOException singleTankFailure;
        private final GregTechEnergyContent.EnergyQualification energyQualification;
        private final IOException energyQualificationFailure;
        final GregTechCoverContent.SidePolicy coverSidePolicy;
        public GregTechMetaContent.MachineConfigurationFacts machineConfiguration() { return machineConfiguration; }
        GregTechFluidContent.SingleTank singleTank() throws IOException {
            if (singleTankFailure != null) throw singleTankFailure;
            return singleTank;
        }
        GregTechFluidContent.SingleTank tankDeclaration() {
            GregTechFluidContent.SingleTank result=null;
            for(Entry entry:entries)if(entry.tankDeclaration!=null){
                if(result!=null)throw new IllegalStateException("GT单罐原生发布声明重复");
                result=entry.tankDeclaration;
            }
            return result;
        }
        GregTechEnergyContent.GeneratorDeclaration generatorEnergyDeclaration() {
            GregTechEnergyContent.GeneratorDeclaration result=null;
            for(Entry entry:entries)if(entry.generatorDeclaration!=null){
                if(result!=null)throw new IllegalStateException("GT发电机能源发布声明重复");
                result=entry.generatorDeclaration;
            }
            return result;
        }
        GregTechEnergyContent.EnergyQualification energyQualification() throws IOException {
            if (energyQualificationFailure != null) throw energyQualificationFailure;
            return energyQualification;
        }
        private GregTechFluidContent.SingleTank composeSingleTank() throws IOException {
            GregTechFluidContent.SingleTank result = null;
            for (Entry entry : entries) {
                GregTechFluidContent.SingleTank own = entry.binding.singleTank();
                if (own == null) continue;
                if (result != null) throw new IllegalStateException("GT单罐被多个所属模块重复声明");
                result = own;
            }
            return result;
        }
        private GregTechEnergyContent.EnergyQualification composeEnergyQualification() throws IOException {
            GregTechEnergyContent.EnergyQualification result = null;
            for (Entry entry : entries) {
                GregTechEnergyContent.EnergyQualification own = entry.binding.energyQualification();
                if (own == null) continue;
                if (result != null) throw new IllegalStateException("GT能源所属来源资格重复");
                result = own;
            }
            return result;
        }
        /** 有界来源：固定语义快照声明消费的原生配置根与资源根。 */
        public Set<String> sourceFields() { return sourceFields; }
        Set<String> resourceSourceFields() { return resourceSourceFields; }
        /** 只查询本用途已固定的所属binding，异常来源不扩大Profile的编码根声明。 */
        public boolean retainsSourceEvidence(String root) {
            for (Entry entry : entries) if (entry.binding.retainsSourceEvidence(root)) return true;
            return false;
        }
        public GregTechHatchContext hatchContext() { return hatchContext; }
        Snapshot(List<Entry> entries, long hostRevision, ContentRegistry<GregTechMetaProfiles.Profile> semantics, GregTechHatchContext hatchContext, GregTechMetaContent.MachineConfigurationFacts machineConfiguration, GregTechCoverContent.SidePolicy coverSidePolicy) {
            this.coverSidePolicy = java.util.Objects.requireNonNull(coverSidePolicy);
            this.machineConfiguration = java.util.Objects.requireNonNull(machineConfiguration);
            Map<String, Entry> indexed = new LinkedHashMap<>();
            for (Entry entry : entries) indexed.put(entry.id, entry);
            this.entriesById = Collections.unmodifiableMap(indexed);
            this.entries = entriesById.values();
            Set<String> configuredProfiles = new LinkedHashSet<>(), commonFields = new LinkedHashSet<>();
            java.util.EnumSet<GregTechConfiguration.Role> roles = java.util.EnumSet.allOf(GregTechConfiguration.Role.class);
            boolean declared = false, emptyCarrier = true;
            for (Entry entry : this.entries) if (entry.configuration != null) {
                declared = true;
                for (String id : entry.configuration.profileIds) {
                    if (!entriesById.containsKey(id)) throw new IllegalStateException("GT配置维度不属于固定Snapshot：" + id);
                    configuredProfiles.add(id);
                }
                commonFields.addAll(entry.configuration.commonFields);
                roles.retainAll(entry.configuration.reloadRoles);
                emptyCarrier &= entry.configuration.permitsEmptyCarrier;
            }
            if (!declared) roles.clear();
            this.declaredConfiguration = declared;
            this.configuration = new GregTechConfiguration.Declaration(configuredProfiles, commonFields, declared && emptyCarrier, roles);
            Set<String> fields = new LinkedHashSet<>(), resourceFields = new LinkedHashSet<>();
            for (Entry entry : this.entries) {
                fields.addAll(entry.profile.sourceFields());
                resourceFields.addAll(entry.profile.resourceSourceFields());
            }
            this.resourceSourceFields = Collections.unmodifiableSet(resourceFields);
            fields.addAll(resourceFields);
            this.sourceFields = Collections.unmodifiableSet(fields);
            this.hostRevision = hostRevision;
            this.semantics = semantics.snapshot();
            this.semanticRevision = semantics.revision();
            this.hatchContext = hatchContext;
            // 资格随固定Binding共同归并；缺口只在消费对应能力时报告，现场核验仍由所属事实执行。
            GregTechFluidContent.SingleTank tank = null;
            IOException tankFailure = null;
            try {
                tank = composeSingleTank();
            } catch (IOException | RuntimeException | LinkageError failure) {
                tankFailure = GregTechAbi.expectedGap("GT单罐用途资格不可用", failure);
            }
            this.singleTank = tank;
            this.singleTankFailure = tankFailure;
            GregTechEnergyContent.EnergyQualification energy = null;
            IOException energyFailure = null;
            try {
                energy = composeEnergyQualification();
            } catch (IOException | RuntimeException | LinkageError failure) {
                energyFailure = GregTechAbi.expectedGap("GT能源用途资格不可用", failure);
            }
            this.energyQualification = energy;
            this.energyQualificationFailure = energyFailure;
        }
        /** 仅派生需要用途事实的模块；必需声明及语义版本继续沿原快照。 */
        Snapshot forUse(Object prototype, GregTechFluidFacts fluids, GregTechItemNames items) {
            boolean needed = false;
            for (Entry entry : entries) if (entry.binding instanceof UseBinding) { needed = true; break; }
            if (!needed) return this;
            List<Entry> values = new ArrayList<>();
            for (Entry entry : entries) {
                if (!(entry.binding instanceof UseBinding)) { values.add(entry); continue; }
                Binding binding = java.util.Objects.requireNonNull(((UseBinding) entry.binding).bindUse(prototype, fluids, items));
                // 同一模块既认领资源又执行操作时，现场读取和 NBT 解码必须共用本次绑定。
                // 被替换的操作仍由原声明核对资源来源。
                Binding declaration = entry.declaration == entry.binding ? binding : entry.declaration;
                values.add(new Entry(entry.id, binding, entry.profile, declaration, entry.tankDeclaration,
                    entry.generatorDeclaration, entry.requiresConfiguration, entry.configuration));
            }
            return new Snapshot(values, hostRevision, semantics, hatchContext, machineConfiguration, coverSidePolicy);
        }
        void preflightCarrierRemoval(ForgeGregTechMachines.Definition definition, TileEntity tile) throws IOException {
            for (Entry entry : entries) {
                entry.binding.preflightCarrierRemoval(definition, tile);
                if (entry.declaration instanceof CarrierResourceGuard && entry.declaration != entry.binding)
                    entry.declaration.preflightCarrierRemoval(definition, tile);
            }
        }
        void prepareNewCarrier(ForgeGregTechMachines.Definition definition, TileEntity tile, net.minecraft.entity.player.EntityPlayer actor) throws IOException {
            for (Entry entry : entries) {
                entry.binding.prepareNewCarrier(definition, tile, actor);
                if (entry.declaration instanceof CarrierResourceGuard && entry.declaration != entry.binding)
                    entry.declaration.prepareNewCarrier(definition, tile, actor);
            }
        }
        public int captureInventorySlots(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
            int result = -1;
            for (Entry entry : entries) {
                int slots = entry.binding.captureInventorySlots(definition, meta);
                if (slots < -1) throw new IOException("GT所属本地库存声明了非法槽数");
                if (slots < 0) continue;
                if (result >= 0) throw new IOException("GT本地库存被多个所属模块重复接管");
                result = slots;
            }
            return result;
        }
        ForgeInventoryConstruction.Access localInventory(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta) throws IOException {
            return localInventory(definition, state, tile, meta, null);
        }
        ForgeInventoryConstruction.Access localInventory(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta, java.util.UUID actor) throws IOException {
            ForgeInventoryConstruction.Access result = null;
            for (Entry entry : entries) {
                int slots = entry.binding.captureInventorySlots(definition, meta);
                ForgeInventoryConstruction.Access view = entry.binding.localInventory(definition, state, tile, meta, actor);
                if (slots < -1 || (slots < 0) != (view == null))
                    throw new IOException("GT所属本地库存布局与访问视图声明不一致");
                if (view == null) continue;
                if (view.size() != slots) throw new IOException("GT所属本地库存访问视图槽数不一致");
                if (result != null) throw new IOException("GT本地库存被多个所属模块重复接管");
                result = view;
            }
            return result;
        }
        boolean localFluidSource(ForgeGregTechMachines.Definition definition, String root) {
            for (Entry entry : entries) if (!entry.binding.localFluidSource(definition, root)) return false;
            return true;
        }
        public SemanticValue normalize(SemanticValue state) { return club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaState.normalize(state, semantics); }
        /** 资源用途沿同一纯资源normalizer，不引入配置与盖板迁移。 */
        SemanticValue normalizeResources(SemanticValue state) { return club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaResources.normalize(state, semantics); }
        SemanticValue observation(SemanticValue observed, SemanticValue target) { return club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMachines.observation(observed, target, semantics); }
        String problem(SemanticValue state, club.heiqi.qz_architect.gtnh.content.gregtech.GregTechCoverProfiles.Snapshot covers) { return SemanticFields.get(state, "family") == null
            ? club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMachines.problem(state, semantics, covers)
            : club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaSemantics.problem(state, semantics, covers); }
        public String resourceProblem(SemanticValue state) {
            SemanticValue resources = SemanticFields.get(state, "resources");
            if (resources != null && resources.type == SemanticValue.Type.PROPERTIES) for (String key : resources.propertyValues().keySet()) {
                if (java.util.Arrays.asList("fluids", "stored_energy", "stored_steam").contains(key)) continue;
                boolean found = false; for (Entry entry : entries) if (entry.profile.resourceKeys().contains(key)) found = true;
                if (!found) return "GT原型未绑定正式资源owner：" + key;
            }
            return club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaResources.problem(state, semantics);
        }
        public java.util.List<club.heiqi.qz_architect.core.construction.ConstructionData.Material> resourceMaterials(SemanticValue state) { return club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaResources.materials(state, semantics); }
        public String resourceContents(SemanticValue state) { return club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaResources.contents(state, semantics); }
        public boolean has(String id) { return entriesById.containsKey(id); }
        boolean runtimeClassMatches(ForgeGregTechMachines.Definition definition, Object meta) {
            if (meta == null) return false;
            if (meta.getClass() == definition.prototype().getClass()) return true;
            for (Entry entry : entries) if (entry.binding.acceptsRuntimeClass(definition, meta.getClass())) return true;
            return false;
        }
        public GregTechResourceOperations resourceOperations(ForgeGregTechMachines.Definition definition) throws IOException {
            if (definition.profiles != this) throw new IllegalArgumentException("GT资源owner与用途Snapshot不一致");
            return definition.resourceOperations();
        }
        GregTechResourceOperations composeResourceOperations(ForgeGregTechMachines.Definition definition) throws IOException {
            GregTechResourceOperations result = GregTechFluidPipeBinding.operations(definition);
            if (result == null && definition.basicFluid != null) result = new club.heiqi.qz_architect.gtnh.forge.construction.GregTechBasicFluidOperations(definition.basicFluid);
            if (result != null) result = new GregTechOptionalResources(result, Collections.singleton("fluids"));
            for (Entry entry : entries) {
                GregTechResourceOperations candidate = entry.binding.resourceOperations(definition);
                if (candidate == null) continue;
                Set<String> keys = new LinkedHashSet<>(entry.profile.resourceKeys());
                for (String key : candidate.builtinResourceKeys()) {
                    if (!key.equals("fluids") || !keys.add(key)) throw new IllegalStateException("GT所属执行声明了不支持或重复的内建资源：" + key);
                }
                if (keys.isEmpty()) throw new IllegalStateException("GT资源施工能力缺少所属语义资源声明");
                if (result != null) throw new IllegalStateException("GT原型资源施工被多个固定模块接管");
                result = new GregTechOptionalResources(candidate, keys);
            }
            return result;
        }
        java.util.List<GregTechResourceOperations.LocalAction> composeLocalActions(ForgeGregTechMachines.Definition definition, GregTechResourceOperations owner) {
            java.util.List<GregTechResourceOperations.LocalAction> actions = new java.util.ArrayList<>();
            if (owner != null) {
                GregTechResourceOperations.LocalAction action = owner.localAction();
                if (action != null) actions.add(action);
                else actions.add(club.heiqi.qz_architect.gtnh.forge.construction.GregTechResourceCoordinator.missingOwner(owner));
            }
            for (Entry entry : entries) {
                GregTechResourceOperations.LocalAction action = entry.binding.localResourceAction(definition);
                if (action != null) actions.add(action);
            }
            // 原生默认能力同样在用途固定时组装；执行、报价、准入不再各列机族名单。
            if (definition.fluidTank != null && definition.multiInput == null && (owner == null || !owner.builtinResourceKeys().contains("fluids")))
                actions.add(club.heiqi.qz_architect.gtnh.forge.construction.GregTechFluidConstruction.action());
            if (definition.energyStore != null) actions.add(club.heiqi.qz_architect.gtnh.forge.construction.GregTechEnergyConstruction.action());
            return java.util.Collections.unmodifiableList(actions);
        }
        public void preflightSurvivalInstallation(ForgeGregTechMachines.Definition definition, SemanticValue state) throws IOException {
            if (definition == null || definition.profiles != this) throw new ForgeBlockContent.HostEncodingGap("GT新机预检不属于当前固定用途");
            for (Entry entry : entries) entry.binding.preflightSurvivalInstallation(definition, state);
        }
        public void preflightLocalInventory(ForgeGregTechMachines.Definition definition, SemanticValue state, net.minecraft.world.World world) throws IOException {
            preflightLocalInventory(definition, state, world, null);
        }
        public void preflightLocalInventory(ForgeGregTechMachines.Definition definition, SemanticValue state, net.minecraft.world.World world, java.util.UUID actor) throws IOException {
            for (Entry entry : entries) entry.binding.preflightLocalInventory(definition, state, world, actor);
        }
        public boolean supportsLocalConfiguration(ForgeGregTechMachines.Definition definition) {
            if (definition == null || definition.profiles != this) return false;
            if (configuration.commonFields.containsAll(java.util.Arrays.asList("facing", "color", "work_allowed"))) return true;
            for (Entry entry : entries) if (entry.configuration == null && entry.binding.supportsLocalConfiguration(definition)) return true;
            return false;
        }
        public boolean supportsProfileConfiguration(ForgeGregTechMachines.Definition definition) {
            if (definition == null || definition.profiles != this) return false;
            if (!configuration.profileIds.isEmpty()) return true;
            for (Entry entry : entries) if (entry.configuration == null && entry.binding.supportsProfileConfiguration(definition)) return true;
            return false;
        }
        public String localConfigurationProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) {
            // 可用性只决定路由；事实缺失也必须让所属模块交付缺口。
            for (Entry entry : entries) {
                String required = entry.declaration == null ? "" : entry.declaration.requiredStateProblem(definition, state);
                if (!required.isEmpty()) return required;
                String problem = entry.binding.localConfigurationProblem(definition, state);
                if (!problem.isEmpty()) return problem;
            }
            return "";
        }
        /** 固定组合是型号配置准入的唯一入口；所属模块补充其事实与布局约束。 */
        void requireComplete(ForgeGregTechMachines.Definition definition, SemanticValue state) throws ForgeBlockContent.HostEncodingGap {
            try { definition.requireView(); }
            catch (IOException unavailable) { throw new ForgeBlockContent.HostEncodingGap(unavailable.getMessage()); }
            for (Entry entry : entries) {
                if (entry.requiresConfiguration && GregTechMetaProfiles.values(state, entry.id) == null)
                    throw new ForgeBlockContent.HostEncodingGap("GT型号缺少必需的正式配置：" + entry.id);
            }
            String problem = localConfigurationProblem(definition, state);
            if (!problem.isEmpty()) throw new ForgeBlockContent.HostEncodingGap(problem);
        }
        public boolean localConfigurationChanged(ForgeGregTechMachines.Definition definition, SemanticValue left, SemanticValue right) {
            if (definition == null || definition.profiles != this) return false;
            for (String id : configuration.profileIds)
                if (!java.util.Objects.equals(GregTechMetaProfiles.values(left, id), GregTechMetaProfiles.values(right, id))) return true;
            for (String field : configuration.commonFields)
                if (!java.util.Objects.equals(SemanticFields.get(left, field), SemanticFields.get(right, field))) return true;
            for (Entry entry : entries) if (entry.configuration == null && entry.binding.supportsProfileConfiguration(definition)
                && !java.util.Objects.equals(GregTechMetaProfiles.values(left, entry.id), GregTechMetaProfiles.values(right, entry.id))) return true;
            return false;
        }
        public SemanticValue localConfigurationRemainder(ForgeGregTechMachines.Definition definition, SemanticValue values) {
            if (definition == null || definition.profiles != this) throw new IllegalArgumentException("GT配置投影与用途Snapshot不一致");
            if (!configuration.profileIds.isEmpty())
                values = SemanticFields.without(values, configuration.profileIds.toArray(new String[0]));
            for (Entry entry : entries) if (entry.configuration == null && entry.binding.supportsProfileConfiguration(definition)) values = SemanticFields.without(values, entry.id);
            return values;
        }
        boolean permitsEmptyCarrier(ForgeGregTechMachines.Definition definition) {
            return declaredConfiguration ? configuration.permitsEmptyCarrier : supportsLocalConfiguration(definition);
        }
        SemanticValue configurationState(ForgeGregTechMachines.Definition definition, SemanticValue state, Object meta) throws IOException {
            if (definition == null || definition.profiles != this) throw new ForgeBlockContent.HostEncodingGap("GT配置投影与用途Snapshot不一致");
            for (Entry entry : entries) {
                SemanticValue projected = entry.binding.configurationState(definition, state, meta);
                if (projected == state) continue;
                if (projected == null || !java.util.Objects.equals(SemanticFields.without(state, "resources"), SemanticFields.without(projected, "resources")))
                    throw new ForgeBlockContent.HostEncodingGap("GT所属配置投影改变其它正式维度：" + entry.id);
                SemanticValue before = SemanticFields.get(state, "resources"), after = SemanticFields.get(projected, "resources");
                if (before != null && before.type != SemanticValue.Type.PROPERTIES || after != null && after.type != SemanticValue.Type.PROPERTIES)
                    throw new ForgeBlockContent.HostEncodingGap("GT所属配置投影资源不是compound：" + entry.id);
                if (before == null) before = SemanticValue.properties();
                if (after == null) after = SemanticValue.properties();
                for (String key : entry.profile.resourceKeys()) {
                    before = SemanticFields.without(before, key);
                    after = SemanticFields.without(after, key);
                }
                if (!before.equals(after)) throw new ForgeBlockContent.HostEncodingGap("GT所属配置投影改变其它资源目标：" + entry.id);
                state = projected;
            }
            return state;
        }
        void preflightReload(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta, GregTechConfiguration.Role role) throws IOException {
            if (definition == null || definition.profiles != this) throw new ForgeBlockContent.HostEncodingGap("GT配置重载与用途Snapshot不一致");
            for (Entry entry : entries) if (entry.configuration != null) {
                if (!entry.configuration.reloadRoles.contains(role)) throw new ForgeBlockContent.HostEncodingGap("GT所属配置不支持重载角色：" + entry.id + "/" + role);
                entry.binding.preflightReload(definition, state, tile, meta, role);
            }
            for (Entry entry : entries) {
                if (entry.declaration instanceof CarrierResourceGuard)
                    ((CarrierResourceGuard) entry.declaration).preflightResourceReload(definition, state, tile, meta, role);
                if (entry.binding instanceof CarrierResourceGuard && entry.binding != entry.declaration)
                    ((CarrierResourceGuard) entry.binding).preflightResourceReload(definition, state, tile, meta, role);
            }
        }
        void verifyReload(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta, GregTechConfiguration.Role role) throws IOException {
            if (definition == null || definition.profiles != this) throw new IOException("GT配置回证与用途Snapshot不一致");
            for (Entry entry : entries) if (entry.configuration != null) {
                if (!entry.configuration.reloadRoles.contains(role)) throw new IOException("GT所属重载回证角色不符：" + entry.id + "/" + role);
                entry.binding.verifyReload(definition, state, tile, meta, role);
            }
            for (Entry entry : entries) {
                if (entry.declaration instanceof CarrierResourceGuard)
                    ((CarrierResourceGuard) entry.declaration).verifyResourceReload(definition, state, tile, meta, role);
                if (entry.binding instanceof CarrierResourceGuard && entry.binding != entry.declaration)
                    ((CarrierResourceGuard) entry.binding).verifyResourceReload(definition, state, tile, meta, role);
            }
            // 资源义务不由配置维度或role授权；四族与legacy均沿固定Store完整回证。
            if (definition.energyStore != null) {
                definition.energyStore.verifyRestored(tile, state);
                if (definition.energyStore.steamPowered()) definition.energyStore.verifySteamRestored(tile, state);
            }
        }
        Binding binding(String id) { Entry entry = entriesById.get(id); return entry == null ? null : entry.binding; }
        /** 只读资格使用原声明事实；正常配置、库存与安装执行仍由binding分派。 */
        Binding requiredBinding(String id) { Entry entry = entriesById.get(id); return entry == null ? null : entry.declaration; }
        boolean permitsLocalDefaultModes(ForgeGregTechMachines.Definition definition, String declaringOwner) {
            for (Entry entry : entries) if (entry.binding.permitsLocalDefaultModes(definition, declaringOwner)) return true;
            return false;
        }
        Captured capture(ForgeGregTechMachines.Definition definition, NBTTagCompound source, NBTTagCompound physical, int slots,
            SemanticValue observations) throws IOException {
            SemanticValue profiles = SemanticValue.properties(), resources = SemanticValue.properties();
            String gap = "";
            for (Entry entry : entries) {
                // 成品资源先独立采集一次；配置关系或历史gap不能抹掉已经确认的实物所有权。
                ResourceCapture captured = withLiveResourceObservation(entry, captureResourceResult(entry, definition, source), observations);
                for (java.util.Map.Entry<String, SemanticValue> resource : captured.resources.propertyValues().entrySet())
                    resources = SemanticFields.with(resources, resource.getKey(), resource.getValue());
                if (!captured.problem.isEmpty()) {
                    if (!gap.isEmpty()) gap += ";";
                    gap += captured.problem;
                }
                try {
                    Optional<SemanticValue> observed = entry.binding.captureObserved(definition, observations);
                    if (observed != null && !observed.isPresent() && !entry.requiresConfiguration) continue;
                    SemanticValue value = observed == null ? entry.binding.capture(definition, source, physical, slots) : observed.orElse(null);
                    String problem = entry.profile.validate(value);
                    if (!problem.isEmpty()) throw new ForgeBlockContent.HostEncodingGap(problem);
                    profiles = SemanticFields.with(profiles, entry.id, value);
                } catch (ForgeBlockContent.HostEncodingGap error) {
                    if (!gap.isEmpty()) gap += ";";
                    gap += entry.id + ":" + error.getMessage();
                }
            }
            return new Captured(profiles, resources, gap);
        }
        /** 与完整捕获共用逐模块资源规则；空resourceKeys也可能承担原生残余资料检查。 */
        ResourceCapture captureResources(ForgeGregTechMachines.Definition definition, NBTTagCompound source) throws IOException {
            return captureResources(definition, source, null);
        }
        ResourceCapture captureResources(ForgeGregTechMachines.Definition definition, NBTTagCompound source, SemanticValue observations) throws IOException {
            SemanticValue resources = SemanticValue.properties();
            String problem = "";
            for (Entry entry : entries) {
                ResourceCapture captured = withLiveResourceObservation(entry, captureResourceResult(entry, definition, source), observations);
                for (java.util.Map.Entry<String, SemanticValue> resource : captured.resources.propertyValues().entrySet())
                    resources = SemanticFields.with(resources, resource.getKey(), resource.getValue());
                if (!captured.problem.isEmpty()) {
                    if (!problem.isEmpty()) problem += ";";
                    problem += captured.problem;
                }
            }
            return new ResourceCapture(resources, problem);
        }
        private static final String LIVE_RESOURCES = "qz:gregtech_live_resources";
        /** 只采本用途固定的来源声明，不使用可替换配置操作，也不以原型冒充现场。 */
        SemanticValue captureLiveResourceObservation(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
            if (meta == null) return null;
            SemanticValue owners = SemanticValue.properties();
            for (Entry entry : entries) {
                if (entry.profile.resourceKeys().isEmpty()) continue;
                Binding source = entry.declaration == null ? entry.binding : entry.declaration;
                ResourceCapture captured;
                try {
                    captured = source.captureLiveResourceResult(definition, meta);
                    requireOwnedResources(entry, captured.resources);
                } catch (ForgeBlockContent.HostEncodingGap unavailable) {
                    captured = new ResourceCapture(SemanticValue.properties(), unavailable.getMessage());
                }
                owners = SemanticFields.with(owners, entry.id, SemanticValue.properties(
                    SemanticValue.property("resources", captured.resources), SemanticValue.property("problem", SemanticValue.text(captured.problem))));
            }
            return owners.propertyValues().isEmpty() ? null : SemanticValue.properties(SemanticValue.property(LIVE_RESOURCES, owners));
        }
        private static void requireOwnedResources(Entry entry, SemanticValue resources) throws ForgeBlockContent.HostEncodingGap {
            if (resources == null || resources.type != SemanticValue.Type.PROPERTIES)
                throw new ForgeBlockContent.HostEncodingGap("GT profile资源不是compound");
            for (String key : resources.propertyValues().keySet()) if (!entry.profile.resourceKeys().contains(key))
                throw new ForgeBlockContent.HostEncodingGap("GT binding产生未认领资源：" + key);
        }
        /** raw资格保留；现场观察只覆盖同一固定owner自己的键，已获typed值先合并再附加诊断。 */
        private ResourceCapture withLiveResourceObservation(Entry entry, ResourceCapture raw, SemanticValue observations) {
            SemanticValue observed = SemanticFields.get(SemanticFields.get(observations, LIVE_RESOURCES), entry.id);
            if (observed == null) return raw;
            SemanticValue resources = raw.resources;
            String problem = raw.problem;
            try {
                SemanticValue live = SemanticFields.get(observed, "resources");
                requireOwnedResources(entry, live);
                for (java.util.Map.Entry<String, SemanticValue> value : live.propertyValues().entrySet())
                    resources = SemanticFields.with(resources, value.getKey(), value.getValue());
                String liveProblem = SemanticFields.text(observed, "problem");
                if (liveProblem != null && !liveProblem.isEmpty())
                    problem = appendResourceProblem(problem, entry.id + "/live-resources:" + liveProblem);
                String invalid = entry.profile.resourceProblem(resources);
                if (!invalid.isEmpty()) problem = appendResourceProblem(problem, entry.id + "/live-resources:" + invalid);
            } catch (ForgeBlockContent.HostEncodingGap unavailable) {
                problem = appendResourceProblem(problem, entry.id + "/live-resources:" + unavailable.getMessage());
            }
            return new ResourceCapture(resources, problem);
        }
        private static String appendResourceProblem(String previous, String next) {
            return previous.isEmpty() ? next : previous + ";" + next;
        }
        private ResourceCapture captureResourceResult(Entry entry, ForgeGregTechMachines.Definition definition, NBTTagCompound source) throws IOException {
            try {
                ResourceCapture captured = entry.binding.captureResourceResult(definition, source);
                SemanticValue resources = captured.resources;
                if (resources == null || resources.type != SemanticValue.Type.PROPERTIES) throw new ForgeBlockContent.HostEncodingGap("GT profile资源不是compound");
                for (String key : resources.propertyValues().keySet())
                    if (!entry.profile.resourceKeys().contains(key)) throw new ForgeBlockContent.HostEncodingGap("GT binding产生未认领资源：" + key);
                String problem = entry.profile.resourceProblem(resources);
                if (!problem.isEmpty()) throw new ForgeBlockContent.HostEncodingGap(problem);
                return new ResourceCapture(resources, captured.problem.isEmpty() ? "" : entry.id + "/resources:" + captured.problem);
            } catch (ForgeBlockContent.HostEncodingGap error) {
                return new ResourceCapture(SemanticValue.properties(), entry.id + "/resources:" + error.getMessage());
            }
        }
        SemanticValue observeConfiguration(ForgeGregTechMachines.Definition definition, Object meta, SemanticValue state) throws IOException {
            SemanticValue profiles = SemanticFields.get(state, "profiles");
            for (Entry entry : entries) {
                SemanticValue value = entry.binding.observeConfiguration(definition, meta, SemanticFields.get(profiles, entry.id));
                if (value == null) continue;
                String problem = entry.profile.validate(value);
                if (!problem.isEmpty()) throw new ForgeBlockContent.HostEncodingGap(problem);
                profiles = SemanticFields.with(profiles, entry.id, value);
            }
            return SemanticFields.with(state, "profiles", profiles == null ? SemanticValue.properties() : profiles);
        }
        public Set<Integer> hiddenInventorySlots(ForgeGregTechMachines.Definition definition) {
            Set<Integer> slots=new LinkedHashSet<>();
            for(Entry entry:entries) slots.addAll(entry.binding.hiddenInventorySlots(definition));
            return Collections.unmodifiableSet(slots);
        }
        void projectOwnedInventory(ForgeGregTechMachines.Definition definition, NBTTagCompound physical, SemanticValue resources) throws IOException {
            Set<Integer> slots = new LinkedHashSet<>(hiddenInventorySlots(definition));
            for (Entry entry : entries) if (!entry.profile.resourceKeys().isEmpty()) {
                SemanticValue owned = club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaResources.owned(resources, entry.profile);
                if (entry.profile.resourceProblem(owned).isEmpty()) slots.addAll(entry.binding.ownedInventorySlots(definition, owned));
            }
            if (slots.isEmpty()) return;
            net.minecraft.nbt.NBTTagList input = physical.getTagList("Inventory", 10), output = new net.minecraft.nbt.NBTTagList();
            for (int at = 0; at < input.tagCount(); at++) { NBTTagCompound item = input.getCompoundTagAt(at);
                if (!item.hasKey("IntSlot",3) || !slots.contains(item.getInteger("IntSlot"))) output.appendTag(item.copy());
            }
            physical.setTag("Inventory",output);
        }
        /** 资源捕获不依赖用户配置是否可解释，完整替换也不能漏过带孤立关系的原成品。 */
        String nativeResourceContents(ForgeGregTechMachines.Definition definition, NBTTagCompound source, ForgeBlockContent.RestoreContext replacement) throws IOException {
            GregTechResourceOperations fixed = replacement == null ? null : resourceOperations(definition);
            if (fixed != null) fixed.checkReplacementRemoval(replacement);
            for (Entry entry : entries) {
                GregTechResourceOperations owner = fixed instanceof GregTechOptionalResources
                    && ((GregTechOptionalResources) fixed).owns(entry.profile.resourceKeys()) ? fixed : null;
                ResourceCapture captured = entry.binding.captureResourceResult(definition, source);
                if (!captured.problem.isEmpty()) throw new ForgeBlockContent.HostEncodingGap(captured.problem);
                SemanticValue resources = captured.resources;
                String problem = entry.profile.resourceProblem(resources); if (!problem.isEmpty()) throw new ForgeBlockContent.HostEncodingGap(problem);
                if (entry.profile.resourceMaterials(resources).isEmpty()) continue;
                // 单个owner证明只放行自己的资源；后续owner仍须完整捕获、校验和保护。
                if (owner != null && owner.preservesReplacementResources(replacement)) continue;
                return entry.profile.resourceKeys().iterator().next();
            }
            return "";
        }
        void preflight(ForgeGregTechMachines.Definition definition, SemanticValue state, Object meta) throws IOException {
            // 旧独立/内嵌背景在同固定语义快照中归为观察，不能继续喂配置writer。
            preflightNormalized(definition, normalize(state), meta);
        }
        private void preflightNormalized(ForgeGregTechMachines.Definition definition, SemanticValue state, Object meta) throws IOException {
            machineConfiguration.preflight(state, meta);
            for (Entry entry : entries) {
                if (entry.declaration instanceof CarrierResourceGuard)
                    ((CarrierResourceGuard) entry.declaration).requireResourceTarget(definition, state, meta);
                if (entry.binding instanceof CarrierResourceGuard && entry.binding != entry.declaration)
                    ((CarrierResourceGuard) entry.binding).requireResourceTarget(definition, state, meta);
            }
            Binding appearance=binding(GregTechHatchProfiles.APPEARANCE_ID);
            if(appearance!=null){
                String problem=GregTechHatchBindings.requiredAppearance(definition,state);if(!problem.isEmpty())throw new ForgeBlockContent.HostEncodingGap(problem);
                SemanticValue observed=club.heiqi.qz_architect.gtnh.content.gregtech.GregTechHatchAppearance.observed(state);
                appearance.preflight(definition,observed==null?club.heiqi.qz_architect.gtnh.content.gregtech.GregTechHatchAppearance.tierDefault():observed,meta);
            }
            if (meta != null) for (Entry entry : entries) entry.preflightRetainedResources(definition, state, meta);
            SemanticValue profiles = SemanticFields.get(state, "profiles");
            if (profiles == null) return;
            for (String id : profiles.propertyValues().keySet()) {
                Entry found = entriesById.get(id);
                if (found == null) throw new ForgeBlockContent.HostEncodingGap("GT原型未声明配置profile：" + id);
                SemanticValue value = SemanticFields.get(profiles, id);
                found.preflight(definition, state, value, meta);
                found.binding.preflightTarget(definition, state);
            }
        }
        void initializeInstalledConfiguration(ForgeGregTechMachines.Definition definition, SemanticValue state, Object meta) throws IOException {
            for (Entry entry : entries) {
                SemanticValue value = GregTechMetaProfiles.values(state, entry.id);
                if (entry.binding instanceof InstalledConfigurationInitializer)
                    ((InstalledConfigurationInitializer) entry.binding).initializeInstalledConfiguration(definition, value, meta);
                if (entry.declaration != entry.binding && entry.declaration instanceof InstalledConfigurationInitializer)
                    ((InstalledConfigurationInitializer) entry.declaration).initializeInstalledConfiguration(definition, value, meta);
            }
        }
        void preflightActor(ForgeGregTechMachines.Definition definition, SemanticValue state, Object meta, net.minecraft.entity.player.EntityPlayer actor) throws IOException {
            for (Entry entry : entries) {
                SemanticValue value = GregTechMetaProfiles.values(state, entry.id);
                if (value != null) entry.binding.preflightActor(definition, value, meta, actor);
            }
        }
        void apply(ForgeGregTechMachines.Definition definition, SemanticValue state, Object meta) throws IOException { apply(definition, state, meta, null); }
        void apply(ForgeGregTechMachines.Definition definition, SemanticValue state, Object meta, net.minecraft.entity.player.EntityPlayer actor) throws IOException {
            state = normalize(state);
            preflightNormalized(definition, state, meta);
            // 模式切换可清空原生配方检查器，应在所属多方块锁应用前完成。
            String modeId = club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMachineModeProfile.ID;
            Entry mode = entriesById.get(modeId);
            SemanticValue targetMode = GregTechMetaProfiles.values(state, modeId);
            if (mode != null && targetMode != null) mode.binding.apply(definition, targetMode, meta, actor);
            for (Entry entry : entries) {
                if (entry == mode) continue;
                SemanticValue value = GregTechMetaProfiles.values(state, entry.id);
                if (value != null) entry.binding.apply(definition, value, meta, actor);
            }
        }
        void write(ForgeGregTechMachines.Definition definition, SemanticValue state, NBTTagCompound tag, boolean existing) throws IOException {
            state = normalize(state);
            preflightNormalized(definition, state, null);
            for (Entry entry : entries) {
                entry.write(definition, state, tag, existing);
                if (entry.binding instanceof CarrierResourceGuard)
                    ((CarrierResourceGuard) entry.binding).writeCarrierResources(definition, state, tag, existing);
                else if (entry.declaration instanceof CarrierResourceGuard)
                    throw new ForgeBlockContent.HostEncodingGap("GT资源载体缺少固定 writer：" + entry.id);
            }
            for (Entry entry : entries) if (GregTechMetaProfiles.values(state, entry.id) != null)
                entry.binding.writeTarget(definition, state, tag);
        }
    }
}
