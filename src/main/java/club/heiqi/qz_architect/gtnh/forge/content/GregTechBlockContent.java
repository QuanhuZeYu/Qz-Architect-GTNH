package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import net.minecraft.block.Block;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

import gregtech.api.enums.ItemList;
import gregtech.api.enums.Materials;
import club.heiqi.qz_architect.gtnh.forge.ContentMod;
import club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation;
import club.heiqi.qz_architect.core.construction.ConstructionData.Material;
import club.heiqi.qz_architect.core.content.ContentRegistry;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechBlockSemantics;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.content.ForgeSourceInput;
import club.heiqi.qz_architect.platform.forge.content.VanillaCaptureAdapter;

/** GT 普通方块编码。每个适配器固定一份发布快照，数字只存在于宿主边界。 */
public final class GregTechBlockContent implements ForgeBlockContent.Adapter, ForgeSourceInput.SourceAdapter {
    private static final String PROVIDER = "qz:gregtech-block";
    private static volatile Map<String, Table> tables = Collections.emptyMap();
    private static volatile long revision;
    private static volatile NamedBlocks namedBlocks = new NamedBlocks(0, Collections.emptyList());
    private static boolean installed;
    private final String identity;
    private final Table table;
    private static java.util.List<NamedBlock> activeNames=Collections.emptyList();

    private GregTechBlockContent(String identity, Table table) { this.identity = identity; this.table = table; }

    public static synchronized void install() {
        if (installed) return;
        for (String identity : GregTechBlockSemantics.identities()) register(identity, null, null);
        installed = true;
    }
    private static void register(String identity, Table table, String replaces) {
        GregTechBlockContent adapter = new GregTechBlockContent(identity, table);
        ForgeBlockContent.register(identity, PROVIDER, replaces, adapter);
        ForgeSourceInput.register(identity, PROVIDER, replaces, adapter);
    }

    public static void capture(VanillaCaptureAdapter blocks) {
        ContentRegistry<VanillaCaptureAdapter.Capability> registry = blocks.registry();
        for (String identity : GregTechBlockSemantics.identities()) registry.register(identity, PROVIDER, null,
            (cell, assembler) -> {
                SemanticValue state = blocks.captureState(cell);
                VanillaCaptureAdapter.remaining(cell, assembler, cell.nbt);
                return assembler.content(identity, state);
            });
    }

    /** 仅由已确认加载 GT 的 loadComplete 生命周期调用，不读取本地化名称。 */
    public static synchronized void publish() { publishNamed(activeNames); }
    /** 合并本次固定Active表的CASING背景投影；普通内容注册范围保持原owner。 */
    public static synchronized void publish(Map<String,GregTechActiveCasingContent> active) {
        GregTechActiveCasingContent casing=active.get(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechActiveCasingSemantics.CASING);
        publishNamed(casing==null?Collections.emptyList():casing.readonlyNamedBlocks());
    }
    private static void publishNamed(java.util.List<NamedBlock> active) {
        if (!supportedHost()) return;
        String version = ContentMod.GREG_TECH_BLOCKS_ONLY.installedVersion();
        boolean legacy = version != null && version.startsWith("5.09.45.");
        Map<String, Mutable> parts = new LinkedHashMap<>();
        for (String identity : GregTechBlockSemantics.identities()) {
            Block block = registered(identity);
            String type = legacy ? legacyClass(identity) : expectedClass(identity);
            if (block == null || !type.equals(block.getClass().getName())) continue;
            Mutable table = new Mutable(block);
            if (metal(identity)) {
                Materials[] materials = metals(block, type);
                if (materials == null) continue;
                table.namedParts = false;
                for (int meta = 0; meta < materials.length && meta < 16; meta++) {
                    Materials material = materials[meta];
                    // 新版 getInternalName() 仍返回 mName，旧宿主只提供这个原始标识。
                    if (material != null && material.mMetaItemSubID > 0 && material.mHasParentMod
                        && material.mName != null && !material.mName.isEmpty()) {
                        table.add(meta, "gregtech:" + material.mName);
                    }
                }
            } else if (identity.equals("gregtech:gt.blockstones") || identity.equals("gregtech:gt.blockgranites")
                || identity.equals("gregtech:gt.blockconcretes")) {
                table.namedParts = false;
                String[] materials = identity.endsWith("blockstones") ? new String[] { "MARBLE", "BASALT" }
                    : identity.endsWith("blockgranites") ? new String[] { "GRANITE_BLACK", "GRANITE_RED" }
                    : new String[] { "CONCRETE_DARK", "CONCRETE_LIGHT" };
                // 265 Textures.BlockIcons 三个数组的实际命名部件；世界编码只留在此表。
                String[] finishes = { "STONE", "COBBLE", "COBBLE_MOSSY", "BRICKS", "BRICKS_CRACKED",
                    "BRICKS_MOSSY", "BRICKS_CHISELED", "SMOOTH" };
                for (int meta = 0; meta < 16; meta++)
                    table.add(meta, "gregtech:" + materials[meta / 8] + "_" + finishes[meta % 8]);
            }
            parts.put(identity, table);
        }
        for (ItemList part : ItemList.values()) {
            if (!part.hasBeenSet()) continue;
            ItemStack stack = part.getInternalStack_unsafe();
            if (stack == null || stack.getItem() == null || stack.hasTagCompound()) continue;
            Block block = Block.getBlockFromItem(stack.getItem());
            if (block == null) continue;
            String identity = (String) Block.blockRegistry.getNameForObject(block);
            Mutable table = parts.get(identity);
            int meta = stack.getItemDamage();
            if (table == null || !table.namedParts || table.block != block || meta < 0 || meta > 15) continue;
            table.add(meta, "gregtech:" + part.name());
        }
        Map<String, Table> next = new LinkedHashMap<>();
        for (Map.Entry<String, Mutable> entry : parts.entrySet()) next.put(entry.getKey(), entry.getValue().freeze());
        tables = Collections.unmodifiableMap(next);
        for (String identity : GregTechBlockSemantics.identities()) register(identity, tables.get(identity), PROVIDER);
        revision++;
        java.util.List<NamedBlock> named = new java.util.ArrayList<>();
        for (Map.Entry<String, Table> block : tables.entrySet())
            for (Entry entry : block.getValue().entries.values())
                named.add(new NamedBlock(block.getKey(), SemanticFields.text(entry.state, "variant"), block.getValue().block, entry.meta));
        activeNames=Collections.unmodifiableList(new java.util.ArrayList<>(active));
        named.addAll(activeNames);
        namedBlocks = new NamedBlocks(revision, named);
        if (ContentMod.GREG_TECH.supportedHost()) {
            GregTechMetaBindings.publishBlockTable();
        }
    }

    public static boolean supportedHost() {
        return ContentMod.gregTechBlocks();
    }
    public static boolean supportsBlock(String identity, Block block) {
        Table table = tables.get(identity);
        return table != null && table.block == block;
    }

    private static boolean metal(String identity) {
        return identity.startsWith("gregtech:gt.blockmetal") || identity.startsWith("gregtech:gt.blockgem");
    }

    // 两代储存块的类名不同。仅在发布时核对公开数组，避免解析另一代不存在的类。
    private static Materials[] metals(Block block, String type) {
        try {
            return (Materials[]) read(field(block.getClass(), "mMats", type, Materials[].class), block);
        } catch (ReflectiveOperationException | IOException | LinkageError missing) {
            expectedFailure(missing);
            return null;
        }
    }

    /** 5.09.45 只有这些方块与当前合同共享注册名及变体含义。 */
    private static String legacyClass(String identity) {
        if (metal(identity)) return "gregtech.common.blocks.GT_Block_Metal";
        switch (identity) {
            case "gregtech:gt.block.longdistancepipe": return "gregtech.api.items.GT_Block_LongDistancePipe";
            case "gregtech:gt.blockstones": return "gregtech.common.blocks.GT_Block_Stones";
            case "gregtech:gt.blockgranites": return "gregtech.common.blocks.GT_Block_Granites";
            case "gregtech:gt.blockconcretes": return "gregtech.common.blocks.GT_Block_Concretes";
            case "gregtech:gt.blockreinforced": return "gregtech.common.blocks.GT_Block_Reinforced";
            case "gregtech:gt.blockcasings2": return "gregtech.common.blocks.GT_Block_Casings2";
            case "gregtech:gt.blockcasings3": return "gregtech.common.blocks.GT_Block_Casings3";
            case "gregtech:gt.blockcasings4": return "gregtech.common.blocks.GT_Block_Casings4";
            case "gregtech:gt.blockcasings6": return "gregtech.common.blocks.GT_Block_Casings6";
            case "gregtech:gt.blockcasings8": return "gregtech.common.blocks.GT_Block_Casings8";
            case "gregtech:gt.blockcasings9": return "gregtech.common.blocks.GT_Block_Casings9";
            case "gregtech:gt.blockcasings.cyclotron_coils": return "gregtech.common.blocks.GT_Cyclotron_Coils";
            default: return "";
        }
    }
    private static String expectedClass(String identity) {
        if (metal(identity)) return "gregtech.common.blocks.BlockMetal";
        switch (identity) {
            case "gregtech:gt.blockglass1": return "gregtech.common.blocks.BlockGlass1";
            case "gregtech:gt.blocktintedglass": return "gregtech.common.blocks.BlockTintedIndustrialGlass";
            case "gregtech:gt.block.longdistancepipe": return "gregtech.api.items.BlockLongDistancePipe";
            case "gregtech:gt.blockstones": return "gregtech.common.blocks.BlockStones";
            case "gregtech:gt.blockgranites": return "gregtech.common.blocks.BlockGranites";
            case "gregtech:gt.blockconcretes": return "gregtech.common.blocks.BlockConcretes";
            case "gregtech:gt.blockreinforced": return "gregtech.common.blocks.BlockReinforced";
            case "gregtech:gt.blockcasings8": return "gregtech.common.blocks.BlockCasings8";
            case "gregtech:gt.blockcasings11": return "gregtech.common.blocks.BlockCasings11";
            case "gregtech:gt.blockcasings13": return "gregtech.common.blocks.BlockCasings13";
            case "gregtech:gt.blockcasings.bec": return "gregtech.common.blocks.BlockCasingsBEC";
            case "gregtech:gt.blockcasings2": return "gregtech.common.blocks.BlockCasings2";
            case "gregtech:gt.blockcasings3": return "gregtech.common.blocks.BlockCasings3";
            case "gregtech:gt.blockcasings4": return "gregtech.common.blocks.BlockCasings4";
            case "gregtech:gt.blockcasings9": return "gregtech.common.blocks.BlockCasings9";
            case "gregtech:gt.blockcasings10": return "gregtech.common.blocks.BlockCasings10";
            case "gregtech:gt.blockcasings12": return "gregtech.common.blocks.BlockCasings12";
            case "gregtech:gt.blockcasings.cyclotron_coils": return "gregtech.common.blocks.BlockCyclotronCoils";
            case "gregtech:gt.blockcasings6": return "gregtech.common.blocks.BlockCasings6";
            case "gregtech:gt.blockcasings14": return "gregtech.common.blocks.BlockCasings14";
            case "gregtech:gt.blockcasingsNH": return "gregtech.common.blocks.BlockCasingsNH";
            case "gregtech:gt.blockfencemetal": return "gregtech.common.blocks.BlockFenceMetal";
            default: return "";
        }
    }
    /** 只发布现有表的canonical条目；读取不取锁，Catalog一次持有完整版本。 */
    public static NamedBlocks namedBlocks() { return namedBlocks; }
    public static final class NamedBlocks {
        public final long revision;
        public final java.util.List<NamedBlock> entries;
        private NamedBlocks(long revision, java.util.List<NamedBlock> entries) {
            this.revision = revision; this.entries = Collections.unmodifiableList(new java.util.ArrayList<>(entries));
        }
    }
    public static final class NamedBlock {
        public final String identity, variant;
        public final Block block;
        public final int metadata;
        /** 非null只表示既有Active owner的固定来源实例；普通块投影沿原adapter。 */
        public final GregTechActiveCasingContent activeSource;
        private NamedBlock(String identity,String variant,Block block,int metadata){this(identity,variant,block,metadata,null);}
        NamedBlock(String identity, String variant, Block block, int metadata,GregTechActiveCasingContent activeSource) {
            this.identity = identity; this.variant = variant; this.block = block; this.metadata = metadata;this.activeSource=activeSource;
        }
        public String problem(){return activeSource==null?"":activeSource.namedProblem(this);}
    }
    public static long revision() { return revision; }
    public static Map<String, Integer> coverage() {
        Map<String, Integer> result = new LinkedHashMap<>();
        for (Map.Entry<String, Table> entry : tables.entrySet()) result.put(entry.getKey(), entry.getValue().entries.size());
        return Collections.unmodifiableMap(result);
    }
    private static Block registered(String identity) {
        Object block = Block.blockRegistry.getObject(identity);
        return block instanceof Block && identity.equals(Block.blockRegistry.getNameForObject(block)) ? (Block) block : null;
    }
    @Override public club.heiqi.qz_architect.core.construction.ConstructionData.Capability construction(
        club.heiqi.qz_architect.core.construction.ConstructionData.Capability delegate, ForgeBlockContent content) {
        return NamedBlockPlacementMaterials.wrap(delegate, content);
    }
    public boolean requiresSource() { return false; }
    public SemanticValue extras(String identity, SemanticValue state, NBTTagCompound data, boolean located,
        long x, long y, long z) {
        // 共同来源投影会补齐 complete；正式记录显式声明的缺口须跨宿主装载保持。
        if (SemanticFields.get(state, "semantic_complete") != null && !SemanticFields.flag(state, "semantic_complete"))
            return SemanticFields.with(state, "semantic_gap", SemanticValue.text("GT普通方块正式状态明确不完整"));
        return GregTechBlockSemantics.defaults(identity, state);
    }
    public SemanticValue decode(String identity, int metadata) {
        Entry entry = table == null ? null : table.entries.get(metadata);
        return entry == null ? null : entry.state;
    }
    public SemanticValue observe(int metadata, NBTTagCompound data) { return decode(identity, metadata); }
    public String problem(SemanticValue state) {
        state = GregTechBlockSemantics.defaults(identity, state);
        String problem = GregTechBlockSemantics.problem(identity, state);
        String axis = SemanticFields.text(state, "axis");
        if (problem.isEmpty() && axis != null && !axis.equals("y")) return "GT宿主无法编码该机壳的倾斜固有轴";
        String up = SemanticFields.text(state, "up");
        if (problem.isEmpty() && up != null && !up.equals("up")) return "GT宿主无法编码该方块的倾斜或倒置上方";
        return !problem.isEmpty() ? problem : table == null ? "当前GT宿主缺少目标编码或方块ABI"
            : entry(state) == null ? "当前GT宿主未发布该命名部件或材料" : "";
    }
    private Entry entry(SemanticValue state) {
        return table == null ? null : table.names.get(SemanticFields.text(state, "variant"));
    }
    public int encode(SemanticValue state) {
        Entry entry = problem(state).isEmpty() ? entry(state) : null;
        return entry == null ? -1 : entry.meta;
    }
    public java.util.List<Material> materials(Interpretation value) throws IOException {
        Entry entry = entry(value.state);
        Item item = table == null ? null : Item.getItemFromBlock(table.block);
        String name = item == null ? null : (String) Item.itemRegistry.getNameForObject(item);
        if (entry == null || name == null) throw new ForgeBlockContent.HostEncodingGap("GT普通方块物品形式未发布：" + identity);
        return Collections.singletonList(new Material(name, entry.meta, 1));
    }

    private static final class Entry {
        final int meta;
        final SemanticValue state;
        Entry(int meta, String variant, String identity) {
            this.meta = meta;
            SemanticValue value = SemanticValue.properties(SemanticValue.property("variant", SemanticValue.text(variant)),
                SemanticValue.property("block_entity", SemanticValue.bool(false)),
                SemanticValue.property("semantic_complete", SemanticValue.bool(true)));
            state = GregTechBlockSemantics.defaults(identity, value);
        }
    }
    private static final class Mutable {
        final Block block;
        boolean namedParts = true;
        final Map<Integer, Entry> entries = new LinkedHashMap<>();
        final Map<String, Entry> names = new LinkedHashMap<>();
        Mutable(Block block) { this.block = block; }
        void add(int meta, String variant) {
            // 多个 ItemList 别名指向同一部件时，固定使用声明顺序中的首个命名，读回与捕获一致。
            Entry entry = entries.get(meta);
            if (entry == null) {
                entry = new Entry(meta, variant, (String) Block.blockRegistry.getNameForObject(block));
                entries.put(meta, entry);
            }
            names.put(SemanticFields.text(entry.state, "variant"), entry);
        }
        Table freeze() { return new Table(block, entries, names); }
    }
    private static final class Table {
        final Block block;
        final Map<Integer, Entry> entries;
        final Map<String, Entry> names;
        Table(Block block, Map<Integer, Entry> entries, Map<String, Entry> names) {
            this.block = block;
            this.entries = Collections.unmodifiableMap(new LinkedHashMap<>(entries));
            this.names = Collections.unmodifiableMap(new LinkedHashMap<>(names));
        }
    }
}
