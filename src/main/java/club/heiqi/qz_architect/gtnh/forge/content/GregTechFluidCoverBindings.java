package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Collections;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagCompound;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechCoverFluidProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechCoverProfiles;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** GT265流体策略配置只涉及cover自身；沿共同构造、计账、安装与回证通路。 */
public final class GregTechFluidCoverBindings {
    private static final String OVERFLOW = "gtPlusPlus.xmod.gregtech.common.covers.CoverOverflowValve",
        COVER = "gregtech.common.covers.Cover", MAX_OVERFLOW = "maxOverflowPoint";
    private GregTechFluidCoverBindings() {}

    public static GregTechCoverBindings.Binding limiter() {
        // GT265原生保存仅一个FLOAT threshold；配置同样只有一个FLOAT。
        return GregTechCoverObservation.fixed(GregTechCoverBindings.standard("gregtech.common.covers.CoverFluidLimiter", 0, true,
            new LimiterData(), new GregTechCoverBindings.Hooks() {}), "gregtech.common.covers.CoverFluidLimiter", 1, 0, 1, 0);
    }

    public static GregTechCoverBindings.Binding overflowValve() { return new OverflowBinding(); }

    private static final class OverflowBinding implements GregTechCoverBindings.Binding {
        @Override public String implementation() { return OVERFLOW; }
        @Override public GregTechCoverBindings.RegistrationFacts capture(GregTechCoverBindings.RegistrationFacts facts, Object cover) throws IOException {
            if (!OVERFLOW.equals(facts.implementation) || cover == null || cover.getClass() != facts.nativeType)
                throw gap("溢流阀发布确切类型不符");
            try {
                int maximum = overflowParameter(facts.nativeType).getInt(cover);
                if (maximum <= 0) throw gap("溢流阀固定上限须为正INT");
                return facts.withConstructorIntegers(Collections.singletonMap(MAX_OVERFLOW, maximum));
            } catch (ReflectiveOperationException | SecurityException failure) { throw new IOException("溢流阀构造事实不可读", failure); }
        }
        @Override public GregTechCoverBindings.Prepared prepare(GregTechCoverBindings.RegistrationFacts facts) throws IOException {
            if (!OVERFLOW.equals(facts.implementation)) return null;
            Integer maximum = facts.constructorIntegers.get(MAX_OVERFLOW);
            if (facts.constructorIntegers.size() != 1 || maximum == null || maximum <= 0) throw gap("溢流阀缺固定正INT上限事实");
            try {
                Field parameter = overflowParameter(facts.nativeType);
                GregTechCoverBindings.Prepared prepared = GregTechCoverBindings.standard(OVERFLOW, 5, parameter, maximum,
                    new OverflowData(maximum), new GregTechCoverBindings.Hooks() {}).prepare(facts);
                // 原生只保存四标量；自然tick改变载体原有流体，安装不推进tick或新增资源通路。
                return GregTechCoverObservation.attach(prepared, facts, OVERFLOW, 4, 0, 4, 0, null);
            } catch (ReflectiveOperationException | SecurityException failure) { throw new IOException("溢流阀固定构造ABI不可用", failure); }
        }
    }
    private static Field overflowParameter(Class<?> type) throws ReflectiveOperationException, IOException {
        if (!OVERFLOW.equals(type.getName()) || type.getSuperclass() == null || !COVER.equals(type.getSuperclass().getName()))
            throw gap("溢流阀确切实现或直接父类变化");
        type.getConstructor(nativeClass("gregtech.api.covers.CoverContext"), int.class);
        Field parameter = type.getDeclaredField(MAX_OVERFLOW);
        int modifiers = parameter.getModifiers();
        if (parameter.getDeclaringClass() != type || parameter.getType() != int.class || !Modifier.isPrivate(modifiers)
            || !Modifier.isFinal(modifiers) || Modifier.isStatic(modifiers)) throw gap("溢流阀固定上限声明变化");
        try { parameter.setAccessible(true); }
        catch (RuntimeException denied) { throw new IOException("溢流阀固定上限不可访问", denied); }
        method(type, "getMinimumTickRate", OVERFLOW, int.class);
        method(type, "getDefaultTickRate", COVER, int.class);
        method(type, "allowsTickRateAddition", COVER, boolean.class);
        method(type, "onPlayerAttach", COVER, void.class, net.minecraft.entity.player.EntityPlayer.class, net.minecraft.item.ItemStack.class);
        method(type, "onCoverRemoval", COVER, void.class);
        Method read = method(type, "readFromNbt", COVER, void.class, NBTTagCompound.class);
        if (!Modifier.isFinal(read.getModifiers())) throw gap("溢流阀共同读取入口需要final");
        Method body = type.getDeclaredMethod("readDataFromNbt", NBTBase.class);
        if (body.getDeclaringClass() != type || body.getReturnType() != void.class || !Modifier.isProtected(body.getModifiers())
            || Modifier.isStatic(body.getModifiers())) throw gap("溢流阀正文读取owner或签名变化");
        return parameter;
    }
    private static final class OverflowData implements GregTechCoverBindings.Data {
        private final int maximum;
        private final GregTechCoverProfiles.Profile profile = GregTechCoverFluidProfiles.overflowValve();
        OverflowData(int maximum) { this.maximum = maximum; }
        @Override public SemanticValue decode(NBTBase data) throws IOException {
            if (!(data instanceof NBTTagCompound)) throw gap("溢流阀来源需要四标量COMPOUND");
            NBTTagCompound tag = (NBTTagCompound) data;
            if (tag.func_150296_c().size() != 4 || !tag.hasKey("overflowPoint", 3) || !tag.hasKey("voidingRate", 3)
                || !booleanTag(tag, "canFluidInput") || !booleanTag(tag, "canFluidOutput"))
                throw gap("溢流阀来源需要唯一两INT与两BOOLEAN BYTE");
            SemanticValue values = SemanticValue.properties(
                SemanticValue.property("void_threshold", SemanticValue.intValue(tag.getInteger("overflowPoint"))),
                SemanticValue.property("voiding_rate", SemanticValue.intValue(tag.getInteger("voidingRate"))),
                SemanticValue.property("input_permitted", SemanticValue.bool(tag.getBoolean("canFluidInput"))),
                SemanticValue.property("output_permitted", SemanticValue.bool(tag.getBoolean("canFluidOutput"))));
            validate(values);
            return values;
        }
        @Override public NBTBase encode(SemanticValue values) throws IOException {
            validate(values);
            NBTTagCompound tag = new NBTTagCompound();
            tag.setInteger("overflowPoint", (int) SemanticFields.get(values, "void_threshold").bits());
            tag.setInteger("voidingRate", (int) SemanticFields.get(values, "voiding_rate").bits());
            tag.setBoolean("canFluidInput", SemanticFields.get(values, "input_permitted").bits() != 0);
            tag.setBoolean("canFluidOutput", SemanticFields.get(values, "output_permitted").bits() != 0);
            return tag;
        }
        private void validate(SemanticValue values) throws IOException {
            String problem = profile.problem(values);
            if (!problem.isEmpty()) throw gap(problem);
            if (SemanticFields.get(values, "void_threshold").bits() > maximum || SemanticFields.get(values, "voiding_rate").bits() > maximum)
                throw gap("溢流阀阈值或速率超出所属固定材料上限");
        }
        private static boolean booleanTag(NBTTagCompound tag, String name) {
            return tag.hasKey(name, 1) && tag.getByte(name) >= 0 && tag.getByte(name) <= 1;
        }
    }
    private static final class LimiterData implements GregTechCoverBindings.Data {
        private final GregTechCoverProfiles.Profile profile = GregTechCoverFluidProfiles.limiter();
        @Override public SemanticValue decode(NBTBase data) throws IOException {
            if (!(data instanceof NBTTagCompound)) throw gap("流体限流盖板来源配置需要COMPOUND");
            NBTTagCompound tag = (NBTTagCompound) data;
            if (tag.func_150296_c().size() != 1 || !tag.hasKey("threshold", 5))
                throw gap("流体限流盖板来源需要唯一FLOAT threshold");
            SemanticValue values = SemanticFields.with(SemanticValue.properties(), "fill_threshold",
                SemanticValue.floatBits(Float.floatToRawIntBits(tag.getFloat("threshold"))));
            String problem = profile.problem(values);
            if (!problem.isEmpty()) throw gap(problem);
            return values;
        }
        @Override public NBTBase encode(SemanticValue values) throws IOException {
            String problem = profile.problem(values);
            if (!problem.isEmpty()) throw gap(problem);
            NBTTagCompound tag = new NBTTagCompound();
            // 原生UI按百分比显示，螺丝刀累加会产生更细的FLOAT；不能经整数百分比归一。
            tag.setFloat("threshold", Float.intBitsToFloat((int) SemanticFields.get(values, "fill_threshold").bits()));
            return tag;
        }
    }
    private static ForgeBlockContent.HostEncodingGap gap(String message) { return new ForgeBlockContent.HostEncodingGap(message); }
}
