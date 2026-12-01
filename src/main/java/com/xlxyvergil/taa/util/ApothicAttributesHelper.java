package com.xlxyvergil.taa.util;

import com.xlxyvergil.taa.config.AttributeConfig;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;

/**
 * 读暴击率/暴击伤害两行要显示的属性。
 * 配置项非空就按配置项来；配置项空的话先找 fusedcritical，没有再用 apothic_attributes。
 */
public final class ApothicAttributesHelper {

    private static final ResourceLocation FUSEDCRIT_CRIT_CHANCE =
            ResourceLocation.tryParse("fusedcritical:crit_chance");
    private static final ResourceLocation FUSEDCRIT_CRIT_DAMAGE =
            ResourceLocation.tryParse("fusedcritical:crit_damage");

    /** 没装 fusedcritical 时用的兜底属性 */
    private static final ResourceLocation[] FALLBACK_CRIT_CHANCE = {
            ResourceLocation.tryParse("apothic_attributes:crit_chance")
    };
    private static final ResourceLocation[] FALLBACK_CRIT_DAMAGE = {
            ResourceLocation.tryParse("apothic_attributes:crit_damage")
    };

    private ApothicAttributesHelper() {}

    /** 暴击行的显示数据 */
    public static class CritAttributeData {
        /** 属性默认值 */
        public final double baseValue;
        /** 实体当前生效值 */
        public final double modifiedValue;
        /** 当前值 - 默认值 */
        public final double difference;
        /** true 表示属性按小数存（0.5 即 50%），输出前要乘 100 */
        public final boolean isDecimalFormat;

        public CritAttributeData(double baseValue, double modifiedValue, double difference, boolean isDecimalFormat) {
            this.baseValue = baseValue;
            this.modifiedValue = modifiedValue;
            this.difference = difference;
            this.isDecimalFormat = isDecimalFormat;
        }

        public String formatValue(double value) {
            return String.format("%.2f%%", isDecimalFormat ? value * 100 : value);
        }
    }

    public static CritAttributeData getCritChanceData(LivingEntity living) {
        if (living == null) {
            return null;
        }
        return getAttributeData(living,
                resolve(AttributeConfig.getCritChanceAttribute(), FUSEDCRIT_CRIT_CHANCE, FALLBACK_CRIT_CHANCE));
    }

    public static CritAttributeData getCritDamageData(LivingEntity living) {
        if (living == null) {
            return null;
        }
        return getAttributeData(living,
                resolve(AttributeConfig.getCritDamageAttribute(), FUSEDCRIT_CRIT_DAMAGE, FALLBACK_CRIT_DAMAGE));
    }

    /**
     * 配置项非空就只用配置项，查不到返回 null（不回退）；
     * 配置项空的话 fusedcritical 优先，再按 fallbackIds 顺序找。
     */
    private static Attribute resolve(String configuredId, ResourceLocation fusedId, ResourceLocation[] fallbackIds) {
        String id = configuredId == null ? "" : configuredId.trim();
        if (!id.isEmpty()) {
            return lookup(id);
        }
        Attribute fused = lookup(fusedId);
        if (fused != null) {
            return fused;
        }
        for (ResourceLocation fallbackId : fallbackIds) {
            Attribute fallback = lookup(fallbackId);
            if (fallback != null) {
                return fallback;
            }
        }
        return null;
    }

    private static Attribute lookup(ResourceLocation id) {
        return id == null ? null : BuiltInRegistries.ATTRIBUTE.get(id);
    }

    private static Attribute lookup(String id) {
        if (id == null || id.isBlank()) {
            return null;
        }
        ResourceLocation parsed = ResourceLocation.tryParse(id.trim());
        return parsed == null ? null : lookup(parsed);
    }

    private static CritAttributeData getAttributeData(LivingEntity living, Attribute attribute) {
        if (attribute == null) {
            return null;
        }
        try {
            AttributeInstance instance = living.getAttribute(BuiltInRegistries.ATTRIBUTE.wrapAsHolder(attribute));
            if (instance == null) {
                return null;
            }
            double base = attribute.getDefaultValue();
            double current = instance.getValue();
            // 默认值小于 10 的按小数口径，比如 crit_damage 默认 1.5、crit_chance 默认 0.05
            return new CritAttributeData(base, current, current - base, base < 10.0D);
        } catch (Exception e) {
            return null;
        }
    }
}
