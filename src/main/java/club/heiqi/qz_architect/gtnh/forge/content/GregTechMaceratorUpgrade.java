package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMaceratorProfile.*;
import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import com.mojang.authlib.GameProfile;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.util.IChatComponent;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.oredict.OreDictionary;

import club.heiqi.qz_architect.core.construction.ConstructionCapability.Action;
import club.heiqi.qz_architect.core.construction.ConstructionCapability.Placement;
import club.heiqi.qz_architect.core.construction.ConstructionCapability.Plan;
import club.heiqi.qz_architect.core.construction.ConstructionData.Actual;
import club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation;
import club.heiqi.qz_architect.core.construction.ConstructionData.Material;
import club.heiqi.qz_architect.core.construction.ConstructionData.Result;
import club.heiqi.qz_architect.core.construction.ConstructionData.Status;
import club.heiqi.qz_architect.core.construction.ConstructionStatus.Mode;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.instance.MaterialContainer;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechResourceOperations.LocalAction;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechResourceOperations.LocalContext;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechResourceOperations.Session;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechResourceOperations.Uncertain;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechResourceOperations.WriteBoundary;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.instance.ForgeStoredItems;

/** GT265 工业粉碎机的原位单件升级，预扣与结算由同格施工协调器负责。 */
final class GregTechMaceratorUpgrade implements LocalAction {
    private static final String LABEL = "工业粉碎机原位升级";
    private static final String CHIP_LIST = "gtPlusPlus.xmod.gregtech.api.enums.GregtechItemList";
    private static final GameProfile TEMPORARY_HAND = new GameProfile(
        UUID.fromString("c8b655da-e711-42b5-a130-34c2428c79d4"), "[QzArchitect]");

    private final Facts facts;
    private final String problem;

    private GregTechMaceratorUpgrade(Object prototype) {
        Facts prepared = null;
        String unavailable = "";
        try {
            prepared = new Facts(prototype);
        } catch (ReflectiveOperationException | IOException | RuntimeException | LinkageError failure) {
            unavailable = "GT265 原生升级能力不可用：" + expectedFailure(failure).getMessage();
        }
        facts = prepared;
        problem = unavailable;
    }

    static LocalAction bind(Object prototype) {
        return GregTechMaceratorBinding.supported(prototype) ? new GregTechMaceratorUpgrade(prototype) : null;
    }

    @Override public Plan quote(Actual actual, Mode mode, boolean force, ForgeBlockContent content) throws IOException {
        if (mode != Mode.SURVIVAL || actual == null || actual.target == null || !actual.tileEntity || actual.state == null) return null;
        Interpretation target = actual.target.interpretation;
        if (target == null || !actual.identity.equals(target.identity) || stateTier(actual.state) != BASE
            || stateTier(target.state) != UPGRADED) return null;
        if (!target.semanticComplete || !target.problem.isEmpty() || !actual.problem.isEmpty()
            || !actual.members.isEmpty() || !actual.target.members.isEmpty()) throw gap("需要完整的单主体目标和现场解释");
        SemanticValue expected = withoutTier(target.comparisonState()), observed = withoutTier(actual.state);
        if (!expected.equals(observed)) throw gap("施工需要先对齐等级以外的配置、附件和资源");
        if (facts == null) throw gap(problem);
        facts.binding(ForgeGregTechMachines.from(content, target.identity).definition(target.state));
        Material material = facts.materials.get(0);
        return new Plan(new Result(Status.NEEDED, material, "使用一件精确升级芯片"),
            new Action(Collections.singletonList(new Placement(actual.target, actual.identity, target.state, true, actual)),
                force, facts.materials, Collections.emptyList()));
    }

    @Override public List<Session> prepare(LocalContext context) throws IOException {
        if (facts == null) throw gap(problem);
        facts.requireTier(context, BASE);
        ItemStack stack = facts.temporaryChip();
        TemporaryHand hand = new TemporaryHand(context.tile);
        hand.setCurrentItemOrArmor(0, stack);
        return Collections.singletonList(new Session() {
            @Override public List<Material> materials() { return facts.materials; }

            @Override public void preflight() throws IOException {
                facts.requireTier(context, BASE);
                facts.requireHand(hand, stack);
            }

            @Override public List<Material> write(WriteBoundary boundary) throws IOException {
                facts.requireTier(context, BASE);
                facts.requireHand(hand, stack);
                ForgeDirection side = (ForgeDirection) call(facts.front, context.tile);
                if (side == null || side == ForgeDirection.UNKNOWN) throw gap("现场正面不可用");
                boundary.begin();
                try {
                    // 原生 depleteStack 返回剩余栈，单件时原生会把临时手持位置设成 null。
                    if (!Boolean.TRUE.equals(call(facts.rightClick, context.meta, context.tile, hand, side, 0.5f, 0.5f, 0.5f))
                        || hand.getHeldItem() != null || !Boolean.TRUE.equals(read(facts.updated, context.meta)))
                        throw new Uncertain("工业粉碎机原生升级的单件消耗或结构复查未回证");
                    facts.requireTier(context, UPGRADED);
                    // 原生 tick 复查结构后以 getUpdateData 发布结构等级，协调器发布正常方块更新。
                    return facts.materials;
                } finally {
                    hand.setCurrentItemOrArmor(0, null);
                }
            }

            @Override public boolean verify(LocalContext current, Interpretation after) throws IOException {
                facts.requireTier(current, UPGRADED);
                return stateTier(after.state) == UPGRADED;
            }
        });
    }

    private static byte stateTier(SemanticValue state) {
        SemanticValue values = GregTechMetaProfiles.values(state, ID);
        return INSTANCE.validate(values, state).isEmpty() ? tier(values) : -1;
    }

    private static SemanticValue withoutTier(SemanticValue state) {
        // 同时投影正式等级和比较态可能保留的旧来源字段。
        return withoutEntry(withoutEntry(state, "profiles", ID), "properties", "mTier");
    }

    private static SemanticValue withoutEntry(SemanticValue state, String group, String entry) {
        SemanticValue previous = SemanticFields.get(state, group);
        if (previous == null || previous.type != SemanticValue.Type.PROPERTIES) return state;
        SemanticValue remaining = SemanticFields.without(previous, entry);
        return remaining.propertyValues().isEmpty() ? SemanticFields.without(state, group)
            : SemanticFields.with(state, group, remaining);
    }

    /** 只向已核右键入口提供隔离手持槽，实体从不入世或注册到服务器玩家列表。 */
    private static final class TemporaryHand extends EntityPlayer {
        private final int x, y, z;

        TemporaryHand(TileEntity tile) {
            super(tile.getWorldObj(), TEMPORARY_HAND);
            x = tile.xCoord;
            y = tile.yCoord;
            z = tile.zCoord;
        }

        @Override public void addChatMessage(IChatComponent message) {}
        @Override public boolean canCommandSenderUseCommand(int level, String command) { return false; }
        @Override public ChunkCoordinates getPlayerCoordinates() { return new ChunkCoordinates(x, y, z); }
    }

    private static final class Facts {
        final Object prototype, chip;
        final GregTechMaceratorType model;
        final Method get, isSet, matchesChip, rightClick, front;
        final Field chipEntry, updated;
        final GregTechMetaFacts.Carrier carrier;
        final Item chipItem;
        final MaterialContainer.Key chipKey;
        final List<Material> materials;

        Facts(Object prototype) throws ReflectiveOperationException, IOException {
            this.prototype = prototype;
            Class<?> type = prototype.getClass();
            model = GregTechMaceratorType.find(prototype);
            if (model == null || type != nativeClass(model.type)) throw gap("原型精确类不符");
            carrier = GregTechMetaFacts.carrier(type);
            front = method(carrier.carrierType, "getFrontFacing", GregTechMetaFacts.BASE, ForgeDirection.class);
            rightClick = method(type, "onRightclick", model.type, boolean.class,
                nativeClass(GregTechMetaFacts.TILE), EntityPlayer.class, ForgeDirection.class, float.class, float.class, float.class);
            updated = field(type, "mUpdated", GregTechStandardControllerType.MULTI, boolean.class);

            Class<?> list = nativeClass(CHIP_LIST);
            chipEntry = staticField(list, "Maceration_Upgrade_Chip", CHIP_LIST, list);
            chip = read(chipEntry, null);
            get = method(list, "get", CHIP_LIST, ItemStack.class, long.class, Object[].class);
            isSet = method(list, "hasBeenSet", CHIP_LIST, boolean.class);
            matchesChip = method(list, "isStackEqual", CHIP_LIST, boolean.class, Object.class, boolean.class, boolean.class);
            ItemStack registered = registeredChip();
            if (registered == null || registered.stackSize != 1 || registered.getItem() == null
                || registered.getItemDamage() == OreDictionary.WILDCARD_VALUE) throw gap("缺少原生注册的单件精确升级芯片");
            chipItem = registered.getItem();
            chipKey = ForgeStoredItems.key(registered);
            if (chipKey == null || chipKey.hasData() != registered.hasTagCompound()) throw gap("升级芯片缺少精确材料键");
            restoreChip(registered);
            materials = Collections.singletonList(new Material(chipKey.identity, chipKey.damage, 1, chipKey.tag()));
        }

        GregTechMaceratorBinding binding(ForgeGregTechMachines.Definition definition) throws IOException {
            if (definition.id != model.id || definition.prototype() != prototype || definition.pipe
                || !model.canonical.equals(definition.nativeCanonical)) throw gap("固定机器身份变化");
            GregTechMetaBindings.Binding bound = definition.profiles.binding(ID);
            if (!(bound instanceof GregTechMaceratorBinding)) throw gap("固定等级能力变化");
            return (GregTechMaceratorBinding) bound;
        }

        void requireTier(LocalContext context, byte expected) throws IOException {
            GregTechMaceratorBinding bound = binding(context.definition);
            if (context.meta == null || context.meta == prototype || context.meta.getClass() != prototype.getClass()
                || carrier.live(context.meta, model.id, context.definition.baseType, false, LABEL) != context.tile
                || !(context.tile.getWorldObj() instanceof WorldServer)) throw gap("升级只受理存活的服务端控制器");
            bound.observeConfiguration(context.definition, context.meta, values(expected));
        }

        ItemStack registeredChip() throws IOException {
            if (chip == null || read(chipEntry, null) != chip || !Boolean.TRUE.equals(call(isSet, chip)))
                throw gap("升级芯片注册变化");
            return (ItemStack) call(get, chip, 1L, new Object[0]);
        }

        ItemStack temporaryChip() throws IOException {
            return restoreChip(registeredChip());
        }

        private ItemStack restoreChip(ItemStack registered) throws IOException {
            ItemStack restored = ForgeStoredItems.restore(chipKey, 1);
            if (restored == null || restored.getItem() != chipItem || Item.itemRegistry.getObject(chipKey.identity) != chipItem
                || !ItemStack.areItemStacksEqual(registered, restored)
                || !Boolean.TRUE.equals(call(matchesChip, chip, restored, false, true))) throw gap("升级芯片精确材料与原生注册不符");
            return restored;
        }

        void requireHand(TemporaryHand hand, ItemStack stack) throws IOException {
            if (hand.isSneaking() || hand.getHeldItem() != stack || stack.getItem() != chipItem || stack.stackSize != 1
                || !Boolean.TRUE.equals(call(matchesChip, chip, stack, false, true))) throw gap("原生升级手持条件变化");
        }
    }

    private static ForgeBlockContent.HostEncodingGap gap(String detail) {
        return new ForgeBlockContent.HostEncodingGap(LABEL + "：" + detail);
    }
}
