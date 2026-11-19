package club.heiqi.qz_architect.gtnh.client.appearance;

import java.lang.reflect.Field;
import java.util.function.Function;

import net.minecraft.client.Minecraft;
import net.minecraft.util.IIcon;

import cpw.mods.fml.common.Loader;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;

/** MIT；只观察GT已注册的原生图集与显示选项，不加载第二份PNG。 */
@SideOnly(Side.CLIENT)
public final class GregTechMachineResources {
    private static boolean optionsKnown, glow, fixedBottom, anaglyph, hatchIndicators;
    private static long revision;
    private static Token token;
    private static Field proxyField, glowField, fixedBottomField, hatchIndicatorsField;
    private static Class<?> proxyType;

    private GregTechMachineResources() {}

    /** 图集生命周期归共同 owner；机器独立持有显示选项代次。 */
    public static void install() {
        GregTechAtlasResources.install();
        GregTechDynamicMachineTextures.installResources();
    }

    public static synchronized void publish() {
        GregTechAtlasResources.publish();
        observeOptions();
    }

    /** 周期发布负责发现选项变化；同代次材质读取复用发布值，独立首次查询仍建立事实。 */
    public static synchronized long revision() {
        return token().revision;
    }

    /** 共同扩展发布总版本时只累计一次 atlas；此入口单独提供机器选项依赖。 */
    public static synchronized long optionsRevision() { ensureOptions(); return revision; }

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

    static IIcon icon(IIcon icon, String source) { return GregTechAtlasResources.icon(icon, source); }

    /** token 只在 atlas 或选项变化时分配；上下文与内容版本由消费者独立持有。 */
    static synchronized Token token() {
        ensureOptions();
        GregTechAtlasResources.Token atlas = GregTechAtlasResources.token();
        if (token == null || token.atlas != atlas || token.options != revision) token = new Token(atlas, revision);
        return token;
    }

    static final class Token {
        final GregTechAtlasResources.Token atlas;
        final long options, revision;
        private Token(GregTechAtlasResources.Token atlas, long options) {
            this.atlas = atlas; this.options = options; this.revision = Math.addExact(atlas.revision, options);
        }
        void requireCurrent(Function<String, VanillaBlockAppearance.Unavailable> gap) {
            if (this != token()) throw gap.apply("图集或显示选项版本变化，等待重编译");
        }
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
                revision = Math.incrementExact(revision);
            }
        } catch (ReflectiveOperationException | SecurityException error) {
            throw new VanillaBlockAppearance.Unavailable("GT265客户端显示配置ABI不可用：" + error.getClass().getSimpleName());
        }
    }
}
