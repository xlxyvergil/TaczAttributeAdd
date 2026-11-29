package com.xlxyvergil.taa.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.tacz.guns.resource.pojo.data.gun.GunData;
import com.tacz.guns.util.AttachmentDataUtils;
import com.xlxyvergil.taa.context.PanelDrawScope;
import com.xlxyvergil.taa.context.ShooterContext;
import com.xlxyvergil.taa.util.AmmoCapacityHelper;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * 弹匣容量集中拦截（单一拦截点）：所有读取弹匣容量的地方统一走玩家属性计算。
 * 射击者两级兜底：线程上下文 ShooterContext（游戏内，含服务端换弹/射击逻辑）
 * → 面板观看者 PanelDrawScope（属性面板绘制）。
 * <p>
 * 本类在双端都会加载（TACZ 的枪械逻辑在服务端也走同一个类），所以这里不允许出现任何客户端类型
 * 或客户端调用：客户端本地玩家的兜底由客户端侧的 tooltip / HUD / 动画入口在各自 mixin 里
 * 压入 ShooterContext，公共拦截点只读上下文。
 * <p>
 * 注意：本方法是 getAmmoCountWithAttachment 的唯一拦截点，不要再叠加其它 mixin，避免重复计算。
 */
@Mixin(value = AttachmentDataUtils.class, remap = false, priority = 900)
public class AttachmentDataUtilsMixin {

    @ModifyReturnValue(method = "getAmmoCountWithAttachment", at = @At("RETURN"))
    private static int modifyAmmoCountWithAttachment(int original, ItemStack gunItem, GunData gunData) {
        LivingEntity shooter = ShooterContext.getShooter();
        if (shooter == null) {
            // 属性面板绘制期没有射击者上下文，用观看者保证面板显示的容量同样吃属性
            shooter = PanelDrawScope.getViewer();
        }
        return AmmoCapacityHelper.applyCapacity(original, gunItem, shooter);
    }
}
