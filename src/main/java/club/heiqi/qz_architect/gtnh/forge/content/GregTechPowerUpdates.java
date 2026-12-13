package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.call;
import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.method;

import java.io.IOException;
import java.lang.reflect.Method;
import java.util.ArrayDeque;
import java.util.IdentityHashMap;
import java.util.Map;

import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.world.WorldEvent;
import org.apache.logging.log4j.LogManager;

import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;

/** 只在供电载体预热后触发一次原生刷新；建图、供电和锁仍由 GT 自己处理。 */
public final class GregTechPowerUpdates {
    // GT 265 要求年龄 > 20 且倒计时恰为 0。重载后的旧端点也从零计龄，
    // 过早的补线通知会把初值 30 改成 10，让旧端点也错过建图窗口。
    private static final int WARMUP = 20;
    private static final int MAX_PENDING = 32768;
    private static final int PER_TICK = 256;
    private final Map<World, ArrayDeque<Pending>> queues = new IdentityHashMap<>();

    interface Refresh {
        void run(TileEntity tile) throws IOException;
    }

    /** 机器的原生能力与管线独立绑定，只共享各世界的延时额度。 */
    static final class Endpoints {
        private final GregTechPowerUpdates updates;
        private final Method input, output, timer, delay, meta;

        Endpoints(Class<?> base, GregTechPowerUpdates updates) throws ReflectiveOperationException, IOException {
            this.updates = updates;
            String owner = base.getName();
            input = method(base, "isEnetInput", owner, boolean.class);
            output = method(base, "isEnetOutput", owner, boolean.class);
            timer = method(base, "getTimer", owner, long.class);
            delay = method(base, "setCableUpdateDelay", owner, void.class, int.class);
            meta = method(base, "getMetaTileEntity", owner,
                GregTechAbi.nativeClass("gregtech.api.interfaces.metatileentity.IMetaTileEntity", base.getClassLoader()));
        }

        private boolean electrical(TileEntity tile) throws IOException {
            return (Boolean) call(input, tile) || (Boolean) call(output, tile);
        }

        void preflight(World world, TileEntity candidate) throws IOException {
            // 生存放置前尚无真实载体，不在未挂载的原型上询问电气模式。
            if (updates.full(world) && (candidate == null || electrical(candidate))) updates.requireRoom(world);
        }

        void installed(TileEntity tile) throws IOException {
            if (electrical(tile)) updates.schedule(tile, meta, this::retime);
        }

        private void retime(TileEntity tile) throws IOException {
            long age = (Long) call(timer, tile);
            // 实体可能晚于世界首刻开始工作。让下一次零点落在其自然可建图期内。
            int remaining = age >= WARMUP ? 1 : WARMUP - (int) age;
            call(delay, tile, remaining);
        }
    }

    void register() {
        FMLCommonHandler.instance().bus().register(this);
        MinecraftForge.EVENT_BUS.register(this);
    }

    private boolean full(World world) {
        ArrayDeque<Pending> pending = queues.get(world);
        return pending != null && pending.size() >= MAX_PENDING;
    }

    void requireRoom(World world) throws IOException {
        if (full(world)) throw new ForgeBlockContent.HostEncodingGap("GT 供电待刷新队列已满");
    }

    void schedule(TileEntity tile, Method current, Refresh refresh) throws IOException {
        World world = tile.getWorldObj();
        if (world == null || world.isRemote || tile.isInvalid() || !GregTechLoadedTiles.installed(tile))
            throw new IOException("供电载体已离开安装位置");
        requireRoom(world);
        Object meta = call(current, tile);
        if (meta == null) throw new IOException("供电载体缺少有效原型");
        queues.computeIfAbsent(world, key -> new ArrayDeque<>())
            .addLast(new Pending(tile, current, meta, refresh, world.getTotalWorldTime() + WARMUP));
    }

    @SubscribeEvent
    public void tick(TickEvent.WorldTickEvent event) {
        World world = event.world;
        if (event.phase != TickEvent.Phase.END || world.isRemote) return;
        ArrayDeque<Pending> pending = queues.get(world);
        if (pending == null) return;
        long now = world.getTotalWorldTime();
        for (int i = 0; i < PER_TICK && !pending.isEmpty() && pending.peekFirst().due <= now; i++) {
            Pending update = pending.removeFirst();
            TileEntity tile = update.tile;
            if (tile.isInvalid() || tile.getWorldObj() != world || tile.xCoord != update.x || tile.yCoord != update.y
                || tile.zCoord != update.z || !GregTechLoadedTiles.installed(tile)) continue;
            try {
                if (call(update.current, tile) == update.meta) update.refresh.run(tile);
            } catch (IOException failure) {
                LogManager.getLogger(GregTechPowerUpdates.class).error("GT 供电刷新失败，维度 "
                    + world.provider.dimensionId + " @ " + tile.xCoord + "," + tile.yCoord + "," + tile.zCoord, failure);
            }
        }
        if (pending.isEmpty()) queues.remove(world);
    }

    @SubscribeEvent
    public void unload(WorldEvent.Unload event) {
        if (!event.world.isRemote) queues.remove(event.world);
    }

    private static final class Pending {
        final TileEntity tile;
        final Method current;
        final Object meta;
        final Refresh refresh;
        final int x, y, z;
        final long due;

        Pending(TileEntity tile, Method current, Object meta, Refresh refresh, long due) {
            this.tile = tile;
            this.current = current;
            this.meta = meta;
            this.refresh = refresh;
            this.x = tile.xCoord;
            this.y = tile.yCoord;
            this.z = tile.zCoord;
            this.due = due;
        }
    }
}
