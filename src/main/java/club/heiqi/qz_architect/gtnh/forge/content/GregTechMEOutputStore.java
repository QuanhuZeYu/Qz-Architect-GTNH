package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.ObjLongConsumer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.WorldServer;
import club.heiqi.qz_architect.core.construction.ConstructionCapability;
import club.heiqi.qz_architect.core.construction.ConstructionData.Actual;
import club.heiqi.qz_architect.core.construction.ConstructionStatus.Mode;
import club.heiqi.qz_architect.gtnh.forge.construction.GregTechMEOutputConstruction;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;
import club.heiqi.qz_architect.core.construction.ConstructionData.Material;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.instance.MaterialContainer;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMEOutputResources;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 原产出尚未入网的本地cache；只读Counter，提交只经原provider.addToCache，网络与drive各归原职责。 */
public final class GregTechMEOutputStore implements GregTechResourceOperations {
    public interface Access { GregTechMEOutputStore resourceStore(ForgeGregTechMachines.Definition definition) throws IOException; }
    private static final String ROOT = "gregtech.common.tileentities.machines.outputme.";
    private static final String BASE = ROOT + "base.MTEHatchOutputMEBase", COUNTER = ROOT + "util.AECacheCounter";
    private static final String COMMON = "gregtech.api.metatileentity.CommonMetaTileEntity", META = "gregtech.api.metatileentity.MetaTileEntity";
    private final boolean item;
    private final Object prototype;
    private final MaterialContainer.Key product;
    private final NativeFacts facts;
    private final String factsProblem;

    public static GregTechMEOutputStore bind(Object prototype, boolean item, MaterialContainer.Key fullMaterialKey) throws ReflectiveOperationException, IOException {
        return new GregTechMEOutputStore(prototype, item, fullMaterialKey);
    }
    private GregTechMEOutputStore(Object prototype, boolean item, MaterialContainer.Key fullMaterialKey) {
        this.prototype = prototype; this.item = item; product = fullMaterialKey;
        NativeFacts fixed = null; String invalid = "";
        try { fixed = new NativeFacts(prototype, item, product); }
        catch (ReflectiveOperationException | IOException | LinkageError unavailable) { invalid = "ME输出cache固定资源ABI不可用：" + unavailable.getMessage(); }
        facts = fixed; factsProblem = invalid;
    }
    public String nativeProblem() { return factsProblem; }
    private void requireFacts() throws IOException { if (facts == null) throw gap(factsProblem); }
    /** 资格整包一次固定；失败时保留独立源decoder，全部原生操作仍关闭。 */
    private static final class NativeFacts {
        private final Class<?> type, providerType, counterType, aeType;
        private final Field providerField, cacheField, voidCell;
        private final Method provider, backing, name, base, baseMeta, baseId, iterate, total, add, aeCreate, aeSetCount, sourceSave, aeStack, aeEquals;
        private final Method energy, steam;
        private final Map<String, Item> items;
        private final Map<String, Fluid> fluids;
        private final String canonical;

        NativeFacts(Object prototype, boolean item, MaterialContainer.Key product) throws ReflectiveOperationException, IOException {
            if (prototype == null || product == null) throw gap("ME输出cache缺固定原型或成品");
            type = prototype.getClass(); ClassLoader loader = type.getClassLoader();
            String exact = ROOT + (item ? "MTEHatchOutputBusME" : "MTEHatchOutputME");
            if (type != Class.forName(exact, false, loader) || type != Class.forName(exact, false, GregTechMEOutputStore.class.getClassLoader())
                || product.damage != (item ? 2710 : 2713)) throw gap("ME输出cache固定资源原型/成品不符");
            Class<?> providerBase = Class.forName(BASE, false, loader); counterType = Class.forName(COUNTER, false, loader);
            provider = owned(type, "getProvider", exact, providerBase);
            providerField = type.getDeclaredField("provider"); cacheField = providerBase.getDeclaredField("cache");
            if (providerField.getType() != providerBase || !Modifier.isPrivate(providerField.getModifiers()) || !immutable(providerField)
                || cacheField.getType() != counterType || !Modifier.isProtected(cacheField.getModifiers()) || !immutable(cacheField)) throw gap("ME输出provider/cache不可变声明变化");
            providerField.setAccessible(true); cacheField.setAccessible(true);
            Object owner = call(provider, prototype); if (owner == null || providerField.get(prototype) != owner || owner.getClass().getSuperclass() != providerBase) throw gap("ME输出provider原匿名实现变化");
            providerType = owner.getClass();
            voidCell = providerBase.getDeclaredField("isVoidCell");
            if (voidCell.getType() != boolean.class || Modifier.isStatic(voidCell.getModifiers()) || Modifier.isFinal(voidCell.getModifiers())) throw gap("ME输出void资源策略ABI变化");
            voidCell.setAccessible(true);
            Class<?> aeInterface = Class.forName("appeng.api.storage.data.IAEStack", false, loader);
            Class<?> aeBase = Class.forName("appeng.util.item.AEStack", false, loader);
            aeType = Class.forName("appeng.util.item.AE" + (item ? "Item" : "Fluid") + "Stack", false, loader);
            aeCreate = owned(aeType, "create", aeType.getName(), aeType, item ? ItemStack.class : Object.class);
            if (!Modifier.isStatic(aeCreate.getModifiers())) throw gap("ME输出AE create不是原静态入口");
            aeSetCount = owned(aeType, "setStackSize", aeBase.getName(), aeInterface, long.class);
            sourceSave = owned(type, "saveStackToNBT", exact, NBTTagCompound.class,
                Class.forName("appeng.api.storage.data.IAE" + (item ? "Item" : "Fluid") + "Stack", false, loader));
            aeStack = owned(aeType, item ? "getItemStack" : "getFluidStack", aeType.getName(), item ? ItemStack.class : FluidStack.class);
            aeEquals = owned(aeType, "equals", aeType.getName(), boolean.class, Object.class);
            add = owned(providerBase, "addToCache", BASE, void.class, aeInterface);
            iterate = owned(counterType, "iterateAll", COUNTER, void.class, ObjLongConsumer.class); total = owned(counterType, "getTotal", COUNTER, long.class);
            backing = owned(type, "getRealInventory", COMMON, ItemStack[].class); name = owned(type, "getMetaName", COMMON, String.class);
            canonical = (String) call(name, prototype);
            energy = owned(type, "getEUVar", META, long.class); steam = owned(type, "getSteamVar", META, long.class);
            base = owned(type, "getBaseMetaTileEntity", META, Class.forName("gregtech.api.interfaces.tileentity.IGregTechTileEntity", false, loader));
            Class<?> carrier = Class.forName("gregtech.api.metatileentity.BaseMetaTileEntity", false, loader);
            baseMeta = owned(carrier, "getMetaTileEntity", carrier.getName(), Class.forName("gregtech.api.interfaces.metatileentity.IMetaTileEntity", false, loader));
            baseId = owned(carrier, "getMetaTileID", carrier.getName(), int.class);
            Map<String, Item> frozenItems = new HashMap<>();
            for (Object raw : Item.itemRegistry) if (raw instanceof Item) { Item value = (Item) raw; String key = (String) Item.itemRegistry.getNameForObject(value);
                if (key == null || frozenItems.put(key, value) != null) throw gap("ME输出物品注册键不唯一"); }
            items = Collections.unmodifiableMap(frozenItems); fluids = Collections.unmodifiableMap(new HashMap<>(FluidRegistry.getRegisteredFluids()));
            Object counter = cacheField.get(owner);
            ItemStack[] inventory = (ItemStack[]) call(backing, prototype);
            if (counter == null || counter.getClass() != counterType || inventory == null || inventory.length != 1) throw gap("ME输出固定本地资源形状变化");
        }
    }
    public static GregTechMEOutputStore resolve(ForgeGregTechMachines.Definition definition) throws IOException {
        if (definition == null) return null;
        GregTechMEOutputStore selected = null;
        for (String id : new String[] {"gregtech:me_item_output", "gregtech:me_fluid_output"}) {
            GregTechMetaBindings.Binding binding = definition.profiles.binding(id);
            if (!(binding instanceof Access)) continue;
            GregTechMEOutputStore value = ((Access) binding).resourceStore(definition);
            if (value == null || value.prototype != definition.prototype() || !id.equals(value.configurationId()) || selected != null) throw gap("ME输出cache固定owner缺失、重叠或不属于本次原型");
            selected = value;
        }
        return selected;
    }
    public boolean item() { return item; }
    public String medium() { return item ? "item" : "fluid"; }
    public String configurationId() { return item ? "gregtech:me_item_output" : "gregtech:me_fluid_output"; }
    public String resourceKey() { return GregTechMEOutputResources.resourceKey(item); }
    public SemanticValue resource(SemanticValue state) { return SemanticFields.get(SemanticFields.get(state, "resources"), resourceKey()); }
    public SemanticValue empty() { return GregTechMEOutputResources.empty(item); }
    public void shape(Object meta) throws IOException {
        requireFacts();
        if (meta == null || meta.getClass() != facts.type || !facts.canonical.equals(call(facts.name, meta))) throw gap("ME输出cache现场原型身份变化");
        try {
            Object owner = call(facts.provider, meta);
            if (owner == null || owner.getClass() != facts.providerType || facts.providerField.get(meta) != owner) throw gap("ME输出provider原引用形状变化");
            Object cache = facts.cacheField.get(owner);
            if (cache == null || cache.getClass() != facts.counterType)
                throw gap("ME输出provider/cache原引用形状变化");
            ItemStack[] inventory = (ItemStack[]) call(facts.backing, meta);
            if (inventory == null || inventory.length != 1) throw gap("ME输出drive必须为原真实一槽");
            if (meta != prototype) { Object tile = call(facts.base, meta);
                if (tile == null || call(facts.baseMeta, tile) != meta || (Integer) call(facts.baseId, tile) != product.damage) throw gap("ME输出cache载体身份变化"); }
        } catch (IllegalAccessException failure) { throw new IOException("读取ME输出固定资源引用失败", failure); }
    }
    public static final class Decoded {
        public final SemanticValue value; public final String problem;
        Decoded(SemanticValue value, String problem) { this.value = value; this.problem = problem; }
    }
    public Decoded decode(NBTTagCompound source) throws IOException {
        List<SemanticValue> entries = new ArrayList<>(); String problem = factsProblem;
        for (String legacy : new String[] {"cachedStack", "cachedItems", "cachedFluids"}) if (source.hasKey(legacy)) problem = append(problem, "ME输出旧" + legacy + "须原机迁移后重捕获");
        if (source.hasKey("cache") && !source.hasKey("cache", 9)) return new Decoded(empty(), append(problem, "ME输出cache不是LIST"));
        NBTTagList list = source.getTagList("cache", 10);
        if (source.hasKey("cache", 9)) { NBTTagList raw = (NBTTagList) source.getTag("cache"); if (raw.tagCount() > 0 && raw.func_150303_d() != 10) return new Decoded(empty(), append(problem, "ME输出cache必须为compound列表")); }
        Map<SemanticValue, Long> known = new LinkedHashMap<>(); Set<SemanticValue> overflow = new HashSet<>();
        for (int index = 0; index < list.tagCount(); index++) {
            try {
                NBTTagCompound raw = list.getCompoundTagAt(index); String payload = item ? "itemStack" : "fluidStack";
                if (raw.func_150296_c().size() != 2 || !raw.hasKey(payload, 10) || !raw.hasKey("size", 4) || raw.getLong("size") <= 0) throw gap("cache条目须完整单件根及正LONG size");
                NBTTagCompound single = (NBTTagCompound) raw.getCompoundTag(payload).copy(); SemanticValue template;
                if (item) { single.setByte("Count", (byte) 1); ItemStack stack = ItemStack.loadItemStackFromNBT(single);
                    if (stack == null) throw gap("ME输出物品没有原生注册引用");
                    template = GregTechDigitalChestStore.template(stack);
                    if (!single.equals(stack.writeToNBT(new NBTTagCompound()))) problem = append(problem, "ME输出物品完整原根不能往返"); }
                else { single.setInteger("Amount", 1); template = GregTechMEInputCodec.fluid(single);
                    if (!single.equals(GregTechMEInputCodec.fluidStack(template).writeToNBT(new NBTTagCompound()))) throw gap("ME输出流体原codec不能完整往返"); }
                // 原AE对内层数量饱和至INT_MAX；标准保存回证只附缺口，不抹去已独立解出的完整key与LONG。
                int count = (int) Math.min((long) Integer.MAX_VALUE, raw.getLong("size"));
                NBTTagCompound expected;
                if (item) { ItemStack restored = GregTechDigitalChestStore.restoreTemplate(template); restored.stackSize = count;
                    expected = restored.writeToNBT(new NBTTagCompound()); if (count > Byte.MAX_VALUE) expected.setInteger("Count", count); }
                else { FluidStack restored = GregTechMEInputCodec.fluidStack(template); restored.amount = count; expected = restored.writeToNBT(new NBTTagCompound()); }
                if (!raw.getCompoundTag(payload).equals(expected)) problem = append(problem, "ME输出cache标准内外数量与完整根读回不符");
                // 每个完整键先通过纯材料预算准入；单坏条目不让最终canonical抹去其它可计材料。
                SemanticValue one = GregTechMEOutputResources.canonical(item, Collections.singletonList(GregTechMEOutputResources.entry(template, raw.getLong("size"))));
                String templateProblem = GregTechMEOutputResources.validate(item, one); if (!templateProblem.isEmpty()) throw gap(templateProblem);
                try { known.put(template, Math.addExact(known.getOrDefault(template, 0L), raw.getLong("size"))); }
                catch (ArithmeticException invalid) { overflow.add(template); problem = append(problem, "ME输出同完整key数量超LONG"); }
            } catch (IOException | IllegalArgumentException | ArithmeticException invalid) { problem = append(problem, "cache[" + index + "]:" + invalid.getMessage()); }
        }
        long sum = 0;
        for (Map.Entry<SemanticValue, Long> entry : known.entrySet()) if (!overflow.contains(entry.getKey())) {
            try { long next = Math.addExact(sum, entry.getValue()); entries.add(GregTechMEOutputResources.entry(entry.getKey(), entry.getValue())); sum = next; }
            catch (ArithmeticException invalid) { problem = append(problem, "ME输出cache总量超LONG，保留其余已知材料与raw"); }
        }
        SemanticValue value = canonical(entries);
        try { if (facts != null) requireResource(value); } catch (IOException invalid) { problem = append(problem, invalid.getMessage()); }
        return new Decoded(value, problem);
    }
    public SemanticValue capture(NBTTagCompound source) throws IOException { Decoded result = decode(source); if (!result.problem.isEmpty()) throw gap(result.problem); return result.value; }
    public String sourceProblem(NBTTagCompound source) throws IOException { return decode(source).problem; }
    public void requireResource(SemanticValue value) throws IOException {
        requireFacts();
        String invalid = GregTechMEOutputResources.validate(item, value); if (!invalid.isEmpty()) throw gap(invalid);
        List<Object> natives = new ArrayList<>();
        for (Map.Entry<SemanticValue, Long> entry : GregTechMEOutputResources.totals(item, value).entrySet()) {
            Object next = create(entry.getKey(), entry.getValue());
            for (Object old : natives) if ((Boolean) call(facts.aeEquals, old, next)) throw gap("AE缓存会合并不同正式完整key");
            natives.add(next);
        }
    }
    public void require(SemanticValue state) throws IOException { requireResource(resource(state)); }
    public SemanticValue read(Object meta) throws IOException {
        shape(meta); Object owner = call(facts.provider, meta); Object counter = cache(owner);
        List<SemanticValue> entries = new ArrayList<>(); IOException[] failure = {null};
        ObjLongConsumer<Object> consume = (stack, amount) -> {
            if (failure[0] != null) return;
            try { if (amount <= 0) throw gap("ME输出cache公开条目须正LONG"); entries.add(GregTechMEOutputResources.entry(template(stack), amount)); }
            catch (IOException invalid) { failure[0] = invalid; }
        };
        call(facts.iterate, counter, consume); if (failure[0] != null) throw failure[0];
        SemanticValue result = canonical(entries); long sum = 0;
        for (long amount : GregTechMEOutputResources.totals(item, result).values()) sum = Math.addExact(sum, amount);
        if ((Long) call(facts.total, counter) != sum) throw gap("ME输出cache条目与原总量不符或溢出");
        requireResource(result); return result;
    }
    public boolean hasContents(Object meta) throws IOException { return !GregTechMEOutputResources.totals(item, read(meta)).isEmpty(); }
    public Map<SemanticValue, Long> delta(SemanticValue desired, SemanticValue before) throws IOException {
        requireResource(desired); requireResource(before);
        Map<SemanticValue, Long> wanted = GregTechMEOutputResources.totals(item, desired), held = GregTechMEOutputResources.totals(item, before), result = new LinkedHashMap<>();
        for (SemanticValue key : held.keySet()) if (!wanted.containsKey(key)) throw gap("ME输出cache生存目标不能删除已有完整key");
        for (Map.Entry<SemanticValue, Long> entry : wanted.entrySet()) { long amount = Math.subtractExact(entry.getValue(), held.getOrDefault(entry.getKey(), 0L));
            if (amount < 0) throw gap("ME输出cache生存目标不能减少已有完整key"); if (amount > 0) result.put(entry.getKey(), amount); }
        return Collections.unmodifiableMap(result);
    }
    public List<Material> materials(SemanticValue desired, SemanticValue before) throws IOException {
        List<SemanticValue> entries = new ArrayList<>(); for (Map.Entry<SemanticValue, Long> entry : delta(desired, before).entrySet()) entries.add(GregTechMEOutputResources.entry(entry.getKey(), entry.getValue()));
        return GregTechMEOutputResources.materials(item, canonical(entries));
    }
    public SemanticValue configurationState(Object meta, SemanticValue target) throws IOException {
        return SemanticFields.with(target, "resources", SemanticFields.with(SemanticFields.get(target, "resources"), resourceKey(), read(meta)));
    }
    public void preflightConfiguration(ForgeGregTechMachines.Definition definition, SemanticValue state, Object meta) throws IOException {
        if (resolve(definition) != this) throw gap("ME输出配置预检不属于本次固定资源owner");
        definition.profiles.preflight(definition, configurationState(meta, state), meta);
    }
    public void preflightNew(SemanticValue state) throws IOException { require(state); delta(resource(state), empty()); }
    public void preflightRewrite(Object meta, SemanticValue state) throws IOException {
        require(state); if (!resource(state).equals(read(meta))) throw gap("ME输出普通同TE配置必须保留现场cache，正差量归付费INSTALL");
    }
    public void removeSourceCache(NBTTagCompound tag) { for (String key : new String[] {"cache", "cachedStack", "cachedItems", "cachedFluids"}) tag.removeTag(key); }
    @Override public ConstructionCapability.Plan plan(Actual actual, Mode mode, boolean force, ForgeBlockContent content) throws IOException {
        return GregTechMEOutputConstruction.localPlan(this, actual, mode, force, content);
    }
    @Override public ConstructionCapability.Outcome execute(WorldServer world, int[] position, ConstructionCapability.Action action, ForgeBlockContent content, UUID actor, BooleanSupplier live) throws IOException {
        return GregTechMEOutputConstruction.executeLocal(this, world, position, action, content, actor, live);
    }
    @Override public void applyInstalled(TileEntity tile, SemanticValue target, ForgeGregTechMachines.Definition definition) throws IOException {
        GregTechMEOutputConstruction.applyInstalled(this, tile, target, definition);
    }
    @Override public Object prepareRestore(Object meta, SemanticValue target, boolean newMachine) throws IOException {
        require(target); SemanticValue held = read(meta);
        if (newMachine && !empty().equals(held)) throw gap("ME输出新机已有未归属cache，不能抵扣或覆盖");
        prepare(meta, target);
        return new RestoreToken(this, meta, target, held, newMachine);
    }
    @Override public void finishRestore(TileEntity tile, SemanticValue target, ForgeGregTechMachines.Definition definition, Object token) throws IOException {
        if (!(token instanceof RestoreToken)) throw new IOException("ME输出恢复缺所属资源token");
        RestoreToken before = (RestoreToken) token;
        try {
            if (before.store != this || before.consumed || !target.equals(before.target) || resolve(definition) != this || !definition.matches(tile)
                || tile.getClass().getMethod("getMetaTileEntity").invoke(tile) != before.meta || call(facts.provider, before.meta) != before.owner
                || cache(before.owner) != before.counter || !before.held.equals(read(before.meta))) throw new IOException("ME输出恢复角色、固定owner或原cache已变化");
            // 原生load可以重建drive ItemStack；这里不把跨load的drive引用强当合同，setter阶段另有局部Guard。
            Session session = prepare(before.meta, target); before.consumed = true; session.write();
        } catch (ReflectiveOperationException failure) { throw new IOException("ME输出恢复原载体身份读回失败", ForgeGregTechMachines.cause(failure)); }
    }
    private static final class RestoreToken {
        final GregTechMEOutputStore store; final Object meta, owner, counter;
        final SemanticValue target, held; final boolean newMachine; boolean consumed;
        RestoreToken(GregTechMEOutputStore store, Object meta, SemanticValue target, SemanticValue held, boolean newMachine) throws IOException {
            this.store = store; this.meta = meta; this.target = target; this.held = held; this.newMachine = newMachine;
            owner = call(store.facts.provider, meta); counter = store.cache(owner);
        }
    }
    public Guard guard(Object meta) throws IOException { return new Guard(this, meta); }
    public static final class Guard {
        private final GregTechMEOutputStore store;
        private final Object meta, owner, counter;
        private final ItemStack[] inventory;
        private final ItemStack drive;
        private final NBTTagCompound driveData;
        private final long eu, steam;
        private final SemanticValue cache;
        Guard(GregTechMEOutputStore store, Object meta) throws IOException {
            this.store = store; this.meta = meta; cache = store.read(meta); owner = call(store.facts.provider, meta); counter = store.cache(owner);
            inventory = (ItemStack[]) call(store.facts.backing, meta); drive = inventory[0]; driveData = stackTag(drive);
            eu = (Long) call(store.facts.energy, meta); steam = (Long) call(store.facts.steam, meta);
        }
        private void references() throws IOException {
            store.shape(meta);
            if (call(store.facts.provider, meta) != owner || store.cache(owner) != counter || call(store.facts.backing, meta) != inventory || inventory[0] != drive
                || !java.util.Objects.equals(driveData, stackTag(inventory[0])) || (Long) call(store.facts.energy, meta) != eu || (Long) call(store.facts.steam, meta) != steam)
                throw new IOException("ME输出配置/提交改变provider、cache、drive引用或其余真实资源");
        }
        public void verify() throws IOException { references(); if (!cache.equals(store.read(meta))) throw new IOException("ME输出配置改变已有cache完整key或LONG量"); }
    }
    public Session prepare(Object meta, SemanticValue target) throws IOException {
        require(target); Guard guard = guard(meta); Map<SemanticValue, Long> delta = delta(resource(target), guard.cache);
        if (!delta.isEmpty()) try { if (facts.voidCell.getBoolean(guard.owner)) throw gap("ME输出当前voidcell会吞新增产物，保留现场与供给"); }
        catch (IllegalAccessException failure) { throw new IOException("读取ME输出void资源策略失败", failure); }
        return new Session(this, meta, target, guard, delta);
    }
    public static final class Session {
        private final GregTechMEOutputStore store; private final Object meta;
        private final SemanticValue target; private final Guard before;
        private final Map<SemanticValue, Long> delta;
        private final List<Material> materials;
        private boolean started;
        Session(GregTechMEOutputStore store, Object meta, SemanticValue target, Guard before, Map<SemanticValue, Long> delta) throws IOException {
            this.store = store; this.meta = meta; this.target = target; this.before = before; this.delta = delta;
            materials = store.materials(store.resource(target), before.cache);
        }
        public List<Material> materials() { return materials; }
        /** 一次提交；第一条add发出后失败由外层UNKNOWN保预扣，不猜退款或重试。 */
        public List<Material> write() throws IOException {
            if (started) throw new IOException("ME输出cache会话已经消费"); before.verify();
            try { if (!delta.isEmpty() && store.facts.voidCell.getBoolean(before.owner)) throw gap("ME输出void策略在写前变化"); }
            catch (IllegalAccessException failure) { throw new IOException("读取ME输出void策略失败", failure); }
            started = true;
            for (Map.Entry<SemanticValue, Long> entry : delta.entrySet()) call(store.facts.add, before.owner, store.create(entry.getKey(), entry.getValue()));
            before.references(); if (!store.resource(target).equals(store.read(meta))) throw new IOException("ME输出cache正常add后完整key/LONG读回不符");
            return materials;
        }
    }
    private SemanticValue canonical(List<SemanticValue> entries) throws IOException {
        try { return GregTechMEOutputResources.canonical(item, entries); }
        catch (IllegalArgumentException | ArithmeticException invalid) { throw gap(invalid.getMessage()); }
    }
    private Object cache(Object owner) throws IOException { try { return facts.cacheField.get(owner); } catch (IllegalAccessException failure) { throw new IOException("读取原cache引用失败", failure); } }
    private Object create(SemanticValue template, long amount) throws IOException {
        Object nativeStack;
        if (item) {
            ItemStack stack = GregTechDigitalChestStore.restoreTemplate(template); Item fixed = facts.items.get(SemanticFields.text(template, "identity"));
            if (fixed == null || stack.getItem() != fixed || Item.itemRegistry.getObject(SemanticFields.text(template, "identity")) != fixed) throw gap("ME输出物品完整key固定引用变化");
            nativeStack = call(facts.aeCreate, null, stack);
        } else {
            FluidStack stack = GregTechMEInputCodec.fluidStack(template); Fluid fixed = facts.fluids.get(SemanticFields.text(template, "fluid"));
            if (fixed == null || stack.getFluid() != fixed || FluidRegistry.getFluid(fixed.getName()) != fixed) throw gap("ME输出流体完整key固定引用变化");
            nativeStack = call(facts.aeCreate, null, stack);
        }
        if (nativeStack == null || nativeStack.getClass() != facts.aeType) throw gap("ME输出AE模板没有固定原类型");
        call(facts.aeSetCount, nativeStack, amount);
        if (!template.equals(template(nativeStack))) throw gap("AE正规化改变正式完整key，含空tag折null边界");
        return nativeStack;
    }
    private SemanticValue template(Object stack) throws IOException {
        if (stack == null || stack.getClass() != facts.aeType) throw gap("ME输出cache条目不是固定AE实现");
        if (item) { ItemStack single = ((ItemStack) call(facts.aeStack, stack)).copy(); single.stackSize = 1; return GregTechDigitalChestStore.template(single); }
        FluidStack single = ((FluidStack) call(facts.aeStack, stack)).copy(); single.amount = 1;
        return GregTechMEInputCodec.fluid(single.writeToNBT(new NBTTagCompound()));
    }
    private static NBTTagCompound stackTag(ItemStack stack) { return stack == null ? null : stack.writeToNBT(new NBTTagCompound()); }
    private static boolean immutable(Field field) { return Modifier.isFinal(field.getModifiers()) && !Modifier.isStatic(field.getModifiers()); }
    private static String append(String old, String next) { return old.isEmpty() ? next : old + ";" + next; }
    private static Method owned(Class<?> type, String name, String owner, Class<?> result, Class<?>... arguments) throws ReflectiveOperationException, IOException {
        Method method = type.getMethod(name, arguments);
        if (!method.getDeclaringClass().getName().equals(owner) || method.getReturnType() != result || !Modifier.isPublic(method.getModifiers())
            || Modifier.isStatic(method.getModifiers()) != "create".equals(name)) throw gap("ME输出资源公开ABI变化：" + name);
        return method;
    }
    private static Object call(Method method, Object target, Object... args) throws IOException {
        try { return method.invoke(target, args); }
        catch (ReflectiveOperationException | RuntimeException failure) { throw new IOException("ME输出资源原入口失败：" + method.getName(), ForgeGregTechMachines.cause(failure)); }
    }
    private static ForgeBlockContent.HostEncodingGap gap(String message) { return new ForgeBlockContent.HostEncodingGap(message); }
}
