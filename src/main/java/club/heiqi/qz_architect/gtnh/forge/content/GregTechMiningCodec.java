package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.common.util.ForgeDirection;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMiningProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.content.ForgeSemanticNbt;

/** 来源配置不依赖工具 ABI；固定 Facts 的 private 字段仅用于读回，写入始终经过原工具回调。 */
final class GregTechMiningCodec {
    static final String ROOT = "gregtech.api.metatileentity.", BASIC = ROOT + "implementations.MTEBasicMachine";
    private static final String COMMON = ROOT + "CommonMetaTileEntity", META = ROOT + "MetaTileEntity",
        TANK = ROOT + "implementations.MTEBasicTank", TIERED = ROOT + "implementations.MTETieredMachineBlock";
    private GregTechMiningCodec() {}
    static int sourceTier(ForgeGregTechMachines.Definition definition, Object prototype, GregTechMiningBinding binding, boolean pump) throws IOException {
        if (definition == null || definition.prototype() != prototype || !GregTechMiningBinding.supported(prototype, pump)
            || definition.profiles.binding(profile(pump).id()) != binding || definition.pipe) throw gap("采掘机来源不属本次固定 Binding");
        int tier = GregTechMiningProfile.tier(pump, definition.nativeCanonical);
        if (tier < 0 || definition.id != GregTechMiningProfile.nativeId(pump, tier)) throw gap("采掘机来源不属已核三款注册");
        return tier;
    }
    static GregTechMiningProfile profile(boolean pump) { return pump ? GregTechMiningProfile.PUMP : GregTechMiningProfile.MINER; }
    static SemanticValue capture(NBTTagCompound source, boolean pump, int tier) throws IOException {
        String invalid = profile(pump).sourceProblem(ForgeSemanticNbt.project(source)); if (!invalid.isEmpty()) throw gap(invalid);
        // 缺省半径沿构造；旧泵 load 对缺省回缩字段读取 false，不能按新机构造 true 猜旧来源。
        int radius = source.hasKey("radiusConfig") ? source.getInteger("radiusConfig") : GregTechMiningProfile.maximumRadius(pump, tier);
        SemanticValue value = GregTechMiningProfile.values(pump, radius, source.getBoolean("mDisallowRetract"));
        invalid = profile(pump).validate(value, tier); if (!invalid.isEmpty()) throw gap(invalid);
        return value;
    }
    static final class Facts {
        final Object prototype; final boolean pump; final Class<?> type, carrierType; final Object[] registry;
        final Field registryField, tier, inputCount, outputItems, radius, retract, main;
        final Method name, size, real, get, set, input, output, special, select, metadata, base, baseMeta, baseId, front, screw, solder;
        final int id, tierValue, baseMetadata, productId; final String canonical, productName; final Item product;
        Facts(Object prototype, boolean pump) throws ReflectiveOperationException, IOException {
            this.prototype = prototype; this.pump = pump; type = prototype.getClass(); ClassLoader loader = type.getClassLoader(); Class<?> ancestor = type;
            String exact = pump ? GregTechMiningBinding.PUMP_TYPE : GregTechMiningBinding.MINER_TYPE;
            for (String owner : new String[] {exact, BASIC, TANK, TIERED, META, COMMON}) {
                if (ancestor != nativeClass(owner, loader)) throw gap("采掘机 exact 父链变化：" + owner);
                ancestor = ancestor.getSuperclass();
            }
            Class<?> api = nativeClass("gregtech.api.GregTechAPI", loader); registryField = api.getField("METATILEENTITIES");
            publicField(registryField, api.getName(), nativeClass("[Lgregtech.api.interfaces.metatileentity.IMetaTileEntity;", loader), true, true);
            registry = (Object[]) registryField.get(null);
            tier = type.getField("mTier"); publicField(tier, TIERED, byte.class, false, true); tierValue = tier.getByte(prototype);
            name = owned(type, "getMetaName", COMMON, String.class); canonical = (String) call(name, prototype);
            id = GregTechMiningProfile.nativeId(pump, tierValue);
            if (id < 0 || !GregTechMiningProfile.machine(pump, tierValue).equals(canonical) || registry.length <= id || registry[id] != prototype) throw gap("采掘机原型不属已核注册身份");
            inputCount = type.getField("mInputSlotCount"); publicField(inputCount, BASIC, int.class, false, true);
            outputItems = type.getField("mOutputItems"); publicField(outputItems, BASIC, ItemStack[].class, false, true);
            main = type.getField("mMainFacing"); publicField(main, BASIC, ForgeDirection.class, false, false);
            radius = readable(type, "radiusConfig", int.class); retract = pump ? readable(type, "mDisallowRetract", boolean.class) : null;
            size = GregTechInventoryAbi.size(type, COMMON); get = GregTechInventoryAbi.get(type, COMMON); set = GregTechInventoryAbi.set(type, META);
            real = owned(type, "getRealInventory", COMMON, ItemStack[].class);
            input = owned(type, "getInputSlot", BASIC, int.class); output = owned(type, "getOutputSlot", BASIC, int.class);
            special = owned(type, "getSpecialSlotIndex", BASIC, int.class); select = owned(type, "allowSelectCircuit", BASIC, boolean.class);
            metadata = owned(type, "getTileEntityBaseType", TIERED, byte.class); baseMetadata = (Byte) call(metadata, prototype);
            Class<?> tile = nativeClass("gregtech.api.interfaces.tileentity.IGregTechTileEntity", loader);
            base = owned(type, "getBaseMetaTileEntity", META, tile); carrierType = nativeClass(ROOT + "BaseMetaTileEntity", loader);
            baseMeta = owned(carrierType, "getMetaTileEntity", carrierType.getName(), nativeClass("gregtech.api.interfaces.metatileentity.IMetaTileEntity", loader));
            baseId = owned(carrierType, "getMetaTileID", carrierType.getName(), int.class);
            front = owned(carrierType, "getFrontFacing", carrierType.getName(), ForgeDirection.class);
            screw = owned(type, "onScrewdriverRightClick", exact, void.class, ForgeDirection.class, EntityPlayer.class, float.class, float.class, float.class, ItemStack.class);
            solder = pump ? owned(type, "onSolderingToolRightClick", exact, boolean.class, ForgeDirection.class, ForgeDirection.class, EntityPlayer.class, float.class, float.class, float.class, ItemStack.class) : null;
            owned(type, "saveNBTData", exact, void.class, NBTTagCompound.class); owned(type, "loadNBTData", exact, void.class, NBTTagCompound.class);
            owned(type, "initDefaultModes", BASIC, void.class, NBTTagCompound.class);
            ItemStack form = (ItemStack) call(owned(type, "getStackForm", META, ItemStack.class, long.class), prototype, 1L);
            if (form == null || form.stackSize != 1 || form.getItemDamage() != id || form.getTagCompound() != null || form.getItem() == null
                || form.getItem().getClass() != nativeClass("gregtech.common.blocks.ItemMachines", loader)) throw gap("采掘机成品身份变化");
            product = form.getItem(); productId = Item.getIdFromItem(product); productName = (String) Item.itemRegistry.getNameForObject(product);
            shape(prototype, true);
            if (!GregTechMiningProfile.values(pump, GregTechMiningProfile.maximumRadius(pump, tierValue), true).equals(configuration(prototype))) throw gap("采掘机原型工具缺省配置变化");
        }
        void published() throws IOException {
            try {
                if (registryField.get(null) != registry || registry.length <= id || registry[id] != prototype || tier.getByte(prototype) != tierValue
                    || !canonical.equals(call(name, prototype)) || productName == null || Item.itemRegistry.getObject(productName) != product || Item.getItemById(productId) != product)
                    throw gap("采掘机固定原型或成品注册引用变化");
            } catch (IllegalAccessException failure) { throw new IOException("采掘机固定注册读取失败", failure); }
        }
        void definition(ForgeGregTechMachines.Definition definition) throws IOException {
            published();
            if (definition.prototype() != prototype || definition.id != id || !canonical.equals(definition.nativeCanonical) || definition.baseType != baseMetadata
                || definition.pipe || definition.circuitSlot != -1 || definition.stack().getItem() != product) throw gap("采掘机 Definition 与固定原型不符");
        }
        ItemStack[] shape(Object meta, boolean detached) throws IOException {
            published();
            try {
                if (meta == null || meta.getClass() != type || !(meta instanceof IInventory)) throw gap("采掘机现场 exact 类型不符");
                ItemStack[] slots = (ItemStack[]) call(real, meta), outputShape = (ItemStack[]) outputItems.get(meta);
                if (tier.getByte(meta) != tierValue || !canonical.equals(call(name, meta)) || slots == null || slots.length != GregTechMiningProfile.INVENTORY_SLOTS
                    || (Integer) call(size, meta) != slots.length || inputCount.getInt(meta) != 2 || outputShape == null || outputShape.length != 2
                    || (Integer) call(input, meta) != 5 || (Integer) call(output, meta) != 7 || (Integer) call(special, meta) != 3
                    || !Boolean.FALSE.equals(call(select, meta)) || (Byte) call(metadata, meta) != baseMetadata) throw gap("采掘机固定十槽、等级或输入输出形状变化");
                for (int slot = 0; slot < slots.length; slot++) if (call(get, meta, slot) != slots[slot]) throw gap("采掘机原库存引用不一致");
                Object carrier = call(base, meta);
                if (carrier == null || carrier.getClass() != carrierType || call(baseMeta, carrier) != meta || (Integer) call(baseId, carrier) != id) throw gap("采掘机本地载体引用不符");
                TileEntity tile = (TileEntity) carrier;
                if (tile.getWorldObj() == null) { if (!detached) throw gap("采掘机现场缺服务端世界"); }
                else if (tile.getWorldObj().isRemote || tile.getWorldObj().getTileEntity(tile.xCoord, tile.yCoord, tile.zCoord) != tile
                    || tile.getWorldObj().getBlockMetadata(tile.xCoord, tile.yCoord, tile.zCoord) != baseMetadata) throw gap("采掘机现场世界或 metadata 变化");
                return slots;
            } catch (IllegalAccessException failure) { throw new IOException("采掘机现场形状读取失败", failure); }
        }
        SemanticValue configuration(Object meta) throws IOException {
            shape(meta, meta == prototype);
            try {
                SemanticValue value = GregTechMiningProfile.values(pump, radius.getInt(meta), pump && retract.getBoolean(meta));
                String invalid = profile(pump).validate(value, tierValue); if (!invalid.isEmpty()) throw gap(invalid);
                return value;
            } catch (IllegalAccessException failure) { throw new IOException("采掘工具配置读取失败", failure); }
        }
        void requireActor(Object meta, EntityPlayer actor) throws IOException {
            if (actor == null || actor.isDead || actor instanceof net.minecraftforge.common.util.FakePlayer || actor.worldObj == null
                || actor.worldObj.isRemote || !actor.worldObj.playerEntities.contains(actor)) throw gap("采掘配置变化需要服务端真实授权玩家的工具入口");
            // null 是即将正常初始化的载体；尚未挂世界，由调用端核目标世界与玩家。
            if (meta != null) {
                shape(meta, false); TileEntity tile = (TileEntity) call(base, meta);
                if (actor.worldObj != tile.getWorldObj()) throw gap("采掘工具操作者与目标不在同一世界");
            }
        }
        private ForgeDirection side(Object meta) throws IOException {
            try {
                ForgeDirection facing = (ForgeDirection) call(front, call(base, meta)), mainFacing = (ForgeDirection) main.get(meta);
                for (ForgeDirection side : ForgeDirection.VALID_DIRECTIONS) if (side != facing && side != mainFacing) return side;
                throw gap("采掘机缺少不改变共同配置的工具侧面");
            } catch (IllegalAccessException failure) { throw new IOException("采掘工具面读取失败", failure); }
        }
        void apply(Object meta, SemanticValue value, EntityPlayer actor) throws IOException {
            SemanticValue current = configuration(meta); if (value.equals(current)) return;
            requireActor(meta, actor); boolean sneaking = actor.isSneaking(); int wanted = SemanticFields.integer(value, "radius", -1);
            ItemStack[] slots = shape(meta, false), held = new ItemStack[slots.length];
            for (int i = 0; i < slots.length; i++) held[i] = slots[i] == null ? null : slots[i].copy();
            int maximum = GregTechMiningProfile.maximumRadius(pump, tierValue);
            // 原工具按玩家实际蹲姿走完整闭环；不改姿态、不造工具、不直写 private 字段。
            for (int i = 0; SemanticFields.integer(current, "radius", -1) != wanted && i < maximum; i++) {
                requireActor(meta, actor); if (actor.isSneaking() != sneaking) throw new IOException("采掘配置写入期间玩家蹲姿变化");
                int before = SemanticFields.integer(current, "radius", -1);
                call(screw, meta, side(meta), actor, 0.5F, 0.5F, 0.5F, null);
                current = configuration(meta); int expected = sneaking ? before == 0 ? maximum : before - 1 : before == maximum ? 0 : before + 1;
                if (SemanticFields.integer(current, "radius", -1) != expected) throw new IOException("采掘半径原工具循环读回不符");
            }
            if (SemanticFields.integer(current, "radius", -1) != wanted) throw new IOException("采掘工具有限循环未达目标半径");
            if (pump && SemanticFields.flag(current, "disallow_retract") != SemanticFields.flag(value, "disallow_retract")) {
                requireActor(meta, actor); ForgeDirection side = side(meta);
                if (!Boolean.TRUE.equals(call(solder, meta, side, side, actor, 0.5F, 0.5F, 0.5F, null))) throw new IOException("泵原焊接工具拒绝回缩开关");
            }
            if (!value.equals(configuration(meta))) throw new IOException("采掘工具配置未完整读回");
            slots = shape(meta, false);
            for (int i = 0; i < slots.length; i++) if (!ItemStack.areItemStacksEqual(held[i], slots[i])) throw new IOException("采掘工具回调改变真实库存");
            ((IInventory) meta).markDirty();
        }
    }
    private static Field readable(Class<?> type, String name, Class<?> result) throws ReflectiveOperationException, IOException {
        Field field = type.getDeclaredField(name);
        if (field.getType() != result || !Modifier.isPrivate(field.getModifiers()) || Modifier.isStatic(field.getModifiers()) || Modifier.isFinal(field.getModifiers())) throw gap("采掘只读配置字段声明变化：" + name);
        field.setAccessible(true); return field;
    }
    private static Class<?> nativeClass(String name, ClassLoader loader) throws ClassNotFoundException, IOException {
        Class<?> type = Class.forName(name, false, loader);
        if (type != Class.forName(name, false, GregTechMiningCodec.class.getClassLoader())) throw gap("采掘 classSpace 变化：" + name);
        return type;
    }
    private static void publicField(Field field, String owner, Class<?> type, boolean global, boolean immutable) throws IOException {
        int flags = field.getModifiers();
        if (!field.getDeclaringClass().getName().equals(owner) || field.getType() != type || !Modifier.isPublic(flags)
            || Modifier.isStatic(flags) != global || Modifier.isFinal(flags) != immutable) throw gap("采掘字段最近声明变化：" + field.getName());
    }
    private static Method owned(Class<?> type, String name, String owner, Class<?> result, Class<?>... arguments) throws ReflectiveOperationException, IOException {
        Method method = type.getMethod(name, arguments); int flags = method.getModifiers();
        if (!method.getDeclaringClass().getName().equals(owner) || method.getReturnType() != result || !Modifier.isPublic(flags) || Modifier.isStatic(flags)) throw gap("采掘公开 ABI 最近声明变化：" + name);
        return method;
    }
    static Object call(Method method, Object target, Object... arguments) throws IOException {
        try { return method.invoke(target, arguments); }
        catch (ReflectiveOperationException | RuntimeException failure) { throw new IOException("采掘原生调用失败：" + method.getName(), ForgeGregTechMachines.cause(failure)); }
    }
    static ForgeBlockContent.HostEncodingGap gap(String reason) { return new ForgeBlockContent.HostEncodingGap(reason); }
}
