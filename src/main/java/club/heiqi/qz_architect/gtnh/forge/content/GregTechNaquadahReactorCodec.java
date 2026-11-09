package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.fluids.FluidStack;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechNaquadahReactorProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 来源资格独立于正常操作ABI；本族没有额外可调值，显示槽与运行active由原机负责。 */
final class GregTechNaquadahReactorCodec {
    static final String TYPE = "gregtech.common.tileentities.generators.MTENaquadahReactor",
        GENERATOR = "gregtech.api.metatileentity.implementations.MTEBasicGenerator",
        TIERED = "gregtech.api.metatileentity.implementations.MTETieredMachineBlock",
        TANK = "gregtech.api.metatileentity.implementations.MTEBasicTank", LABEL = "硅岩反应堆";
    private GregTechNaquadahReactorCodec() {}

    static final class SourceFacts {
        final Object prototype; final Class<?> type; final int tierValue, baseTypeValue;
        final GregTechMetaFacts.Registry registry; final GregTechMetaFacts.Carrier carrier;
        final Field tier, inventory; final Method name, size, real, baseType;
        SourceFacts(Object prototype) throws ReflectiveOperationException, IOException {
            this.prototype = prototype; type = prototype.getClass();
            name = method(type, "getMetaName", GregTechMetaFacts.COMMON, String.class);
            String machine = (String) call(name, prototype); int id = GregTechNaquadahReactorProfile.nativeId(machine);
            tierValue = GregTechNaquadahReactorProfile.tier(id);
            registry = GregTechMetaFacts.registry(prototype, TYPE, id, machine, LABEL);
            tier = field(type, "mTier", TIERED, byte.class);
            inventory = field(type, "mInventory", GregTechMetaFacts.COMMON, ItemStack[].class);
            size = GregTechInventoryAbi.size(type, GregTechMetaFacts.COMMON);
            real = method(type, "getRealInventory", GregTechMetaFacts.COMMON, ItemStack[].class);
            baseType = method(type, "getTileEntityBaseType", TIERED, byte.class);
            // 265按1+(tier-1)/4选择Wrench等级；五型中tier4为metadata1，tier5至8为metadata2。
            baseTypeValue = tierValue <= 4 ? 1 : 2;
            carrier = GregTechMetaFacts.carrier(type); shape(prototype);
        }
        void definition(ForgeGregTechMachines.Definition definition) throws IOException {
            registry.published(LABEL);
            if (definition == null || definition.prototype() != prototype || definition.id != registry.id || definition.pipe
                || definition.baseType != baseTypeValue || definition.circuitSlot != -1 || !registry.canonical.equals(definition.nativeCanonical))
                throw gap("固定用途或成品身份变化");
        }
        void shape(Object meta) throws IOException {
            registry.published(LABEL);
            if (meta == null || meta.getClass() != type || !registry.canonical.equals(call(name, meta))
                || ((Byte) read(tier, meta)).intValue() != tierValue || !Byte.valueOf((byte) baseTypeValue).equals(call(baseType, meta))
                || !(meta instanceof IInventory) || !Integer.valueOf(GregTechNaquadahReactorProfile.SLOTS).equals(call(size, meta)))
                throw gap("原生类型、等级或三槽布局变化");
            Object stacks = read(inventory, meta);
            if (!(stacks instanceof ItemStack[]) || ((ItemStack[]) stacks).length != GregTechNaquadahReactorProfile.SLOTS
                || call(real, meta) != stacks) throw gap("真实库存backing变化");
            carrier.present(meta, registry.id, baseTypeValue, true, LABEL);
        }
        SemanticValue source(NBTTagCompound raw, int slots) throws IOException {
            shape(prototype); resources(raw);
            if (slots != GregTechNaquadahReactorProfile.SLOTS || raw.hasKey("Inventory") && !raw.hasKey("Inventory", 9))
                throw gap("来源库存须保持三槽原下标与原生列表");
            // 原始Inventory保留显示槽资料；共同投影只从收费实物视图排除slot2。
            return SemanticValue.properties();
        }
        void resources(NBTTagCompound raw) throws IOException { registry.published(LABEL); GregTechMetaFacts.zeroSteamNoFluid(raw, LABEL); }
    }

    static final class OperationFacts {
        final SourceFacts source; final Method capacity, steam, steamCapacity, output, recipe;
        final Field fluid, recipeField; final Object recipeMap;
        OperationFacts(SourceFacts source) throws ReflectiveOperationException, IOException {
            this.source = source; Class<?> type = source.type;
            capacity = method(type, "getCapacity", TYPE, int.class);
            steam = method(type, "getSteamVar", GregTechMetaFacts.META, long.class);
            steamCapacity = method(type, "maxSteamStore", GregTechMetaFacts.META, long.class);
            output = method(type, "isEnetOutput", GENERATOR, boolean.class);
            method(type, "maxEUStore", GENERATOR, long.class);
            method(type, "maxEUOutput", GENERATOR, long.class);
            recipe = method(type, "getRecipeMap", TYPE, nativeClass("gregtech.api.recipe.RecipeMap"));
            String[] maps = {"smallNaquadahReactorFuels", "largeNaquadahReactorFuels", "hugeNaquadahReactorFuels",
                "extremeNaquadahReactorFuels", "ultraHugeNaquadahReactorFuels"};
            String owner = "gregtech.api.recipe.RecipeMaps";
            recipeField = staticField(nativeClass(owner), maps[source.tierValue - 4], owner, recipe.getReturnType());
            recipeMap = read(recipeField, null);
            if (recipeMap == null) throw gap("所属燃料配方表尚未发布");
            fluid = field(type, "mFluid", TANK, FluidStack.class);
            method(type, "saveNBTData", TANK, void.class, NBTTagCompound.class);
            method(type, "loadNBTData", TANK, void.class, NBTTagCompound.class);
            method(type, "initDefaultModes", GregTechMetaFacts.COMMON, void.class, NBTTagCompound.class);
            Class<?> tile = nativeClass(GregTechMetaFacts.TILE);
            method(type, "onFirstTick", GregTechMetaFacts.COMMON, void.class, tile);
            method(type, "onPreTick", TANK, void.class, tile, long.class);
            method(type, "onPostTick", GENERATOR, void.class, tile, long.class);
            method(type, "isValidSlot", GENERATOR, boolean.class, int.class);
            method(type, "isFacingValid", GENERATOR, boolean.class, net.minecraftforge.common.util.ForgeDirection.class);
            shape(source.prototype);
        }
        void shape(Object meta) throws IOException {
            source.shape(meta);
            // 五张基线燃料表均无fluid输入；未来版本或其他扩展改变合同须显式交付缺口。
            if (read(recipeField, null) != recipeMap || call(recipe, meta) != recipeMap || !Integer.valueOf(0).equals(call(capacity, meta))
                || read(fluid, meta) != null || !Long.valueOf(0).equals(call(steam, meta))
                || !Long.valueOf(0).equals(call(steamCapacity, meta)) || !Boolean.TRUE.equals(call(output, meta)))
                throw gap("固定固体燃料表、零流体或零蒸汽资格变化");
        }
        void apply(Object meta) throws IOException {
            shape(meta); source.carrier.live(meta, source.registry.id, source.baseTypeValue, false, LABEL);
            // 没有专属可调配置；共同方向、work、开关及EU分别由原有所属能力执行。
        }
    }
    static void checked(SemanticValue values) throws IOException {
        String problem = GregTechNaquadahReactorProfile.INSTANCE.validate(values); if (!problem.isEmpty()) throw gap(problem);
    }
    static ForgeBlockContent.HostEncodingGap gap(String problem) { return new ForgeBlockContent.HostEncodingGap(LABEL + problem); }
}
