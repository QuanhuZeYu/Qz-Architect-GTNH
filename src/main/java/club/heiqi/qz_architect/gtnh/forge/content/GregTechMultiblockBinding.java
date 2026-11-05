package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.nbt.NBTTagCompound;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMultiblockProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.content.ForgeSemanticNbt;

/** 首exact Vacuum控制器的标准模式；不改实物槽，不恢复生产、维修或排放资源。 */
public final class GregTechMultiblockBinding implements GregTechMetaBindings.Binding {
    private static final String MULTI = "gregtech.api.metatileentity.implementations.MTEMultiBlockBase";
    private static final String POWER = "gregtech.api.metatileentity.implementations.MTEExtendedPowerMultiBlockBase";
    private static final GregTechMultiblockProfile PROFILE = new GregTechMultiblockProfile();
    private volatile Access access;
    private final boolean centre;
    public GregTechMultiblockBinding() { this(false); }
    GregTechMultiblockBinding(boolean centre) { this.centre = centre; }
    @Override public boolean probe(Object prototype) {
        if (!(centre ? GregTechDroneBinding.isCentre(prototype) : GregTechAlignmentBinding.isVacuum(prototype))) return false;
        try { access(prototype); return true; } catch (IOException unavailable) { return false; }
    }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound source, NBTTagCompound physical, int slots) throws IOException {
        access(definition.prototype());
        if (slots != 2 || !source.hasKey("mEUt", 4)) throw gap("GT首控制器需要两个实物槽及LONG配方EU/t");
        String problem = centre ? PROFILE.centreSourceProblem(ForgeSemanticNbt.project(source)) : PROFILE.sourceProblem(ForgeSemanticNbt.project(source));
        if (!problem.isEmpty()) throw gap(problem);
        for (String key : centre ? new String[] {"inputSeparation", "batchMode", "alwaysMaxParallel", "makePowerfailEvents"} : new String[] {"inputSeparation", "batchMode", "mLockedToSingleRecipe", "alwaysMaxParallel", "makePowerfailEvents"})
            if (!source.hasKey(key, 1)) throw gap("GT标准来源缺少明确开关：" + key);
        if (!source.hasKey("powerPanelMaxParallel", 3)) throw gap("GT标准来源缺少明确并行上限");
        String voiding = source.hasKey("voidingMode", 8) ? source.getString("voidingMode")
            : source.hasKey("voidExcess", 1) ? source.getBoolean("voidExcess") ? "all" : "none" : null;
        if (voiding == null) throw gap("GT来源缺少明确voiding模式");
        SemanticValue value = values(source.getBoolean("inputSeparation"), source.getBoolean("batchMode"), source.getBoolean("mLockedToSingleRecipe"), voiding,
            source.getBoolean("alwaysMaxParallel"), source.getInteger("powerPanelMaxParallel"), source.getBoolean("makePowerfailEvents"));
        preflight(definition, value, null);
        return value;
    }
    @Override public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException {
        String problem = PROFILE.validate(value);
        if (!problem.isEmpty()) throw gap(problem);
        Access abi = access(definition.prototype());
        if (SemanticFields.flag(value, "input_separation")) throw gap("已核控制器未开放输入分离能力");
        if (centre && (!"disabled".equals(SemanticFields.text(value, "recipe_lock")) || SemanticFields.flag(value, "batch")
            || !abi.defaultVoiding.equals(SemanticFields.text(value, "voiding")))) throw gap("GT中心只接受原公开能力支持的模式及固定默认voiding");
        int limit = SemanticFields.integer(SemanticFields.get(value, "parallel"), "limit", -1);
        if (limit > abi.maxParallel) throw gap("目标并行上限超过首控制器固定能力");
        if (!abi.voiding.containsKey(SemanticFields.text(value, "voiding"))) throw gap("目标voiding模式未准入");
        if (meta != null) {
            if (meta.getClass() != abi.type) throw gap("GT现场不是已核控制器类");
            requireFeatures(abi, meta);
            if (call(abi.methods.get("getSingleRecipeCheck"), meta) != null) throw gap("GT现场已有配方记忆，保留独立配置缺口");
            NBTTagCompound source = new NBTTagCompound();
            call(abi.methods.get("saveNBTData"), meta, source);
            problem = centre ? PROFILE.centreSourceProblem(ForgeSemanticNbt.project(source)) : PROFILE.sourceProblem(ForgeSemanticNbt.project(source));
            if (!problem.isEmpty()) throw gap(problem);
        }
    }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException {
        preflight(definition, value, meta);
        Access abi = access(definition.prototype());
        // 输入分离未开放，保持其已核false；其余setter只请求本机配方检查，不立即构造结构。
        call(abi.methods.get("setBatchMode"), meta, SemanticFields.flag(value, "batch"));
        call(abi.methods.get("setRecipeLocking"), meta, "next_recipe".equals(SemanticFields.text(value, "recipe_lock")));
        call(abi.methods.get("setVoidingMode"), meta, abi.voiding.get(SemanticFields.text(value, "voiding")));
        SemanticValue parallel = SemanticFields.get(value, "parallel");
        call(abi.methods.get("setPowerPanelMaxParallel"), meta, SemanticFields.integer(parallel, "limit", -1));
        call(abi.methods.get("setAlwaysMaxParallel"), meta, SemanticFields.flag(parallel, "use_maximum"));
        call(abi.methods.get("setPowerfailEventCreationStatus"), meta, SemanticFields.flag(value, "powerfail_events"));
        if (!value.equals(read(abi, meta))) throw gap("GT标准多方块模式公开getter读回不符");
    }
    @Override public void write(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) throws IOException {
        preflight(definition, value, null);
        tag.setBoolean("inputSeparation", false); tag.setBoolean("batchMode", SemanticFields.flag(value, "batch"));
        tag.setBoolean("mLockedToSingleRecipe", "next_recipe".equals(SemanticFields.text(value, "recipe_lock")));
        tag.removeTag("mSingleRecipeCheck"); tag.removeTag("machineMode"); tag.removeTag("voidExcess");
        tag.setString("voidingMode", SemanticFields.text(value, "voiding"));
        SemanticValue parallel = SemanticFields.get(value, "parallel");
        tag.setBoolean("alwaysMaxParallel", SemanticFields.flag(parallel, "use_maximum")); tag.setInteger("powerPanelMaxParallel", SemanticFields.integer(parallel, "limit", -1));
        tag.setBoolean("makePowerfailEvents", SemanticFields.flag(value, "powerfail_events"));
        if (centre) return; // 中心运行周期与免维护位由其精确owner保留或在新机初始化。
        // 本profile的来源准入只支持空闲默认运行态，写出明确的同一默认状态。
        tag.setLong("mEUt", 0L);
        for (String key : new String[] {"mProgresstime", "mMaxProgresstime", "mEfficiencyIncrease", "mEfficiency", "mPollution", "mRuntime", "lastParallel", "mOutputItemsLength", "mOutputFluidsLength"}) tag.setInteger(key, 0);
        for (String key : new String[] {"mWrench", "mScrewdriver", "mSoftMallet", "mHardHammer", "mSolderingTool", "mCrowbar", "usesTurbine"}) tag.setBoolean(key, false);
        // 来源时钟与空闲诊断仅作只读观察；新机从零调度相位和none诊断开始，由原生tick重建。
        tag.setBoolean("canBeMuffled", true); tag.setLong("mTotalRunTime", 0L); tag.setLong("mLastWorkingTick", 0L); tag.setLong("recipesDone", 0L);
        NBTTagCompound result = new NBTTagCompound(); result.setBoolean("success", false); result.setString("key", "none"); result.setBoolean("persistsOnShutdown", false);
        tag.setString("checkRecipeResultID", "simple_result"); tag.setTag("checkRecipeResult", result);
    }
    public void preflightState(ForgeGregTechMachines.Definition definition, SemanticValue state, Object meta) throws IOException { preflight(definition, GregTechMetaProfiles.values(state, GregTechMultiblockProfile.ID), meta); }
    private static SemanticValue read(Access abi, Object meta) throws IOException {
        Object mode = call(abi.methods.get("getVoidingMode"), meta);
        String name = null;
        for (Map.Entry<String, Object> entry : abi.voiding.entrySet()) if (entry.getValue() == mode) name = entry.getKey();
        if (name == null) throw gap("GT现场voiding模式超出固定映射");
        return values((Boolean) call(abi.methods.get("isInputSeparationEnabled"), meta), (Boolean) call(abi.methods.get("isBatchModeEnabled"), meta),
            (Boolean) call(abi.methods.get("isRecipeLockingEnabled"), meta), name, (Boolean) call(abi.methods.get("isAlwaysMaxParallel"), meta),
            ((Number) call(abi.methods.get("getPowerPanelMaxParallel"), meta)).intValue(), (Boolean) call(abi.methods.get("makesPowerfailEvents"), meta));
    }
    private static SemanticValue values(boolean separated, boolean batch, boolean lock, String voiding, boolean maximum, int limit, boolean events) {
        return SemanticValue.properties(SemanticValue.property("input_separation", SemanticValue.bool(separated)), SemanticValue.property("batch", SemanticValue.bool(batch)),
            SemanticValue.property("recipe_lock", SemanticValue.text(lock ? "next_recipe" : "disabled")), SemanticValue.property("voiding", SemanticValue.text(voiding)),
            SemanticValue.property("parallel", SemanticValue.properties(SemanticValue.property("use_maximum", SemanticValue.bool(maximum)), SemanticValue.property("limit", SemanticValue.intValue(limit)))),
            SemanticValue.property("powerfail_events", SemanticValue.bool(events)));
    }
    private Access access(Object prototype) throws IOException {
        if (!(centre ? GregTechDroneBinding.isCentre(prototype) : GregTechAlignmentBinding.isVacuum(prototype))) throw gap("标准多方块未准入该精确原型");
        Access current = access;
        if (current != null && current.type == prototype.getClass()) return current;
        synchronized (this) {
            if (access == null) {
                try { access = new Access(prototype, centre); }
                catch (ReflectiveOperationException | LinkageError unavailable) { throw gap("GT标准多方块公开ABI未准入：" + unavailable.getClass().getSimpleName()); }
            }
            if (access.type != prototype.getClass()) throw gap("GT控制器ClassLoader已变化，需要新binding快照");
            return access;
        }
    }
    private static final class Access {
        final Class<?> type;
        final Map<String, Method> methods;
        final Map<String, Object> voiding;
        final String defaultVoiding;
        final int maxParallel;
        final boolean centre;
        Access(Object prototype, boolean centre) throws ReflectiveOperationException, IOException {
            type = prototype.getClass(); this.centre = centre;
            Map<String, Method> entries = new HashMap<>();
            for (String name : new String[] {"isInputSeparationEnabled", "isBatchModeEnabled", "isRecipeLockingEnabled", "getVoidingMode", "isAlwaysMaxParallel", "getPowerPanelMaxParallel", "makesPowerfailEvents", "getSingleRecipeCheck", "getMaxParallelRecipes", "shouldCheckMaintenance", "usesTurbines", "canBeMuffled", "supportsInputSeparation", "supportsBatchMode", "supportsVoidProtection", "supportsSingleRecipeLocking", "supportsMachineModeSwitch", "supportsPowerPanel"}) entries.put(name, type.getMethod(name));
            for (String name : new String[] {"setInputSeparation", "setBatchMode", "setRecipeLocking", "setAlwaysMaxParallel", "setPowerfailEventCreationStatus"}) entries.put(name, type.getMethod(name, boolean.class));
            entries.put("setPowerPanelMaxParallel", type.getMethod("setPowerPanelMaxParallel", int.class));
            Class<?> mode = Class.forName("gregtech.api.enums.VoidingMode", false, type.getClassLoader());
            entries.put("setVoidingMode", type.getMethod("setVoidingMode", mode));
            entries.put("saveNBTData", type.getMethod("saveNBTData", NBTTagCompound.class)); entries.put("loadNBTData", type.getMethod("loadNBTData", NBTTagCompound.class));
            for (Map.Entry<String, Method> entry : entries.entrySet()) {
                String expected = entry.getKey().equals("saveNBTData") || entry.getKey().equals("loadNBTData") ? centre ? GregTechDroneBinding.CENTRE : POWER
                    : centre && entry.getKey().equals("supportsSingleRecipeLocking") ? GregTechDroneBinding.CENTRE
                    : !centre && (entry.getKey().equals("supportsBatchMode") || entry.getKey().equals("supportsVoidProtection")) ? GregTechAlignmentBinding.VACUUM : MULTI;
                if (!entry.getValue().getDeclaringClass().getName().equals(expected)) throw gap("GT控制器公开方法声明者变化：" + entry.getKey());
            }
            methods = Collections.unmodifiableMap(entries);
            Map<String, Object> modes = new HashMap<>();
            for (Object value : mode.getEnumConstants()) modes.put((String) mode.getField("name").get(value), value);
            if (modes.size() != 4 || !modes.keySet().containsAll(java.util.Arrays.asList("none", "item", "fluid", "all"))) throw gap("GT命名voiding枚举变化");
            voiding = Collections.unmodifiableMap(modes);
            // 265 IVoidable：不支持void protection时默认VOID_ALL；allowed仍可含四种值，本首链仅开放原型默认。
            // 固定原型默认事实，避免把“无保护”误判为VOID_NONE；正式none/all始终保持区别。
            Method defaults = type.getMethod("getDefaultVoidingMode");
            if (!defaults.getDeclaringClass().getName().equals("gregtech.api.interfaces.tileentity.IVoidable") || defaults.getReturnType() != mode)
                throw gap("GT控制器默认voiding公开协议已变化");
            Object originalDefault = call(defaults, prototype);
            String defaultName = null;
            for (Map.Entry<String, Object> entry : modes.entrySet()) if (entry.getValue() == originalDefault) defaultName = entry.getKey();
            if (defaultName == null) throw gap("GT控制器默认voiding不在固定命名域");
            defaultVoiding = defaultName;
            maxParallel = ((Number) call(methods.get("getMaxParallelRecipes"), prototype)).intValue();
            if (maxParallel != 1) throw gap("首真空冷冻机并行能力变化");
            requireFeatures(this, prototype);
        }
    }
    private static void requireFeatures(Access abi, Object meta) throws IOException {
        if (abi.centre) {
            for (String name : new String[] {"supportsBatchMode", "supportsVoidProtection", "supportsSingleRecipeLocking", "supportsInputSeparation", "supportsMachineModeSwitch", "usesTurbines", "shouldCheckMaintenance"})
                if (!Boolean.FALSE.equals(call(abi.methods.get(name), meta))) throw gap("GT中心固定能力变化：" + name);
            for (String name : new String[] {"supportsPowerPanel", "canBeMuffled"})
                if (!Boolean.TRUE.equals(call(abi.methods.get(name), meta))) throw gap("GT中心固定能力变化：" + name);
            return;
        }
        for (String name : new String[] {"supportsBatchMode", "supportsVoidProtection", "supportsSingleRecipeLocking", "supportsPowerPanel", "shouldCheckMaintenance", "canBeMuffled"})
            if (!Boolean.TRUE.equals(call(abi.methods.get(name), meta))) throw gap("GT首控制器缺少固定能力：" + name);
        for (String name : new String[] {"supportsInputSeparation", "supportsMachineModeSwitch", "usesTurbines"})
            if (!Boolean.FALSE.equals(call(abi.methods.get(name), meta))) throw gap("GT首控制器能力事实超出准入域：" + name);
    }
    private static Object call(Method method, Object target, Object... arguments) throws IOException {
        try { return method.invoke(target, arguments); }
        catch (ReflectiveOperationException | RuntimeException failure) { throw new IOException("GT标准模式公开API失败：" + method.getName(), ForgeGregTechMachines.cause(failure)); }
    }
    private static ForgeBlockContent.HostEncodingGap gap(String problem) { return new ForgeBlockContent.HostEncodingGap(problem); }
}
