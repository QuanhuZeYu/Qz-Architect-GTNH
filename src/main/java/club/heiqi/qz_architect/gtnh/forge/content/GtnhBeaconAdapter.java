package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import net.minecraft.block.Block;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.core.content.ContentRecord;
import club.heiqi.qz_architect.core.content.RecordRef;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation;
import club.heiqi.qz_architect.core.space.SpatialTransform;
import club.heiqi.qz_architect.platform.forge.ForgeCaptureSource;
import club.heiqi.qz_architect.platform.forge.content.ForgeVanillaStateCodec;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.content.ForgeSourceInput;

public final class GtnhBeaconAdapter implements ForgeBlockContent.Adapter {
    private final ForgeBlockContent.Adapter delegate;
    private final ForgeSourceInput sourceInput;
    private GtnhBeaconAdapter(ForgeBlockContent.Adapter delegate) { this(delegate, new ForgeSourceInput()); }
    private GtnhBeaconAdapter(ForgeBlockContent.Adapter delegate, ForgeSourceInput sourceInput) { this.delegate = delegate; this.sourceInput = sourceInput; }
    @Override public ForgeBlockContent.Adapter snapshot(String identity, club.heiqi.qz_architect.core.content.ContentSemantics semantics, ForgeSourceInput sourceInput) {
        return new GtnhBeaconAdapter(delegate.snapshot(identity, semantics, sourceInput), sourceInput);
    }
    public static void install() {
        Block block = (Block) Block.blockRegistry.getObject(ForgeBeaconReplacement.HOST);
        if (!ForgeBeaconReplacement.host(ForgeBeaconReplacement.HOST, block)) return;
        ForgeSourceInput.register(ForgeBeaconReplacement.HOST, "qz:etfuturum", null, new ForgeSourceInput.SourceAdapter() {
            public boolean requiresSource() { return false; }
            public String contract(ForgeCaptureSource.Cell cell) throws IOException { return ForgeBeaconReplacement.contract(cell); }
            public String contract(SemanticValue source, int metadata, NBTTagCompound data) { return ForgeBeaconReplacement.source(source, metadata, data) ? ForgeBeaconReplacement.CONTRACT : ForgeBeaconReplacement.HOST; }
            public SemanticValue decode(String identity, int metadata) { return ForgeVanillaStateCodec.decodeSpatial(identity, metadata); }
        });
        ForgeBlockContent.Adapter delegate = ForgeBlockContent.snapshot().adapter(ForgeBeaconReplacement.CONTRACT);
        ForgeBlockContent.register(ForgeBeaconReplacement.CONTRACT, "qz:etfuturum", "qz:forge", new GtnhBeaconAdapter(delegate));
        ForgeBlockContent.registerHostIdentity(ForgeBeaconReplacement.HOST, "qz:etfuturum", null, ForgeBeaconReplacement.CONTRACT);
    }
    public int encode(SemanticValue state) { return delegate.encode(state); }
    public SemanticValue observe(int metadata, NBTTagCompound data) { return delegate.observe(metadata, data); }
    public String problem(SemanticValue state) { return ForgeBeaconReplacement.installationProblem((Block) Block.blockRegistry.getObject(ForgeBeaconReplacement.HOST)); }
    public Interpretation observe(ForgeBlockContent content, String host, int metadata, TileEntity tile, Interpretation target) throws IOException {
        NBTTagCompound data = null;
        if (tile != null) { data = new NBTTagCompound(); tile.writeToNBT(data); }
        SemanticValue state = sourceInput.observeContent(ForgeBeaconReplacement.CONTRACT, metadata, data);
        if (ForgeBeaconReplacement.HOST.equals(host) && !ForgeBeaconReplacement.observed(metadata, tile, data)) state = SemanticFields.with(state, "semantic_gap", SemanticValue.text("替换信标的实体或配置尚未声明兼容映射"));
        state = SemanticFields.with(state, "block_entity", SemanticValue.bool(tile != null));
        return content.semantics().interpret(new ContentRecord(new RecordRef(ContentRecord.ENTRY, 0), ForgeBeaconReplacement.CONTRACT, state), SpatialTransform.identity(1, 1, 1));
    }
}
