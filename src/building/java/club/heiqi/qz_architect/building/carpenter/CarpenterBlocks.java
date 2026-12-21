package club.heiqi.qz_architect.building.carpenter;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import net.minecraft.block.Block;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;

import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.ModContainer;

import club.heiqi.qz_architect.building.material.BuildingPlacement;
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
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent.RestoreContext;
import club.heiqi.qz_architect.platform.forge.content.ForgeSourceInput;
import club.heiqi.qz_architect.platform.forge.content.NbtSnapshot;
import club.heiqi.qz_architect.platform.forge.content.VanillaCaptureAdapter;

/** 木匠方块、坡、楼梯以实体形状为准，世界 metadata 可以被主体覆盖物改写。 */
public final class CarpenterBlocks implements ForgeBlockContent.Adapter {
    private static final List<String> VERSIONS = Arrays.asList(
        "3.5.3-GTNH", "3.5.5-GTNH", "3.6.2-GTNH", "3.6.3-GTNH", "3.6.4-GTNH",
        "3.7.0-GTNH", "3.7.2-GTNH", "3.7.3-GTNH");
    private static final String[] TYPES = {
        CarpenterSemantics.BLOCK, CarpenterSemantics.SLOPE, CarpenterSemantics.STAIRS };
    private final String identity;
    private final CarpenterNative api;
    private final ForgeSourceInput input;

    private CarpenterBlocks(String identity, CarpenterNative api, ForgeSourceInput input) {
        this.identity = identity;
        this.api = api;
        this.input = input;
    }

    public static synchronized void install() {
        CarpenterNative api = null;
        for (String type : TYPES) {
            if (block(type) == null || ForgeSourceInput.extension(type) != null
                || ForgeBlockContent.provider(type) != null) {
                continue;
            }
            if (api == null) {
                try {
                    api = new CarpenterNative();
                } catch (ReflectiveOperationException | LinkageError missing) {
                    // 同版本的接口缺失时不发布可施工能力，由捕获入口报告缺口。
                    return;
                }
            }
            ForgeSourceInput.register(type, CarpenterSemantics.PROVIDER, null, new Source());
            ForgeBlockContent.register(type, CarpenterSemantics.PROVIDER, null,
                new CarpenterBlocks(type, api, new ForgeSourceInput()));
        }
    }

    public static void capture(ContentRegistry<VanillaCaptureAdapter.Capability> registry) {
        ForgeSourceInput source = new ForgeSourceInput().snapshot();
        for (String type : TYPES) {
            Block block = material(type);
            if (block == null || registry.provider(type) != null) {
                continue;
            }
            boolean supported = block(type) != null && ForgeSourceInput.extension(type) instanceof Source
                && CarpenterSemantics.PROVIDER.equals(ForgeBlockContent.provider(type));
            if (!supported && (ForgeSourceInput.extension(type) != null || ForgeBlockContent.provider(type) != null)) {
                continue;
            }
            String implementation = block.getClass().getName();
            registry.register(type, CarpenterSemantics.PROVIDER, null, (cell, assembler) -> {
                SemanticValue state;
                if (!supported || !VERSIONS.contains(cell.modVersion) || !implementation.equals(cell.implementation)) {
                    state = Source.gap("木匠方块缺少受支持的原生实现");
                } else if (cell.inventorySlots >= 0 || cell.relations != null || cell.observations != null) {
                    state = Source.gap("木匠方块含未知库存、关系或观测");
                } else {
                    NBTTagCompound data = cell.nbt == null ? null : NbtSnapshot.decode(cell.nbt);
                    state = source.observeContent(type, cell.metadata, data);
                }
                return assembler.content(type, state);
            });
        }
    }

    public static Block material(String name) {
        if (name == null || "minecraft:air".equals(name)) {
            return null;
        }
        Block block = (Block) Block.blockRegistry.getObject(name);
        return block != null && name.equals(Block.blockRegistry.getNameForObject(block)) ? block : null;
    }

    public static Block block(String identity) {
        ModContainer mod = Loader.instance().getIndexedModList().get("CarpentersBlocks");
        if (mod == null || !VERSIONS.contains(mod.getVersion())) {
            return null;
        }
        for (String type : TYPES) {
            if (type.equals(identity)) {
                Block block = material(type);
                String expected = "com.carpentersblocks.block.Block" + type.substring("CarpentersBlocks:block".length());
                return block != null && expected.equals(block.getClass().getName()) ? block : null;
            }
        }
        return null;
    }

    private static final class Source implements ForgeSourceInput.SourceAdapter {
        @Override
        public boolean requiresSource() {
            return false;
        }

        @Override
        public SemanticValue decode(String identity, int metadata) {
            return metadata >= 0 && metadata <= 15 ? SemanticValue.properties() : gap("木匠方块元数据越界");
        }

        @Override
        public SemanticValue extras(String contract, SemanticValue state, NBTTagCompound data, boolean captured,
            long x, long y, long z) {
            String problem = SemanticFields.text(state, "semantic_gap");
            if (problem != null) {
                return gap(problem);
            }
            try {
                return CarpenterTags.read(contract, data).value();
            } catch (HostEncodingGap missing) {
                return gap(missing.getMessage());
            }
        }

        private static SemanticValue gap(String reason) {
            return SemanticValue.properties(
                SemanticValue.property(ForgeSourceInput.COMPLETE, SemanticValue.bool(true)),
                SemanticValue.property("semantic_gap", SemanticValue.text(reason)));
        }
    }

    @Override
    public ForgeBlockContent.Adapter snapshot(String identity, ContentSemantics semantics, ForgeSourceInput source) {
        return new CarpenterBlocks(identity, api, source);
    }

    @Override
    public SemanticValue observe(int metadata, NBTTagCompound data) {
        try {
            return input.observeContent(identity, metadata, data);
        } catch (IOException failure) {
            throw new IllegalArgumentException("木匠方块现场映射失败：" + identity, failure);
        }
    }

    @Override
    public Interpretation observe(ForgeBlockContent content, String hostIdentity, int metadata, TileEntity tile,
        Interpretation target) throws IOException {
        NBTTagCompound data = null;
        if (CarpenterTags.nativeTile(tile)) {
            data = new NBTTagCompound();
            tile.writeToNBT(data);
        }
        SemanticValue value = input.observeContent(identity, metadata, data);
        ContentRecord record = new ContentRecord(new RecordRef(ContentRecord.ENTRY, 0), identity, value);
        return content.semantics().interpret(record, SpatialTransform.identity(1, 1, 1));
    }

    @Override
    public int encode(SemanticValue value) {
        CarpenterState state = CarpenterState.decode(identity, value);
        if (state == null || !state.problem().isEmpty()) {
            return -1;
        }
        CarpenterState.Part body = state.cover(CarpenterState.BODY);
        return body == null ? state.mainMeta() : body.meta;
    }

    private CarpenterState decode(SemanticValue value) throws HostEncodingGap {
        CarpenterState state = CarpenterState.decode(identity, value);
        if (state == null) {
            throw new HostEncodingGap("木匠方块状态或变换无法表达");
        }
        String problem = state.problem();
        if (!problem.isEmpty()) {
            throw new HostEncodingGap(problem);
        }
        return state;
    }

    private CarpenterState require(SemanticValue value) throws IOException {
        CarpenterState state = decode(value);
        CarpenterMaterials.products(api, state);
        return state;
    }

    @Override
    public String problem(SemanticValue state) {
        try {
            require(state);
            return "";
        } catch (HostEncodingGap missing) {
            return missing.getMessage();
        } catch (IOException failure) {
            throw new IllegalStateException("木匠方块成品校验失败：" + identity, failure);
        }
    }

    @Override
    public List<Material> materials(Interpretation value) throws IOException {
        return CarpenterMaterials.products(api, decode(value.state));
    }

    @Override
    public ConstructionData.Capability construction(ConstructionData.Capability delegate, ForgeBlockContent content) {
        return BuildingPlacement.wrap(delegate, content);
    }

    @Override
    public void writeTag(ForgeBlockContent content, Interpretation value, NBTTagCompound tag,
        SpatialTransform transform, long x, long y, long z) throws IOException {
        CarpenterTags.write(tag, require(value.state));
    }

    @Override
    public void checkRemoval(RestoreContext context) throws IOException {
        api.authorize(context.previous, context.actor);
    }

    @Override
    public Object beforeRestore(RestoreContext context) throws IOException {
        CarpenterTags.verify(context.replacement, require(context.target.state), "");
        return api.owner(context.world, context.actor);
    }

    @Override
    public void afterRestore(RestoreContext context, Object token) throws IOException {
        api.finish(context.replacement, decode(context.target.state), token);
    }

    @Override
    public long maximumRestoreWorkspaceBytes() {
        return maximumStateBytes();
    }

    @Override
    public boolean configure(TileEntity tile, NBTTagCompound tag, SemanticValue state, int metadata, UUID actor)
        throws IOException {
        if (!CarpenterTags.nativeTile(tile) || metadata != encode(state)) {
            throw new HostEncodingGap("木匠方块配置目标不符");
        }
        if (!tag.getString("cbOwner").isEmpty()) {
            api.authorize(tile, actor);
        }
        CarpenterTags.write(tag, require(state));
        tag.setInteger("x", tile.xCoord);
        tag.setInteger("y", tile.yCoord);
        tag.setInteger("z", tile.zCoord);
        return true;
    }

    @Override
    public Object prepareConfiguration(TileEntity tile, SemanticValue state, int metadata, UUID actor)
        throws IOException {
        return api.owner(tile.getWorldObj(), actor);
    }

    @Override
    public void afterConfiguration(TileEntity tile, SemanticValue state, int metadata, Object token, UUID actor)
        throws IOException {
        api.finish(tile, decode(state), token);
    }
}
