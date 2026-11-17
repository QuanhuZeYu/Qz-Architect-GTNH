package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Collections;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraftforge.common.util.ForgeDirection;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechCoverFilterProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechCoverProfiles;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** GT265过滤配置共用安装通道；模板与命名流体均消费compose注入的固定输入。 */
public final class GregTechFilterCoverBindings {
    private static final String ITEM = "gregtech.common.covers.CoverItemFilter", FLUID = "gregtech.common.covers.CoverFluidfilter",
        COVER = "gregtech.common.covers.Cover";
    private static final GregTechCoverBindings.Hooks NO_HOOKS = new GregTechCoverBindings.Hooks() {};
    private GregTechFilterCoverBindings() {}
    public static GregTechCoverBindings.Binding item() { return new ItemBinding(); }
    public static GregTechCoverBindings.Binding fluid() {
        return new GregTechCoverBindings.Binding() {
            @Override public String implementation() { return FLUID; }
            @Override public GregTechCoverBindings.Prepared prepare(GregTechCoverBindings.RegistrationFacts facts) throws IOException {
                if (!FLUID.equals(facts.implementation)) return null;
                try { verifyAbi(facts.nativeType, false); }
                catch (ReflectiveOperationException failure) { throw gap("流体过滤盖板GT265 ABI缺席"); }
                // GT265保存最多INT mode与现存流体名STRING；原decode为四个平面命名字段。
                return GregTechCoverObservation.attach(GregTechCoverBindings.standard(FLUID, 0, true,
                    new FluidData(facts.fluidFacts), NO_HOOKS).prepare(facts), facts, FLUID, 2, 4096, 4, 4096, facts.fluidFacts);
            }
        };
    }
    private static final class ItemBinding implements GregTechCoverBindings.Binding {
        @Override public String implementation() { return ITEM; }
        @Override public GregTechCoverBindings.RegistrationFacts capture(GregTechCoverBindings.RegistrationFacts facts, Object observed) throws IOException {
            if (!ITEM.equals(facts.implementation) || observed == null || observed.getClass() != facts.nativeType) throw gap("物品过滤构造观察类型不符");
            try {
                return facts.withConstructorIntegers(Collections.singletonMap("mExport", exportField(facts.nativeType).getBoolean(observed) ? 1 : 0));
            } catch (ReflectiveOperationException failure) { throw new IOException("物品过滤固定方向不可读", failure); }
        }
        @Override public GregTechCoverBindings.Prepared prepare(GregTechCoverBindings.RegistrationFacts facts) throws IOException {
            if (!ITEM.equals(facts.implementation) || facts.minimumTickRate != 1 || facts.defaultTickRate != 1 || !facts.allowsAddition || !facts.builtinPlacer) return null;
            Integer direction = facts.constructorIntegers.get("mExport");
            if (facts.constructorIntegers.size() != 1 || direction == null || direction < 0 || direction > 1) throw gap("物品过滤缺少固定0/1 mExport构造事实");
            try { return new ItemPrepared(facts, direction == 1, new ItemData(facts.itemNames), NO_HOOKS); }
            catch (ReflectiveOperationException failure) { throw new IOException("物品过滤固定构造ABI不可用", failure); }
        }
    }
    private static Field exportField(Class<?> type) throws ReflectiveOperationException, IOException {
        Field field = type.getDeclaredField("mExport"); int modifiers = field.getModifiers();
        if (!ITEM.equals(field.getDeclaringClass().getName()) || field.getType() != boolean.class || !Modifier.isFinal(modifiers) || Modifier.isStatic(modifiers))
            throw gap("物品过滤mExport的owner、boolean或final资格不符");
        try { field.setAccessible(true); }
        catch (RuntimeException denied) { throw new IOException("物品过滤固定方向不可访问", denied); }
        return field;
    }
    private static void verifyAbi(Class<?> type, boolean item) throws ReflectiveOperationException, IOException {
        if (!COVER.equals(type.getSuperclass().getName())) throw gap("过滤盖板直接父类不符");
        method(type, "getMinimumTickRate", item ? ITEM : COVER, int.class);
        method(type, "getDefaultTickRate", COVER, int.class);
        method(type, "allowsTickRateAddition", COVER, boolean.class);
        method(type, "readFromNbt", COVER, void.class, NBTTagCompound.class);
        method(type, "writeToNBT", COVER, NBTTagCompound.class, NBTTagCompound.class);
        method(type, "onPlayerAttach", COVER, void.class, net.minecraft.entity.player.EntityPlayer.class, ItemStack.class);
        method(type, "onCoverRemoval", COVER, void.class);
        // Item的无参同名方法并非调度override；实际调度仍用Cover(long)。
        method(type, "isRedstoneSensitive", COVER, boolean.class, long.class);
        for (String name : new String[] {"letsEnergyIn", "letsEnergyOut"}) method(type, name, item ? ITEM : FLUID, boolean.class);
        for (String name : new String[] {"letsFluidIn", "letsFluidOut"}) method(type, name, item ? COVER : FLUID, boolean.class, net.minecraftforge.fluids.Fluid.class);
        for (String name : new String[] {"readDataFromNbt", "saveDataToNbt"}) {
            Method method = name.equals("readDataFromNbt") ? type.getDeclaredMethod(name, NBTBase.class) : type.getDeclaredMethod(name);
            if (method.getDeclaringClass() != type || method.getReturnType() != (name.equals("readDataFromNbt") ? void.class : NBTBase.class) || Modifier.isStatic(method.getModifiers()))
                throw gap("过滤盖板正文读写owner或签名变化：" + name);
        }
    }
    // 模板decode会经ForgeStoredItems投影变量NBT；wire上限不能证明其投影峰值，本批不授予replacement观察资格。
    private static final class ItemPrepared implements GregTechCoverBindings.Prepared {
        private final GregTechCoverBindings.RegistrationFacts facts;
        private final boolean export;
        private final Constructor<?> constructor, context;
        private final Field direction;
        private final Method minimum, initial, addition;
        private final GregTechCoverBindings.Data data;
        private final GregTechCoverBindings.Hooks hooks;
        ItemPrepared(GregTechCoverBindings.RegistrationFacts facts, boolean export, GregTechCoverBindings.Data data, GregTechCoverBindings.Hooks hooks)
            throws ReflectiveOperationException, IOException {
            this.facts = facts; this.export = export; this.data = data; this.hooks = hooks;
            verifyAbi(facts.nativeType, true); direction = exportField(facts.nativeType);
            Class<?> contextType = nativeClass("gregtech.api.covers.CoverContext");
            context = contextType.getConstructor(ItemStack.class, ForgeDirection.class, nativeClass("gregtech.api.interfaces.tileentity.ICoverable"));
            constructor = facts.nativeType.getConstructor(contextType, boolean.class, nativeClass("gregtech.api.interfaces.ITexture"));
            minimum = method(facts.nativeType, "getMinimumTickRate", ITEM, int.class);
            initial = method(facts.nativeType, "getDefaultTickRate", COVER, int.class);
            addition = method(facts.nativeType, "allowsTickRateAddition", COVER, boolean.class);
        }
        @Override public String implementation() { return ITEM; }
        @Override public int minimumTickRate() { return facts.minimumTickRate; }
        @Override public SemanticValue decode(NBTBase raw) throws IOException { return data.decode(raw); }
        @Override public NBTBase encode(SemanticValue value) throws IOException { return data.encode(value); }
        @Override public Object create(ItemStack item, ForgeDirection side, Object host) throws IOException {
            try {
                Object cover = constructor.newInstance(context.newInstance(item.copy(), side, host), export, facts.overlay);
                if (cover.getClass() != facts.nativeType || direction.getBoolean(cover) != export
                    || !Integer.valueOf(facts.minimumTickRate).equals(call(minimum, cover))
                    || !Integer.valueOf(facts.defaultTickRate).equals(call(initial, cover))
                    || !Boolean.valueOf(facts.allowsAddition).equals(call(addition, cover))) throw gap("物品过滤构造结果与发布方向或调度事实不符");
                return cover;
            } catch (InvocationTargetException failure) { throw new IOException("物品过滤正常构造失败", failure.getCause()); }
            catch (ReflectiveOperationException failure) { throw new IOException("物品过滤构造ABI不可调用", failure); }
        }
        @Override public void preflightPrototype(Object prototype) throws IOException { hooks.preflightPrototype(prototype); }
        @Override public void preflightCarrier(Object host) throws IOException { hooks.preflightCarrier(host); }
        @Override public void afterApply(Object host) throws IOException { hooks.afterApply(host); }
    }
    private static final class ItemData implements GregTechCoverBindings.Data {
        private final GregTechTemplateItems templates;
        private final GregTechCoverProfiles.Profile profile = GregTechCoverFilterProfiles.item();
        ItemData(GregTechItemNames items) { templates = new GregTechTemplateItems(items); }
        @Override public SemanticValue decode(NBTBase raw) throws IOException {
            if (!(raw instanceof NBTTagCompound)) throw gap("物品过滤正文需要COMPOUND");
            NBTTagCompound tag = (NBTTagCompound) raw;
            if (tag.func_150296_c().size() != 2 || !tag.hasKey("mWhitelist", 1) || !tag.hasKey("filter", 10)
                || tag.getByte("mWhitelist") < 0 || tag.getByte("mWhitelist") > 1) throw gap("物品过滤正文需要BYTE布尔mWhitelist与filter");
            NBTTagCompound filter = tag.getCompoundTag("filter");
            if (filter.func_150296_c().size() != 2 || !filter.hasKey("Size", 3) || filter.getInteger("Size") != 1 || !filter.hasKey("Items", 9))
                throw gap("物品过滤handler需要INT Size=1与Items LIST");
            NBTTagList entries = (NBTTagList) filter.getTag("Items");
            if (entries.tagCount() > 1 || entries.func_150303_d() != 10 && (entries.tagCount() != 0 || entries.func_150303_d() != 0))
                throw gap("物品过滤只允许一个COMPOUND槽或正常空LIST");
            SemanticValue item = SemanticValue.properties();
            if (entries.tagCount() == 1) {
                NBTTagCompound entry = (NBTTagCompound) entries.getCompoundTagAt(0).copy();
                if (!entry.hasKey("Slot", 3) || entry.getInteger("Slot") != 0 || !entry.hasKey("Count", 3)) throw gap("物品过滤条目需要INT Slot=0与INT Count");
                entry.removeTag("Slot"); item = templates.item(templates.decode(entry));
            }
            // 原生mWhitelist命名反向；语义true始终表示白名单。
            SemanticValue value = SemanticValue.properties(SemanticValue.property("whitelist", SemanticValue.bool(!tag.getBoolean("mWhitelist"))), SemanticValue.property("item", item));
            validate(profile, value); return value;
        }
        @Override public NBTBase encode(SemanticValue value) throws IOException {
            validate(profile, value); ItemStack item = templates.restore(SemanticFields.get(value, "item"));
            NBTTagList entries = new NBTTagList();
            if (item != null) {
                // 原生手持模板可大于1；匹配忽略数量，保存仍保留原INT Count、NBT与通配metadata。
                NBTTagCompound entry = GregTechTemplateItems.encode(item);
                entry.setInteger("Slot", 0); entry.setInteger("Count", item.stackSize); entries.appendTag(entry);
            }
            NBTTagCompound filter = new NBTTagCompound(); filter.setInteger("Size", 1); filter.setTag("Items", entries);
            NBTTagCompound tag = new NBTTagCompound(); tag.setBoolean("mWhitelist", !SemanticFields.flag(value, "whitelist")); tag.setTag("filter", filter); return tag;
        }
    }
    private static final class FluidData implements GregTechCoverBindings.Data {
        private final GregTechFluidFacts fluids;
        private final GregTechCoverProfiles.Profile profile = GregTechCoverFilterProfiles.fluid();
        FluidData(GregTechFluidFacts fluids) { this.fluids = java.util.Objects.requireNonNull(fluids); }
        @Override public SemanticValue decode(NBTBase raw) throws IOException {
            if (!(raw instanceof NBTTagCompound)) throw gap("流体过滤正文需要COMPOUND");
            NBTTagCompound tag = (NBTTagCompound) raw;
            boolean selected = tag.hasKey("mFluid");
            if (tag.func_150296_c().size() != (selected ? 2 : 1) || !tag.hasKey("mFilterMode", 3) || selected && !tag.hasKey("mFluid", 8))
                throw gap("流体过滤需要INT mFilterMode与可选STRING mFluid");
            int mode = tag.getInteger("mFilterMode");
            if (mode < 0 || mode > 7) throw gap("流体过滤模式超出原生八态");
            String name = selected ? tag.getString("mFluid") : "";
            if (selected) { if (name.isEmpty()) throw gap("已选流体需要非空注册名"); fluids.fluid(name); }
            // GUI三组：bit2为过滤output，bit0为blacklist，bit1只放行非过滤方向。
            SemanticValue value = SemanticValue.properties(
                SemanticValue.property("direction", SemanticValue.text((mode & 4) == 0 ? "input" : "output")),
                SemanticValue.property("filter", SemanticValue.text((mode & 1) == 0 ? "whitelist" : "blacklist")),
                SemanticValue.property("opposite", SemanticValue.text((mode & 2) == 0 ? "block" : "allow")),
                SemanticValue.property("fluid", SemanticValue.text(name)));
            validate(profile, value); return value;
        }
        @Override public NBTBase encode(SemanticValue value) throws IOException {
            validate(profile, value);
            int mode = ("output".equals(SemanticFields.text(value, "direction")) ? 4 : 0)
                | ("blacklist".equals(SemanticFields.text(value, "filter")) ? 1 : 0)
                | ("allow".equals(SemanticFields.text(value, "opposite")) ? 2 : 0);
            NBTTagCompound tag = new NBTTagCompound(); tag.setInteger("mFilterMode", mode);
            String name = SemanticFields.text(value, "fluid");
            if (!name.isEmpty()) { fluids.fluid(name); tag.setString("mFluid", name); }
            return tag;
        }
    }
    private static void validate(GregTechCoverProfiles.Profile profile, SemanticValue value) throws IOException {
        String problem = profile.problem(value); if (!problem.isEmpty()) throw gap(problem);
    }
    private static ForgeBlockContent.HostEncodingGap gap(String message) { return new ForgeBlockContent.HostEncodingGap(message); }
}
