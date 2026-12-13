package club.heiqi.qz_architect.gtnh.forge.content.enderio.conduit;

import static club.heiqi.qz_architect.core.content.SemanticFields.get;
import static club.heiqi.qz_architect.core.content.SemanticFields.text;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.function.BooleanSupplier;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.ForgeDirection;

import crazypants.enderio.conduit.ConnectionMode;
import crazypants.enderio.conduit.IConduit;

import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.enderio.conduit.ConduitKind;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent.HostEncodingGap;

/** 一次宿主操作独占的离线管件。未写入前核工厂、操作者和邻面；挂载后只由原生加入钩子建立双向邻接。 */
final class ConduitAssembly {
    private final ConduitCatalog catalog;
    private final WorldServer world;
    private final int x;
    private final int y;
    private final int z;
    private final SemanticValue state;
    private final ConduitNeighbors neighbors;
    private final EntityPlayerMP actor;
    private final List<Part> parts = new ArrayList<>();

    ConduitAssembly(ConduitCatalog catalog, WorldServer world, int x, int y, int z, SemanticValue state, UUID actorId)
        throws HostEncodingGap {
        this.catalog = catalog;
        this.world = world;
        this.x = x;
        this.y = y;
        this.z = z;
        this.state = state;
        catalog.check(state);
        neighbors = new ConduitNeighbors(catalog, world, x, y, z, state);
        actor = actor(world, actorId);
        for (SemanticValue pipe : get(state, "conduits").propertyValues().values()) {
            ConduitKind kind = ConduitKind.of(pipe);
            int isolated = neighbors.isolation(kind, null);
            IConduit fresh = catalog.create(pipe, actor, isolated);
            parts.add(new Part(kind, fresh, isolated));
        }
    }

    private static EntityPlayerMP actor(WorldServer world, UUID id) throws HostEncodingGap {
        for (Object entry : world.playerEntities) {
            if (!(entry instanceof EntityPlayerMP) || entry instanceof FakePlayer) continue;
            EntityPlayerMP player = (EntityPlayerMP) entry;
            if (player.getUniqueID().equals(id) && player.worldObj == world && player.isEntityAlive()) return player;
        }
        throw new HostEncodingGap("安装导管需要目标世界的真实在线玩家");
    }

    void check() throws HostEncodingGap {
        catalog.check(state);
        if (world.captureBlockSnapshots || actor(world, actor.getUniqueID()) != actor)
            throw new HostEncodingGap("导管施工世界或操作者已变化");
        for (Part part : parts) {
            if (part.isolated != neighbors.isolation(part.kind, part.conduit)) throw new HostEncodingGap("导管安装前邻接条件已变化");
        }
    }

    void attach(TileEntity tile, BooleanSupplier live) throws IOException {
        check();
        ConduitBundleAccess bundle = catalog.bundle;
        bundle.requireEmpty(tile);
        for (Part part : parts) {
            requireMounted(tile, live);
            Class<? extends IConduit> base = part.conduit.getBaseConduitType();
            if (part.isolated != neighbors.isolation(part.kind, part.conduit) || bundle.get(tile, base) != null)
                throw new IOException("导管加入前管位或邻接已变化");
            bundle.add(tile, part.conduit);
            requireMounted(tile, live);
            Object owner = part.conduit.getBundle();
            if (owner != tile || bundle.get(tile, base) != part.conduit)
                throw new IOException("原生管束未接纳指定管件");
            restorePorts(part);
        }
        tile.markDirty();
        requireMounted(tile, live);
        NBTTagCompound actual = new NBTTagCompound();
        tile.writeToNBT(actual);
        SemanticValue observed = ConduitCodec.read(catalog, actual);
        if (!get(state, "conduits").equals(get(observed, "conduits"))) throw new IOException("导管档位或面配置写后读回不符");
        requireMounted(tile, live);
    }

    private void restorePorts(Part part) throws IOException {
        SemanticValue pipe = get(get(state, "conduits"), part.kind.family);
        for (ForgeDirection side : ForgeDirection.VALID_DIRECTIONS) {
            if ((part.isolated & side.flag) == 0) continue;
            // 扳手断开邻管不会清除端口配置。只在原生扫描结束后还原本端，不调用断网或强制重连。
            SemanticValue face = get(get(pipe, "faces"), ConduitCodec.name(side));
            ConnectionMode wanted = ConnectionMode.valueOf(text(face, "mode").toUpperCase(Locale.ROOT));
            if (part.conduit.getConnectionMode(side) != wanted) part.conduit.setConnectionMode(side, wanted);
        }
        neighbors.verify(part.kind, part.conduit);
    }

    private void requireMounted(TileEntity tile, BooleanSupplier live) throws IOException {
        if (!live.getAsBoolean() || world.captureBlockSnapshots || tile.isInvalid() || tile.getWorldObj() != world
            || tile.xCoord != x || tile.yCoord != y || tile.zCoord != z || world.getTileEntity(x, y, z) != tile
            || world.getBlock(x, y, z) != catalog.block || world.getBlockMetadata(x, y, z) != 0
            || actor(world, actor.getUniqueID()) != actor) throw new IOException("导管施工资格或已挂载主体发生变化");
    }

    private static final class Part {
        final ConduitKind kind;
        final IConduit conduit;
        final int isolated;

        Part(ConduitKind kind, IConduit conduit, int isolated) {
            this.kind = kind;
            this.conduit = conduit;
            this.isolated = isolated;
        }
    }
}
