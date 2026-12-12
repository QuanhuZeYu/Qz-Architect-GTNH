package club.heiqi.qz_architect.building.material;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import club.heiqi.qz_architect.core.construction.ConstructionData;
import club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation;
import club.heiqi.qz_architect.core.construction.ConstructionData.Material;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.content.ForgeSourceInput;
import net.minecraft.block.Block;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

/** 装配时核对世界变体与成品。发布后双向映射随本次宿主快照固定。 */
public final class DecorativeBlocks implements ForgeSourceInput.SourceAdapter, ForgeBlockContent.Adapter {
    private final DecorativeFamily family;
    private final Block block;
    private final ItemBlock item;
    private final Map<Integer, SemanticValue> states = new HashMap<>();
    private final Map<String, Integer> metadata = new HashMap<>();

    private DecorativeBlocks(DecorativeFamily family, Block block, ItemBlock item) {
        this.family = family;
        this.block = block;
        this.item = item;
    }

    public static boolean install(DecorativeFamily family, Block block, Map<Integer, String> encoding) {
        if (ForgeBlockContent.provider(family.identity) != null || ForgeSourceInput.extension(family.identity) != null) {
            return false;
        }
        if (block == null || !family.identity.equals(Block.blockRegistry.getNameForObject(block))) return false;
        Item item = Item.getItemFromBlock(block);
        if (!(item instanceof ItemBlock) || !family.identity.equals(Item.itemRegistry.getNameForObject(item))) {
            return false;
        }
        DecorativeBlocks adapter = new DecorativeBlocks(family, block, (ItemBlock) item);
        if (encoding.isEmpty()) return false;
        for (Map.Entry<Integer, String> entry : encoding.entrySet()) {
            if (!adapter.bind(entry.getKey(), entry.getValue())) return false;
        }
        ForgeSourceInput.register(family.identity, family.provider, null, adapter);
        ForgeBlockContent.register(family.identity, family.provider, null, adapter);
        return true;
    }

    private boolean bind(int meta, String name) {
        SemanticValue state = family.state(name);
        if (state == null || meta < 0 || meta > 15 || block.hasTileEntity(meta)) return false;
        if (!family.mounted && item.getMetadata(meta) != meta) return false;
        if (metadata.put(name, meta) != null) return false;
        states.put(meta, state);
        return true;
    }

    @Override
    public boolean requiresSource() {
        return false;
    }

    @Override
    public SemanticValue decode(String identity, int meta) {
        return family.identity.equals(identity) ? states.get(meta) : null;
    }

    @Override
    public SemanticValue observe(int meta, NBTTagCompound data) {
        return data == null ? states.get(meta) : null;
    }

    @Override
    public String problem(SemanticValue state) {
        String problem = family.problem(state);
        if (!problem.isEmpty()) return problem;
        return metadata.containsKey(family.name(state)) ? "" : "当前模组未启用该装饰种类：" + family.identity;
    }

    @Override
    public int encode(SemanticValue state) {
        if (!family.problem(state).isEmpty()) return -1;
        return metadata.getOrDefault(family.name(state), -1);
    }

    @Override
    public List<Material> materials(Interpretation value) throws ForgeBlockContent.HostEncodingGap {
        int meta = encode(value.state);
        if (meta < 0) throw new ForgeBlockContent.HostEncodingGap(problem(value.state));
        return Collections.singletonList(new Material(family.identity, family.mounted ? 0 : meta, 1));
    }

    @Override
    public ConstructionData.Capability construction(ConstructionData.Capability delegate, ForgeBlockContent content) {
        return BuildingPlacement.wrap(delegate, content);
    }

    @Override
    public String installationProblem(Interpretation target, int meta, boolean provider) {
        if (Block.blockRegistry.getObject(family.identity) != block || Item.getItemFromBlock(block) != item) {
            return "装饰方块或成品注册已变化：" + family.identity;
        }
        return ForgeBlockContent.Adapter.super.installationProblem(target, meta, provider);
    }

    @Override
    public Boolean targetSupported(World world, int[] p, ConstructionData.Target target, ForgeBlockContent content) {
        if (!family.mounted) return null;
        String face = family.name(target.interpretation.state);
        if (!metadata.containsKey(face)) return false;
        ForgeDirection side = ForgeDirection.valueOf(face.toUpperCase(Locale.ROOT));
        int x = p[0] + side.offsetX;
        int y = p[1] + side.offsetY;
        int z = p[2] + side.offsetZ;
        return y >= 0 && y < world.getHeight() && world.blockExists(x, y, z)
            && world.isSideSolid(x, y, z, side.getOpposite());
    }
}
