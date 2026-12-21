package club.heiqi.qz_architect.gtnh.forge.content.enderio.machine;

import java.io.IOException;

import net.minecraft.block.Block;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;

import club.heiqi.qz_architect.gtnh.content.enderio.machine.MachineSemantics;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent.HostEncodingGap;
import crazypants.enderio.machine.AbstractMachineEntity;
import crazypants.enderio.machine.alloy.BlockAlloySmelter;
import crazypants.enderio.machine.alloy.TileAlloySmelter;
import crazypants.enderio.machine.buffer.BlockBuffer;
import crazypants.enderio.machine.buffer.TileBuffer;
import crazypants.enderio.machine.crafter.BlockCrafter;
import crazypants.enderio.machine.crafter.TileCrafter;
import crazypants.enderio.machine.crusher.BlockCrusher;
import crazypants.enderio.machine.crusher.TileCrusher;
import crazypants.enderio.machine.farm.BlockFarmStation;
import crazypants.enderio.machine.farm.TileFarmStation;
import crazypants.enderio.machine.generator.combustion.BlockCombustionGenerator;
import crazypants.enderio.machine.generator.combustion.TileCombustionGenerator;
import crazypants.enderio.machine.generator.stirling.BlockStirlingGenerator;
import crazypants.enderio.machine.generator.stirling.TileEntityStirlingGenerator;
import crazypants.enderio.machine.generator.zombie.BlockZombieGenerator;
import crazypants.enderio.machine.generator.zombie.BlockZombieGenerator.BlockEnderGenerator;
import crazypants.enderio.machine.generator.zombie.BlockZombieGenerator.BlockFrankenZombieGenerator;
import crazypants.enderio.machine.generator.zombie.TileZombieGenerator;
import crazypants.enderio.machine.generator.zombie.TileZombieGenerator.TileEnderGenerator;
import crazypants.enderio.machine.generator.zombie.TileZombieGenerator.TileFrankenZombieGenerator;
import crazypants.enderio.machine.killera.BlockKillerJoe;
import crazypants.enderio.machine.killera.TileKillerJoe;
import crazypants.enderio.machine.monitor.BlockPowerMonitor;
import crazypants.enderio.machine.monitor.TilePowerMonitor;
import crazypants.enderio.machine.obelisk.attractor.BlockAttractor;
import crazypants.enderio.machine.obelisk.attractor.TileAttractor;
import crazypants.enderio.machine.obelisk.aversion.BlockAversionObelisk;
import crazypants.enderio.machine.obelisk.aversion.TileAversionObelisk;
import crazypants.enderio.machine.obelisk.inhibitor.BlockInhibitorObelisk;
import crazypants.enderio.machine.obelisk.inhibitor.TileInhibitorObelisk;
import crazypants.enderio.machine.obelisk.weather.BlockWeatherObelisk;
import crazypants.enderio.machine.obelisk.weather.TileWeatherObelisk;
import crazypants.enderio.machine.obelisk.xp.BlockExperienceObelisk;
import crazypants.enderio.machine.obelisk.xp.TileExperienceObelisk;
import crazypants.enderio.machine.painter.BlockPainter;
import crazypants.enderio.machine.painter.TileEntityPainter;
import crazypants.enderio.machine.slicensplice.BlockSliceAndSplice;
import crazypants.enderio.machine.slicensplice.TileSliceAndSplice;
import crazypants.enderio.machine.soul.BlockSoulBinder;
import crazypants.enderio.machine.soul.TileSoulBinder;
import crazypants.enderio.machine.tank.BlockTank;
import crazypants.enderio.machine.tank.TileTank;
import crazypants.enderio.machine.vat.BlockVat;
import crazypants.enderio.machine.vat.TileVat;

/** 固定被支持的原生主体和成品；执行时重核注册对象，不重新选择适配器。 */
final class MachineBinding {

    final MachineSemantics machine;
    final String tileId;
    final Block block;
    private final Item item;
    private final Class<? extends AbstractMachineEntity> tileType;

    static MachineBinding bind(MachineSemantics machine) {
        switch (machine) {
            case ALLOY:
                return new MachineBinding(machine, BlockAlloySmelter.class, TileAlloySmelter.class);
            case SAG:
                return new MachineBinding(machine, BlockCrusher.class, TileCrusher.class);
            case PAINTER:
                return new MachineBinding(machine, BlockPainter.class, TileEntityPainter.class);
            case VAT:
                return new MachineBinding(machine, BlockVat.class, TileVat.class);
            case SLICE:
                return new MachineBinding(machine, BlockSliceAndSplice.class, TileSliceAndSplice.class);
            case SOUL:
                return new MachineBinding(machine, BlockSoulBinder.class, TileSoulBinder.class);
            case CRAFTER:
                return new MachineBinding(machine, BlockCrafter.class, TileCrafter.class);
            case FARM:
                return new MachineBinding(machine, BlockFarmStation.class, TileFarmStation.class);
            case STIRLING:
                return new MachineBinding(machine, BlockStirlingGenerator.class, TileEntityStirlingGenerator.class);
            case COMBUSTION:
                return new MachineBinding(machine, BlockCombustionGenerator.class, TileCombustionGenerator.class);
            case ZOMBIE:
                return new MachineBinding(machine, BlockZombieGenerator.class, TileZombieGenerator.class);
            case FRANKENZOMBIE:
                return new MachineBinding(machine, BlockFrankenZombieGenerator.class, TileFrankenZombieGenerator.class);
            case ENDER:
                return new MachineBinding(machine, BlockEnderGenerator.class, TileEnderGenerator.class);
            case MONITOR:
                return new MachineBinding(machine, BlockPowerMonitor.class, TilePowerMonitor.class);
            case TANK:
                return new MachineBinding(machine, BlockTank.class, TileTank.class);
            case BUFFER:
                return new MachineBinding(machine, BlockBuffer.class, TileBuffer.class);
            case JOE:
                return new MachineBinding(machine, BlockKillerJoe.class, TileKillerJoe.class);
            case ATTRACTOR:
                return new MachineBinding(machine, BlockAttractor.class, TileAttractor.class);
            case AVERSION:
                return new MachineBinding(machine, BlockAversionObelisk.class, TileAversionObelisk.class);
            case EXPERIENCE:
                return new MachineBinding(machine, BlockExperienceObelisk.class, TileExperienceObelisk.class);
            case WEATHER:
                return new MachineBinding(machine, BlockWeatherObelisk.class, TileWeatherObelisk.class);
            case INHIBITOR:
                return new MachineBinding(machine, BlockInhibitorObelisk.class, TileInhibitorObelisk.class);
            default:
                throw new IllegalArgumentException("未绑定的 Ender IO 机型：" + machine);
        }
    }

    private MachineBinding(MachineSemantics machine, Class<? extends Block> blockType,
        Class<? extends AbstractMachineEntity> tileType) {
        this.machine = machine;
        this.tileType = tileType;
        tileId = machine.identity.substring(machine.identity.indexOf(':') + 1) + "TileEntity";
        Object registered = Block.blockRegistry.getObject(machine.identity);
        block = registered != null && registered.getClass() == blockType ? (Block) registered : null;
        item = block == null ? null : Item.getItemFromBlock(block);
    }

    String problem(int metadata) {
        String id = machine.identity;
        if (block == null || Block.blockRegistry.getObject(id) != block || !id.equals(Block.blockRegistry.getNameForObject(block))
            || metadata < 0 || !block.hasTileEntity(metadata)) {
            return "Ender IO 机器原生主体不可用：" + id;
        }
        if (!(item instanceof ItemBlock) || Item.getItemFromBlock(block) != item || Block.getBlockFromItem(item) != block
            || Item.itemRegistry.getObject(id) != item || !id.equals(Item.itemRegistry.getNameForObject(item))
            || item.getMetadata(metadata) != metadata) {
            return "Ender IO 机器成品绑定不符：" + id;
        }
        return MachineSettings.problem(machine);
    }

    AbstractMachineEntity require(TileEntity tile) throws IOException {
        if (tile == null || tile.getClass() != tileType || tile.isInvalid()) {
            throw new HostEncodingGap("Ender IO 机器缺少对应方块实体：" + machine.identity);
        }
        return tileType.cast(tile);
    }

    AbstractMachineEntity attached(TileEntity tile, int metadata) throws IOException {
        AbstractMachineEntity entity = require(tile);
        World world = tile.getWorldObj();
        if (world == null || world.isRemote || world.getBlock(tile.xCoord, tile.yCoord, tile.zCoord) != block
            || world.getBlockMetadata(tile.xCoord, tile.yCoord, tile.zCoord) != metadata
            || world.getTileEntity(tile.xCoord, tile.yCoord, tile.zCoord) != tile) {
            throw new HostEncodingGap("Ender IO 机器已不属于当前格位：" + machine.identity);
        }
        return entity;
    }
}
