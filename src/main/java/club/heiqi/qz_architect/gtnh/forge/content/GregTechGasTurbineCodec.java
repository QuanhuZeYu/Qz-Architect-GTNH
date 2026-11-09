package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechFluidMaterials;
import club.heiqi.qz_architect.platform.forge.content.ForgeSemanticNbt;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.fluids.FluidStack;
import gregtech.api.interfaces.IConfigurationCircuitSupport;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechGasTurbineProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 来源读资格与正常写ABI分别冻结；缺写接口仍保留可解释的来源。 */
final class GregTechGasTurbineCodec {
    static final String TYPE = "gregtech.common.tileentities.generators.MTEGasTurbine",
        GENERATOR = "gregtech.api.metatileentity.implementations.MTEBasicGenerator",
        TIERED = "gregtech.api.metatileentity.implementations.MTETieredMachineBlock",
        TANK = "gregtech.api.metatileentity.implementations.MTEBasicTank", LABEL = "燃气轮机";
    private GregTechGasTurbineCodec() {}
    static final class SourceFacts {
        final Object prototype; final Class<?> type; final int tierValue, baseTypeValue, metadata;
        final GregTechMetaFacts.Registry registry; final GregTechMetaFacts.Carrier carrier;
        final Field tier, inventory, fluid; final Method name, size, real, baseType, capacity, input, drainable;
        SourceFacts(Object prototype) throws ReflectiveOperationException, IOException {
            this.prototype = prototype; type = prototype.getClass();
            name = method(type, "getMetaName", GregTechMetaFacts.COMMON, String.class);
            String machine = (String) call(name, prototype); int id = GregTechGasTurbineProfile.nativeId(machine);
            tierValue = GregTechGasTurbineProfile.tier(id); baseTypeValue = tierValue <= 4 ? 1 : 2; metadata = baseTypeValue;
            registry = GregTechMetaFacts.registry(prototype, TYPE, id, machine, LABEL);
            tier = field(type, "mTier", TIERED, byte.class);
            inventory = field(type, "mInventory", GregTechMetaFacts.COMMON, ItemStack[].class);
            size = GregTechInventoryAbi.size(type, GregTechMetaFacts.COMMON);
            real = method(type, "getRealInventory", GregTechMetaFacts.COMMON, ItemStack[].class);
            baseType = method(type, "getTileEntityBaseType", TIERED, byte.class);
            capacity = method(type, "getCapacity", GENERATOR, int.class);
            input = method(type, "getFillableStack", TANK, FluidStack.class);
            drainable = method(type, "getDrainableStack", TANK, FluidStack.class);
            fluid = field(type, "mFluid", TANK, FluidStack.class);
            carrier = GregTechMetaFacts.carrier(type); shape(prototype);
        }
        void published() throws IOException { registry.published(LABEL); }
        void definition(ForgeGregTechMachines.Definition definition) throws IOException {
            published();
            if (definition == null || definition.prototype() != prototype || definition.id != registry.id || definition.pipe
                || definition.baseType != baseTypeValue || definition.circuitSlot != -1 || !registry.canonical.equals(definition.nativeCanonical))
                throw gap("固定用途或成品身份变化");
        }
        void shape(Object meta) throws IOException {
            published();
            if (meta == null || meta.getClass() != type || !registry.canonical.equals(call(name, meta))
                || ((Byte) read(tier, meta)).intValue() != tierValue || !Byte.valueOf((byte) baseTypeValue).equals(call(baseType, meta))
                || !(meta instanceof IInventory) || !Integer.valueOf(GregTechGasTurbineProfile.SLOTS).equals(call(size, meta))
                || meta instanceof IConfigurationCircuitSupport || !Integer.valueOf(GregTechGasTurbineProfile.CAPACITY).equals(call(capacity, meta)))
                throw gap("原生类型、等级、容量、电路资格或三槽布局变化");
            Object stacks = read(inventory, meta);
            if (!(stacks instanceof ItemStack[]) || ((ItemStack[]) stacks).length != GregTechGasTurbineProfile.SLOTS || call(real, meta) != stacks)
                throw gap("真实库存backing变化");
            Object held = call(input, meta);
            if (held != call(drainable, meta) || held != read(fluid, meta)) throw gap("唯一输入与排出罐身份变化");
            fluid((FluidStack) held);
            carrier.present(meta, registry.id, baseTypeValue, true, LABEL);
        }
        void fluid(FluidStack stack) throws IOException {
            if (stack == null) return;
            if (stack.getClass() != FluidStack.class || stack.getFluid() == null || stack.amount < 0 || stack.amount > GregTechGasTurbineProfile.CAPACITY)
                throw gap("现场燃料类型、注册身份或容量越界");
            String name = stack.getFluid().getName();
            if (name == null || name.isEmpty()) throw gap("现场燃料缺少原生命名");
            // 注册身份唯一归Definition.fluidFacts；共享来源资格仅核本地复制完整性，随新用途复用。
            FluidStack copy = stack.copy();
            if (copy == stack || copy.getClass() != FluidStack.class || copy.getFluid() != stack.getFluid() || copy.amount != stack.amount
                || stack.tag != null && copy.tag == stack.tag || !stack.isFluidEqual(copy) || !stack.writeToNBT(new NBTTagCompound()).equals(copy.writeToNBT(new NBTTagCompound())))
                throw gap("现场燃料数量或完整tag不能保持独立复制");
            SemanticValue semantic = SemanticValue.properties(SemanticValue.property("fluid", SemanticValue.text(name)),
                SemanticValue.property("amount", SemanticValue.intValue(stack.amount)));
            if (stack.tag != null) semantic = SemanticFields.with(semantic, "tag", ForgeSemanticNbt.project(stack.tag));
            GregTechFluidMaterials.data(semantic);
        }
        void require(SemanticValue state) throws IOException {
            String problem = GregTechGasTurbineProfile.INSTANCE.validate(SemanticValue.properties(), state);
            if (!problem.isEmpty()) throw gap(problem);
            if (!registry.canonical.equals(club.heiqi.qz_architect.core.content.SemanticFields.text(state, "machine"))) throw gap("目标不属于固定成品");
        }
        SemanticValue source(NBTTagCompound raw, int slots) throws IOException {
            shape(prototype); rawResources(raw);
            if (slots != GregTechGasTurbineProfile.SLOTS || raw.hasKey("Inventory") && !raw.hasKey("Inventory", 9)) throw gap("来源库存须保持三槽原下标与原生列表");
            net.minecraft.nbt.NBTTagList entries = raw.getTagList("Inventory", 10);
            if (raw.hasKey("Inventory") && entries.tagCount() != ((net.minecraft.nbt.NBTTagList) raw.getTag("Inventory")).tagCount())
                throw gap("来源库存列表成员不是compound");
            boolean[] seen = new boolean[GregTechGasTurbineProfile.SLOTS];
            for (int i = 0; i < entries.tagCount(); i++) {
                NBTTagCompound entry = entries.getCompoundTagAt(i);
                if (!entry.hasKey("IntSlot", 3)) throw gap("来源库存缺完整IntSlot");
                int slot = entry.getInteger("IntSlot");
                if (slot < 0 || slot >= seen.length || seen[slot]) throw gap("来源库存槽越界或重复");
                seen[slot] = true;
                if (slot == 2) throw gap("来源显示槽资料保留原文，不作为收费实物回放");
            }
            return SemanticValue.properties();
        }
        void rawResources(NBTTagCompound raw) throws IOException {
            published();
            if (raw.hasKey("mStoredSteam") && (!raw.hasKey("mStoredSteam", 4) || raw.getLong("mStoredSteam") != 0)) throw gap("来源含未承担的蒸汽");
            if (raw.hasKey("mStoredEnergy") && (!raw.hasKey("mStoredEnergy", 4) || raw.getLong("mStoredEnergy") < 0)) throw gap("来源EU不是非负LONG");
            if (raw.hasKey("mFluidOut") || raw.hasKey("mOutputFluid")) throw gap("来源含未承担的输出流体");
        }
    }
    static final class OperationFacts {
        final SourceFacts source; final Method set, fuel, recipe, steam, steamCapacity; final Field recipeField; final Object recipeMap;
        OperationFacts(SourceFacts source) throws ReflectiveOperationException, IOException {
            this.source = source; Class<?> type = source.type;
            set = method(type, "setFillableStack", TANK, FluidStack.class, FluidStack.class);
            fuel = method(type, "isFluidInputAllowed", GENERATOR, boolean.class, FluidStack.class);
            method(type, "fill", TANK, int.class, FluidStack.class, boolean.class);
            method(type, "drain", TANK, FluidStack.class, int.class, boolean.class);
            method(type, "maxEUStore", GENERATOR, long.class); method(type, "maxEUOutput", GENERATOR, long.class);
            steam = method(type, "getSteamVar", GregTechMetaFacts.META, long.class);
            steamCapacity = method(type, "maxSteamStore", GregTechMetaFacts.META, long.class);
            recipe = method(type, "getRecipeMap", TYPE, nativeClass("gregtech.api.recipe.RecipeMap"));
            String maps = "gregtech.api.recipe.RecipeMaps";
            recipeField = staticField(nativeClass(maps), "gasTurbineFuels", maps, recipe.getReturnType()); recipeMap = read(recipeField, null);
            if (recipeMap == null) throw gap("所属燃料表尚未发布");
            method(type, "saveNBTData", TANK, void.class, NBTTagCompound.class); method(type, "loadNBTData", TANK, void.class, NBTTagCompound.class);
            method(type, "initDefaultModes", GregTechMetaFacts.COMMON, void.class, NBTTagCompound.class);
            Class<?> tile = nativeClass(GregTechMetaFacts.TILE);
            method(type, "onFirstTick", GregTechMetaFacts.COMMON, void.class, tile);
            method(type, "onPreTick", TANK, void.class, tile, long.class); method(type, "onPostTick", GENERATOR, void.class, tile, long.class);
            method(type, "isValidSlot", GENERATOR, boolean.class, int.class);
            method(type, "isFacingValid", GENERATOR, boolean.class, net.minecraftforge.common.util.ForgeDirection.class);
            shape(source.prototype);
        }
        void shape(Object meta) throws IOException {
            source.shape(meta);
            if (read(recipeField, null) != recipeMap || call(recipe, meta) != recipeMap || !Long.valueOf(0).equals(call(steam, meta))
                || !Long.valueOf(0).equals(call(steamCapacity, meta))) throw gap("固定燃料表或零蒸汽资格变化");
        }
        void requireFuel(Object meta, FluidStack stack) throws IOException {
            shape(meta);
            if (stack != null && stack.amount > 0 && !Boolean.TRUE.equals(call(fuel, meta, stack.copy()))) throw gap("原生燃料表拒绝完整燃料");
        }
        void apply(Object meta) throws IOException { shape(meta); source.carrier.live(meta, source.registry.id, source.baseTypeValue, false, LABEL); }
    }
    static void checked(SemanticValue values) throws IOException {
        String problem = GregTechGasTurbineProfile.INSTANCE.validate(values); if (!problem.isEmpty()) throw gap(problem);
    }
    static ForgeBlockContent.HostEncodingGap gap(String problem) { return new ForgeBlockContent.HostEncodingGap(LABEL + problem); }
}
