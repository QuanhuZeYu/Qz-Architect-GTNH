package club.heiqi.qz_architect.building.multipart;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.function.BooleanSupplier;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.WorldServer;

import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.ModContainer;

import club.heiqi.qz_architect.building.material.BuildingPlacement;
import club.heiqi.qz_architect.building.multipart.MultipartState.Part;
import club.heiqi.qz_architect.core.construction.ConstructionCapability.Action;
import club.heiqi.qz_architect.core.construction.ConstructionCapability.Disposition;
import club.heiqi.qz_architect.core.construction.ConstructionCapability.Outcome;
import club.heiqi.qz_architect.core.construction.ConstructionData;
import club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation;
import club.heiqi.qz_architect.core.construction.ConstructionData.Material;
import club.heiqi.qz_architect.core.content.ContentRecord;
import club.heiqi.qz_architect.core.content.ContentRegistry;
import club.heiqi.qz_architect.core.content.ContentSemantics;
import club.heiqi.qz_architect.core.content.RecordRef;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent.HostEncodingGap;
import club.heiqi.qz_architect.platform.forge.content.ForgeSourceInput;
import club.heiqi.qz_architect.platform.forge.content.NbtSnapshot;
import club.heiqi.qz_architect.platform.forge.content.VanillaCaptureAdapter;

/** 原生载体由首件部件生成，不能按普通 Tile 先放空壳。 */
public final class MultipartBlocks implements ForgeBlockContent.Adapter {
    private static final String ID = MultipartSemantics.CONTRACT;
    private static final String PROVIDER = MultipartSemantics.PROVIDER;
    private static final List<String> VERSIONS = Arrays.asList(
        "1.4.8", "1.5.0", "1.5.1", "1.6.2", "1.6.8", "1.7.1", "1.7.2",
        "1.7.7", "1.7.10", "1.7.12", "1.7.15", "1.7.16", "1.7.18");
    private static final String BLOCK = "codechicken.multipart.BlockMultipart";
    private static volatile MultipartNative nativeApi;
    private final ForgeSourceInput input;
    private final MultipartNative api;

    private MultipartBlocks(ForgeSourceInput input, MultipartNative api) {
        this.input = input;
        this.api = api;
    }

    private static boolean supported(String id) {
        ModContainer mod = Loader.instance().getIndexedModList().get(id);
        return mod != null && VERSIONS.contains(mod.getVersion());
    }

    public static Block block() {
        Block value = (Block) Block.blockRegistry.getObject(ID);
        return value != null && ID.equals(Block.blockRegistry.getNameForObject(value))
            && BLOCK.equals(value.getClass().getName()) ? value : null;
    }

    public static ItemStack material(String name) {
        MultipartNative current = nativeApi;
        if (current == null || name == null) return null;
        try {
            return current.material(name);
        } catch (ReflectiveOperationException | LinkageError missing) {
            return null;
        }
    }

    public static synchronized void install() {
        if (block() == null || ForgeSourceInput.extension(ID) != null || ForgeBlockContent.provider(ID) != null) return;
        if (supported("ForgeMultipart") && supported("ForgeMicroblock")) {
            try {
                nativeApi = new MultipartNative();
            } catch (ReflectiveOperationException | LinkageError missing) {
                nativeApi = null;
            }
        }
        ForgeSourceInput.register(ID, PROVIDER, null, new MultipartTags());
        ForgeBlockContent.register(ID, PROVIDER, null, new MultipartBlocks(new ForgeSourceInput(), nativeApi));
    }

    public static void capture(ContentRegistry<VanillaCaptureAdapter.Capability> registry) {
        if (block() == null || registry.provider(ID) != null || !(ForgeSourceInput.extension(ID) instanceof MultipartTags)
            || !PROVIDER.equals(ForgeBlockContent.provider(ID))) return;
        ForgeSourceInput source = new ForgeSourceInput().snapshot();
        registry.register(ID, PROVIDER, null, (cell, assembler) -> {
            SemanticValue state;
            if (!VERSIONS.contains(cell.modVersion) || !BLOCK.equals(cell.implementation)) {
                state = MultipartTags.gap("未知同格载体版本或实现");
            } else if (cell.inventorySlots >= 0 || cell.relations != null || cell.observations != null) {
                state = MultipartTags.gap("同格载体含未支持的库存、关系或观测");
            } else {
                state = source.observeContent(ID, cell.metadata, cell.nbt == null ? null : NbtSnapshot.decode(cell.nbt));
            }
            VanillaCaptureAdapter.remaining(cell, assembler, cell.nbt);
            return assembler.content(ID, state);
        });
    }

    @Override
    public ForgeBlockContent.Adapter snapshot(String identity, ContentSemantics semantics, ForgeSourceInput source) {
        return new MultipartBlocks(source, api);
    }

    @Override
    public SemanticValue observe(int metadata, NBTTagCompound tag) {
        try {
            return input.observeContent(ID, metadata, tag);
        } catch (IOException failure) {
            throw new IllegalArgumentException("同格部件映射失败", failure);
        }
    }

    @Override
    public Interpretation observe(ForgeBlockContent content, String identity, int metadata, TileEntity tile,
        Interpretation target) throws IOException {
        SemanticValue value = input.observeContent(ID, metadata, api == null ? null : api.read(tile));
        ContentRecord record = new ContentRecord(new RecordRef(ContentRecord.ENTRY, 0), ID, value);
        return content.semantics().interpret(record, SpatialTransform.identity(1, 1, 1));
    }

    @Override
    public int encode(SemanticValue state) {
        return MultipartState.decode(state) == null ? -1 : 0;
    }

    @Override
    public String problem(SemanticValue value) {
        MultipartState state = MultipartState.decode(value);
        if (state == null) {
            String reason = SemanticFields.text(value, "semantic_gap");
            return reason == null ? "同格微方块组合无法编码" : reason;
        }
        if (api == null || block() == null) return "缺少兼容的 ForgeMultipart / ForgeMicroblock 原生接口";
        try {
            for (Part part : state.parts) {
                if (api.material(part.material) == null) return "缺少原生微方块材料：" + part.material;
            }
        } catch (ReflectiveOperationException | LinkageError missing) {
            return "无法查询原生微方块材料";
        }
        return "";
    }

    @Override
    public List<Material> materials(Interpretation value) throws IOException {
        String reason = problem(value.state);
        if (!reason.isEmpty()) throw new HostEncodingGap(reason);
        List<Material> items = new ArrayList<>();
        try {
            for (Part part : MultipartState.decode(value.state).parts) items.addAll(api.products(part));
        } catch (ReflectiveOperationException | LinkageError missing) {
            throw new HostEncodingGap("无法取得原生微方块成品");
        }
        return items;
    }

    @Override
    public ConstructionData.Capability construction(ConstructionData.Capability delegate, ForgeBlockContent content) {
        return BuildingPlacement.wrap(delegate, content);
    }

    @Override
    public long maximumRestoreWorkspaceBytes() {
        return maximumStateBytes();
    }

    @Override
    public void writeTag(ForgeBlockContent content, Interpretation value, NBTTagCompound tag,
        SpatialTransform transform, long x, long y, long z) throws IOException {
        MultipartState state = MultipartState.decode(value.state);
        if (state == null) throw new HostEncodingGap("同格部件正式状态不完整");
        if (!tag.func_150296_c().isEmpty() && MultipartState.decode(MultipartTags.read(tag)) == null) {
            throw new HostEncodingGap("同格载体的来源含非微方块数据");
        }
        MultipartTags.write(tag, state);
    }

    @Override
    public ForgeBlockContent.RestoreFactory restoreFactory() {
        return this::restore;
    }

    private TileEntity restore(ForgeBlockContent.RestoreTarget target, Block desired, int metadata,
        NBTTagCompound tag) throws IOException {
        if (!ID.equals(target.semanticIdentity) || desired != block() || metadata != 0
            || !target.state.equals(MultipartTags.read(tag))) {
            throw new HostEncodingGap("同格恢复资料与正式状态不符");
        }
        String reason = problem(target.state);
        if (!reason.isEmpty()) throw new HostEncodingGap(reason);
        try {
            TileEntity result = api.restore(tag);
            if (!target.state.equals(MultipartTags.read(api.read(result)))) {
                throw new HostEncodingGap("原生工厂未完整恢复同格部件");
            }
            return result;
        } catch (ReflectiveOperationException | LinkageError failure) {
            throw new HostEncodingGap("无法构造原生同格载体：" + failure);
        }
    }

    @Override
    public void afterRestore(ForgeBlockContent.RestoreContext context, Object token) throws IOException {
        if (!context.target.state.equals(MultipartTags.read(api.read(context.replacement)))) {
            throw new IOException("同格载体挂载后部件与目标不符");
        }
        // 普通方块更新不携带原生部件描述，两个阶段都可能独立成为最后一次成功写入。
        try {
            api.publish(context.replacement);
        } catch (ReflectiveOperationException | LinkageError failure) {
            throw new IOException("同格部件挂载后同步失败", failure);
        }
    }

    @Override
    public void checkRemoval(ForgeBlockContent.RestoreContext context) throws IOException {
        if (api == null || context.previousMetadata != 0) {
            throw new HostEncodingGap("无法核实原有同格部件，保留现场");
        }
        SemanticValue previous = MultipartTags.read(api.read(context.previous));
        String reason = problem(previous);
        if (!reason.isEmpty()) throw new HostEncodingGap("保留原有同格部件：" + reason);
    }

    @Override
    public boolean customInstallation() {
        return true;
    }

    private static Outcome stop(boolean applied, List<Material> used, String reason) {
        return new Outcome(applied ? Disposition.APPLIED : Disposition.UNCHANGED, false, used,
            Collections.emptyList(), reason);
    }

    @Override
    public Outcome install(WorldServer world, int[] p, Action action, ForgeBlockContent content, UUID actor,
        BooleanSupplier live) throws IOException {
        List<Material> used = new ArrayList<>();
        String problem = problem(action.state);
        if (!problem.isEmpty()) return stop(false, used, problem);
        if (action.placements.size() != 1) return stop(false, used, "同格装配仅接受单格安装");
        MultipartState state = MultipartState.decode(action.state);
        List<Object> prepared = new ArrayList<>();
        boolean billed = !action.materials.isEmpty();
        int[] offsets = new int[state.parts.size()];
        int installed = 0;
        boolean writing = false;
        try {
            Object point = api.position(p);
            int index = 0;
            for (Part part : state.parts) {
                prepared.add(api.prepare(part));
                if (!billed) continue;
                for (Material product : api.products(part)) {
                    if (index >= action.materials.size()) return stop(false, used, "微方块预扣不足");
                    Material held = action.materials.get(index++);
                    if (!held.identity.equals(product.identity) || held.damage != product.damage
                        || held.count != product.count || !java.util.Arrays.equals(held.data(), product.data())) {
                        return stop(false, used, "微方块成品与预扣不符");
                    }
                }
                offsets[prepared.size() - 1] = index;
            }
            if (index != action.materials.size()) return stop(false, used, "微方块预扣数量不符");
            TileEntity previous = null;
            for (int i = 0; i < prepared.size(); i++) {
                Object part = prepared.get(i);
                if (!live.getAsBoolean() || world.getBlock(p[0], p[1], p[2]) != (i == 0 ? Blocks.air : block())
                    || world.getTileEntity(p[0], p[1], p[2]) != previous) {
                    return stop(installed > 0, used, "同格装配要求空格起装且主体与授权保持有效");
                }
                if (!api.canPlace(world, point, part) || !live.getAsBoolean()) {
                    return stop(installed > 0, used, "原生部件碰撞、槽位或施工资格检查未通过");
                }
                writing = true;
                Object result = api.place(world, point, part);
                previous = world.getTileEntity(p[0], p[1], p[2]);
                SemanticValue expected = new MultipartState(state.parts.subList(0, i + 1)).value();
                if (previous != result || world.getBlock(p[0], p[1], p[2]) != block()
                    || world.getBlockMetadata(p[0], p[1], p[2]) != 0
                    || !expected.equals(input.observeContent(ID, 0, api.read(previous)))) {
                    return new Outcome(Disposition.UNKNOWN, false, Collections.emptyList(), Collections.emptyList(),
                        "原生同格装配后无法核实部件及用量");
                }
                installed++;
                if (billed) used.addAll(action.materials.subList(used.size(), offsets[i]));
                writing = false;
            }
            return new Outcome(Disposition.APPLIED, true, used,
                Collections.emptyList(), "");
        } catch (ReflectiveOperationException | IOException | RuntimeException | LinkageError failure) {
            if (writing) {
                return new Outcome(Disposition.UNKNOWN, false, Collections.emptyList(), Collections.emptyList(),
                    "同格装配写入或回读异常，用量未知", failure);
            }
            return stop(installed > 0, used, "同格部件准备或准入失败：" + failure.getMessage());
        }
    }
}
