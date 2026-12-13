package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.call;
import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.method;
import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.nativeClass;

import java.io.IOException;
import java.lang.reflect.Method;

import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechCoverState;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaState;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** GT6 的邻居自检晚于施工回执，且可能反向开关旧管。只允许无需改动对面的接合。 */
final class GregTechPipeJoints {
    private static final class Facts {
        final Class<?> tile, pipe;
        final Method meta, base, style, connected, color;
        final GregTechPipeGraphRestore graph;

        Facts(ClassLoader loader) throws ReflectiveOperationException, IOException {
            tile = nativeClass("gregtech.api.metatileentity.BaseMetaPipeEntity", loader);
            pipe = nativeClass("gregtech.api.metatileentity.MetaPipeEntity", loader);
            meta = method(tile, "getMetaTileEntity", tile.getName(),
                nativeClass("gregtech.api.interfaces.metatileentity.IMetaTileEntity", loader));
            base = method(pipe, "getBaseMetaTileEntity", pipe.getName(),
                nativeClass("gregtech.api.interfaces.tileentity.IGregTechTileEntity", loader));
            style = method(pipe, "getGT6StyleConnection", pipe.getName(), boolean.class);
            connected = method(pipe, "isConnectedAtSide", pipe.getName(), boolean.class, ForgeDirection.class);
            color = method(tile, "getColorization", tile.getName(), byte.class);
            graph = new GregTechPipeGraphRestore(loader, tile);
        }
    }

    private final Facts facts;
    private final IOException problem;
    private final GregTechPowerUpdates updates;

    GregTechPipeJoints(ClassLoader loader, GregTechPowerUpdates updates) {
        this.updates = updates;
        Facts bound = null;
        IOException failure = null;
        try {
            bound = new Facts(loader);
        } catch (ReflectiveOperationException | IOException | LinkageError unavailable) {
            failure = GregTechAbi.expectedGap("GT 管线接合接口不可用", unavailable);
        }
        facts = bound;
        problem = failure;
    }

    void requireCableUpdate(World world) throws IOException {
        if (problem != null) throw problem;
        facts.graph.requireUpdate(world, false);
        updates.requireRoom(world);
    }

    void cableInstalled(TileEntity tile) throws IOException {
        requireCableUpdate(tile.getWorldObj());
        // 同步写入 TE 和 MTE 的连接位后，GT 265 的 updateConnections 会直接返回。
        // 从补齐的这节线提交原生通知，由 GT 沿所有已接侧重新唤醒旧端点。
        updates.schedule(tile, facts.meta, cable -> facts.graph.submitUpdate(cable, false));
    }

    private boolean manual(ForgeGregTechMachines.Definition machine) throws IOException {
        if (!"cable".equals(machine.family) && !"item_pipe".equals(machine.family)
            && !GregTechFluidPipeBinding.supported(machine.prototype())) return false;
        if (problem != null) throw problem;
        if (!facts.pipe.isInstance(machine.prototype())) throw gap("GT 管线原型不属于固定载体");
        return (Boolean) call(facts.style, machine.prototype());
    }

    void placement(ForgeGregTechMachines.Definition machine, SemanticValue target, World world, int[] p)
        throws IOException {
        // 连接属于管体。即便关闭了可选的流体初装，仍要检查管体及六面邻接。
        boolean fluid = GregTechFluidPipeBinding.supported(machine.prototype());
        if (fluid) GregTechFluidPipeBinding.store(machine).requireNewTopology(target);
        if (!manual(machine)) return;
        int mask = GregTechMetaState.bits(SemanticFields.get(target, "connections"));
        int color = SemanticFields.integer(target, "color", -1);
        SemanticValue covers = GregTechCoverContent.covers(target, machine.covers);
        for (ForgeDirection side : ForgeDirection.VALID_DIRECTIONS) {
            TileEntity neighbor = GregTechLoadedTiles.neighbor(world, p[0], p[1], p[2], side);
            boolean covered = SemanticFields.get(covers, GregTechCoverState.SIDES.get(side.ordinal())) != null;
            check(machine.prototype(), neighbor, side, (mask & side.flag) != 0, color, covered);
        }
    }

    void replacement(ForgeGregTechMachines.Definition machine, ForgeBlockContent.RestoreContext context)
        throws IOException {
        if (GregTechFluidPipeBinding.supported(machine.prototype())) {
            GregTechFluidPipeBinding.store(machine).checkReplacement(context);
        }
        if (!manual(machine)) return;
        Object candidate = related(machine.prototype(), context.replacement);
        if (candidate == null) throw gap("无法确认管线替换候选的原型");
        Object previous = related(candidate, context.previous);
        int color = (Byte) call(facts.color, context.replacement);
        for (ForgeDirection side : ForgeDirection.VALID_DIRECTIONS) {
            boolean open = (Boolean) call(facts.connected, candidate, side);
            if (previous != null && (Boolean) call(facts.connected, previous, side) != open)
                throw gap("管线完整替换不能改变已有玩家连接：" + side);
            TileEntity neighbor = GregTechLoadedTiles.neighbor(context.world, context.x, context.y, context.z, side);
            boolean covered = open && GregTechCoverContent.validCoverAt(context.replacement, side) != null;
            check(candidate, neighbor, side, open, color, covered);
        }
    }

    private void check(Object own, TileEntity neighbor, ForgeDirection side, boolean open, int color,
        boolean covered) throws IOException {
        Object other = related(own, neighbor);
        if (other == null) return; // 空气允许分步铺设；不同族的端点交给原生逻辑。
        ForgeDirection opposite = side.getOpposite();
        if (open != (Boolean) call(facts.connected, other, opposite)) throw gap("管线与邻管的连接方向不对称：" + side);
        if (!open) return;
        int otherColor = (Byte) call(facts.color, neighbor);
        if (color >= 0 && otherColor >= 0 && color != otherColor) throw gap("管线相邻连接染色不兼容：" + side);
        if (covered || GregTechCoverContent.validCoverAt(neighbor, opposite) != null)
            throw gap("管线相接面带盖板，无法保证原生自检保留连接：" + side);
    }

    private Object related(Object own, TileEntity tile) throws IOException {
        if (!facts.tile.isInstance(tile)) return null;
        Object meta = call(facts.meta, tile);
        if (!facts.pipe.isInstance(meta)) throw gap("管道载体缺少有效原型，无法核实相邻连接");
        // GT 265 的 connect / disconnect 只对运行时同类或父子类型递归，不按物品编号或管材判定。
        if (!own.getClass().isInstance(meta) && !meta.getClass().isInstance(own)) return null;
        if (call(facts.base, meta) != tile
            || GregTechFluidPipeBinding.supported(own) && !GregTechFluidPipeBinding.supported(meta))
            throw gap("无法确认既有管线的连接归属");
        return meta;
    }

    private static ForgeBlockContent.HostEncodingGap gap(String message) {
        return new ForgeBlockContent.HostEncodingGap(message);
    }
}
