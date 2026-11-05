package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.lang.reflect.Method;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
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

/** 265标准仓室只组合精确持久闭包；复杂GT类型保持Object，反射与命名能力在probe时冻结。 */
public final class GregTechHatchBindings implements GregTechMetaBindings.Binding {
    public static final String INPUT = "gregtech.api.metatileentity.implementations.MTEHatchInput";
    public static final String OUTPUT = "gregtech.api.metatileentity.implementations.MTEHatchOutput";
    public static final String OUTPUT_BUS = "gregtech.api.metatileentity.implementations.MTEHatchOutputBus";
    public static final String ENERGY = "gregtech.api.metatileentity.implementations.MTEHatchEnergy", DYNAMO = "gregtech.api.metatileentity.implementations.MTEHatchDynamo";
    public static final String ENERGY_MULTI = "tectech.thing.metaTileEntity.hatch.MTEHatchEnergyMulti", DYNAMO_MULTI = "tectech.thing.metaTileEntity.hatch.MTEHatchDynamoMulti";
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
    private enum Kind { APPEARANCE, FLUID, ITEM, INPUT }
    private final Kind kind;
    private final GregTechMetaProfiles.Profile profile;
    private volatile Map<Class<?>, Access> accesses = Collections.emptyMap();
    private GregTechHatchBindings(Kind kind, GregTechMetaProfiles.Profile profile) { this.kind = kind; this.profile = profile; }
    public static GregTechHatchBindings appearance() { return new GregTechHatchBindings(Kind.APPEARANCE, GregTechHatchProfiles.APPEARANCE); }
    public static GregTechHatchBindings fluidOutput() { return new GregTechHatchBindings(Kind.FLUID, GregTechHatchProfiles.FLUID_OUTPUT); }
    public static GregTechHatchBindings itemOutput() { return new GregTechHatchBindings(Kind.ITEM, GregTechHatchProfiles.ITEM_OUTPUT); }
    public static GregTechHatchBindings fluidInput() { return new GregTechHatchBindings(Kind.INPUT, GregTechHatchProfiles.FLUID_INPUT); }
    private static boolean inputType(String type) { return INPUT.equals(type); }
    private static boolean fluidType(String type) { return OUTPUT.equals(type); }
    private static boolean itemType(String type) { return OUTPUT_BUS.equals(type); }
    private static boolean energyType(String type) { return ENERGY.equals(type) || DYNAMO.equals(type) || ENERGY_MULTI.equals(type) || DYNAMO_MULTI.equals(type); }
    /** 仅普通本地能源端口四exact；Tunnel/Wireless/Debug与未知子类不借同名方法准入。 */
    public static boolean energyPrototype(Object prototype) { return prototype != null && energyType(prototype.getClass().getName()); }
    /** 仅供共同wrapper选择已核分支；实际受理仍须检查Definition固定profile与完整目标。 */
    public static boolean outputPrototype(Object prototype) {
        return prototype != null && (fluidType(prototype.getClass().getName()) || itemType(prototype.getClass().getName()));
    }
    /** 标准仓、既有downlink及四种本地能源端口的配置入口，输出分类仍保持原范围。 */
    public static boolean configurationPrototype(Object prototype) {
        return prototype != null && (inputType(prototype.getClass().getName()) || outputPrototype(prototype) || GregTechDroneBinding.isDownlink(prototype) || energyPrototype(prototype));
    }
    private boolean accepts(Class<?> type) {
        String name = type.getName();
        return kind == Kind.FLUID ? fluidType(name) : kind == Kind.ITEM ? itemType(name) : kind == Kind.INPUT ? inputType(name)
            : inputType(name) || fluidType(name) || itemType(name) || GregTechDroneBinding.DOWNLINK.equals(name) || energyType(name);
    }
    @Override public boolean probe(Object prototype) {
        if (prototype == null || !accepts(prototype.getClass())) return false;
        synchronized (this) {
            Access published = accesses.get(prototype.getClass());
            if (published != null) {
                try { published.nativeAvailable(prototype); return true; }
                catch (IOException unavailable) { return false; }
            }
            try {
                Access access = new Access(prototype.getClass(), kind);
                access.nativeAvailable(prototype);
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
        if (energyType(access.type.getName()) && slots != 0) throw gap("能源仓需要原生零槽库存布局");
        NBTTagCompound owned = new NBTTagCompound();
        for (String field : profile.sourceFields()) if (source.hasKey(field)) owned.setTag(field, source.getTag(field).copy());
        String problem = profile.sourceProblem(ForgeSemanticNbt.project(owned));
        if (!problem.isEmpty()) throw gap(problem);
        if (kind == Kind.APPEARANCE) return definition.profiles.hatchContext().capture(source);
        if (kind == Kind.FLUID) {
            String fluid = source.hasKey("lockedFluidName") ? source.getString("lockedFluidName") : "";
            access.fluid(fluid, definition);
            return GregTechHatchProfiles.fluidOutput(NATIVE_MODES[source.getByte("mMode")], fluid);
        }
        if (kind == Kind.INPUT) {
            String recipe = source.hasKey("recipeMap") ? access.canonicalRecipe(source.getString("recipeMap")) : "";
            return GregTechHatchProfiles.fluidInput(!source.getBoolean("disableFilter"), recipe);
        }
        // lockedItem在独立字段，不在Inventory中；不修改physical，也不产生物品需求。
        return GregTechHatchProfiles.itemOutput(source.hasKey("lockedItem")
            ? access.item(source.getCompoundTag("lockedItem")) : SemanticValue.properties());
    }
    @Override public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException {
        String problem = profile.validate(values);
        if (!problem.isEmpty()) throw gap(problem);
        Access access = access(definition);
        access.nativeAvailable(meta == null ? definition.prototype() : meta);
        if (kind == Kind.APPEARANCE) definition.profiles.hatchContext().preflight(values, meta);
        if (kind == Kind.FLUID) access.fluid(SemanticFields.text(values, "locked_fluid"), definition);
        if (kind == Kind.ITEM) access.stack(SemanticFields.get(values, "locked_item"));
        if (kind == Kind.INPUT) access.recipe(SemanticFields.text(values, "recipe_map"));
    }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException {
        preflight(definition, values, meta);
        if (meta == null) throw gap("GT仓配置缺少现场MTE");
        Access access = access(definition);
        if (kind == Kind.APPEARANCE) {
            definition.profiles.hatchContext().apply(values, meta);
        } else if (kind == Kind.FLUID) {
            call(access.setMode, meta, nativeMode(SemanticFields.text(values, "mode")));
            // setMode会按现场流体选择默认锁；正式锁定身份在其后明确覆盖，零资源不被补充。
            call(access.setFluid, meta, access.fluid(SemanticFields.text(values, "locked_fluid"), definition));
            if (!values.equals(access.fluidState(meta, definition))) throw gap("GT液体输出仓模式或完整锁定身份读回不符");
        } else if (kind == Kind.INPUT) {
            access.applyInput(meta, values);
            if (!values.equals(access.inputState(meta))) throw gap("GT液体输入仓过滤或命名配方表读回不符");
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
            definition.profiles.hatchContext().write(values, tag);
        } else if (kind == Kind.FLUID) {
            tag.setByte("mMode", nativeMode(SemanticFields.text(values, "mode")));
            String fluid = SemanticFields.text(values, "locked_fluid");
            if (fluid.isEmpty()) tag.removeTag("lockedFluidName"); else tag.setString("lockedFluidName", fluid);
        } else if (kind == Kind.INPUT) {
            tag.setBoolean("disableFilter", !SemanticFields.flag(values, "filter_enabled"));
            String recipe = SemanticFields.text(values, "recipe_map");
            if (recipe.isEmpty()) tag.removeTag("recipeMap"); else tag.setString("recipeMap", recipe);
        } else {
            SemanticValue item = SemanticFields.get(values, "locked_item");
            if (item.propertyValues().isEmpty()) tag.removeTag("lockedItem");
            else tag.setTag("lockedItem", ForgeInventoryCodec.itemTag(item));
        }
    }
    /** 集成wrapper先核固定能力存在和完整目标；body/resources/covers/owner/expected仍由共同安装链检查。 */
    public static String requiredProfiles(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        String type = definition.prototype().getClass().getName();
        String specific = GregTechDroneBinding.DOWNLINK.equals(type) ? club.heiqi.qz_architect.gtnh.content.gregtech.GregTechDroneProfiles.DOWNLINK_ID : inputType(type) ? GregTechHatchProfiles.FLUID_INPUT_ID : fluidType(type) ? GregTechHatchProfiles.FLUID_OUTPUT_ID : itemType(type) ? GregTechHatchProfiles.ITEM_OUTPUT_ID : null;
        if (specific == null && !energyType(type)) return "GT仓配置不属于已核精确仓室族";
        for (String id : specific == null ? new String[] {GregTechHatchProfiles.APPEARANCE_ID} : new String[] {GregTechHatchProfiles.APPEARANCE_ID, specific})
            if (!definition.profiles.has(id) || SemanticFields.get(SemanticFields.get(state, "profiles"), id) == null)
                return "GT仓目标缺少固定配置能力：" + id;
        if (energyType(type)) {
            if (definition.energyStore == null) return "能源仓缺少固定原生EU事实";
            SemanticValue inventory = SemanticFields.get(state,"inventory");
            SemanticValue items = SemanticFields.get(inventory,"items");
            if (inventory != null && (SemanticFields.integer(inventory,"slots",-1) != 0 || items == null || items.type != SemanticValue.Type.LIST || !items.list().isEmpty()))
                return "能源仓正式库存必须保持原生零槽真实空布局";
        }
        return "";
    }
    public static void energyNativeAvailable(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        if (!energyPrototype(definition.prototype())) return;
        GregTechMetaBindings.Binding binding = definition.profiles.binding(GregTechHatchProfiles.APPEARANCE_ID);
        if (binding == null) throw gap("能源仓缺少所属固定外观ABI");
        if (meta == null || meta.getClass() != definition.prototype().getClass() || !(meta instanceof net.minecraft.inventory.IInventory)
            || ((net.minecraft.inventory.IInventory)meta).getSizeInventory() != 0) throw gap("能源仓原生身份或零槽布局变化");
        if (binding instanceof GregTechHatchBindings) ((GregTechHatchBindings)binding).access(definition).nativeAvailable(meta);
    }
    /** 只读核固定Input binding内的目标recipe/filter；不临时修改现场再模拟fill。 */
    static boolean targetFluidAllowed(GregTechMetaBindings.Snapshot profiles, Class<?> type, SemanticValue state, net.minecraftforge.fluids.FluidStack fluid) throws IOException {
        GregTechMetaBindings.Binding host = profiles.binding(GregTechHatchProfiles.FLUID_INPUT_ID);
        if (!(host instanceof GregTechHatchBindings) || ((GregTechHatchBindings) host).kind != Kind.INPUT)
            throw gap("输入仓缺少固定目标流体资格binding");
        Access access = ((GregTechHatchBindings) host).accesses.get(type);
        SemanticValue values = GregTechMetaProfiles.values(state, GregTechHatchProfiles.FLUID_INPUT_ID);
        if (access == null || values == null) throw gap("输入仓目标资格不在所属固定快照内");
        String problem = GregTechHatchProfiles.FLUID_INPUT.validate(values); if (!problem.isEmpty()) throw gap(problem);
        Object recipe = access.recipe(SemanticFields.text(values, "recipe_map"));
        return !SemanticFields.flag(values, "filter_enabled") || recipe == null || Boolean.TRUE.equals(call(access.containsFluid, recipe, fluid));
    }
    private static byte nativeMode(String mode) throws IOException {
        for (byte index = 0; index < NATIVE_MODES.length; index++) if (NATIVE_MODES[index].equals(mode)) return index;
        throw gap("GT输出仓没有目标命名模式的原生编码");
    }
    private static final class Access {
        private static final Pattern LEGACY_RECIPE = Pattern.compile("(.+)_[0-9]+_[0-9]+_[0-9]+_[0-9]+_[0-9]+");
        final Class<?> type;
        final Method getMode, setMode, getFluid, setFluid, fluidName, getItem, setItem;
        final Map<String, Object> fluids;
        final Map<String, Item> items;
        final Map<Item, Integer> itemIds;
        final Field disableFilter, recipeMap, recipeName;
        final Method containsFluid;
        final Map<String, Object> recipes;
        Access(Class<?> type, Kind kind) throws ReflectiveOperationException, IOException {
            this.type = type;
            String name = type.getName(), owner = energyType(name) ? name : GregTechDroneBinding.DOWNLINK.equals(name) ? GregTechDroneBinding.DOWNLINK : inputType(name) ? INPUT : fluidType(name) ? OUTPUT : OUTPUT_BUS;
            if (!name.equals(owner)) throw gap("GT仓只接受精确标准输入/输出类，未知派生保留缺口");
            Class<?> root = type;
            String[] ancestors = owner.equals(GregTechDroneBinding.DOWNLINK)
                ? new String[] {owner, "gregtech.api.metatileentity.implementations.MTEHatchMaintenance", HATCH, TANK, TIERED, META, COMMON}
                : owner.equals(DYNAMO_MULTI) ? new String[] {owner, DYNAMO, HATCH, TANK, TIERED, META, COMMON}
                : new String[] {owner, HATCH, TANK, TIERED, META, COMMON};
            for (String ancestor : ancestors) {
                if (root == null || !ancestor.equals(root.getName())) throw gap("GT仓持久继承闭包已变化：" + ancestor);
                root = root.getSuperclass();
            }
            String persistenceOwner = energyType(name) ? HATCH : owner;
            owned(type,"saveNBTData",persistenceOwner,void.class,NBTTagCompound.class);
            owned(type,"loadNBTData",persistenceOwner,void.class,NBTTagCompound.class);
            if (energyType(name)) {
                owned(type,"isValidSlot",owner.equals(DYNAMO_MULTI) ? DYNAMO : owner,boolean.class,int.class);
                Class<?> direction = Class.forName("net.minecraftforge.common.util.ForgeDirection",false,type.getClassLoader());
                owned(type,"isFacingValid",owner.equals(DYNAMO_MULTI) ? DYNAMO : owner,boolean.class,direction);
                Method update = owned(type,"updateTexture",HATCH,void.class,int.class);
                if (!Modifier.isFinal(update.getModifiers())) throw gap("能源仓公开背景更新不再是原final方法");
                owned(type,"getCasingTexture",HATCH,Class.forName("gregtech.api.interfaces.ITexture",false,type.getClassLoader()));
            }
            Class<?> hatch = Class.forName(HATCH, false, type.getClassLoader());
            requireOwner(hatch.getMethod("saveNBTData", NBTTagCompound.class), HATCH);
            requireOwner(hatch.getMethod("loadNBTData", NBTTagCompound.class), HATCH);
            if (kind == Kind.INPUT) {
                Class<?> recipeType = Class.forName("gregtech.api.recipe.RecipeMap", false, type.getClassLoader());
                containsFluid = owned(recipeType, "containsInput", recipeType.getName(), boolean.class, net.minecraftforge.fluids.FluidStack.class);
                disableFilter = mutable(type, "disableFilter", INPUT, boolean.class);
                recipeMap = mutable(type, "mRecipeMap", INPUT, recipeType);
                recipeName = recipeType.getField("unlocalizedName");
                if (recipeName.getDeclaringClass() != recipeType || recipeName.getType() != String.class
                    || Modifier.isStatic(recipeName.getModifiers()) || !Modifier.isFinal(recipeName.getModifiers())) throw gap("GT配方表命名字段ABI已变化");
                owned(type, "initDefaultModes", INPUT, void.class, NBTTagCompound.class);
                Field registry = recipeType.getField("ALL_RECIPE_MAPS");
                if (registry.getDeclaringClass() != recipeType || !Modifier.isStatic(registry.getModifiers())
                    || !Map.class.isAssignableFrom(registry.getType())) throw gap("GT命名配方表注册ABI已变化");
                Map<?, ?> registered = (Map<?, ?>) registry.get(null);
                Map<String, Object> frozen = new HashMap<>();
                // 与InputBus同用原RecipeMap注册名及旧标识解析，正式值只保留canonical名。
                for (Map.Entry<?, ?> entry : registered.entrySet()) {
                    if (!(entry.getKey() instanceof String) || !recipeType.isInstance(entry.getValue())
                        || !entry.getKey().equals(recipeName.get(entry.getValue())) || ((String) entry.getKey()).isEmpty())
                        throw gap("GT输入仓命名配方表注册事实不完整");
                    frozen.put((String) entry.getKey(), entry.getValue());
                }
                recipes = Collections.unmodifiableMap(frozen);
            } else { containsFluid = null; disableFilter = null; recipeMap = null; recipeName = null; recipes = Collections.emptyMap(); }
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
        void nativeAvailable(Object meta) throws IOException {
            if (meta == null || meta.getClass() != type) throw gap("GT仓现场类与固定原型不符");
            if (energyType(type.getName()) && (!(meta instanceof net.minecraft.inventory.IInventory) || ((net.minecraft.inventory.IInventory)meta).getSizeInventory() != 0))
                throw gap("能源仓原生库存不再是零槽布局");
        }
        Object recipe(String name) throws IOException {
            if (name.isEmpty()) return null;
            Object value = recipes.get(name);
            if (value == null) throw gap("GT输入仓固定能力快照缺少命名配方表：" + name);
            return value;
        }
        String canonicalRecipe(String source) throws IOException {
            if (source.isEmpty()) return "";
            // GT265原格式为name后接五段十进制数字，按原find/group(1)规则去尾。
            // 捕获是固定输入映射：只查所属recipes，不能由原live resolver改判旧用途。
            Matcher legacy = LEGACY_RECIPE.matcher(source);
            String name = legacy.find() ? legacy.group(1) : source;
            if (!recipes.containsKey(name)) throw gap("GT输入仓来源配方表不在固定命名快照内：" + source);
            return name;
        }
        void applyInput(Object meta, SemanticValue values) throws IOException {
            Object recipe = recipe(SemanticFields.text(values, "recipe_map"));
            try {
                disableFilter.setBoolean(meta, !SemanticFields.flag(values, "filter_enabled"));
                recipeMap.set(meta, recipe);
            } catch (IllegalAccessException failure) { throw new IOException("写入GT输入仓公开配置字段失败", failure); }
        }
        SemanticValue inputState(Object meta) throws IOException {
            try {
                Object recipe = recipeMap.get(meta);
                String name = recipe == null ? "" : (String) recipeName.get(recipe);
                if (recipe != null && recipes.get(name) != recipe) throw gap("GT输入仓当前配方表不在固定命名快照内");
                return GregTechHatchProfiles.fluidInput(!disableFilter.getBoolean(meta), name);
            } catch (IllegalAccessException failure) { throw new IOException("读回GT输入仓公开配置字段失败", failure); }
        }
        Object fluid(String name, ForgeGregTechMachines.Definition definition) throws IOException {
            if (definition.fluidTank != null) return definition.fluidTank.nativeFluid(name);
            return fluid(name);
        }
        Object fluid(String name) throws IOException {
            if (name.isEmpty()) return null;
            Object value = fluids.get(name);
            if (value == null) throw gap("GT仓固定能力快照缺少锁定流体：" + name);
            return value;
        }
        SemanticValue fluidState(Object meta, ForgeGregTechMachines.Definition definition) throws IOException {
            int mode = ((Byte) call(getMode, meta)).intValue();
            if (mode < 0 || mode >= NATIVE_MODES.length) throw gap("GT现场输出仓原生模式超出固定域");
            Object nativeFluid = call(getFluid, meta); String name = nativeFluid == null ? "" : (String) call(fluidName, nativeFluid);
            if (nativeFluid != null && fluid(name, definition) != nativeFluid) throw gap("GT现场锁定流体不在固定命名快照内");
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
    private static Field mutable(Class<?> type, String name, String owner, Class<?> valueType) throws ReflectiveOperationException, IOException {
        Field field = type.getField(name);
        if (!field.getDeclaringClass().getName().equals(owner) || field.getType() != valueType
            || Modifier.isStatic(field.getModifiers()) || Modifier.isFinal(field.getModifiers())) throw gap("GT仓公开配置字段ABI已变化：" + name);
        return field;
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
