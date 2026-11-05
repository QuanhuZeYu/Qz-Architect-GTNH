package club.heiqi.qz_architect.gtnh.client.appearance;

import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntFunction;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.enums.Textures;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.render.ISBRWorldContext;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;
import club.heiqi.qz_architect.gtnh.forge.content.ForgeGregTechMachines;

/** 四个精确数字存储原型共用cube资料解释，族差异只定义原继承与静态选层规则。 */
@SideOnly(Side.CLIENT)
final class GregTechStorageTextures {
    private static final String STORAGE = "gregtech.common.tileentities.storage.", SUPER_TANK = STORAGE + "MTESuperTank",
        QUANTUM_TANK = STORAGE + "MTEQuantumTank", TANK_BASE = STORAGE + "MTEDigitalTankBase",
        SUPER_CHEST = STORAGE + "MTESuperChest", QUANTUM_CHEST = STORAGE + "MTEQuantumChest", CHEST_BASE = STORAGE + "MTEDigitalChestBase",
        BASIC_TANK = "gregtech.api.metatileentity.implementations.MTEBasicTank",
        TIERED = "gregtech.api.metatileentity.implementations.MTETieredMachineBlock",
        COMMON = "gregtech.api.metatileentity.CommonMetaTileEntity";
    private static final int PLAIN = 0, PIPE = 1, TOP = 2, CHEST = 3;
    private static final Map<Class<?>, Field> TIERS = new HashMap<>();
    private static final Map<Integer, List<GregTechMachineTextures.Layer>> LAYERS = new HashMap<>();
    private static long resourceRevision = Long.MIN_VALUE;
    private GregTechStorageTextures() {}

    static boolean tank(ForgeGregTechMachines.Definition definition) {
        Object prototype = definition.prototype();
        return prototype != null && tank(prototype.getClass().getName());
    }
    private static boolean tank(String type) { return SUPER_TANK.equals(type) || QUANTUM_TANK.equals(type); }
    private static boolean chest(String type) { return SUPER_CHEST.equals(type) || QUANTUM_CHEST.equals(type); }
    static boolean matches(ForgeGregTechMachines.Definition definition) {
        Object prototype = definition.prototype();
        return prototype != null && (tank(prototype.getClass().getName()) || chest(prototype.getClass().getName()));
    }
    static synchronized IntFunction<List<GregTechMachineTextures.Layer>> prepare(ForgeGregTechMachines.Definition definition, int color, int facing) {
        if (!matches(definition) || definition.pipe) throw gap("不是精确Super/Quantum Tank或Chest原型");
        if (color < -1 || color > 15 || facing < 0 || facing > 5) throw gap("缺少合法正式染色或六侧front");
        Object prototype = definition.prototype(); Class<?> type = prototype.getClass();
        final int tier;
        try {
            Field field = TIERS.get(type);
            if (field == null) { field = verify(type); TIERS.put(type, field); }
            tier = field.getByte(prototype);
        } catch (ReflectiveOperationException | SecurityException unavailable) { throw gap("265数字存储外观ABI不可用：" + unavailable.getClass().getSimpleName()); }
        boolean superType = SUPER_TANK.equals(type.getName()) || SUPER_CHEST.equals(type.getName());
        if (superType ? tier < 1 || tier > 5 : tier < 6 || tier > 10) throw gap("数字存储等级超出固定原型域");
        long revision = GregTechMachineResources.revision();
        if (resourceRevision != revision) { LAYERS.clear(); resourceRevision = revision; }
        // 两族原getTexture均不按void/filter/锁或实际存量选层；不读取prototype动态运行字段。
        boolean tank = tank(type.getName());
        return side -> layers(tank, tier, color, facing, side, revision);
    }
    private static int selection(boolean tank, int side, int facing) {
        return tank ? side == 1 ? TOP : side == facing ? PIPE : PLAIN : side == facing ? CHEST : PLAIN;
    }
    private static synchronized List<GregTechMachineTextures.Layer> layers(boolean tank, int tier, int color, int facing, int side, long revision) {
        if (side < 0 || side > 5) throw gap("材质面超出六侧");
        if (revision != GregTechMachineResources.revision()) throw gap("资源代次已变化，等待数字存储重编译");
        int selection = selection(tank, side, facing);
        // 同色同面plain可跨族共享，PIPE/TOP/CHEST各有命名选择位，不按同一tier错误复用口层。
        int key = ((tier * 17 + color + 1) * 6 + side) * 4 + selection;
        List<GregTechMachineTextures.Layer> cached = LAYERS.get(key);
        if (cached != null) return cached;
        Object[][] casings = Textures.BlockIcons.MACHINE_CASINGS;
        if (casings == null || tier >= casings.length || casings[tier] == null || casings[tier].length != 17
            || casings[tier][color + 1] == null) throw gap("原等级/染色机壳底纹缺失");
        List<GregTechMachineTextures.Layer> layers = new ArrayList<>(GregTechMachineTextures.layers(new Object[] {casings[tier][color + 1]}, side));
        if (layers.isEmpty()) throw gap("数字存储机壳底纹不可见");
        if (selection == TOP) {
            layers.addAll(GregTechMachineTextures.iconLayers(Textures.BlockIcons.OVERLAY_QTANK, side, 0xFFFFFF, false));
            layers.addAll(GregTechMachineTextures.iconLayers(Textures.BlockIcons.OVERLAY_QTANK_GLOW, side, 0xFFFFFF, true));
        } else if (selection == CHEST) {
            layers.addAll(GregTechMachineTextures.iconLayers(Textures.BlockIcons.OVERLAY_SCHEST, side, 0xFFFFFF, false));
            layers.addAll(GregTechMachineTextures.iconLayers(Textures.BlockIcons.OVERLAY_SCHEST_GLOW, side, 0xFFFFFF, true));
        } else if (selection == PIPE) layers.addAll(GregTechMachineTextures.iconLayers(Textures.BlockIcons.OVERLAY_PIPE, side, 0xFFFFFF, false));
        if (revision != GregTechMachineResources.revision()) throw gap("数字存储材质准备期间图集或选项变化");
        List<GregTechMachineTextures.Layer> result = Collections.unmodifiableList(layers); LAYERS.put(key, result); return result;
    }
    private static Field verify(Class<?> type) throws ReflectiveOperationException {
        boolean tank = tank(type.getName());
        String base = tank ? TANK_BASE : CHEST_BASE;
        String[] ancestors = tank ? new String[] {base, BASIC_TANK, TIERED}
            : SUPER_CHEST.equals(type.getName()) ? new String[] {QUANTUM_CHEST, base, TIERED} : new String[] {base, TIERED};
        Class<?> current = type.getSuperclass();
        for (String ancestor : ancestors) {
            if (current == null || !ancestor.equals(current.getName())) throw gap("数字存储精确继承闭包已变化");
            current = current.getSuperclass();
        }
        if (hasType(type, "gregtech.common.render.IMTERenderer") || hasType(type, "com.gtnewhorizon.structurelib.alignment.IAlignmentProvider"))
            throw gap("数字存储声明额外几何或对齐能力");
        Field tier = type.getField("mTier");
        if (!TIERED.equals(tier.getDeclaringClass().getName()) || tier.getType() != byte.class
            || !Modifier.isFinal(tier.getModifiers()) || Modifier.isStatic(tier.getModifiers())) throw gap("数字存储等级不属固定final byte能力");
        Class<?> texture = Class.forName("gregtech.api.interfaces.ITexture", false, type.getClassLoader()), array = Array.newInstance(texture, 0).getClass();
        require(type, "getTexture", base, array, IGregTechTileEntity.class, ForgeDirection.class, ForgeDirection.class, int.class, boolean.class, boolean.class);
        require(type, "getTextureSet", base, Array.newInstance(texture, 0, 0, 0).getClass(), array);
        require(type, "isFacingValid", base, boolean.class, ForgeDirection.class);
        require(type, "renderInWorld", COMMON, boolean.class, ISBRWorldContext.class);
        require(type, "getCollisionBoundingBoxFromPool", COMMON, AxisAlignedBB.class, World.class, int.class, int.class, int.class);
        return tier;
    }
    private static void require(Class<?> type, String name, String owner, Class<?> result, Class<?>... parameters) throws ReflectiveOperationException {
        Method method = type.getMethod(name, parameters);
        if (!owner.equals(method.getDeclaringClass().getName()) || method.getReturnType() != result) throw gap("数字存储材质声明变化：" + name);
    }
    private static boolean hasType(Class<?> type, String name) {
        if (type == null) return false;
        if (type.getName().equals(name) || hasType(type.getSuperclass(), name)) return true;
        for (Class<?> contract : type.getInterfaces()) if (hasType(contract, name)) return true;
        return false;
    }
    private static VanillaBlockAppearance.Unavailable gap(String reason) { return new VanillaBlockAppearance.Unavailable("GT数字存储外观：" + reason); }
}
