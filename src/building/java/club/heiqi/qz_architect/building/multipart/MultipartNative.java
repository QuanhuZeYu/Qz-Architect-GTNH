package club.heiqi.qz_architect.building.multipart;

import java.io.IOException;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;

import club.heiqi.qz_architect.building.multipart.MultipartState.Part;
import club.heiqi.qz_architect.core.construction.ConstructionData.Material;
import club.heiqi.qz_architect.core.instance.MaterialContainer;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent.HostEncodingGap;
import club.heiqi.qz_architect.platform.forge.instance.ForgeStoredItems;

/** 可选模组的 ABI 仅在宿主加载后解析；不缓存服务器分配的材料编号。 */
final class MultipartNative {
    private final Class<?> tile, micro;
    private final Constructor<?> coord;
    private final Method lookup, item, product, factory, load, save, canPlace, add;
    private final Method fromTag, partList, canReplace, description, send;

    MultipartNative() throws ReflectiveOperationException {
        tile = Class.forName("codechicken.multipart.TileMultipart");
        micro = Class.forName("codechicken.microblock.Microblock");
        Class<?> point = Class.forName("codechicken.lib.vec.BlockCoord");
        Class<?> part = Class.forName("codechicken.multipart.TMultiPart");
        coord = point.getConstructor(int.class, int.class, int.class);
        lookup = Class.forName("codechicken.microblock.MicroMaterialRegistry").getMethod("getMaterial", String.class);
        item = lookup.getReturnType().getMethod("getItem");
        product = Class.forName("codechicken.microblock.ItemMicroPart")
            .getMethod("create", int.class, int.class, String.class);
        factory = Class.forName("codechicken.multipart.MultiPartRegistry")
            .getMethod("loadPart", String.class, NBTTagCompound.class);
        load = micro.getMethod("load", NBTTagCompound.class);
        save = micro.getMethod("save", NBTTagCompound.class);
        canPlace = tile.getMethod("canPlacePart", World.class, point, part);
        add = tile.getMethod("addPart", World.class, point, part);
        fromTag = tile.getMethod("createFromNBT", NBTTagCompound.class);
        partList = tile.getMethod("jPartList");
        canReplace = tile.getMethod("canReplacePart", part, part);
        description = Class.forName("codechicken.multipart.handler.MultipartSPH")
            .getMethod("getDescPacket", Chunk.class, Iterator.class);
        send = description.getReturnType().getMethod("sendToChunk", World.class, int.class, int.class);
    }

    ItemStack material(String name) throws ReflectiveOperationException {
        Object value = lookup.invoke(null, name);
        if (value == null || value.getClass().getName().contains("MissingMicroMaterial")) return null;
        ItemStack stack = (ItemStack) item.invoke(value);
        return stack == null || stack.getItem() == null ? null : stack.copy();
    }

    List<Material> products(Part part) throws IOException, ReflectiveOperationException {
        List<Integer> damages = new ArrayList<>();
        MultipartSemantics.products(part, damages::add);
        List<Material> result = new ArrayList<>();
        for (int damage : damages) {
            ItemStack stack = (ItemStack) product.invoke(null, 1, damage, part.material);
            MaterialContainer.Key key = ForgeStoredItems.key(stack);
            if (key == null || !"ForgeMicroblock:microblock".equals(key.identity) || key.damage != damage
                || ForgeStoredItems.restore(key, 1) == null) {
                throw new HostEncodingGap("无法回读微方块成品：" + part.material);
            }
            result.add(new Material(key.identity, key.damage, 1, key.tag()));
        }
        return result;
    }

    Object prepare(Part part) throws ReflectiveOperationException, HostEncodingGap {
        NBTTagCompound tag = MultipartTags.tag(part);
        String id = tag.getString("id");
        Object value = factory.invoke(null, id, tag);
        if (!micro.isInstance(value)) throw new HostEncodingGap("微方块工厂缺失：" + id);
        load.invoke(value, tag);
        NBTTagCompound check = new NBTTagCompound();
        check.setString("id", id);
        save.invoke(value, check);
        if (!tag.equals(check)) throw new HostEncodingGap("原生微方块材料或形状无法回读：" + part.material);
        return value;
    }

    TileEntity restore(NBTTagCompound tag) throws ReflectiveOperationException, HostEncodingGap {
        // 原生工厂只消费独立副本，不能改写最终阶段仍要使用的资料。
        Object value = fromTag.invoke(null, tag.copy());
        if (!tile.isInstance(value)) throw new HostEncodingGap("原生工厂未生成同格载体");
        // 原生存档加载本身不裁决部件遮挡；去掉自身后按其余部件逐件验证。
        for (Object part : (List<?>) partList.invoke(value)) {
            if (!micro.isInstance(part) || !Boolean.TRUE.equals(canReplace.invoke(value, part, part))) {
                throw new HostEncodingGap("同格恢复含未知或相互遮挡的部件");
            }
        }
        return (TileEntity) value;
    }

    void publish(TileEntity value) throws ReflectiveOperationException, IOException {
        World world = value.getWorldObj();
        Chunk chunk = world.getChunkFromBlockCoords(value.xCoord, value.zCoord);
        Object packet = description.invoke(null, chunk, Collections.singletonList(value).iterator());
        if (packet == null) throw new IOException("原生同格载体没有同步数据");
        send.invoke(packet, world, chunk.xPosition, chunk.zPosition);
    }

    NBTTagCompound read(TileEntity value) {
        if (!tile.isInstance(value) || value.isInvalid()) return null;
        NBTTagCompound tag = new NBTTagCompound();
        value.writeToNBT(tag);
        return tag;
    }

    Object position(int[] p) throws ReflectiveOperationException {
        return coord.newInstance(p[0], p[1], p[2]);
    }

    boolean canPlace(World world, Object point, Object part) throws ReflectiveOperationException {
        return Boolean.TRUE.equals(canPlace.invoke(null, world, point, part));
    }

    Object place(World world, Object point, Object part) throws ReflectiveOperationException {
        return add.invoke(null, world, point, part);
    }
}
