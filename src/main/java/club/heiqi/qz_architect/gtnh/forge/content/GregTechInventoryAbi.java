package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import net.minecraft.item.ItemStack;

/** Minecraft库存方法的MCP开发名与SRG部署名共用原声明者和完整签名。 */
final class GregTechInventoryAbi {
    private GregTechInventoryAbi() {}
    static Method size(Class<?> type,String owner)throws ReflectiveOperationException,IOException {
        return owned(type,owner,"getSizeInventory","func_70302_i_",int.class);
    }
    static Method get(Class<?> type,String owner)throws ReflectiveOperationException,IOException {
        return owned(type,owner,"getStackInSlot","func_70301_a",ItemStack.class,int.class);
    }
    static Method set(Class<?> type,String owner)throws ReflectiveOperationException,IOException {
        return owned(type,owner,"setInventorySlotContents","func_70299_a",void.class,int.class,ItemStack.class);
    }
    private static Method owned(Class<?> type,String owner,String mcp,String srg,Class<?> result,Class<?>...arguments)
        throws ReflectiveOperationException,IOException {
        Method method;
        // 反射字符串不会被reobf改写；只在名称不存在时改查同方法的SRG名，不绕过错误owner。
        try { method=type.getMethod(mcp,arguments); }
        catch(NoSuchMethodException developmentNameUnavailable) { method=type.getMethod(srg,arguments); }
        if(!method.getDeclaringClass().getName().equals(owner)||method.getReturnType()!=result
            ||!Modifier.isPublic(method.getModifiers())||Modifier.isStatic(method.getModifiers()))
            throw new IOException("GT原版库存ABI声明不符："+mcp);
        return method;
    }
}
