package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidStack;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechCokeProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 来源只识别本地backing/存量；配方和正常写入口只服务新的付料差量。 */
final class GregTechCokeCodec {
    static final String COKE = "gregtech.common.tileentities.machines.multi.MTECokeOven", HATCH = "gregtech.api.metatileentity.implementations.MTEHatchCokeOven",
        HATCH_BASE = "gregtech.api.metatileentity.implementations.MTEHatch", TANK = "gregtech.api.metatileentity.implementations.MTEBasicTank", TIERED = "gregtech.api.metatileentity.implementations.MTETieredMachineBlock",
        META = "gregtech.api.metatileentity.MetaTileEntity", COMMON = "gregtech.api.metatileentity.CommonMetaTileEntity", BASE = "gregtech.api.metatileentity.BaseMetaTileEntity",
        TILE = "gregtech.api.interfaces.tileentity.IGregTechTileEntity", MTE = "gregtech.api.interfaces.metatileentity.IMetaTileEntity";
    private GregTechCokeCodec() {}
    static SemanticValue withResource(SemanticValue state, SemanticValue value) { return SemanticFields.with(state, "resources", SemanticFields.with(SemanticFields.get(state, "resources"), GregTechCokeProfile.RESOURCE, value)); }
    static SemanticValue empty() { return SemanticValue.properties(); }
    static SemanticValue merged(SemanticValue wanted, SemanticValue held) { long delta = GregTechCokeProfile.delta(wanted, held); return delta == 0 ? held == null ? empty() : held : wanted; }
    static final class SourceFacts {
        private static final ItemStack[] NO_SLOTS = new ItemStack[0];
        final Object prototype;
        final Class<?> type;
        final boolean controller;
        final int id, slots, backingSlots;
        final String canonical, root;
        final Object[] table; final Field registry, inventory, tier; final Method name, real, save, getter;
        SourceFacts(Object prototype) throws ReflectiveOperationException, IOException {
            this.prototype = prototype;
            type = prototype.getClass();
            controller = COKE.equals(type.getName());
            id = controller ? 236 : 237;
            slots = controller ? 2 : 0;
            backingSlots = controller ? slots : hatchBacking(type);
            canonical = controller ? GregTechCokeProfile.CONTROLLER : GregTechCokeProfile.HATCH; root = controller ? "fluid" : "mFluid";
            if (!GregTechCokeBinding.supported(prototype) || type != nativeClass(type.getName())) throw gap("焦炉exact classSpace变化");
            Class<?> api = nativeClass("gregtech.api.GregTechAPI"); registry = api.getField("METATILEENTITIES"); int flags = registry.getModifiers();
            if (registry.getDeclaringClass() != api || !Modifier.isFinal(flags) || !Modifier.isStatic(flags) || registry.getType() != nativeClass("[Lgregtech.api.interfaces.metatileentity.IMetaTileEntity;")) throw gap("焦炉注册表声明变化");
            table = (Object[]) read(registry, null); inventory = type.getField("mInventory"); flags = inventory.getModifiers();
            if (!inventory.getDeclaringClass().getName().equals(COMMON) || inventory.getType() != ItemStack[].class || !Modifier.isFinal(flags) || Modifier.isStatic(flags)) throw gap("焦炉真实backing声明变化");
            name = method(type, "getMetaName", COMMON, String.class); real = method(type, "getRealInventory", COMMON, ItemStack[].class);
            save = method(type, "saveNBTData", type.getName(), void.class, NBTTagCompound.class); getter = method(type, "getFluid", controller ? COKE : TANK, FluidStack.class);
            tier = controller ? null : type.getField("mTier"); if (tier != null && (!tier.getDeclaringClass().getName().equals(TIERED) || tier.getType() != byte.class || !Modifier.isFinal(tier.getModifiers()) || Modifier.isStatic(tier.getModifiers()))) throw gap("焦炉仓固有tier声明变化");
            shape(prototype);
        }
        private static int hatchBacking(Class<?> type) throws ReflectiveOperationException, IOException {
            Field count;
            try {
                count = staticField(type, "ITEM_SLOTS", HATCH, int.class);
            } catch (NoSuchFieldException legacy) {
                return 0;
            }
            Field capacity = staticField(type, "FLUID_CAPACITY", HATCH, int.class);
            if (!Modifier.isFinal(count.getModifiers()) || !Modifier.isFinal(capacity.getModifiers())
                || count.getInt(null) != 1 || capacity.getInt(null) != 8000) {
                throw gap("焦炉仓本地缓存布局变化");
            }
            return 1;
        }

        void published() throws IOException { if (read(registry, null) != table || id >= table.length || table[id] != prototype) throw gap("焦炉固定原型注册代际变化"); }
        void definition(ForgeGregTechMachines.Definition definition) throws IOException {
            published(); if (definition == null || definition.prototype() != prototype || definition.id != id || definition.pipe || !canonical.equals(definition.nativeCanonical)) throw gap("焦炉Definition不属于固定236/237");
        }
        ItemStack[] shape(Object meta) throws IOException {
            published(); if (meta == null || meta.getClass() != type || !canonical.equals(call(name, meta))) throw gap("焦炉来源exact类/命名变化");
            Object value = read(inventory, meta);
            if (!(value instanceof ItemStack[]) || ((ItemStack[]) value).length != backingSlots || call(real, meta) != value
                || tier != null && ((Byte) read(tier, meta)).intValue() != 0) throw gap("焦炉本地库存布局变化");
            ItemStack[] items = (ItemStack[]) value;
            if (controller || backingSlots == 0) return items;
            // .279 新增的自动化缓存不属于可补料槽。空仓沿用零槽蓝图，有实物时不允许忽略或覆盖。
            if (items[0] != null) throw gap("请先清空焦炉仓的物品缓存");
            return NO_SLOTS;
        }
        NBTTagCompound saved(Object meta) throws IOException { shape(meta); NBTTagCompound tag = new NBTTagCompound(); call(save, meta, tag); return tag; }
        int mode(NBTTagCompound tag) throws IOException {
            if (controller) return -1; if (tag.hasKey("inputMode") && !tag.hasKey("inputMode", 1)) throw gap("焦炉仓inputMode不是BYTE"); int mode = tag.getByte("inputMode"); if (mode < 0 || mode > 2) throw gap("焦炉仓inputMode越界"); return mode;
        }
        boolean needsSwitch(Object meta, int wanted) throws IOException {
            NBTTagCompound current = saved(meta);
            if (mode(current) == wanted) return false;
            // 新版螺丝刀动作会弹出物品并清空流体。物品已由 shape 核对，持液仓也必须在首写前拒绝。
            if (!controller && backingSlots != 0 && (current.hasKey(root) || call(getter, meta) != null)) {
                throw gap("请先排空焦炉仓的流体再切换模式");
            }
            return true;
        }

        void source(NBTTagCompound tag, NBTTagCompound physical, int count) throws IOException {
            published(); if (count != slots) throw gap("焦炉来源本地槽数变化");
            if (tag.hasKey("Inventory") && !tag.hasKey("Inventory", 9)) throw gap("焦炉来源Inventory不是LIST");
            NBTTagList input = tag.hasKey("Inventory", 9) ? (NBTTagList) tag.getTag("Inventory") : new NBTTagList(); if (input.tagCount() > 0 && input.func_150303_d() != 10) throw gap("焦炉Inventory含非compound条目");
            NBTTagList items = new NBTTagList(); boolean[] seen = new boolean[slots];
            for (int index = 0; index < input.tagCount(); index++) { NBTTagCompound item = input.getCompoundTagAt(index); int slot = item.hasKey("IntSlot", 3) ? item.getInteger("IntSlot") : -1;
                if (slot < 0 || slot >= slots || seen[slot]) throw gap("焦炉来源含未解释的非本地槽或重复槽"); seen[slot] = true; items.appendTag(item.copy()); }
            physical.setTag("Inventory", items); mode(tag);
        }
        SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound tag) throws IOException {
            definition(definition); if (!tag.hasKey(root)) return empty(); if (!tag.hasKey(root, 10)) throw gap("焦炉本地流体根不是compound");
            NBTTagCompound raw = tag.getCompoundTag(root); if (!raw.hasKey("FluidName", 8) || !raw.hasKey("Amount", 3) || raw.hasKey("Tag") && !raw.hasKey("Tag", 10)) throw gap("焦炉本地流体缺少完整原生身份/数量/tag");
            FluidStack stack = FluidStack.loadFluidStackFromNBT(raw); if (stack == null || stack.amount < 0 || !raw.equals(stack.writeToNBT(new NBTTagCompound()))) throw gap("焦炉本地流体无法完整往返");
            // 非法超容量也保留完整来源量；正常目标的64000上界由纯state和正差入口分别裁决。
            return definition.fluidFacts().value(stack).semantic();
        }
        SemanticValue observe(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
            NBTTagCompound tag = saved(meta); SemanticValue value = capture(definition, tag); FluidStack held = (FluidStack) call(getter, meta);
            SemanticValue direct = held == null ? empty() : definition.fluidFacts().value(held).semantic(); if (!value.equals(direct)) throw gap("焦炉公开getter与原生持久根不一致"); return value;
        }
    }
    static final class Output {
        final Object recipe; final Fluid fluid; final NBTTagCompound tag;
        Output(Object recipe, FluidStack fluid) { this.recipe = recipe; this.fluid = fluid.getFluid(); tag = fluid.writeToNBT(new NBTTagCompound()); }
    }
    static final class OperationFacts {
        final SourceFacts source; final Class<?> carrier; final Method base, baseMeta, baseId, baseType, stackLimit, setFluid, screw, capacity;
        private final Method coverAtSide, clickable;
        final Method getMap, allRecipes, output; final Field mapField; final Object map; final List<Output> outputs;
        final Item product; final String productName; final int productId, metadata;
        OperationFacts(SourceFacts source) throws ReflectiveOperationException, IOException {
            this.source = source; Class<?> type = source.type; carrier = nativeClass(BASE);
            base = method(type, "getBaseMetaTileEntity", META, nativeClass(TILE)); baseMeta = method(carrier, "getMetaTileEntity", BASE, nativeClass(MTE)); baseId = method(carrier, "getMetaTileID", BASE, int.class);
            baseType = method(type, "getTileEntityBaseType", source.controller ? COKE : HATCH, byte.class);
            method(type, "initDefaultModes", COMMON, void.class, NBTTagCompound.class); method(type, "loadNBTData", type.getName(), void.class, NBTTagCompound.class);
            method(type, "newMetaEntity", type.getName(), source.controller ? nativeClass(MTE) : nativeClass(HATCH), nativeClass(TILE));
            if (source.controller) { GregTechInventoryAbi.size(type, COMMON); GregTechInventoryAbi.get(type, COMMON); GregTechInventoryAbi.set(type, META); }
            stackLimit = source.controller ? method(type, "getStackSizeLimit", MTE, int.class, int.class, ItemStack.class) : null;
            screw = source.controller ? null : method(type, "onScrewdriverRightClick", HATCH, void.class, ForgeDirection.class, EntityPlayer.class, float.class, float.class, float.class, ItemStack.class);
            if (!source.controller && source.backingSlots != 0) {
                Class<?> cover = nativeClass("gregtech.common.covers.Cover");
                coverAtSide = method(carrier, "getCoverAtSide", "gregtech.api.metatileentity.CoverableTileEntity", cover, ForgeDirection.class);
                clickable = method(cover, "isGUIClickable", cover.getName(), boolean.class);
            } else {
                coverAtSide = null;
                clickable = null;
            }
            setFluid = source.controller ? method(type, "setFluid", COKE, void.class, FluidStack.class) : null;
            capacity = source.controller ? method(type, "getCapacity", COKE, int.class) : null;
            if (capacity != null && !Integer.valueOf(64000).equals(call(capacity, source.prototype))) throw gap("焦炉私有流体容量变化");
            if (source.controller) {
                Class<?> maps = nativeClass("gregtech.api.recipe.RecipeMaps"), recipeMap = nativeClass("gregtech.api.recipe.RecipeMap"), recipe = nativeClass("gregtech.api.util.GTRecipe");
                mapField = maps.getField("cokeOvenRecipes"); int flags = mapField.getModifiers(); if (mapField.getDeclaringClass() != maps || mapField.getType() != recipeMap || !Modifier.isStatic(flags) || !Modifier.isFinal(flags)) throw gap("焦炉配方注册入口变化");
                getMap = method(type, "getRecipeMap", COKE, recipeMap); allRecipes = method(recipeMap, "getAllRecipes", recipeMap.getName(), Collection.class); output = method(recipe, "getFluidOutput", recipe.getName(), FluidStack.class, int.class);
                map = read(mapField, null); if (map == null || call(getMap, source.prototype) != map) throw gap("焦炉正常配方表不属于固定入口");
                List<Output> allowed = new ArrayList<>(); for (Object entry : (Collection<?>) call(allRecipes, map)) { if (!recipe.isInstance(entry)) throw gap("焦炉配方表含非正常recipe"); FluidStack stack = (FluidStack) call(output, entry, 0); if (stack != null && stack.amount > 0) allowed.add(new Output(entry, stack.copy())); } outputs = Collections.unmodifiableList(allowed);
            } else { getMap = allRecipes = output = null; mapField = null; map = null; outputs = Collections.emptyList(); }
            ItemStack stack = (ItemStack) call(method(type, "getStackForm", META, ItemStack.class, long.class), source.prototype, 1L);
            if (stack == null || stack.stackSize != 1 || stack.getItemDamage() != source.id || stack.hasTagCompound() || stack.getItem() == null || stack.getItem().getClass() != nativeClass("gregtech.common.blocks.ItemMachines")) throw gap("焦炉空机物品身份变化");
            product = stack.getItem(); productName = (String) Item.itemRegistry.getNameForObject(product); productId = Item.getIdFromItem(product); metadata = ((Byte) call(baseType, source.prototype)).intValue(); shape(source.prototype, true);
        }
        void definition(ForgeGregTechMachines.Definition definition) throws IOException { source.definition(definition); ItemStack stack = definition.stack(); if (definition.baseType != metadata || stack.getItem() != product || stack.getItemDamage() != source.id || stack.stackSize != 1 || stack.hasTagCompound()) throw gap("焦炉成品Definition变化"); }
        void shape(Object meta, boolean prototype) throws IOException {
            ItemStack[] items = source.shape(meta); if (productName == null || Item.itemRegistry.getObject(productName) != product || Item.getItemById(productId) != product || ((Byte) call(baseType, meta)).intValue() != metadata) throw gap("焦炉物品注册或metadata变化");
            // 旧仓代理远端库存，新仓持有内部缓存。普通物品的读写入口只属于控制器。
            if (source.controller) { IInventory local = (IInventory) meta; if (local.getSizeInventory() != 2) throw gap("焦炉控制器普通库存大小变化"); for (int slot = 0; slot < 2; slot++) if (local.getStackInSlot(slot) != items[slot]) throw gap("焦炉普通getter与真实backing变化"); }
            Object linked = call(base, meta); if (linked == null || linked.getClass() != carrier || !(linked instanceof TileEntity) || call(baseMeta, linked) != meta || !Integer.valueOf(source.id).equals(call(baseId, linked))) throw gap("焦炉本地载体身份变化");
            TileEntity tile = (TileEntity) linked; World world = tile.getWorldObj(); if (prototype) { if (meta != source.prototype) throw gap("焦炉原型角色错误"); }
            else if (world == null || world.isRemote || tile.isInvalid() || world.getTileEntity(tile.xCoord, tile.yCoord, tile.zCoord) != tile || world.getBlockMetadata(tile.xCoord, tile.yCoord, tile.zCoord) != metadata) throw gap("焦炉操作现场或metadata变化");
        }
        void target(SemanticValue value, SemanticValue held, ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
            source.definition(definition); String invalid = GregTechCokeProfile.storeProblem(value); if (!invalid.isEmpty()) throw gap(invalid);
            long delta; try { delta = GregTechCokeProfile.delta(value, held); } catch (IllegalArgumentException conflict) { throw gap(conflict.getMessage()); } if (delta == 0) return;
            if (!source.controller) throw gap("焦炉仓只有既存local mFluid保护，没有正常本地正差供液能力");
            if (GregTechCokeProfile.amount(value) > 64000 || !Integer.valueOf(64000).equals(call(capacity, meta))) throw gap("焦炉新流体目标超真实64000容量");
            FluidStack wanted = definition.fluidFacts().stack(value, GregTechCokeProfile.amount(value));
            if (read(mapField, null) != map || call(getMap, meta) != map) throw gap("焦炉正常输出配方表注册代际变化");
            for (Output allowed : outputs) {
                FluidStack template = FluidStack.loadFluidStackFromNBT(allowed.tag); if (template == null || !template.isFluidEqual(wanted)) continue;
                boolean member = false; for (Object recipe : (Collection<?>) call(allRecipes, map)) if (recipe == allowed.recipe) { member = true; break; }
                FluidStack current = member ? (FluidStack) call(output, allowed.recipe, 0) : null;
                if (current != null && current.getFluid() == allowed.fluid && current.writeToNBT(new NBTTagCompound()).equals(allowed.tag) && wanted.getFluid() == allowed.fluid) return;
            }
            throw gap("焦炉新初灌不在本用途固定的正常recipe输出完整identity/tag域");
        }
        void writePaid(ForgeGregTechMachines.Definition definition, Object meta, SemanticValue wanted) throws IOException {
            definition(definition); shape(meta, false); SemanticValue before = source.observe(definition, meta); target(wanted, before, definition, meta);
            long missing = GregTechCokeProfile.delta(wanted, before); if (missing == 0) return; SemanticValue after = merged(wanted, before);
            FluidStack value = definition.fluidFacts().stack(after, GregTechCokeProfile.amount(after)); call(setFluid, meta, value.copy());
            if (!after.equals(source.observe(definition, meta)) || (long) GregTechCokeProfile.amount(after) - GregTechCokeProfile.amount(before) != missing) throw new IOException("焦炉normal setter/getter/save完整流体差量未回证");
        }
        ForgeDirection switchSide(Object meta) throws IOException {
            if (coverAtSide == null) return ForgeDirection.UNKNOWN;
            // 新版原生工具会检查盖板。UNKNOWN 会被当成无盖板，必须选择现场真实可操作的一面。
            Object tile = call(base, meta);
            for (ForgeDirection side : ForgeDirection.VALID_DIRECTIONS) {
                Object cover = call(coverAtSide, tile, side);
                if (cover != null && Boolean.TRUE.equals(call(clickable, cover))) return side;
            }
            throw gap("焦炉仓没有可用螺丝刀操作的面");
        }

        void applyMode(Object meta, int mode, EntityPlayer actor) throws IOException {
            shape(meta, false);
            if (!source.needsSwitch(meta, mode)) return;
            TileEntity tile = (TileEntity) call(base, meta);
            if (actor == null || actor.isDead || actor.worldObj != tile.getWorldObj()) throw gap("焦炉仓模式变更需要本次真实操作者");
            for (int step = 0; step < GregTechCokeProfile.MODES.size() - 1; step++) {
                if (step > 0 && !source.needsSwitch(meta, mode)) return;
                call(screw, meta, switchSide(meta), actor, 0.5F, 0.5F, 0.5F, null);
            }
            if (source.mode(source.saved(meta)) != mode) throw new IOException("焦炉仓正常螺丝刀模式未读回");
        }
    }
    static ForgeBlockContent.HostEncodingGap gap(String message) { return new ForgeBlockContent.HostEncodingGap(message); }
}
