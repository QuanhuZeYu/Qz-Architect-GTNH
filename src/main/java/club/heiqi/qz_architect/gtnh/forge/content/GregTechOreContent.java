package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import net.minecraft.block.Block;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;

import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.ModContainer;
import gregtech.api.GregTechAPI;
import gregtech.api.enums.Materials;
import gregtech.api.enums.StoneType;
import gregtech.common.ores.GTOreAdapter;
import gregtech.common.ores.OreInfo;
import club.heiqi.qz_architect.core.construction.ConstructionCapability;
import club.heiqi.qz_architect.core.construction.ConstructionData;
import club.heiqi.qz_architect.core.construction.ConstructionData.Actual;
import club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation;
import club.heiqi.qz_architect.core.construction.ConstructionData.Material;
import club.heiqi.qz_architect.core.construction.ConstructionData.Result;
import club.heiqi.qz_architect.core.construction.ConstructionData.Status;
import club.heiqi.qz_architect.core.construction.ConstructionStatus.Mode;
import club.heiqi.qz_architect.core.content.ContentRecord;
import club.heiqi.qz_architect.core.content.ContentRegistry;
import club.heiqi.qz_architect.core.content.RecordRef;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechOreSemantics;
import club.heiqi.qz_architect.platform.forge.ForgeCaptureSource;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.content.ForgeSourceInput;
import club.heiqi.qz_architect.platform.forge.content.NbtSnapshot;
import club.heiqi.qz_architect.platform.forge.content.VanillaCaptureAdapter;

/** MIT；265矿石表在loadComplete发布一次，捕获和安装只消费同一不可变编码快照。 */
public final class GregTechOreContent implements ForgeBlockContent.Adapter, ForgeSourceInput.SourceAdapter {
    private static final int SMALL = 16000, NATURAL = 8000;
    private static final String LEGACY_TILE = "GT_TileEntity_Ores";
    private static final String ORE_BLOCK = "gregtech.common.blocks.GTBlockOre", ORE_ITEM = "gregtech.common.blocks.GTItemOre";
    private static final String[] LEGACY_STONES = {"Stone", "Netherrack", "Endstone", "BlackGranite", "RedGranite", "Marble", "Basalt"};
    private static volatile Map<String, Table> tables = Collections.emptyMap();
    private static boolean installed, published;
    private static volatile long revision;
    private final String identity;
    private final Table table;

    private GregTechOreContent(String identity, Table table) { this.identity = identity; this.table = table; }

    public static synchronized void install() {
        if (installed) return;
        for (String identity : GregTechOreSemantics.identities()) register(identity, null, null);
        ForgeSourceInput.register(GregTechOreSemantics.LEGACY, GregTechOreSemantics.PROVIDER, null,
            new GregTechOreContent("gregtech:gt.blockores2", null));
        installed = true;
    }

    private static void register(String identity, Table table, String replaces) {
        GregTechOreContent adapter = new GregTechOreContent(identity, table);
        ForgeBlockContent.register(identity, GregTechOreSemantics.PROVIDER, replaces, adapter);
        ForgeSourceInput.register(identity, GregTechOreSemantics.PROVIDER, replaces, adapter);
    }

    /** 当前GT版本、精确块/物品类、命名唯一性和双向编码共同确定可用组合。 */
    public static synchronized void publish() {
        install();
        if (published) return;
        Map<String, Table> next = new LinkedHashMap<>();
        if (supportedHost()) {
            OreAbi abi = OreAbi.load();
            Materials[] generated = GregTechAPI.sGeneratedMaterials.clone();
            new Publication(abi, generated).buildTables(next);
        }
        tables = Collections.unmodifiableMap(next);
        for (String identity : GregTechOreSemantics.identities()) register(identity, tables.get(identity), GregTechOreSemantics.PROVIDER);
        revision++;
        published = true;
    }

    /** 仅在本次发布内先收齐命名和基底唯一性，再构造各块的不可变编码表。 */
    private static final class Publication {
        private final OreAbi abi;
        private final Materials[] generated;
        private final Set<String> duplicateNames;
        private final Map<StoneType, Integer> stoneUses;
        private final Map<String, Block> blocks;
        private final Map<Block, List<StoneType>> substrates;

        private Publication(OreAbi abi, Materials[] generated) {
            this.abi = abi;
            this.generated = generated;
            duplicateNames = collectDuplicateNames();
            stoneUses = new HashMap<>();
            blocks = new LinkedHashMap<>();
            substrates = new HashMap<>();
            collectBlocks();
        }

        private Set<String> collectDuplicateNames() {
            Set<String> duplicateNames = new HashSet<>();
            Map<String, Materials> names = new HashMap<>();
            for (Materials material : generated) if (material != null) {
                String name = material.getInternalName();
                Materials previous = names.put(name, material);
                if (previous != null && previous != material) duplicateNames.add(name);
            }
            return duplicateNames;
        }

        private void collectBlocks() {
            for (String identity : GregTechOreSemantics.identities()) {
                Object candidate = Block.blockRegistry.getObject(identity);
                if (!(candidate instanceof Block) || !ORE_BLOCK.equals(candidate.getClass().getName())
                    || !identity.equals(Block.blockRegistry.getNameForObject(candidate))) continue;
                Block block = (Block) candidate;
                Item item = Item.getItemFromBlock(block);
                if (item == null || !ORE_ITEM.equals(item.getClass().getName()) || Block.getBlockFromItem(item) != block
                    || !abi.binds(item, block)) continue;
                List<StoneType> stones = abi.stones(block);
                blocks.put(identity, block);
                substrates.put(block, stones);
                for (StoneType stone : stones) if (stone != null)
                    stoneUses.put(stone, stoneUses.getOrDefault(stone, 0) + 1);
            }
        }

        private void buildTables(Map<String, Table> next) {
            for (Map.Entry<String, Block> entry : blocks.entrySet()) {
                Block block = entry.getValue();
                List<StoneType> stones = substrates.get(block);
                String item = (String) Item.itemRegistry.getNameForObject(Item.getItemFromBlock(block));
                if (item == null || item.isEmpty()) continue;
                Map<Integer, Definition> encodings = buildEncodings(block, stones, item);
                next.put(entry.getKey(), new Table(block, encodings));
            }
        }

        private Map<Integer, Definition> buildEncodings(Block block, List<StoneType> stones, String item) {
            Map<Integer, Definition> encodings = new LinkedHashMap<>();
            for (int id = 0; id < generated.length && id < 1000; id++) {
                Materials material = generated[id];
                if (material == null || material.mMetaItemSubID != id || duplicateNames.contains(material.getInternalName())
                    || material.getInternalName() == null || !material.getInternalName().matches("[A-Za-z_][A-Za-z0-9_]*")) continue;
                for (int slot = 0; slot < stones.size(); slot++) {
                    StoneType stone = stones.get(slot);
                    if (stone == null || stoneUses.get(stone) != 1) continue;
                    for (boolean small : new boolean[] {false, true}) {
                        int metadata = id + slot * 1000 + (small ? SMALL : 0);
                        if (roundTrips(abi, block, material, stone, small, metadata))
                            encodings.put(metadata, new Definition(block, material, stone, small, metadata, item));
                    }
                }
            }
            return encodings;
        }
    }

    private static boolean roundTrips(OreAbi abi, Block block, Materials material, StoneType stone, boolean small, int metadata) {
        try (OreInfo<Materials> request = OreInfo.getNewInfo()) {
            request.material = material;
            request.stoneType = stone;
            request.isSmall = small;
            for (boolean natural : new boolean[] {false, true}) {
                request.isNatural = natural;
                if (!GTOreAdapter.INSTANCE.supports(request)) return false;
                Object encoded = abi.encode(request);
                int wanted = metadata + (natural ? NATURAL : 0);
                if (encoded == null || !abi.matches(encoded, block, wanted)
                    || block.hasTileEntity(wanted) || ((ItemBlock) Item.getItemFromBlock(block)).getMetadata(wanted) != wanted) return false;
                ItemStack stack = new ItemStack(block, 1, wanted);
                NBTTagCompound saved = new NBTTagCompound();
                stack.writeToNBT(saved);
                ItemStack restored = ItemStack.loadItemStackFromNBT(saved);
                if (stack.hasTagCompound() || restored == null || restored.getItem() != stack.getItem()
                    || restored.getItemDamage() != wanted || restored.stackSize != 1 || restored.hasTagCompound()) return false;
                try (OreInfo<Materials> observed = GTOreAdapter.INSTANCE.getOreInfo(block, wanted)) {
                    if (observed == null || observed.material != material || observed.stoneType != stone
                        || observed.isSmall != small || observed.isNatural != natural) return false;
                }
            }
            return true;
        }
    }

    /** 仅在265加载完成时解析确切ABI，额外GTNHLib类型始终以opaque返回值通过边界。 */
    private static final class OreAbi {
        final Field stones, itemBlock;
        final Method encode, encodedBlock, encodedMetadata;
        private OreAbi() throws ReflectiveOperationException {
            ClassLoader loader = GregTechOreContent.class.getClassLoader();
            Class<?> block = Class.forName(ORE_BLOCK, false, loader), item = Class.forName(ORE_ITEM, false, loader);
            stones = block.getField("stoneTypes");
            itemBlock = item.getField("blockOre");
            encode = GTOreAdapter.class.getMethod("getBlock", OreInfo.class);
            Class<?> encoded = encode.getReturnType();
            if (!"com.gtnewhorizon.gtnhlib.util.data.ImmutableBlockMeta".equals(encoded.getName()))
                throw new NoSuchMethodException("GT265 getBlock返回类型不符：" + encoded.getName());
            encodedBlock = encoded.getMethod("getBlock");
            encodedMetadata = encoded.getMethod("getBlockMeta");
            if (encodedBlock.getReturnType() != Block.class || encodedMetadata.getReturnType() != int.class)
                throw new NoSuchMethodException("GT265矿石block/meta访问器返回类型不符");
        }
        static OreAbi load() {
            try { return new OreAbi(); }
            catch (ReflectiveOperationException failure) { throw failed(failure); }
        }
        List<StoneType> stones(Block block) {
            try {
                Object raw = stones.get(block);
                if (!(raw instanceof List)) throw new IllegalStateException("GT265 stoneTypes不是List");
                List<?> source = (List<?>) raw;
                if (source.size() > 8) throw new IllegalStateException("GT265矿石基底表超过确切八槽编码");
                List<StoneType> result = new ArrayList<>(source.size());
                for (Object stone : source) {
                    if (stone != null && !(stone instanceof StoneType))
                        throw new IllegalStateException("GT265矿石基底不是StoneType");
                    result.add((StoneType) stone);
                }
                return Collections.unmodifiableList(result);
            } catch (IllegalAccessException failure) { throw failed(failure); }
        }
        boolean binds(Item item, Block block) {
            try { return itemBlock.get(item) == block; }
            catch (IllegalAccessException failure) { throw failed(failure); }
        }
        Object encode(OreInfo<Materials> request) {
            try { return encode.invoke(GTOreAdapter.INSTANCE, request); }
            catch (ReflectiveOperationException failure) { throw failed(failure); }
        }
        boolean matches(Object encoded, Block block, int metadata) {
            try { return encodedBlock.invoke(encoded) == block && ((Number) encodedMetadata.invoke(encoded)).intValue() == metadata; }
            catch (ReflectiveOperationException failure) { throw failed(failure); }
        }
        private static IllegalStateException failed(ReflectiveOperationException failure) {
            Throwable cause = failure instanceof InvocationTargetException ? ((InvocationTargetException) failure).getCause() : failure;
            return new IllegalStateException("读取GT265矿石确切ABI失败", cause);
        }
    }

    private static boolean supportedHost() {
        ModContainer mod = Loader.instance().getIndexedModList().get("gregtech");
        return mod != null && "5.09.54.265".equals(mod.getVersion());
    }

    public static long revision() { return revision; }

    /** 数量来自实际发布表，每个normal/small记录具有placed与natural两种精确成品编码。 */
    public static Map<String, Integer> coverage() {
        Map<String, Integer> result = new LinkedHashMap<>();
        for (Map.Entry<String, Table> entry : tables.entrySet()) result.put(entry.getKey(), Math.multiplyExact(entry.getValue().encodings.size(), 2));
        return Collections.unmodifiableMap(result);
    }

    public static void capture(ContentRegistry<VanillaCaptureAdapter.Capability> registry) {
        for (String identity : GregTechOreSemantics.identities()) registry.register(identity, GregTechOreSemantics.PROVIDER, null,
            (cell, assembler) -> {
                Table table = tables.get(identity);
                SemanticValue state = table == null ? GregTechOreSemantics.gap("捕获缺少GT265矿石命名快照") : table.capture(cell.metadata);
                if (!"5.09.54.265".equals(cell.modVersion) || !ORE_BLOCK.equals(cell.implementation))
                    state = GregTechOreSemantics.gap("当前矿石来源不是GT5.09.54.265精确GTBlockOre");
                if (cell.nbt != null) state = withGap(state, "GT新矿石来源含未声明块实体，原始资料保留在附件");
                VanillaCaptureAdapter.remaining(cell, assembler, cell.nbt);
                return assembler.content(identity, state);
            });
        registry.register(GregTechOreSemantics.LEGACY, GregTechOreSemantics.PROVIDER, null, (cell, assembler) -> {
            SemanticValue state = legacyCapture(cell);
            VanillaCaptureAdapter.remaining(cell, assembler, cell.nbt);
            return assembler.content("gregtech:gt.blockores2", state);
        });
    }

    private static SemanticValue legacyCapture(ForgeCaptureSource.Cell cell) throws IOException {
        if (!"5.09.54.265".equals(cell.modVersion) || cell.nbt == null
            || !"gregtech.common.blocks.BlockOresLegacy".equals(cell.implementation))
            return GregTechOreSemantics.gap("旧GT矿石缺少当前265来源与完整TileEntityOres资料");
        NBTTagCompound data = NbtSnapshot.decode(cell.nbt);
        String problem = legacyProblem(data);
        if (!problem.isEmpty()) return GregTechOreSemantics.gap(problem);
        int metadata = data.getShort("m");
        int slot = metadata % SMALL / 1000;
        if (metadata < 0 || slot >= LEGACY_STONES.length) return GregTechOreSemantics.gap("旧GT矿石基底编码不属于265固定迁移表");
        Table table = tables.get("gregtech:gt.blockores2");
        if (table == null) return GregTechOreSemantics.gap("当前GT宿主未发布旧矿石的目标命名表");
        SemanticValue state = table.capture(metadata + (data.getBoolean("n") ? NATURAL : 0));
        if (SemanticFields.get(state, "semantic_gap") != null) return state;
        if (!("gregtech:" + LEGACY_STONES[slot]).equals(SemanticFields.text(state, "substrate")))
            return GregTechOreSemantics.gap("旧GT矿石目标基底与265固定迁移表不符");
        return state;
    }

    private static String legacyProblem(NBTTagCompound data) {
        if (!data.hasKey("id", 8) || !LEGACY_TILE.equals(data.getString("id")) || !data.hasKey("m", 2))
            return "旧GT矿石缺少精确TileEntityOres类型与SHORT材料编码";
        if (data.hasKey("n") && (!data.hasKey("n", 1) || data.getByte("n") != 0 && data.getByte("n") != 1))
            return "旧GT矿石天然标志不是0/1 BYTE";
        for (Object raw : data.func_150296_c()) if (!Arrays.asList("id", "x", "y", "z", "m", "n").contains(raw))
            return "旧GT矿石含未声明扩展字段：" + raw;
        return "";
    }

    private static SemanticValue withGap(SemanticValue state, String reason) {
        state = SemanticFields.with(state, "semantic_complete", SemanticValue.bool(false));
        return SemanticFields.with(state, "semantic_gap", SemanticValue.text(reason));
    }

    public boolean requiresSource() { return false; }
    public String contract(String sourceIdentity) { return identity; }

    /** 旧SOURCE只有数字编码，当前材料表不能充当历史捕获的命名凭据。 */
    public SemanticValue decode(String sourceIdentity, int metadata) {
        return GregTechOreSemantics.gap("旧GT矿石来源缺少捕获时命名材料与基底凭据，数字metadata保留在来源");
    }

    public SemanticValue extras(String contract, SemanticValue state, NBTTagCompound data, boolean captured, long x, long y, long z) {
        SemanticValue names = SemanticFields.without(state, "properties");
        if (GregTechOreSemantics.problem(identity, names).isEmpty() && data == null) return names;
        if (data != null && LEGACY_TILE.equals(data.getString("id"))) {
            String problem = legacyProblem(data);
            if (!problem.isEmpty()) return GregTechOreSemantics.gap(problem);
            int metadata = data.getShort("m"), slot = metadata < 0 ? -1 : metadata % SMALL / 1000;
            if (slot < 0 || slot >= LEGACY_STONES.length) return GregTechOreSemantics.gap("旧GT矿石来源基底不属于固定迁移表");
            SemanticValue partial = GregTechOreSemantics.gap("旧GT矿石缺少捕获时命名材料凭据，不能按当前注册表猜测");
            partial = SemanticFields.with(partial, "substrate", SemanticValue.text("gregtech:" + LEGACY_STONES[slot]));
            partial = SemanticFields.with(partial, "small", SemanticValue.bool(metadata >= SMALL));
            return SemanticFields.with(partial, "natural", SemanticValue.bool(data.getBoolean("n")));
        }
        return names;
    }

    public String problem(SemanticValue state) {
        String problem = GregTechOreSemantics.problem(identity, state);
        if (!problem.isEmpty()) return problem;
        return table == null ? "当前宿主缺少GT5.09.54.265矿石精确ABI" : table.find(state) == null ? "当前265未发布目标命名矿物与基底组合" : "";
    }

    public Definition definition(SemanticValue state) throws ForgeBlockContent.HostEncodingGap {
        String problem = problem(state);
        if (!problem.isEmpty()) throw new ForgeBlockContent.HostEncodingGap(problem);
        return table.find(state);
    }

    public int encode(SemanticValue state) {
        return problem(state).isEmpty() ? table.find(state).metadata + (SemanticFields.flag(state, "natural") ? NATURAL : 0) : -1;
    }

    public SemanticValue observe(int metadata, NBTTagCompound data) {
        if (data != null) return GregTechOreSemantics.gap("GT新矿石现场含未声明块实体资料");
        return table == null ? GregTechOreSemantics.gap("当前宿主缺少GT265矿石命名快照") : table.capture(metadata);
    }

    public Interpretation observe(ForgeBlockContent content, String hostIdentity, int metadata, TileEntity tile, Interpretation target) throws IOException {
        if (!identity.equals(hostIdentity)) return null;
        SemanticValue state = tile == null ? observe(metadata, null) : GregTechOreSemantics.gap("GT新矿石现场存在额外块实体");
        return content.semantics().interpret(new ContentRecord(new RecordRef(ContentRecord.ENTRY, 0), identity, state), SpatialTransform.identity(1, 1, 1));
    }

    public List<Material> materials(Interpretation value) throws IOException {
        Definition definition = definition(value.state);
        // 普通和Silk掉落会清天然位，不能替代带该位的目标成品；按完整damage精确预扣。
        return Collections.singletonList(new Material(definition.item, encode(value.state), 1));
    }

    public ConstructionData.Capability construction(ConstructionData.Capability delegate, ForgeBlockContent content) {
        return new PlacementMaterials((ConstructionCapability) delegate, content);
    }

    /** 只替换抽象材料，世界准入、原生默认回调、metadata容量与回执仍由共同INSTALL持有。 */
    private static final class PlacementMaterials implements ConstructionCapability {
        private final ConstructionCapability delegate;
        private final ForgeBlockContent content;
        PlacementMaterials(ConstructionCapability delegate, ForgeBlockContent content) { this.delegate = delegate; this.content = content; }
        public Result compare(ContentRecord target, Actual actual, Mode mode) { return plan(target, actual, mode, false).result; }
        public Plan plan(ContentRecord target, Actual actual, Mode mode, boolean force) { return adapt(delegate.plan(target, actual, mode, force), actual, mode); }
        public Plan planStatic(ContentRecord target, Actual actual, Mode mode, boolean force) { return adapt(delegate.planStatic(target, actual, mode, force), actual, mode); }
        private Plan adapt(Plan plan, Actual actual, Mode mode) {
            try {
                Result result = plan.result;
                if (result.material != null) result = new Result(result.status, content.materials(actual.target.interpretation).get(0), result.reason);
                if (plan.action == null) return new Plan(result, null);
                List<Material> exact = new ArrayList<>();
                if (mode == Mode.SURVIVAL) for (Placement placement : plan.action.placements)
                    exact.addAll(content.materials(placement.target.interpretation));
                return new Plan(result, new Action(plan.action.operation, plan.action.placements, plan.action.force, exact, plan.action.returned));
            } catch (ForgeBlockContent.HostEncodingGap gap) {
                return new Plan(Result.of(Status.UNSUPPORTED, gap.getMessage()), null);
            } catch (IOException failure) { throw new IllegalArgumentException("GT矿石成品材料编码失败", failure); }
        }
    }

    public static final class Definition {
        public final Block block;
        public final Materials material;
        public final StoneType substrate;
        public final boolean small;
        private final int metadata;
        private final String item, materialName, substrateName;
        Definition(Block block, Materials material, StoneType substrate, boolean small, int metadata, String item) {
            this.block = block;
            this.material = material;
            this.substrate = substrate;
            this.small = small;
            this.metadata = metadata;
            this.item = item;
            materialName = "gregtech:" + material.getInternalName();
            substrateName = "gregtech:" + substrate.name();
        }
    }

    private static String key(String material, String substrate, boolean small) { return material + "|" + substrate + "|" + small; }
    private static final class Table {
        final Block block;
        final Map<Integer, Definition> encodings;
        final Map<String, Definition> names;
        Table(Block block, Map<Integer, Definition> entries) {
            this.block = block;
            encodings = Collections.unmodifiableMap(new LinkedHashMap<>(entries));
            Map<String, Definition> named = new HashMap<>();
            for (Definition entry : entries.values()) {
                Definition previous = named.put(key(entry.materialName, entry.substrateName, entry.small), entry);
                if (previous != null) throw new IllegalStateException("GT矿石命名组合存在重复编码");
            }
            names = Collections.unmodifiableMap(named);
        }
        Definition find(SemanticValue state) {
            return names.get(key(SemanticFields.text(state, "material"), SemanticFields.text(state, "substrate"), SemanticFields.flag(state, "small")));
        }
        SemanticValue capture(int metadata) {
            if (metadata < 0 || metadata >= SMALL * 2) return GregTechOreSemantics.gap("GT矿石metadata超出265确切编码域");
            boolean natural = metadata % SMALL >= NATURAL;
            Definition entry = encodings.get(metadata - (natural ? NATURAL : 0));
            return entry == null ? GregTechOreSemantics.gap("GT矿石metadata没有唯一有效命名组合")
                : GregTechOreSemantics.state(entry.materialName, entry.substrateName, entry.small, natural);
        }
    }
}
