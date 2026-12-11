package com.wangxinyang.showcase.extension;

import java.util.Locale;
import lombok.Data;
import lombok.EqualsAndHashCode;
import run.halo.app.extension.AbstractExtension;
import run.halo.app.extension.GVK;

@Data
@EqualsAndHashCode(callSuper = true)
@GVK(group = "showcase.halo.run", version = "v1alpha1", kind = "ShowcaseSettings",
    plural = "showcasesettings", singular = "showcasesetting")
public class ShowcaseSettings extends AbstractExtension {
    public static final String RESOURCE_NAME = "showcase-settings";
    public static final String DEFAULT_THEME_COLOR = "#E96F9D";
    public static final String DEFAULT_TWIKOO_JS_URL = "https://cdn.staticfile.net/twikoo/1.6.40/twikoo.all.min.js";

    private SettingsSpec spec = defaults();

    public static SettingsSpec normalizePageText(SettingsSpec spec) {
        var defaults = defaults();
        spec.setPageTitle(normalizeText(spec.getPageTitle(), 80, defaults.getPageTitle(), true));
        spec.setSubtitle(normalizeText(spec.getSubtitle(), 180, defaults.getSubtitle(), false));
        spec.setOwnerText(normalizeText(spec.getOwnerText(), 180, defaults.getOwnerText(), false));
        spec.setSignatureText(normalizeText(spec.getSignatureText(), 240, defaults.getSignatureText(), false));
        return spec;
    }

    public static String normalizeSiteName(String value) {
        return normalizeText(value, 120, "我的博客", true);
    }

    private static String normalizeText(String value, int maxLength, String fallback, boolean required) {
        if (value == null) return fallback;
        var text = value.trim();
        if (required && text.isEmpty()) return fallback;
        return text.substring(0, Math.min(text.length(), maxLength));
    }

    public static String normalizeThemeColor(String value) {
        var text = value == null ? "" : value.trim();
        var color = text.substring(0, Math.min(text.length(), 7)).toUpperCase(Locale.ROOT);
        if (!color.startsWith("#")) color = "#" + color;
        if (color.matches("#[0-9A-F]{3}")) {
            color = "#" + color.charAt(1) + color.charAt(1)
                + color.charAt(2) + color.charAt(2)
                + color.charAt(3) + color.charAt(3);
        }
        return color.matches("#[0-9A-F]{6}")
            ? color : DEFAULT_THEME_COLOR;
    }

    public static SettingsSpec defaults() {
        var spec = new SettingsSpec();
        spec.setPageTitle("我的动漫展示架");
        spec.setSubtitle("把喜欢的故事，珍藏在一片樱花色里");
        spec.setOwnerText("一格一格，都是看过世界的痕迹");
        spec.setThemeColor(DEFAULT_THEME_COLOR);
        spec.setEffectEnabled(true);
        spec.setEffectType("sakura");
        spec.setCommentEnabled(true);
        spec.setDetailCommentEnabled(true);
        spec.setCommentType("halo");
        spec.setTwikooEnvId("");
        spec.setTwikooJsUrl(DEFAULT_TWIKOO_JS_URL);
        spec.setCommentAnonymousEmail(false);
        spec.setSteamEnabled(false);
        spec.setHeroGifEnabled(true);
        spec.setHeroGifUrl("/plugins/showcase/assets/static/gif.gif");
        spec.setVisitorStatsEnabled(false);
        spec.setHeroBackgroundEnabled(false);
        spec.setHeroBackgroundType("image");
        spec.setHeroBackgroundUrl("");
        spec.setHeroBackgroundOpacity(28);
        spec.setHeroBackgroundSaturation(100);
        spec.setContentBackgroundEnabled(false);
        spec.setContentBackgroundType("image");
        spec.setContentBackgroundUrl("");
        spec.setContentBackgroundOpacity(18);
        spec.setContentBackgroundSaturation(100);
        spec.setSignatureEnabled(true);
        spec.setSignatureText("Keep discovering beautiful stories");
        spec.setDefaultItemPosition("end");
        spec.setTmdbApiKey("");
        return spec;
    }

    @Data
    public static class SettingsSpec {
        private String pageTitle;
        private String subtitle;
        private String ownerText;
        private String themeColor;
        private Boolean effectEnabled;
        private String effectType;
        private Boolean commentEnabled;
        private Boolean detailCommentEnabled;
        private String commentType;
        private String twikooEnvId;
        private String twikooJsUrl;
        private Boolean commentAnonymousEmail;
        private Boolean steamEnabled;
        private Boolean heroGifEnabled;
        private String heroGifUrl;
        private Boolean visitorStatsEnabled;
        private Boolean heroBackgroundEnabled;
        private String heroBackgroundType;
        private String heroBackgroundUrl;
        private Integer heroBackgroundOpacity;
        private Integer heroBackgroundSaturation;
        private Boolean contentBackgroundEnabled;
        private String contentBackgroundType;
        private String contentBackgroundUrl;
        private Integer contentBackgroundOpacity;
        private Integer contentBackgroundSaturation;
        private Boolean signatureEnabled;
        private String signatureText;
        private String defaultItemPosition;
        private String tmdbApiKey;
    }
}
