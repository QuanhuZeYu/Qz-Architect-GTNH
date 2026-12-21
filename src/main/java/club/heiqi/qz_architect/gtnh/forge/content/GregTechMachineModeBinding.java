package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Collections;
import java.util.EnumSet;
import java.util.IdentityHashMap;
import java.util.Set;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMachineModeProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 标准控制器的命名工作模式。同机切换由原生setter维护配方锁缓存。 */
public final class GregTechMachineModeBinding implements GregTechMetaBindings.Binding {
    private static final GregTechMachineModeProfile PROFILE = GregTechMachineModeProfile.INSTANCE;
    private static final String MODE_KEY = "machineMode";
    private static final int DEFAULT_MODE = 0;
    private static final GregTechConfiguration.Declaration CONFIGURATION = new GregTechConfiguration.Declaration(
        Collections.singleton(GregTechMachineModeProfile.ID), Collections.singleton("work_allowed"), false,
        EnumSet.of(GregTechConfiguration.Role.RESTORE_PLACEMENT, GregTechConfiguration.Role.RESTORE_FINAL));
    private static final GregTechConfiguration.Declaration STEAM_WASHER_CONFIGURATION = new GregTechConfiguration.Declaration(
        Collections.singleton(GregTechMachineModeProfile.ID), Collections.singleton("work_allowed"), true,
        EnumSet.of(GregTechConfiguration.Role.RESTORE_PLACEMENT, GregTechConfiguration.Role.RESTORE_FINAL));
    private final Object prototype;
    private final Access access;
    private final IOException unavailable;

    public GregTechMachineModeBinding() { prototype = null; access = null; unavailable = null; }
    private GregTechMachineModeBinding(Object prototype, GregTechStandardControllerType descriptor) {
        this.prototype = prototype;
        Access found = null; IOException problem = null;
        try { found = new Access(prototype, descriptor); }
        catch (ReflectiveOperationException | LinkageError failure) { problem = expectedGap("GT工作模式ABI未准入", failure); }
        catch (IOException failure) { problem = expectedGap("GT工作模式固定事实未准入", failure); }
        access = found; unavailable = problem;
    }
    private static GregTechStandardControllerType descriptor(Object prototype) {
        GregTechStandardControllerType type = GregTechStandardControllerType.find(prototype);
        return type != null && !type.machineModes.isEmpty() ? type : null;
    }
    @Override public boolean probe(Object prototype) { return descriptor(prototype) != null; }
    @Override public boolean requiredFor(Object prototype) { return descriptor(prototype) != null; }
    @Override public boolean requiresConfiguration() { return true; }
    @Override public GregTechMetaBindings.Binding bindEntry(Object prototype) {
        GregTechStandardControllerType type = descriptor(prototype);
        return type == null ? null : new GregTechMachineModeBinding(prototype, type);
    }
    @Override public GregTechMetaBindings.Binding bindRequiredEntry(Object prototype, GregTechMetaBindings.Binding operation) {
        return operation instanceof GregTechMachineModeBinding ? operation : bindEntry(prototype);
    }
    @Override public GregTechConfiguration.Declaration configurationDeclaration() {
        if (prototype == null) return null;
        return access != null && access.steamWasher ? STEAM_WASHER_CONFIGURATION : CONFIGURATION;
    }

    /** 六配置与姿态在Definition阶段要求同一原型固定的模式模块；不在原型Access构造期循环组装。 */
    static void requireBound(ForgeGregTechMachines.Definition definition) throws IOException {
        GregTechMetaBindings.Binding binding = definition == null ? null : definition.profiles.binding(GregTechMachineModeProfile.ID);
        if (!(binding instanceof GregTechMachineModeBinding)) throw gap("固定Definition缺少所属工作模式Binding");
        ((GregTechMachineModeBinding) binding).identity(definition);
    }
    private void identity(ForgeGregTechMachines.Definition definition) throws IOException {
        if (definition == null || prototype == null || definition.prototype() != prototype
            || definition.profiles.binding(GregTechMachineModeProfile.ID) != this
                && definition.profiles.requiredBinding(GregTechMachineModeProfile.ID) != this) throw gap("工作模式不属于本次固定原型");
        if (unavailable != null) throw unavailable;
        if (access == null) throw gap("工作模式固定事实缺失");
    }
    private Access access(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        identity(definition);
        access.require(definition, meta == null ? prototype : meta);
        return access;
    }
    static Object resolveRecipeMapForLock(ForgeGregTechMachines.Definition definition, SemanticValue mode, NBTTagCompound source) throws IOException {
        GregTechMetaBindings.Binding selected = definition.profiles.binding(GregTechMachineModeProfile.ID);
        if (selected == null) return GregTechRecipeLockBinding.currentMap(definition.prototype());
        return selected.recipeMapForLock(definition, mode, source);
    }
    @Override public Object recipeMapForLock(ForgeGregTechMachines.Definition definition, SemanticValue mode, NBTTagCompound source) throws IOException {
        Access abi = access(definition, null);
        SemanticValue target = source == null ? mode : capture(definition, source, null, 2);
        return abi.recipes[abi.mapping.byCode[abi.code(target)]];
    }
    @Override public String requiredStateProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        try {
            identity(definition);
            GregTechMetaBindings.Binding operation = definition.profiles.binding(GregTechMachineModeProfile.ID);
            GregTechConfiguration.Declaration actual = operation == null ? null : operation.configurationDeclaration();
            // 根注册声明不携带型号；原型固定后再核精确空载体许可，替换操作同样遵守。
            if (actual == null || !actual.satisfies(configurationDeclaration())) return "工作模式固定配置声明不完整";
        } catch (IOException failure) { return failure.getMessage(); }
        SemanticValue value = GregTechMetaProfiles.values(state, GregTechMachineModeProfile.ID);
        String problem = PROFILE.validate(value);
        if (!problem.isEmpty()) return problem;
        GregTechStandardControllerType type = descriptor(definition == null ? null : definition.prototype());
        return type != null && type.machineModes.code(SemanticFields.text(value, "mode")) >= 0
            ? "" : "目标工作模式不属于固定型号";
    }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound source, NBTTagCompound physical, int slots) throws IOException {
        Access abi = access(definition, null);
        if (slots != 2) throw gap("工作模式控制器须保留两槽布局");
        // 31082的leaf load在super之后无条件getInteger(mMode)，缺根也覆盖成0。
        if (abi.steamWasher) {
            if (source.hasKey("mMode") && !source.hasKey("mMode", 99)) throw gap("来源蒸汽洗矿mMode须为原生数值类型");
            return abi.value(source.getInteger("mMode"));
        }
        // 862的leaf load在super之后，仅旧布尔根存在时覆盖现代模式。
        if (abi.industrialArc && source.hasKey("mPlasmaMode")) {
            if (!source.hasKey("mPlasmaMode", 99)) throw gap("来源电弧炉mPlasmaMode须为原生数值类型");
            return abi.value(source.getBoolean("mPlasmaMode") ? 1 : 0);
        }
        // 其余已准入型号先读取旧键，父load再用存在的正式键覆盖。
        if (source.hasKey(MODE_KEY)) {
            if (!source.hasKey(MODE_KEY, 3)) throw gap("来源工作模式须为INT：" + MODE_KEY);
            return abi.value(source.getInteger(MODE_KEY));
        }
        return abi.value(decodeLegacy(abi.modes, source));
    }
    private static int decodeLegacy(GregTechStandardControllerType.MachineModes modes, NBTTagCompound source) throws IOException {
        for (GregTechStandardControllerType.LegacySource legacy : modes.legacySources) {
            if (!source.hasKey(legacy.key)) continue;
            if (!source.hasKey(legacy.key, legacy.mode.nbtType)) throw gap("来源旧工作模式NBT类型不符：" + legacy.key);
            return legacy.mode.booleanValue
                ? (source.getBoolean(legacy.key) ? legacy.trueCode : legacy.falseCode) : source.getInteger(legacy.key);
        }
        return DEFAULT_MODE;
    }
    private static void clearLegacy(GregTechStandardControllerType.MachineModes modes, NBTTagCompound tag) {
        for (GregTechStandardControllerType.LegacySource legacy : modes.legacySources) tag.removeTag(legacy.key);
    }
    @Override public SemanticValue observeConfiguration(ForgeGregTechMachines.Definition definition, Object meta, SemanticValue value) throws IOException {
        Access abi = access(definition, meta);
        return abi.value(abi.current(meta));
    }
    @Override public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException {
        String problem = PROFILE.validate(value);
        if (!problem.isEmpty()) throw gap(problem);
        Access abi = access(definition, meta);
        abi.code(value);
        if (meta != null) abi.current(meta);
    }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException {
        preflight(definition, value, meta);
        if (meta == null) throw gap("工作模式配置缺少现场MTE");
        Access abi = access(definition, meta);
        int target = abi.code(value);
        // 同机普通配置直接进入apply；仅真实切换才让原生清SingleRecipeCheck并安排重查，锁布尔保持原生语义。
        if (abi.current(meta) != target) call(abi.set, meta, target);
        abi.verify(meta, target);
    }
    @Override public void write(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) throws IOException {
        preflight(definition, value, null);
        clearLegacy(access.modes, tag);
        if (access.industrialArc) tag.removeTag("mPlasmaMode");
        int code = access.code(value);
        tag.setInteger(MODE_KEY, code);
        if (access.steamWasher) tag.setInteger("mMode", code);
    }
    @Override public void writeExisting(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) throws IOException {
        preflight(definition, value, null);
        throw gap("原位工作模式更新沿本地配置setter，拒绝先load吞掉缓存失效动作");
    }
    @Override public void preflightReload(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta, GregTechConfiguration.Role role) throws IOException {
        if (!CONFIGURATION.reloadRoles.contains(role)) throw gap("工作模式不支持原位load角色");
        preflight(definition, GregTechMetaProfiles.values(state, GregTechMachineModeProfile.ID), meta);
    }
    @Override public void verifyReload(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta, GregTechConfiguration.Role role) throws IOException {
        if (!CONFIGURATION.reloadRoles.contains(role)) throw gap("工作模式重载角色不符");
        SemanticValue value = GregTechMetaProfiles.values(state, GregTechMachineModeProfile.ID);
        preflight(definition, value, meta);
        Access abi = access(definition, meta);
        abi.verify(meta, abi.code(value));
    }

    /** 模式和配方表分别固定；一张表可以服务多个稳定模式，原生available另有精确公布顺序。 */
    private static final class RecipeMapping {
        final List<String> fields;
        final int[] byCode, available;
        RecipeMapping(GregTechStandardControllerType.MachineModes modes, boolean sharedArc) throws IOException {
            List<String> unique = new ArrayList<>();
            byCode = new int[modes.byCode.size()];
            for (int code = 0; code < byCode.length; code++) {
                String field = modes.byCode.get(code).recipeField;
                int index = unique.indexOf(field);
                if (index >= 0 && !sharedArc) throw gap("固定工作模式配方表声明须各自独立");
                if (index < 0) { index = unique.size(); unique.add(field); }
                byCode[code] = index;
            }
            if (sharedArc) {
                // 862明确声明两个模式共享同一张arc表；不能把任意重复表当作已核能力。
                if (byCode.length != 2 || unique.size() != 1 || !"arcFurnaceRecipes".equals(unique.get(0)))
                    throw gap("电弧炉两个模式须映射同一arcFurnaceRecipes");
                available = new int[] {0};
            } else {
                available = new int[modes.availableOrder.size()];
                for (int i = 0; i < available.length; i++) available[i] = byCode[modes.availableOrder.get(i).code];
            }
            fields = Collections.unmodifiableList(unique);
        }
    }

    private static final class Access {
        final GregTechStandardController controller;
        final GregTechStandardControllerType.MachineModes modes;
        final boolean steamWasher, industrialArc;
        final RecipeMapping mapping;
        final Method get, set, save, recipe, available, supports;
        final Field[] recipeFields;
        final Object[] recipes;
        Access(Object prototype, GregTechStandardControllerType descriptor) throws ReflectiveOperationException, IOException {
            controller = new GregTechStandardController(prototype);
            modes = descriptor.machineModes;
            steamWasher = descriptor.id == 31082
                && "gregtech.common.tileentities.machines.multi.steam.MTESteamWasher".equals(descriptor.type)
                && "gtpp.multimachine.steam.washer".equals(descriptor.machine);
            industrialArc = descriptor.id == 862
                && "gtPlusPlus.xmod.gregtech.common.tileentities.machines.multi.processing.MTEIndustrialArcFurnaceLegacy".equals(descriptor.type)
                && "industrialarcfurnace.controller.tier.single".equals(descriptor.machine);
            mapping = new RecipeMapping(modes, industrialArc);
            Class<?> type = prototype.getClass(), map = nativeClass("gregtech.api.recipe.RecipeMap");
            String multi = GregTechStandardControllerType.MULTI, maps = "gregtech.api.recipe.RecipeMaps";
            get = method(type, "getMachineMode", multi, int.class);
            set = method(type, "setMachineMode", multi, void.class, int.class);
            save = method(type, "saveNBTData", descriptor.saveOwner, void.class, NBTTagCompound.class);
            // 叶类继承关系随 GT 版本变化，模式存档读取沿用同一份原型布局判定。
            method(type, "loadNBTData", descriptor.layout(type).loadOwner, void.class, NBTTagCompound.class);
            method(type, "nextMachineMode", modes.nextOwner, int.class);
            method(type, "getMachineModeKey", descriptor.type, String.class);
            recipe = method(type, "getRecipeMap", descriptor.type, map);
            available = method(type, "getAvailableRecipeMaps", industrialArc
                ? "gregtech.api.interfaces.tileentity.RecipeMapWorkable" : descriptor.type, Collection.class);
            supports = method(type, "supportsMachineModeSwitch", descriptor.type, boolean.class);
            Class<?> recipeMaps = nativeClass(maps);
            recipeFields = new Field[mapping.fields.size()];
            recipes = new Object[recipeFields.length];
            Set<Object> identities = Collections.newSetFromMap(new IdentityHashMap<>());
            for (int i = 0; i < recipeFields.length; i++) {
                recipeFields[i] = staticField(recipeMaps, mapping.fields.get(i), maps, map);
                recipes[i] = read(recipeFields[i], null);
                if (recipes[i] == null || !identities.add(recipes[i])) throw gap("固定工作模式配方表身份不完整");
            }
            if (current(prototype) != DEFAULT_MODE) throw gap("工作模式原型默认值偏离固定声明");
            maps(prototype);
        }
        void require(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
            controller.require(definition, meta);
            if (!Boolean.TRUE.equals(call(supports, meta))) throw gap("现场工作模式能力偏离固定声明");
            for (int i = 0; i < recipeFields.length; i++)
                if (read(recipeFields[i], null) != recipes[i]) throw gap("固定配方表注册身份变化");
            maps(meta);
        }
        private void maps(Object meta) throws IOException {
            Object value = call(available, meta);
            if (!(value instanceof Collection)) throw gap("工作模式配方表集合缺失");
            Object[] current = ((Collection<?>) value).toArray();
            if (current.length != mapping.available.length) throw gap("工作模式配方表数量变化");
            for (int i = 0; i < current.length; i++)
                if (current[i] != recipes[mapping.available[i]]) throw gap("工作模式配方表身份或顺序变化");
        }
        SemanticValue value(int code) throws IOException {
            if (code < 0 || code >= modes.byCode.size()) throw gap("原生工作模式不在固定命名域");
            return GregTechMachineModeProfile.value(modes.byCode.get(code).name);
        }
        int code(SemanticValue value) throws IOException {
            int code = modes.code(SemanticFields.text(value, "mode"));
            if (code < 0) throw gap("目标工作模式不属于固定型号");
            return code;
        }
        int current(Object meta) throws IOException {
            int code = ((Integer) call(get, meta)).intValue();
            value(code);
            if (call(recipe, meta) != recipes[mapping.byCode[code]]) throw gap("原生工作模式与当前配方表身份不符");
            return code;
        }
        void verify(Object meta, int desired) throws IOException {
            if (current(meta) != desired) throw gap("工作模式公开getter读回不符");
            NBTTagCompound saved = new NBTTagCompound();
            call(save, meta, saved);
            if (!saved.hasKey(MODE_KEY, 3) || saved.getInteger(MODE_KEY) != desired) throw gap("工作模式原生保存读回不符");
            if (steamWasher && (!saved.hasKey("mMode", 3) || saved.getInteger("mMode") != desired)) throw gap("蒸汽洗矿mMode原生保存读回不符");
        }
    }
    private static ForgeBlockContent.HostEncodingGap gap(String detail) { return new ForgeBlockContent.HostEncodingGap("GT工作模式：" + detail); }
}
