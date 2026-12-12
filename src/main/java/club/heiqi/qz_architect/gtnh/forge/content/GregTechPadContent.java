package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.block.Block;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;

import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.ModContainer;
import gregtech.api.enums.ItemList;
import club.heiqi.qz_architect.core.construction.ConstructionData;
import club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation;
import club.heiqi.qz_architect.core.construction.ConstructionData.Material;
import club.heiqi.qz_architect.core.content.ContentRegistry;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechPadSemantics;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.content.ForgeSemanticNbt;
import club.heiqi.qz_architect.platform.forge.content.ForgeSourceInput;
import club.heiqi.qz_architect.platform.forge.content.VanillaCaptureAdapter;

/** GT265 薄垫以正式命名种类裁决支撑，原生metadata只在捕获和安装编码边界使用。 */
public final class GregTechPadContent implements ForgeBlockContent.Adapter, ForgeSourceInput.SourceAdapter {
    private static final String IDENTITY = GregTechPadSemantics.IDENTITY;
    private static final String PROVIDER = GregTechPadSemantics.PROVIDER;
    private static volatile Table current;
    private static volatile long revision;
    private static boolean installed;
    private final Table table;
    private GregTechPadContent(Table table) { this.table = table; }

    public static synchronized void install() {
        if (installed) return;
        register(null, null);
        installed = true;
    }
    private static void register(Table table, String replaces) {
        GregTechPadContent adapter = new GregTechPadContent(table);
        ForgeBlockContent.register(IDENTITY, PROVIDER, replaces, adapter);
        ForgeSourceInput.register(IDENTITY, PROVIDER, replaces, adapter);
    }
    public static void capture(VanillaCaptureAdapter blocks) {
        ContentRegistry<VanillaCaptureAdapter.Capability> registry = blocks.registry();
        registry.register(IDENTITY, PROVIDER, null, (cell, assembler) -> {
            SemanticValue state = blocks.captureState(cell);
            VanillaCaptureAdapter.remaining(cell, assembler, cell.nbt);
            return assembler.content(IDENTITY, state);
        });
    }
    public static boolean supportedHost() {
        ModContainer mod = Loader.instance().getIndexedModList().get("gregtech");
        return mod != null && "5.09.54.265".equals(mod.getVersion());
    }
    /** loadComplete发布不可变物品/编码快照，已有消费者继续使用原先的表。 */
    public static synchronized void publish() {
        install();
        Table next = null;
        if (supportedHost()) {
            Object candidate = Block.blockRegistry.getObject(IDENTITY);
            if (candidate instanceof Block && IDENTITY.equals(Block.blockRegistry.getNameForObject(candidate))
                && "gregtech.common.blocks.BlockPad".equals(candidate.getClass().getName())) {
                Block block = (Block) candidate;
                if (!block.hasTileEntity(0) && !block.hasTileEntity(1)) {
                    Map<String, Entry> entries = new LinkedHashMap<>();
                    add(entries, block, ItemList.PadBouncy, GregTechPadSemantics.BOUNCY, 0);
                    add(entries, block, ItemList.PadSticky, GregTechPadSemantics.STICKY, 1);
                    next = new Table(block, entries);
                }
            }
        }
        current = next;
        register(next, PROVIDER);
        revision++;
    }
    private static void add(Map<String, Entry> entries, Block block, ItemList part, String variant, int metadata) {
        if (!variant.equals("gregtech:" + part.name()) || !part.hasBeenSet()) return;
        ItemStack stack = part.getInternalStack_unsafe();
        if (stack == null || stack.getItem() == null || stack.hasTagCompound() || stack.getItemDamage() != metadata
            || Block.getBlockFromItem(stack.getItem()) != block
            || !"gregtech.common.blocks.BlockPad$ItemBlockPad".equals(stack.getItem().getClass().getName())
            || !(stack.getItem() instanceof ItemBlock) || ((ItemBlock) stack.getItem()).getMetadata(metadata) != metadata) return;
        String item = (String) Item.itemRegistry.getNameForObject(stack.getItem());
        if (item != null && !item.isEmpty()) entries.put(variant, new Entry(metadata, item));
    }
    public static long revision() { return revision; }
    public static Map<String, Integer> coverage() {
        Table table = current;
        return table == null ? Collections.emptyMap() : Collections.singletonMap(IDENTITY, table.entries.size());
    }
    @Override public club.heiqi.qz_architect.core.construction.ConstructionData.Capability construction(
        club.heiqi.qz_architect.core.construction.ConstructionData.Capability delegate, ForgeBlockContent content) {
        return NamedBlockPlacementMaterials.wrap(delegate, content);
    }
    public boolean requiresSource() { return false; }
    public SemanticValue decode(String identity, int metadata) {
        if (!IDENTITY.equals(identity)) return null;
        // 265 两种metadata的命名为常量，旧SOURCE无需借当前可变注册表猜测身份。
        return metadata == 0 ? GregTechPadSemantics.state(GregTechPadSemantics.BOUNCY)
            : metadata == 1 ? GregTechPadSemantics.state(GregTechPadSemantics.STICKY) : SemanticValue.properties(
                SemanticValue.property("source_variant", SemanticValue.intValue(metadata)),
                SemanticValue.property("semantic_gap", SemanticValue.text("GT265薄垫未声明该来源metadata")));
    }
    public SemanticValue extras(String identity, SemanticValue state, NBTTagCompound data, boolean captured, long x, long y, long z) throws IOException {
        state = GregTechPadSemantics.defaults(state);
        SemanticValue complete = SemanticFields.get(state, "semantic_complete");
        if (complete != null && (complete.type != SemanticValue.Type.BOOLEAN || complete.bits() == 0))
            return SemanticFields.with(state, "semantic_gap", SemanticValue.text("GT薄垫来源明确不完整或完整性字段类型不符"));
        if (data != null) return SemanticFields.with(SemanticFields.with(state, "properties", ForgeSemanticNbt.project(data)),
            "semantic_gap", SemanticValue.text("GT薄垫来源含未声明的块实体资料，原始属性已保留"));
        if (captured && table == null) return SemanticFields.with(state, "semantic_gap", SemanticValue.text("当前捕获缺少GT5.09.54.265薄垫精确ABI快照"));
        return state;
    }
    public SemanticValue observe(int metadata, NBTTagCompound data) {
        try { return extras(IDENTITY, decode(IDENTITY, metadata), data, true, 0, 0, 0); }
        catch (IOException failure) { throw new IllegalArgumentException("GT薄垫现场正式状态投影失败", failure); }
    }
    /** 外观按正式上方生成薄形几何，无需把该上方编码为原生metadata。 */
    public String appearanceProblem(SemanticValue state) {
        String problem = GregTechPadSemantics.problem(IDENTITY, state);
        if (!problem.isEmpty()) return problem;
        if (table == null) return "当前宿主缺少GT5.09.54.265薄垫精确块/物品ABI";
        return entry(state) == null ? "当前GT宿主未发布该命名薄垫的物品形式" : "";
    }
    public String problem(SemanticValue state) {
        String problem = appearanceProblem(state);
        if (!problem.isEmpty()) return problem;
        return "up".equals(SemanticFields.text(GregTechPadSemantics.defaults(state), "up")) ? ""
            : "GT265薄垫原生metadata不能编码侧转或倒置的固有上方";
    }
    private Entry entry(SemanticValue state) { return table == null ? null : table.entries.get(SemanticFields.text(state, "variant")); }
    public int encode(SemanticValue state) { return problem(state).isEmpty() ? entry(state).metadata : -1; }
    public int appearanceMetadata(SemanticValue state) { return appearanceProblem(state).isEmpty() ? entry(state).metadata : -1; }
    public Block block() { return table == null ? null : table.block; }
    public List<Material> materials(Interpretation value) throws IOException {
        Entry entry = entry(value.state);
        if (entry == null) throw new ForgeBlockContent.HostEncodingGap("当前GT宿主缺少目标命名薄垫的实际材料物品");
        return Collections.singletonList(new Material(entry.item, entry.metadata, 1));
    }
    @Override
    public Boolean targetSupported(World world, int[] p, ConstructionData.Target target, ForgeBlockContent content) {
        if (target.interpretation == null || !IDENTITY.equals(target.interpretation.identity)) return null;
        SemanticValue state = target.interpretation.state;
        if (!problem(state).isEmpty()) return false;
        String variant = SemanticFields.text(state, "variant");
        // 必须按目标variant而非本格旧metadata选规则；原生要求非空气，不是实心支撑面。
        if (GregTechPadSemantics.BOUNCY.equals(variant)) {
            for (int dx = -1; dx <= 1; dx += 2) for (int dz = -1; dz <= 1; dz += 2)
                if (!world.isAirBlock(p[0]+dx, p[1], p[2]+dz)) return true;
        }
        return !world.isAirBlock(p[0], p[1]-1, p[2]);
    }
    private static final class Entry {
        final int metadata;
        final String item;
        Entry(int metadata, String item) { this.metadata = metadata; this.item = item; }
    }
    private static final class Table {
        final Block block;
        final Map<String, Entry> entries;
        Table(Block block, Map<String, Entry> entries) {
            this.block = block;
            this.entries = Collections.unmodifiableMap(new LinkedHashMap<>(entries));
        }
    }
}
