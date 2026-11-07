package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.lang.reflect.Method;
import net.minecraft.item.ItemStack;

/** Minecraft库存方法的MCP开发名与SRG部署名共用原声明者和完整签名。 */
final class GregTechInventoryAbi {
    private GregTechInventoryAbi() {}
    static Method size(Class<?> type,String owner)throws ReflectiveOperationException,IOException {
        return mapped(type,"getSizeInventory","func_70302_i_",owner,int.class);
    }
    static Method get(Class<?> type,String owner)throws ReflectiveOperationException,IOException {
        return mapped(type,"getStackInSlot","func_70301_a",owner,ItemStack.class,int.class);
    }
    static Method set(Class<?> type,String owner)throws ReflectiveOperationException,IOException {
        return mapped(type,"setInventorySlotContents","func_70299_a",owner,void.class,int.class,ItemStack.class);
    }
}
