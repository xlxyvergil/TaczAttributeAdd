package com.xlxyvergil.taa.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.tacz.guns.api.item.gun.FireMode;
import com.tacz.guns.resource.pojo.data.gun.GunData;
import com.xlxyvergil.taa.context.PanelDrawScope;
import com.xlxyvergil.taa.context.ShooterContext;
import com.xlxyvergil.taa.util.AmmoCapacityHelper;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * getShootInterval 自带射击者，用它建立 try/finally 上下文，使内部读取热量的
 * lerpRPM 自动拿到玩家属性修正后的值。
 * <p>
 * getAmmoAmount 是面板弹匣行的主数字来源（枪包基础弹匣）：属性面板绘制期间只读取
 * {@link PanelDrawScope} 中预先算好的展示值；只有当 TaCZ 容量 getter 正在读取原生基础值时
 * （{@link AmmoCapacityHelper#isReadingRawBaseCapacity()}）才返回原始值，避免把展示值
 * 再次当作原生容量参与 TAA/外部修正。该 getter 不请求 GunsmithLib，避免与神化的
 * BOLT_ACTION 分类形成同步递归。
 */
@Mixin(value = GunData.class, remap = false)
public class GunDataContextMixin {

    @WrapMethod(method = "getShootInterval")
    private long taa$wrapGetShootInterval(LivingEntity shooter, FireMode fireMode, ItemStack gunStack,
                                          Operation<Long> original) {
        ShooterContext.pushShooter(shooter);
        try {
            return original.call(shooter, fireMode, gunStack);
        } finally {
            ShooterContext.popShooter();
        }
    }

    @ModifyReturnValue(method = "getAmmoAmount", at = @At("RETURN"))
    private int taa$panelDisplayAmmoAmount(int original) {
        if (AmmoCapacityHelper.isReadingRawBaseCapacity()) {
            return original;
        }
        Integer display = PanelDrawScope.getDisplayAmmo((GunData) (Object) this);
        return display != null ? display : original;
    }
}
