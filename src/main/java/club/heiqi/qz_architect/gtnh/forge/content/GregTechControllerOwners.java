package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.lang.reflect.Method;
import java.util.UUID;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.tileentity.TileEntity;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.call;
import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.method;

/** 固定控制器载体的原生所有者接口，供候选赋主和拆机预检共用。 */
final class GregTechControllerOwners {
    private final GregTechMetaFacts.Carrier carrier;
    private final String label;
    private final Method ownerName, ownerUuid, setOwnerName, setOwnerUuid;

    GregTechControllerOwners(GregTechMetaFacts.Carrier carrier, String label) throws ReflectiveOperationException, IOException {
        this.carrier = carrier;
        this.label = label;
        Class<?> base = carrier.carrierType;
        ownerName = method(base, "getOwnerName", GregTechMetaFacts.BASE, String.class);
        ownerUuid = method(base, "getOwnerUuid", GregTechMetaFacts.BASE, UUID.class);
        setOwnerName = method(base, "setOwnerName", GregTechMetaFacts.BASE, String.class, String.class);
        setOwnerUuid = method(base, "setOwnerUuid", GregTechMetaFacts.BASE, void.class, UUID.class);
    }

    void preflightRemoval(TileEntity tile, Object meta, int id, int metadata) throws IOException {
        if (carrier.live(meta, id, metadata, false, label + "移除") != tile) throw gap("拆机载体引用变化");
        Object name = call(ownerName, tile);
        if (!(call(ownerUuid, tile) instanceof UUID) || !(name instanceof String) || ((String) name).trim().isEmpty())
            throw gap("原生载体缺少合法所有者，无法执行拆机生命周期");
    }

    void prepareNew(TileEntity tile, Object meta, int id, int metadata, EntityPlayer actor) throws IOException {
        if (tile == null || tile.getWorldObj() != null || tile.isInvalid()) throw gap("新机赋主需要有效的未挂载载体");
        if (carrier.live(meta, id, metadata, true, label + "新机") != tile) throw gap("新机载体引用变化");
        EntityPlayer player = GregTechActors.require(actor == null ? null : actor.worldObj, actor);
        UUID identity = player.getUniqueID();
        String name = player.getDisplayName();
        if (identity == null || name == null || name.trim().isEmpty()) throw gap("新机赋主缺少有效操作者身份");

        // 创造恢复以本次真实玩家赋主，为原生拆机的停电追踪保留有效 UUID。
        call(setOwnerName, tile, name);
        call(setOwnerUuid, tile, identity);
        if (!name.equals(call(ownerName, tile)) || !identity.equals(call(ownerUuid, tile))) throw gap("新机归属读回不符");
    }

    private IOException gap(String detail) { return GregTechMetaFacts.gap(label + "：" + detail); }
}
