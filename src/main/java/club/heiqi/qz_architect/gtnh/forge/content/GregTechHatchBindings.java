package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechHatchProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.content.ForgeInventoryCodec;
import club.heiqi.qz_architect.platform.forge.content.ForgeSemanticNbt;
import club.heiqi.qz_architect.platform.forge.content.InventoryCapture;

/** 265输出仓只组合精确持久闭包；复杂GT类型保持Object，反射与命名能力在probe时冻结。 */
public final class GregTechHatchBindings implements GregTechMetaBindings.Binding {
    public static final String OUTPUT = "gregtech.api.metatileentity.implementations.MTEHatchOutput";
    public static final String OUTPUT_BUS = "gregtech.api.metatileentity.implementations.MTEHatchOutputBus";
    private static final String HATCH = "gregtech.api.metatileentity.implementations.MTEHatch";
    private static final String TANK = "gregtech.api.metatileentity.implementations.MTEBasicTank";
    private static final String TIERED = "gregtech.api.metatileentity.implementations.MTETieredMachineBlock";
    private static final String META = "gregtech.api.metatileentity.MetaTileEntity";
    private static final String COMMON = "gregtech.api.metatileentity.CommonMetaTileEntity";
    /** 下标只用于宿主BYTE编码，正式负载始终使用右侧命名模式。 */
    private static final String[] NATIVE_MODES = {GregTechHatchProfiles.ITEMS_STEAM_FLUIDS, GregTechHatchProfiles.ITEMS_STEAM,
        GregTechHatchProfiles.STEAM_FLUIDS, GregTechHatchProfiles.STEAM, GregTechHatchProfiles.ITEMS_FLUIDS,
        GregTechHatchProfiles.ITEMS, GregTechHatchProfiles.FLUIDS, GregTechHatchProfiles.DISABLED,
        GregTechHatchProfiles.ITEMS_LOCKED_FLUID, GregTechHatchProfiles.LOCKED_FLUID};
    private enum Kind { APPEARANCE, FLUID, ITEM }
    private final Kind kind;
    private final GregTechMetaProfiles.Profile profile;
    private volatile Map<Class<?>, Access> accesses = Collections.emptyMap();
    private GregTechHatchBindings(Kind kind, GregTechMetaProfiles.Profile profile) { this.kind = kind; this.profile = profile; }
    public static GregTechHatchBindings appearance() { return new GregTechHatchBindings(Kind.APPEARANCE, GregTechHatchProfiles.APPEARANCE); }
    public static GregTechHatchBindings fluidOutput() { return new GregTechHatchBindings(Kind.FLUID, GregTechHatchProfiles.FLUID_OUTPUT); }
    public static GregTechHatchBindings itemOutput() { return new GregTechHatchBindings(Kind.ITEM, GregTechHatchProfiles.ITEM_OUTPUT); }
    private static boolean fluidType(String type) { return OUTPUT.equals(type); }
    private static boolean itemType(String type) { return OUTPUT_BUS.equals(type); }
    /** 仅供共同wrapper选择已核分支；实际受理仍须检查Definition固定profile与完整目标。 */
    public static boolean outputPrototype(Object prototype) {
        return prototype != null && (fluidType(prototype.getClass().getName()) || itemType(prototype.getClass().getName()));
    }
    private boolean accepts(Class<?> type) {
        String name = type.getName();
        return kind == Kind.FLUID ? fluidType(name) : kind == Kind.ITEM ? itemType(name)
            : fluidType(name) || itemType(name);
    }
    @Override public boolean probe(Object prototype) {
        if (prototype == null || !accepts(prototype.getClass())) return false;
        synchronized (this) {
            if (accesses.containsKey(prototype.getClass())) return true;
            try {
                Access access = new Access(prototype.getClass(), kind);
                Map<Class<?>, Access> next = new HashMap<>(accesses);
                next.put(prototype.getClass(), access);
                accesses = Collections.unmodifiableMap(next);
                return true;
            } catch (ReflectiveOperationException | LinkageError | IOException unavailable) { return false; }
        }
    }
    private Access access(ForgeGregTechMachines.Definition definition) throws IOException {
        Access access = accesses.get(definition.prototype().getClass());
        if (access == null) throw gap("GT仓原型不在已发布的精确binding快照内");
        return access;
    }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound source,
        NBTTagCompound physical, int slots) throws IOException {
        Access access = access(definition);
        NBTTagCompound owned = new NBTTagCompound();
        for (String field : profile.sourceFields()) if (source.hasKey(field)) owned.setTag(field, source.getTag(field).copy());
        String problem = profile.sourceProblem(ForgeSemanticNbt.project(owned));
        if (!problem.isEmpty()) throw gap(problem);
        if (kind == Kind.APPEARANCE) return GregTechHatchProfiles.tierDefault();
        if (kind == Kind.FLUID) {
            String fluid = source.hasKey("lockedFluidName") ? source.getString("lockedFluidName") : "";
            access.fluid(fluid);
            return GregTechHatchProfiles.fluidOutput(NATIVE_MODES[source.getByte("mMode")], fluid);
        }
        // lockedItem在独立字段，不在Inventory中；不修改physical，也不产生物品需求。
        return GregTechHatchProfiles.itemOutput(source.hasKey("lockedItem")
            ? access.item(source.getCompoundTag("lockedItem")) : SemanticValue.properties());
    }
    @Override public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException {
        String problem = profile.validate(values);
        if (!problem.isEmpty()) throw gap(problem);
        Access access = access(definition);
        if (meta != null && meta.getClass() != access.type) throw gap("GT仓现场类与固定原型不符");
        if (kind == Kind.FLUID) access.fluid(SemanticFields.text(values, "locked_fluid"));
        if (kind == Kind.ITEM) access.stack(SemanticFields.get(values, "locked_item"));
    }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException {
        preflight(definition, values, meta);
        if (meta == null) throw gap("GT仓配置缺少现场MTE");
        Access access = access(definition);
        if (kind == Kind.APPEARANCE) {
            call(access.setTexture, meta, 0);
            if (call(access.getTexture, meta) != null) throw gap("GT仓tier_default机壳上下文读回不符");
        } else if (kind == Kind.FLUID) {
            call(access.setMode, meta, nativeMode(SemanticFields.text(values, "mode")));
            // setMode会按现场流体选择默认锁；正式锁定身份在其后明确覆盖，零资源不被补充。
            call(access.setFluid, meta, access.fluid(SemanticFields.text(values, "locked_fluid")));
            if (!values.equals(access.fluidState(meta))) throw gap("GT液体输出仓模式或完整锁定身份读回不符");
        } else {
            call(access.setItem, meta, access.stack(SemanticFields.get(values, "locked_item")));
            ItemStack actual = (ItemStack) call(access.getItem, meta);
            SemanticValue observed = actual == null ? SemanticValue.properties() : access.item(actual.writeToNBT(new NBTTagCompound()));
            if (!values.equals(GregTechHatchProfiles.itemOutput(observed))) throw gap("GT物品输出总线完整锁定物品读回不符");
        }
    }
    @Override public void write(ForgeGregTechMachines.Definition definition, SemanticValue values, NBTTagCompound tag) throws IOException {
        preflight(definition, values, null);
        if (kind == Kind.APPEARANCE) {
            tag.setInteger("texturePage", 0); tag.setInteger("textureIndex", 0);
        } else if (kind == Kind.FLUID) {
            tag.setByte("mMode", nativeMode(SemanticFields.text(values, "mode")));
            String fluid = SemanticFields.text(values, "locked_fluid");
            if (fluid.isEmpty()) tag.removeTag("lockedFluidName"); else tag.setString("lockedFluidName", fluid);
        } else {
            SemanticValue item = SemanticFields.get(values, "locked_item");
            if (item.propertyValues().isEmpty()) tag.removeTag("lockedItem");
            else tag.setTag("lockedItem", ForgeInventoryCodec.itemTag(item));
        }
    }
    /** 集成wrapper先核固定能力存在和完整目标；body/resources/covers/owner/expected仍由共同安装链检查。 */
    public static String requiredProfiles(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        String type = definition.prototype().getClass().getName();
        String specific = fluidType(type) ? GregTechHatchProfiles.FLUID_OUTPUT_ID : itemType(type) ? GregTechHatchProfiles.ITEM_OUTPUT_ID : null;
        if (specific == null) return "GT仓配置只接受精确标准OutputHatch或OutputBus";
        for (String id : new String[] {GregTechHatchProfiles.APPEARANCE_ID, specific})
            if (!definition.profiles.has(id) || SemanticFields.get(SemanticFields.get(state, "profiles"), id) == null)
                return "GT仓目标缺少固定配置能力：" + id;
        return "";
    }
    private static byte nativeMode(String mode) throws IOException {
        for (byte index = 0; index < NATIVE_MODES.length; index++) if (NATIVE_MODES[index].equals(mode)) return index;
        throw gap("GT输出仓没有目标命名模式的原生编码");
    }
    private static final class Access {
        final Class<?> type;
        final Method setTexture, getTexture, getMode, setMode, getFluid, setFluid, fluidName, getItem, setItem;
        final Map<String, Object> fluids;
        final Map<String, Item> items;
        final Map<Item, Integer> itemIds;
        Access(Class<?> type, Kind kind) throws ReflectiveOperationException, IOException {
            this.type = type;
            String name = type.getName(), owner = fluidType(name) ? OUTPUT : OUTPUT_BUS;
            if (!name.equals(owner)) throw gap("GT仓只接受精确标准输出类，未知派生保留缺口");
            Class<?> root = type;
            String[] ancestors = {owner, HATCH, TANK, TIERED, META, COMMON};
            for (String ancestor : ancestors) {
                if (root == null || !ancestor.equals(root.getName())) throw gap("GT仓持久继承闭包已变化：" + ancestor);
                root = root.getSuperclass();
            }
            requireOwner(type.getMethod("saveNBTData", NBTTagCompound.class), owner);
            requireOwner(type.getMethod("loadNBTData", NBTTagCompound.class), owner);
            Class<?> hatch = Class.forName(HATCH, false, type.getClassLoader());
            requireOwner(hatch.getMethod("saveNBTData", NBTTagCompound.class), HATCH);
            requireOwner(hatch.getMethod("loadNBTData", NBTTagCompound.class), HATCH);
            setTexture = owned(type, "updateTexture", HATCH, void.class, int.class);
            getTexture = type.getMethod("getCasingTexture"); requireOwner(getTexture, HATCH);
            if (!getTexture.getReturnType().getName().equals("gregtech.api.interfaces.ITexture")) throw gap("GT仓机壳读取ABI已变化");
            if (kind == Kind.FLUID) {
                Class<?> fluidType = Class.forName("net.minecraftforge.fluids.Fluid", false, type.getClassLoader());
                getMode = owned(type, "getMode", OUTPUT, byte.class); setMode = owned(type, "setMode", OUTPUT, void.class, byte.class);
                getFluid = owned(type, "getLockedFluid", OUTPUT, fluidType); setFluid = owned(type, "setLockedFluid", OUTPUT, void.class, fluidType);
                requireOwner(type.getMethod("lockFluid", boolean.class), OUTPUT);
                requireOwner(type.getMethod("isFluidLocked"), OUTPUT);
                fluidName = fluidType.getMethod("getName");
                Class<?> registry = Class.forName("net.minecraftforge.fluids.FluidRegistry", false, type.getClassLoader());
                Map<?, ?> current = (Map<?, ?>) call(registry.getMethod("getRegisteredFluids"), null);
                Map<String, Object> frozen = new HashMap<>();
                for (Map.Entry<?, ?> entry : current.entrySet()) {
                    if (!(entry.getKey() instanceof String) || !fluidType.isInstance(entry.getValue())
                        || !entry.getKey().equals(call(fluidName, entry.getValue()))) throw gap("GT仓命名流体注册事实不完整");
                    frozen.put((String) entry.getKey(), entry.getValue());
                }
                fluids = Collections.unmodifiableMap(frozen);
            } else {
                getMode = null; setMode = null; getFluid = null; setFluid = null; fluidName = null;
                fluids = Collections.emptyMap();
            }
            if (kind == Kind.ITEM) {
                getItem = owned(type, "getLockedItem", OUTPUT_BUS, ItemStack.class);
                setItem = owned(type, "setLockedItem", OUTPUT_BUS, void.class, ItemStack.class);
                requireOwner(type.getMethod("clearLock"), OUTPUT_BUS);
                Map<String, Item> names = new HashMap<>(); Map<Item, Integer> ids = new IdentityHashMap<>();
                for (Object value : Item.itemRegistry) {
                    if (!(value instanceof Item)) continue;
                    Item item = (Item) value; String identity = (String) Item.itemRegistry.getNameForObject(item);
                    if (identity == null || names.put(identity, item) != null) throw gap("GT锁定物品命名注册事实不唯一");
                    ids.put(item, Item.getIdFromItem(item));
                }
                items = Collections.unmodifiableMap(names); itemIds = Collections.unmodifiableMap(ids);
            } else { getItem = null; setItem = null; items = Collections.emptyMap(); itemIds = Collections.emptyMap(); }
        }
        Object fluid(String name) throws IOException {
            if (name.isEmpty()) return null;
            Object value = fluids.get(name);
            if (value == null) throw gap("GT仓固定能力快照缺少锁定流体：" + name);
            return value;
        }
        SemanticValue fluidState(Object meta) throws IOException {
            int mode = ((Byte) call(getMode, meta)).intValue();
            if (mode < 0 || mode >= NATIVE_MODES.length) throw gap("GT现场输出仓原生模式超出固定域");
            Object nativeFluid = call(getFluid, meta); String name = nativeFluid == null ? "" : (String) call(fluidName, nativeFluid);
            if (nativeFluid != null && fluids.get(name) != nativeFluid) throw gap("GT现场锁定流体不在固定命名快照内");
            return GregTechHatchProfiles.fluidOutput(NATIVE_MODES[mode], name);
        }
        SemanticValue item(NBTTagCompound tag) throws IOException {
            if (!tag.hasKey("id", 2) || !tag.hasKey("Count", 1) || tag.getByte("Count") != 1 || !tag.hasKey("Damage", 2))
                throw gap("GT锁定物品来源不是完整原生单件物品");
            SemanticValue value = InventoryCapture.item(tag);
            if (value == null) throw gap("GT锁定物品缺少完整命名语义");
            value = SemanticFields.without(value, "source");
            Item frozen = items.get(SemanticFields.text(value, "identity"));
            if (frozen == null || itemIds.get(frozen) == null || (short) itemIds.get(frozen).intValue() != tag.getShort("id"))
                throw gap("GT锁定物品来源身份不在固定注册快照内");
            String problem = GregTechHatchProfiles.ITEM_OUTPUT.validate(GregTechHatchProfiles.itemOutput(value));
            if (!problem.isEmpty()) throw gap(problem);
            return value;
        }
        ItemStack stack(SemanticValue value) throws IOException {
            if (value.propertyValues().isEmpty()) return null;
            Item frozen = items.get(SemanticFields.text(value, "identity"));
            if (frozen == null) throw gap("GT固定能力快照没有目标锁定物品");
            NBTTagCompound encoded = ForgeInventoryCodec.itemTag(value);
            if ((short) itemIds.get(frozen).intValue() != encoded.getShort("id")) throw gap("GT物品注册代际变化，需重新发布binding");
            ItemStack stack = ForgeInventoryCodec.stack(value);
            if (stack.getItem() != frozen || stack.stackSize != 1
                || !value.equals(item(stack.writeToNBT(new NBTTagCompound())))) throw gap("GT公开物品载体不能完整保持目标锁定属性");
            return stack;
        }
    }
    private static Method owned(Class<?> type, String name, String owner, Class<?> returns, Class<?>... parameters)
        throws ReflectiveOperationException, IOException {
        Method method = type.getMethod(name, parameters); requireOwner(method, owner);
        if (method.getReturnType() != returns) throw gap("GT仓公开方法返回类型已变化：" + name);
        return method;
    }
    private static void requireOwner(Method method, String owner) throws IOException {
        if (!method.getDeclaringClass().getName().equals(owner)) throw gap("GT仓公开方法声明者未准入：" + method.getName());
    }
    private static Object call(Method method, Object target, Object... arguments) throws IOException {
        try { return method.invoke(target, arguments); }
        catch (ReflectiveOperationException | RuntimeException failure) { throw new IOException("GT仓公开API失败：" + method.getName(), ForgeGregTechMachines.cause(failure)); }
    }
    private static ForgeBlockContent.HostEncodingGap gap(String problem) { return new ForgeBlockContent.HostEncodingGap(problem); }
}
