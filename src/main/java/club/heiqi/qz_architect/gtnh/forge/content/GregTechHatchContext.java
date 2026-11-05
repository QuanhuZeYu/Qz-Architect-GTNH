package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.block.Block;
import net.minecraft.nbt.NBTTagCompound;
import gregtech.api.enums.Textures;
import gregtech.api.interfaces.IBlockContainer;
import gregtech.api.interfaces.IHasIndexedTexture;
import gregtech.api.util.GTUtility;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechHatchAppearance;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** Catalog持有的命名机壳双向表；Binding与客户端只消费所属Definition的这份固定版本。 */
public final class GregTechHatchContext {
    public final long revision;
    private final Map<Integer, Entry> indices;
    private final Map<SemanticValue, Entry> names;
    private final Set<Integer> ambiguous;
    private final Access access;
    private final String accessProblem;

    GregTechHatchContext(GregTechBlockContent.NamedBlocks blocks) {
        revision = blocks.revision;
        Access abi = null; String problem = "";
        try { abi = new Access(); }
        catch (ReflectiveOperationException | LinkageError unavailable) { problem = "GT265仓背景公开ABI不可用：" + unavailable.getClass().getSimpleName(); }
        access = abi; accessProblem = problem;
        Map<Integer, Entry> byIndex = new HashMap<>();
        Map<SemanticValue, Entry> byName = new HashMap<>();
        Set<Integer> conflicts = new HashSet<>();
        for (GregTechBlockContent.NamedBlock block : blocks.entries) {
            if(!block.problem().isEmpty())continue;
            if (!(block.block instanceof IHasIndexedTexture)) continue;
            int id = GTUtility.getCasingTextureIndex(block.block, block.metadata);
            if (id <= 0 || id >= 128 * 128 || id == Textures.BlockIcons.ERROR_TEXTURE_INDEX) continue;
            Entry entry = new Entry(block, id), previous = byIndex.get(id);
            // 不同Block/meta共享纹理编号时，仅拒绝此编号；canonical别名已由普通块表归一。
            if (previous != null && (previous.block.block != block.block || previous.block.metadata != block.metadata)) conflicts.add(id);
            else byIndex.put(id, entry);
            byName.put(entry.value, entry);
        }
        indices = Collections.unmodifiableMap(byIndex); names = Collections.unmodifiableMap(byName);
        ambiguous = Collections.unmodifiableSet(conflicts);
    }
    public SemanticValue capture(NBTTagCompound source) throws IOException {
        for (String field : GregTechHatchAppearance.SOURCE_FIELDS)
            if (!source.hasKey(field, 3) || !GregTechHatchAppearance.sourceIndex(source.getInteger(field)))
                throw gap("GT仓机壳缺少合法INT来源：" + field);
        int id = source.getInteger("texturePage") << 7 | source.getInteger("textureIndex");
        if (id == 0) return GregTechHatchAppearance.tierDefault();
        Entry entry = indices.get(id);
        if (ambiguous.contains(id)) throw gap("GT仓机壳纹理编号存在多个命名目标：" + id);
        if (entry == null) throw gap("GT仓机壳纹理编号尚无已发布命名内容：" + id);
        verify(entry);
        return entry.value;
    }
    public int textureId(SemanticValue value) throws IOException {
        String problem = GregTechHatchAppearance.validate(value);
        if (!problem.isEmpty()) throw gap(problem);
        value = GregTechHatchAppearance.normalize(value);
        if (GregTechHatchAppearance.tierDefault().equals(value)) return 0;
        Entry entry = names.get(value);
        if (entry == null) throw gap("GT仓背景没有固定命名机壳映射");
        if (ambiguous.contains(entry.id)) throw gap("GT仓目标机壳纹理编号存在歧义：" + entry.id);
        verify(entry);
        return entry.id;
    }
    /** 返回所属Definition已冻结的命名来源，供固定内容snapshot核同一Active实例。 */
    public GregTechBlockContent.NamedBlock sourceBlock(SemanticValue value)throws IOException {
        if(textureId(value)==0)return null;return names.get(GregTechHatchAppearance.normalize(value)).block;
    }
    public void preflight(SemanticValue value, Object meta) throws IOException {
        textureId(value);
        if (access == null) throw gap(accessProblem);
        if (meta != null && !access.type.isInstance(meta)) throw gap("GT仓背景目标没有MTEHatch能力");
    }
    public void apply(SemanticValue value, Object meta) throws IOException {
        preflight(value, meta);
        if (meta == null) throw gap("GT仓背景写入缺少现场MTE");
        int id = textureId(value);
        call(access.update, meta, id);
        NBTTagCompound observed = new NBTTagCompound();
        call(access.save, meta, observed);
        if (!GregTechHatchAppearance.normalize(value).equals(capture(observed))) throw gap("GT仓背景公开API写后读回不符");
        Object texture = call(access.texture, meta);
        if (id == 0 && texture != null) throw gap("GT仓tier_default背景读回不符");
        if (id != 0) verifyTexture(value, texture);
    }
    public void write(SemanticValue value, NBTTagCompound tag) throws IOException {
        int id = textureId(value);
        tag.setInteger("texturePage", id >> 7); tag.setInteger("textureIndex", id & 127);
    }
    /** 只读取原纹理的公开块数据；未知或被覆盖的槽不伪装成命名机壳。 */
    public void verifyTexture(SemanticValue value, Object texture) throws IOException {
        int id = textureId(value);
        if (id == 0) return;
        Entry entry = indices.get(id);
        if (!(texture instanceof IBlockContainer)) throw gap("GT命名机壳纹理缺少可核对的块身份");
        IBlockContainer block = (IBlockContainer) texture;
        if (block.getBlock() != entry.block.block || block.getMeta() != entry.block.metadata)
            throw gap("GT机壳纹理槽已被其他内容覆盖");
    }
    private static void verify(Entry entry) throws IOException {
        String problem=entry.block.problem();if(!problem.isEmpty())throw gap(problem);
        if (Block.blockRegistry.getObject(entry.block.identity) != entry.block.block
            || !entry.block.identity.equals(Block.blockRegistry.getNameForObject(entry.block.block))
            || GTUtility.getCasingTextureIndex(entry.block.block, entry.block.metadata) != entry.id)
            throw gap("GT机壳当前注册或原生纹理编码已变化");
    }
    /** 复杂GT类只冻结公开方法ABI，不形成编译继承依赖或直写私有纹理字段。 */
    private static final class Access {
        final Class<?> type;
        final Method update, save, texture;
        Access() throws ReflectiveOperationException {
            type = Class.forName("gregtech.api.metatileentity.implementations.MTEHatch");
            update = type.getMethod("updateTexture", int.class);
            save = type.getMethod("saveNBTData", NBTTagCompound.class);
            texture = type.getMethod("getCasingTexture");
            if (update.getDeclaringClass() != type || update.getReturnType() != void.class || !Modifier.isFinal(update.getModifiers())
                || save.getDeclaringClass() != type || save.getReturnType() != void.class || texture.getDeclaringClass() != type
                || !texture.getReturnType().getName().equals("gregtech.api.interfaces.ITexture")) throw new NoSuchMethodException("MTEHatch公开背景方法声明变化");
        }
    }
    private static Object call(Method method, Object target, Object... args) throws IOException {
        try { return method.invoke(target, args); }
        catch (ReflectiveOperationException | RuntimeException failure) {
            throw new IOException("GT仓背景公开API失败：" + method.getName(), ForgeGregTechMachines.cause(failure));
        }
    }
    private static final class Entry {
        final GregTechBlockContent.NamedBlock block;
        final int id;
        final SemanticValue value;
        Entry(GregTechBlockContent.NamedBlock block, int id) {
            this.block = block; this.id = id; value = GregTechHatchAppearance.casing(block.identity, block.variant);
        }
    }
    private static ForgeBlockContent.HostEncodingGap gap(String reason) { return new ForgeBlockContent.HostEncodingGap(reason); }
}
