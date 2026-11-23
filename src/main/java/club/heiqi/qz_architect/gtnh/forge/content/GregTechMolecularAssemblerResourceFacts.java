package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Set;
import java.util.NavigableSet;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMolecularAssemblerProfile.Resources;
import club.heiqi.qz_architect.platform.forge.content.ForgeSemanticNbt;

/** 任务快照在原生保存前直接读取，不触发Orb刷盘、任务解码或AE代理初始化。 */
final class GregTechMolecularAssemblerResourceFacts {
    private GregTechMolecularAssemblerResourceFacts() {}
    static boolean matches(Object p) { return GregTechMolecularAssemblerFacts.matches(p); }
    static club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent.HostEncodingGap gap(String p) { return GregTechMolecularAssemblerFacts.gap(p); }
    static NBTTagCompound jobs() { NBTTagCompound j = new NBTTagCompound(); j.setTag("cachedAeJobs", new NBTTagList()); j.setBoolean("aeJobsDirty", false); return j; }
    static SemanticValue resource(NBTTagCompound raw) throws IOException {
        if (raw == null) throw gap("资源来源NBT缺席");
        NBTTagCompound out = new NBTTagCompound(); out.setTag("cachedOutputs", raw.hasKey("cachedOutputs") ? raw.getTag("cachedOutputs").copy() : new NBTTagList());
        NBTTagCompound j = raw.hasKey("lmaLiveJobs", 10) ? (NBTTagCompound) raw.getCompoundTag("lmaLiveJobs").copy() : jobs();
        // 普通库存仍只由共同owner计账，此处仅保留slot1任务证据，不提供重复物品writer。
        if (raw.hasKey("Inventory")) {
            if (!raw.hasKey("Inventory", 9)) j.setTag("invalidInventory", raw.getTag("Inventory").copy());
            else { NBTTagList inv = raw.getTagList("Inventory", 10); for (int i = 0; i < inv.tagCount(); i++) {
                NBTTagCompound entry = inv.getCompoundTagAt(i); if (entry.getInteger("IntSlot") == 1) j.setTag("slot1InventoryEvidence", inv.copy());
            } }
        }
        return Resources.resources(ForgeSemanticNbt.project(out), ForgeSemanticNbt.project(j));
    }
    static void requireZeroSource(NBTTagCompound raw) throws IOException { requireZeroResources(resource(raw)); }
    static void requireZeroResources(SemanticValue resources) throws IOException {
        SemanticValue encoded = SemanticFields.get(resources, Resources.OUTPUTS), encodedJobs = SemanticFields.get(resources, Resources.JOBS);
        if (encoded == null || encodedJobs == null) throw gap("目标需完整产出及任务资源");
        NBTTagCompound out = ForgeSemanticNbt.compound(encoded), j = ForgeSemanticNbt.compound(encodedJobs);
        if (!encoded.equals(ForgeSemanticNbt.project(out)) || !encodedJobs.equals(ForgeSemanticNbt.project(j))) throw gap("typed资产不能无损往返");
        if (out.func_150296_c().size() != 1 || !out.hasKey("cachedOutputs", 9) || ((NBTTagList) out.getTag("cachedOutputs")).tagCount() != 0) throw gap("cachedOutputs完整资产已保留，当前仅恢复空产出");
        if (!j.hasKey("cachedAeJobs", 9) || ((NBTTagList) j.getTag("cachedAeJobs")).tagCount() != 0 || !j.hasKey("aeJobsDirty", 1) || j.getBoolean("aeJobsDirty")) throw gap("AE任务缓存或dirty证据完整保留，当前无任务恢复能力");
        for (Object key : j.func_150296_c()) if (!"cachedAeJobs".equals(key) && !"aeJobsDirty".equals(key)) throw gap("Orb/任务现场证据完整保留，当前仅支持无Orb任务冷态");
    }
    static final class SourceFacts extends GregTechMolecularAssemblerFacts.SourceFacts {
        final Field outputs, jobsField, dirty, orb, records, setRecords;
        final Class<?> listType, stackType, concreteList, concreteStack, hashSet;
        final Method item, size, serialize;
        SourceFacts(Object prototype) throws ReflectiveOperationException, IOException {
            super(prototype);
            listType = nativeClass("appeng.api.storage.data.IItemList"); stackType = nativeClass("appeng.api.storage.data.IAEItemStack");
            outputs = GregTechMolecularAssemblerFacts.declared(type, "cachedOutputs", listType, Modifier.PRIVATE, false);
            jobsField = GregTechMolecularAssemblerFacts.declared(type, "cachedAeJobs", List.class, Modifier.PRIVATE, false);
            dirty = GregTechMolecularAssemblerFacts.declared(type, "aeJobsDirty", boolean.class, Modifier.PRIVATE, false);
            orb = GregTechMolecularAssemblerFacts.declared(type, "cachedDataOrb", ItemStack.class, Modifier.PRIVATE, false);
            concreteList = nativeClass("appeng.util.item.ItemList"); concreteStack = nativeClass("appeng.util.item.AEItemStack");
            hashSet = nativeClass("it.unimi.dsi.fastutil.objects.ObjectOpenHashSet");
            records = GregTechMolecularAssemblerFacts.declared(concreteList, "records", NavigableSet.class, Modifier.PRIVATE, false);
            setRecords = GregTechMolecularAssemblerFacts.declared(concreteList, "setRecords", hashSet, Modifier.PRIVATE, true);
            serialize = method(concreteStack, "writeToNBT", concreteStack.getName(), void.class, NBTTagCompound.class);
            item = method(stackType, "getItemStack", stackType.getName(), ItemStack.class);
            size = method(nativeClass("appeng.api.storage.data.IAEStack"), "getStackSize", "appeng.api.storage.data.IAEStack", long.class);
        }
        NBTTagCompound snapshot(Object meta) throws IOException {
            if (meta == null || meta.getClass() != type) throw gap("资源精确运行类变化");
            Object output = read(outputs, meta); if (output == null || output.getClass() != concreteList) throw gap("AE产出容器精确布局变化");
            Object ordered = read(records, output), hashed = read(setRecords, output);
            if (ordered != null && !(ordered instanceof NavigableSet) || hashed == null || hashed.getClass() != hashSet) throw gap("AE产出backing布局变化");
            // ItemList.iterator是MeaningfulItemIterator，hasNext会parent.remove非meaningful项。
            // 直接复制两个backing的引用，不调用该迭代器、copy或过滤API，所有非正数量/metadata都保留。
            Object[] sorted = ordered == null ? new Object[0] : ((Set<?>) ordered).toArray(), unsorted = ((Set<?>) hashed).toArray();
            IdentityHashMap<Object, Boolean> seen = new IdentityHashMap<>(); ArrayList<Object> allRecords = new ArrayList<>();
            for (Object stack : sorted) if (!seen.containsKey(stack)) { seen.put(stack, true); allRecords.add(stack); }
            for (Object stack : unsorted) if (!seen.containsKey(stack)) { seen.put(stack, true); allRecords.add(stack); }
            NBTTagCompound raw = new NBTTagCompound(); NBTTagList pending = new NBTTagList();
            for (Object stack : allRecords) {
                NBTTagCompound entry = new NBTTagCompound();
                if (stack == null) entry.setBoolean("null", true);
                else {
                    if (stack.getClass() != concreteStack) throw gap("AE产出项精确类型变化");
                    ItemStack value = (ItemStack) call(item, stack);
                    if (value != null) entry.setTag("itemStack", value.copy().writeToNBT(new NBTTagCompound()));
                    entry.setLong("size", (Long) call(size, stack));
                    NBTTagCompound metadata = new NBTTagCompound(); call(serialize, stack, metadata); entry.setTag("aeRecord", metadata.copy());
                }
                pending.appendTag(entry);
            }
            raw.setTag("cachedOutputs", pending); NBTTagCompound j = jobs(); Object actual = read(jobsField, meta);
            if (actual != null) {
                if (!(actual instanceof List)) throw gap("AE任务缓存布局变化"); NBTTagList all = new NBTTagList();
                for (Object job : (List<?>) actual) { NBTTagCompound entry = new NBTTagCompound(); NBTTagList items = new NBTTagList();
                    if (!(job instanceof List)) throw gap("AE任务条目布局变化");
                    for (Object value : (List<?>) job) { NBTTagCompound copy = new NBTTagCompound();
                        if (value == null) copy.setBoolean("null", true); else if (value instanceof ItemStack) copy.setTag("itemStack", ((ItemStack) value).copy().writeToNBT(new NBTTagCompound())); else throw gap("AE任务物品布局变化"); items.appendTag(copy);
                    } entry.setTag("job", items); all.appendTag(entry);
                } j.setTag("cachedAeJobs", all);
            }
            j.setBoolean("aeJobsDirty", (Boolean) read(dirty, meta)); ItemStack cached = (ItemStack) read(orb, meta);
            if (cached != null) j.setTag("cachedDataOrb", cached.copy().writeToNBT(new NBTTagCompound()));
            ItemStack[] ordinary = (ItemStack[]) read(inventory, meta);
            if (ordinary == null || ordinary.length != 2) throw gap("真实普通两槽变化");
            if (ordinary[1] != null) j.setTag("slot1", ordinary[1].copy().writeToNBT(new NBTTagCompound()));
            raw.setTag("lmaLiveJobs", j); return raw;
        }
        void requireZeroLive(Object meta) throws IOException { requireZeroSource(snapshot(meta)); }
        void requireTarget(SemanticValue state) throws IOException {
            requireZeroResources(SemanticFields.get(state, "resources"));
            SemanticValue raw = SemanticFields.get(state, "properties"); if (raw != null) requireZeroSource(ForgeSemanticNbt.compound(raw));
        }
    }
    static final class OperationFacts {
        final SourceFacts source;
        OperationFacts(SourceFacts s) throws ReflectiveOperationException, IOException { source = s; method(s.type, "loadNBTData", GregTechMolecularAssemblerFacts.TYPE, void.class, NBTTagCompound.class); s.requireZeroLive(s.registry.prototype); }
        void requireZero(Object meta) throws IOException { source.requireZeroLive(meta); source.requireNetworkLive(meta); }
    }
}
