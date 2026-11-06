package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;
import net.minecraft.block.Block;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;
import club.heiqi.qz_architect.core.capture.CaptureRequest;
public final class GtnhCaptureRelations {
    private GtnhCaptureRelations() {}
    public static club.heiqi.qz_architect.core.content.SemanticValue garageRelations(Chunk chunk, Block block, int metadata,
        int x, int y, int z, CaptureRequest request) {
        java.util.Map<String, club.heiqi.qz_architect.core.content.SemanticValue> fields = new java.util.TreeMap<>();
        boolean complete = true;
        long lx = x - (long) request.minX, ly = y - (long) request.minY, lz = z - (long) request.minZ;
        for (int direction : new int[] { -1, 1 }) {
            int adjacent = y + direction;
            ExtendedBlockStorage[] sections = chunk.getBlockStorageArray();
            ExtendedBlockStorage section = adjacent >= 0 && (adjacent >> 4) < sections.length ? sections[adjacent >> 4]
                : null;
            if (section == null || section.getBlockByExtId(x & 15, adjacent & 15, z & 15) != block
                || (section.getExtBlockMetadata(x & 15, adjacent & 15, z & 15) & 3) != (metadata & 3)) continue;
            if (adjacent < request.minY || adjacent > request.maxY) {
                complete = false;
                continue;
            }
            fields.put(
                direction < 0 ? "below" : "above",
                club.heiqi.qz_architect.core.content.SemanticValue.properties(
                    club.heiqi.qz_architect.core.content.SemanticValue
                        .property("x", club.heiqi.qz_architect.core.content.SemanticValue.longValue(lx)),
                    club.heiqi.qz_architect.core.content.SemanticValue
                        .property("y", club.heiqi.qz_architect.core.content.SemanticValue.longValue(ly + direction)),
                    club.heiqi.qz_architect.core.content.SemanticValue
                        .property("z", club.heiqi.qz_architect.core.content.SemanticValue.longValue(lz))));
        }
        fields.put("complete", club.heiqi.qz_architect.core.content.SemanticValue.bool(complete));
        return club.heiqi.qz_architect.core.content.SemanticValue.properties(
            club.heiqi.qz_architect.core.content.SemanticValue
                .property("garage", club.heiqi.qz_architect.core.content.SemanticFields.value(fields)));
    }

}
