package club.heiqi.qz_architect.gtnh.forge.content.enderio.machine;

import java.io.IOException;
import java.util.Collections;
import java.util.List;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;

import club.heiqi.qz_architect.core.construction.ConstructionData;
import club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation;
import club.heiqi.qz_architect.core.construction.ConstructionData.Material;
import club.heiqi.qz_architect.core.content.ContentRecord;
import club.heiqi.qz_architect.core.content.ContentSemantics;
import club.heiqi.qz_architect.core.content.RecordRef;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;
import club.heiqi.qz_architect.gtnh.content.enderio.machine.MachineControls;
import club.heiqi.qz_architect.gtnh.content.enderio.machine.MachineSemantics;
import club.heiqi.qz_architect.gtnh.forge.content.NamedBlockPlacementMaterials;
import club.heiqi.qz_architect.platform.forge.ForgeCaptureSource;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent.HostEncodingGap;
import club.heiqi.qz_architect.platform.forge.content.ForgeSourceInput;
import club.heiqi.qz_architect.platform.forge.content.VanillaCaptureAdapter;
import crazypants.enderio.machine.AbstractMachineEntity;

/** 固定机型和原生成品，静态材料、动态比较与通用单格安装共用同一个绑定。 */
public final class MachineContent extends MachineInstallation implements ForgeSourceInput.SourceAdapter {

    private MachineContent(MachineBinding binding) {
        super(binding);
    }

    public static void install() {
        if (!MachineControlCodec.compatible()) {
            return;
        }
        for (MachineSemantics machine : MachineSemantics.values()) {
            MachineBinding binding = MachineBinding.bind(machine);
            MachineContent adapter = new MachineContent(binding);
            ForgeSourceInput.register(machine.identity, MachineSemantics.PROVIDER, null, adapter);
            ForgeBlockContent.register(machine.identity, MachineSemantics.PROVIDER, null, adapter);
            ForgeCaptureSource.registerSnapshot(machine.identity, MachineSemantics.PROVIDER, null, new MachineCapture(binding));
        }
    }

    public static void capture(VanillaCaptureAdapter blocks) {
        for (String identity : MachineSemantics.identities()) {
            // captureState 只读本次捕获固定的输入表；机器已在宿主线程剥离运行资料。
            blocks.registry().register(identity, MachineSemantics.PROVIDER, null,
                (cell, assembler) -> assembler.content(identity, blocks.captureState(cell)));
        }
    }

    @Override
    public ForgeBlockContent.Adapter snapshot(String identity, ContentSemantics semantics) {
        return binding.machine.identity.equals(identity) && semantics.capability(identity) == binding.machine ? this : null;
    }

    @Override
    public SemanticValue decode(String identity, int metadata) {
        return binding.machine.identity.equals(identity) ? MachineSettings.base(binding.machine, metadata) : null;
    }

    @Override
    public SemanticValue extras(String contract, SemanticValue state, NBTTagCompound data, boolean captured,
        long x, long y, long z) {
        if (SemanticFields.flag(state, "semantic_complete")) {
            return state;
        }
        if (!binding.machine.identity.equals(contract) || SemanticFields.get(state, "semantic_gap") != null
            || SemanticFields.get(state, "semantic_complete") != null || !SemanticFields.flag(state, "block_entity")) {
            return gap("Ender IO 机器来源身份、变体或完整性不符");
        }
        return observe(MachineSettings.metadata(binding.machine, state), data);
    }

    @Override
    public SemanticValue observations(String contract, SemanticValue state, SemanticValue facts) {
        String reason = SemanticFields.text(facts, MachineCapture.GAP);
        return reason == null ? state : gap(reason);
    }

    @Override
    public SemanticValue observe(int metadata, NBTTagCompound data) {
        if (data == null || !binding.tileId.equals(data.getString("id"))) {
            return gap("Ender IO 机器缺少对应原生实体资料：" + binding.machine.identity);
        }
        try {
            return MachineSettings.read(binding.machine, metadata, null, data);
        } catch (IOException invalid) {
            return gap(invalid.getMessage());
        }
    }

    private static SemanticValue gap(String message) {
        return SemanticValue.properties(
            SemanticValue.property("block_entity", SemanticValue.bool(true)),
            SemanticValue.property("semantic_complete", SemanticValue.bool(true)),
            SemanticValue.property("semantic_gap", SemanticValue.text(message)));
    }

    @Override
    public Interpretation observe(ForgeBlockContent content, String identity, int metadata, TileEntity tile,
        Interpretation target) throws IOException {
        SemanticValue state;
        try {
            AbstractMachineEntity entity = binding.attached(tile, metadata);
            state = MachineSettings.read(binding.machine, metadata, entity, null);
        } catch (HostEncodingGap invalid) {
            state = gap(invalid.getMessage());
        }
        ContentRecord record = new ContentRecord(new RecordRef(ContentRecord.ENTRY, 0), binding.machine.identity, state);
        return content.semantics().interpret(record, SpatialTransform.identity(1, 1, 1));
    }

    @Override
    public String problem(SemanticValue state) {
        String problem = MachineSemantics.problem(binding.machine.identity, state);
        if (!problem.isEmpty()) {
            return problem;
        }
        String placement = MachineControls.placementProblem(state);
        return placement.isEmpty() ? binding.problem(MachineSettings.metadata(binding.machine, state)) : placement;
    }

    @Override
    public int encode(SemanticValue state) {
        return problem(state).isEmpty() ? MachineSettings.metadata(binding.machine, state) : -1;
    }

    @Override
    public List<Material> materials(Interpretation target) throws IOException {
        // 倾斜是放置限制，成品需求与姿态无关。
        String problem = MachineSemantics.problem(binding.machine.identity, target.state);
        if (!target.semanticComplete || !binding.machine.identity.equals(target.identity) || !problem.isEmpty()) {
            throw new HostEncodingGap(problem.isEmpty() ? "Ender IO 机器成品目标不完整" : problem);
        }
        int metadata = MachineSettings.metadata(binding.machine, target.state);
        String unavailable = binding.problem(metadata);
        if (!unavailable.isEmpty()) {
            throw new HostEncodingGap(unavailable);
        }
        return Collections.singletonList(new Material(binding.machine.identity, metadata, 1));
    }

    @Override
    public ConstructionData.Capability construction(ConstructionData.Capability delegate, ForgeBlockContent content) {
        return NamedBlockPlacementMaterials.wrap(delegate, content);
    }
}
