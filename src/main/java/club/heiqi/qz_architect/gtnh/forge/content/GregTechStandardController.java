package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.lang.reflect.Method;
import java.util.function.IntUnaryOperator;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.common.util.ForgeDirection;

/** 标准控制器的精确来源与生命周期事实；配置与姿态复用已有所属绑定。 */
final class GregTechStandardController {
    static final String MULTI = GregTechStandardControllerType.MULTI;
    private static final String ENHANCED = GregTechStandardControllerType.ENHANCED,
        EXTENDED = GregTechStandardControllerType.EXTENDED;
    final Object prototype;
    private final GregTechStandardControllerType descriptor;
    private final GregTechStandardControllerType.NativeLayout layout;
    private final Class<?> type;
    private final GregTechMetaFacts.Registry registry;
    private final Method slots, inventory;
    private final GregTechEnergyHatchFacts energyHatches;
    private final java.lang.reflect.Field structureTier;
    private final GregTechControllerOwners owners;
    private final GregTechMetaFacts.Carrier carrier;

    static boolean supported(Object prototype) { return GregTechStandardControllerType.find(prototype) != null; }
    static boolean supportedExtendedAlignment(Object prototype) {
        GregTechStandardControllerType type = GregTechStandardControllerType.find(prototype);
        return type != null && !type.baseFacingFamily();
    }
    boolean horizontalAlignment() { return descriptor.horizontalAlignment(); }
    String initialAlignmentOwner() { return GregTechControllerAlignmentDomain.initialOwner(descriptor); }
    boolean supportsInputSeparation() {
        return layout.separated;
    }
    String inputSeparationOwner() {
        return layout.separationOwner();
    }
    String voidingOwner(String name) {
        return descriptor.voidingOwner(name);
    }
    boolean restrictedVoidingChoice() {
        return descriptor.restrictedVoidingChoice();
    }
    String recipeLockOwner() {
        return descriptor.recipeLockOwner();
    }
    String maxParallelOwner() { return descriptor.maxParallelOwner; }
    IntUnaryOperator parallelCapacityByTier() { return descriptor.parallelCapacityByTier; }
    GregTechDerivedControllerCapacity.Bound bindDerivedCapacity() throws ReflectiveOperationException, IOException {
        return descriptor.derivedCapacity == null ? null : descriptor.derivedCapacity.bind(type, prototype);
    }
    boolean hasMagnetParallelCapacity() { return descriptor.hasMagnetParallelCapacity(); }
    String maxInputVoltageOwner() {
        return descriptor.maxInputVoltageOwner();
    }
    boolean gtppFamily() { return descriptor.gtppFamily(); }
    boolean hasInputSeparationFallback(NBTTagCompound source) {
        // Nano的Multi.load缺根直接读false；这里只允许缺席，不接纳显式坏根或构造默认true。
        if (descriptor.nanoModuleFamily() && !source.hasKey("inputSeparation")) return true;
        // 这些精确叶类在正式根缺席时有完整原生回退；仅搅拌机的双根缺席默认true。
        return (descriptor == GregTechStandardControllerType.GTPP_WIREMILL_LEGACY
            || descriptor == GregTechStandardControllerType.GTPP_MIXER_LEGACY
            || descriptor == GregTechStandardControllerType.GTPP_ADVANCED_EBF) && !source.hasKey("inputSeparation")
            || descriptor == GregTechStandardControllerType.GTPP_ALLOY_BLAST && source.hasKey("isBussesSeparate")
            || descriptor == GregTechStandardControllerType.MEGA_ALLOY_BLAST && !source.hasKey("inputSeparation") && source.hasKey("separateBusses");
    }
    boolean hasLegacyBatch(NBTTagCompound source) { return descriptor.gtppFamily() && source.hasKey("mUseMultiparallelMode"); }
    boolean batch(NBTTagCompound source) throws IOException {
        // 旧树场getter恒false，历史backing根也不能开启有效批处理。
        if (descriptor == GregTechStandardControllerType.GTPP_TREE_FARM_LEGACY) return false;
        return hasLegacyBatch(source) ? legacyBoolean(source, "mUseMultiparallelMode") : source.getBoolean("batchMode");
    }
    String voiding(NBTTagCompound source, String current) throws IOException {
        // Decay公开getter恒NONE、setter空操作；有效配置不等于父save保留的backing值。
        if (fixedVoidingMode()) {
            if (source.hasKey("voidingMode") && !source.hasKey("voidingMode", 8)) throw gap("衰变仓voiding来源不是STRING");
            if (!java.util.Arrays.asList("none", "item", "fluid", "all").contains(current)) throw gap("衰变仓voiding来源缺席或越界");
            return "none";
        }
        return descriptor.gtppFamily() && source.hasKey("mVoidExcess")
            ? legacyBoolean(source, "mVoidExcess") ? "all" : "none" : current;
    }
    /** 历史原生布尔按数值窄化BYTE读取，不把非0/1的合法BYTE当成损坏。 */
    private static boolean legacyBoolean(NBTTagCompound source, String key) throws IOException {
        if (!source.hasKey(key, 99)) throw gap("历史开关不是原生数值类型：" + key);
        return source.getBoolean(key);
    }
    String configurationOwner(String name) {
        return layout.owner(name);
    }
    boolean hasMachineModes() { return !descriptor.machineModes.isEmpty(); }
    boolean supportsNativeMachineModeSwitch() {
        return descriptor.supportsNativeMachineModeSwitch();
    }
    boolean fixedVoidingMode() {
        return descriptor.fixedVoidingMode();
    }
    boolean inputSeparation(NBTTagCompound source) throws IOException {
        // 固定策略由精确叶声明，UI能力仍false；原生save的backing值不代表有效策略。
        if (descriptor.fixedInputSeparation()) return true;
        // EBF的旧字段在原生load中后写覆盖inputSeparation；捕获遵循同一优先级，写出只保正式根。
        if (descriptor == GregTechStandardControllerType.BLAST && source.hasKey("isBussesSeparate")) {
            if (!source.hasKey("isBussesSeparate", 1)) throw gap("电力高炉历史输入分离开关不是BYTE");
            return source.getBoolean("isBussesSeparate");
        }
        if (descriptor == GregTechStandardControllerType.NANO_FORGE && source.hasKey("mSeparate")) {
            if (!source.hasKey("mSeparate", 1) || source.getByte("mSeparate") < 0 || source.getByte("mSeparate") > 1)
                throw gap("纳米锻炉历史输入分离开关不是BOOLEAN BYTE");
            return source.getBoolean("mSeparate");
        }
        if (descriptor == GregTechStandardControllerType.GTPP_ALLOY_BLAST && source.hasKey("isBussesSeparate"))
            return legacyBoolean(source, "isBussesSeparate");
        if ((descriptor == GregTechStandardControllerType.GTPP_WIREMILL_LEGACY
            || descriptor == GregTechStandardControllerType.GTPP_MIXER_LEGACY
            || descriptor == GregTechStandardControllerType.GTPP_ADVANCED_EBF) && !source.hasKey("inputSeparation")) {
            if (source.hasKey("isBussesSeparate")) return legacyBoolean(source, "isBussesSeparate");
            return descriptor == GregTechStandardControllerType.GTPP_MIXER_LEGACY;
        }
        // 巨型合金高炉仅在正式根缺席时读旧键，和旧EBF的后写覆盖有别。
        if (descriptor == GregTechStandardControllerType.MEGA_ALLOY_BLAST && !source.hasKey("inputSeparation"))
            return source.hasKey("separateBusses") && legacyBoolean(source, "separateBusses");
        return source.getBoolean("inputSeparation");
    }
    GregTechStandardController(Object prototype) throws ReflectiveOperationException, IOException {
        descriptor = GregTechStandardControllerType.find(prototype);
        if (descriptor == null) throw gap("未声明该精确原型");
        this.prototype = prototype;
        type = prototype.getClass();
        layout = descriptor.layout(type);
        requireParentChain();
        registry = GregTechMetaFacts.registry(prototype, type.getName(), descriptor.id, descriptor.machine, "标准控制器");
        // 库存接口的部署名为SRG；反射字符串不随生产reobf改写，沿共同库存ABI保留owner和完整签名。
        slots = GregTechInventoryAbi.size(type, GregTechMetaFacts.COMMON);
        inventory = method(type, "getRealInventory", GregTechMetaFacts.COMMON, ItemStack[].class);
        energyHatches = bindEnergyHatches();
        requireControllerSlot();
        requireNanoDefaults();
        requireItemCallbacks();
        requireBeamLifecycle();
        requireLifecycleCallbacks();
        structureTier = bindStructureTier();
        requireConstructionDefaults();
        carrier = GregTechMetaFacts.carrier(type);
        owners = new GregTechControllerOwners(carrier, "标准控制器");
        shape(prototype);
    }
    private void requireParentChain() throws IOException {
        if (!layout.parent.equals(type.getSuperclass().getName())) throw gap("精确父链变化");
        if (layout.directPowerBase) {
            if (!ENHANCED.equals(type.getSuperclass().getSuperclass().getName())) throw gap("GT++ 扩展电力父链变化");
            return;
        }
        if (descriptor.finalWaveController() && !(EXTENDED.equals(descriptor.parent) ? ENHANCED
            : "gregtech.api.metatileentity.implementations.MTETooltipMultiBlockBase").equals(type.getSuperclass().getSuperclass().getName()))
            throw gap("所属六型公共父链变化");
        if (descriptor.family != null && !descriptor.family.nextParent.equals(type.getSuperclass().getSuperclass().getName()))
            throw gap("所属控制器族公共父链变化");
        if (descriptor.drillerFamily()) {
            Class<?> base = type.getSuperclass().getSuperclass();
            if (!ENHANCED.equals(base.getSuperclass().getName())
                || !"gregtech.api.metatileentity.implementations.MTETooltipMultiBlockBase".equals(base.getSuperclass().getSuperclass().getName())
                || !MULTI.equals(base.getSuperclass().getSuperclass().getSuperclass().getName())) throw gap("钻井公共父链变化");
        }
        if ((descriptor == GregTechStandardControllerType.BLAST || descriptor == GregTechStandardControllerType.MULTI_FURNACE)
            && !EXTENDED.equals(type.getSuperclass().getSuperclass().getName()))
            throw gap("控制器公共炉体父链变化");
        if (descriptor == GregTechStandardControllerType.EXTREME_DIESEL_ENGINE_LEGACY
            && !ENHANCED.equals(type.getSuperclass().getSuperclass().getName())) throw gap("极限旧燃机公共父链变化");
        if (descriptor.steamFamily() && !EXTENDED.equals(type.getSuperclass().getSuperclass().getName()))
            throw gap("蒸汽控制器公共父链变化");
        if (descriptor.gtppFamily() && !EXTENDED.equals((descriptor.family == GregTechControllerFamily.XL_TURBINE
            ? type.getSuperclass().getSuperclass().getSuperclass() : type.getSuperclass().getSuperclass()).getName()))
            throw gap("GT++公共控制器父链变化");
    }
    private GregTechEnergyHatchFacts bindEnergyHatches() throws ReflectiveOperationException, IOException {
        if (descriptor == GregTechStandardControllerType.NANO_COMPLEX) {
            // 两个原生getter都会经filterValidMTEs删除能源舱引用，只核ABI；容量沿固定纯观察器。
            method(type, "maxEUStore", descriptor.type, long.class);
            method(type, "getMaxInputEu", EXTENDED, long.class);
            return new GregTechEnergyHatchFacts(type);
        }
        return null;
    }
    private void requireControllerSlot() throws ReflectiveOperationException, IOException {
        method(type, "isValidSlot", descriptor.validSlotOwner(), boolean.class, int.class);
        if (!usesControllerSlotForRecipe()) return;
        method(type, "getControllerSlot", MULTI, ItemStack.class);
        Method slotIndex = method(type, "getControllerSlotIndex", MULTI, int.class);
        Class<?> recipeOwner = type;
        Method recipeSlot = null;
        while (recipeOwner != null) {
            try {
                recipeSlot = recipeOwner.getDeclaredMethod("canUseControllerSlotForRecipe");
                break;
            } catch (NoSuchMethodException absent) {
                recipeOwner = recipeOwner.getSuperclass();
            }
        }
        if (recipeSlot == null || !MULTI.equals(recipeOwner.getName()) || recipeSlot.getReturnType() != boolean.class
            || !java.lang.reflect.Modifier.isProtected(recipeSlot.getModifiers()) || java.lang.reflect.Modifier.isStatic(recipeSlot.getModifiers()))
            throw gap("所属控制器真实配方槽声明变化");
        recipeSlot.setAccessible(true);
        if (!Integer.valueOf(1).equals(call(slotIndex, prototype)) || !Boolean.TRUE.equals(call(recipeSlot, prototype)))
            throw gap("所属槽1须保持原生可用配方槽；物品沿完整库存资源迁移");
    }
    private boolean usesControllerSlotForRecipe() {
        return descriptor.turbineFamily() || descriptor.nanoModuleFamily() || descriptor.drillerFamily()
            || descriptor.beamFamily() || descriptor.airFilterFamily() || descriptor.purificationFamily()
            || descriptor.specializedController() || descriptor.baseFacingFamily()
            || descriptor == GregTechStandardControllerType.NANO_COMPLEX
            || descriptor == GregTechStandardControllerType.SOLAR_FACTORY
            || descriptor == GregTechStandardControllerType.PLASMA_MIXER
            || descriptor == GregTechStandardControllerType.RESEARCH_COMPLETER
            || descriptor == GregTechStandardControllerType.STEAM_WASHER
            || descriptor == GregTechStandardControllerType.STEAM_MIXER;
    }
    private void requireNanoDefaults() throws ReflectiveOperationException, IOException {
        if (descriptor.nanoModuleFamily()) {
            // 这里只核构造默认hook，Multi.load缺根inputSeparation仍为false，不改来源解析策略。
            Method defaults = method(type, "getDefaultInputSeparationMode", descriptor.defaultNanoInputSeparationOwner(), boolean.class);
            if (!Boolean.valueOf(descriptor.defaultNanoInputSeparation()).equals(call(defaults, prototype)))
                throw gap("Nano模块构造默认输入分离变化");
        }
    }
    private void requireItemCallbacks() throws ReflectiveOperationException, IOException {
        method(type, "initDefaultModes", descriptor.itemCallbacksOwner(), void.class, NBTTagCompound.class);
        // Splitter叶将规则与私有能源写入物品；initDefaultModes仍沿Common，两个回调不能共用叶owner。
        method(type, "setItemNBT", descriptor == GregTechStandardControllerType.NANO_SPLITTER || descriptor == GregTechStandardControllerType.NANO_COMPLEX || descriptor.flotationFamily() ? descriptor.type
            : descriptor.itemCallbacksOwner(), void.class, NBTTagCompound.class);
        method(type, "allowCoverOnSide", MULTI, boolean.class, ForgeDirection.class, ItemStack.class);
        method(type, "saveNBTData", descriptor.saveOwner, void.class, NBTTagCompound.class);
        method(type, "loadNBTData", layout.loadOwner, void.class, NBTTagCompound.class);
    }
    private void requireBeamLifecycle() throws ReflectiveOperationException, IOException {
        if (descriptor.beamFamily()) {
            if (!EXTENDED.equals(type.getSuperclass().getSuperclass().getName())) throw gap("束流公共父链变化");
            // 外置packet归原生hatch；移除沿Multi虚调Beam.clearHatches，仅清本体三列表缓存。
            method(type, "clearHatches", descriptor.parent, void.class);
            Method maintenance = method(type, "getDefaultHasMaintenanceChecks", descriptor.parent, boolean.class);
            if (!Boolean.FALSE.equals(call(maintenance, prototype))) throw gap("束流默认维护策略变化");
        }
    }
    private void requireLifecycleCallbacks() throws ReflectiveOperationException, IOException {
        if (!requiresLifecycleCallbacks()) return;
        // 旧离心机与IsaMill在这两个入口只追加客户端覆盖票的生成和清理。
        boolean clientOverlay = descriptor == GregTechStandardControllerType.GTPP_CENTRIFUGE_LEGACY
            || descriptor == GregTechStandardControllerType.GTPP_ISA_MILL;
        // 太阳塔叶移除正常解绑扫描到的反射镜；首次tick仍沿Common，不视作客户端覆盖票。
        method(type, "onRemoval", removalOwner(clientOverlay), void.class);
        // 净水正常销毁注销真实主控关系；资格由独立unbound/cold资源保护先裁决。
        method(type, "onBlockDestroyed", destructionOwner(), void.class);
        method(type, "onFirstTick", firstTickOwner(clientOverlay), void.class,
            nativeClass(GregTechMetaFacts.TILE, type.getClassLoader()));
    }
    private boolean requiresLifecycleCallbacks() {
        // family已涵盖底面朝向、Nano复合体及各净水单元，不再重复匹配这些族。
        return descriptor.family != null || descriptor.gtppFamily() || descriptor.beamFamily()
            || descriptor.specializedController() || descriptor.combustionEngine() || descriptor.steamFamily()
            || descriptor == GregTechStandardControllerType.MEGA_ALLOY_BLAST
            || descriptor == GregTechStandardControllerType.FLUID_SHAPER
            || descriptor == GregTechStandardControllerType.SOLAR_FACTORY
            || descriptor == GregTechStandardControllerType.PLASMA_MIXER
            || descriptor == GregTechStandardControllerType.RESEARCH_COMPLETER
            || descriptor == GregTechStandardControllerType.PURIFICATION_PLANT
            || descriptor == GregTechStandardControllerType.HEAT_EXCHANGER;
    }
    private String removalOwner(boolean clientOverlay) {
        if (descriptor == GregTechStandardControllerType.NANO_COMPLEX) return descriptor.type;
        if (descriptor.ttFuelFamily()) return descriptor.parent;
        if (clientOverlay || descriptor == GregTechStandardControllerType.GTPP_SOLAR_TOWER) return descriptor.type;
        if (descriptor.drillerFamily()) return GregTechDrillerFacts.BASE;
        if (descriptor.airFilterFamily() || descriptor.turbineFamily() && !descriptor.modernXLTurbineFamily())
            return descriptor.parent;
        return MULTI;
    }
    private String destructionOwner() {
        if (descriptor == GregTechStandardControllerType.PURIFICATION_PLANT || descriptor == GregTechStandardControllerType.PCB_FACTORY
            || descriptor == GregTechStandardControllerType.BLACK_HOLE_COMPRESSOR
            || descriptor == GregTechStandardControllerType.SPINMATRON || descriptor == GregTechStandardControllerType.WORMHOLE)
            return descriptor.type;
        if (descriptor.family == GregTechControllerFamily.PURIFICATION_UNIT
            || descriptor.family == GregTechControllerFamily.PCB_UPGRADE || descriptor.modernXLTurbineFamily())
            return descriptor.parent;
        return GregTechMetaFacts.META;
    }
    private String firstTickOwner(boolean clientOverlay) {
        if (descriptor == GregTechStandardControllerType.BEAM_CRAFTER) return descriptor.type;
        if (descriptor.ttFuelFamily()) return descriptor.parent;
        if (clientOverlay) return descriptor.type;
        if (descriptor.airFilterFamily()) return descriptor.parent;
        if (descriptor.turbineFamily() && descriptor.family != GregTechControllerFamily.XL_TURBINE
            && !descriptor.modernXLTurbineFamily()) return descriptor.parent;
        return GregTechMetaFacts.COMMON;
    }
    private java.lang.reflect.Field bindStructureTier() throws ReflectiveOperationException, IOException {
        if (descriptor == GregTechStandardControllerType.NEUTRALIZATION_ENGINE) {
            java.lang.reflect.Field structureTier = type.getDeclaredField("structureTier");
            if (structureTier.getType() != int.class || !java.lang.reflect.Modifier.isPrivate(structureTier.getModifiers())
                || java.lang.reflect.Modifier.isStatic(structureTier.getModifiers())) throw gap("中和结构tier最近声明变化");
            structureTier.setAccessible(true);
            if (!Integer.valueOf(0).equals(read(structureTier, prototype))) throw gap("中和构造结构tier不是0");
            return structureTier;
        }
        return null;
    }
    private void requireConstructionDefaults() throws ReflectiveOperationException, IOException {
        if (descriptor.finalWaveController()) {
            method(type, "onUnload", descriptor == GregTechStandardControllerType.WORMHOLE ? descriptor.type : MULTI, void.class);
            Method maintenance = method(type, "getDefaultHasMaintenanceChecks", descriptor == GregTechStandardControllerType.ORE_FACTORY
                || descriptor == GregTechStandardControllerType.EXOFOUNDRY ? descriptor.type : MULTI, boolean.class);
            if (!Boolean.valueOf(descriptor != GregTechStandardControllerType.ORE_FACTORY && descriptor != GregTechStandardControllerType.EXOFOUNDRY).equals(call(maintenance, prototype)))
                throw gap("所属控制器构造维护默认变化");
            Method separation = method(type, "getDefaultInputSeparationMode", descriptor == GregTechStandardControllerType.EXOFOUNDRY
                ? descriptor.type : "gregtech.api.interfaces.modularui.IControllerWithOptionalFeatures", boolean.class);
            if (!Boolean.valueOf(descriptor == GregTechStandardControllerType.EXOFOUNDRY).equals(call(separation, prototype))) throw gap("所属控制器构造分离默认变化");
        }
        if (descriptor == GregTechStandardControllerType.BLACK_HOLE_COMPRESSOR) {
            Method rotation = method(type, "isRotationChangeAllowed", descriptor.type, boolean.class);
            if (!Boolean.FALSE.equals(call(rotation, prototype))) throw gap("黑洞旋转工具权限变化");
        }
        if (descriptor.steamFamily()) {
            // Multi构造会虚调Steam默认批量策略；实际getter仍属Multi，不能套用GT++历史覆盖。
            Method defaultBatch = method(type, "getDefaultBatchMode", GregTechStandardControllerType.STEAM, boolean.class);
            if (!Boolean.FALSE.equals(call(defaultBatch, prototype))) throw gap("蒸汽默认批量策略变化");
        }
    }
    void require(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        registry.published("标准控制器");
        if (definition.prototype() != prototype || definition.id != registry.id) throw gap("固定Definition身份不符");
        Object actual = meta == null ? prototype : meta;
        shape(actual);
        if (!GregTechNativeMachineIdentity.matches(registry.id, prototype, actual, registry.canonical, (String) call(registry.name, actual)))
            throw gap("固定注册原型或正常克隆命名变化");
        if (hasMachineModes()) GregTechMachineModeBinding.requireBound(definition);
    }
    void preflightRemoval(ForgeGregTechMachines.Definition definition, TileEntity tile) throws IOException {
        owners.preflightRemoval(tile, meta(definition, tile), registry.id, definition.baseType);
    }
    void prepareNew(ForgeGregTechMachines.Definition definition, TileEntity tile, EntityPlayer actor) throws IOException {
        owners.prepareNew(tile, meta(definition, tile), registry.id, definition.baseType, actor);
    }
    private Object meta(ForgeGregTechMachines.Definition definition, TileEntity tile) throws IOException {
        if (tile == null || tile.getClass() != carrier.carrierType) throw gap("归属载体精确类变化");
        Object meta = call(carrier.meta, tile);
        require(definition, meta);
        if (!carrier.identity(meta, tile, registry.id)) throw gap("归属载体与固定原型双向身份不符");
        return meta;
    }
    private void shape(Object meta) throws IOException {
        if (meta == null || meta.getClass() != type || !Integer.valueOf(2).equals(call(slots, meta))) throw gap("精确类或两槽布局变化");
        if (energyHatches != null) pureEnergyCapacity(meta);
        if (structureTier != null) {
            int tier = (Integer) read(structureTier, meta);
            if (tier != 0 && tier != -1) throw gap("中和结构tier已保留；首版仅恢复构造态0或正常未成形-1，形成结构缓存没有配置writer");
        }
        Object items = call(inventory, meta);
        if (!(items instanceof ItemStack[]) || ((ItemStack[]) items).length != 2) throw gap("两槽backing变化");
        if (descriptor == GregTechStandardControllerType.INDUSTRIAL_CHISEL)
            for (ItemStack item : (ItemStack[]) items) if (item != null) throw gap("工业复印机的两个保留槽不能重建或移除实物");
    }
    long pureEnergyCapacity(Object meta) throws IOException {
        if (energyHatches == null || meta == null || meta.getClass() != type) throw gap("未声明纯观察容量的精确控制器");
        // maxEUStore没有独立缓存；按现场能源舱的安全EU总量执行原生long乘法，不钳制溢出。
        return 60L * energyHatches.totalEu(meta) * 20L;
    }
    private static IOException gap(String detail) { return GregTechMetaFacts.gap("GT标准控制器：" + detail); }
}
