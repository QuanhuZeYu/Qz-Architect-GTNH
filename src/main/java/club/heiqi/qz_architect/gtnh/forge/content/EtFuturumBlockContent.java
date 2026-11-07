package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import club.heiqi.qz_architect.core.construction.ConstructionData;
import club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation;
import club.heiqi.qz_architect.core.construction.ConstructionData.Material;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.etfuturum.EtFuturumDecorativeBlocks;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.content.ForgeSourceInput;
import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.ModContainer;
import net.minecraft.block.Block;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.nbt.NBTTagCompound;

/** EtFuturum 2.6.65-GTNH 的各向同性成品表；metadata仅存在于当前宿主边界。 */
public final class EtFuturumBlockContent implements ForgeBlockContent.Adapter, ForgeSourceInput.SourceAdapter {
    private static List<String> identities = Collections.emptyList();
    private final String identity;
    private final Block block;
    private final List<String> variants;
    private final int metadataStart;
    private EtFuturumBlockContent(String identity, Block block, List<String> variants, int metadataStart) {
        this.identity = identity;
        this.block = block;
        this.variants = variants;
        this.metadataStart = metadataStart;
    }
    public static List<String> identities() { return identities; }
    public static void install() {
        ModContainer mod = Loader.instance().getIndexedModList().get("etfuturum");
        if (mod == null || !"2.6.65-GTNH".equals(mod.getVersion())) return;
        List<String> active = new ArrayList<>();
        for (String identity : EtFuturumDecorativeBlocks.VARIANTS.keySet()) {
            Object found = Block.blockRegistry.getObject(identity);
            if (!(found instanceof Block) || !identity.equals(Block.blockRegistry.getNameForObject(found))) continue;
            Block block = (Block) found;
            String expected;
            switch (identity) {
                case "etfuturum:cobbled_deepslate":
                case "etfuturum:polished_deepslate":
                case "etfuturum:calcite":
                case "etfuturum:quartz_bricks":
                case "etfuturum:smooth_basalt": expected = "BaseBlock"; break;
                case "etfuturum:deepslate_bricks": expected = "BaseSubtypesBlock"; break;
                case "etfuturum:tuff": expected = "BlockTuff"; break;
                case "etfuturum:blackstone": expected = "BlockBlackstone"; break;
                case "etfuturum:red_netherbrick": expected = "BlockNewNetherBrick"; break;
                case "etfuturum:end_bricks": expected = "BlockEndBricks"; break;
                case "etfuturum:purpur_block": expected = "BlockPurpur"; break;
                default: continue;
            }
            if (!("ganymedes01.etfuturum.blocks." + expected).equals(block.getClass().getName())
                || !block.isOpaqueCube() || !block.renderAsNormalBlock() || block.getRenderType() != 0) continue;
            Item item = Item.getItemFromBlock(block);
            if (!(item instanceof ItemBlock) || !identity.equals(Item.itemRegistry.getNameForObject(item))) continue;
            List<String> variants = EtFuturumDecorativeBlocks.VARIANTS.get(identity);
            // 黑石原生0有顶底专用贴图；只受理其余连续各向同性成品。
            int metadataStart = identity.equals("etfuturum:blackstone") ? 1 : 0;
            boolean valid = true;
            for (int index = 0; index < variants.size(); index++) {
                int meta = index + metadataStart;
                if (block.hasTileEntity(meta) || ((ItemBlock) item).getMetadata(meta) != meta) valid = false;
            }
            if (!valid) continue;
            EtFuturumBlockContent adapter = new EtFuturumBlockContent(identity, block, variants, metadataStart);
            String provider = EtFuturumDecorativeBlocks.PROVIDER;
            ForgeSourceInput.register(identity, provider, null, adapter);
            ForgeBlockContent.register(identity, provider, null, adapter);
            active.add(identity);
        }
        identities = Collections.unmodifiableList(active);
    }
    public boolean requiresSource() { return false; }
    public SemanticValue decode(String identity, int metadata) {
        int index = metadata - metadataStart;
        return this.identity.equals(identity) && index >= 0 && index < variants.size()
            ? EtFuturumDecorativeBlocks.state(variants.get(index)) : null;
    }
    public SemanticValue observe(int metadata, NBTTagCompound data) { return decode(identity, metadata); }
    public String problem(SemanticValue state) { return EtFuturumDecorativeBlocks.problem(identity, state); }
    public int encode(SemanticValue state) {
        if (!problem(state).isEmpty()) return -1;
        int index = variants.indexOf(SemanticFields.text(state, "variant"));
        return index < 0 ? -1 : index + metadataStart;
    }
    public List<Material> materials(Interpretation value) throws IOException {
        int metadata = encode(value.state);
        if (metadata < 0) throw new ForgeBlockContent.HostEncodingGap("EtF装饰块缺少宿主成品：" + identity);
        return Collections.singletonList(new Material(identity, metadata, 1));
    }
    public String installationProblem(Interpretation target, int metadata, boolean provider) {
        if (Block.blockRegistry.getObject(identity) != block) return "EtF装饰块原生注册主体已变化";
        return ForgeBlockContent.Adapter.super.installationProblem(target, metadata, provider);
    }
    public ConstructionData.Capability construction(ConstructionData.Capability delegate, ForgeBlockContent content) {
        return GregTechPlacementMaterials.wrap(delegate, content);
    }
}
