package club.heiqi.qz_architect.gtnh.client.appearance;

import java.util.Arrays;

import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.util.IIcon;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.event.TextureStitchEvent;
import net.minecraftforge.common.MinecraftForge;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;
import club.heiqi.qz_architect.client.appearance.VanillaGhostTextures;
import club.heiqi.qz_architect.gtnh.client.model.ObjModelResources;

/** 纹理声明复用宿主，OBJ复用共享CPU资源快照；无纹理光束使用常量白色atlas材质。 */
public final class GregTechEffectResources {
    public static final String DOMAIN = "gregtech:";
    private static final String WHITE = "qz_architect_gtnh:gregtech_effect_white";
    private static final GregTechEffectResources EVENTS = new GregTechEffectResources();
    private static boolean installed, pending;
    private static long revision;
    private static TextureMap atlas;
    private static WhiteSprite white;
    private GregTechEffectResources() {}
    public static synchronized void install() {
        if (installed) return;
        for (String texture : new String[] {"blackhole.png", "laser.png", "Core.png", "Shield.png", "RING.png"})
            VanillaGhostTextures.registerResource(DOMAIN + "textures/model/" + texture);
        for (String model : new String[] {"blackhole.obj", "nano-forge-render-core.obj", "nano-forge-render-shield.obj",
            "nano-forge-render-ring-one.obj", "nano-forge-render-ring-two.obj", "nano-forge-render-ring-three.obj"})
            ObjModelResources.registerResource(DOMAIN + "textures/model/" + model);
        ObjModelResources.install();
        MinecraftForge.EVENT_BUS.register(EVENTS);
        installed = true;
    }
    @SubscribeEvent
    public void before(TextureStitchEvent.Pre event) {
        if (event.map.getTextureType() != 0) return;
        white = new WhiteSprite();
        atlas = event.map;
        if (!event.map.setTextureEntry(WHITE, white)) throw new IllegalStateException("GT特效中性材质重复注册");
        revision++;
        pending = true;
    }
    @SubscribeEvent
    public void after(TextureStitchEvent.Post event) { if (event.map.getTextureType() == 0) pending = true; }
    public static void publish() { if (pending) { pending = false; revision++; } }
    public static long revision() { return revision + ObjModelResources.revision(); }
    static IIcon white() {
        if (white == null || atlas == null || atlas.getAtlasSprite(WHITE) != white)
            throw new VanillaBlockAppearance.Unavailable("GT无纹理光束缺少本轮中性白色材质");
        return white;
    }
    private static final class WhiteSprite extends TextureAtlasSprite {
        WhiteSprite() { super(WHITE); }
        public boolean hasCustomLoader(IResourceManager manager, ResourceLocation location) { return true; }
        public boolean load(IResourceManager manager, ResourceLocation location) {
            clearFramesTextureData();
            setIconWidth(16);
            setIconHeight(16);
            int[] pixels = new int[256];
            Arrays.fill(pixels, 0xFFFFFFFF);
            framesTextureData.add(new int[][] {pixels});
            return false;
        }
        public void generateMipmaps(int levels) {
            if (getFrameCount() != 0) framesTextureData.set(0, Arrays.copyOf(getFrameTextureData(0), levels + 1));
            super.generateMipmaps(levels);
        }
    }
}
