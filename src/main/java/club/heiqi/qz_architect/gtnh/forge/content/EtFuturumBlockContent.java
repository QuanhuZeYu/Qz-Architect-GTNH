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

/** EtFuturum 2.6.65 的深板岩成品表；metadata仅存在于当前宿主边界。 */
public final class EtFuturumBlockContent implements ForgeBlockContent.Adapter, ForgeSourceInput.SourceAdapter {
    private static List<String> identities = Collections.emptyList();
    private final String identity;
    private final Block block;
    private final List<String> variants;
    private EtFuturumBlockContent(String identity, Block block, List<String> variants) {
        this.identity = identity;
        this.block = block;
        this.variants = variants;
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
            String expected = identity.equals("etfuturum:deepslate_bricks") ? "BaseSubtypesBlock" : "BaseBlock";
            if (!("ganymedes01.etfuturum.blocks." + expected).equals(block.getClass().getName())
                || !block.isOpaqueCube() || !block.renderAsNormalBlock() || block.getRenderType() != 0) continue;
            Item item = Item.getItemFromBlock(block);
            if (!(item instanceof ItemBlock) || !identity.equals(Item.itemRegistry.getNameForObject(item))) continue;
            List<String> variants = EtFuturumDecorativeBlocks.VARIANTS.get(identity);
            boolean valid = true;
            for (int meta = 0; meta < variants.size(); meta++)
                if (block.hasTileEntity(meta) || ((ItemBlock) item).getMetadata(meta) != meta) valid = false;
            if (!valid) continue;
            EtFuturumBlockContent adapter = new EtFuturumBlockContent(identity, block, variants);
            String provider = EtFuturumDecorativeBlocks.PROVIDER;
            ForgeSourceInput.register(identity, provider, null, adapter);
            ForgeBlockContent.register(identity, provider, null, adapter);
            active.add(identity);
        }
        identities = Collections.unmodifiableList(active);
    }
    public boolean requiresSource() { return false; }
    public SemanticValue decode(String identity, int metadata) {
        return this.identity.equals(identity) && metadata >= 0 && metadata < variants.size()
            ? EtFuturumDecorativeBlocks.state(variants.get(metadata)) : null;
    }
    public SemanticValue observe(int metadata, NBTTagCompound data) { return decode(identity, metadata); }
    public String problem(SemanticValue state) { return EtFuturumDecorativeBlocks.problem(identity, state); }
    public int encode(SemanticValue state) {
        return problem(state).isEmpty() ? variants.indexOf(SemanticFields.text(state, "variant")) : -1;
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
