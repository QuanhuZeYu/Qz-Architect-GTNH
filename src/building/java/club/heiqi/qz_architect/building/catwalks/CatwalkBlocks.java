package club.heiqi.qz_architect.building.catwalks;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;

import net.minecraft.block.Block;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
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
import club.heiqi.qz_architect.core.content.RecordRef;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent.HostEncodingGap;
import club.heiqi.qz_architect.platform.forge.content.ForgeSourceInput;
import club.heiqi.qz_architect.platform.forge.content.VanillaCaptureAdapter;

/** 走道与笼梯的照明、胶带、底板由原生方块身份携带，不能只比较元数据。 */
public final class CatwalkBlocks implements ForgeBlockContent.Adapter, ForgeSourceInput.SourceAdapter {
    private static final List<String> VERSIONS = Arrays.asList(
        "2.2.1-GTNH", "2.2.2-GTNH", "2.3.2-GTNH", "2.4.0-GTNH", "2.4.1-GTNH", "2.4.2-GTNH");
    private static final String PACKAGE = "com.thecodewarrior.catwalks.";
    private final String identity;
    private final Block nativeBlock;

    private CatwalkBlocks(String identity, Block block) {
        this.identity = identity;
        this.nativeBlock = block;
    }

    public static synchronized void install() {
        for (String identity : CatwalkSemantics.identities()) {
            Block block = block(identity);
            if (block == null || ForgeSourceInput.extension(identity) != null
                || ForgeBlockContent.provider(identity) != null) continue;
            CatwalkBlocks adapter = new CatwalkBlocks(identity, block);
            ForgeSourceInput.register(identity, CatwalkSemantics.PROVIDER, null, adapter);
            ForgeBlockContent.register(identity, CatwalkSemantics.PROVIDER, null, adapter);
        }
    }

    private static boolean supported(ModContainer mod) {
        if (mod == null) return false;
        // 正式实例的 FML 报告 @Mod 的 2.0.4；必须再核实发行元数据或制品名。
        if (VERSIONS.contains(mod.getVersion())) return true;
        if (!"2.0.4".equals(mod.getVersion())) return false;
        if (mod.getMetadata() != null && VERSIONS.contains(mod.getMetadata().version)) return true;
        if (mod.getSource() == null) return false;
        String file = mod.getSource().getName();
        for (String version : VERSIONS) {
            if (("catwalks-" + version + ".jar").equals(file)) return true;
        }
        return false;
    }

    public static Block block(String identity) {
        CatwalkState state = CatwalkState.nativeState(identity, 0);
        if (state == null || !supported(Loader.instance().getIndexedModList().get("catwalks"))) return null;
        Block block = (Block) Block.blockRegistry.getObject(identity);
        String type = state.column ? "BlockSupportColumn" : state.ladder ? "BlockCagedLadder" : "BlockCatwalk";
        return block != null && identity.equals(Block.blockRegistry.getNameForObject(block))
            && (PACKAGE + "block." + type).equals(block.getClass().getName()) ? block : null;
    }

    public static void capture(ContentRegistry<VanillaCaptureAdapter.Capability> registry) {
        ModContainer mod = Loader.instance().getIndexedModList().get("catwalks");
        if (mod == null) return;
        String version = mod.getVersion();
        for (String identity : CatwalkSemantics.identities()) {
            if (registry.provider(identity) != null) continue;
            ForgeSourceInput.SourceAdapter source = ForgeSourceInput.extension(identity);
            if (!(source instanceof CatwalkBlocks)
                || !CatwalkSemantics.PROVIDER.equals(ForgeBlockContent.provider(identity))) continue;
            String type = ((CatwalkBlocks) source).nativeBlock.getClass().getName();
            registry.register(identity, CatwalkSemantics.PROVIDER, null, (cell, assembler) -> {
                SemanticValue value;
                if (!version.equals(cell.modVersion) || !type.equals(cell.implementation)) {
                    value = gap("走道构件来源与已注册实现不符");
                } else if (cell.nbt != null || cell.inventorySlots >= 0 || cell.relations != null
                    || cell.observations != null) {
                    value = gap("走道构件含未声明的附加状态");
                } else {
                    value = source.decode(identity, cell.metadata);
                }
                VanillaCaptureAdapter.remaining(cell, assembler, cell.nbt);
                return assembler.content(identity, value);
            });
        }
    }

    private static SemanticValue gap(String reason) {
        return SemanticValue.properties(
            SemanticValue.property(ForgeSourceInput.COMPLETE, SemanticValue.bool(true)),
            SemanticValue.property("semantic_gap", SemanticValue.text(reason)));
    }

    @Override
    public boolean requiresSource() {
        return false;
    }

    @Override
    public SemanticValue decode(String contract, int metadata) {
        CatwalkState state = CatwalkState.nativeState(contract, metadata);
        return state != null && identity.equals(contract) ? state.value : gap("未知走道构件状态：" + metadata);
    }

    @Override
    public SemanticValue observe(int metadata, NBTTagCompound data) {
        return data == null ? decode(identity, metadata) : gap("走道构件含未知方块实体");
    }

    @Override
    public Interpretation observe(ForgeBlockContent content, String hostIdentity, int metadata, TileEntity tile,
        Interpretation target) throws IOException {
        CatwalkState measured = tile == null ? CatwalkState.nativeState(hostIdentity, metadata) : null;
        SemanticValue value = measured == null ? gap("走道构件无法读取开口或附件") : measured.value;
        // 梯面变换会切换方块。只在实物恰为变换后的目标时，用原契约比较实测开口。
        CatwalkState desired = target == null ? null : CatwalkState.decode(target.identity, target.state);
        String contract = desired != null && desired.identity.equals(hostIdentity) ? target.identity : hostIdentity;
        ContentRecord record = new ContentRecord(new RecordRef(ContentRecord.ENTRY, 0), contract, value);
        return content.semantics().interpret(record, SpatialTransform.identity(1, 1, 1));
    }

    @Override
    public String problem(SemanticValue value) {
        CatwalkState state = CatwalkState.decode(identity, value);
        if (state == null) return "走道构件无法表达该姿态或附件";
        if (block(identity) != nativeBlock) return "走道构件的宿主注册已经变化";
        Block target = block(state.identity);
        if (target == null || target.hasTileEntity(state.metadata)) return "缺少目标构件：" + state.identity;
        for (Material product : state.products) {
            if (!available(product.identity)) return "缺少走道构件材料：" + product.identity;
        }
        return "";
    }

    private static boolean available(String name) {
        Item item = (Item) Item.itemRegistry.getObject(name);
        if (item == null || !name.equals(Item.itemRegistry.getNameForObject(item))) return false;
        if (CatwalkState.LIGHT.equals(name) || CatwalkState.TAPE.equals(name)) {
            String type = CatwalkState.LIGHT.equals(name) ? "ItemRopeLight" : "ItemCautionTape";
            return (PACKAGE + "item." + type).equals(item.getClass().getName());
        }
        Block base = block(name);
        return base != null && item instanceof ItemBlock && Item.getItemFromBlock(base) == item;
    }

    @Override
    public int encode(SemanticValue value) {
        CatwalkState state = CatwalkState.decode(identity, value);
        return state == null ? -1 : state.metadata;
    }

    @Override
    public List<Material> materials(Interpretation value) throws HostEncodingGap {
        String problem = problem(value.state);
        if (!problem.isEmpty()) throw new HostEncodingGap(problem);
        return CatwalkState.decode(identity, value.state).products;
    }

    @Override
    public ConstructionData.Capability construction(ConstructionData.Capability delegate, ForgeBlockContent content) {
        return BuildingPlacement.wrap(delegate, content);
    }

    @Override
    public String installationIdentity(String contract, SemanticValue value) {
        CatwalkState target = CatwalkState.decode(contract, value);
        return target == null ? contract : target.identity;
    }
}
