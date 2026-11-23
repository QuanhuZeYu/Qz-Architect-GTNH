package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.function.IntBinaryOperator;
import java.util.function.IntUnaryOperator;

/** 原生控制器的派生并行容量。固定型号声明公式，现场只读结构、运行和配置结果。 */
enum GregTechDerivedControllerCapacity {
    LASER_ENGRAVER("laserAmps", Modifier.PRIVATE, true, amps -> amps),
    LATHE("pipeTier", Modifier.PROTECTED, false, tier -> 8 * tier),
    AUTOCLAVE("itemPipeTier", Modifier.PROTECTED, true, tier -> 12 * tier),
    EXTRACTOR("itemPipeTier", Modifier.PRIVATE, false, tier -> Math.max(8 * tier, 0)),
    ELECTRIC_IMPLOSION("pistonTier", Modifier.PRIVATE, true, tier -> 1 << (2 * Math.max(tier - 1, 0))),
    MULTI_FURNACE("mLevel", Modifier.PRIVATE, true, level -> level),
    LATEX("base_parallel", int.class, Modifier.PRIVATE, false, (base, voltageTier) -> base * voltageTier),
    MACERATOR("controllerTier", int.class, Modifier.PRIVATE, false,
        (tier, voltageTier) -> Math.max(1, (tier == 1 ? 2 : 8) * Math.max(1, voltageTier))),
    GTPP_ALLOY_SMELTER("mLevel", int.class, Modifier.PRIVATE, true, (level, voltageTier) -> level * voltageTier),
    GTPP_FORGE_HAMMER("mAnvilTier", int.class, Modifier.PRIVATE, true, (anvil, voltageTier) -> 8 * anvil * voltageTier),
    GTPP_COKE_OVEN("tier", Modifier.PRIVATE, true, tier -> 6 + 12 * tier),
    FLUID_SHAPER("width", int.class, Modifier.PROTECTED, true, (width, voltageTier) -> (2 + 3 * width) * voltageTier),
    FLUID_EXTRACTOR("solenoidLevel", Byte.class, Modifier.PRIVATE, false,
        (solenoid, unused) -> Math.max(1, 8 * solenoid)),
    FORGE_HAMMER((solenoid, voltage) -> 6 * (solenoid == 0 ? 1 : solenoid) * voltage),
    THERMAL_CENTRIFUGE((solenoid, voltage) -> 8 * voltage + 2 * solenoid),
    COKE_OVEN("tier", int.class, Modifier.PRIVATE, false,
        (tier, width) -> tier == 0 ? 16 + 8 * width : 32 + 16 * width),
    CENTRIFUGE("momentum", int.class, Modifier.PRIVATE, true,
        (momentum, voltageTier) -> (int) ((4D + 4 * momentum / 100D) * voltageTier)),
    MEGA_DISTILLATION("height", int.class, Modifier.PROTECTED, true,
        (height, configuredMax) -> configuredMax * (1 + height / 2)),
    ENDOTHERMIC, EXOTHERMIC, ENTROPIC, CUTTING, MASS_FABRICATOR, ADVANCED_DISTILLATION, XL_TURBINE, MODERN_XL_TURBINE, CHEMICAL_PLANT, ARC_FURNACE, PLASMA_MIXER, HIP_COMPRESSOR, BLACK_HOLE_COMPRESSOR, TT_FUEL_REFINERY, SPINMATRON, ORE_FACTORY, EXOFOUNDRY;

    private static final String GT_UTILITY = "gregtech.api.util.GTUtility";
    private static final String BARTWORKS_MULTIBLOCKS = "bartworks.common.configs.Configuration$Multiblocks";
    private final String tierField;
    private final Class<?> tierType;
    private final int visibility;
    private final boolean startsAtZero;
    private final IntBinaryOperator parallelByStructure;

    GregTechDerivedControllerCapacity() {
        this(null, null, 0, false, null);
    }

    GregTechDerivedControllerCapacity(String tierField, int visibility, boolean startsAtZero, IntUnaryOperator parallelByTier) {
        this(tierField, int.class, visibility, startsAtZero, (tier, unused) -> parallelByTier.applyAsInt(tier));
    }

    GregTechDerivedControllerCapacity(IntBinaryOperator parallelByStructure) {
        this("solenoidLevel", Byte.class, Modifier.PRIVATE, false, parallelByStructure);
    }

    GregTechDerivedControllerCapacity(String tierField, Class<?> tierType, int visibility, boolean startsAtZero,
        IntBinaryOperator parallelByStructure) {
        this.tierField = tierField;
        this.tierType = tierType;
        this.visibility = visibility;
        this.startsAtZero = startsAtZero;
        this.parallelByStructure = parallelByStructure;
    }

    Bound bind(Class<?> type, Object prototype) throws ReflectiveOperationException, IOException {
        Method capacity = GregTechAbi.method(type, "getMaxParallelRecipes",
            this == XL_TURBINE ? GregTechControllerFamily.XL_TURBINE.parent
                : this == MODERN_XL_TURBINE ? GregTechControllerFamily.MODERN_XL_TURBINE.parent : type.getName(), int.class);
        if (this == XL_TURBINE) return new Bound(this, capacity, new GregTechTurbineCapacityFacts(type)::expected, type);
        if (this == ENDOTHERMIC || this == EXOTHERMIC) return new Bound(this, capacity, new MegaCapacityFacts(type, this == EXOTHERMIC));
        if (this == ENTROPIC) return new Bound(this, capacity, new EntropicCapacityFacts(type));
        if (this == MODERN_XL_TURBINE) {
            // 已准入资源域仅十二空holder；独立读实际槽，不把槽数当容量或调用旧XL扫描清理。
            String handler = "com.cleanroommc.modularui.utils.item.ItemStackHandler";
            Class<?> holderType = GregTechAbi.nativeClass("com.cleanroommc.modularui.utils.item.LimitingItemStackHandler", type.getClassLoader());
            Field holder = GregTechAbi.field(type, "turbineHolder", GregTechModernTurbineResourceFacts.BASE, holderType);
            if (!Modifier.isFinal(holder.getModifiers())) throw gap("现代XL holder不再final");
            Method slots = GregTechAbi.method(holderType, "getSlots", handler, int.class);
            Method stack = GregTechAbi.method(holderType, "getStackInSlot", handler, net.minecraft.item.ItemStack.class, int.class);
            return new Bound(this, capacity, meta -> {
                if (meta == null || meta.getClass() != type) throw gap("现代XL现场精确类型变化");
                Object actual = GregTechAbi.read(holder, meta);
                if (actual == null || actual.getClass() != holderType || !Integer.valueOf(12).equals(GregTechAbi.call(slots, actual)))
                    throw gap("现代XL真实holder布局变化");
                for (int slot = 0; slot < 12; slot++) if (GregTechAbi.call(stack, actual, slot) != null)
                    throw gap("现代XL非空holder保留资源，尚无转子供取能力");
                return 0;
            }, type);
        }
        if (this == HIP_COMPRESSOR) return new Bound(this, capacity, new GregTechHIPCompressorFacts.IndependentParallelFacts(type)::maximum, type);
        if (this == BLACK_HOLE_COMPRESSOR) return new Bound(this, capacity, new GregTechBlackHoleCompressorFacts.IndependentParallelFacts(type)::maximum, type);
        if (this == TT_FUEL_REFINERY) {
            // tier归叶private域；GregTechAbi.field走public getField，不能用于这里的独立公式输入。
            java.lang.reflect.Field tier = type.getDeclaredField("tier");
            if (tier.getType() != int.class || !Modifier.isPrivate(tier.getModifiers()) || Modifier.isStatic(tier.getModifiers()))
                throw gap("TT精炼tier类型或可见性变化");
            tier.setAccessible(true);
            return new Bound(this, capacity, meta -> {
                int value = (Integer) GregTechAbi.read(tier, meta);
                if (value < -1 || value > 4) throw gap("TT精炼结构tier不在-1/0..4");
                return 4 * Math.max(1, value);
            }, type);
        }
        if (this == EXOFOUNDRY) return new Bound(this, capacity, new GregTechExoFoundryCapacityFacts(type, prototype)::expected, type);
        if (this == ORE_FACTORY) {
            Field cached = null;
            for (Class<?> owner = type; owner != null; owner = owner.getSuperclass()) {
                try { cached = owner.getDeclaredField("maxParallel"); break; } catch (NoSuchFieldException absent) { }
            }
            if (cached == null || !GregTechStandardControllerType.MULTI.equals(cached.getDeclaringClass().getName())
                || cached.getType() != int.class || !Modifier.isProtected(cached.getModifiers()) || Modifier.isStatic(cached.getModifiers()))
                throw gap("集成矿厂并行缓存最近声明变化");
            cached.setAccessible(true); final Field fixed = cached;
            return new Bound(this, capacity, meta -> (Integer) GregTechAbi.read(fixed, meta), type);
        }
        if (this == SPINMATRON) {
            // getter会写RP，只核其ABI；容量由已固定的空八槽资源与配置事实独立得出。
            GregTechSpinmatronFacts.SourceFacts source = new GregTechSpinmatronFacts.SourceFacts(prototype);
            return new Bound(this, capacity, new GregTechSpinmatronFacts.IndependentParallelFacts(source)::maximum, type);
        }
        if (this == PLASMA_MIXER) return new Bound(this, capacity, new GregTechPlasmaMixerFacts.Capacity(type)::expected, type);
        if (this == ARC_FURNACE) return new Bound(this, capacity, new GregTechArcFurnaceCapacityFacts(type)::expected, type);
        if (this == CHEMICAL_PLANT) return new Bound(this, capacity, new GregTechChemicalPlantCapacityFacts(type)::expected);
        if (this == CUTTING) return new Bound(this, capacity, new GregTechCuttingCapacityFacts(type)::expected);
        if (this == MASS_FABRICATOR) return new Bound(this, capacity, new GregTechMassFabricatorCapacityFacts(type)::expected);
        if (this == ADVANCED_DISTILLATION) return new Bound(this, capacity, new GregTechAdvancedDistillationCapacityFacts(type)::expected);
        Field tier = bindField(type, tierField, tierType, visibility);
        Method inputVoltage = null, voltageTier = null, coilTier = null, machineMode = null;
        Field width = null, configuredMax = null;
        if (this == FORGE_HAMMER || this == THERMAL_CENTRIFUGE || this == CENTRIFUGE || this == LATEX || this == GTPP_ALLOY_SMELTER || this == GTPP_FORGE_HAMMER || this == FLUID_SHAPER || this == MACERATOR) {
            inputVoltage = GregTechAbi.method(type, "getMaxInputVoltage", GregTechStandardControllerType.EXTENDED, long.class);
            Class<?> utility = GregTechAbi.nativeClass(GT_UTILITY, type.getClassLoader());
            voltageTier = GregTechAbi.staticMethod(utility, "getTier", GT_UTILITY, byte.class, long.class);
        } else if (this == COKE_OVEN) {
            width = bindField(type, "width", int.class, Modifier.PRIVATE);
            coilTier = GregTechAbi.method(type, "getCoilTier", type.getName(), int.class);
        } else if (this == MEGA_DISTILLATION) {
            configuredMax = configuredMegaMax(type);
            machineMode = GregTechAbi.method(type, "getMachineMode", GregTechStandardControllerType.MULTI, int.class);
        }
        return new Bound(this, tier, capacity, inputVoltage, voltageTier, width, coilTier, configuredMax, machineMode);
    }

    private static Field bindField(Class<?> type, String name, Class<?> fieldType, int visibility)
        throws ReflectiveOperationException, IOException {
        Field field = type.getDeclaredField(name);
        int modifiers = field.getModifiers();
        if (field.getType() != fieldType || (modifiers & (Modifier.PUBLIC | Modifier.PROTECTED | Modifier.PRIVATE)) != visibility
            || Modifier.isStatic(modifiers) || Modifier.isFinal(modifiers)) {
            throw gap("结构字段声明变化：" + name);
        }
        field.setAccessible(true);
        return field;
    }

    private static Field configuredMegaMax(Class<?> type) throws ReflectiveOperationException, IOException {
        Class<?> config = GregTechAbi.nativeClass(BARTWORKS_MULTIBLOCKS, type.getClassLoader());
        Field field = GregTechAbi.staticField(config, "megaMachinesMax", BARTWORKS_MULTIBLOCKS, int.class);
        if (Modifier.isFinal(field.getModifiers())) throw gap("巨型机器并行配置必须可变");
        return field;
    }

    /** 配置和wrapper没有共同的数值tier字段，独立只读事实仍沿同一容量核验。 */
    private interface CapacityFacts { int expected(Object meta) throws IOException; }

    private static final class MegaCapacityFacts implements CapacityFacts {
        private final Field configuredMax, modifier;
        MegaCapacityFacts(Class<?> type, boolean hearth) throws ReflectiveOperationException, IOException {
            configuredMax = configuredMegaMax(type);
            modifier = hearth ? bindField(type, "parallelModifier", float.class, Modifier.PRIVATE) : null;
        }
        @Override public int expected(Object meta) throws IOException {
            int max = (Integer) GregTechAbi.read(configuredMax, null);
            // 保留原生float乘法和Java窄化语义；只读预热，不改写运行字段。
            return modifier == null ? max : (int) Math.floor((Float) GregTechAbi.read(modifier, meta) * max);
        }
    }

    private static final class EntropicCapacityFacts implements CapacityFacts {
        private static final String STRUCTURES = "gregtech.api.structure.", CASINGS = "gregtech.api.casing.";
        private final Class<?> wrapper;
        private final Field instanceInfo, leafStructure, wrapperStructure;
        private final Method instance, casingTier;
        private final Object constructGroup;
        EntropicCapacityFacts(Class<?> type) throws ReflectiveOperationException, IOException {
            ClassLoader loader = type.getClassLoader();
            wrapper = GregTechAbi.nativeClass(STRUCTURES + "StructureWrapperInstanceInfo", loader);
            Class<?> structure = GregTechAbi.nativeClass(STRUCTURES + "StructureWrapper", loader);
            Class<?> structureInstance = GregTechAbi.nativeClass(STRUCTURES + "IStructureInstance", loader);
            Class<?> group = GregTechAbi.nativeClass(CASINGS + "ICasingGroup", loader);
            Class<?> casing = GregTechAbi.nativeClass(CASINGS + "ICasing", loader);
            Class<?> casings = GregTechAbi.nativeClass(CASINGS + "Casings", loader);
            instanceInfo = finalField(type, "structureInstanceInfo", wrapper, Modifier.PROTECTED);
            leafStructure = finalField(type, "structure", structure, Modifier.PROTECTED);
            wrapperStructure = finalField(wrapper, "structure", structure, Modifier.PUBLIC);
            instance = GregTechAbi.method(type, "getStructureInstance", type.getName(), structureInstance);
            casingTier = GregTechAbi.method(wrapper, "getCasingTier", wrapper.getName(), int.class, group, int.class);
            Method ofCasing = GregTechAbi.staticMethod(group, "ofCasing", group.getName(), group, casing);
            Field construct = GregTechAbi.staticField(casings, "AlchemicalConstructTiered", casings.getName(), casings);
            if (!Modifier.isFinal(construct.getModifiers())) throw gap("熵处理器构造组枚举变化");
            constructGroup = GregTechAbi.call(ofCasing, null, GregTechAbi.read(construct, null));
            if (constructGroup == null) throw gap("熵处理器构造组为空");
        }
        @Override public int expected(Object meta) throws IOException {
            Object info = GregTechAbi.call(instance, meta);
            if (info != GregTechAbi.read(instanceInfo, meta)) throw gap("熵处理器结构查询与所属字段不符");
            Object structure = GregTechAbi.read(leafStructure, meta);
            if (structure == null) throw gap("熵处理器结构声明为空");
            // 注册原型没有实例信息；clone新建空表同样返回缺省tier0，不调用结构扫描或setter。
            if (info == null) return 8;
            if (info.getClass() != wrapper || GregTechAbi.read(wrapperStructure, info) != structure) throw gap("熵处理器wrapper归属变化");
            int tier = (Integer) GregTechAbi.call(casingTier, info, constructGroup, 0);
            tier = Math.max(0, Math.min(tier, 1));
            return tier == 1 ? 32 : 8;
        }
        private static Field finalField(Class<?> type, String name, Class<?> valueType, int visibility)
            throws ReflectiveOperationException, IOException {
            Field field = type.getDeclaredField(name); int flags = field.getModifiers();
            if (field.getType() != valueType || (flags & (Modifier.PUBLIC | Modifier.PROTECTED | Modifier.PRIVATE)) != visibility
                || Modifier.isStatic(flags) || !Modifier.isFinal(flags)) throw gap("熵处理器只读结构字段变化：" + name);
            field.setAccessible(true); return field;
        }
    }

    static final class Bound {
        private final GregTechDerivedControllerCapacity descriptor;
        private final Field tierField, widthField, configuredMax;
        private final Method capacity, inputVoltage, voltageTier, coilTier, machineMode;
        private final CapacityFacts special;
        private final Class<?> exactType;

        private Bound(GregTechDerivedControllerCapacity descriptor, Field tierField, Method capacity,
            Method inputVoltage, Method voltageTier, Field widthField, Method coilTier, Field configuredMax, Method machineMode) {
            this.descriptor = descriptor;
            this.special = null; this.exactType = capacity.getDeclaringClass();
            this.tierField = tierField;
            this.capacity = capacity;
            this.inputVoltage = inputVoltage;
            this.voltageTier = voltageTier;
            this.widthField = widthField;
            this.coilTier = coilTier;
            this.configuredMax = configuredMax;
            this.machineMode = machineMode;
        }

        private Bound(GregTechDerivedControllerCapacity descriptor, Method capacity, CapacityFacts special) {
            this(descriptor, capacity, special, capacity.getDeclaringClass());
        }
        private Bound(GregTechDerivedControllerCapacity descriptor, Method capacity, CapacityFacts special, Class<?> exactType) {
            this.exactType = exactType;
            this.descriptor = descriptor; this.capacity = capacity; this.special = special;
            tierField = widthField = configuredMax = null;
            inputVoltage = voltageTier = coilTier = machineMode = null;
        }

        void require(Object meta) throws IOException {
            if (meta == null || meta.getClass() != exactType) {
                throw gap("现场精确类变化");
            }
            int expected = expectedCapacity(meta);
            // source-only：Spin会写RP，Exo会checkModules扫描结构；独立来源已核ABI与所属资源/冷态。
            if (descriptor == SPINMATRON || descriptor == EXOFOUNDRY) return;
            int actual = (Integer) GregTechAbi.call(capacity, meta);
            if (actual != expected) {
                throw gap("原生并行容量偏离固定派生公式");
            }
        }

        private int expectedCapacity(Object meta) throws IOException {
            if (special != null) return special.expected(meta);
            Number nativeTier = (Number) GregTechAbi.read(tierField, meta);
            if (inputVoltage != null || descriptor.tierType == Byte.class) {
                int value = nativeTier == null ? 0 : nativeTier.intValue();
                if (descriptor == MACERATOR) {
                    if (value != 1 && value != 2) throw gap("粉碎机成品等级须为1或2：" + value);
                } else if (descriptor == LATEX) {
                    // 原生运行检查维护 8/16 缓存；槽内物品变化不等于该缓存已经刷新。
                    if (value != 8 && value != 16) throw gap("乳胶机运行并行基数超出原生范围：" + value);
                } else if (descriptor == GTPP_ALLOY_SMELTER) {
                    // None/ULV线圈tier为-2/-1；完成扫描后mLevel=tier+1，未扫描缓存0。
                    if (value < -1 || value > 14) throw gap("工业合金炉结构并行基数超出原生范围：" + value);
                } else if (descriptor == GTPP_FORGE_HAMMER) {
                    // 原型未扫描为0；可选模组注册铁砧只提供1..4，读取缓存而不调用结构私有setter。
                    if (value < 0 || value > 4) throw gap("旧工业锻锤铁砧等级超出原生范围：" + value);
                } else if (descriptor == FLUID_SHAPER) {
                    // 每次扫描从0开始，左右中段均通过才递增，循环严格限制为六对；不从当前世界重算缓存。
                    if (value < 0 || value > 6) throw gap("流体成型机宽度缓存超出原生范围：" + value);
                } else if (descriptor == CENTRIFUGE) {
                    if (value < 0 || value > 100) throw gap("离心机动量超出原生范围：" + value);
                } else if (nativeTier != null && (value < 2 || value > 17)) {
                    // 原生扫描以 metadata + 2 取电磁线圈等级，尚未匹配时字段为 null。
                    throw gap("电磁线圈等级超出原生范围：" + value);
                }
                // 大型流体提取机只由线圈等级决定并行，未成型时仍返回 1；不引入能源舱依赖。
                if (inputVoltage == null) return descriptor.parallelByStructure.applyAsInt(value, 0);
                long voltage = (Long) GregTechAbi.call(inputVoltage, meta);
                int energyTier = (Byte) GregTechAbi.call(voltageTier, null, voltage);
                if (energyTier < 0 || energyTier > 15) throw gap("能源舱电压等级超出原生范围：" + energyTier);
                return descriptor.parallelByStructure.applyAsInt(value, energyTier);
            }
            if (machineMode != null) {
                int height = nativeTier.intValue();
                // 原型高度为 0，原生检查从 1 扫描至 5，第 5 层检查后仍可递增到 6。
                if (height < 0 || height > 6) throw gap("巨型蒸馏塔高度超出原生范围：" + height);
                int mode = (Integer) GregTechAbi.call(machineMode, meta);
                if (mode < 0 || mode > 1) throw gap("巨型蒸馏塔模式超出原生范围：" + mode);
                int max = (Integer) GregTechAbi.read(configuredMax, null);
                return mode == 1 ? descriptor.parallelByStructure.applyAsInt(height, max) : max;
            }
            int tier = nativeTier.intValue();
            if (descriptor == LASER_ENGRAVER) {
                // 原生缓存是激光动力仓电流立方根取整，尚未扫描为0；只读缓存，不重新推算当前仓状态。
                if (tier < 0) throw gap("激光雕刻机运行电流缓存为负数：" + tier);
                return descriptor.parallelByStructure.applyAsInt(tier, 0);
            }
            if (descriptor == GTPP_COKE_OVEN) {
                // 两种旧焦炉机壳扫描结果为1/2，原型与失败扫描为0，均保留原生并行公式。
                if (tier < 0 || tier > 2) throw gap("旧工业焦炉机壳等级超出原生范围：" + tier);
                return descriptor.parallelByStructure.applyAsInt(tier, 0);
            }
            if (widthField != null) {
                if (tier < -1 || tier > 1) throw gap("焦炉机壳等级超出原生范围：" + tier);
                int width = (Integer) GregTechAbi.read(widthField, meta);
                // MAX 线圈（原生 getCoilTier 为 14）允许超过普通扫描的 15 个扩展段。
                if (width < 0 || (width > 15 && (Integer) GregTechAbi.call(coilTier, meta) < 14)) {
                    throw gap("焦炉扩展段数超出原生范围：" + width);
                }
                return descriptor.parallelByStructure.applyAsInt(tier, width);
            }
            if (descriptor == ELECTRIC_IMPLOSION) {
                // 原型为 0，失败扫描为 -1，五种活塞结构分别对应 1..5。
                if (tier < -1 || tier > 5) throw gap("电力聚爆活塞等级超出原生范围：" + tier);
                return descriptor.parallelByStructure.applyAsInt(tier, 0);
            }
            if (descriptor == MULTI_FURNACE) {
                // 原生扫描缓存 4 << (coil.ordinal() - 1)，未成型为 0；不按当前线圈重算旧缓存。
                if (tier != 0 && (tier < 4 || tier > 65536 || (tier & (tier - 1)) != 0))
                    throw gap("多重熔炉运行并行缓存超出原生范围：" + tier);
                return descriptor.parallelByStructure.applyAsInt(tier, 0);
            }
            // 物品管壳 metadata 0..7 对应等级 1..8，未匹配为 -1，高压釜首次扫描前为 0。
            if (tier != -1 && !(tier == 0 && descriptor.startsAtZero) && (tier < 1 || tier > 8)) {
                throw gap("物品管壳等级超出原生范围：" + tier);
            }
            return descriptor.parallelByStructure.applyAsInt(tier, 0);
        }
    }

    private static IOException gap(String detail) {
        return GregTechMetaFacts.gap("GT控制器派生容量：" + detail);
    }
}
