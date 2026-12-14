package club.heiqi.qz_architect.gtnh.forge.content.enderio.machine;

import java.io.IOException;
import java.util.UUID;

import net.minecraft.block.Block;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.FluidTankInfo;
import net.minecraftforge.fluids.IFluidHandler;

import club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation;
import club.heiqi.qz_architect.core.construction.ConstructionData.Target;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;
import club.heiqi.qz_architect.gtnh.content.enderio.machine.MachineSemantics;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent.HostEncodingGap;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent.RestoreContext;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent.RestoreFactory;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent.RestoreTarget;
import crazypants.enderio.machine.AbstractMachineEntity;
import crazypants.enderio.machine.AbstractPoweredMachineEntity;
import crazypants.enderio.machine.AbstractPoweredTaskEntity;
import crazypants.enderio.machine.crusher.TileCrusher;
import crazypants.enderio.machine.generator.stirling.TileEntityStirlingGenerator;
import crazypants.enderio.machine.killera.TileKillerJoe;

/** 放置、授权复核、材料预扣及结果归宿主。这里只处理原生配置、替换门禁和写后回读。 */
abstract class MachineInstallation implements ForgeBlockContent.Adapter {

    final MachineBinding binding;

    MachineInstallation(MachineBinding binding) {
        this.binding = binding;
    }

    private void requireTarget(SemanticValue state, int metadata) throws IOException {
        if (metadata < 0 || encode(state) != metadata) {
            throw new HostEncodingGap("Ender IO 机器目标配置、成品或原生注册已失效");
        }
    }

    @Override
    public String installationProblem(Interpretation target, int metadata, boolean provider) {
        if (!target.tileEntity || !provider || !binding.machine.identity.equals(target.identity)
            || metadata < 0 || metadata != encode(target.state)) {
            return "Ender IO 机器缺少对应成品或原生实体能力";
        }
        return "";
    }

    @Override
    public boolean ownerMatches(WorldServer world, int[] p, Target target, ForgeBlockContent content, UUID actor) {
        // 机器没有独立的库存施工合同；不能借通用 IInventory 路径填充升级或消耗品。
        return false;
    }

    @Override
    public boolean configure(TileEntity tile, NBTTagCompound fresh, SemanticValue state, int metadata) throws IOException {
        requireTarget(state, metadata);
        AbstractMachineEntity machine = binding.attached(tile, metadata);
        MachineControlCodec.check(machine, state);
        // 这里只修改现场新鲜副本，不合并蓝图来源。农场读取旧产出缓存时会追加而非覆盖。
        if (fresh.hasKey("HarvestBuffer") || fresh.hasKey("sourceBlockId") || fresh.getBoolean("creative")) {
            throw new HostEncodingGap("Ender IO 机器含待交付产物或不支持的缓冲器配置");
        }
        MachineSettings.write(binding.machine, state, metadata, fresh);
        return true;
    }

    @Override
    public void afterConfiguration(TileEntity tile, SemanticValue state, int metadata, Object token) throws IOException {
        finish(tile, state, metadata);
    }

    private void finish(TileEntity tile, SemanticValue state, int metadata) throws IOException {
        requireTarget(state, metadata);
        AbstractMachineEntity machine = binding.attached(tile, metadata);
        MachineControlCodec.apply(machine, state);
        binding.attached(machine, metadata);
        if (!state.equals(MachineSettings.read(binding.machine, metadata, machine, null))) {
            throw new IOException("Ender IO 机器写后配置与目标不符：" + binding.machine.identity);
        }
    }

    @Override
    public void checkRemoval(RestoreContext context) throws IOException {
        AbstractMachineEntity machine = binding.attached(context.previous, context.previousMetadata);
        if (machine instanceof AbstractPoweredMachineEntity && ((AbstractPoweredMachineEntity) machine).getEnergyStored() != 0) {
            throw new HostEncodingGap("Ender IO 机器仍有储能，请先放电");
        }
        for (int i = 0; i < machine.getSizeInventory(); i++) {
            if (machine.getStackInSlot(i) != null) {
                throw new HostEncodingGap("Ender IO 机器仍有库存或升级，请先清空");
            }
        }
        if (machine instanceof IFluidHandler) {
            FluidTankInfo[] tanks = ((IFluidHandler) machine).getTankInfo(ForgeDirection.UNKNOWN);
            for (FluidTankInfo tank : tanks) {
                if (tank.fluid != null && tank.fluid.amount > 0) {
                    throw new HostEncodingGap("Ender IO 机器仍有流体或经验，请先排空");
                }
            }
        }
        if (machine instanceof TileKillerJoe && ((TileKillerJoe) machine).getXpContainer().getFluidAmount() > 0) {
            throw new HostEncodingGap("Ender IO 机器仍有经验，请先提取");
        }
        if (binding.machine != MachineSemantics.FARM && machine instanceof AbstractPoweredTaskEntity
            && ((AbstractPoweredTaskEntity) machine).getCurrentTask() != null) {
            throw new HostEncodingGap("Ender IO 机器仍有未完成任务");
        }
        if (machine instanceof TileCrusher && ((TileCrusher) machine).getBallDurationScaled(Integer.MAX_VALUE) > 0
            || machine instanceof TileEntityStirlingGenerator && ((TileEntityStirlingGenerator) machine).burnTime > 0) {
            throw new HostEncodingGap("Ender IO 机器仍有未耗尽的耗材");
        }
        NBTTagCompound common = null;
        if (binding.machine == MachineSemantics.FARM || binding.machine == MachineSemantics.CRAFTER) {
            common = new NBTTagCompound();
            machine.writeCommon(common);
            if (common.hasKey("HarvestBuffer") || common.hasKey("containerItems")) {
                throw new HostEncodingGap("Ender IO 机器仍有待交付产物");
            }
        }
        MachineSettings.read(binding.machine, context.previousMetadata, machine, common);
    }

    @Override
    public long maximumRestoreWorkspaceBytes() {
        return binding.machine.maximumInterpretationBytes();
    }

    @Override
    public void writeTag(ForgeBlockContent content, Interpretation value, NBTTagCompound tag, SpatialTransform transform,
        long x, long y, long z) throws IOException {
        int metadata = encode(value.state);
        if (!value.tileEntity || !value.semanticComplete || !binding.machine.identity.equals(value.identity) || metadata < 0) {
            throw new HostEncodingGap("Ender IO 机器恢复目标不完整");
        }
        tag.func_150296_c().clear();
        tag.setString("id", binding.tileId);
        // 显式空库存阻止通用恢复器继承旧主体的槽位，两次挂载均由正式配置冷启动。
        tag.setTag("Items", new NBTTagList());
        MachineSettings.write(binding.machine, value.state, metadata, tag);
    }

    @Override
    public RestoreFactory restoreFactory() {
        return this::create;
    }

    private TileEntity create(RestoreTarget target, Block block, int metadata, NBTTagCompound tag) throws IOException {
        requireTarget(target.state, metadata);
        if (block != binding.block || !target.tileEntity || !binding.machine.identity.equals(target.semanticIdentity)
            || !binding.tileId.equals(tag.getString("id")) || !tag.hasKey("x", 3) || !tag.hasKey("y", 3)
            || !tag.hasKey("z", 3) || !tag.hasKey("Items", 9) || ((NBTTagList) tag.getTag("Items")).tagCount() != 0) {
            throw new HostEncodingGap("Ender IO 机器恢复身份、格位或库存附件不符");
        }
        // 标签可能被其他附件补写。工厂只接受宿主定位的坐标，重新从正式状态构造可读资料。
        NBTTagCompound fresh = new NBTTagCompound();
        fresh.setInteger("x", tag.getInteger("x"));
        fresh.setInteger("y", tag.getInteger("y"));
        fresh.setInteger("z", tag.getInteger("z"));
        fresh.setString("id", binding.tileId);
        MachineSettings.write(binding.machine, target.state, metadata, fresh);
        AbstractMachineEntity machine = binding.require(block.createTileEntity(null, metadata));
        if (machine.getWorldObj() != null) {
            throw new HostEncodingGap("Ender IO 机器工厂返回了已挂载主体");
        }
        MachineControlCodec.check(machine, target.state);
        MachineControlCodec.prepareRestore(machine);
        machine.readFromNBT(fresh);
        return machine;
    }

    @Override
    public Object beforeRestore(RestoreContext context) throws IOException {
        requireTarget(context.target.state, context.targetMetadata);
        AbstractMachineEntity replacement = binding.require(context.replacement);
        SemanticValue actual = MachineSettings.read(binding.machine, context.targetMetadata, replacement, null);
        if (!context.target.state.equals(actual)) {
            throw new HostEncodingGap("Ender IO 机器离线配置未通过回读");
        }
        return replacement;
    }

    @Override
    public void afterRestore(RestoreContext context, Object token) throws IOException {
        if (token != context.replacement) {
            throw new IOException("Ender IO 机器挂载主体已变化");
        }
        SemanticValue state = context.target.state;
        if (context.phase == 0) {
            state = MachineControlCodec.isolated(binding.require(context.replacement), state);
        }
        finish(context.replacement, state, context.targetMetadata);
    }
}
