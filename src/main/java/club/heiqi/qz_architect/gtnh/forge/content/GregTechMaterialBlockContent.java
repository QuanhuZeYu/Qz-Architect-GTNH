package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import net.minecraft.block.Block;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.ModContainer;
import gregtech.api.GregTechAPI;
import gregtech.api.enums.Materials;
import gregtech.api.enums.OrePrefixes;
import gregtech.api.interfaces.IOreMaterial;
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
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMaterialBlockSemantics;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.content.ForgeSemanticNbt;
import club.heiqi.qz_architect.platform.forge.content.ForgeSourceInput;
import club.heiqi.qz_architect.platform.forge.content.NbtSnapshot;
import club.heiqi.qz_architect.platform.forge.content.VanillaCaptureAdapter;

/** MIT；GT265动态材料只在loadComplete发布命名表，旧SOURCE保留缺少来源命名事实的缺口。 */
public final class GregTechMaterialBlockContent implements ForgeBlockContent.Adapter, ForgeSourceInput.SourceAdapter {
    private static final String PROVIDER = GregTechMaterialBlockSemantics.PROVIDER;
    private static final String VERSION = "5.09.54.265";
    private static volatile Map<String, Table> current = Collections.emptyMap();
    private static volatile long revision;
    private static boolean installed;
    private static Class<?> werkstoffType;
    private static Field werkstoffRegistry;
    private final String identity;
    private final Table table;

    private GregTechMaterialBlockContent(String identity, Table table) {
        this.identity = identity;
        this.table = table == null ? Table.missing("GT材料块命名表尚未发布") : table;
    }

    public static synchronized void install() {
        if (installed) return;
        for (String identity : GregTechMaterialBlockSemantics.identities()) register(identity, null, null);
        installed = true;
    }

    private static void register(String identity, Table table, String replaces) {
        GregTechMaterialBlockContent adapter = new GregTechMaterialBlockContent(identity, table);
        ForgeBlockContent.register(identity, PROVIDER, replaces, adapter);
        ForgeSourceInput.register(identity, PROVIDER, replaces, adapter);
    }

    public static boolean supportedHost() {
        ModContainer mod = Loader.instance().getIndexedModList().get("gregtech");
        return mod != null && VERSION.equals(mod.getVersion());
    }

    /** 共同宿主生命周期调用；表和条目无可变ItemStack，已取得用途继续消费原先快照。 */
    public static synchronized void publish() {
        install();
        Map<String, Table> next = new LinkedHashMap<>();
        Map<Class<?>, TextureAbi> textures = new LinkedHashMap<>();
        for (String identity : GregTechMaterialBlockSemantics.identities()) next.put(identity, build(identity, textures));
        current = Collections.unmodifiableMap(next);
        for (Map.Entry<String, Table> entry : next.entrySet()) register(entry.getKey(), entry.getValue(), PROVIDER);
        revision++;
    }

    private static Table build(String identity, Map<Class<?>, TextureAbi> textures) {
        if (!supportedHost()) return Table.missing("当前宿主缺少GT5.09.54.265材料块版本");
        boolean gt = GregTechMaterialBlockSemantics.GT_SHEET.equals(identity);
        if (!gt && !Loader.isModLoaded("bartworks")) return Table.missing("当前宿主缺少BartWorks材料系统");
        Object candidate = Block.blockRegistry.getObject(identity);
        if (!(candidate instanceof Block) || !identity.equals(Block.blockRegistry.getNameForObject(candidate))
            || !expectedClass(identity).equals(candidate.getClass().getName()))
            return Table.missing("GT265材料块注册名或确切方块ABI不符：" + identity);
        Block block = (Block) candidate;
        Item item = Item.getItemFromBlock(block);
        String itemKey = item == null ? null : (String) Item.itemRegistry.getNameForObject(item);
        if (!(item instanceof ItemBlock) || !"gregtech.common.blocks.ItemStorage".equals(item.getClass().getName())
            || Block.getBlockFromItem(item) != block || itemKey == null || Item.itemRegistry.getObject(itemKey) != item)
            return Table.missing("GT265材料块缺少可往返的确切ItemStorage物品形式：" + identity);
        TextureAbi texture = textures.get(block.getClass());
        if (texture == null) {
            texture = TextureAbi.resolve(block.getClass());
            textures.put(block.getClass(), texture);
        }
        Builder builder = new Builder(block, itemKey, texture);
        OrePrefixes prefix = GregTechMaterialBlockSemantics.BW_FRAME.equals(identity) ? OrePrefixes.frameGt : OrePrefixes.sheetmetal;
        for (Map.Entry<Integer, IOreMaterial> part : candidates(gt).entrySet()) {
            int metadata = part.getKey();
            IOreMaterial material = part.getValue();
            if (!material.generatesPrefix(prefix)) continue;
            String internalName = material.getInternalName();
            String name = internalName == null ? null : GregTechMaterialBlockSemantics.materialNamespace(identity) + internalName;
            if (!GregTechMaterialBlockSemantics.validMaterial(identity, name)) {
                builder.gaps.put(metadata, "GT材料缺少有效内部名");
                continue;
            }
            ItemStack stack = new ItemStack(item, 1, metadata);
            if (material.getId() != metadata || block.hasTileEntity(metadata) || stack.hasTagCompound()
                || stack.getItem() != item || stack.getItemDamage() != metadata
                || ((ItemBlock) item).getMetadata(stack.getItemDamage()) != metadata) {
                builder.gaps.put(metadata, "GT材料块的材料ID、无TE形态或物品metadata往返不符");
                continue;
            }
            builder.add(name, metadata);
        }
        return builder.freeze();
    }

    private static Map<Integer, IOreMaterial> candidates(boolean gt) {
        Map<Integer, IOreMaterial> result = new TreeMap<>();
        if (gt) {
            Materials[] materials = GregTechAPI.sGeneratedMaterials.clone();
            for (int metadata = 0; metadata < materials.length && metadata < 1000; metadata++)
                if (materials[metadata] != null) result.put(metadata, materials[metadata]);
        } else {
            result.putAll(werkstoffMaterials());
        }
        return result;
    }

    /** 字段原生签名为Fastutil Map；只在loadComplete解析一次，后续仅消费Java Map与已核类型的值。 */
    private static Map<Integer, IOreMaterial> werkstoffMaterials() {
        try {
            if (werkstoffRegistry == null) {
                Class<?> type = Class.forName("bartworks.system.material.Werkstoff");
                Field field = type.getDeclaredField("werkstoffHashMap");
                if (!Modifier.isPublic(field.getModifiers()) || !Modifier.isStatic(field.getModifiers()))
                    throw new IllegalStateException("GT265 Werkstoff材料注册表不是public static字段");
                werkstoffType = type;
                werkstoffRegistry = field;
            }
            Object raw = werkstoffRegistry.get(null);
            if (!(raw instanceof Map)) throw new IllegalStateException("GT265 Werkstoff材料注册表不是Java Map");
            Map<Integer, IOreMaterial> result = new TreeMap<>();
            for (Map.Entry<?, ?> part : ((Map<?, ?>) raw).entrySet()) {
                Object key = part.getKey(), value = part.getValue();
                if (!(key instanceof Short)) throw new IllegalStateException("GT265 Werkstoff材料注册表键不是Short");
                if (value == null) continue;
                if (!(value instanceof IOreMaterial) || !werkstoffType.isInstance(value))
                    throw new IllegalStateException("GT265 Werkstoff材料注册表值不是实际Werkstoff/IOreMaterial");
                int metadata = ((Short) key).intValue();
                if (metadata >= 0 && metadata < Short.MAX_VALUE) result.put(metadata, (IOreMaterial) value);
            }
            return result;
        } catch (ReflectiveOperationException | SecurityException | LinkageError failure) {
            throw new IllegalStateException("GT265 Werkstoff材料注册表窄ABI读取失败", failure);
        }
    }

    private static String expectedClass(String identity) {
        return GregTechMaterialBlockSemantics.BW_FRAME.equals(identity)
            ? "gregtech.common.blocks.BlockDecorativeFrame" : "gregtech.common.blocks.BlockSheetMetal";
    }

    public static long revision() { return revision; }
    public static Map<String, Integer> coverage() {
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (Map.Entry<String, Table> entry : current.entrySet()) counts.put(entry.getKey(), entry.getValue().names.size());
        return Collections.unmodifiableMap(counts);
    }

    /** 捕获用途冻结命名表；ABI来自宿主Cell事实，数字只在这次新捕获被命名化。 */
    public static void capture(ContentRegistry<VanillaCaptureAdapter.Capability> registry) {
        Map<String, Table> tables = current;
        for (String identity : GregTechMaterialBlockSemantics.identities()) {
            GregTechMaterialBlockContent host = new GregTechMaterialBlockContent(identity, tables.get(identity));
            registry.register(identity, PROVIDER, null, (cell, assembler) -> {
                NBTTagCompound data = cell.nbt == null ? null : NbtSnapshot.decode(cell.nbt);
                boolean exact = VERSION.equals(cell.modVersion) && expectedClass(identity).equals(cell.implementation);
                SemanticValue state = exact ? host.observe(cell.metadata, data)
                    : host.extras(identity, unnamed(cell.metadata, "GT材料块捕获来源版本或确切方块ABI不符"),
                        data, true, cell.x, cell.y, cell.z);
                if (cell.inventorySlots >= 0 || cell.relations != null)
                    state = gap(state, "GT材料块捕获含未声明的库存或关系资料");
                if (cell.relations != null) state = SemanticFields.with(state, "relations", cell.relations);
                VanillaCaptureAdapter.remaining(cell, assembler, cell.nbt);
                return assembler.content(identity, state);
            });
        }
    }

    public boolean requiresSource() { return false; }
    public SemanticValue decode(String identity, int metadata) {
        return unnamed(metadata, "旧GT材料块SOURCE缺少捕获时的稳定材料名，当前动态表不能补猜");
    }
    public SemanticValue extras(String identity, SemanticValue state, NBTTagCompound data, boolean captured,
        long x, long y, long z) throws IOException {
        if (state == null || state.type != SemanticValue.Type.PROPERTIES) return state;
        SemanticValue complete = SemanticFields.get(state, "semantic_complete");
        if (!captured && complete == null) state = gap(state, "GT材料块旧正式状态缺少显式完整性声明");
        if (complete != null && (complete.type != SemanticValue.Type.BOOLEAN || complete.bits() == 0))
            state = gap(state, "GT材料块来源明确不完整或完整性字段类型不符");
        if (data != null) {
            state = SemanticFields.with(state, "properties", ForgeSemanticNbt.project(data));
            state = SemanticFields.with(state, "block_entity", SemanticValue.bool(true));
            state = gap(state, "GT材料块含意外块实体或NBT，来源属性已保留");
        }
        return state;
    }

    public SemanticValue observe(int metadata, NBTTagCompound data) {
        Entry entry = table.metadata.get(metadata);
        SemanticValue state = entry == null
            ? unnamed(metadata, table.unavailable.isEmpty()
                ? table.gaps.getOrDefault(metadata, "当前宿主未发布该材料块命名变体") : table.unavailable)
            : GregTechMaterialBlockSemantics.state(entry.material);
        try { return extras(identity, state, data, true, 0, 0, 0); }
        catch (IOException failure) { throw new IllegalArgumentException("GT材料块来源投影失败", failure); }
    }

    public String problem(SemanticValue state) {
        String problem = GregTechMaterialBlockSemantics.problem(identity, state);
        if (!problem.isEmpty()) return problem;
        if (!table.unavailable.isEmpty()) return table.unavailable;
        String material = SemanticFields.text(state, "material");
        if (table.ambiguous.containsKey(material)) return table.ambiguous.get(material);
        return table.names.containsKey(material) ? "" : "当前GT宿主未发布该命名材料的目标前缀或确切物品：" + material;
    }
    private Entry entry(SemanticValue state) { return table.names.get(SemanticFields.text(state, "material")); }
    public int encode(SemanticValue state) { return problem(state).isEmpty() ? entry(state).metadata : -1; }
    public Block block() { return table.block; }

    /** 原生层级保持opaque；getter在loadComplete按两个确切class各解析一次，材质缺口独立于安装能力。 */
    public Object[][] textures(SemanticValue state) throws IOException {
        String problem = problem(state);
        if (!problem.isEmpty()) throw new ForgeBlockContent.HostEncodingGap(problem);
        if (table.textures.getter == null) throw new ForgeBlockContent.HostEncodingGap(table.textures.problem);
        try {
            Object result = table.textures.getter.invoke(table.block, entry(state).metadata);
            if (!(result instanceof Object[][])) throw new ForgeBlockContent.HostEncodingGap("GT材料块原生纹理结果不是二维对象数组");
            return (Object[][]) result;
        } catch (IllegalAccessException | IllegalArgumentException failure) {
            throw new IOException("GT材料块已发布纹理getter调用不符", failure);
        } catch (InvocationTargetException failure) {
            Throwable cause = failure.getCause();
            if (cause instanceof RuntimeException) throw (RuntimeException) cause;
            if (cause instanceof Error) throw (Error) cause;
            throw new IOException("GT材料块原生纹理getter异常", cause);
        }
    }
    public List<Material> materials(Interpretation value) throws IOException {
        String problem = identity.equals(value.identity) ? problem(value.state) : "GT材料块宿主身份不符";
        if (!problem.isEmpty()) throw new ForgeBlockContent.HostEncodingGap(problem);
        return Collections.singletonList(new Material(table.item, entry(value.state).metadata, 1));
    }

    /** 原生ItemStorage没有额外放置动作；共同INSTALL负责权限、现场、回执和世界写入。 */
    @Override public ConstructionData.Capability construction(ConstructionData.Capability delegate, ForgeBlockContent content) {
        if (!(delegate instanceof ConstructionCapability)) throw new IllegalStateException("GT材料块缺少共同INSTALL计划能力");
        return new ExactMaterials((ConstructionCapability) delegate, this);
    }

    private static SemanticValue unnamed(int metadata, String message) {
        return gap(SemanticValue.properties(SemanticValue.property("source_metadata", SemanticValue.intValue(metadata))), message);
    }

    private static SemanticValue gap(SemanticValue state, String message) {
        SemanticValue old = SemanticFields.get(state, "semantic_gap");
        String previous = old != null && old.type == SemanticValue.Type.TEXT ? old.text() : "";
        if (old != null && old.type != SemanticValue.Type.TEXT) message = "GT材料块原缺口字段类型不符；" + message;
        else if (!previous.isEmpty()) message = previous + "；" + message;
        return SemanticFields.with(state, "semantic_gap", SemanticValue.text(message));
    }

    private static final class ExactMaterials implements ConstructionCapability {
        private final ConstructionCapability delegate;
        private final GregTechMaterialBlockContent host;
        ExactMaterials(ConstructionCapability delegate, GregTechMaterialBlockContent host) { this.delegate = delegate; this.host = host; }
        public Result compare(ContentRecord target, Actual actual, Mode mode) { return plan(target, actual, mode, false).result; }
        public Plan plan(ContentRecord target, Actual actual, Mode mode, boolean force) { return adapt(delegate.plan(target, actual, mode, force), actual); }
        public Plan planStatic(ContentRecord target, Actual actual, Mode mode, boolean force) { return adapt(delegate.planStatic(target, actual, mode, force), actual); }
        private Plan adapt(Plan plan, Actual actual) {
            try {
                Interpretation value = actual.target.interpretation;
                if (value == null || !value.semanticComplete) return new Plan(Result.of(Status.UNSUPPORTED, "GT材料块目标正式状态不完整"), null);
                List<Material> exact = host.materials(value);
                Result result = plan.result.material == null ? plan.result
                    : new Result(plan.result.status, exact.get(0), plan.result.reason);
                if (plan.action == null) return new Plan(result, null);
                Action action = plan.action;
                if (action.operation != Operation.INSTALL || action.placements.size() != 1
                    || !host.identity.equals(action.identity) || !value.state.equals(action.state))
                    return new Plan(Result.of(Status.UNSUPPORTED, "GT材料块仅声明共同单格INSTALL动作"), null);
                return new Plan(result, new Action(action.operation, action.placements, action.force,
                    action.materials.isEmpty() ? Collections.emptyList() : exact, action.returned));
            } catch (ForgeBlockContent.HostEncodingGap gap) {
                return new Plan(Result.of(Status.UNSUPPORTED, gap.getMessage()), null);
            } catch (IOException failure) { throw new IllegalArgumentException("GT材料块精确施工材料编码失败", failure); }
        }
    }

    /** 只观察getter签名，不遍历复杂Block继承层级，也不把客户端getter缺失扩成材料安装缺席。 */
    private static final class TextureAbi {
        final Method getter;
        final String problem;
        TextureAbi(Method getter, String problem) { this.getter = getter; this.problem = problem; }
        static TextureAbi resolve(Class<?> type) {
            try {
                Method getter = type.getDeclaredMethod("getTextures", int.class);
                if (!"[[Lgregtech.api.interfaces.ITexture;".equals(getter.getReturnType().getName()))
                    return new TextureAbi(null, "GT材料块getTextures返回类型与265确切ABI不符");
                return new TextureAbi(getter, "");
            } catch (NoSuchMethodException | SecurityException | LinkageError failure) {
                return new TextureAbi(null, "GT材料块getTextures数据ABI不可用：" + failure.getClass().getSimpleName());
            }
        }
    }

    private static final class Entry {
        final String material;
        final int metadata;
        Entry(String material, int metadata) { this.material = material; this.metadata = metadata; }
    }
    private static final class Table {
        final Block block;
        final String item, unavailable;
        final TextureAbi textures;
        final Map<String, Entry> names;
        final Map<Integer, Entry> metadata;
        final Map<Integer, String> gaps;
        final Map<String, String> ambiguous;
        Table(Block block, String item, String unavailable, TextureAbi textures, Map<String, Entry> names, Map<Integer, Entry> metadata,
            Map<Integer, String> gaps, Map<String, String> ambiguous) {
            this.block = block; this.item = item; this.unavailable = unavailable; this.textures = textures;
            this.names = Collections.unmodifiableMap(new LinkedHashMap<>(names));
            this.metadata = Collections.unmodifiableMap(new LinkedHashMap<>(metadata));
            this.gaps = Collections.unmodifiableMap(new LinkedHashMap<>(gaps));
            this.ambiguous = Collections.unmodifiableMap(new LinkedHashMap<>(ambiguous));
        }
        static Table missing(String problem) {
            return new Table(null, null, problem, new TextureAbi(null, problem),
                Collections.emptyMap(), Collections.emptyMap(), Collections.emptyMap(), Collections.emptyMap());
        }
    }
    private static final class Builder {
        final Block block;
        final String item;
        final TextureAbi textures;
        final Map<String, Entry> names = new LinkedHashMap<>();
        final Map<Integer, Entry> metadata = new LinkedHashMap<>();
        final Map<Integer, String> gaps = new LinkedHashMap<>();
        final Map<String, String> ambiguous = new LinkedHashMap<>();
        Builder(Block block, String item, TextureAbi textures) { this.block = block; this.item = item; this.textures = textures; }
        void add(String material, int meta) {
            String collision = "GT材料内部名碰撞，拒绝该名称的全部物品编码：" + material;
            Entry previous = names.remove(material);
            if (previous != null || ambiguous.containsKey(material)) {
                if (previous != null) { metadata.remove(previous.metadata); gaps.put(previous.metadata, collision); }
                ambiguous.put(material, collision);
                gaps.put(meta, collision);
                return;
            }
            Entry entry = new Entry(material, meta);
            names.put(material, entry);
            metadata.put(meta, entry);
        }
        Table freeze() { return new Table(block, item, "", textures, names, metadata, gaps, ambiguous); }
    }
}
