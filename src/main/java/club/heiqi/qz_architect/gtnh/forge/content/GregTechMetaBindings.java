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
    public interface Binding {
        /** 由所属模块声明已核的单格原生默认回调；普通物品放置仍负责执行。 */
        default boolean permitsLocalDefaultModes(ForgeGregTechMachines.Definition definition, String declaringOwner) { return false; }
        /** 本地玩家配置由所属固定模块声明，共同施工不维护具体型号名单。 */
        default boolean supportsLocalConfiguration(ForgeGregTechMachines.Definition definition) { return false; }
        default String localConfigurationProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) { return ""; }
        /** -1表示未接管；meta为null时只给来源的固定布局，现场只读本地形状。接管失败须交付缺口。 */
        default int captureInventorySlots(ForgeGregTechMachines.Definition definition, Object meta) throws IOException { return -1; }
        /** 与布局声明配对，避免虚拟库存或代理库存回退到通用IInventory。 */
        default ForgeInventoryConstruction.Access localInventory(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta) throws IOException { return null; }
        /** 仅传本次请求的操作者身份；需要玩家的物品规则在世界线程实时解析，不缓存玩家。 */
        default ForgeInventoryConstruction.Access localInventory(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta, java.util.UUID actor) throws IOException { return localInventory(definition, state, tile, meta); }
        /** 所属模块可限制通用流体枚举；网络镜像和ghost不成为真实本地资源。 */
        default boolean localFluidSource(ForgeGregTechMachines.Definition definition, String root) { return true; }
        /** 所属真实资源的施工/恢复能力；同一固定原型只允许一个owner接管。 */
        default GregTechResourceOperations resourceOperations(ForgeGregTechMachines.Definition definition) throws IOException { return null; }
        /** bindEntry返回后的单罐所属声明在快照生命周期固定；共同Tank复用原生操作，固有配置与准入归模块。 */
        default GregTechFluidContent.SingleTank singleTank() { return null; }
        /** 固定所属模块声明原生构造会生成的精确运行类；共同身份仍由注册ID和原生名验证。 */
        default boolean acceptsRuntimeClass(ForgeGregTechMachines.Definition definition, Class<?> actual) { return false; }
        boolean probe(Object prototype);
        /** 所属模块在固定原型上冻结事实；旧实现沿用既有probe，新模块无需向Definition追加型号字段。 */
        default Binding bindEntry(Object prototype) { return probe(prototype) ? this : null; }
        /** 需要世界资料的真实物品准入，在主体写入之前由所属模块核对。 */
        default void preflightLocalInventory(ForgeGregTechMachines.Definition definition, SemanticValue state, net.minecraft.world.World world) throws IOException {}
        default void preflightLocalInventory(ForgeGregTechMachines.Definition definition, SemanticValue state, net.minecraft.world.World world, java.util.UUID actor) throws IOException { preflightLocalInventory(definition, state, world); }
        default SemanticValue captureResources(ForgeGregTechMachines.Definition definition, NBTTagCompound source) throws IOException { return SemanticValue.properties(); }
        default SemanticValue captureLiveResources(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
            NBTTagCompound source = new NBTTagCompound();
            try { meta.getClass().getMethod("saveNBTData", NBTTagCompound.class).invoke(meta, source); }
            catch (ReflectiveOperationException failure) { throw new IOException("GT资源写前原生读回失败", ForgeGregTechMachines.cause(failure)); }
            return captureResources(definition, source);
        }
        default void writeResources(ForgeGregTechMachines.Definition definition, SemanticValue resources, NBTTagCompound tag) throws IOException {}
        /** 已知非物理位独立于配置完整性；坏ghost仍保来源与gap，不可转成收费实物。 */
        default Set<Integer> hiddenInventorySlots(ForgeGregTechMachines.Definition definition) { return Collections.emptySet(); }
        default Set<Integer> ownedInventorySlots(ForgeGregTechMachines.Definition definition, SemanticValue resources) throws IOException { return Collections.emptySet(); }
        default void preflightResources(ForgeGregTechMachines.Definition definition, SemanticValue resources) throws IOException {}
        /** 现有profile默认完整重编码；拥有派生运行态的配置可保留未改变的现场字段。 */
        default void clearSource(GregTechMetaProfiles.Profile profile, NBTTagCompound tag) { for (String key : profile.sourceFields()) tag.removeTag(key); }
        SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound source, NBTTagCompound physical, int slots) throws IOException;
        /** 原保存入口可能在首次tick前省略配置；现场读回由同一固定模块提供。 */
        default SemanticValue observeConfiguration(ForgeGregTechMachines.Definition definition, Object meta, SemanticValue values) throws IOException { return values; }
        void preflight(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException;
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
    static {
        // 内建条目在类初始化期间直接装配，不发出重发布回调。
        REGISTRY.register(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechBuckProfile.ID, "qz:gregtech", null, new GregTechBuckBinding()); IDS.add(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechBuckProfile.ID);
        REGISTRY.register(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechHiAmpProfile.ID, "qz:gregtech", null, new GregTechHiAmpBinding()); IDS.add(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechHiAmpProfile.ID);
        REGISTRY.register(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechDiodeProfile.ID, "qz:gregtech", null, new GregTechDiodeBinding()); IDS.add(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechDiodeProfile.ID);
        REGISTRY.register(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechAutoChiselProfile.ID, "qz:gregtech", null, new GregTechAutoChiselBinding()); IDS.add(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechAutoChiselProfile.ID);
        REGISTRY.register(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechJukeboxProfile.ID, "qz:gregtech", null, new GregTechJukeboxBinding()); IDS.add(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechJukeboxProfile.ID);
        REGISTRY.register(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMiningProfile.MINER_ID, "qz:gregtech", null, new GregTechMiningBinding(false)); IDS.add(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMiningProfile.MINER_ID);
        REGISTRY.register(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMiningProfile.PUMP_ID, "qz:gregtech", null, new GregTechMiningBinding(true)); IDS.add(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMiningProfile.PUMP_ID);
        REGISTRY.register(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechIndustrialApiaryProfile.ID, "qz:gregtech", null, new GregTechIndustrialApiaryBinding()); IDS.add(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechIndustrialApiaryProfile.ID);
        REGISTRY.register(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechGtppCableProfile.ID, "qz:gregtech", null, new GregTechGtppCableBinding()); IDS.add(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechGtppCableProfile.ID);
        REGISTRY.register(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechCraftingInputProfile.MASTER_ID, "qz:gregtech", null, new GregTechCraftingInputBinding(false)); IDS.add(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechCraftingInputProfile.MASTER_ID);
        REGISTRY.register(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechCraftingInputProfile.SLAVE_ID, "qz:gregtech", null, new GregTechCraftingInputBinding(true)); IDS.add(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechCraftingInputProfile.SLAVE_ID);
        REGISTRY.register(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechLockerProfile.ID, "qz:gregtech", null, new GregTechLockerBinding()); IDS.add(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechLockerProfile.ID);
        REGISTRY.register(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechGtppBusProfile.ID, "qz:gregtech", null, new GregTechGtppBusBinding()); IDS.add(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechGtppBusProfile.ID);
        REGISTRY.register(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechLockedFluidHatchProfile.ID, "qz:gregtech", null, new GregTechLockedFluidHatchBinding()); IDS.add(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechLockedFluidHatchProfile.ID);
        REGISTRY.register(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechTieredTankProfile.ID, "qz:gregtech", null, new GregTechTieredTankBinding()); IDS.add(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechTieredTankProfile.ID);
        REGISTRY.register(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechDataEndpointProfile.ID, "qz:gregtech", null, new GregTechDataEndpointBinding()); IDS.add(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechDataEndpointProfile.ID);
        REGISTRY.register(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMaintenanceProfile.ID, "qz:gregtech", null, new GregTechMaintenanceBinding()); IDS.add(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMaintenanceProfile.ID);
        REGISTRY.register(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechFluidPipeProfile.ID, "qz:gregtech", null, new GregTechFluidPipeBinding()); IDS.add(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechFluidPipeProfile.ID);
        REGISTRY.register(GregTechMetaProfiles.CIRCUIT, "qz:gregtech", null, new GregTechMetaCircuitBinding()); IDS.add(GregTechMetaProfiles.CIRCUIT);
        REGISTRY.register(GregTechMetaProfiles.INPUT_BUS, "qz:gregtech", null, new GregTechMetaInputBusBinding()); IDS.add(GregTechMetaProfiles.INPUT_BUS);
        REGISTRY.register(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechAlignmentProfile.ID, "qz:gregtech", null, new GregTechAlignmentBinding()); IDS.add(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechAlignmentProfile.ID);
        REGISTRY.register(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMultiblockProfile.ID, "qz:gregtech", null, new GregTechMultiblockBinding()); IDS.add(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMultiblockProfile.ID);
        REGISTRY.register(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechVoidProfile.ID, "qz:gregtech", null, new GregTechVoidBinding()); IDS.add(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechVoidProfile.ID);
        REGISTRY.register(GregTechHatchProfiles.APPEARANCE_ID, "qz:gregtech", null, GregTechHatchBindings.appearance()); IDS.add(GregTechHatchProfiles.APPEARANCE_ID);
        REGISTRY.register(GregTechHatchProfiles.FLUID_OUTPUT_ID, "qz:gregtech", null, GregTechHatchBindings.fluidOutput()); IDS.add(GregTechHatchProfiles.FLUID_OUTPUT_ID);
        REGISTRY.register(GregTechHatchProfiles.ITEM_OUTPUT_ID, "qz:gregtech", null, GregTechHatchBindings.itemOutput()); IDS.add(GregTechHatchProfiles.ITEM_OUTPUT_ID);
        REGISTRY.register(GregTechHatchProfiles.FLUID_INPUT_ID, "qz:gregtech", null, GregTechHatchBindings.fluidInput()); IDS.add(GregTechHatchProfiles.FLUID_INPUT_ID);
        REGISTRY.register(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechBufferProfile.ID, "qz:gregtech", null, new GregTechBufferBinding()); IDS.add(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechBufferProfile.ID);
        REGISTRY.register(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechDistributorProfile.ID, "qz:gregtech", null, new GregTechDistributorBinding()); IDS.add(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechDistributorProfile.ID);
        REGISTRY.register(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechRegulatorProfile.ID, "qz:gregtech", null, new GregTechRegulatorBinding()); IDS.add(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechRegulatorProfile.ID);
        REGISTRY.register(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechCompressedInputProfile.ID, "qz:gregtech", null, new GregTechCompressedInputBinding()); IDS.add(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechCompressedInputProfile.ID);
        REGISTRY.register(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechLongDistanceProfile.ID,"qz:gregtech",null,new GregTechLongDistanceBinding()); IDS.add(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechLongDistanceProfile.ID);
        REGISTRY.register(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechHeatSensorProfile.ID,"qz:gregtech",null,new GregTechHeatSensorBinding()); IDS.add(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechHeatSensorProfile.ID);
        REGISTRY.register(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechPHSensorProfile.ID,"qz:gregtech",null,new GregTechPHSensorBinding()); IDS.add(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechPHSensorProfile.ID);
        REGISTRY.register(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechToxicSensorProfile.ID,"qz:gregtech",null,new GregTechToxicSensorBinding()); IDS.add(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechToxicSensorProfile.ID);
        REGISTRY.register(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechNeutronSensorProfile.ID,"qz:gregtech",null,new GregTechNeutronSensorBinding()); IDS.add(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechNeutronSensorProfile.ID);
        REGISTRY.register(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMEInputProfile.ITEM_ID,"qz:gregtech",null,new GregTechMEInputBinding(true)); IDS.add(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMEInputProfile.ITEM_ID);
        REGISTRY.register(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMEInputProfile.FLUID_ID,"qz:gregtech",null,new GregTechMEInputBinding(false)); IDS.add(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMEInputProfile.FLUID_ID);
        REGISTRY.register(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMEOutputProfile.ITEM_ID,"qz:gregtech",null,new GregTechMEOutputBinding(true)); IDS.add(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMEOutputProfile.ITEM_ID);
        REGISTRY.register(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMEOutputProfile.FLUID_ID,"qz:gregtech",null,new GregTechMEOutputBinding(false)); IDS.add(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMEOutputProfile.FLUID_ID);
        REGISTRY.register(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechDataAccessProfile.ID, "qz:gregtech", null, new GregTechDataAccessBinding()); IDS.add(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechDataAccessProfile.ID);
        REGISTRY.register(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechPatternProviderProfile.ID, "qz:gregtech", null, new GregTechPatternProviderBinding()); IDS.add(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechPatternProviderProfile.ID);
        REGISTRY.register(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechChiselBusProfile.ID, "qz:gregtech", null, new GregTechChiselBusBinding()); IDS.add(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechChiselBusProfile.ID);
        REGISTRY.register(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechSolidifierProfile.ID, "qz:gregtech", null, new GregTechSolidifierBinding()); IDS.add(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechSolidifierProfile.ID);
        REGISTRY.register(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechAdvancedMufflerProfile.ID, "qz:gregtech", null, new GregTechAdvancedMufflerBinding()); IDS.add(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechAdvancedMufflerProfile.ID);
        REGISTRY.register(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMultiInputProfile.ID, "qz:gregtech", null, new GregTechMultiInputBinding()); IDS.add(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMultiInputProfile.ID);
        REGISTRY.register(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechEnergyModeProfiles.WET_ID, "qz:gregtech", null, new GregTechEnergyModeBindings(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechEnergyModeProfiles.Kind.WET)); IDS.add(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechEnergyModeProfiles.WET_ID);
        REGISTRY.register(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechEnergyModeProfiles.BUFFER_ID, "qz:gregtech", null, new GregTechEnergyModeBindings(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechEnergyModeProfiles.Kind.GTPLUS)); IDS.add(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechEnergyModeProfiles.BUFFER_ID);
        REGISTRY.register(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechEnergyModeProfiles.TRANSFORMER_ID, "qz:gregtech", null, new GregTechEnergyModeBindings(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechEnergyModeProfiles.Kind.TRANSFORMER)); IDS.add(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechEnergyModeProfiles.TRANSFORMER_ID);
        REGISTRY.register(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechAutomationFilterProfiles.FILTER_ID, "qz:gregtech", null, new GregTechAutomationFilterBinding(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechAutomationFilterProfiles.Kind.ITEM)); IDS.add(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechAutomationFilterProfiles.FILTER_ID);
        REGISTRY.register(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechAutomationFilterProfiles.TYPE_ID, "qz:gregtech", null, new GregTechAutomationFilterBinding(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechAutomationFilterProfiles.Kind.TYPE)); IDS.add(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechAutomationFilterProfiles.TYPE_ID);
        REGISTRY.register(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechAutomationFilterProfiles.RECIPE_ID, "qz:gregtech", null, new GregTechAutomationFilterBinding(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechAutomationFilterProfiles.Kind.RECIPE)); IDS.add(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechAutomationFilterProfiles.RECIPE_ID);
        REGISTRY.register(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechDigitalChestProfile.ID, "qz:gregtech", null, new GregTechDigitalChestBinding()); IDS.add(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechDigitalChestProfile.ID);
        REGISTRY.register(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechDigitalTankProfile.ID, "qz:gregtech", null, new GregTechDigitalTankBinding()); IDS.add(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechDigitalTankProfile.ID);
        REGISTRY.register(GregTechDroneProfiles.CENTRE_ID, "qz:gregtech", null, new GregTechDroneBinding(true)); IDS.add(GregTechDroneProfiles.CENTRE_ID);
        REGISTRY.register(GregTechDroneProfiles.DOWNLINK_ID, "qz:gregtech", null, new GregTechDroneBinding(false)); IDS.add(GregTechDroneProfiles.DOWNLINK_ID);
        REGISTRY.register(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechAirIntakeProfile.ID, "qz:gregtech", null, new GregTechAirIntakeBinding()); IDS.add(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechAirIntakeProfile.ID);
        REGISTRY.register(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechRackProfile.ID, "qz:gregtech", null, new GregTechRackBinding()); IDS.add(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechRackProfile.ID);
        REGISTRY.register(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechObjectHolderProfile.ID, "qz:gregtech", null, new GregTechObjectHolderBinding()); IDS.add(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechObjectHolderProfile.ID);
        REGISTRY.register(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechUncertaintyProfile.ID, "qz:gregtech", null, new GregTechUncertaintyBinding()); IDS.add(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechUncertaintyProfile.ID);
        REGISTRY.register(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechCokeProfile.ID, "qz:gregtech", null, new GregTechCokeBinding()); IDS.add(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechCokeProfile.ID);
        REGISTRY.register(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechBrickedBlastFurnaceProfile.ID, "qz:gregtech", null, new GregTechBrickedBlastFurnaceBinding()); IDS.add(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechBrickedBlastFurnaceProfile.ID);
        REGISTRY.register(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechLensProfile.ID, "qz:gregtech", null, new GregTechLensBinding()); IDS.add(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechLensProfile.ID);
        REGISTRY.register(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechExtrusionProfile.ID, "qz:gregtech", null, new GregTechExtrusionBinding()); IDS.add(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechExtrusionProfile.ID);
        REGISTRY.register(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechNameRemoverProfile.ID, "qz:gregtech", null, new GregTechNameRemoverBinding()); IDS.add(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechNameRemoverProfile.ID);
        REGISTRY.register(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechWorldAcceleratorProfile.ID, "qz:gregtech", null, new GregTechWorldAcceleratorBinding()); IDS.add(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechWorldAcceleratorProfile.ID);
        REGISTRY.register(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMonsterRepellentProfile.ID, "qz:gregtech", null, new GregTechMonsterRepellentBinding()); IDS.add(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMonsterRepellentProfile.ID);
        REGISTRY.register(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechChargingProfile.ID, "qz:gregtech", null, new GregTechChargingBinding()); IDS.add(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechChargingProfile.ID);
    }
    private GregTechMetaBindings() {}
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
                Binding binding = host.find(id).bindEntry(prototype);
                if (binding == null) continue;
                GregTechMetaProfiles.Profile profile = semantics.find(id);
                if (profile == null) throw new IllegalStateException("GT宿主profile缺少纯语义：" + id);
                for (String field : profile.sourceFields()) if (!fields.add(field)) throw new IllegalStateException("GT配置来源字段重复认领：" + field);
                for (String key : profile.resourceKeys()) if (!resources.add(key)) throw new IllegalStateException("GT配置资源重复认领：" + key);
                values.add(new Entry(id, binding, profile));
            }
            return new Snapshot(values, host.revision(), semantics, hatchContext, machineConfiguration);
        }
    }
    private static final class Entry {
        final String id;
        final Binding binding;
        final GregTechMetaProfiles.Profile profile;
        Entry(String id, Binding binding, GregTechMetaProfiles.Profile profile) { this.id = id; this.binding = binding; this.profile = profile; }
    }
    static final class Captured {
        final SemanticValue profiles, resources;
        final String problem;
        Captured(SemanticValue profiles, SemanticValue resources, String problem) { this.profiles = profiles; this.resources = resources; this.problem = problem; }
    }
    public static final class Snapshot {
        public final long hostRevision, semanticRevision;
        private final Map<String, Entry> entriesById;
        private final Collection<Entry> entries;
        private final ContentRegistry<GregTechMetaProfiles.Profile> semantics;
        private final GregTechHatchContext hatchContext;
        private final GregTechMetaContent.MachineConfigurationFacts machineConfiguration;
        private final Set<String> sourceFields;
        private final GregTechFluidContent.SingleTank singleTank;
        private final boolean singleTankConflict;
        public GregTechMetaContent.MachineConfigurationFacts machineConfiguration() { return machineConfiguration; }
        GregTechFluidContent.SingleTank singleTank() {
            if (singleTankConflict) throw new IllegalStateException("GT单罐被多个所属模块重复声明");
            return singleTank;
        }
        /** 有界来源：语义层声明消费的原生配置根。 */
        public Set<String> sourceFields() { return sourceFields; }
        public GregTechHatchContext hatchContext() { return hatchContext; }
        Snapshot(List<Entry> entries, long hostRevision, ContentRegistry<GregTechMetaProfiles.Profile> semantics, GregTechHatchContext hatchContext, GregTechMetaContent.MachineConfigurationFacts machineConfiguration) {
            this.machineConfiguration = java.util.Objects.requireNonNull(machineConfiguration);
            Map<String, Entry> indexed = new LinkedHashMap<>();
            for (Entry entry : entries) indexed.put(entry.id, entry);
            this.entriesById = Collections.unmodifiableMap(indexed);
            this.entries = entriesById.values();
            Set<String> fields = new LinkedHashSet<>();
            for (Entry entry : entries) fields.addAll(entry.profile.sourceFields());
            this.sourceFields = Collections.unmodifiableSet(fields);
            this.hostRevision = hostRevision;
            this.semantics = semantics.snapshot();
            this.semanticRevision = semantics.revision();
            this.hatchContext = hatchContext;
            GregTechFluidContent.SingleTank selected = null;
            boolean conflict = false;
            for (Entry entry : this.entries) {
                GregTechFluidContent.SingleTank own = entry.binding.singleTank();
                if (own == null) continue;
                if (selected != null) { conflict = true; break; }
                selected = own;
            }
            this.singleTank = selected;
            // 固定声明只归并一次；仍在需要单罐时报告冲突，保持其它资源路径的原有准入边界。
            this.singleTankConflict = conflict;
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
            GregTechResourceOperations result = GregTechFluidPipeBinding.operations(definition);
            if (result == null && definition.basicFluid != null) result = new club.heiqi.qz_architect.gtnh.forge.construction.GregTechBasicFluidOperations(definition.basicFluid);
            if (result != null) result = new GregTechOptionalResources(result, Collections.singleton("fluids"));
            for (Entry entry : entries) {
                GregTechResourceOperations candidate = entry.binding.resourceOperations(definition);
                if (candidate == null) continue;
                if (entry.profile.resourceKeys().isEmpty()) throw new IOException("GT资源施工能力缺少所属语义资源声明");
                if (result != null) throw new IOException("GT原型资源施工被多个固定模块接管");
                result = new GregTechOptionalResources(candidate, entry.profile.resourceKeys());
            }
            return result;
        }
        public void preflightLocalInventory(ForgeGregTechMachines.Definition definition, SemanticValue state, net.minecraft.world.World world) throws IOException {
            preflightLocalInventory(definition, state, world, null);
        }
        public void preflightLocalInventory(ForgeGregTechMachines.Definition definition, SemanticValue state, net.minecraft.world.World world, java.util.UUID actor) throws IOException {
            for (Entry entry : entries) entry.binding.preflightLocalInventory(definition, state, world, actor);
        }
        public boolean supportsLocalConfiguration(ForgeGregTechMachines.Definition definition) {
            for (Entry entry : entries) if (entry.binding.supportsLocalConfiguration(definition)) return true;
            return false;
        }
        public String localConfigurationProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) {
            // 可用性只决定路由；事实缺失也必须让所属模块交付缺口。
            for (Entry entry : entries) {
                String problem = entry.binding.localConfigurationProblem(definition, state);
                if (!problem.isEmpty()) return problem;
            }
            return "";
        }
        public boolean localConfigurationChanged(ForgeGregTechMachines.Definition definition, SemanticValue left, SemanticValue right) {
            for (Entry entry : entries) if (entry.binding.supportsLocalConfiguration(definition)
                && !java.util.Objects.equals(GregTechMetaProfiles.values(left, entry.id), GregTechMetaProfiles.values(right, entry.id))) return true;
            return false;
        }
        public SemanticValue localConfigurationRemainder(ForgeGregTechMachines.Definition definition, SemanticValue values) {
            for (Entry entry : entries) if (entry.binding.supportsLocalConfiguration(definition)) values = SemanticFields.without(values, entry.id);
            return values;
        }
        Binding binding(String id) { Entry entry = entriesById.get(id); return entry == null ? null : entry.binding; }
        boolean permitsLocalDefaultModes(ForgeGregTechMachines.Definition definition, String declaringOwner) {
            for (Entry entry : entries) if (entry.binding.permitsLocalDefaultModes(definition, declaringOwner)) return true;
            return false;
        }
        Captured capture(ForgeGregTechMachines.Definition definition, NBTTagCompound source, NBTTagCompound physical, int slots) throws IOException {
            SemanticValue profiles = SemanticValue.properties(), resources = SemanticValue.properties();
            String gap = "";
            for (Entry entry : entries) {
                // 成品资源先独立采集一次；配置关系或历史gap不能抹掉已经确认的实物所有权。
                try {
                    SemanticValue capturedResources = entry.binding.captureResources(definition, source);
                    if (capturedResources == null || capturedResources.type != SemanticValue.Type.PROPERTIES) throw new ForgeBlockContent.HostEncodingGap("GT profile资源不是compound");
                    for (String key : capturedResources.propertyValues().keySet())
                        if (!entry.profile.resourceKeys().contains(key)) throw new ForgeBlockContent.HostEncodingGap("GT binding产生未认领资源：" + key);
                    String problem = entry.profile.resourceProblem(capturedResources);
                    if (!problem.isEmpty()) throw new ForgeBlockContent.HostEncodingGap(problem);
                    for (java.util.Map.Entry<String, SemanticValue> resource : capturedResources.propertyValues().entrySet())
                        resources = SemanticFields.with(resources, resource.getKey(), resource.getValue());
                } catch (ForgeBlockContent.HostEncodingGap error) {
                    if (!gap.isEmpty()) gap += ";";
                    gap += entry.id + "/resources:" + error.getMessage();
                }
                try {
                    SemanticValue value = entry.binding.capture(definition, source, physical, slots);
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
        String nativeResourceContents(ForgeGregTechMachines.Definition definition, NBTTagCompound source) throws IOException {
            for (Entry entry : entries) {
                SemanticValue resources = entry.binding.captureResources(definition, source);
                String problem = entry.profile.resourceProblem(resources); if (!problem.isEmpty()) throw new ForgeBlockContent.HostEncodingGap(problem);
                if (!entry.profile.resourceMaterials(resources).isEmpty()) return entry.profile.resourceKeys().iterator().next();
            }
            return "";
        }
        void preflight(ForgeGregTechMachines.Definition definition, SemanticValue state, Object meta) throws IOException {
            // 旧独立/内嵌背景在同固定语义快照中归为观察，不能继续喂配置writer。
            preflightNormalized(definition, normalize(state), meta);
        }
        private void preflightNormalized(ForgeGregTechMachines.Definition definition, SemanticValue state, Object meta) throws IOException {
            machineConfiguration.preflight(state, meta);
            Binding appearance=binding(GregTechHatchProfiles.APPEARANCE_ID);
            if(appearance!=null){
                String problem=GregTechHatchBindings.requiredAppearance(definition,state);if(!problem.isEmpty())throw new ForgeBlockContent.HostEncodingGap(problem);
                SemanticValue observed=club.heiqi.qz_architect.gtnh.content.gregtech.GregTechHatchAppearance.observed(state);
                appearance.preflight(definition,observed==null?club.heiqi.qz_architect.gtnh.content.gregtech.GregTechHatchAppearance.tierDefault():observed,meta);
            }
            if (meta != null) {
                for (Entry entry : entries) {
                    if (entry.profile.resourceKeys().isEmpty()) continue;
                    SemanticValue resources = entry.binding.captureLiveResources(definition, meta);
                    for (String key : entry.profile.resourceKeys()) {
                        SemanticValue desired = club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaResources.resource(state, key);
                        if (desired != null && !desired.equals(SemanticFields.get(resources, key)))
                            throw new ForgeBlockContent.HostEncodingGap("GT所属资源更改尚无供给/返还能力：" + key);
                    }
                }
            }
            SemanticValue profiles = SemanticFields.get(state, "profiles");
            if (profiles == null) return;
            for (String id : profiles.propertyValues().keySet()) {
                Entry found = entriesById.get(id);
                if (found == null) throw new ForgeBlockContent.HostEncodingGap("GT原型未声明配置profile：" + id);
                SemanticValue value = SemanticFields.get(profiles, id);
                String problem = found.profile.validate(value, state);
                if (!problem.isEmpty()) throw new ForgeBlockContent.HostEncodingGap(problem);
                SemanticValue owned = club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaResources.owned(SemanticFields.get(state, "resources"), found.profile);
                if (!owned.propertyValues().isEmpty()) found.binding.preflightResources(definition, owned);
                found.binding.preflight(definition, value, meta);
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
            for (Entry entry : entries) {
                SemanticValue value = GregTechMetaProfiles.values(state, entry.id);
                if (value != null) entry.binding.apply(definition, value, meta, actor);
            }
        }
        void write(ForgeGregTechMachines.Definition definition, SemanticValue state, NBTTagCompound tag, boolean existing) throws IOException {
            state = normalize(state);
            preflightNormalized(definition, state, null);
            for (Entry entry : entries) {
                SemanticValue value = GregTechMetaProfiles.values(state, entry.id);
                if (value == null) continue;
                SemanticValue owned = club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaResources.owned(SemanticFields.get(state, "resources"), entry.profile);
                boolean resourceTarget = !owned.propertyValues().isEmpty();
                // 配置与存量同处一个原compound时，清配置只能清配置；缺席资源保持fresh载体资料。
                NBTTagCompound retained = new NBTTagCompound();
                if (!resourceTarget) for (String root : entry.profile.resourceSourceFields())
                    if (tag.hasKey(root)) retained.setTag(root, tag.getTag(root).copy());
                entry.binding.clearSource(entry.profile, tag);
                if (existing) entry.binding.writeExisting(definition, value, tag);
                else entry.binding.write(definition, value, tag);
                if (resourceTarget) entry.binding.writeResources(definition, owned, tag);
                else for (String root : entry.profile.resourceSourceFields()) {
                    if (retained.hasKey(root)) tag.setTag(root, retained.getTag(root));
                    else tag.removeTag(root);
                }
            }
        }
    }
}
