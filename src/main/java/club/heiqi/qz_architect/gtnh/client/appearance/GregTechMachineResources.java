package club.heiqi.qz_architect.gtnh.client.appearance;

import java.lang.reflect.Field;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.util.IIcon;
import net.minecraftforge.client.event.TextureStitchEvent;
import net.minecraftforge.common.MinecraftForge;

import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;

/** MIT；只观察GT已注册的原生图集与显示选项，不加载第二份PNG。 */
@SideOnly(Side.CLIENT)
public final class GregTechMachineResources {
    private static final GregTechMachineResources EVENTS = new GregTechMachineResources();
    private static boolean installed, stitching, pending, optionsKnown, glow, fixedBottom, anaglyph, hatchIndicators;
    private static long revision;
    private static TextureMap atlas;
    private static Field proxyField, glowField, fixedBottomField, hatchIndicatorsField;
    private static Class<?> proxyType;

    private GregTechMachineResources() {}

    /** 客户端初始化时调用，先于下一轮方块图集拼接。 */
    public static synchronized void install() {
        if (installed) return;
        atlas = Minecraft.getMinecraft().getTextureMapBlocks();
        MinecraftForge.EVENT_BUS.register(EVENTS);
        installed = true;
    }

    @SubscribeEvent
    public void before(TextureStitchEvent.Pre event) {
        if (event.map.getTextureType() != 0) return;
        synchronized (GregTechMachineResources.class) {
            atlas = event.map;
            stitching = true;
            revision++;
        }
    }

    @SubscribeEvent
    public void after(TextureStitchEvent.Post event) {
        if (event.map.getTextureType() != 0) return;
        synchronized (GregTechMachineResources.class) {
            atlas = event.map;
            stitching = false;
            pending = true;
            revision++;
        }
    }

    /** 主客户端资源发布链合并此代次；选项改变也使已有mesh失效。 */
    public static synchronized void publish() {
        observeOptions();
        if (pending) {
            pending = false;
            revision++;
        }
    }

    /** 周期发布负责发现选项变化；同代次材质读取复用发布值，独立首次查询仍建立事实。 */
    public static synchronized long revision() {
        ensureOptions();
        return revision;
    }

    static synchronized boolean glowEnabled() { ensureOptions(); return glow; }
    static synchronized boolean fixedBottom() { ensureOptions(); return fixedBottom; }
    static synchronized boolean hatchIndicators() { ensureOptions(); return hatchIndicators; }

    private static void ensureOptions() {
        if (!optionsKnown) observeOptions();
    }

    static String contextProblem() {
        return "当前预览显示机器自身材质，机组额外覆盖层尚未捕获"
            + (Loader.isModLoaded("angelica") ? "；资源包连接纹理尚未随邻接变化" : "");
    }

    static synchronized IIcon icon(IIcon icon, String source) {
        if (!installed || stitching || atlas == null)
            throw new VanillaBlockAppearance.Unavailable("GT机器图集尚未发布：" + source);
        if (icon == null || icon.getIconName() == null || atlas.getAtlasSprite(icon.getIconName()) != icon
            || icon == atlas.getAtlasSprite("missingno"))
            throw new VanillaBlockAppearance.Unavailable("GT机器缺少本轮原生图集图标：" + source);
        return icon;
    }

    private static void observeOptions() {
        try {
            if (proxyField == null) proxyField = Class.forName("gregtech.GTMod").getField("proxy");
            Object proxy = proxyField.get(null);
            if (proxy == null) throw new VanillaBlockAppearance.Unavailable("GT客户端显示配置尚未就位");
            if (proxyType != proxy.getClass()) {
                glowField = proxy.getClass().getField("mRenderGlowTextures");
                fixedBottomField = proxy.getClass().getField("fixedBottomFaceUV");
                hatchIndicatorsField = proxy.getClass().getField("mRenderIndicatorsOnHatch");
                if (hatchIndicatorsField.getType() != boolean.class
                    || !hatchIndicatorsField.getDeclaringClass().getName().equals("gregtech.common.GTProxy"))
                    throw new NoSuchFieldException("mRenderIndicatorsOnHatch声明不符");
                proxyType = proxy.getClass();
            }
            boolean nextGlow = glowField.getBoolean(proxy);
            boolean nextFixed = fixedBottomField.getBoolean(proxy);
            boolean nextAnaglyph = Minecraft.getMinecraft().gameSettings.anaglyph;
            boolean nextIndicators = hatchIndicatorsField.getBoolean(proxy);
            if (!optionsKnown || glow != nextGlow || fixedBottom != nextFixed || anaglyph != nextAnaglyph
                || hatchIndicators != nextIndicators) {
                glow = nextGlow;
                fixedBottom = nextFixed;
                anaglyph = nextAnaglyph;
                hatchIndicators = nextIndicators;
                optionsKnown = true;
                revision++;
            }
        } catch (ReflectiveOperationException | SecurityException error) {
            throw new VanillaBlockAppearance.Unavailable("GT265客户端显示配置ABI不可用：" + error.getClass().getSimpleName());
        }
    }
}
