package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.List;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 仅包内provider显式声明的固定保存/原decode包络；不从native类名推导替换binding的资格。 */
final class GregTechCoverObservation {
    private static final String COVER = "gregtech.common.covers.Cover", LEGACY = "gregtech.common.covers.CoverLegacyData";
    interface Qualified extends GregTechCoverBindings.Prepared { Fixed observation(); }
    /** 唯一可变TEXT只读长度；计量不复制原生字符串或创建对应正文树。 */
    interface TextLength { int length(Object cover) throws IOException; }
    private GregTechCoverObservation() {}

    static int longest(List<String> values) {
        int result = 0;
        for (String value : values) result = Math.max(result, value.length());
        return result;
    }
    static GregTechCoverBindings.Binding fixed(GregTechCoverBindings.Binding delegate, String saveOwner,
        int savedFields, int savedText, int configurationFields, int configurationText) {
        return new GregTechCoverBindings.Binding() {
            @Override public String implementation() { return delegate.implementation(); }
            @Override public GregTechCoverBindings.RegistrationFacts capture(GregTechCoverBindings.RegistrationFacts facts, Object observed) throws IOException {
                return delegate.capture(facts, observed);
            }
            @Override public GregTechCoverBindings.Prepared prepare(GregTechCoverBindings.RegistrationFacts facts) throws IOException {
                return attach(delegate.prepare(facts), facts, saveOwner, savedFields, savedText, configurationFields, configurationText, null);
            }
        };
    }
    static GregTechCoverBindings.Prepared attach(GregTechCoverBindings.Prepared delegate, GregTechCoverBindings.RegistrationFacts facts,
        String saveOwner, int savedFields, int savedText, int configurationFields, int configurationText, GregTechFluidFacts fluids) throws IOException {
        return attachMeasured(delegate, facts, saveOwner, savedFields, savedText, configurationFields, configurationText, fluids, null);
    }
    static GregTechCoverBindings.Prepared attachMeasured(GregTechCoverBindings.Prepared delegate, GregTechCoverBindings.RegistrationFacts facts,
        String saveOwner, int savedFields, int savedText, int configurationFields, int configurationText, GregTechFluidFacts fluids, TextLength textLength) throws IOException {
        if (delegate == null) return null;
        return new Observed(delegate, new Fixed(facts.nativeType, saveOwner, savedFields, savedText, configurationFields, configurationText, fluids, textLength));
    }
    static GregTechCoverBindings.Prepared attachBounded(GregTechCoverBindings.Prepared delegate, GregTechCoverBindings.RegistrationFacts facts,
        String saveOwner, int configurationFields, long extraItemBytes, long nativeBodyBytes) throws IOException {
        if (delegate == null) return null;
        return new Observed(delegate, new Fixed(facts.nativeType, saveOwner, 0, 0, configurationFields, 0, null, null, extraItemBytes, nativeBodyBytes));
    }
    static Fixed require(GregTechCoverBindings.Prepared prepared) throws IOException {
        if (!(prepared instanceof Qualified)) throw gap("替换盖板尚未声明有界保存与解码资格");
        return ((Qualified) prepared).observation();
    }

    static final class Fixed {
        private final Class<?> nativeType;
        private final Method save, fluidId;
        private final GregTechFluidFacts fluids;
        private final SemanticValue configuration;
        private final long savedBytes, extraItemBytes;
        private final int savedText, configurationText;
        private final TextLength textLength;
        Fixed(Class<?> type, String saveOwner, int savedFields, int savedText, int configurationFields, int configurationText,
            GregTechFluidFacts fluids, TextLength textLength) throws IOException {
            this(type, saveOwner, savedFields, savedText, configurationFields, configurationText, fluids, textLength, 0, 0);
        }
        Fixed(Class<?> type, String saveOwner, int savedFields, int savedText, int configurationFields, int configurationText,
            GregTechFluidFacts fluids, TextLength textLength, long extraItemBytes, long nativeBodyBytes) throws IOException {
            if (extraItemBytes < 0 || nativeBodyBytes < 0) throw new IllegalArgumentException("盖板物品与正文报价不能为负");
            this.extraItemBytes = extraItemBytes;
            nativeType = type; this.fluids = fluids; this.textLength = textLength;
            this.savedText = savedText; this.configurationText = configurationText;
            try {
                save = method(type, "writeToNBT", COVER, NBTTagCompound.class, NBTTagCompound.class);
                if (!Modifier.isFinal(save.getModifiers())) throw gap("盖板共同保存入口需要final");
                Class<?> owner = type;
                while (owner != null && !saveOwner.equals(owner.getName())) owner = owner.getSuperclass();
                if (owner == null) throw gap("有界盖板保存owner缺席");
                Method body = owner.getDeclaredMethod("saveDataToNbt");
                if (body.getReturnType() != NBTBase.class || Modifier.isStatic(body.getModifiers()) || !Modifier.isProtected(body.getModifiers()))
                    throw gap("有界盖板正文保存签名变化");
                // 中间子类不得盖过已核owner；外层确切类型由固定注册与每次执行共同重核。
                for (Class<?> current = type; current != owner; current = current.getSuperclass()) {
                    try { current.getDeclaredMethod("saveDataToNbt"); throw gap("有界盖板正文保存被未核实现覆盖"); }
                    catch (NoSuchMethodException absent) { /* 继续寻找已核声明。 */ }
                }
                fluidId = fluids == null ? null : method(type, "getFluidId", type.getName(), int.class);
                if (fluids != null && !Modifier.isFinal(method(Fluid.class, "getName", Fluid.class.getName(), String.class).getModifiers()))
                    throw gap("流体注册名称读取需要已核final方法");
                if (LEGACY.equals(saveOwner)) method(type, "getVariable", LEGACY, int.class);
            } catch (ReflectiveOperationException failure) { throw new IOException("有界盖板保存ABI缺席", failure); }
            configuration = flat(configurationFields, configurationText);
            // 这里是框架结构预算，不是JVM heap实测。已核save只建一个root与至多六个标量/String节点，
            // 不复制树；INT按语义口径计入，其余平面compound用含键值的properties结构保守报价。
            SemanticValue body = savedFields < 0 ? SemanticValue.intValue(0) : flat(savedFields, savedText);
            savedBytes = Math.addExact(nativeBodyBytes, SemanticValue.properties(SemanticValue.property("tra", SemanticValue.intValue(0)),
                SemanticValue.property("d", body)).memoryBytes());
        }
        void preflight(Object cover) throws IOException {
            if (cover == null || cover.getClass() != nativeType) throw gap("有界盖板观察偏离固定确切类型");
            // 与正式盖板窗口同界；超额是宿主能力缺口，频道内容本身仍是合法TEXT。
            if (configuration.memoryBytes() + textExtra(cover, configurationText) > 512L * 1024)
                throw gap("盖板可变文本观察超过当前512KiB窗口");
            if (fluids != null) {
                int id = ((Number) call(fluidId, cover)).intValue();
                if (id >= 0) {
                    Fluid fluid = FluidRegistry.getFluid(id);
                    if (fluid == null) throw gap("过滤盖板当前流体ID缺少注册引用");
                    // GT265保存查当前注册表；Fluid.getName为final，只读固定名称且不分配变量树。
                    String name = fluid.getName();
                    if (name == null || name.isEmpty() || name.length() > 4096 || fluids.fluid(name) != fluid)
                        throw gap("过滤盖板保存名称超出固定流体引用或4096字符包络");
                }
            }
        }
        SemanticValue maximumCover(SemanticValue item, String profile) {
            return SemanticValue.properties(SemanticValue.property("item", item), SemanticValue.property("profile", SemanticValue.text(profile)),
                SemanticValue.property("configuration", configuration), SemanticValue.property("tick_interval", SemanticValue.intValue(0)));
        }
        Quote quote(Object cover, SemanticValue item, String profile) throws IOException {
            long configurationExtra = textExtra(cover, configurationText);
            long maximum = Math.addExact(Math.addExact(maximumCover(item, profile).memoryBytes(), configurationExtra), extraItemBytes);
            long workspace = Math.addExact(workspaceBytes(maximum), Math.addExact(
                Math.multiplyExact(textExtra(cover, savedText), 2L), Math.multiplyExact(configurationExtra, 4L)));
            return new Quote(maximum, workspace);
        }
        private long textExtra(Object cover, int baseline) throws IOException {
            if (textLength == null) return 0;
            int measured = textLength.length(cover);
            if (measured < 0) throw new IOException("盖板TEXT长度声明为负");
            return Math.multiplyExact(Math.max(0L, (long) measured - baseline), 2L);
        }
        private long workspaceBytes(long maximumCoverBytes) {
            // 保存compound及调用外壳；原decode最多六个平面字段，with/校验临时容器按四份完整配置树覆盖。
            // 外层cover的Property数组/TreeMap与返回值各计一份；covers的with临时容器由调用者另报。
            return Math.addExact(Math.multiplyExact(savedBytes, 2L),
                Math.addExact(Math.multiplyExact(configuration.memoryBytes(), 4L), Math.multiplyExact(maximumCoverBytes, 2L)));
        }
        NBTTagCompound save(Object cover) throws IOException { return (NBTTagCompound) call(save, cover, new NBTTagCompound()); }
    }
    static final class Quote {
        final long maximumCoverBytes, workspaceBytes;
        Quote(long maximumCoverBytes, long workspaceBytes) { this.maximumCoverBytes = maximumCoverBytes; this.workspaceBytes = workspaceBytes; }
    }
    /** 固定平面结构统一取16字符键、最长TEXT值；可变字段仅补长度差，沿memoryBytes的每字符2B口径。 */
    private static SemanticValue flat(int fields, int textLength) {
        if (fields < 0 || fields > 6 || textLength < 0 || textLength > 4096) throw new IllegalArgumentException("有界观察声明超出平面固定结构");
        String text = new String(new char[textLength]);
        SemanticValue.Property[] values = new SemanticValue.Property[fields];
        for (int i = 0; i < fields; i++) values[i] = SemanticValue.property("bounded_field_0" + i, SemanticValue.text(text));
        return SemanticValue.properties(values);
    }
    private static final class Observed implements Qualified {
        private final GregTechCoverBindings.Prepared delegate;
        private final Fixed observation;
        Observed(GregTechCoverBindings.Prepared delegate, Fixed observation) { this.delegate = delegate; this.observation = observation; }
        @Override public Fixed observation() { return observation; }
        @Override public String implementation() { return delegate.implementation(); }
        @Override public int minimumTickRate() { return delegate.minimumTickRate(); }
        @Override public int decodeInterval(int addition, NBTBase body, SemanticValue value) throws IOException {
            return delegate.decodeInterval(addition, body, value);
        }
        @Override public int encodeAddition(int interval, NBTBase body, SemanticValue value) throws IOException {
            return delegate.encodeAddition(interval, body, value);
        }
        @Override public SemanticValue decode(NBTBase data) throws IOException { return delegate.decode(data); }
        @Override public NBTBase encode(SemanticValue value) throws IOException { return delegate.encode(value); }
        @Override public SemanticValue decodeItem(SemanticValue item, NBTBase body) throws IOException { return delegate.decodeItem(item, body); }
        @Override public NBTBase encode(SemanticValue item, SemanticValue value) throws IOException { return delegate.encode(item, value); }
        @Override public ItemStack stack(net.minecraft.item.Item item, SemanticValue value) throws IOException { return delegate.stack(item, value); }
        @Override public Object create(ItemStack item, ForgeDirection side, Object host) throws IOException { return delegate.create(item, side, host); }
        @Override public void preflightPrototype(Object prototype) throws IOException { delegate.preflightPrototype(prototype); }
        @Override public void preflightCarrier(Object host) throws IOException { delegate.preflightCarrier(host); }
        @Override public boolean requiresInstanceFacts() { return delegate.requiresInstanceFacts(); }
        @Override public boolean requiresRestoreSideCheck() { return delegate.requiresRestoreSideCheck(); }
        @Override public void preflightObserved(Object cover) throws IOException { delegate.preflightObserved(cover); observation.preflight(cover); }
        @Override public void preflightConfiguration(Object host, SemanticValue configuration) throws IOException { delegate.preflightConfiguration(host, configuration); }
        @Override public void preflightRemoval(Object host) throws IOException { delegate.preflightRemoval(host); }
        @Override public void afterApply(Object host) throws IOException { delegate.afterApply(host); }
        @Override public void afterApplyCover(Object host, Object cover, SemanticValue configuration) throws IOException { delegate.afterApplyCover(host, cover, configuration); }
        @Override public boolean requiresAfterReload() { return delegate.requiresAfterReload(); }
        @Override public boolean retainsBinaryLegacyMarker() { return delegate.retainsBinaryLegacyMarker(); }
        @Override public boolean defersNativeBodyOnCandidate() { return delegate.defersNativeBodyOnCandidate(); }
        @Override public void writeDeferredBody(Object cover, SemanticValue values, boolean reconfigure) throws IOException { delegate.writeDeferredBody(cover, values, reconfigure); }
        @Override public boolean hasNativeRemoval() { return delegate.hasNativeRemoval(); }
        @Override public void afterRemoval(Object host, Object cover) throws IOException { delegate.afterRemoval(host, cover); }
    }
    private static ForgeBlockContent.HostEncodingGap gap(String message) { return new ForgeBlockContent.HostEncodingGap(message); }
}
