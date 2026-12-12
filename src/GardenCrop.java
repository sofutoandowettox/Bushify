package bushify;

import net.minecraft.world.level.block.*;
import net.minecraft.world.level.ItemLike;

final class GardenCrop extends CropBlock {
    GardenCrop() {
        super(Properties.ofFullCopy(Blocks.WHEAT));
    }
    @Override protected ItemLike getBaseSeedId() { return asItem(); }
}
