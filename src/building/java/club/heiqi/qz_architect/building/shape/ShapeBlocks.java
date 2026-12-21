package club.heiqi.qz_architect.building.shape;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;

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

/** 两种发光状态是不同的原生方块，并非形状编号或朝向位。 */
public final class ShapeBlocks implements ForgeBlockContent.Adapter {

    private static final List<String> VERSIONS = Arrays.asList(
        "1.9.5", "1.10.1", "1.10.2", "1.11.5", "1.11.6", "1.12.13",
        "1.12.14", "1.12.17", "1.12.18", "1.12.19");
    private static final String BLOCK = "gcewing.architecture.common.block.BlockShape";
    private static final String[] IDENTITIES = { ShapeSemantics.CONTRACT, ShapeSemantics.CONTRACT_SE };
    private final String identity;
    private final ForgeSourceInput input;

    private ShapeBlocks(String identity, ForgeSourceInput input) {
        this.identity = identity;
        this.input = input;
    }

    public static synchronized void install() {
        for (String identity : IDENTITIES) {
            if (block(identity) == null || ForgeSourceInput.extension(identity) != null
                || ForgeBlockContent.provider(identity) != null) {
                continue;
            }
            ForgeSourceInput.register(identity, ShapeSemantics.PROVIDER, null, new Source());
            ForgeBlockContent.register(identity, ShapeSemantics.PROVIDER, null,
                new ShapeBlocks(identity, new ForgeSourceInput()));
        }
    }

    /** 捕获线程只消费本次来源快照和 Cell 事实；完整来源随共同捕获器另存。 */
    public static void capture(ContentRegistry<VanillaCaptureAdapter.Capability> registry) {
        ModContainer mod = Loader.instance().getIndexedModList().get("ArchitectureCraft");
        if (mod == null) {
            return;
        }
        ForgeSourceInput source = new ForgeSourceInput().snapshot();
        for (String identity : IDENTITIES) {
            Block block = material(identity);
            if (block == null || !BLOCK.equals(block.getClass().getName()) || registry.provider(identity) != null) {
                continue;
            }
            boolean supported = VERSIONS.contains(mod.getVersion());
            if (supported && (!(ForgeSourceInput.extension(identity) instanceof Source)
                || !ShapeSemantics.PROVIDER.equals(ForgeBlockContent.provider(identity)))) {
                continue;
            }
            if (!supported && (ForgeSourceInput.extension(identity) != null || ForgeBlockContent.provider(identity) != null)) {
                continue;
            }
            registry.register(identity, ShapeSemantics.PROVIDER, null, (cell, assembler) -> {
                SemanticValue state;
                if (!supported || !VERSIONS.contains(cell.modVersion) || !BLOCK.equals(cell.implementation)) {
                    state = Source.gap("建筑工艺异形块来源版本或实现不受支持");
                } else if (cell.inventorySlots >= 0 || cell.relations != null || cell.observations != null) {
                    state = Source.gap("建筑工艺异形块含未声明的库存、关系或观测");
                } else {
                    NBTTagCompound data = cell.nbt == null ? null : NbtSnapshot.decode(cell.nbt);
                    state = source.observeContent(identity, cell.metadata, data);
                }
                VanillaCaptureAdapter.remaining(cell, assembler, cell.nbt);
                return assembler.content(identity, state);
            });
        }
    }

    public static Block block() {
        return block(ShapeSemantics.CONTRACT);
    }

    public static Block block(String identity) {
        if (!ShapeSemantics.CONTRACT.equals(identity) && !ShapeSemantics.CONTRACT_SE.equals(identity)) {
            return null;
        }
        ModContainer mod = Loader.instance().getIndexedModList().get("ArchitectureCraft");
        if (mod == null || !VERSIONS.contains(mod.getVersion())) {
            return null;
        }
        Block block = material(identity);
        return block != null && BLOCK.equals(block.getClass().getName()) ? block : null;
    }

    public static Block material(String registryName) {
        if (registryName == null || "minecraft:air".equals(registryName)) {
            return null;
        }
        Block block = (Block) Block.blockRegistry.getObject(registryName);
        return block != null && registryName.equals(Block.blockRegistry.getNameForObject(block)) ? block : null;
    }

    private static final class Source implements ForgeSourceInput.SourceAdapter {
        @Override
        public SemanticValue decode(String identity, int metadata) {
            return metadata == 0 ? SemanticValue.properties() : gap("建筑工艺异形块存在未知方块状态：" + metadata);
        }

        @Override
        public SemanticValue extras(String contract, SemanticValue state, NBTTagCompound data, boolean captured,
            long x, long y, long z) {
            if (SemanticFields.get(state, "semantic_gap") != null) {
                return state;
            }
            // 旧来源已经持有命名材质，离线解释无需加载模组或解析当前世界的数字 ID。
            try {
                ShapeState shape = ShapeTags.read(data);
                String problem = shape.problem();
                return problem.isEmpty() ? shape.value() : gap(problem);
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
        return new ShapeBlocks(identity, source);
    }

    @Override
    public SemanticValue observe(int metadata, NBTTagCompound data) {
        try {
            return input.observeContent(identity, metadata, data);
        } catch (IOException failure) {
            throw new IllegalArgumentException("建筑工艺现场映射失败：" + identity, failure);
        }
    }

    @Override
    public Interpretation observe(ForgeBlockContent content, String hostIdentity, int metadata, TileEntity tile,
        Interpretation target) throws IOException {
        NBTTagCompound data = null;
        if (ShapeTags.nativeTile(tile) && !tile.isInvalid()) {
            data = new NBTTagCompound();
            tile.writeToNBT(data);
        }
        SemanticValue state = input.observeContent(identity, metadata, data);
        ContentRecord record = new ContentRecord(new RecordRef(ContentRecord.ENTRY, 0), identity, state);
        return content.semantics().interpret(record, SpatialTransform.identity(1, 1, 1));
    }

    @Override
    public String problem(SemanticValue state) {
        if (SemanticFields.get(state, "local_basis") != null) {
            return "建筑工艺无法表达此形状的镜像或偏移";
        }
        return problem(ShapeState.decode(state));
    }

    private String problem(ShapeState shape) {
        if (shape == null) {
            return "建筑工艺形状或姿态无法编码";
        }
        String problem = shape.problem();
        if (!problem.isEmpty()) {
            return problem;
        }
        Block block = block(identity);
        if (block == null || !block.hasTileEntity(0)) {
            return "缺少受支持的建筑工艺异形块：" + identity;
        }
        return ShapeMaterials.problem(block, shape);
    }

    private ShapeState require(SemanticValue state) throws HostEncodingGap {
        ShapeState shape = ShapeState.decode(state);
        String problem = problem(shape);
        if (!problem.isEmpty()) {
            throw new HostEncodingGap(problem);
        }
        return shape;
    }

    @Override
    public int encode(SemanticValue state) {
        ShapeState shape = ShapeState.decode(state);
        return shape != null && shape.problem().isEmpty() ? 0 : -1;
    }

    @Override
    public List<Material> materials(Interpretation value) throws IOException {
        ShapeState shape = require(value.state);
        return ShapeMaterials.products(block(identity), shape);
    }

    @Override
    public ConstructionData.Capability construction(ConstructionData.Capability delegate, ForgeBlockContent content) {
        return BuildingPlacement.wrap(delegate, content);
    }

    @Override
    public void writeTag(ForgeBlockContent content, Interpretation value, NBTTagCompound tag,
        SpatialTransform transform, long x, long y, long z) throws IOException {
        ShapeTags.write(tag, require(value.state));
    }

    @Override
    public Object beforeRestore(RestoreContext context) throws IOException {
        ShapeTags.verify(context.replacement, require(context.target.state));
        return null;
    }

    @Override
    public long maximumRestoreWorkspaceBytes() {
        return maximumStateBytes();
    }

    @Override
    public boolean configure(TileEntity tile, NBTTagCompound tag, SemanticValue state, int metadata) throws IOException {
        if (!ShapeTags.nativeTile(tile) || metadata != 0) {
            throw new HostEncodingGap("建筑工艺配置目标不是受支持的异形块");
        }
        ShapeTags.write(tag, require(state));
        return true;
    }

    @Override
    public void afterConfiguration(TileEntity tile, SemanticValue state, int metadata, Object token) throws IOException {
        ShapeTags.verify(tile, require(state));
    }
}
