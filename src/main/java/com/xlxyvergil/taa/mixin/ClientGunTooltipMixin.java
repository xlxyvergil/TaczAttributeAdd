package com.xlxyvergil.taa.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.tacz.guns.client.tooltip.ClientGunTooltip;
import com.tacz.guns.resource.pojo.data.gun.GunData;
import com.tacz.guns.resource.index.CommonGunIndex;
import com.xlxyvergil.taa.context.ShooterContext;
import com.xlxyvergil.taa.util.EntityAttributeHelper;
import com.xlxyvergil.taa.util.PropertyCalculator;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/**
 * 枪械 tooltip 展示修正。
 * <p>
 * 容量读取直接改调用点：用显式 gun 栈 + 本地玩家取统一有效容量，不在 getText 首尾压栈，
 * 也不依赖全局 getter 拦截的优先级。当前弹药数仍由 TaCZ 管理，并在其上叠加膛内弹。
 */
@Mixin(value = ClientGunTooltip.class, remap = false)
@OnlyIn(Dist.CLIENT)
public class ClientGunTooltipMixin {

    /**
     * 包裹 tooltip 里的容量 getter 调用：显式提供本地玩家作用域后只调用 original 一次，
     * 原生取值点应用 TAA 属性，外部修饰也只执行一次（不再先跑一次原 getter 再重算）。
     */
    @WrapOperation(
            method = "getText",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/tacz/guns/util/AttachmentDataUtils;getAmmoCountWithAttachment(Lnet/minecraft/world/item/ItemStack;Lcom/tacz/guns/resource/pojo/data/gun/GunData;)I"
            ),
            remap = false
    )
    private int taa$tooltipCapacity(ItemStack gunItem, GunData gunData, Operation<Integer> original) {
        try (ShooterContext.Scope ignored = ShooterContext.open(Minecraft.getInstance().player)) {
            return original.call(gunItem, gunData);
        }
    }

    /**
     * 枪械伤害显示：读取玩家基于枪械类型的伤害加成（通用/特定，按配置合并）与弹头数加成，
     * 重算 tooltip 中的伤害值，使 tooltip 与面板（PropertyCalculator.calculateDamage）保持一致。
     */
    @ModifyExpressionValue(
            method = "getText",
            at = @At(value = "INVOKE", target = "Lcom/tacz/guns/util/AttachmentDataUtils;getDamageWithAttachment(Lnet/minecraft/world/item/ItemStack;Lcom/tacz/guns/resource/pojo/data/gun/GunData;)D"),
            require = 0
    )
    private double modifyGunDamageDisplay(double original) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return original;
        }

        // 根据枪械类型从玩家身上读取伤害加成（通用 + 特定，按配置合并）与弹头数加成
        String type = gunIndex != null ? gunIndex.getType() : null;
        EntityAttributeHelper helper = new EntityAttributeHelper(mc.player, type);
        // 弹头数倍率与面板 / 实际伤害同口径：不低于「1 颗弹头」对应的倍率 1/基础弹头数
        int baseBulletCount = 1;
        if (gunIndex != null && gunIndex.getGunData() != null && gunIndex.getGunData().getBulletData() != null) {
            baseBulletCount = Math.max(gunIndex.getGunData().getBulletData().getBulletAmount(), 1);
        }
        double multiplier = helper.getGunDamageBonus()
                * PropertyCalculator.getBulletCountDamageFactor(helper.getBulletCount(), baseBulletCount);

        if (multiplier == 1.0D) {
            return original;
        }
        return original * multiplier;
    }

    @Shadow
    @Final
    private CommonGunIndex gunIndex;
}
