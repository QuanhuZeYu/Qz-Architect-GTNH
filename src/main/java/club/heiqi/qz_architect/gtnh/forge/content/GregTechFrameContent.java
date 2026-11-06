package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.ForgeDirection;
import gregtech.api.enums.Materials;
import gregtech.api.enums.OrePrefixes;
import gregtech.api.interfaces.IIconContainer;
import club.heiqi.qz_architect.core.capture.ContentAssembler;
import club.heiqi.qz_architect.core.construction.ConstructionCapability;
import club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation;
import club.heiqi.qz_architect.core.construction.ConstructionData.Material;
import club.heiqi.qz_architect.core.content.ContentRecord;
import club.heiqi.qz_architect.core.content.ContentSemantics;
import club.heiqi.qz_architect.core.content.RecordRef;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechFrameSemantics;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaState;
import club.heiqi.qz_architect.gtnh.forge.construction.GregTechFrameConstruction;
import club.heiqi.qz_architect.platform.forge.ForgeCaptureSource;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.content.ForgeSemanticNbt;
import club.heiqi.qz_architect.platform.forge.content.ForgeSourceInput;
import club.heiqi.qz_architect.platform.forge.content.NbtSnapshot;
import club.heiqi.qz_architect.platform.forge.content.VanillaCaptureAdapter;

/** 现代frame的固定材料/原型/盖板组合；主控负责把同一轮实例接入公共发布链。 */
public final class GregTechFrameContent implements ForgeBlockContent.Adapter, ForgeSourceInput.SourceAdapter {
    private static final int MATERIAL_MASK = 0xFFF, MTE_BIT = 0x1000;
    private final Table table;
    private final GregTechFrameSemantics semantics;
    private final GregTechCoverContent.Snapshot covers;
    private GregTechFrameContent(Table table, GregTechFrameSemantics semantics, GregTechCoverContent.Snapshot covers) {
        this.table = table; this.semantics = Objects.requireNonNull(semantics);
        this.covers = covers.profiles == semantics.coverProfiles() ? covers : GregTechCoverContent.rebind(covers, semantics.coverProfiles());
    }
    public static GregTechFrameContent prepare(GregTechFrameSemantics semantics, GregTechCoverContent.Snapshot covers) {
        Objects.requireNonNull(covers);
        Map<String, Binding> names = new LinkedHashMap<>(); Map<Integer, Binding> slots = new LinkedHashMap<>();
        Block block = null; Item item = null; Abi abi = null; String problem = "";
        Object[] prototypes = null; Materials[] materials = null;
        try {
            if (!GregTechCoverContent.targetVersion()) throw gap("当前宿主缺少GT5.09.54.265框架ABI");
            Object found = Block.blockRegistry.getObject(GregTechFrameSemantics.CONTRACT);
            abi = new Abi(GregTechFrameContent.class.getClassLoader());
            if (!(found instanceof Block) || found.getClass() != abi.blockType || !GregTechFrameSemantics.CONTRACT.equals(Block.blockRegistry.getNameForObject(found)))
                throw gap("GT现代框架注册身份或精确类型不符");
            block = (Block) found;
            Item rawItem = Item.getItemFromBlock(block);
            if (rawItem == null || rawItem.getClass() != abi.itemType) throw gap("GT框架没有265精确ItemFrames成品");
            item = rawItem;
            prototypes = (Object[]) abi.registry.get(null); materials = (Materials[]) abi.materials.get(null);
            Map<String, Integer> occurrences = new LinkedHashMap<>();
            for (Object prototype : prototypes) if (prototype != null && ForgeGregTechMachines.inherits(prototype.getClass(), Abi.FRAME)) {
                String name = (String) abi.call(abi.name, prototype);
                occurrences.put(name, occurrences.containsKey(name) ? occurrences.get(name) + 1 : 1);
            }
            Map<String, Integer> materialNames = new LinkedHashMap<>();
            for (Materials material : materials) if (material != null) {
                String name = "gregtech:" + material.getInternalName();
                materialNames.put(name, materialNames.containsKey(name) ? materialNames.get(name) + 1 : 1);
            }
            for (int slot = 1; slot < materials.length && slot < 1000; slot++) {
                Materials material = materials[slot]; int id = 4096 + slot;
                if (material == null || !material.hasMetalItems() || id >= prototypes.length) continue;
                Object raw = prototypes[id];
                if (raw == null || raw.getClass() != abi.frameType) continue;
                Object prototype = raw; String machine = (String) abi.call(abi.name, prototype), name = "gregtech:" + material.getInternalName();
                Object base = abi.call(abi.base, prototype);
                if (base == null || base.getClass() != abi.baseType || ((Number) abi.call(abi.id, base)).intValue() != id
                    || materialNames.get(name) != 1 || !name.matches("gregtech:[A-Za-z_][A-Za-z0-9_]*") || machine == null
                    || !machine.matches("[a-z0-9_./-]+") || occurrences.get(machine) != 1 || abi.call(abi.material, prototype) != material) continue;
                ItemStack stack = (ItemStack) abi.call(abi.stack, block, 1, slot);
                if (stack == null || stack.getItem() != item || stack.getItemDamage() != slot || stack.stackSize != 1 || stack.hasTagCompound()) continue;
                String itemName = (String) Item.itemRegistry.getNameForObject(item);
                if (itemName == null || Item.itemRegistry.getObject(itemName) != item) continue;
                Binding binding = new Binding(slot, id, name, machine, material, prototype, itemName,
                    material.mIconSet.mTextures[OrePrefixes.frameGt.getTextureIndex()], material.mRGBa);
                names.put(name, binding); slots.put(slot, binding);
            }
        } catch (ReflectiveOperationException | IOException | LinkageError failure) { problem = "GT框架原生ABI不可用：" + failure.getMessage(); }
        return new GregTechFrameContent(new Table(block, item, abi, prototypes, materials, names, slots, problem), semantics, covers);
    }
    @Override public ForgeBlockContent.Adapter snapshot(String identity, ContentSemantics fixed) {
        ContentSemantics.Capability selected = fixed.capability(identity);
        if (!(selected instanceof GregTechFrameSemantics)) return null;
        GregTechFrameSemantics next = (GregTechFrameSemantics) selected;
        return next == semantics ? this : new GregTechFrameContent(table, next, GregTechCoverContent.rebind(covers, next.coverProfiles()));
    }
    public static GregTechFrameContent from(ForgeBlockContent fixed) throws ForgeBlockContent.HostEncodingGap {
        ForgeBlockContent.Adapter adapter = fixed.adapter(GregTechFrameSemantics.CONTRACT);
        if (!(adapter instanceof GregTechFrameContent)) throw gap("固定宿主缺少现代框架能力");
        return (GregTechFrameContent) adapter;
    }
    /** 原生物品ID重映射只替换盖板表；材料绑定与当前纯语义能力保持同一固定组合。 */
    public GregTechFrameContent withCoverTable(GregTechCoverContent.Snapshot next) {
        return new GregTechFrameContent(table, semantics, Objects.requireNonNull(next));
    }
    public GregTechFrameSemantics semantics() { return semantics; }
    public GregTechCoverContent.Snapshot covers() { return covers; }
    public Block block() { return table.block; }
    public int coverage() { return table.names.size(); }
    public Binding binding(SemanticValue state) throws IOException {
        String problem = semantics.problem(state);
        if (!problem.isEmpty()) throw gap(problem);
        if (!table.problem.isEmpty()) throw gap(table.problem);
        Binding binding = table.names.get(SemanticFields.text(state, "material"));
        if (binding == null) throw gap("GT框架材料没有唯一且完整的原生绑定");
        validate(binding);
        if (SemanticFields.flag(state, "block_entity")) {
            if (!binding.machine.equals(SemanticFields.text(state, "machine"))) throw gap("GT框架命名原型与材料不符");
            GregTechCoverContent.encode(state, covers);
            GregTechCoverContent.preflightInstallation(binding.prototype, state, covers);
        }
        return binding;
    }
    private void validate(Binding binding) throws IOException {
        if (!GregTechCoverContent.targetVersion() || Block.blockRegistry.getObject(GregTechFrameSemantics.CONTRACT) != table.block
            || Item.getItemFromBlock(table.block) != table.item || Item.itemRegistry.getObject(binding.itemName) != table.item
            || table.abi == null || table.block.getClass() != table.abi.blockType || table.item.getClass() != table.abi.itemType
            || registry(table.abi.registry) != table.prototypes || table.prototypes[binding.id] != binding.prototype
            || registry(table.abi.materials) != table.materials || table.materials[binding.slot] != binding.material
            || binding.prototype.getClass() != table.abi.frameType || table.abi.call(table.abi.material, binding.prototype) != binding.material
            || !binding.machine.equals(table.abi.call(table.abi.name, binding.prototype)))
            throw gap("GT框架固定注册绑定已变化");
    }
    @Override public String problem(SemanticValue state) { try { binding(state); return ""; } catch (IOException invalid) { return invalid.getMessage(); } }
    @Override public int encode(SemanticValue state) {
        try { Binding binding = binding(state); return binding.slot | (SemanticFields.flag(state, "block_entity") ? MTE_BIT : 0); }
        catch (IOException invalid) { return -1; }
    }
    @Override public List<Material> materials(Interpretation target) throws IOException {
        Binding binding = binding(target.state); List<Material> values = new ArrayList<>();
        values.add(new Material(binding.itemName, binding.slot, 1));
        if (target.tileEntity) values.addAll(GregTechCoverContent.materials(target.state, covers));
        return Collections.unmodifiableList(values);
    }
    @Override public long maximumStateBytes() { return 1024 * 1024; }
    @Override public boolean requiresSource() { return false; }
    @Override public SemanticValue decode(String identity, int metadata) {
        if (!GregTechFrameSemantics.CONTRACT.equals(identity) || metadata < 0 || (metadata & ~(MATERIAL_MASK | MTE_BIT)) != 0) return null;
        Binding binding = table.slots.get(metadata & MATERIAL_MASK);
        if (binding == null) return null;
        SemanticValue state = SemanticValue.properties(SemanticValue.property("material", SemanticValue.text(binding.name)),
            SemanticValue.property("block_entity", SemanticValue.bool((metadata & MTE_BIT) != 0)),
            SemanticValue.property("semantic_complete", SemanticValue.bool(true)));
        return (metadata & MTE_BIT) == 0 ? state : SemanticFields.with(state, "machine", SemanticValue.text(binding.machine));
    }
    @Override public SemanticValue extras(String identity, SemanticValue state, NBTTagCompound data, boolean captured, long x, long y, long z) throws IOException {
        if (state == null) return null;
        SemanticValue complete = SemanticFields.get(state, "semantic_complete");
        if (complete != null && (complete.type != SemanticValue.Type.BOOLEAN || complete.bits() == 0)) return gap(state, "GT框架正式状态明确不完整");
        // 已有完整正式态不从旧来源重投影，未知字段和非法配置由固定pure能力裁决。
        if (!captured && SemanticFields.get(state, "color") != null) return state;
        if (!captured && SemanticFields.flag(state, "block_entity")) return gap(state, "旧GT框架TE来源缺少捕获时命名MTE事实");
        if (!SemanticFields.flag(state, "block_entity")) return data == null ? state : gap(state, "GT普通框架来源携带未声明TE");
        Binding binding = table.names.get(SemanticFields.text(state, "material"));
        if (binding == null || data == null || !data.hasKey("id", 8) || !"BaseMetaPipeEntity".equals(data.getString("id"))
            || !data.hasKey("mID", 3) || data.getInteger("mID") != binding.id) return gap(state, "GT框架来源TE、原型与材料不能精确对应");
        try { validate(binding); } catch (ForgeBlockContent.HostEncodingGap invalid) { return gap(state, invalid.getMessage()); }
        state = SemanticFields.with(state, "properties", ForgeSemanticNbt.project(data));
        state = SemanticFields.with(state, "color", SemanticValue.intValue(data.hasKey("mColor") ? data.getByte("mColor") - 1 : -1));
        state = SemanticFields.with(state, "work_allowed", SemanticValue.bool(!data.getBoolean("mWorks")));
        state = SemanticFields.with(state, "connections", GregTechMetaState.mask(data.getByte("mConnections") & 63));
        state = SemanticFields.with(state, "connection_flags", SemanticValue.intValue(data.getByte("mConnections") & 192));
        state = SemanticFields.with(state, "strong_redstone", GregTechMetaState.mask(data.getByte("mStrongRedstone") & 63));
        byte[] redstone = data.hasKey("mRedstoneSided") ? data.getByteArray("mRedstoneSided") : new byte[6];
        if (redstone.length != 6) return gap(state, "GT框架来源红石数组不是六侧");
        SemanticValue outputs = SemanticValue.properties();
        for (int i = 0; i < 6; i++) outputs = SemanticFields.with(outputs, GregTechMetaState.SIDES.get(i), SemanticValue.intValue(redstone[i]));
        return GregTechCoverContent.captureState(SemanticFields.with(state, "redstone_outputs", outputs), data, captured, covers);
    }
    @Override public SemanticValue observe(int metadata, NBTTagCompound data) {
        try { return extras(GregTechFrameSemantics.CONTRACT, decode(GregTechFrameSemantics.CONTRACT, metadata), data, true, 0, 0, 0); }
        catch (IOException invalid) { return gap(SemanticValue.properties(), invalid.getMessage()); }
    }
    public String machineName(TileEntity tile) throws IOException {
        Abi abi = table.abi;
        if (tile == null || abi == null || !table.problem.isEmpty() || tile.getClass() != abi.baseType) return null;
        Object frame = abi.call(abi.meta, tile);
        if (frame == null || frame.getClass() != abi.frameType) return null;
        int id = ((Number) abi.call(abi.id, tile)).intValue();
        Binding binding = table.ids.get(id);
        if (binding == null) return null;
        validate(binding);
        return id == binding.id && binding.machine.equals(abi.call(abi.name, frame))
            && abi.call(abi.material, frame) == binding.material ? binding.machine : null;
    }
    public RecordRef capture(ForgeCaptureSource.Cell cell, ContentAssembler assembler) throws IOException {
        SemanticValue state = extras(cell.identity, decode(cell.identity, cell.metadata), cell.nbt == null ? null : NbtSnapshot.decode(cell.nbt), true, cell.x, cell.y, cell.z);
        if (state == null) state = gap(SemanticValue.properties(), table.problem.isEmpty() ? "GT框架来源metadata没有命名材料绑定" : table.problem);
        if (SemanticFields.flag(state, "block_entity") && !Objects.equals(cell.machineName, SemanticFields.text(state, "machine")))
            state = gap(state, "GT框架捕获时实际MTE名称与材料不符");
        VanillaCaptureAdapter.remaining(cell, assembler, cell.nbt);
        return assembler.content(GregTechFrameSemantics.CONTRACT, state);
    }
    @Override public Interpretation observe(ForgeBlockContent content, String host, int metadata, TileEntity tile, Interpretation target) throws IOException {
        if (!GregTechFrameSemantics.CONTRACT.equals(host)) return null;
        SemanticValue state = decode(host, metadata);
        if (state == null) state = gap(SemanticValue.properties(), "GT框架现场metadata无命名绑定");
        else if (SemanticFields.flag(state, "block_entity")) {
            if (!Objects.equals(machineName(tile), SemanticFields.text(state, "machine"))) state = gap(state, "GT框架现场TE、材料与原型不一致");
            else { NBTTagCompound data = new NBTTagCompound(); tile.writeToNBT(data); state = extras(host, state, data, true, 0, 0, 0); }
        } else if (tile != null) state = gap(state, "GT普通框架现场出现未声明TE");
        return semantics.interpret(new ContentRecord(new RecordRef(ContentRecord.ENTRY, 0), GregTechFrameSemantics.CONTRACT, state));
    }
    @Override public String installationProblem(Interpretation target, int metadata, boolean provider) {
        String problem = problem(target.state);
        return !problem.isEmpty() ? problem : metadata != encode(target.state) || provider != target.tileEntity ? "GT框架原生承载与目标不符" : "";
    }
    @Override public long maximumRestoreWorkspaceBytes() { return GregTechCoverContent.REPLACEMENT_WORKSPACE_BYTES; }
    @Override public void checkRemoval(ForgeBlockContent.RestoreContext context) throws IOException {
        GregTechCoverContent.checkReplacementRemoval(context, covers);
    }
    @Override public Object beforeRestore(ForgeBlockContent.RestoreContext context) throws IOException {
        if (!context.target.tileEntity) return null;
        if (context.targetMetadata != encode(context.target.state)) throw gap("框架完整替换目标metadata不符");
        return GregTechCoverContent.prepareReplacement(this, context, binding(context.target.state).prototype, covers);
    }
    @Override public void afterRestore(ForgeBlockContent.RestoreContext context, Object token) throws IOException {
        if (token == null) return;
        Binding expected = binding(context.target.state);
        if (context.targetMetadata != encode(context.target.state) || !expected.machine.equals(machineName(context.replacement)))
            throw gap("框架完整替换写后固定原型不符");
        GregTechCoverContent.afterReplacement(this, context, expected.prototype, covers, token);
    }
    /** 完整替换沿新Host双接收者钩子裁决；同TE配置与生存附件仍沿原入口。 */
    @Override public void writeTag(ForgeBlockContent content, Interpretation target, NBTTagCompound tag, SpatialTransform transform, long x, long y, long z) throws IOException {
        write(target.state, tag, true);
    }
    @Override public void clearProjected(NBTTagCompound tag, Interpretation target) {
        for (String key : new String[] {"mID", "mColor", "mWorks", "mConnections", "mStrongRedstone", "mRedstoneSided", "Inventory"}) tag.removeTag(key);
        if (SemanticFields.get(target.state, "covers") != null) tag.removeTag("gt.covers");
    }
    /** 同一现场TE的配置；正式UI替换TE不经过此生命周期。 */
    @Override public boolean configure(TileEntity tile, NBTTagCompound fresh, SemanticValue state, int metadata) throws IOException {
        if (tile == null || table.abi == null || tile.getClass() != table.abi.baseType || metadata != encode(state)) throw gap("GT框架configure载体与目标不符");
        GregTechCoverContent.prepareRestore(this, tile, binding(state).prototype, state, metadata, covers);
        write(state, fresh, true); return true;
    }
    @Override public Object prepareConfiguration(TileEntity tile, SemanticValue state, int metadata) throws IOException {
        if (metadata != encode(state)) throw gap("GT框架恢复前metadata不符");
        return GregTechCoverContent.prepareRestore(this, tile, binding(state).prototype, state, metadata, covers);
    }
    @Override public void afterConfiguration(TileEntity tile, SemanticValue state, int metadata, Object token) throws IOException {
        if (token == null) return;
        if (!(token instanceof GregTechCoverContent.RestoreToken)) throw gap("GT框架恢复token类型不符");
        Binding expected = binding(state);
        if (metadata != encode(state) || !expected.machine.equals(machineName(tile))) throw gap("GT框架读取后固定原型不符");
        GregTechCoverContent.afterRestore(this, tile, expected.prototype, state, metadata, covers, (GregTechCoverContent.RestoreToken) token);
    }
    private void write(SemanticValue state, NBTTagCompound tag, boolean attachments) throws IOException {
        Binding binding = binding(state);
        if (!SemanticFields.flag(state, "block_entity")) throw gap("GT普通框架不写入TE资料");
        tag.setString("id", "BaseMetaPipeEntity"); tag.setInteger("mID", binding.id);
        tag.setByte("mColor", (byte) (SemanticFields.integer(state, "color", -1) + 1));
        tag.setBoolean("mWorks", !SemanticFields.flag(state, "work_allowed"));
        tag.setByte("mConnections", (byte) (GregTechMetaState.bits(SemanticFields.get(state, "connections")) | SemanticFields.integer(state, "connection_flags", 0)));
        tag.setByte("mStrongRedstone", (byte) GregTechMetaState.bits(SemanticFields.get(state, "strong_redstone")));
        byte[] outputs = new byte[6];
        for (int i = 0; i < 6; i++) outputs[i] = (byte) SemanticFields.integer(SemanticFields.get(state, "redstone_outputs"), GregTechMetaState.SIDES.get(i), 0);
        tag.setByteArray("mRedstoneSided", outputs); tag.setTag("Inventory", new NBTTagList());
        if (attachments) {
            NBTTagList restored = GregTechCoverContent.encodeForRestore(state, covers);
            if (restored != null) tag.setTag("gt.covers", restored);
        }
    }
    public void configureNative(TileEntity base, SemanticValue state) throws IOException {
        Binding binding = binding(state);
        if (!binding.machine.equals(machineName(base))) throw gap("GT框架配置前原型不符");
        Abi abi = table.abi; Object frame = abi.call(abi.meta, base);
        abi.call(abi.color, base, (byte) SemanticFields.integer(state, "color", -1));
        abi.call(SemanticFields.flag(state, "work_allowed") ? abi.enable : abi.disable, base);
        byte connections = (byte) (GregTechMetaState.bits(SemanticFields.get(state, "connections")) | SemanticFields.integer(state, "connection_flags", 0));
        abi.setByte(abi.baseConnections, base, connections); abi.setByte(abi.frameConnections, frame, connections);
        abi.call(abi.strong, base, (byte) GregTechMetaState.bits(SemanticFields.get(state, "strong_redstone")));
        for (int side = 0; side < 6; side++) abi.call(abi.redstone, base, ForgeDirection.getOrientation(side),
            (byte) SemanticFields.integer(SemanticFields.get(state, "redstone_outputs"), GregTechMetaState.SIDES.get(side), 0));
        base.markDirty();
    }
    public ItemStack stack(Binding binding) throws IOException {
        validate(binding);
        ItemStack stack = new ItemStack(table.item, 1, binding.slot);
        // Minecraft方法走编译期虚调用，由reobf处理生产映射；物品精确类型仍由固定绑定核对。
        if (table.item.getMetadata(stack.getItemDamage()) != binding.slot || stack.hasTagCompound())
            throw gap("GT框架成品材料编码不符");
        return stack;
    }
    /** 调用prepare已核准且固定的方法；回调前继续核注册、物品与材料，不重新发现反射成员。 */
    public boolean placeNative(Binding binding, ItemStack stack, EntityPlayer actor, World world, int[] p) throws IOException {
        validate(binding);
        if (stack == null || stack.getItem() != table.item || stack.getItemDamage() != binding.slot || stack.stackSize != 1 || stack.hasTagCompound())
            throw gap("GT框架原生放置成品与固定材料不符");
        return (Boolean) table.abi.call(table.abi.place, table.item, stack, actor, world, p[0], p[1], p[2], 6, .5F, .5F, .5F, binding.slot);
    }
    public TileEntity spawnNative(Binding binding, World world, EntityPlayer actor, int[] p) throws IOException {
        validate(binding);
        if (world.getBlock(p[0], p[1], p[2]) != table.block || world.getBlockMetadata(p[0], p[1], p[2]) != binding.slot)
            throw gap("GT框架初始化前主体材料不符");
        Object base = table.abi.call(table.abi.spawn, table.block, world, actor, p[0], p[1], p[2]);
        if (!(base instanceof TileEntity) || base.getClass() != table.abi.baseType) throw gap("GT框架原生初始化返回错误TE类型");
        return (TileEntity) base;
    }
    @Override public club.heiqi.qz_architect.core.construction.ConstructionData.Capability construction(
        club.heiqi.qz_architect.core.construction.ConstructionData.Capability delegate, ForgeBlockContent content) {
        return new GregTechFrameConstruction((ConstructionCapability) delegate, content);
    }
    @Override public boolean customInstallation(club.heiqi.qz_architect.core.construction.ConstructionStatus.Mode mode) {
        return mode == club.heiqi.qz_architect.core.construction.ConstructionStatus.Mode.SURVIVAL;
    }
    /** 创造只配置已经观察完整的同材料同TE载体；普通frame升级不由此授权。 */
    @Override public boolean canConfigure(club.heiqi.qz_architect.core.construction.ConstructionData.Actual before,
        club.heiqi.qz_architect.core.construction.ConstructionStatus.Mode mode, ForgeBlockContent content) {
        if (mode != club.heiqi.qz_architect.core.construction.ConstructionStatus.Mode.CREATIVE || before == null
            || !before.tileEntity || !before.problem.isEmpty() || !GregTechFrameSemantics.CONTRACT.equals(before.identity)
            || before.target == null || before.target.interpretation == null || !before.target.interpretation.tileEntity) return false;
        try {
            Binding current = binding(before.state), wanted = binding(before.target.interpretation.state);
            return current == wanted && before.sourceToken == encode(before.state) && before.sourceToken == encode(before.target.interpretation.state);
        } catch (IOException invalid) { return false; }
    }
    @Override public ConstructionCapability.Outcome install(WorldServer world, int[] p, ConstructionCapability.Action action,
        ForgeBlockContent content, java.util.UUID actor, java.util.function.BooleanSupplier live) throws IOException {
        return GregTechFrameConstruction.execute(this, world, p, action, content, actor, live);
    }
    public static final class Binding {
        public final int slot, id;
        public final String name, machine, itemName;
        private final Materials material;
        private final Object prototype;
        private final IIconContainer icon;
        private final short[] rgba;
        private Binding(int slot, int id, String name, String machine, Materials material, Object prototype, String itemName, IIconContainer icon, short[] rgba) {
            this.slot = slot; this.id = id; this.name = name; this.machine = machine; this.material = material;
            this.prototype = prototype; this.itemName = itemName; this.icon = icon; this.rgba = rgba.clone();
        }
        public IIconContainer icon() { return icon; }
        public short[] rgba() { return rgba.clone(); }
    }
    private static final class Table {
        final Block block; final Item item; final Abi abi; final Object[] prototypes; final Materials[] materials;
        final Map<String, Binding> names; final Map<Integer, Binding> slots, ids; final String problem;
        Table(Block block, Item item, Abi abi, Object[] prototypes, Materials[] materials, Map<String, Binding> names, Map<Integer, Binding> slots, String problem) {
            this.block = block; this.item = item; this.abi = abi; this.prototypes = prototypes; this.materials = materials;
            this.names = Collections.unmodifiableMap(new LinkedHashMap<>(names)); this.slots = Collections.unmodifiableMap(new LinkedHashMap<>(slots)); this.problem = problem;
            Map<Integer, Binding> byId = new LinkedHashMap<>();
            for (Binding binding : this.names.values()) byId.put(binding.id, binding);
            this.ids = Collections.unmodifiableMap(byId);
        }
    }
    private static Object registry(Field field) throws IOException {
        try { return field.get(null); } catch (IllegalAccessException inaccessible) { throw new IOException("GT框架固定注册表不可读", inaccessible); }
    }
    /** 所有GT类均opaque；javac不解析其UI/AE继承树，精确ABI在发布时一次核对并缓存。 */
    private static final class Abi {
        static final String ROOT = "gregtech.api.metatileentity.", FRAME = ROOT + "implementations.MTEFrame", BASE = ROOT + "BaseMetaPipeEntity";
        final Class<?> frameType, baseType, blockType, itemType;
        final Method name, material, base, meta, id, stack, place, spawn, color, enable, disable, strong, redstone;
        final Field registry, materials, baseConnections, frameConnections;
        Abi(ClassLoader loader) throws ReflectiveOperationException, IOException {
            frameType = Class.forName(FRAME, false, loader); baseType = Class.forName(BASE, false, loader);
            blockType = Class.forName("gregtech.common.blocks.BlockFrameBox", false, loader);
            itemType = Class.forName("gregtech.common.blocks.ItemFrames", false, loader);
            Class<?> api = Class.forName("gregtech.api.GregTechAPI", false, loader);
            registry = field(api, "METATILEENTITIES", api.getName()); materials = field(api, "sGeneratedMaterials", api.getName());
            name = method(frameType, "getMetaName", ROOT + "CommonMetaTileEntity");
            material = method(frameType, "getMaterial", FRAME); base = method(frameType, "getBaseMetaTileEntity", ROOT + "MetaPipeEntity");
            meta = method(baseType, "getMetaTileEntity", BASE); id = method(baseType, "getMetaTileID", BASE);
            stack = method(blockType, "getStackForm", blockType.getName(), int.class, int.class);
            place = method(itemType, "placeBlockAt", ItemBlock.class.getName(), ItemStack.class, EntityPlayer.class, World.class,
                int.class, int.class, int.class, int.class, float.class, float.class, float.class, int.class);
            spawn = method(blockType, "spawnFrameEntity", blockType.getName(), World.class, EntityPlayer.class, int.class, int.class, int.class);
            color = method(baseType, "setColorization", BASE, byte.class);
            enable = method(baseType, "enableWorking", BASE); disable = method(baseType, "disableWorking", BASE);
            strong = method(baseType, "setStrongRedstone", ROOT + "CoverableTileEntity", byte.class);
            redstone = method(baseType, "setOutputRedstoneSignal", ROOT + "CoverableTileEntity", ForgeDirection.class, byte.class);
            baseConnections = field(baseType, "mConnections", BASE); frameConnections = field(frameType, "mConnections", ROOT + "MetaPipeEntity");
            if (name.getReturnType() != String.class || material.getReturnType() != Materials.class || id.getReturnType() != int.class
                || !base.getReturnType().getName().equals("gregtech.api.interfaces.tileentity.IGregTechTileEntity")
                || !meta.getReturnType().getName().equals("gregtech.api.interfaces.metatileentity.IMetaTileEntity")
                || stack.getReturnType() != ItemStack.class || place.getReturnType() != boolean.class
                || spawn.getReturnType() != baseType || color.getReturnType() != byte.class || enable.getReturnType() != void.class
                || disable.getReturnType() != void.class || strong.getReturnType() != void.class || redstone.getReturnType() != void.class
                || baseConnections.getType() != byte.class || frameConnections.getType() != byte.class
                || !registry.getType().isArray() || !registry.getType().getComponentType().getName().equals("gregtech.api.interfaces.metatileentity.IMetaTileEntity")
                || materials.getType() != Materials[].class
                || field(blockType, "MATERIAL_MASK", blockType.getName()).getInt(null) != MATERIAL_MASK
                || field(blockType, "MTE_BIT", blockType.getName()).getInt(null) != MTE_BIT) throw gap("GT框架ABI返回型或原生编码不符");
        }
        private static Method method(Class<?> type, String name, String owner, Class<?>... arguments) throws ReflectiveOperationException, IOException {
            Method method = type.getMethod(name, arguments);
            if (!method.getDeclaringClass().getName().equals(owner)) throw gap("GT框架方法声明者不符：" + name);
            return method;
        }
        private static Field field(Class<?> type, String name, String owner) throws ReflectiveOperationException, IOException {
            Field field = type.getField(name);
            if (!field.getDeclaringClass().getName().equals(owner)) throw gap("GT框架字段声明者不符：" + name);
            return field;
        }
        Object call(Method method, Object target, Object... arguments) throws IOException {
            try { return method.invoke(target, arguments); }
            catch (InvocationTargetException failure) { throw new IOException("GT框架原生调用失败：" + method.getName(), ForgeGregTechMachines.cause(failure)); }
            catch (ReflectiveOperationException | IllegalArgumentException failure) { throw new IOException("GT框架固定ABI不可调用：" + method.getName(), failure); }
        }
        void setByte(Field field, Object target, byte value) throws IOException {
            try { field.setByte(target, value); } catch (IllegalAccessException | IllegalArgumentException failure) { throw new IOException("GT框架固定连接字段不可写", failure); }
        }
    }
    private static SemanticValue gap(SemanticValue state, String reason) { return SemanticFields.with(state, "semantic_gap", SemanticValue.text(reason)); }
    private static ForgeBlockContent.HostEncodingGap gap(String reason) { return new ForgeBlockContent.HostEncodingGap(reason); }
}
