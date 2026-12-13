package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.function.IntUnaryOperator;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMultiblockProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechRecipeLockProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 已核控制器的标准配置；内容族沿固定Binding分派，运行资料交原生命周期。 */
public final class GregTechMultiblockBinding implements GregTechMetaBindings.Binding {
    private static final String MULTI = "gregtech.api.metatileentity.implementations.MTEMultiBlockBase";
    private static final GregTechMultiblockProfile PROFILE = new GregTechMultiblockProfile();
    private static final String[] FEATURES = {"supportsBatchMode", "supportsVoidProtection", "supportsSingleRecipeLocking", "supportsPowerPanel"};
    private static final String[] CONFIGURATION = {"inputSeparation", "batchMode", "mLockedToSingleRecipe", "voidingMode", "voidExcess",
        "alwaysMaxParallel", "powerPanelMaxParallel", "makePowerfailEvents", "isBussesSeparate", "mSeparate",
        "separateBusses", "mVoidExcess", "mUseMultiparallelMode"};
    private volatile Access access;
    private final boolean centre;
    private final Object fixedPrototype;
    public GregTechMultiblockBinding() { this(false); }
    GregTechMultiblockBinding(boolean centre) { this.centre = centre; fixedPrototype = null; }
    private GregTechMultiblockBinding(Object prototype) { centre = false; fixedPrototype = prototype; }
    @Override public GregTechCoverContent.SidePolicy coverSidePolicy(Object prototype) {
        return GregTechStandardController.supported(prototype) || GregTechAlignmentBinding.isVacuum(prototype)
            ? GregTechCoverContent.standardControllerSidePolicy(prototype) : null;
    }
    @Override public boolean retainsSourceEvidence(String root) {
        return GregTechStandardControllerType.find(fixedPrototype) == GregTechStandardControllerType.NEUTRALIZATION_ENGINE && "structureTier".equals(root);
    }
    @Override public boolean requiresConfiguration() { return true; }
    @Override public GregTechConfiguration.Declaration configurationDeclaration() {
        if (fixedPrototype == null) return null;
        GregTechStandardControllerType type = GregTechStandardControllerType.find(fixedPrototype);
        // 同MTE直配与原生两阶段新载体恢复分开；Steam两台须与所属模式/revision声明共同许可空载体。
        return new GregTechConfiguration.Declaration(java.util.Arrays.asList(GregTechMultiblockProfile.ID, type.poseProfileId()),
            java.util.Arrays.asList("facing", "color", "work_allowed"), GregTechControllerAnimationCodec.descriptor(fixedPrototype) != null
                || GregTechTurbineFittingCodec.descriptor(fixedPrototype) != null || GregTechDrillerFacts.descriptor(fixedPrototype) != null
                || type == GregTechStandardControllerType.STEAM_WASHER || type == GregTechStandardControllerType.STEAM_MIXER
                || type != null && type.airFilterFamily() || type == GregTechStandardControllerType.PLASMA_MIXER
                || type == GregTechStandardControllerType.NANO_SPLITTER || type == GregTechStandardControllerType.NANO_COMPLEX
                || type == GregTechStandardControllerType.NANO_BOARD_PROCESSOR || type != null && (type.baseFacingFamily() || type.beamFamily()) || type != null && (type.purificationFamily() || type.specializedController()),
            java.util.EnumSet.of(GregTechConfiguration.Role.RESTORE_PLACEMENT, GregTechConfiguration.Role.RESTORE_FINAL));
    }
    @Override public boolean supportsCreativeDirectConfiguration(ForgeGregTechMachines.Definition definition) {
        return fixedPrototype != null && definition != null && definition.prototype() == fixedPrototype
            && definition.profiles.binding(GregTechMultiblockProfile.ID) == this;
    }
    @Override public boolean requiredFor(Object prototype) {
        return GregTechStandardController.supported(prototype) || GregTechCokeConfigurationBinding.supported(prototype) || (centre ? GregTechDroneBinding.isCentre(prototype) : GregTechAlignmentBinding.isVacuum(prototype));
    }
    @Override public boolean probe(Object prototype) {
        if (GregTechCokeConfigurationBinding.supported(prototype) || GregTechStandardController.supported(prototype)) return true;
        if (!(centre ? GregTechDroneBinding.isCentre(prototype) : GregTechAlignmentBinding.isVacuum(prototype))) return false;
        try { access(prototype); return true; } catch (IOException unavailable) { return false; }
    }
    @Override public GregTechMetaBindings.Binding bindEntry(Object prototype) {
        if (GregTechStandardController.supported(prototype)) return new GregTechMultiblockBinding(prototype);
        return GregTechCokeConfigurationBinding.supported(prototype) ? GregTechCokeConfigurationBinding.multiblock(prototype)
            : GregTechMetaBindings.Binding.super.bindEntry(prototype);
    }
    @Override public GregTechMetaBindings.Binding bindRequiredEntry(Object prototype, GregTechMetaBindings.Binding operation) {
        if (GregTechStandardControllerType.find(prototype) != GregTechStandardControllerType.NANO_COMPLEX)
            return GregTechMetaBindings.Binding.super.bindRequiredEntry(prototype, operation);
        return operation instanceof GregTechMultiblockBinding && ((GregTechMultiblockBinding) operation).fixedPrototype == prototype
            ? operation : new GregTechMultiblockBinding(prototype);
    }
    long pureEnergyCapacity(ForgeGregTechMachines.Definition definition) throws IOException {
        if (fixedPrototype == null || definition.prototype() != fixedPrototype
            || definition.profiles.requiredBinding(GregTechMultiblockProfile.ID) != this
            || GregTechStandardControllerType.find(fixedPrototype) != GregTechStandardControllerType.NANO_COMPLEX)
            throw gap("纯容量来源固定用途变化");
        Access abi = access(fixedPrototype);
        abi.controller.require(definition, null);
        return abi.controller.pureEnergyCapacity(fixedPrototype);
    }
    @Override public void preflightCarrierRemoval(ForgeGregTechMachines.Definition definition, TileEntity tile) throws IOException {
        Access abi = access(definition.prototype());
        if (abi.controller != null) {
            abi.controller.preflightRemoval(definition, tile);
        } else if (abi.vacuumOwners != null) {
            abi.vacuumOwners.preflightRemoval(tile, abi.vacuumMeta(tile), definition.id, definition.baseType);
        }
    }
    @Override public void prepareNewCarrier(ForgeGregTechMachines.Definition definition, TileEntity tile,
        net.minecraft.entity.player.EntityPlayer actor) throws IOException {
        Access abi = access(definition.prototype());
        if (abi.controller != null) {
            abi.controller.prepareNew(definition, tile, actor);
        } else if (abi.vacuumOwners != null) {
            abi.vacuumOwners.prepareNew(tile, abi.vacuumMeta(tile), definition.id, definition.baseType, actor);
        }
    }
    @Override public boolean localFluidSource(ForgeGregTechMachines.Definition definition, String root) {
        return !root.startsWith("mOutputItem") && !root.startsWith("mOutputFluid");
    }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound source, NBTTagCompound physical, int slots) throws IOException {
        Access abi = access(definition.prototype());
        if (GregTechStandardControllerType.find(definition.prototype()) == GregTechStandardControllerType.NEUTRALIZATION_ENGINE
            && (!source.hasKey("structureTier", 1) || source.getByte("structureTier") != 0 && source.getByte("structureTier") != -1))
            throw gap("中和结构tier来源已保留；首版仅恢复BYTE构造态0或正常未成形-1");
        if (slots != 2) throw gap("GT首控制器需要两个实物槽");
        for (String key : new String[] {"alwaysMaxParallel", "makePowerfailEvents"})
            if (!source.hasKey(key, 1)) throw gap("GT标准来源缺少明确开关：" + key);
        if (!source.hasKey("inputSeparation", 1) && !(abi.controller != null && abi.controller.hasInputSeparationFallback(source)))
            throw gap("GT标准来源缺少明确开关：inputSeparation");
        if (!source.hasKey("batchMode", 1) && !(abi.controller != null && abi.controller.hasLegacyBatch(source)))
            throw gap("GT标准来源缺少明确开关：batchMode");
        // 原生save仅在支持配方锁时写该根；无此能力的型号允许缺席，显式来源仍须是BYTE及默认值。
        if (!centre && (abi.controller == null || abi.features.get("supportsSingleRecipeLocking") || source.hasKey("mLockedToSingleRecipe"))
            && !source.hasKey("mLockedToSingleRecipe", 1)) throw gap("GT标准来源缺少明确开关：mLockedToSingleRecipe");
        if (!source.hasKey("powerPanelMaxParallel", 3)) throw gap("GT标准来源缺少明确并行上限");
        String voiding = source.hasKey("voidingMode", 8) ? source.getString("voidingMode")
            : source.hasKey("voidExcess", 1) ? source.getBoolean("voidExcess") ? "all" : "none" : null;
        if (abi.controller != null) voiding = abi.controller.voiding(source, voiding);
        if (voiding == null) throw gap("GT来源缺少明确voiding模式");
        boolean separated = abi.controller == null ? source.getBoolean("inputSeparation") : abi.controller.inputSeparation(source);
        boolean locked = source.hasKey("mLockedToSingleRecipe") ? source.getBoolean("mLockedToSingleRecipe")
            : abi.controller != null && "next_recipe".equals(SemanticFields.text(abi.defaults, "recipe_lock"));
        boolean batch = abi.controller == null ? source.getBoolean("batchMode") : abi.controller.batch(source);
        SemanticValue value = values(separated, batch, locked, voiding,
            source.getBoolean("alwaysMaxParallel"), source.getInteger("powerPanelMaxParallel"), source.getBoolean("makePowerfailEvents"));
        if (source.hasKey(GregTechRecipeLockProfile.SOURCE_CHECK)) {
            if (!supportsExact(abi)) throw gap("该控制器的具体锁来源尚未准入");
            Object map = GregTechMachineModeBinding.resolveRecipeMapForLock(definition, null, source);
            value = SemanticFields.with(value, "recipe_lock", GregTechRecipeLockBinding.capture(map, source, locked));
        }
        preflight(definition, value, null);
        return value;
    }
    @Override public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException {
        String problem = PROFILE.validate(value);
        if (!problem.isEmpty()) throw gap(problem);
        Access abi = access(definition.prototype());
        if (abi.controller != null) abi.controller.require(definition, meta);
        if (!abi.inputSeparation && (abi.controller == null ? SemanticFields.flag(value, "input_separation")
            : !SemanticFields.get(value, "input_separation").equals(SemanticFields.get(abi.defaults, "input_separation"))))
            throw gap("该控制器输入分离只接受原生固定默认配置");
        if (centre && (!"disabled".equals(SemanticFields.text(value, "recipe_lock")) || SemanticFields.flag(value, "batch")
            || !abi.defaultVoiding.equals(SemanticFields.text(value, "voiding")))) throw gap("GT中心只接受原公开能力支持的模式及固定默认voiding");
        if (GregTechRecipeLockProfile.isExact(SemanticFields.get(value, "recipe_lock")) && !supportsExact(abi))
            throw gap("该控制器未准入具体配方锁");
        if (abi.controller != null) {
            if (abi.controller.fixedVoidingMode() && !abi.defaultVoiding.equals(SemanticFields.text(value, "voiding")))
                throw gap("该控制器有效voiding由原生getter固定，不能通过空setter切换");
            if (!abi.features.get("supportsBatchMode") && !SemanticFields.get(value, "batch").equals(SemanticFields.get(abi.defaults, "batch")))
                throw gap("该控制器批处理只接受原生默认配置");
            if (!abi.features.get("supportsSingleRecipeLocking") && !SemanticFields.get(value, "recipe_lock").equals(SemanticFields.get(abi.defaults, "recipe_lock")))
                throw gap("该控制器配方锁只接受原生默认配置");
            if (!abi.features.get("supportsVoidProtection") && !abi.defaultVoiding.equals(SemanticFields.text(value, "voiding"))
                && !(abi.controller.restrictedVoidingChoice() && abi.allowedVoiding.contains(abi.voiding.get(SemanticFields.text(value, "voiding")))))
                throw gap("该控制器voiding只接受原生默认模式");
            if (!abi.features.get("supportsPowerPanel") && (!SemanticFields.get(value, "parallel").equals(SemanticFields.get(abi.defaults, "parallel"))
                || !SemanticFields.get(value, "powerfail_events").equals(SemanticFields.get(abi.defaults, "powerfail_events"))))
                throw gap("该控制器电力面板只接受原生默认配置");
        }
        int limit = SemanticFields.integer(SemanticFields.get(value, "parallel"), "limit", -1);
        // 无面板且处理容量固定0时，上方仍严格要求默认parallel/powerfail；不能拿运行0压低配置下限1。
        if (abi.fixedParallelCapacity != null && !abi.fixedZeroWithoutPanel() && limit > abi.fixedParallelCapacity)
            throw gap("目标并行上限超过首控制器固定能力");
        // 原生load对菜单外值回退至固定default；默认ALL和GUI仅NONE可以同时合法，不能丢弃真实存档意图。
        if (!abi.allowedVoiding.contains(abi.voiding.get(SemanticFields.text(value, "voiding")))
            && !abi.defaultVoiding.equals(SemanticFields.text(value, "voiding"))) throw gap("目标voiding模式未准入该控制器");
        if (meta != null) {
            if (meta.getClass() != abi.type) throw gap("GT现场不是已核控制器类");
            requireFeatures(abi, meta);
        }
    }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException {
        preflight(definition, value, meta);
        Access abi = access(definition.prototype());
        // 所属能力决定输入分离是否开放；公开setter只请求本机配方检查，不立即构造结构。
        SemanticValue current = observeConfiguration(definition, meta, value);
        // 所有setter之前先裁决；菜单外default只做同值恢复，新载体默认由正常构造/load负责。
        if (different(value, current, "voiding") && !abi.allowedVoiding.contains(abi.voiding.get(SemanticFields.text(value, "voiding"))))
            throw gap("原生默认voiding只支持同值恢复");
        if (abi.inputSeparation && different(value, current, "input_separation")) call(abi.methods.get("setInputSeparation"), meta, SemanticFields.flag(value, "input_separation"));
        if (different(value, current, "batch")) call(abi.methods.get("setBatchMode"), meta, SemanticFields.flag(value, "batch"));
        if (different(value, current, "recipe_lock")) {
            if (supportsExact(abi)) GregTechRecipeLockBinding.apply(meta, SemanticFields.get(value, "recipe_lock"));
            else call(abi.methods.get("setRecipeLocking"), meta, "next_recipe".equals(SemanticFields.text(value, "recipe_lock")));
        }
        if (different(value, current, "voiding")) call(abi.methods.get("setVoidingMode"), meta, abi.voiding.get(SemanticFields.text(value, "voiding")));
        SemanticValue parallel = SemanticFields.get(value, "parallel"), oldParallel = SemanticFields.get(current, "parallel");
        if (different(parallel, oldParallel, "limit")) call(abi.methods.get("setPowerPanelMaxParallel"), meta, SemanticFields.integer(parallel, "limit", -1));
        if (different(parallel, oldParallel, "use_maximum")) call(abi.methods.get("setAlwaysMaxParallel"), meta, SemanticFields.flag(parallel, "use_maximum"));
        if (different(value, current, "powerfail_events")) call(abi.methods.get("setPowerfailEventCreationStatus"), meta, SemanticFields.flag(value, "powerfail_events"));
        if (!value.equals(observeConfiguration(definition, meta, value))) throw gap("GT标准多方块模式公开getter读回不符");
    }
    private static boolean different(SemanticValue wanted, SemanticValue current, String key) {
        return !java.util.Objects.equals(SemanticFields.get(wanted, key), SemanticFields.get(current, key));
    }
    /** 只清本profile配置及旧别名；同TE的周期/历史/维修/诊断保持原现场。 */
    @Override public void clearSource(GregTechMetaProfiles.Profile profile, NBTTagCompound tag) {
        for (String key : CONFIGURATION) tag.removeTag(key);
    }
    @Override public void write(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) throws IOException {
        preflight(definition, value, null);
        tag.removeTag("isBussesSeparate");
        // 纳米锻炉叶load在父load之后读取旧别名，写出须清除以免覆盖正式输入分离值。
        tag.removeTag("mSeparate");
        // GT++父load在正式根后应用历史开关；写出必须清理已提升的旧别名。
        tag.removeTag("mVoidExcess"); tag.removeTag("mUseMultiparallelMode"); tag.removeTag("separateBusses");
        tag.setBoolean("inputSeparation", SemanticFields.flag(value, "input_separation")); tag.setBoolean("batchMode", SemanticFields.flag(value, "batch"));
        tag.setBoolean("mLockedToSingleRecipe", GregTechRecipeLockProfile.isEnabled(SemanticFields.get(value, "recipe_lock")));
        tag.removeTag(GregTechRecipeLockProfile.SOURCE_CHECK);
        tag.removeTag("voidExcess");
        tag.setString("voidingMode", SemanticFields.text(value, "voiding"));
        SemanticValue parallel = SemanticFields.get(value, "parallel");
        tag.setBoolean("alwaysMaxParallel", SemanticFields.flag(parallel, "use_maximum")); tag.setInteger("powerPanelMaxParallel", SemanticFields.integer(parallel, "limit", -1));
        tag.setBoolean("makePowerfailEvents", SemanticFields.flag(value, "powerfail_events"));
        // 运行资料不回放或重置；fullnew由共同宿主清空来源骨架，sameTE沿原现场继续。
    }
    public void preflightState(ForgeGregTechMachines.Definition definition, SemanticValue state, Object meta) throws IOException { preflight(definition, GregTechMetaProfiles.values(state, GregTechMultiblockProfile.ID), meta); }
    private static boolean supportsExact(Access abi) {
        return abi.controller != null && Boolean.TRUE.equals(abi.features.get("supportsSingleRecipeLocking"));
    }
    @Override public SemanticValue observeConfiguration(ForgeGregTechMachines.Definition definition, Object meta, SemanticValue value) throws IOException {
        Access abi = access(definition.prototype());
        SemanticValue observed = read(abi, meta);
        return supportsExact(abi) ? SemanticFields.with(observed, "recipe_lock", GregTechRecipeLockBinding.observe(meta)) : observed;
    }
    @Override public void preflightTarget(ForgeGregTechMachines.Definition definition, SemanticValue state) throws IOException {
        prepareExactLock(definition, state, null);
    }
    @Override public void writeTarget(ForgeGregTechMachines.Definition definition, SemanticValue state, NBTTagCompound tag) throws IOException {
        prepareExactLock(definition, state, tag);
    }
    private static void prepareExactLock(ForgeGregTechMachines.Definition definition, SemanticValue state, NBTTagCompound tag) throws IOException {
        SemanticValue lock = SemanticFields.get(GregTechMetaProfiles.values(state, GregTechMultiblockProfile.ID), "recipe_lock");
        if (!GregTechRecipeLockProfile.isExact(lock)) return;
        SemanticValue mode = GregTechMetaProfiles.values(state, club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMachineModeProfile.ID);
        Object map = GregTechMachineModeBinding.resolveRecipeMapForLock(definition, mode, null);
        if (tag == null) GregTechRecipeLockBinding.preflight(map, lock);
        else GregTechRecipeLockBinding.write(map, lock, tag);
    }
    private static SemanticValue read(Access abi, Object meta) throws IOException {
        Object mode = call(abi.methods.get("getVoidingMode"), meta);
        String name = null;
        for (Map.Entry<String, Object> entry : abi.voiding.entrySet()) if (entry.getValue() == mode) name = entry.getKey();
        if (name == null) throw gap("GT现场voiding模式超出固定映射");
        return values((Boolean) call(abi.methods.get("isInputSeparationEnabled"), meta), (Boolean) call(abi.methods.get("isBatchModeEnabled"), meta),
            (Boolean) call(abi.methods.get("isRecipeLockingEnabled"), meta), name, (Boolean) call(abi.methods.get("isAlwaysMaxParallel"), meta),
            ((Number) call(abi.methods.get("getPowerPanelMaxParallel"), meta)).intValue(), (Boolean) call(abi.methods.get("makesPowerfailEvents"), meta));
    }
    // 原生缺字段load会保存raw 0；GUI有效并行至少为1，捕获和现场读回统一使用这个配置值。
    private static SemanticValue values(boolean separated, boolean batch, boolean lock, String voiding, boolean maximum, int limit, boolean events) {
        return SemanticValue.properties(SemanticValue.property("input_separation", SemanticValue.bool(separated)), SemanticValue.property("batch", SemanticValue.bool(batch)),
            SemanticValue.property("recipe_lock", SemanticValue.text(lock ? "next_recipe" : "disabled")), SemanticValue.property("voiding", SemanticValue.text(voiding)),
            SemanticValue.property("parallel", SemanticValue.properties(SemanticValue.property("use_maximum", SemanticValue.bool(maximum)), SemanticValue.property("limit", SemanticValue.intValue(limit == 0 ? 1 : limit)))),
            SemanticValue.property("powerfail_events", SemanticValue.bool(events)));
    }
    private Access access(Object prototype) throws IOException {
        if (fixedPrototype != null ? prototype != fixedPrototype || !GregTechStandardController.supported(prototype)
            : !(centre ? GregTechDroneBinding.isCentre(prototype) : GregTechAlignmentBinding.isVacuum(prototype))) throw gap("标准多方块未准入该固定精确原型");
        Access current = access;
        if (current != null && current.type == prototype.getClass()) return current;
        synchronized (this) {
            if (access == null) {
                try { access = new Access(prototype, centre); }
                catch (ReflectiveOperationException | LinkageError unavailable) { throw GregTechAbi.expectedGap("GT标准多方块公开ABI未准入：" + unavailable.getClass().getSimpleName() + ": " + unavailable.getMessage(), unavailable); }
                catch (IOException unavailable) {
                    GregTechAbi.expectedFailure(unavailable);
                    if (fixedPrototype != null) throw GregTechAbi.expectedGap("GT标准控制器模式能力缺口", unavailable);
                    throw unavailable;
                }
            }
            if (access.type != prototype.getClass()) throw gap("GT控制器ClassLoader已变化，需要新binding快照");
            return access;
        }
    }
    private static final class Access {
        final Class<?> type;
        final GregTechStandardController controller;
        final GregTechMetaFacts.Carrier vacuumCarrier;
        final GregTechControllerOwners vacuumOwners;
        final Map<String, Method> methods;
        final Map<String, Object> voiding;
        final Set<Object> allowedVoiding;
        final Map<String, Boolean> features;
        final SemanticValue defaults;
        final String defaultVoiding;
        final Integer fixedParallelCapacity;
        final IntUnaryOperator parallelCapacityByTier;
        final GregTechDerivedControllerCapacity.Bound derivedCapacity;
        final Method voltageTier;
        final boolean centre, inputSeparation;
        private Object vacuumMeta(TileEntity tile) throws IOException {
            if (tile == null || tile.getClass() != vacuumCarrier.carrierType) throw gap("真空冷冻机载体类型变化");
            Object meta = call(vacuumCarrier.meta, tile);
            if (meta == null || meta.getClass() != type) throw gap("真空冷冻机控制器类型变化");
            return meta;
        }

        Access(Object prototype, boolean centre) throws ReflectiveOperationException, IOException {
            type = prototype.getClass(); this.centre = centre;
            controller = GregTechStandardController.supported(prototype) ? new GregTechStandardController(prototype) : null;
            // 真空冷冻机独立绑定姿态和模式。最终替换会拆除首阶段载体，停电追踪此时已需要所有者 UUID。
            vacuumCarrier = GregTechAlignmentBinding.isVacuum(prototype) ? GregTechMetaFacts.carrier(type) : null;
            vacuumOwners = vacuumCarrier == null ? null : new GregTechControllerOwners(vacuumCarrier, "真空冷冻机");
            inputSeparation = controller != null && controller.supportsInputSeparation();
            parallelCapacityByTier = controller == null ? null : controller.parallelCapacityByTier();
            derivedCapacity = controller == null ? null : controller.bindDerivedCapacity();
            String utility = "gregtech.api.util.GTUtility";
            voltageTier = parallelCapacityByTier == null ? null
                : staticMethod(Class.forName(utility, false, type.getClassLoader()), "getTier", utility, byte.class, long.class);
            Map<String, Method> entries = new HashMap<>();
            for (String name : new String[] {"isInputSeparationEnabled", "isBatchModeEnabled", "isRecipeLockingEnabled", "getVoidingMode", "isAlwaysMaxParallel", "getPowerPanelMaxParallel", "makesPowerfailEvents", "getMaxParallelRecipes", "supportsInputSeparation", "supportsBatchMode", "supportsVoidProtection", "supportsSingleRecipeLocking", "supportsMachineModeSwitch", "supportsPowerPanel"}) entries.put(name, type.getMethod(name));
            if (controller != null) entries.put("getAllowedVoidingModes", type.getMethod("getAllowedVoidingModes"));
            if (parallelCapacityByTier != null) entries.put("getMaxInputVoltage", type.getMethod("getMaxInputVoltage"));
            for (String name : new String[] {"setInputSeparation", "setBatchMode", "setRecipeLocking", "setAlwaysMaxParallel", "setPowerfailEventCreationStatus"}) entries.put(name, type.getMethod(name, boolean.class));
            entries.put("setPowerPanelMaxParallel", type.getMethod("setPowerPanelMaxParallel", int.class));
            Class<?> mode = Class.forName("gregtech.api.enums.VoidingMode", false, type.getClassLoader());
            entries.put("setVoidingMode", type.getMethod("setVoidingMode", mode));
            for (Map.Entry<String, Method> entry : entries.entrySet()) {
                requireMethodDeclaration(entry, mode);
            }
            methods = Collections.unmodifiableMap(entries);
            Map<String, Object> modes = new HashMap<>();
            for (Object value : mode.getEnumConstants()) modes.put((String) mode.getField("name").get(value), value);
            if (modes.size() != 4 || !modes.keySet().containsAll(java.util.Arrays.asList("none", "item", "fluid", "all"))) throw gap("GT命名voiding枚举变化");
            voiding = Collections.unmodifiableMap(modes);
            allowedVoiding = controller == null ? Collections.unmodifiableSet(new LinkedHashSet<>(modes.values())) : readAllowedVoiding(prototype);
            // 265 IVoidable：不支持void protection时默认VOID_ALL；allowed仍可含四种值，本首链仅开放原型默认。
            // 固定原型默认事实，避免把“无保护”误判为VOID_NONE；正式none/all始终保持区别。
            defaultVoiding = readDefaultVoiding(prototype, mode, modes);
            // 型号资格与用途共同固定；先固定面板能力，再区分实际处理容量与独立配置上限。
            Map<String, Boolean> supported = new HashMap<>();
            if (controller != null) for (String name : FEATURES) supported.put(name, (Boolean) call(methods.get(name), prototype));
            features = Collections.unmodifiableMap(supported);
            // 磁体舱容量随真实库存变化，且原生getter刷新磁体缓存。蓝图只读写独立的面板配置。
            boolean magnetParallel = controller != null && controller.hasMagnetParallelCapacity();
            fixedParallelCapacity = parallelCapacityByTier == null && derivedCapacity == null && !magnetParallel ? parallelCapacity(prototype) : null;
            // 固定负容量始终拒绝；只有精确声明的无面板控制器可返回0，真实getter不伪装成1。
            if (fixedParallelCapacity != null && (controller == null ? fixedParallelCapacity != 1
                : fixedParallelCapacity < 1 && !fixedZeroWithoutPanel())) throw gap("GT控制器并行能力变化");
            defaults = controller == null ? null : read(this, prototype);
            requireFeatures(this, prototype);
        }

        private void requireMethodDeclaration(Map.Entry<String, Method> entry, Class<?> mode) throws IOException {
            String name = entry.getKey();
            Method method = entry.getValue();
            if (!method.getDeclaringClass().getName().equals(methodOwner(name)))
                throw gap("GT控制器公开方法声明者变化：" + name);
            // 旧真空与无人机控制器只沿既有owner核验；完整方法形态属于标准控制器声明。
            if (controller != null && (method.getReturnType() != methodResult(name, mode)
                || java.lang.reflect.Modifier.isStatic(method.getModifiers())))
                throw gap("GT控制器公开方法返回值或调用形态变化：" + name);
        }

        private String methodOwner(String name) {
            if (centre && name.equals("supportsSingleRecipeLocking")) return GregTechDroneBinding.CENTRE;
            if (controller != null) {
                switch (name) {
                    case "supportsInputSeparation": return controller.inputSeparationOwner();
                    case "isRecipeLockingEnabled": return controller.recipeLockOwner();
                    case "getVoidingMode":
                    case "setVoidingMode": return controller.voidingOwner(name);
                    case "getMaxParallelRecipes": return controller.maxParallelOwner();
                    case "getMaxInputVoltage":
                        if (parallelCapacityByTier != null) return controller.maxInputVoltageOwner();
                        break;
                    case "supportsBatchMode":
                    case "supportsVoidProtection":
                    case "supportsSingleRecipeLocking":
                    case "supportsPowerPanel":
                    case "isBatchModeEnabled":
                    case "isInputSeparationEnabled":
                    case "getAllowedVoidingModes":
                    case "supportsMachineModeSwitch": return controller.configurationOwner(name);
                    default: break;
                }
            }
            if (!centre && (name.equals("supportsBatchMode") || name.equals("supportsVoidProtection")))
                return controller == null ? GregTechAlignmentBinding.VACUUM : type.getName();
            return MULTI;
        }

        private static Class<?> methodResult(String name, Class<?> mode) {
            if (name.startsWith("set")) return void.class;
            switch (name) {
                case "getVoidingMode": return mode;
                case "getAllowedVoidingModes": return Set.class;
                case "getMaxInputVoltage": return long.class;
                case "getPowerPanelMaxParallel":
                case "getMaxParallelRecipes": return int.class;
                default: return boolean.class;
            }
        }

        boolean fixedZeroWithoutPanel() {
            return controller != null && fixedParallelCapacity != null && fixedParallelCapacity == 0
                && !features.get("supportsPowerPanel");
        }

        int parallelCapacity(Object meta) throws IOException {
            int capacity = ((Number) call(methods.get("getMaxParallelRecipes"), meta)).intValue();
            if (parallelCapacityByTier != null) {
                // 额定容量随能源舱变化。面板保存上限独立，是否参与配方运行由各原生控制器决定。
                long voltage = ((Number) call(methods.get("getMaxInputVoltage"), meta)).longValue();
                int tier = ((Number) call(voltageTier, null, voltage)).intValue();
                if (tier < 0 || capacity != parallelCapacityByTier.applyAsInt(tier)) throw gap("GT控制器现场并行容量偏离固定电压公式");
            }
            return capacity;
        }

        Set<Object> readAllowedVoiding(Object meta) throws IOException {
            Object values = call(methods.get("getAllowedVoidingModes"), meta);
            if (!(values instanceof Set<?>) || ((Set<?>) values).isEmpty()) throw gap("GT控制器允许voiding集合缺席或为空");
            Set<Object> allowed = new LinkedHashSet<>((Set<?>) values);
            if (!voiding.values().containsAll(allowed)) throw gap("GT控制器允许voiding集合超出固定命名域");
            return Collections.unmodifiableSet(allowed);
        }

        private String readDefaultVoiding(Object prototype, Class<?> mode, Map<String, Object> modes)
            throws ReflectiveOperationException, IOException {
            Method defaults = method(type, "getDefaultVoidingMode", controller == null
                ? "gregtech.api.interfaces.tileentity.IVoidable" : controller.voidingOwner("getDefaultVoidingMode"), mode);
            Object originalDefault = call(defaults, prototype);
            String defaultName = null;
            for (Map.Entry<String, Object> entry : modes.entrySet()) {
                if (entry.getValue() == originalDefault) {
                    defaultName = entry.getKey();
                }
            }
            if (defaultName == null) {
                throw gap("GT控制器默认voiding不在固定命名域");
            }
            return defaultName;
        }
    }
    /** 仅核玩家配置的能力开关；维修、涡轮与消声运行字段不参与准入。 */
    private static void requireFeatures(Access abi, Object meta) throws IOException {
        if (abi.derivedCapacity != null) abi.derivedCapacity.require(meta);
        if (abi.controller != null && (abi.fixedParallelCapacity != null || abi.parallelCapacityByTier != null)) {
            int capacity = abi.parallelCapacity(meta);
            if (abi.fixedParallelCapacity != null && capacity != abi.fixedParallelCapacity) throw gap("GT控制器现场并行能力偏离固定原型");
        }
        if (abi.controller != null && !abi.allowedVoiding.equals(abi.readAllowedVoiding(meta)))
            throw gap("GT控制器现场voiding允许集合偏离固定原型");
        if (abi.centre) {
            for (String name : new String[] {"supportsBatchMode", "supportsVoidProtection", "supportsSingleRecipeLocking", "supportsInputSeparation", "supportsMachineModeSwitch"})
                if (!Boolean.FALSE.equals(call(abi.methods.get(name), meta))) throw gap("GT中心固定能力变化：" + name);
            for (String name : new String[] {"supportsPowerPanel"})
                if (!Boolean.TRUE.equals(call(abi.methods.get(name), meta))) throw gap("GT中心固定能力变化：" + name);
            return;
        }
        for (String name : FEATURES) {
            Boolean expected = abi.controller == null ? Boolean.TRUE : abi.features.get(name);
            if (!expected.equals(call(abi.methods.get(name), meta))) throw gap("GT控制器现场能力偏离固定原型：" + name);
        }
        if (!Boolean.valueOf(abi.inputSeparation).equals(call(abi.methods.get("supportsInputSeparation"), meta)))
            throw gap("GT控制器输入分离能力偏离固定声明");
        if (!Boolean.valueOf(abi.controller != null && abi.controller.supportsNativeMachineModeSwitch()).equals(call(abi.methods.get("supportsMachineModeSwitch"), meta)))
            throw gap("GT控制器机器模式能力偏离固定声明");
    }
    private static ForgeBlockContent.HostEncodingGap gap(String problem) { return new ForgeBlockContent.HostEncodingGap(problem); }
}
