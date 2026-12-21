package club.heiqi.qz_architect.gtnh.forge.content.enderio.conduit;

import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

import crazypants.enderio.conduit.IConduit;
import crazypants.enderio.conduit.IConduitItem;

import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.enderio.conduit.ConduitKind;
import club.heiqi.qz_architect.gtnh.content.enderio.conduit.ConduitSemantics;
import club.heiqi.qz_architect.gtnh.forge.ContentMod;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent.HostEncodingGap;

/** 固定版本的原生身份映射。存档里的实现名仅用于查表，绝不作为类加载或反射构造参数。 */
final class ConduitCatalog {
    static final String TILE_ID = "blockConduitBundleTileEntity";
    private static final String PACKAGE = "crazypants.enderio.conduit.";
    static final String BLOCK = PACKAGE + "BlockConduitBundle";
    static final String TILE = PACKAGE + "TileConduitBundle";

    private static final List<Binding> TYPES = Arrays.asList(
        new Binding(ConduitKind.ITEM, "item.", "ItemConduit"),
        new Binding(ConduitKind.FLUID, "liquid.", "LiquidConduit", "AdvancedLiquidConduit", "EnderLiquidConduit",
            "CrystallineEnderLiquidConduit", "CrystallinePinkSlimeEnderLiquidConduit", "MelodicEnderLiquidConduit",
            "StellarEnderLiquidConduit", "PrismaticNaquadahEnderLiquidConduit", "FluxedEnderLiquidConduit",
            "TranscendentEnderLiquidConduit", "CosmicEnderLiquidConduit"),
        new Binding(ConduitKind.POWER, "power.", "PowerConduit"),
        new Binding(ConduitKind.ENDERGY, "power.endergy.", "PowerConduitEndergy"),
        new Binding(ConduitKind.REDSTONE, "redstone.", "RedstoneConduit", "RedstoneSwitch", "InsulatedRedstoneConduit"),
        new Binding(ConduitKind.ME, "me.", "MEConduit"),
        new Binding(ConduitKind.OC, "oc.", "OCConduit"),
        new Binding(ConduitKind.GAS, "gas.", "GasConduit"));

    final Block block;
    final ConduitBundleAccess bundle;
    private final Map<String, Binding> sources;
    private final Map<ConduitKind, Binding> items;

    ConduitCatalog() {
        Object candidate = Block.blockRegistry.getObject(ConduitSemantics.IDENTITY);
        block = ContentMod.ENDER_IO.supportedHost() && candidate instanceof Block
            && BLOCK.equals(candidate.getClass().getName()) && ((Block) candidate).hasTileEntity(0)
            && ConduitSemantics.IDENTITY.equals(Block.blockRegistry.getNameForObject(candidate)) ? (Block) candidate : null;
        bundle = block == null ? null : ConduitBundleAccess.bind();
        Map<String, Binding> names = new HashMap<>();
        Map<ConduitKind, Binding> registered = new EnumMap<>(ConduitKind.class);
        if (block != null) {
            for (Binding binding : TYPES) {
                for (String type : binding.types) {
                    if (binding.kind != ConduitKind.FLUID || fluidTypeAvailable(type)) {
                        names.put(type, binding);
                    }
                }
                if (binding.item != null) registered.put(binding.kind, binding);
            }
        }
        sources = Collections.unmodifiableMap(names);
        items = Collections.unmodifiableMap(registered);
    }

    // 流体管共用一个物品。旧工厂不认识新增档位，必须在报价前核对本机实际提供的管件类。
    private static boolean fluidTypeAvailable(String type) {
        try {
            return IConduit.class.isAssignableFrom(Class.forName(type, false, ConduitCatalog.class.getClassLoader()));
        } catch (ClassNotFoundException | LinkageError missing) {
            return false;
        }
    }

    Binding source(String type) throws HostEncodingGap {
        Binding result = sources.get(type);
        if (result == null) throw new HostEncodingGap("导管束含未声明的原生管件或版本不匹配");
        return result;
    }

    String problem(SemanticValue state) {
        String invalid = ConduitSemantics.problem(state);
        if (!invalid.isEmpty()) return invalid;
        if (block == null) return "当前宿主缺少兼容的 Ender IO 导管束";
        if (bundle == null) return "当前宿主缺少固定版本的导管束操作接口";
        for (SemanticValue pipe : SemanticFields.get(state, "conduits").propertyValues().values()) {
            ConduitKind kind = ConduitKind.of(pipe);
            Binding binding = items.get(kind);
            if (binding == null) return "当前宿主未启用导管材料：" + kind.item;
            if (kind == ConduitKind.FLUID) {
                int damage = SemanticFields.integer(pipe, "damage", -1);
                if (!sources.containsKey(binding.type(damage))) return "当前 Ender IO 不提供流体导管档位 " + damage;
            }
        }
        return "";
    }

    void check(SemanticValue state) throws HostEncodingGap {
        String problem = problem(state);
        if (!problem.isEmpty()) throw new HostEncodingGap(problem);
        if (Block.blockRegistry.getObject(ConduitSemantics.IDENTITY) != block
            || !ConduitSemantics.IDENTITY.equals(Block.blockRegistry.getNameForObject(block)) || !block.hasTileEntity(0))
            throw new HostEncodingGap("导管束固定载体已变化");
        for (SemanticValue pipe : SemanticFields.get(state, "conduits").propertyValues().values()) {
            Binding binding = items.get(ConduitKind.of(pipe));
            if (Item.itemRegistry.getObject(binding.kind.item) != binding.item
                || !binding.kind.item.equals(Item.itemRegistry.getNameForObject(binding.item)))
                throw new HostEncodingGap("导管成品注册已变化：" + binding.kind.item);
        }
    }

    Class<? extends IConduit> base(ConduitKind kind) {
        return ((IConduitItem) items.get(kind).item).getBaseConduitType();
    }

    IConduit create(SemanticValue pipe, EntityPlayer actor, int isolated) throws HostEncodingGap {
        ConduitKind kind = ConduitKind.of(pipe);
        Binding binding = items.get(kind);
        int damage = SemanticFields.integer(pipe, "damage", -1);
        ItemStack stack = new ItemStack(binding.item, 1, damage);
        IConduitItem factory = (IConduitItem) binding.item;
        IConduit conduit = factory.createConduit(stack, actor);
        if (conduit == null || !binding.type(damage).equals(conduit.getClass().getName())
            || conduit.getBaseConduitType() != factory.getBaseConduitType() || conduit.getBundle() != null)
            throw new HostEncodingGap("原生导管工厂返回了错误的管件");
        ConduitCodec.configure(conduit, kind, damage, pipe, isolated);
        ItemStack restored = conduit.createItem();
        if (restored == null || restored.getItem() != binding.item || restored.getItemDamage() != damage
            || restored.stackSize != 1 || restored.hasTagCompound()) throw new HostEncodingGap("导管成品无法按目标档位往返");
        return conduit;
    }

    static final class Binding {
        final ConduitKind kind;
        final Item item;
        private final List<String> types;

        Binding(ConduitKind kind, String path, String... names) {
            this.kind = kind;
            String itemClass = PACKAGE + path + "Item" + names[0];
            Object registered = Item.itemRegistry.getObject(kind.item);
            item = registered instanceof IConduitItem && itemClass.equals(registered.getClass().getName())
                && kind.item.equals(Item.itemRegistry.getNameForObject(registered)) ? (Item) registered : null;
            for (int i = 0; i < names.length; i++) {
                names[i] = PACKAGE + path + names[i];
            }
            types = Arrays.asList(names);
        }

        String type(int damage) {
            return types.get(types.size() == 1 ? 0 : damage);
        }

        int damage(String type, NBTTagCompound body) throws HostEncodingGap {
            if (kind.power()) {
                if (!body.hasKey("subtype", 2)) throw new HostEncodingGap("能源导管缺少档位");
                return body.getShort("subtype");
            }
            if (kind == ConduitKind.ME) return ConduitCodec.flag(body, "isDense") ? 1 : 0;
            if (kind == ConduitKind.ITEM && body.hasKey("metaData")) {
                if (!body.hasKey("metaData", 2)) throw new HostEncodingGap("物品导管档位类型无效");
                return body.getShort("metaData");
            }
            return types.indexOf(type);
        }
    }
}
