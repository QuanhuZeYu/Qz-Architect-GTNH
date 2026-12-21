package club.heiqi.qz_architect.gtnh;

import java.io.IOException;
import net.minecraft.block.Block;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.chunk.Chunk;
import club.heiqi.qz_architect.core.capture.CaptureRequest;
import club.heiqi.qz_architect.core.content.ContentRecord;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.content.ContentSemantics;
import club.heiqi.qz_architect.platform.forge.ForgeCaptureSource;
import club.heiqi.qz_architect.platform.forge.extension.ArchitectHostExtension;
import club.heiqi.qz_architect.platform.forge.content.VanillaCaptureAdapter;
import club.heiqi.qz_architect.platform.forge.content.VanillaEntityCapture;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.content.ForgeSourceInput;

import club.heiqi.qz_architect.gtnh.forge.ContentMod;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechCaptureAdapter;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechBlockContent;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechOreContent;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechFrameContent;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechCoverContent;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechFrameSemantics;
import club.heiqi.qz_architect.gtnh.forge.content.MalisisDoorsCaptureAdapter;
import club.heiqi.qz_architect.gtnh.forge.content.MalisisDoorsStateCodec;
import club.heiqi.qz_architect.gtnh.forge.content.ForgeEtFuturumBoatInput;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechCapture;
import club.heiqi.qz_architect.gtnh.forge.content.GtnhSourceInput;
import club.heiqi.qz_architect.gtnh.forge.content.MalisisBlockAdapter;
import club.heiqi.qz_architect.gtnh.forge.content.ForgeGregTechMachines;
import club.heiqi.qz_architect.gtnh.forge.content.GtnhCaptureRelations;
import club.heiqi.qz_architect.gtnh.forge.content.ForgeBeaconReplacement;
import club.heiqi.qz_architect.gtnh.forge.content.GtnhBeaconAdapter;
import club.heiqi.qz_architect.gtnh.forge.construction.ForgeRailcraftTntPersistence;
import club.heiqi.qz_architect.gtnh.forge.construction.ForgeEtFuturumBoatHost;
import club.heiqi.qz_architect.gtnh.forge.construction.GtnhVehicleAdapters;
import club.heiqi.qz_architect.gtnh.content.malisisdoors.MalisisDoorsContracts;
import cpw.mods.fml.common.Loader;

/** 目标存在性只约束宿主能力；语义由独立服务提供者无条件安装。 */
public final class GtnhHostExtension implements ArchitectHostExtension {
    private GregTechFrameContent frames;
    private java.util.Map<String, club.heiqi.qz_architect.gtnh.forge.content.GregTechActiveCasingContent> activeCasings = java.util.Collections.emptyMap();
    @Override public void initialize(Object mod) {
        club.heiqi.qz_architect.gtnh.forge.content.EtFuturumBlockContent.install();
        ContentSemantics.registerInput("gtnh:legacy-beacon", "qz:gtnh", null, new ContentSemantics.InputMapper() {
            public boolean accepts(ContentRecord record) { return ForgeBeaconReplacement.legacy(record); }
            public String sourceContract(ContentRecord record) { return "forge:creative_block_source"; }
            public ContentRecord project(ContentRecord record, ContentRecord context) throws IOException {
                SemanticValue source = context == null ? null : ForgeSourceInput.source(context);
                return ForgeBeaconReplacement.project(record, source, source == null ? null : ForgeSourceInput.tag(source));
            }
        });
        if (Loader.isModLoaded("Railcraft")) ForgeRailcraftTntPersistence.initialize();
        GtnhVehicleAdapters.install();
        if (Loader.isModLoaded("malisisdoors")) for (MalisisDoorsContracts.Definition definition : MalisisDoorsContracts.definitions()) {
            Object found = Block.blockRegistry.getObject(definition.identity);
            if (!(found instanceof Block) || !definition.identity.equals(Block.blockRegistry.getNameForObject(found)) || !found.getClass().getName().startsWith("net.malisis.doors.")) continue;
            ForgeSourceInput.SourceAdapter source = new ForgeSourceInput.SourceAdapter() {
                public String contract(String identity) { return definition.contract; }
                public SemanticValue decode(String identity, int metadata) { return MalisisDoorsStateCodec.decode(definition.identity, metadata); }
                public SemanticValue extras(String contract, SemanticValue state, NBTTagCompound data, boolean captured, long x, long y, long z) throws IOException { return GtnhSourceInput.extras(contract, state, data, captured, x, y, z); }
                public SemanticValue extras(ForgeSourceInput input, String contract, SemanticValue state, NBTTagCompound data, boolean captured, long x, long y, long z) throws IOException { return GtnhSourceInput.extras(input, contract, state, data, captured, x, y, z); }
            };
            ForgeSourceInput.register(definition.identity, "qz:malisisdoors", null, source);
            if (!definition.identity.equals(definition.contract)) ForgeSourceInput.register(definition.contract, "qz:malisisdoors", null, source);
            ForgeBlockContent.registerHostIdentity(definition.identity, "qz:malisisdoors", null, definition.contract);
            ForgeBlockContent.register(definition.contract, "qz:malisisdoors", null, new MalisisBlockAdapter(definition.identity, true));
            club.heiqi.qz_architect.content.vanilla.VanillaSpatialContracts.Kind kind = club.heiqi.qz_architect.content.vanilla.VanillaSpatialContracts.kind(definition.identity);
            if (!definition.contract.equals(definition.identity) && (kind == club.heiqi.qz_architect.content.vanilla.VanillaSpatialContracts.Kind.DOOR || kind == club.heiqi.qz_architect.content.vanilla.VanillaSpatialContracts.Kind.TRAPDOOR))
                ForgeBlockContent.register(definition.identity, "qz:malisisdoors", "qz:forge", new MalisisBlockAdapter(definition.identity, true, true));
        }
        if (ContentMod.gregTechBlocks()) {
            GregTechBlockContent.install();
        }
        if (ContentMod.gregTechOres()) {
            GregTechOreContent.install();
        }
        if (ContentMod.GREG_TECH.supportedHost()) {
            club.heiqi.qz_architect.gtnh.forge.content.GregTechPadContent.install();
            club.heiqi.qz_architect.gtnh.forge.content.GregTechMaterialBlockContent.install();
            club.heiqi.qz_architect.gtnh.forge.content.GregTechEffectContent.install();
            ForgeCaptureSource.registerSnapshot(ForgeGregTechMachines.HOST, "qz:gregtech", null, new ForgeCaptureSource.BlockSnapshot() { public String machine(TileEntity tile) throws IOException { return GregTechCapture.basicMachineName(tile); } });
            ForgeBlockContent.registerHostIdentity(ForgeGregTechMachines.HOST, "qz:gregtech", null, club.heiqi.qz_architect.gtnh.content.gregtech.GregTechContracts.BASIC_MACHINE);
            ForgeSourceInput.register(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechContracts.BASIC_MACHINE, "qz:gregtech", null, new ForgeSourceInput.SourceAdapter() {
                public SemanticValue decode(String identity, int metadata) { return null; }
                public SemanticValue extras(String contract, SemanticValue state, NBTTagCompound data, boolean captured, long x, long y, long z) throws IOException { return GtnhSourceInput.extras(contract, state, data, captured, x, y, z); }
                public SemanticValue extras(ForgeSourceInput input, String contract, SemanticValue state, NBTTagCompound data, boolean captured, long x, long y, long z) throws IOException { return GtnhSourceInput.extras(input, contract, state, data, captured, x, y, z); }
            });
        }
        if (Loader.isModLoaded("malisisdoors")) ForgeCaptureSource.registerSnapshot("malisisdoors:garage_door", "qz:malisisdoors", null, new ForgeCaptureSource.BlockSnapshot() {
            public SemanticValue relations(Chunk chunk, Block block, int metadata, int x, int y, int z, CaptureRequest request) { return GtnhCaptureRelations.garageRelations(chunk, block, metadata, x, y, z, request); }
        });
        GtnhBeaconAdapter.install();
    }
    @Override public void loadComplete() {
        if (ContentMod.ENDER_IO.supportedHost()) {
            club.heiqi.qz_architect.gtnh.forge.content.enderio.conduit.ConduitContent.install();
            club.heiqi.qz_architect.gtnh.forge.content.enderio.machine.MachineContent.install();
            club.heiqi.qz_architect.gtnh.forge.content.enderio.channel.TransceiverContent.install();
        }
        if (ContentMod.gregTechBlocks() && !ContentMod.GREG_TECH.supportedHost()) {
            GregTechBlockContent.publish();
        }
        if (ContentMod.gregTechOres()) {
            GregTechOreContent.publish();
        }
        if (ContentMod.GREG_TECH.supportedHost()) {
            activeCasings = club.heiqi.qz_architect.gtnh.forge.content.GregTechActiveCasingContent.prepare();
            for (java.util.Map.Entry<String, club.heiqi.qz_architect.gtnh.forge.content.GregTechActiveCasingContent> entry : activeCasings.entrySet()) {
                String provider = club.heiqi.qz_architect.gtnh.content.gregtech.GregTechActiveCasingSemantics.PROVIDER;
                ForgeBlockContent.register(entry.getKey(), provider, null, entry.getValue());
                ForgeSourceInput.register(entry.getKey(), provider, null, entry.getValue());
                ForgeCaptureSource.registerSnapshot(entry.getKey(), provider, null, entry.getValue());
            }
            // 同一批Active实例先发布；只读命名投影随后与普通表共同进入机器Catalog。
            GregTechBlockContent.publish(activeCasings);
            try {
                club.heiqi.qz_architect.gtnh.forge.content.GregTechCoverContent.Snapshot covers =
                    club.heiqi.qz_architect.gtnh.forge.content.GregTechCoverContent.publish(
                        club.heiqi.qz_architect.gtnh.content.gregtech.GregTechCoverProfiles.snapshot());
                club.heiqi.qz_architect.gtnh.forge.content.GregTechCoverContent.coordinatePublication(
                    this::publishCoverTable);
                club.heiqi.qz_architect.gtnh.forge.content.GregTechEnergyContent.install();
                ForgeGregTechMachines.initialize(covers);
                ContentSemantics.Capability capability = ContentSemantics.snapshot().capability(GregTechFrameSemantics.CONTRACT);
                if (capability instanceof GregTechFrameSemantics) {
                    frames = GregTechFrameContent.prepare((GregTechFrameSemantics) capability, covers);
                    ForgeBlockContent.register(GregTechFrameSemantics.CONTRACT, GregTechFrameSemantics.PROVIDER, null, frames);
                    ForgeSourceInput.register(GregTechFrameSemantics.CONTRACT, GregTechFrameSemantics.PROVIDER, null, frames);
                    frameCapture(frames, covers, null);
                }
            } catch (IOException failure) {
                throw new IllegalStateException("GT盖板宿主命名快照发布失败", failure);
            }
            club.heiqi.qz_architect.gtnh.forge.content.GregTechPadContent.publish();
            club.heiqi.qz_architect.gtnh.forge.content.GregTechMaterialBlockContent.publish();
            club.heiqi.qz_architect.gtnh.forge.content.GregTechEntityContent.install();
            club.heiqi.qz_architect.gtnh.forge.content.GregTechEffectContent.publish();
        }
    }
    private static void frameCapture(GregTechFrameContent frame, GregTechCoverContent.Snapshot covers, String replaces) {
        ForgeCaptureSource.registerSnapshot(GregTechFrameSemantics.CONTRACT, GregTechFrameSemantics.PROVIDER, replaces,
            new ForgeCaptureSource.BlockSnapshot() {
                @Override public ForgeCaptureSource.ConnectionFactory connections() { return covers; }
                @Override public String machine(TileEntity tile) throws IOException { return frame.machineName(tile); }
            });
    }

    /** 物品或流体事实变更共同重发机器与框架盖板表，纯能力仍由各自依赖快照交付。 */
    private void publishCoverTable(club.heiqi.qz_architect.gtnh.forge.content.GregTechCoverContent.Snapshot covers) {
        ForgeGregTechMachines.publishCoverTable(covers);
        synchronized (ForgeBlockContent.class) {
            if (frames == null || !GregTechFrameSemantics.PROVIDER.equals(ForgeBlockContent.provider(GregTechFrameSemantics.CONTRACT))) return;
            GregTechFrameContent replacement = frames.withCoverTable(covers);
            frameCapture(replacement, covers, GregTechFrameSemantics.PROVIDER);
            ForgeBlockContent.register(GregTechFrameSemantics.CONTRACT, GregTechFrameSemantics.PROVIDER, GregTechFrameSemantics.PROVIDER, replacement);
            // 历史SOURCE不解析当前盖板ID；新捕获已绑定content adapter，保留独立来源能力所有者。
            frames = replacement;
        }
    }
    @Override public void capture(VanillaCaptureAdapter blocks, VanillaEntityCapture entities) {
        if (ContentMod.ENDER_IO.supportedHost()) {
            club.heiqi.qz_architect.gtnh.forge.content.enderio.conduit.ConduitContent.capture(blocks);
            club.heiqi.qz_architect.gtnh.forge.content.enderio.machine.MachineContent.capture(blocks);
            club.heiqi.qz_architect.gtnh.forge.content.enderio.channel.TransceiverContent.capture(blocks);
        }
        if (ContentMod.gregTechBlocks()) {
            GregTechBlockContent.capture(blocks);
        }
        if (ContentMod.gregTechOres()) {
            GregTechOreContent.capture(blocks.registry());
        }
        if (ContentMod.GREG_TECH.supportedHost()) {
            GregTechCaptureAdapter.register(blocks.registry());
            for (java.util.Map.Entry<String, club.heiqi.qz_architect.gtnh.forge.content.GregTechActiveCasingContent> entry : activeCasings.entrySet())
                blocks.registry().register(entry.getKey(), club.heiqi.qz_architect.gtnh.content.gregtech.GregTechActiveCasingSemantics.PROVIDER, null, entry.getValue()::capture);
            club.heiqi.qz_architect.gtnh.forge.content.GregTechPadContent.capture(blocks);
            club.heiqi.qz_architect.gtnh.forge.content.GregTechMaterialBlockContent.capture(blocks.registry());
            ForgeBlockContent.Adapter frame = ForgeBlockContent.snapshot().adapter(GregTechFrameSemantics.CONTRACT);
            if (frame instanceof GregTechFrameContent)
                blocks.registry().register(GregTechFrameSemantics.CONTRACT, GregTechFrameSemantics.PROVIDER, null,
                    ((GregTechFrameContent) frame)::capture);
            club.heiqi.qz_architect.gtnh.forge.content.GregTechEntityContent.install(entities);
            club.heiqi.qz_architect.gtnh.forge.content.GregTechEffectContent.capture(blocks);
        }
        if (Loader.isModLoaded("malisisdoors")) MalisisDoorsCaptureAdapter.register(blocks);
        if (Loader.isModLoaded("etfuturum")) entities.registry().register(ForgeEtFuturumBoatHost.BOAT_ID, "qz:etfuturum_boat", null, new ForgeEtFuturumBoatInput());
    }
}
