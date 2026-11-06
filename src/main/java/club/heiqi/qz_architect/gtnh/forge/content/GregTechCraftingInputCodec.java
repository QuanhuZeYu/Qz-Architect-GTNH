package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Arrays;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechCraftingInputProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.content.ForgeSemanticNbt;

/** 来源事实与normal操作ABI分别固定；已知语义不依AE样板解析器是否可用。 */
final class GregTechCraftingInputCodec {
    static final String INPUT = "gregtech.api.metatileentity.implementations.MTEHatchInputBus";
    private static final String ROOT = "gregtech.api.metatileentity.", COMMON = ROOT + "CommonMetaTileEntity", META = ROOT + "MetaTileEntity",
        TIERED = ROOT + "implementations.MTETieredMachineBlock", HATCH = ROOT + "implementations.MTEHatch", TANK = ROOT + "implementations.MTEBasicTank";
    static final String[] MASTER_CONFIG = {"additionalConnection", "disablePatternOptimization", "showPattern", "customName", "disableSort", "disableFilter", "disableLimited"};
    private GregTechCraftingInputCodec() {}
    static int sourceSlots(ForgeGregTechMachines.Definition definition, Object prototype, GregTechCraftingInputBinding binding, boolean slave) throws IOException {
        if (definition == null || definition.prototype() != prototype || definition.pipe || !GregTechCraftingInputBinding.supported(prototype, slave)
            || definition.profiles.binding(slave ? GregTechCraftingInputProfile.SLAVE_ID : GregTechCraftingInputProfile.MASTER_ID) != binding
            || !java.util.Objects.equals(GregTechCraftingInputProfile.machine(definition.id), definition.nativeCanonical)
            || (slave ? definition.id != 2716 : definition.id != 2714 && definition.id != 2715)) throw gap("ME合成输入来源不属于当前固定2714..2716");
        return slave ? 0 : GregTechCraftingInputProfile.MASTER_SLOTS;
    }
    static SemanticValue capture(boolean slave, NBTTagCompound source, NBTTagCompound physical) throws IOException {
        NBTTagCompound config = new NBTTagCompound();
        for (String key : slave ? new String[] {"master", "reverseRecipes"} : MASTER_CONFIG)
            if (source.hasKey(key)) config.setTag(key, source.getTag(key).copy());
        String invalid = (slave ? GregTechCraftingInputProfile.SLAVE : GregTechCraftingInputProfile.MASTER).sourceProblem(ForgeSemanticNbt.project(config));
        if (!invalid.isEmpty()) throw gap(invalid);
        if (!slave) return master(source.getBoolean("additionalConnection"), source.getBoolean("disablePatternOptimization"),
            !source.hasKey("showPattern") || source.getBoolean("showPattern"), source.getBoolean("disableSort"), source.getBoolean("disableFilter"),
            !source.hasKey("disableLimited") || source.getBoolean("disableLimited"), source.hasKey("customName") ? source.getString("customName") : null);
        java.util.List<SemanticValue> offset = new ArrayList<>(); boolean linked = source.hasKey("master");
        if (linked) {
            NBTTagCompound target = source.getCompoundTag("master");
            for (String axis : Arrays.asList("x", "y", "z")) {
                if (!physical.hasKey(axis, 3) || !target.hasKey(axis, 3)) throw gap("Slave相对关系需要真实捕获格位与master的INT坐标");
                offset.add(SemanticValue.longValue(Math.subtractExact((long) target.getInteger(axis), (long) physical.getInteger(axis))));
            }
        }
        return slave(source.getBoolean("reverseRecipes"), linked, SemanticValue.list(offset));
    }
    static SemanticValue master(boolean sides, boolean optimization, boolean show, boolean sort, boolean filter, boolean limited, String name) {
        return SemanticValue.properties(SemanticValue.property("all_sides", SemanticValue.bool(sides)), SemanticValue.property("optimization_disabled", SemanticValue.bool(optimization)),
            SemanticValue.property("show_pattern", SemanticValue.bool(show)), SemanticValue.property("sort_disabled", SemanticValue.bool(sort)), SemanticValue.property("filter_disabled", SemanticValue.bool(filter)),
            SemanticValue.property("one_stack_disabled", SemanticValue.bool(limited)), SemanticValue.property("named", SemanticValue.bool(name != null)), SemanticValue.property("name", SemanticValue.text(name == null ? "" : name)));
    }
    static SemanticValue slave(boolean reverse, boolean linked, SemanticValue offset) {
        return SemanticValue.properties(SemanticValue.property("reverse_recipes", SemanticValue.bool(reverse)), SemanticValue.property("linked", SemanticValue.bool(linked)), SemanticValue.property("master_offset", offset));
    }
    static void requireActor(World world, EntityPlayer actor) throws IOException {
        if (world == null || world.isRemote || !(actor instanceof net.minecraft.entity.player.EntityPlayerMP)
            || actor.isDead || actor.worldObj != world || !world.playerEntities.contains(actor))
            throw gap("Slave复制配置需要当前同World真实服务端玩家");
    }
    static final class SourceFacts {
        final Object prototype; final Class<?> type, baseType; final boolean slave; final int id, slots, tier, metadata;
        final Object[] registry; final Field registryField, tierField; final Method name, size, real, base, baseMeta, baseId, allSides, customName, copied;
        final Field show, optimization, sort, filter, limited; final Item product; final String productName; final int productId;
        SourceFacts(Object prototype, boolean slave) throws ReflectiveOperationException, IOException {
            this.prototype = prototype; this.slave = slave; type = prototype.getClass(); ClassLoader loader = type.getClassLoader(); Class<?> ancestor = type;
            for (String owner : new String[] {slave ? GregTechCraftingInputBinding.SLAVE_TYPE : GregTechCraftingInputBinding.MASTER_TYPE, INPUT, HATCH, TANK, TIERED, META, COMMON}) {
                if (ancestor != Class.forName(owner, false, loader) || ancestor != Class.forName(owner, false, GregTechCraftingInputCodec.class.getClassLoader())) throw gap("ME合成输入exact父链/classSpace不符：" + owner);
                ancestor = ancestor.getSuperclass();
            }
            Class<?> api = Class.forName("gregtech.api.GregTechAPI", false, loader); registryField = api.getField("METATILEENTITIES");
            check(registryField, api.getName(), Class.forName("[Lgregtech.api.interfaces.metatileentity.IMetaTileEntity;", false, loader), true, true);
            registry = (Object[]) registryField.get(null); int found = -1;
            for (int candidate : slave ? new int[] {2716} : new int[] {2714, 2715}) if (registry.length > candidate && registry[candidate] == prototype) { if (found >= 0) throw gap("ME合成输入原型重复注册"); found = candidate; }
            if (found < 0) throw gap("ME合成输入不属于固定三型"); id = found; slots = slave ? 0 : 46; tier = GregTechCraftingInputProfile.tier(id);
            tierField = type.getField("mTier"); check(tierField, TIERED, byte.class, false, true);
            name = owned(type, "getMetaName", COMMON, String.class); size = mapped(type, "getSizeInventory", "func_70302_i_", COMMON, int.class); real = owned(type, "getRealInventory", COMMON, ItemStack[].class);
            check(type.getField("mInventory"), COMMON, ItemStack[].class, false, true); mapped(type, "getStackInSlot", "func_70301_a", COMMON, ItemStack.class, int.class);
            Class<?> carrier = Class.forName("gregtech.api.interfaces.tileentity.IGregTechTileEntity", false, loader), metaInterface = Class.forName("gregtech.api.interfaces.metatileentity.IMetaTileEntity", false, loader);
            base = owned(type, "getBaseMetaTileEntity", META, carrier); baseType = Class.forName(ROOT + "BaseMetaTileEntity", false, loader);
            baseMeta = owned(baseType, "getMetaTileEntity", baseType.getName(), metaInterface); baseId = owned(baseType, "getMetaTileID", baseType.getName(), int.class);
            metadata = ((Byte) call(owned(type, "getTileEntityBaseType", TIERED, byte.class), prototype)).intValue();
            ItemStack item = (ItemStack) call(owned(type, "getStackForm", META, ItemStack.class, long.class), prototype, 1L);
            if (item == null || item.getItem() == null || item.stackSize != 1 || item.getItemDamage() != id || item.getTagCompound() != null
                || item.getItem().getClass() != Class.forName("gregtech.common.blocks.ItemMachines", false, loader)) throw gap("ME合成输入成品身份不符");
            product = item.getItem(); productName = (String) Item.itemRegistry.getNameForObject(product); productId = Item.getIdFromItem(product);
            if (productName == null) throw gap("ME合成输入成品没有命名身份");
            if (slave) { copied = owned(type, "getCopiedData", type.getName(), NBTTagCompound.class, EntityPlayer.class); allSides = null; customName = null; show = optimization = sort = filter = limited = null; }
            else {
                copied = null; allSides = owned(type, "connectsToAllSides", type.getName(), boolean.class); customName = owned(type, "getCustomName", type.getName(), String.class);
                show = bool(type, "showPattern", type.getName()); optimization = bool(type, "disablePatternOptimization", type.getName());
                sort = bool(type, "disableSort", INPUT); filter = bool(type, "disableFilter", INPUT); limited = bool(type, "disableLimited", INPUT);
                if (!Boolean.valueOf(id == 2714).equals(call(owned(type, "supportsFluids", type.getName(), boolean.class), prototype))) throw gap("ME合成输入固定媒介不符");
            }
            shape(prototype); published();
        }
        void published() throws IOException {
            try { if (registryField.get(null) != registry || registry[id] != prototype || Item.itemRegistry.getObject(productName) != product || Item.getItemById(productId) != product) throw gap("ME合成输入固定注册代际变化"); }
            catch (IllegalAccessException unavailable) { throw new IOException("ME合成输入注册读取失败", unavailable); }
        }
        void definition(ForgeGregTechMachines.Definition definition) throws IOException {
            published(); if (definition == null || definition.prototype() != prototype || definition.id != id || definition.baseType != metadata || !GregTechCraftingInputProfile.machine(id).equals(definition.nativeCanonical)) throw gap("ME合成输入Definition与固定事实不符");
            ItemStack item = definition.stack(); if (item.getItem() != product || item.getItemDamage() != id || item.stackSize != 1 || item.getTagCompound() != null) throw gap("ME合成输入成品定义变化");
        }
        ItemStack[] shape(Object meta) throws IOException {
            if (meta == null || meta.getClass() != type || !GregTechCraftingInputProfile.machine(id).equals(call(name, meta)) || !Integer.valueOf(slots).equals(call(size, meta))) throw gap("ME合成输入本地类型/命名/槽布局变化");
            Object contents = call(real, meta);
            try { if (!(contents instanceof ItemStack[]) || ((ItemStack[]) contents).length != slots || tierField.getByte(meta) != tier) throw gap("ME合成输入原生backing/tier变化"); }
            catch (IllegalAccessException unavailable) { throw new IOException("ME合成输入布局读取失败", unavailable); }
            return (ItemStack[]) contents;
        }
        TileEntity live(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
            definition(definition); return live(meta);
        }
        TileEntity live(Object meta) throws IOException {
            published(); shape(meta); Object host = call(base, meta);
            if (!baseType.isInstance(host) || !(host instanceof TileEntity) || call(baseMeta, host) != meta || !Integer.valueOf(id).equals(call(baseId, host))) throw gap("ME合成输入当前载体身份变化");
            TileEntity tile = (TileEntity) host;
            if (tile.isInvalid() || tile.getWorldObj() == null || tile.getWorldObj().isRemote || tile.getWorldObj().getTileEntity(tile.xCoord, tile.yCoord, tile.zCoord) != tile) throw gap("ME合成输入需要当前服务端真实现场"); return tile;
        }
        SemanticValue configuration(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
            TileEntity tile = live(definition, meta);
            if (slave) {
                NBTTagCompound copy = (NBTTagCompound) call(copied, meta, (Object) null); NBTTagCompound input = (NBTTagCompound) copy.copy();
                NBTTagCompound position = new NBTTagCompound();
                position.setInteger("x", tile.xCoord); position.setInteger("y", tile.yCoord); position.setInteger("z", tile.zCoord); return capture(true, input, position);
            }
            try { return master((Boolean) call(allSides, meta), optimization.getBoolean(meta), show.getBoolean(meta), sort.getBoolean(meta), filter.getBoolean(meta), limited.getBoolean(meta), (String) call(customName, meta)); }
            catch (IllegalAccessException unavailable) { throw new IOException("ME合成输入配置读取失败", unavailable); }
        }
    }
    static final class OperationFacts {
        final SourceFacts source; final Method setSides, setName, paste, link, saved, pattern; final Class<?> patternType;
        final SourceFacts[] masters;
        OperationFacts(SourceFacts source) throws ReflectiveOperationException, IOException {
            this.source = source; Class<?> type = source.type;
            owned(type, "loadNBTData", type.getName(), void.class, NBTTagCompound.class); saved = owned(type, "saveNBTData", type.getName(), void.class, NBTTagCompound.class);
            owned(type, "initDefaultModes", INPUT, void.class, NBTTagCompound.class);
            if (source.slave) {
                paste = owned(type, "pasteCopiedData", type.getName(), boolean.class, EntityPlayer.class, NBTTagCompound.class);
                Class<?> masterType = Class.forName(GregTechCraftingInputBinding.MASTER_TYPE, false, type.getClassLoader());
                link = owned(type, "trySetMasterFromCoord", type.getName(), masterType, int.class, int.class, int.class);
                masters = new SourceFacts[2];
                for (int index = 0; index < masters.length; index++) {
                    int id = 2714 + index; Object prototype = source.registry.length > id ? source.registry[id] : null;
                    if (!GregTechCraftingInputBinding.supported(prototype, false)) throw gap("Slave缺少固定原生Master原型：" + id);
                    masters[index] = new SourceFacts(prototype, false);
                }
                setSides = setName = pattern = null; patternType = null;
            } else {
                paste = link = null; masters = null; setSides = owned(type, "setConnectsToAllSides", type.getName(), void.class, boolean.class); setName = owned(type, "setCustomName", type.getName(), void.class, String.class);
                mapped(type, "setInventorySlotContents", "func_70299_a", type.getName(), void.class, int.class, ItemStack.class); patternType = Class.forName("appeng.api.implementations.ICraftingPatternItem", false, type.getClassLoader());
                Class<?> details = Class.forName("appeng.api.networking.crafting.ICraftingPatternDetails", false, type.getClassLoader());
                pattern = owned(patternType, "getPatternForItem", patternType.getName(), details, ItemStack.class, World.class);
            }
        }
        LinkTarget target(World world, int x, int y, int z, SemanticValue value) throws IOException {
            if (!source.slave || !SemanticFields.flag(value, "linked")) return null;
            source.published();
            if (world == null || world.isRemote) throw gap("Slave关系需要真实服务端World");
            java.util.List<SemanticValue> offset = SemanticFields.get(value, "master_offset").list();
            int[] position = new int[3], origin = {x, y, z};
            try {
                for (int axis = 0; axis < position.length; axis++) position[axis] = Math.toIntExact(Math.addExact((long) origin[axis], offset.get(axis).bits()));
            } catch (ArithmeticException outside) { throw gap("Slave相对Master坐标超出宿主INT范围"); }
            if (position[1] < 0 || position[1] >= world.getHeight()
                || !world.getChunkProvider().chunkExists(position[0] >> 4, position[2] >> 4)) throw gap("Slave目标Master不在当前已加载合法格位");
            TileEntity tile = world.getTileEntity(position[0], position[1], position[2]);
            if (tile == null || !source.baseType.isInstance(tile)) throw gap("Slave唯一目标格位缺少真实Master载体");
            Object master = call(source.baseMeta, tile);
            for (SourceFacts fixed : masters) if (master != null && master.getClass() == fixed.type
                && Integer.valueOf(fixed.id).equals(call(source.baseId, tile)) && fixed.live(master) == tile) {
                LinkTarget target = new LinkTarget(position, tile, master, fixed); target.verify(world); return target;
            }
            throw gap("Slave唯一目标格位不是固定2714/2715 Master");
        }
        private static final class LinkTarget {
            final int[] position; final TileEntity tile; final Object master; final SourceFacts fixed;
            LinkTarget(int[] position, TileEntity tile, Object master, SourceFacts fixed) { this.position = position; this.tile = tile; this.master = master; this.fixed = fixed; }
            void verify(World world) throws IOException {
                if (tile.getWorldObj() != world || tile.xCoord != position[0] || tile.yCoord != position[1] || tile.zCoord != position[2]
                    || !world.getChunkProvider().chunkExists(position[0] >> 4, position[2] >> 4) || fixed.live(master) != tile)
                    throw gap("Slave正常入口边界的唯一Master身份已变化");
            }
        }
        void apply(ForgeGregTechMachines.Definition definition, Object meta, SemanticValue value, EntityPlayer actor) throws IOException {
            TileEntity tile = source.live(definition, meta); SemanticValue before = source.configuration(definition, meta);
            if (value.equals(before) && (!source.slave || !SemanticFields.flag(value, "linked"))) return;
            if (source.slave) {
                if (!SemanticFields.flag(value, "linked") && SemanticFields.flag(before, "linked")) throw gap("Slave已有真实链接，未链接目标不能暗清现场关系");
                requireActor(tile.getWorldObj(), actor);
                LinkTarget target = target(tile.getWorldObj(), tile.xCoord, tile.yCoord, tile.zCoord, value);
                NBTTagCompound copy = new NBTTagCompound(); copy.setString("type", "craftingInputProxy"); copy.setBoolean("reverseRecipes", SemanticFields.flag(value, "reverse_recipes"));
                if (target != null) {
                    target.verify(tile.getWorldObj());
                    NBTTagCompound position = new NBTTagCompound();
                    position.setInteger("x", target.position[0]); position.setInteger("y", target.position[1]); position.setInteger("z", target.position[2]);
                    // 此compound仅作原生复制API参数；不load/write Slave NBT来伪造链接。
                    copy.setTag("master", position);
                }
                source.live(definition, meta); requireActor(tile.getWorldObj(), actor);
                if (!Boolean.TRUE.equals(call(paste, meta, actor, copy))) throw gap("Slave正常复制配置未受理");
                if (target != null) {
                    target.verify(tile.getWorldObj()); requireActor(tile.getWorldObj(), actor);
                    if (call(link, meta, target.position[0], target.position[1], target.position[2]) != target.master)
                        throw gap("Slave正常链接入口未返回唯一当前Master");
                    target.verify(tile.getWorldObj());
                }
                NBTTagCompound persisted = new NBTTagCompound(), position = new NBTTagCompound();
                call(saved, meta, persisted); position.setInteger("x", tile.xCoord); position.setInteger("y", tile.yCoord); position.setInteger("z", tile.zCoord);
                if (!value.equals(capture(true, persisted, position))) throw gap("Slave正常链接后持久坐标或反序配置不符");
                // 不固定后续phase1的Master对象；其退役后的缓存重联继续沿GT原生命周期。
            } else {
                try { source.optimization.setBoolean(meta, SemanticFields.flag(value, "optimization_disabled")); source.show.setBoolean(meta, SemanticFields.flag(value, "show_pattern"));
                    source.sort.setBoolean(meta, SemanticFields.flag(value, "sort_disabled")); source.filter.setBoolean(meta, SemanticFields.flag(value, "filter_disabled")); source.limited.setBoolean(meta, SemanticFields.flag(value, "one_stack_disabled")); }
                catch (IllegalAccessException unavailable) { throw new IOException("ME合成输入公开工具配置写入失败", unavailable); }
                if (!Boolean.valueOf(SemanticFields.flag(value, "all_sides")).equals(call(source.allSides, meta))) call(setSides, meta, SemanticFields.flag(value, "all_sides"));
                String name = SemanticFields.flag(value, "named") ? SemanticFields.text(value, "name") : null;
                if (!java.util.Objects.equals(name, call(source.customName, meta))) call(setName, meta, name);
            }
            tile.markDirty(); if (!value.equals(source.configuration(definition, meta))) throw gap("ME合成输入normal配置完整读回不符");
        }
    }
    private static Field bool(Class<?> type, String name, String owner) throws ReflectiveOperationException, IOException { Field field = type.getField(name); check(field, owner, boolean.class, false, false); return field; }
    private static void check(Field field, String owner, Class<?> type, boolean isStatic, boolean isFinal) throws IOException {
        int modifiers = field.getModifiers(); if (!owner.equals(field.getDeclaringClass().getName()) || field.getType() != type || !Modifier.isPublic(modifiers) || Modifier.isStatic(modifiers) != isStatic || Modifier.isFinal(modifiers) != isFinal) throw gap("ME合成输入公开字段ABI不符：" + field.getName());
    }
    static Method mapped(Class<?> type, String name, String srg, String owner, Class<?> result, Class<?>... parameters) throws ReflectiveOperationException, IOException {
        try { return owned(type, name, owner, result, parameters); } catch (NoSuchMethodException unavailable) { return owned(type, srg, owner, result, parameters); }
    }
    static Method owned(Class<?> type, String name, String owner, Class<?> result, Class<?>... parameters) throws ReflectiveOperationException, IOException {
        Method method = type.getMethod(name, parameters); if (!owner.equals(method.getDeclaringClass().getName()) || method.getReturnType() != result || !Modifier.isPublic(method.getModifiers()) || Modifier.isStatic(method.getModifiers())) throw gap("ME合成输入公开方法ABI不符：" + name); return method;
    }
    static Object call(Method method, Object owner, Object... arguments) throws IOException {
        try { return method.invoke(owner, arguments); } catch (ReflectiveOperationException | RuntimeException failure) { throw new IOException("ME合成输入原生入口失败：" + method.getName(), ForgeGregTechMachines.cause(failure)); }
    }
    static ForgeBlockContent.HostEncodingGap gap(String reason) { return new ForgeBlockContent.HostEncodingGap(reason); }
}
