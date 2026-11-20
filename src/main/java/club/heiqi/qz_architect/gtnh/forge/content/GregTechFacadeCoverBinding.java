package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import net.minecraft.block.Block;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.common.util.ForgeDirection;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.material.MaterialDemand;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechFacadeCoverProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.content.ForgeInventoryMaterialItems;
import club.heiqi.qz_architect.platform.forge.instance.ForgeStoredItems;

/** 原生 ID 选择盖板实现。饰面物料及目标由自有固定 Prepared 解释 mStack。 */
public final class GregTechFacadeCoverBinding {
    static final String IMPLEMENTATION = "gregtech.common.covers.CoverFacadeAE";
    private static final String BASE = "gregtech.common.covers.CoverFacadeBase";
    private static final String AE2_ITEM = "appeng.items.parts.ItemFacade";
    private static final String PLACER = "gregtech.api.covers.CoverPlacer";
    private static final String PREDICATE = "gregtech.api.covers.CoverPlacementPredicate";
    private static final int WILDCARD = 32767;
    // 两个名称各限 128 字符，x 固定两项；分别为正式物品增量和原生正文保留 4KiB。
    private static final long MAX_TAG_BYTES = 4096, MAX_BODY_BYTES = 4096;

    private GregTechFacadeCoverBinding() {}

    /** GT265 AE2Compat 注册 wildcard 与专用单一谓词，二者都在发布时核对。 */
    static boolean matchesRegistration(ItemStack item, Object placer) throws IOException {
        if (item == null || item.getItem() == null || item.getItemDamage() != WILDCARD || placer == null
            || !AE2_ITEM.equals(item.getItem().getClass().getName())
            || !GregTechFacadeCoverProfile.ITEM.equals(Item.itemRegistry.getNameForObject(item.getItem()))
            || !PLACER.equals(placer.getClass().getName())) return false;
        try {
            Class<?> predicateType = nativeClass(PREDICATE);
            Field actual = placer.getClass().getDeclaredField("coverPlacementPredicate");
            if (actual.getType() != predicateType || !Modifier.isFinal(actual.getModifiers()) || Modifier.isStatic(actual.getModifiers())) return false;
            actual.setAccessible(true);
            Class<?> facade = nativeClass(IMPLEMENTATION);
            Field expected = staticField(facade, "isCoverPlaceable", IMPLEMENTATION, predicateType);
            return read(actual, placer) == read(expected, null)
                && (Boolean) call(method(placer.getClass(), "allowOnPrimitiveBlock", PLACER, boolean.class), placer)
                && (Boolean) call(method(placer.getClass(), "isGuiClickable", PLACER, boolean.class), placer);
        } catch (ReflectiveOperationException | SecurityException failure) {
            throw gap("AE2 饰面专用 placer ABI 不可读");
        }
    }

    /** 构造复用固定盖板入口，正文保留公开宿主物品材料的完整剩余根。 */
    static GregTechCoverBindings.Binding binding() {
        return new GregTechCoverBindings.Binding() {
            @Override public String implementation() { return IMPLEMENTATION; }
            @Override public GregTechCoverBindings.Prepared prepare(GregTechCoverBindings.RegistrationFacts facts) throws IOException {
                if (facts.builtinPlacer || facts.itemNames == null) return null;
                try {
                    Native nativeState = new Native(facts);
                    GregTechCoverBindings.Prepared construct = GregTechCoverBindings.standard(IMPLEMENTATION, 0, 0, false,
                        GregTechCoverBindings.PlacerAdmission.FIXED_REGISTERED, nativeState, new GregTechCoverBindings.Hooks() {}).prepare(facts);
                    if (construct == null) return null;
                    // 只借共同有界观察声明；保留固定 Prepared 的确切类型供专题外观选择。
                    GregTechCoverObservation.Fixed observation = GregTechCoverObservation.require(
                        GregTechCoverObservation.attachBounded(construct, facts, BASE, 4, MAX_TAG_BYTES, MAX_BODY_BYTES));
                    return new Prepared(construct, nativeState, observation);
                } catch (ReflectiveOperationException | SecurityException failure) {
                    throw gap("AE2 饰面原生读出或目标解析 ABI 不可读");
                }
            }
        };
    }

    private static final class Native implements GregTechCoverBindings.Data {
        final GregTechItemNames items;
        final Method getStack, getFlags, getBlock, getMeta;

        Native(GregTechCoverBindings.RegistrationFacts facts) throws ReflectiveOperationException, IOException {
            items = facts.itemNames;
            Class<?> type = facts.nativeType;
            getStack = method(type, "getStack", BASE, ItemStack.class);
            getFlags = method(type, "getFlags", BASE, int.class);
            getBlock = staticMethod(type, "getFacadeItemBlock", IMPLEMENTATION, Block.class, ItemStack.class);
            getMeta = staticMethod(type, "getFacadeItemMeta", IMPLEMENTATION, int.class, ItemStack.class);
        }

        @Override public SemanticValue decode(NBTBase data) throws IOException {
            return GregTechFacadeCoverProfile.configuration(flags(body(data).getByte("mFlags")));
        }

        @Override public NBTBase encode(SemanticValue value) throws IOException {
            throw gap("AE2 饰面原生正文需要正式带标签物料");
        }

        SemanticValue decodeItem(SemanticValue identity, NBTBase data) throws IOException {
            NBTTagCompound stack = body(data).getCompoundTag("mStack");
            Item registered = items.require(GregTechFacadeCoverProfile.ITEM);
            if (!GregTechFacadeCoverProfile.ITEM.equals(SemanticFields.text(identity, "identity"))
                || SemanticFields.integer(identity, "damage", -1) != 0
                || stack.func_150296_c().size() != 4
                || !stack.hasKey("id", 2) || stack.getShort("id") != Item.getIdFromItem(registered)
                || !stack.hasKey("Count", 1) || stack.getByte("Count") != 1
                || !stack.hasKey("Damage", 2) || stack.getShort("Damage") != 0 || !stack.hasKey("tag", 10))
                throw gap("AE2 饰面 mStack 与外层原生身份不符");
            Tag tag = validateTag(stack.getCompoundTag("tag"));
            ItemStack exact = ItemStack.loadItemStackFromNBT(stack);
            if (exact == null || exact.getItem() != registered || !stack.equals(exact.writeToNBT(new NBTTagCompound())))
                throw gap("AE2 饰面 mStack 无法无损恢复");
            target(exact, tag);
            return SemanticFields.with(SemanticFields.with(identity, "has_nbt", SemanticValue.bool(true)), "properties",
                GregTechFacadeCoverProfile.tagProperties(tag.mod, tag.name, tag.itemId, tag.metadata));
        }

        ItemStack stack(Item nativeItem, SemanticValue item) throws IOException {
            String problem = GregTechFacadeCoverProfile.itemProblem(item);
            if (!problem.isEmpty()) throw gap(problem);
            Item registered = items.require(GregTechFacadeCoverProfile.ITEM);
            if (nativeItem != registered || !AE2_ITEM.equals(registered.getClass().getName()))
                throw gap("AE2 饰面物品偏离固定注册");
            MaterialDemand.Row row = ForgeInventoryMaterialItems.resolve(item);
            ItemStack stack = row == null ? null : ForgeStoredItems.restore(row);
            if (stack == null || stack.getItem() != registered || stack.stackSize != 1 || stack.getItemDamage() != 0)
                throw gap("AE2 饰面精确物料不能还原");
            target(stack, validateTag(stack.getTagCompound()));
            return stack;
        }

        Block target(ItemStack stack, Tag tag) throws IOException {
            Item targetItem = items.require(tag.mod + ":" + tag.name);
            Block target = Block.getBlockFromItem(targetItem);
            if (Item.getIdFromItem(targetItem) != tag.itemId || target == null || Item.getItemFromBlock(target) != targetItem
                || call(getBlock, null, stack) != target || (Integer) call(getMeta, null, stack) != tag.metadata)
                throw gap("AE2 饰面目标不能按本次固定注册同时还原命名和数字引用");
            return target;
        }

        void preflight(Object cover) throws IOException {
            ItemStack stack = (ItemStack) call(getStack, cover);
            if (stack == null || stack.getItem() != items.require(GregTechFacadeCoverProfile.ITEM)
                || stack.stackSize != 1 || stack.getItemDamage() != 0)
                throw gap("现场 AE2 饰面缺少固定单件原生物料");
            Tag tag = validateTag(stack.getTagCompound());
            flags((Integer) call(getFlags, cover));
            target(stack, tag);
        }
    }

    private static final class Prepared implements GregTechCoverObservation.Qualified {
        private final GregTechCoverBindings.Prepared construct;
        private final Native nativeState;
        private final GregTechCoverObservation.Fixed observation;

        Prepared(GregTechCoverBindings.Prepared construct, Native nativeState, GregTechCoverObservation.Fixed observation) {
            this.construct = construct;
            this.nativeState = nativeState;
            this.observation = observation;
        }

        @Override public GregTechCoverObservation.Fixed observation() { return observation; }
        @Override public String implementation() { return construct.implementation(); }
        @Override public int minimumTickRate() { return construct.minimumTickRate(); }
        @Override public SemanticValue decode(NBTBase data) throws IOException { return nativeState.decode(data); }
        @Override public NBTBase encode(SemanticValue value) throws IOException { return nativeState.encode(value); }
        @Override public SemanticValue decodeItem(SemanticValue item, NBTBase data) throws IOException { return nativeState.decodeItem(item, data); }
        @Override public NBTBase encode(SemanticValue item, SemanticValue value) throws IOException {
            ItemStack stack = stack(nativeState.items.require(GregTechFacadeCoverProfile.ITEM), item);
            NBTTagCompound body = new NBTTagCompound();
            body.setTag("mStack", stack.writeToNBT(new NBTTagCompound()));
            body.setByte("mFlags", (byte) flags(GregTechFacadeCoverProfile.flags(value)));
            return body;
        }
        @Override public ItemStack stack(Item nativeItem, SemanticValue item) throws IOException { return nativeState.stack(nativeItem, item); }
        @Override public Object create(ItemStack item, ForgeDirection side, Object host) throws IOException {
            return construct.create(item, side, host);
        }
        @Override public void preflightPrototype(Object prototype) throws IOException { construct.preflightPrototype(prototype); }
        @Override public void preflightCarrier(Object host) throws IOException { construct.preflightCarrier(host); }
        @Override public boolean requiresRestoreSideCheck() { return true; }
        @Override public void preflightObserved(Object cover) throws IOException {
            construct.preflightObserved(cover);
            // 先核固定结构和字段长度，再允许共同观察入口保存 mStack。
            nativeState.preflight(cover);
        }
        @Override public void afterApply(Object host) throws IOException { construct.afterApply(host); }
    }

    /** 客户端取得同一固定 binding 的已验证饰面目标。 */
    static Resolved facadeTarget(GregTechCoverBindings.Prepared binding, SemanticValue item) throws IOException {
        if (!(binding instanceof Prepared)) return null;
        Native nativeState = ((Prepared) binding).nativeState;
        ItemStack stack = nativeState.stack(nativeState.items.require(GregTechFacadeCoverProfile.ITEM), item);
        return new Resolved((Block) call(nativeState.getBlock, null, stack), (Integer) call(nativeState.getMeta, null, stack));
    }

    public static final class Resolved {
        public final Block block;
        public final int metadata;

        private Resolved(Block block, int metadata) {
            this.block = block;
            this.metadata = metadata;
        }
    }

    private static NBTTagCompound body(NBTBase value) throws IOException {
        if (!(value instanceof NBTTagCompound)) throw gap("AE2 饰面正文需要 compound");
        NBTTagCompound body = (NBTTagCompound) value;
        if (body.func_150296_c().size() != 2 || !body.hasKey("mStack", 10) || !body.hasKey("mFlags", 1))
            throw gap("AE2 饰面正文需要 mStack compound 与 mFlags BYTE");
        return body;
    }

    private static int flags(int value) throws IOException {
        if (value < 0 || value > 15) throw gap("AE2 饰面通行位超出低四位");
        return value;
    }

    private static Tag validateTag(NBTTagCompound tag) throws IOException {
        if (tag == null || tag.func_150296_c().size() != 3 || !tag.hasKey("x", 11)
            || !tag.hasKey("modid", 8) || !tag.hasKey("itemname", 8)) throw gap("AE2 饰面需要完整新版精确标签");
        String mod = tag.getString("modid"), name = tag.getString("itemname");
        int[] coordinates = tag.getIntArray("x");
        if (coordinates.length != 2 || !GregTechFacadeCoverProfile.validName(mod, name)
            || !GregTechFacadeCoverProfile.validCoordinates(coordinates[0], coordinates[1]))
            throw gap("AE2 饰面目标名或 x 数组越出固定包络");
        return new Tag(mod, name, coordinates[0], coordinates[1]);
    }

    private static final class Tag {
        final String mod, name;
        final int itemId, metadata;
        Tag(String mod, String name, int itemId, int metadata) {
            this.mod = mod;
            this.name = name;
            this.itemId = itemId;
            this.metadata = metadata;
        }
    }

    private static ForgeBlockContent.HostEncodingGap gap(String message) {
        return new ForgeBlockContent.HostEncodingGap(message);
    }
}
