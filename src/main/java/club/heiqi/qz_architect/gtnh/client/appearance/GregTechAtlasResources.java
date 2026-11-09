package club.heiqi.qz_architect.gtnh.client.appearance;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.util.IIcon;
import net.minecraftforge.client.event.TextureStitchEvent;
import net.minecraftforge.common.MinecraftForge;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;

/** 方块图集只有一个事件源；Pre、Post 和客户端发布各自使旧 token 失效。 */
@SideOnly(Side.CLIENT)
public final class GregTechAtlasResources {
    private static final GregTechAtlasResources EVENTS = new GregTechAtlasResources();
    private static boolean installed, stitching, pending;
    private static TextureMap atlas;
    private static Token token = new Token(0);
    private GregTechAtlasResources() {}

    static synchronized void install() {
        if (installed) return;
        atlas = Minecraft.getMinecraft().getTextureMapBlocks();
        MinecraftForge.EVENT_BUS.register(EVENTS);
        installed = true;
    }
    @SubscribeEvent
    public void before(TextureStitchEvent.Pre event) {
        if (event.map.getTextureType() != 0) return;
        synchronized (GregTechAtlasResources.class) {
            atlas = event.map; stitching = true; advance();
        }
    }
    @SubscribeEvent
    public void after(TextureStitchEvent.Post event) {
        if (event.map.getTextureType() != 0) return;
        synchronized (GregTechAtlasResources.class) {
            atlas = event.map; stitching = false; pending = true; advance();
        }
    }
    static synchronized void publish() {
        if (pending) { pending = false; advance(); }
    }
    static synchronized Token token() { return token; }
    private static void advance() { token = new Token(Math.incrementExact(token.revision)); }

    static synchronized IIcon icon(IIcon icon, String source) {
        if (!installed || stitching || atlas == null)
            throw new VanillaBlockAppearance.Unavailable("GT方块图集尚未发布：" + source);
        if (icon == null || icon.getIconName() == null || atlas.getAtlasSprite(icon.getIconName()) != icon
            || icon == atlas.getAtlasSprite("missingno"))
            throw new VanillaBlockAppearance.Unavailable("GT缺少本轮原生图集图标：" + source);
        return icon;
    }
    static final class Token {
        final long revision;
        private Token(long revision) { this.revision = revision; }
    }
}
