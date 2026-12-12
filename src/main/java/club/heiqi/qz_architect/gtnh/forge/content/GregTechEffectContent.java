package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.block.Block;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;

import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.ModContainer;
import gregtech.api.enums.ItemList;
import club.heiqi.qz_architect.core.construction.ConstructionData;
import club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation;
import club.heiqi.qz_architect.core.construction.ConstructionData.Material;
import club.heiqi.qz_architect.core.content.ContentRecord;
import club.heiqi.qz_architect.core.content.ContentRegistry;
import club.heiqi.qz_architect.core.content.RecordRef;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechEffectSemantics;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechEffectState;
import club.heiqi.qz_architect.gtnh.forge.construction.GregTechEffectConstruction;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent.RestoreContext;
import club.heiqi.qz_architect.platform.forge.content.ForgeSemanticNbt;
import club.heiqi.qz_architect.platform.forge.content.ForgeSourceInput;
import club.heiqi.qz_architect.platform.forge.content.VanillaCaptureAdapter;

/** 每个注册实例固定当前265块/TE/物品与维度命名表，不在后台追读可变注册表。 */
public final class GregTechEffectContent implements ForgeBlockContent.Adapter, ForgeSourceInput.SourceAdapter {
    private static final String PROVIDER = GregTechEffectSemantics.PROVIDER;
    private static volatile Map<String, Definition> definitions = Collections.emptyMap();
    private static volatile long revision;
    private static boolean installed;
    private final String identity;
    private final Definition definition;
    private GregTechEffectContent(String identity, Definition definition) { this.identity = identity; this.definition = definition; }

    public static synchronized void install() {
        if (installed) return;
        for (String identity : GregTechEffectSemantics.identities()) register(identity, null, null);
        installed = true;
    }
    private static void register(String identity, Definition definition, String replaces) {
        GregTechEffectContent adapter = new GregTechEffectContent(identity, definition);
        ForgeBlockContent.register(identity, PROVIDER, replaces, adapter);
        ForgeSourceInput.register(identity, PROVIDER, replaces, adapter);
    }
    public static void capture(VanillaCaptureAdapter blocks) {
        ContentRegistry<VanillaCaptureAdapter.Capability> registry = blocks.registry();
        for (String identity : GregTechEffectSemantics.identities()) registry.register(identity, PROVIDER, null, (cell, assembler) -> {
            SemanticValue state = blocks.captureState(cell);
            VanillaCaptureAdapter.remaining(cell, assembler, cell.nbt);
            return assembler.content(identity, state);
        });
    }
    public static boolean supportedHost() {
        ModContainer mod = Loader.instance().getIndexedModList().get("gregtech");
        return mod != null && "5.09.54.265".equals(mod.getVersion());
    }
    /** loadComplete 调用；实例替换沿同 provider/replaces，使旧消费者保留旧业务快照。 */
    public static synchronized void publish() {
        install();
        Map<String, Definition> next = new LinkedHashMap<>();
        Map<Integer, Dimension> dimensions = supportedHost() ? dimensions() : Collections.emptyMap();
        if (supportedHost()) for (String identity : GregTechEffectSemantics.identities()) {
            Object candidate = Block.blockRegistry.getObject(identity);
            if (!(candidate instanceof Block) || !identity.equals(Block.blockRegistry.getNameForObject(candidate))) continue;
            Block block = (Block) candidate;
            String blockClass = GregTechEffectSemantics.plate(identity) ? "gregtech.common.blocks.BlockLaser" : "gregtech.common.blocks.BlockRenderer";
            if (!blockClass.equals(block.getClass().getName()) || !block.hasTileEntity(0)) continue;
            TileEntity tile = block.createTileEntity(null, 0);
            if (tile == null || !tileClass(identity).equals(tile.getClass().getName())) continue;
            NBTTagCompound probe = new NBTTagCompound();
            tile.writeToNBT(probe);
            try {
                if (!GregTechEffectState.sourceProblem(identity, ForgeSemanticNbt.project(probe)).isEmpty()) continue;
            } catch (IOException invalid) { continue; }
            String item = null;
            int damage = 0;
            if (GregTechEffectSemantics.plate(identity) && ItemList.Laser_Plate.hasBeenSet()) {
                ItemStack stack = ItemList.Laser_Plate.getInternalStack_unsafe();
                if (stack != null && stack.getItem() != null && !stack.hasTagCompound()
                    && Block.getBlockFromItem(stack.getItem()) == block && stack.getItemDamage() == 0) {
                    item = (String) Item.itemRegistry.getNameForObject(stack.getItem());
                    damage = stack.getItemDamage();
                }
            }
            next.put(identity, new Definition(block, tile.getClass(), item, damage, dimensions));
        }
        definitions = Collections.unmodifiableMap(next);
        for (String identity : GregTechEffectSemantics.identities()) register(identity, definitions.get(identity), PROVIDER);
        revision++;
    }
    private static String tileClass(String identity) {
        return "gregtech.common.tileentities.render.RenderingTileEntity" +
            (GregTechEffectSemantics.LASER.equals(identity) ? "Laser" : GregTechEffectSemantics.WORMHOLE.equals(identity) ? "Wormhole"
                : GregTechEffectSemantics.BLACKHOLE.equals(identity) ? "Blackhole" : "NanoForge");
    }
    public static long revision() { return revision; }
    public static Map<String, Integer> coverage() {
        Map<String, Integer> result = new LinkedHashMap<>();
        for (String identity : definitions.keySet()) result.put(identity, 1);
        return Collections.unmodifiableMap(result);
    }

    private static Map<Integer, Dimension> dimensions() {
        try {
            Class<?> helper = Class.forName("gtneioreplugin.util.DimensionHelper");
            Object all = helper.getField("ALL_DIMENSIONS").get(null);
            if (!(all instanceof List) || ((List<?>) all).size() > 4096) return Collections.emptyMap();
            Method get = helper.getMethod("getByIndex", int.class);
            Method core = null;
            try { core = Class.forName("gtneioreplugin.plugin.block.ModBlocks").getMethod("getBlock", String.class); }
            catch (ReflectiveOperationException | LinkageError unavailable) { /* 核心模型缺口不抹去维度命名事实。 */ }
            Map<Integer, Dimension> result = new LinkedHashMap<>();
            for (int i = 0; i < ((List<?>) all).size(); i++) {
                Object dimension = get.invoke(null, i);
                if (dimension == null) continue;
                String name = (String) dimension.getClass().getMethod("fullName").invoke(dimension);
                String abbreviation = (String) dimension.getClass().getMethod("abbr").invoke(dimension);
                if (name == null || name.isEmpty() || name.length() > 256 || abbreviation == null
                    || abbreviation.isEmpty() || abbreviation.length() > 64) continue;
                Object block = null;
                if (core != null) try { block = core.invoke(null, abbreviation); }
                catch (ReflectiveOperationException unavailable) { /* 保留命名维度，外观独立报告核心缺席。 */ }
                String coreName = block instanceof Block ? (String) Block.blockRegistry.getNameForObject(block) : null;
                result.put(i, new Dimension(name, abbreviation, coreName));
            }
            return Collections.unmodifiableMap(result);
        } catch (ReflectiveOperationException | LinkageError unavailable) { return Collections.emptyMap(); }
    }

    public SemanticValue decode(String ignored, int metadata) {
        SemanticValue state = GregTechEffectState.empty(identity);
        return metadata == 0 ? state : SemanticFields.with(state, "semantic_gap", SemanticValue.text("GT特效仅声明265原生metadata=0"));
    }
    public SemanticValue extras(String ignored, SemanticValue state, NBTTagCompound data, boolean captured, long x, long y, long z) throws IOException {
        if (data == null) return SemanticFields.with(state, "semantic_gap", SemanticValue.text("GT特效缺少实际块实体来源"));
        SemanticValue projected = GregTechEffectState.project(identity, ForgeSemanticNbt.project(data));
        // 已有正式字段优先；来源只补足缺席字段，不能覆盖已变换的目标姿态。
        if (state != null && state.type == SemanticValue.Type.PROPERTIES) for (Map.Entry<String, SemanticValue> field : state.propertyValues().entrySet())
            if (!field.getKey().equals("properties")) projected = SemanticFields.with(projected, field.getKey(), field.getValue());
        if (GregTechEffectSemantics.WORMHOLE.equals(identity)) {
            if (captured) {
                // 只有当前宿主现场捕获才能用当前表把原生ordinal提升为命名身份。
                int index = data.hasKey("dimIndex", 3) ? data.getInteger("dimIndex") : data.getInteger("dimID");
                Dimension dimension = definition == null ? null : definition.dimensions.get(index);
                if (dimension == null) projected = SemanticFields.with(projected, "semantic_gap", SemanticValue.text("GT虫洞来源维度索引未发布稳定命名映射"));
                else {
                    projected = SemanticFields.with(projected, "destination_dimension", SemanticValue.text(dimension.name));
                    projected = SemanticFields.with(projected, "destination_abbreviation", SemanticValue.text(dimension.abbreviation));
                }
            } else {
                // 历史SOURCE不携带当时的索引表；已有正式命名保留，不能用当前表猜测。
                SemanticValue name = SemanticFields.get(projected, "destination_dimension");
                SemanticValue abbreviation = SemanticFields.get(projected, "destination_abbreviation");
                if (name == null || name.type != SemanticValue.Type.TEXT || name.text().isEmpty()
                    || abbreviation == null || abbreviation.type != SemanticValue.Type.TEXT || abbreviation.text().isEmpty())
                    projected = SemanticFields.with(projected, "semantic_gap", SemanticValue.text("历史GT虫洞来源只有原生维度索引或不完整命名，缺少可靠的来源命名维度映射"));
            }
        }
        return projected;
    }
    public String problem(SemanticValue state) {
        String semantic = GregTechEffectSemantics.problem(identity, state);
        if (!semantic.isEmpty()) return semantic;
        if (definition == null) return "当前宿主缺少GT5.09.54.265特效块/TE精确ABI";
        if (GregTechEffectSemantics.WORMHOLE.equals(identity) && dimension(state) == null)
            return "当前GT维度表缺少目标命名维度与缩写的对应项";
        return "";
    }
    // metadata只编码承载本身，施工和完整替换分别在installationProblem/writeTag判定TE姿态。
    public int encode(SemanticValue state) { return problem(state).isEmpty() ? 0 : -1; }
    public boolean internalTileEntity() { return true; }
    public String installationProblem(Interpretation target, int metadata, boolean provider) {
        if (metadata != 0 || !provider || !target.tileEntity) return "GT特效安装缺少实际265块实体工厂";
        return nativeProblem(target.state);
    }
    public List<Material> materials(Interpretation value) throws IOException {
        if (!GregTechEffectSemantics.plate(identity)) return Collections.emptyList();
        if (definition == null || definition.item == null) throw new ForgeBlockContent.HostEncodingGap("GT Laser_Plate真实物品形式未发布");
        return Collections.singletonList(new Material(definition.item, definition.damage, 1));
    }
    public ConstructionData.Capability construction(ConstructionData.Capability delegate, ForgeBlockContent content) {
        return new GregTechEffectConstruction((club.heiqi.qz_architect.core.construction.ConstructionCapability) delegate, content, this);
    }
    public SemanticValue observe(int metadata, NBTTagCompound data) {
        try { return extras(identity, decode(identity, metadata), data, true, 0, 0, 0); }
        catch (IOException invalid) { throw new IllegalArgumentException("GT特效来源投影失败", invalid); }
    }
    public Interpretation observe(ForgeBlockContent content, String hostIdentity, int metadata, TileEntity tile, Interpretation target) throws IOException {
        if (!identity.equals(hostIdentity)) return null;
        SemanticValue state = readNative(metadata, tile);
        if (target != null && identity.equals(target.identity) && invisibleWormhole(target.state)
            && readbackProblem(target.state, state).isEmpty()) {
            // 仅为本次比较认可几何等价，捕获继续报告实际可观测的原生基底。
            state = SemanticFields.with(state, "effect_basis", SemanticFields.get(target.state, "effect_basis"));
        }
        return content.semantics().interpret(new ContentRecord(new RecordRef(ContentRecord.ENTRY, 0), identity, state), SpatialTransform.identity(1, 1, 1));
    }
    private boolean nativeTile(TileEntity tile) {
        return definition != null && tile != null && tile.getClass() == definition.tileType;
    }
    private SemanticValue readNative(int metadata, TileEntity tile) throws IOException {
        if (!nativeTile(tile))
            return SemanticFields.with(GregTechEffectState.empty(identity), "semantic_gap", SemanticValue.text("GT特效现场TE类型不符合265定义"));
        NBTTagCompound tag = new NBTTagCompound();
        tile.writeToNBT(tag);
        return extras(identity, decode(identity, metadata), tag, true, 0, 0, 0);
    }
    private boolean invisibleWormhole(SemanticValue state) {
        // 265 WormholeRenderer 在半径为零时直接返回，内外壳及核心均不绘制。
        return GregTechEffectSemantics.WORMHOLE.equals(identity) && GregTechEffectSemantics.number(state, "radius") == 0;
    }
    public String nativeProblem(SemanticValue state) {
        String problem = problem(state);
        if (!problem.isEmpty()) return problem;
        int[] basis = GregTechEffectSemantics.basis(state);
        if ((basis[0] == 1 && basis[1] == 2 && basis[2] == 3) || invisibleWormhole(state)) return "";
        if (GregTechEffectSemantics.LASER.equals(identity))
            return "GT265激光轴角仅旋转派生光束，板材六面的定向纹理没有对应的原生旋镜编码";
        return "GT265可见特效使用固定原生绘制基底，目标effect_basis没有等价原生编码";
    }
    private String readbackProblem(SemanticValue expected, SemanticValue observed) {
        String problem = nativeProblem(expected);
        if (!problem.isEmpty()) return problem;
        problem = problem(observed);
        if (!problem.isEmpty()) return problem;
        // 除已证明可折叠的基底，其余正式字段都必须由实际TE逐项读回，包括虫洞命名维度。
        for (String field : GregTechEffectSemantics.fields(identity).keySet()) {
            if ("effect_basis".equals(field) && invisibleWormhole(expected)) continue;
            if (!SemanticFields.get(expected, field).equals(SemanticFields.get(observed, field)))
                return "GT特效原生读回与目标字段不符：" + field;
        }
        return "";
    }
    public boolean configure(TileEntity tile, NBTTagCompound tag, SemanticValue state, int metadata) throws IOException {
        if (metadata != 0 || !nativeTile(tile)) throw new ForgeBlockContent.HostEncodingGap("GT特效配置metadata或TE类型不符合265定义");
        // 只修改宿主提供的fresh tag；共同安装器负责脱离world后统一readFromNBT与回执。
        write(state, tag);
        return true;
    }
    @Override public void afterConfiguration(TileEntity tile, SemanticValue state, int metadata, Object token) throws IOException {
        checkReadback(tile, state);
    }
    @Override public void afterRestore(RestoreContext context, Object token) throws IOException {
        checkReadback(context.replacement, context.target.state);
    }
    private void checkReadback(TileEntity tile, SemanticValue state) throws IOException {
        World world = tile == null ? null : tile.getWorldObj();
        if (world == null || !nativeTile(tile) || world.getBlock(tile.xCoord, tile.yCoord, tile.zCoord) != definition.block
            || world.getTileEntity(tile.xCoord, tile.yCoord, tile.zCoord) != tile)
            throw new IOException("GT特效写后未读到已挂载的原生方块与TE");
        String problem = readbackProblem(state, readNative(world.getBlockMetadata(tile.xCoord, tile.yCoord, tile.zCoord), tile));
        if (!problem.isEmpty()) throw new IOException(problem);
    }
    public void clearProjected(NBTTagCompound tag, Interpretation value) {
        for (GregTechEffectState.Field field : GregTechEffectState.fields(identity)) tag.removeTag(field.source);
        if (GregTechEffectSemantics.WORMHOLE.equals(identity)) { tag.removeTag("dimIndex"); tag.removeTag("dimID"); }
    }
    public void writeTag(ForgeBlockContent content, Interpretation value, NBTTagCompound tag, SpatialTransform transform, long x, long y, long z) throws IOException {
        write(value.state, tag);
    }
    private void write(SemanticValue state, NBTTagCompound tag) throws IOException {
        String problem = nativeProblem(state);
        if (!problem.isEmpty()) throw new ForgeBlockContent.HostEncodingGap(problem);
        for (GregTechEffectState.Field field : GregTechEffectState.fields(identity)) {
            SemanticValue value = SemanticFields.get(state, field.name);
            switch (field.type) {
                case BOOLEAN: tag.setBoolean(field.source, value.bits() != 0); break;
                case FLOAT: tag.setFloat(field.source, Float.intBitsToFloat((int) value.bits())); break;
                case DOUBLE: tag.setDouble(field.source, Double.longBitsToDouble(value.bits())); break;
                case LONG: tag.setLong(field.source, value.bits()); break;
                default: throw new IOException("GT特效未声明的原生字段类型：" + field.name);
            }
        }
        if (GregTechEffectSemantics.WORMHOLE.equals(identity)) {
            for (Map.Entry<Integer, Dimension> dimension : definition.dimensions.entrySet())
                if (dimension.getValue() == dimension(state)) { tag.setInteger("dimIndex", dimension.getKey()); break; }
            tag.removeTag("dimID");
        }
        tag.setString("id", GregTechEffectState.tileId(identity));
    }
    private Dimension dimension(SemanticValue state) {
        if (definition == null) return null;
        String name = SemanticFields.text(state, "destination_dimension"), abbreviation = SemanticFields.text(state, "destination_abbreviation");
        for (Dimension dimension : definition.dimensions.values())
            if (dimension.name.equals(name) && dimension.abbreviation.equals(abbreviation)) return dimension;
        return null;
    }
    public String dimensionCore(SemanticValue state) { Dimension dimension = dimension(state); return dimension == null ? null : dimension.core; }
    private static final class Dimension {
        final String name, abbreviation, core;
        Dimension(String name, String abbreviation, String core) { this.name = name; this.abbreviation = abbreviation; this.core = core; }
    }
    private static final class Definition {
        final Block block;
        final Class<? extends TileEntity> tileType;
        final String item;
        final int damage;
        final Map<Integer, Dimension> dimensions;
        Definition(Block block, Class<? extends TileEntity> tileType, String item, int damage, Map<Integer, Dimension> dimensions) {
            this.block = block; this.tileType = tileType; this.item = item; this.damage = damage;
            this.dimensions = Collections.unmodifiableMap(new LinkedHashMap<>(dimensions));
        }
    }
}
