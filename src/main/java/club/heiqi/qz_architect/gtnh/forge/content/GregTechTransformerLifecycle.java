package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.tileentity.TileEntity;

/** 15300 原生移除可触发爆炸和停电追踪，完整恢复必须在首写前核实现场。 */
final class GregTechTransformerLifecycle {
    static final int ID = 15300;
    static final String TYPE = "tectech.thing.metaTileEntity.multi.MTEActiveTransformer";
    static final String MACHINE = "multimachine.em.transformer";
    private static final String LABEL = "主动变压器";
    private static final String TT_MULTI = "tectech.thing.metaTileEntity.multi.base.TTMultiblockBase";
    private static final String GT_MULTI = "gregtech.api.metatileentity.implementations.MTEMultiBlockBase";
    private static final String GT_VALUES = "gregtech.api.enums.GTValues";
    private final GregTechMetaFacts.Registry registry;
    private final GregTechMetaFacts.Carrier carrier;
    private final GregTechControllerOwners owners;
    private final Method energy;
    private final Field powerPass, dismantleBoom, duration, voltages;

    GregTechTransformerLifecycle(Object prototype) throws ReflectiveOperationException, IOException {
        registry = GregTechMetaFacts.registry(prototype, TYPE, ID, MACHINE, LABEL);
        Class<?> type = prototype.getClass();
        carrier = GregTechMetaFacts.carrier(type);
        owners = new GregTechControllerOwners(carrier, LABEL);
        method(type, "onRemoval", TT_MULTI, void.class);
        energy = method(type, "getEUVar", GregTechMetaFacts.META, long.class);
        powerPass = field(type, "ePowerPass", TT_MULTI, boolean.class);
        duration = field(type, "mMaxProgresstime", GT_MULTI, int.class);
        voltages = staticField(nativeClass(GT_VALUES), "V", GT_VALUES, long[].class);
        dismantleBoom = nativeClass(TT_MULTI).getDeclaredField("eDismantleBoom");
        if (!Modifier.isProtected(dismantleBoom.getModifiers()) || Modifier.isStatic(dismantleBoom.getModifiers())
            || dismantleBoom.getType() != boolean.class) throw gap("原生拆除状态 ABI 不符");
        dismantleBoom.setAccessible(true);
    }

    void preflightRemoval(TileEntity tile, int metadata) throws IOException {
        Object meta = controller(tile);
        owners.preflightRemoval(tile, meta, ID, metadata);
        long[] voltage = (long[]) read(voltages, null);
        if (voltage == null || voltage.length <= 3 || voltage[3] <= 0) throw gap("原生拆除储能限值不可用");
        if ((Boolean) read(powerPass, meta) && (Long) call(energy, meta) > voltage[3]
            || (Boolean) read(dismantleBoom, meta) && (Integer) read(duration, meta) > 0)
            throw gap("当前储能或运行状态可能触发原生拆除爆炸");
    }

    void prepareNew(TileEntity tile, int metadata, EntityPlayer actor) throws IOException {
        owners.prepareNew(tile, controller(tile), ID, metadata, actor);
    }

    private Object controller(TileEntity tile) throws IOException {
        registry.published(LABEL);
        if (tile == null || tile.getClass() != carrier.carrierType) throw gap("载体类型不符");
        Object meta = call(carrier.meta, tile);
        if (meta == null || meta == registry.prototype || meta.getClass() != registry.prototype.getClass()
            || !MACHINE.equals(call(registry.name, meta))) throw gap("控制器原型不符");
        return meta;
    }

    private static IOException gap(String detail) { return GregTechMetaFacts.gap(LABEL + "：" + detail); }
}
