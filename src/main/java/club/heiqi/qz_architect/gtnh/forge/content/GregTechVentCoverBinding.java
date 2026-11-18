package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Collections;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagInt;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidStack;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechVentCoverProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 固定散热口的原生构造资料，恢复配置时由后续自然 tick 刷新派生状态。 */
public final class GregTechVentCoverBinding {
    private static final String VENT = "gregtech.common.covers.CoverVent", LEGACY = "gregtech.common.covers.CoverLegacyData",
        COVER = "gregtech.common.covers.Cover", MOD_HANDLER = "gregtech.api.util.GTModHandler";
    private static final String EFFICIENCY = "mEfficiency", HOT_COOLANT = "ic2hotcoolant";
    private static final int PERIOD = 100;
    private static final SemanticValue EMPTY_CONFIGURATION = SemanticValue.properties();

    private GregTechVentCoverBinding() {}

    public static GregTechCoverBindings.Binding binding() {
        return GregTechCoverObservation.fixed(new VentBinding(), LEGACY, -1, 0, 0, 0);
    }

    private static final class VentBinding implements GregTechCoverBindings.Binding {
        @Override public String implementation() { return VENT; }

        @Override public GregTechCoverBindings.RegistrationFacts capture(GregTechCoverBindings.RegistrationFacts facts, Object cover) throws IOException {
            if (!VENT.equals(facts.implementation) || cover == null || cover.getClass() != facts.nativeType)
                throw gap("散热口发布观察的确切实现不符");
            try {
                int efficiency = privateFinalField(facts.nativeType, EFFICIENCY, int.class).getInt(cover);
                return facts.withConstructorIntegers(Collections.singletonMap(EFFICIENCY, efficiency));
            } catch (ReflectiveOperationException failure) {
                throw new IOException("散热口固定材料效率不可读", failure);
            }
        }

        @Override public GregTechCoverBindings.Prepared prepare(GregTechCoverBindings.RegistrationFacts facts) throws IOException {
            if (!VENT.equals(facts.implementation) || facts.minimumTickRate != PERIOD || facts.defaultTickRate != PERIOD
                || !facts.allowsAddition || !facts.builtinPlacer || facts.fluidFacts == null) return null;
            Integer efficiency = facts.constructorIntegers.get(EFFICIENCY);
            if (facts.constructorIntegers.size() != 1 || efficiency == null) throw gap("散热口缺少固定材料效率");
            Class<?> type = facts.nativeType;
            ClassLoader loader = type.getClassLoader();
            try {
                requireNativeAbi(type);
                Field efficiencyField = privateFinalField(type, EFFICIENCY, int.class);
                Field hotField = privateFinalField(type, "IC2_HOT_COOLANT", Fluid.class);
                Field coldField = privateFinalField(type, "IC2_COOLANT", Fluid.class);
                Method nativeCoolant = staticMethod(nativeClass(MOD_HANDLER, loader), "getIC2Coolant", MOD_HANDLER, FluidStack.class, long.class);
                Coolants coolants;
                try { coolants = new Coolants(facts.fluidFacts, nativeCoolant); }
                catch (ForgeBlockContent.HostEncodingGap unavailable) {
                    // 冷却液缺失只撤下这一项适配，其他盖板继续发布。
                    return null;
                }
                GregTechCoverBindings.Hooks hooks = new VentHooks(GregTechFluidTransferCoverBindings.machineOnly(loader),
                    hotField, coldField, coolants);
                return GregTechCoverBindings.standard(VENT, PERIOD, efficiencyField, efficiency, new VentData(coolants), hooks).prepare(facts);
            } catch (ReflectiveOperationException failure) {
                throw new IOException("散热口原生ABI不可用", failure);
            }
        }
    }

    private static Field privateFinalField(Class<?> type, String name, Class<?> fieldType) throws ReflectiveOperationException, IOException {
        Field field = type.getDeclaredField(name);
        int modifiers = field.getModifiers();
        if (field.getType() != fieldType || !Modifier.isPrivate(modifiers) || !Modifier.isFinal(modifiers) || Modifier.isStatic(modifiers))
            throw gap("散热口固定字段声明变化：" + name);
        field.setAccessible(true);
        return field;
    }

    private static void requireNativeAbi(Class<?> type) throws ReflectiveOperationException, IOException {
        Class<?> legacy = type.getSuperclass();
        if (legacy == null || !LEGACY.equals(legacy.getName()) || !COVER.equals(legacy.getSuperclass().getName()))
            throw gap("散热口原生继承链变化");
        method(type, "getMinimumTickRate", VENT, int.class);
        method(type, "getDefaultTickRate", COVER, int.class);
        method(type, "allowsTickRateAddition", COVER, boolean.class);
        method(type, "onPlayerAttach", COVER, void.class, EntityPlayer.class, ItemStack.class);
        method(type, "onCoverRemoval", COVER, void.class);
        if (!Modifier.isFinal(method(type, "readFromNbt", COVER, void.class, NBTTagCompound.class).getModifiers())
            || !Modifier.isFinal(method(type, "setTickRateAddition", COVER, void.class, int.class).getModifiers())
            || staticField(type, "MAX_TICK_RATE_ADDITION", COVER, int.class).getInt(null) != 1200)
            throw gap("散热口原生读入或周期增量声明变化");
        Method dataReader = legacy.getDeclaredMethod("readDataFromNbt", NBTBase.class);
        if (dataReader.getReturnType() != void.class || !Modifier.isProtected(dataReader.getModifiers()) || Modifier.isStatic(dataReader.getModifiers()))
            throw gap("散热口原生INT正文读取声明变化");
        try {
            type.getDeclaredMethod("readDataFromNbt", NBTBase.class);
            throw gap("散热口原生INT正文读取被覆盖");
        } catch (NoSuchMethodException absent) { /* 继续使用 CoverLegacyData 的固定读取。 */ }
    }

    private static final class Coolants {
        private final GregTechFluidFacts fluids;
        private final Method nativeCoolant;
        private final String coldName;
        private final Fluid hot, cold;

        Coolants(GregTechFluidFacts fluids, Method nativeCoolant) throws IOException {
            this.fluids = fluids;
            this.nativeCoolant = nativeCoolant;
            hot = fluids.fluid(HOT_COOLANT);
            // GT265 在 IC2 存在时选 ic2coolant，否则使用 Materials.Water 的原生流体。
            Fluid current = readNativeCoolant();
            coldName = current.getName();
            cold = fluids.fluid(coldName);
            if (cold != current) throw gap("散热口冷却液与固定命名流体引用不符");
        }

        void preflight() throws IOException {
            fluids.fluid(HOT_COOLANT);
            fluids.fluid(coldName);
            if (readNativeCoolant() != cold) throw gap("散热口的原生冷却液选择已变化");
        }

        private Fluid readNativeCoolant() throws IOException {
            FluidStack stack = (FluidStack) call(nativeCoolant, null, 0L);
            Fluid coolant = stack == null ? null : stack.getFluid();
            if (coolant == null) throw gap("散热口原生冷却液不可用");
            return coolant;
        }
    }

    private static final class VentHooks implements GregTechCoverBindings.Hooks {
        private final GregTechCoverBindings.Hooks machineOnly;
        private final Field hotField, coldField;
        private final Coolants coolants;

        VentHooks(GregTechCoverBindings.Hooks machineOnly, Field hotField, Field coldField, Coolants coolants) {
            this.machineOnly = machineOnly;
            this.hotField = hotField;
            this.coldField = coldField;
            this.coolants = coolants;
        }

        @Override public void preflightPrototype(Object prototype) throws IOException {
            machineOnly.preflightPrototype(prototype);
        }

        @Override public void preflightCarrier(Object host) throws IOException {
            machineOnly.preflightCarrier(host);
            coolants.preflight();
        }

        @Override public void preflightRemoval(Object host) throws IOException { machineOnly.preflightRemoval(host); }

        @Override public boolean requiresInstanceFacts() { return true; }
        @Override public boolean requiresRestoreSideCheck() { return machineOnly.requiresRestoreSideCheck(); }

        @Override public void preflightObserved(Object cover) throws IOException {
            if (read(hotField, cover) != coolants.hot || read(coldField, cover) != coolants.cold)
                throw gap("现场散热口偏离固定冷却液引用");
        }
    }

    private static final class VentData implements GregTechCoverBindings.Data {
        private final Coolants coolants;
        VentData(Coolants coolants) { this.coolants = coolants; }

        @Override public SemanticValue decode(NBTBase body) throws IOException {
            if (!(body instanceof NBTTagInt)) throw gap("散热口原生正文需要INT");
            coolants.preflight();
            // 原生冷却与进度分支只覆盖 coverData，旧值不参与下一次运行。
            return EMPTY_CONFIGURATION;
        }

        @Override public NBTBase encode(SemanticValue configuration) throws IOException {
            String problem = GregTechVentCoverProfile.profile().problem(configuration);
            if (!problem.isEmpty()) throw gap(problem);
            coolants.preflight();
            return new NBTTagInt(0);
        }
    }

    private static ForgeBlockContent.HostEncodingGap gap(String message) { return new ForgeBlockContent.HostEncodingGap(message); }
}
