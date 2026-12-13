package club.heiqi.qz_architect.gtnh.forge.content.enderio.machine;

import java.io.IOException;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.WorldServer;

import club.heiqi.qz_architect.core.capture.CaptureJob;
import club.heiqi.qz_architect.core.capture.CaptureRequest;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.platform.forge.ForgeCaptureSource;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent.HostEncodingGap;
import crazypants.enderio.machine.AbstractMachineEntity;

/** 在来源副本分流前清除机器私有数据。无跨格地址或可变调查状态，不保留世界和实体。 */
final class MachineCapture implements ForgeCaptureSource.BlockSnapshot, ForgeCaptureSource.ConnectionFactory,
    ForgeCaptureSource.Connections {

    static final String GAP = "enderio:machine_gap";
    private final MachineBinding binding;

    MachineCapture(MachineBinding binding) {
        this.binding = binding;
    }

    @Override
    public int inventorySlots(TileEntity tile) {
        return -1;
    }

    @Override
    public ForgeCaptureSource.ConnectionFactory connections() {
        return this;
    }

    @Override
    public ForgeCaptureSource.Connections open(WorldServer world, CaptureRequest request) {
        return this;
    }

    @Override
    public boolean ready(TileEntity tile, NBTTagCompound source, long deadline, long availableBytes) throws IOException {
        if (System.nanoTime() >= deadline) {
            return false;
        }
        if (availableBytes < binding.machine.maximumInterpretationBytes()) {
            throw new CaptureJob.SnapshotSpaceException("Ender IO 机器配置快照余量不足");
        }
        return true;
    }

    @Override
    public SemanticValue capture(TileEntity tile, NBTTagCompound source, SemanticValue observations) throws IOException {
        try {
            int metadata = tile.getBlockMetadata();
            AbstractMachineEntity entity = binding.attached(tile, metadata);
            String problem = binding.problem(metadata);
            if (!problem.isEmpty()) {
                throw new HostEncodingGap(problem);
            }
            SemanticValue state = MachineSettings.read(binding.machine, metadata, entity, source);
            // 创造附件同样只保存声明过的控制字段，避免把物品、能量或所有者带出原世界。
            source.func_150296_c().clear();
            source.setString("id", binding.tileId);
            MachineSettings.write(binding.machine, state, metadata, source);
            return observations;
        } catch (HostEncodingGap gap) {
            source.func_150296_c().clear();
            return SemanticValue.properties(SemanticValue.property(GAP, SemanticValue.text(gap.getMessage())));
        }
    }

    @Override
    public void close() {}
}
