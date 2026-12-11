package com.wangxinyang.showcase;

import com.wangxinyang.showcase.extension.ShowcaseSettings;
import java.util.Map;
import reactor.core.publisher.Mono;
import run.halo.app.core.extension.Theme;
import run.halo.app.extension.ConfigMap;
import run.halo.app.extension.ReactiveExtensionClient;
import run.halo.app.infra.SystemSetting;

final class ShowcaseTheme {
    private static final String XHALO_SAKURA = "theme-xhalo-sakura";
    private static final String SAKURA_DEFAULT = "#FE9600";

    private ShowcaseTheme() {
    }

    record Appearance(String color, boolean wenKai) {
    }

    static Mono<Appearance> resolve(ReactiveExtensionClient client, Map<String, String> system, String fallback) {
        var activeTheme = SystemSetting.get(system, SystemSetting.Theme.GROUP, SystemSetting.Theme.class);
        if (activeTheme == null || !XHALO_SAKURA.equals(activeTheme.getActive())) {
            return Mono.just(new Appearance(fallback, false));
        }
        return client.fetch(Theme.class, XHALO_SAKURA)
            .mapNotNull(Theme::getSpec)
            .mapNotNull(Theme.ThemeSpec::getConfigMapName)
            .filter(name -> !name.isBlank())
            .flatMap(name -> client.fetch(ConfigMap.class, name))
            .mapNotNull(ConfigMap::getData)
            .map(data -> new Appearance(readSakuraColor(data), readWenKai(data)))
            .defaultIfEmpty(new Appearance(SAKURA_DEFAULT, true))
            .onErrorReturn(new Appearance(SAKURA_DEFAULT, true));
    }

    private static String readSakuraColor(Map<String, String> data) {
        var general = SystemSetting.get(data, "general", Map.class);
        if (general != null && general.get("theme_skin") instanceof String color
            && color.trim().matches("(?i)#?(?:[0-9a-f]{3}|[0-9a-f]{6})")) {
            return ShowcaseSettings.normalizeThemeColor(color);
        }
        return SAKURA_DEFAULT;
    }

    private static boolean readWenKai(Map<String, String> data) {
        var blog = SystemSetting.get(data, "xhalo_blog", Map.class);
        return blog == null || !Boolean.FALSE.equals(blog.get("wenkai"));
    }

    static SystemSetting.Basic siteSettings(Map<String, String> system) {
        var site = SystemSetting.get(system, SystemSetting.Basic.GROUP, SystemSetting.Basic.class);
        return site == null ? new SystemSetting.Basic() : site;
    }
}
