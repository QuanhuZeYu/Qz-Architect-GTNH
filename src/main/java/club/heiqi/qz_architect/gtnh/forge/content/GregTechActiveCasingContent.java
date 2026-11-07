package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.block.Block;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;
import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.ModContainer;
import gregtech.api.enums.ItemList;
import club.heiqi.qz_architect.core.capture.CaptureJob;
import club.heiqi.qz_architect.core.capture.CaptureRequest;
import club.heiqi.qz_architect.core.capture.ContentAssembler;
import club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation;
import club.heiqi.qz_architect.core.construction.ConstructionData.Material;
import club.heiqi.qz_architect.core.content.RecordRef;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechActiveCasingSemantics;
import club.heiqi.qz_architect.platform.forge.ForgeCaptureSource;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.content.ForgeSourceInput;
import club.heiqi.qz_architect.platform.forge.content.NbtSnapshot;
import club.heiqi.qz_architect.platform.forge.content.VanillaCaptureAdapter;

/** 固定ItemList成品表与服务端活跃观测。生命周期由主控统一注册，不把观测写进安装metadata。 */
public final class GregTechActiveCasingContent implements ForgeBlockContent.Adapter, ForgeSourceInput.SourceAdapter, ForgeCaptureSource.BlockSnapshot {
    private final String identity;
    private final Table table;
    private final Map<String,GregTechBlockContent.NamedBlock> readonlyNames;
    private final List<GregTechBlockContent.NamedBlock> readonlyEntries;
    private GregTechActiveCasingContent(String identity, Table table) {
        this.identity = identity; this.table = table;
        Map<String,GregTechBlockContent.NamedBlock> names=new LinkedHashMap<>();
        // 仅本Active owner的基础CASING表；30是14的活跃纹理派生，不能投影为世界变体。
        if(GregTechActiveCasingSemantics.CASING.equals(identity)&&table.problem.isEmpty())for(Entry entry:table.entries.values())
            if(entry.meta>=0&&entry.meta<=15){String variant=SemanticFields.text(entry.state,"variant");names.put(variant,new GregTechBlockContent.NamedBlock(identity,variant,table.block,entry.meta,this));}
        readonlyNames=Collections.unmodifiableMap(names);readonlyEntries=Collections.unmodifiableList(new java.util.ArrayList<>(names.values()));
    }
    /** 固定Active表的只读canonical投影，不注册第二份内容身份或source owner。 */
    public List<GregTechBlockContent.NamedBlock> readonlyNamedBlocks(){return readonlyEntries;}
    public GregTechBlockContent.NamedBlock readonlyNamedBlock(String variant){return readonlyNames.get(variant);}
    String namedProblem(GregTechBlockContent.NamedBlock named){
        if(!GregTechActiveCasingSemantics.CASING.equals(identity)||named==null||!identity.equals(named.identity)||readonlyNames.get(named.variant)!=named
            ||named.activeSource!=this||named.block!=table.block||named.metadata<0||named.metadata>15)return "Active仓背景不属于本次固定CASING表";
        Entry entry=table.names.get(named.variant);if(entry==null||entry.meta!=named.metadata)return "Active仓背景canonical与基础metadata不一致";
        try{if(table.block==null||table.block.getClass()!=Class.forName(expectedClass(identity),false,GregTechActiveCasingContent.class.getClassLoader()))return "Active仓背景原生classSpace不符";}
        catch(ClassNotFoundException|LinkageError unavailable){return "Active仓背景原生classSpace不可用";}
        return appearanceProblem(entry.state);
    }
    public static Map<String, GregTechActiveCasingContent> prepare() {
        Map<String, Builder> builders = new LinkedHashMap<>();
        String problem = ""; Tracker tracker = null;
        try {
            if (!targetVersion()) throw gap("当前宿主缺少GT5.09.54.265活跃机壳ABI");
            tracker = new Tracker();
            for (String identity : GregTechActiveCasingSemantics.identities()) {
                Object block = Block.blockRegistry.getObject(identity);
                if (block instanceof Block && block.getClass().getName().equals(expectedClass(identity))
                    && identity.equals(Block.blockRegistry.getNameForObject(block))) builders.put(identity, new Builder((Block) block));
            }
            for (ItemList part : ItemList.values()) {
                if (!part.hasBeenSet()) continue;
                ItemStack stack = part.getInternalStack_unsafe();
                if (stack == null || stack.hasTagCompound() || stack.getItemDamage() < 0 || stack.getItemDamage() > 15) continue;
                Block block = Block.getBlockFromItem(stack.getItem());
                String identity = (String) Block.blockRegistry.getNameForObject(block);
                Builder builder = builders.get(identity);
                if (builder == null || builder.block != block || Item.getItemFromBlock(block) != stack.getItem()) continue;
                builder.add(identity, stack.getItemDamage(), "gregtech:" + part.name());
            }
        } catch (ReflectiveOperationException | IOException | LinkageError invalid) { problem = "GT活跃机壳宿主ABI不可用：" + invalid.getMessage(); }
        Map<String, GregTechActiveCasingContent> result = new LinkedHashMap<>();
        for (String identity : GregTechActiveCasingSemantics.identities()) {
            Builder builder = builders.get(identity);
            result.put(identity, new GregTechActiveCasingContent(identity, new Table(builder, tracker,
                problem.isEmpty() && builder == null ? "当前GT宿主缺少265精确机壳方块" : problem)));
        }
        return Collections.unmodifiableMap(result);
    }
    public static boolean targetVersion() {
        ModContainer mod = Loader.instance().getIndexedModList().get("gregtech");
        return mod != null && "5.09.54.265".equals(mod.getVersion());
    }
    public static String expectedClass(String identity) {
        return GregTechActiveCasingSemantics.CASING.equals(identity) ? "gregtech.common.blocks.BlockCasings1"
            : GregTechActiveCasingSemantics.COIL.equals(identity) ? "gregtech.common.blocks.BlockCasings5"
            : GregTechActiveCasingSemantics.FOUNDRY.equals(identity) ? "gregtech.common.blocks.BlockCasingsFoundry" : "";
    }
    public String identity() { return identity; }
    public Block block() { return table.block; }
    public int coverage() { return table.names.size(); }
    public String appearanceProblem(SemanticValue state) {
        String invalid = GregTechActiveCasingSemantics.problem(identity, state);
        if (!invalid.isEmpty()) return invalid;
        if (!table.problem.isEmpty()) return table.problem;
        if (!targetVersion() || table.block == null || !table.block.getClass().getName().equals(expectedClass(identity))
            || Block.blockRegistry.getObject(identity) != table.block || table.item == null || Item.getItemFromBlock(table.block) != table.item
            || table.itemName == null || !table.itemName.equals(Item.itemRegistry.getNameForObject(table.item)) || Item.itemRegistry.getObject(table.itemName) != table.item)
            return "GT机壳固定注册绑定已失效";
        return entry(state) == null ? "GT宿主没有该机壳命名成品" : "";
    }
    @Override public String problem(SemanticValue state) {
        String invalid = appearanceProblem(state);
        if (!invalid.isEmpty()) return invalid;
        SemanticValue value = GregTechActiveCasingSemantics.defaults(identity, state);
        String up = SemanticFields.text(value, "up"), axis = SemanticFields.text(value, "axis");
        return up != null && !up.equals("up") ? "GT宿主不能编码该机壳倾斜或倒置上方"
            : axis != null && !axis.equals("y") ? "GT宿主不能编码该机壳横置固有轴" : "";
    }
    public int appearanceMetadata(SemanticValue state) {
        String invalid = appearanceProblem(state);
        if (!invalid.isEmpty()) throw new IllegalArgumentException(invalid);
        return entry(state).meta;
    }
    public boolean needsActive(SemanticValue state) { return sensitive(identity, appearanceMetadata(state)); }
    public static boolean sensitive(String identity, int metadata) {
        return GregTechActiveCasingSemantics.COIL.equals(identity) || GregTechActiveCasingSemantics.CASING.equals(identity) && metadata == 14
            || GregTechActiveCasingSemantics.FOUNDRY.equals(identity) && (metadata == 4 || metadata == 12);
    }
    @Override public int encode(SemanticValue state) { return problem(state).isEmpty() ? entry(state).meta : -1; }
    @Override public List<Material> materials(Interpretation value) throws IOException {
        // 材料不依赖观测、也不因宿主不能放置倾斜目标而丢失真实成品描述。
        String invalid = appearanceProblem(value.state);
        if (!invalid.isEmpty()) throw gap(invalid);
        return Collections.singletonList(new Material(table.itemName, entry(value.state).meta, 1));
    }
    @Override public club.heiqi.qz_architect.core.construction.ConstructionData.Capability construction(
        club.heiqi.qz_architect.core.construction.ConstructionData.Capability delegate, ForgeBlockContent content) {
        return NamedBlockPlacementMaterials.wrap(delegate, content);
    }
    @Override public boolean requiresSource() { return false; }
    @Override public SemanticValue decode(String contract, int metadata) {
        Entry entry = identity.equals(contract) ? table.entries.get(metadata) : null;
        return entry == null ? null : entry.state;
    }
    @Override public SemanticValue observe(int metadata, NBTTagCompound data) { return extras(identity, decode(identity, metadata), data, true, 0, 0, 0); }
    @Override public SemanticValue extras(String contract, SemanticValue state, NBTTagCompound data, boolean captured, long x, long y, long z) {
        if (state == null) return null;
        SemanticValue complete = SemanticFields.get(state, "semantic_complete");
        if (complete != null && (complete.type != SemanticValue.Type.BOOLEAN || complete.bits() == 0)) return gap(state, "GT机壳正式状态明确不完整");
        if (data != null) return gap(state, "GT活跃机壳不接受未解释原生NBT来源");
        return GregTechActiveCasingSemantics.defaults(identity, state);
    }
    /** 未来宿主SOURCE/capture把已保存facts传入此口；不查询世界，不回写基础metadata。 */
    @Override public SemanticValue observations(String contract, SemanticValue state, SemanticValue facts) throws IOException {
        if (!identity.equals(contract) || state == null) return state;
        return GregTechActiveCasingSemantics.observations(state, facts);
    }
    /** 宿主线程只读实际serverworld。空facts表示本变体不依赖活跃观测，绝不把缺观测猜成false。 */
    @Override public SemanticValue observations(Chunk chunk, Block block, int metadata, int x, int y, int z, CaptureRequest request, long maximumBytes) throws IOException {
        if (block != table.block || block == null || !block.getClass().getName().equals(expectedClass(identity))
            || !targetVersion() || !table.problem.isEmpty() || !table.entries.containsKey(metadata)) throw gap("GT机壳观测的固定方块或基础metadata不符");
        SemanticValue facts = SemanticValue.properties();
        if (sensitive(identity, metadata)) {
            if (chunk == null || !(chunk.worldObj instanceof WorldServer) || chunk.worldObj.isRemote || table.tracker == null) throw gap("GT机壳缺少可靠服务端活跃观测能力");
            boolean active = table.tracker.active(chunk.worldObj, x, y, z);
            facts = SemanticFields.with(facts, GregTechActiveCasingSemantics.ACTIVE, SemanticValue.bool(active));
        }
        if (facts.memoryBytes() > maximumBytes) throw new CaptureJob.SnapshotSpaceException("GT机壳观测超过宿主本格字节预算");
        return facts;
    }
    public RecordRef capture(ForgeCaptureSource.Cell cell, ContentAssembler assembler) throws IOException {
        // 捕获解释与BlockSnapshot使用同一实例的固定编码表，不读取后续全局SourceAdapter。
        SemanticValue state = decode(cell.identity, cell.metadata);
        if (state == null) state = gap(SemanticValue.properties(), "GT机壳来源基础metadata没有命名成品绑定");
        state = extras(identity, state, cell.nbt == null ? null : NbtSnapshot.decode(cell.nbt), true, cell.x, cell.y, cell.z);
        state = observations(identity, state, cell.observations);
        VanillaCaptureAdapter.remaining(cell, assembler, cell.nbt);
        return assembler.content(identity, state);
    }
    private Entry entry(SemanticValue state) { return table.names.get(SemanticFields.text(state, "variant")); }
    private static final class Entry {
        final int meta; final SemanticValue state;
        Entry(String identity, int meta, String variant) {
            this.meta = meta;
            state = GregTechActiveCasingSemantics.defaults(identity, SemanticValue.properties(
                SemanticValue.property("variant", SemanticValue.text(variant)), SemanticValue.property("block_entity", SemanticValue.bool(false)),
                SemanticValue.property("semantic_complete", SemanticValue.bool(true))));
        }
    }
    private static final class Builder {
        final Block block; final Map<Integer, Entry> entries = new LinkedHashMap<>(); final Map<String, Entry> names = new LinkedHashMap<>();
        Builder(Block block) { this.block = block; }
        void add(String identity, int meta, String variant) {
            Entry entry = entries.get(meta);
            // 同一meta多别名固定取ItemList声明顺序首名；只发布能与读回完全一致的名称。
            if (entry == null) { entry = new Entry(identity, meta, variant); entries.put(meta, entry); names.put(variant, entry); }
        }
    }
    private static final class Table {
        final Block block; final Item item; final String itemName, problem; final Tracker tracker;
        final Map<Integer, Entry> entries; final Map<String, Entry> names;
        Table(Builder builder, Tracker tracker, String problem) {
            block = builder == null ? null : builder.block;
            item = block == null ? null : Item.getItemFromBlock(block);
            itemName = item == null ? null : (String) Item.itemRegistry.getNameForObject(item);
            this.problem = problem; this.tracker = tracker;
            entries = Collections.unmodifiableMap(builder == null ? new LinkedHashMap<>() : new LinkedHashMap<>(builder.entries));
            names = Collections.unmodifiableMap(builder == null ? new LinkedHashMap<>() : new LinkedHashMap<>(builder.names));
        }
    }
    private static final class Tracker {
        final Method query;
        Tracker() throws ReflectiveOperationException, IOException {
            Class<?> type = Class.forName("gregtech.common.data.GTCoilTracker", false, GregTechActiveCasingContent.class.getClassLoader());
            query = type.getMethod("isCoilActive", World.class, int.class, int.class, int.class);
            if (query.getDeclaringClass() != type || query.getReturnType() != boolean.class || !Modifier.isStatic(query.getModifiers())) throw gap("GT265活跃观测方法ABI不符");
        }
        boolean active(World world, int x, int y, int z) throws IOException {
            try { return (Boolean) query.invoke(null, world, x, y, z); }
            catch (InvocationTargetException failure) { throw new IOException("GT机壳服务端活跃观测失败", ForgeGregTechMachines.cause(failure)); }
            catch (ReflectiveOperationException failure) { throw new IOException("GT机壳固定活跃观测ABI不可调用", failure); }
        }
    }
    private static SemanticValue gap(SemanticValue state, String reason) { return SemanticFields.with(state, "semantic_gap", SemanticValue.text(reason)); }
    private static ForgeBlockContent.HostEncodingGap gap(String reason) { return new ForgeBlockContent.HostEncodingGap(reason); }
}
