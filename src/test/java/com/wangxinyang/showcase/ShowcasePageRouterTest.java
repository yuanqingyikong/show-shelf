package com.wangxinyang.showcase;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.wangxinyang.showcase.extension.ShowcaseSettings;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.web.reactive.function.server.HandlerStrategies;
import org.springframework.web.reactive.result.view.AbstractView;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;
import run.halo.app.core.extension.Theme;
import run.halo.app.extension.ConfigMap;
import run.halo.app.extension.ReactiveExtensionClient;
import run.halo.app.infra.SystemSetting;
import run.halo.app.theme.TemplateNameResolver;

class ShowcasePageRouterTest {
    @Test
    void sendsSavedColorInTheInitialPageAndItemViews() {
        var settings = new ShowcaseSettings();
        settings.getSpec().setThemeColor(" 2a7 ");
        settings.getSpec().setPageTitle("我的收藏册");
        var browser = pageClient(Mono.just(settings), false, null);

        for (var path : new String[]{"/movie", "/movie/test-item"}) {
            browser.get().uri(path).exchange()
                .expectStatus().isOk()
                .expectHeader().valueEquals("Cache-Control", "no-cache")
                .expectBody(String.class).isEqualTo("#22AA77|我的收藏册|"
                    + ShowcaseSettings.defaults().getSubtitle() + "|false");
        }
    }

    @Test
    void usesTheDefaultColorWhenSettingsHaveNotBeenCreated() {
        pageClient(Mono.empty(), false, null).get().uri("/movie").exchange()
            .expectStatus().isOk()
            .expectBody(String.class).isEqualTo(ShowcaseSettings.DEFAULT_THEME_COLOR + "|"
                + ShowcaseSettings.defaults().getPageTitle() + "|" + ShowcaseSettings.defaults().getSubtitle() + "|false");
    }

    @Test
    void usesTheActiveSakuraColorAndHonorsAnEmptySubtitle() {
        var settings = new ShowcaseSettings();
        settings.getSpec().setThemeColor("#A83279");
        settings.getSpec().setPageTitle("已保存的标题");
        settings.getSpec().setSubtitle("");
        pageClient(Mono.just(settings), true, null).get().uri("/movie").exchange()
            .expectStatus().isOk()
            .expectBody(String.class).isEqualTo("#247A90|已保存的标题||true");
    }

    @Test
    void honorsTheDisabledWenKaiSettingInInitialHtml() {
        var settings = new ShowcaseSettings();
        settings.getSpec().setPageTitle("收藏");
        settings.getSpec().setSubtitle("");
        pageClient(Mono.just(settings), true, false).get().uri("/movie").exchange()
            .expectStatus().isOk()
            .expectBody(String.class).isEqualTo("#247A90|收藏||false");
    }

    private WebTestClient pageClient(Mono<ShowcaseSettings> settings, boolean sakuraActive, Boolean wenKai) {
        var templates = mock(TemplateNameResolver.class);
        when(templates.resolveTemplateNameOrDefault(any(), eq("movie"))).thenReturn(Mono.just("movie"));
        var client = mock(ReactiveExtensionClient.class);
        when(client.fetch(ShowcaseSettings.class, ShowcaseSettings.RESOURCE_NAME)).thenReturn(settings);
        var system = new ConfigMap();
        system.setData(Map.of("theme", sakuraActive
            ? "{\"active\":\"theme-xhalo-sakura\"}" : "{\"active\":\"theme-earth\"}"));
        when(client.fetch(ConfigMap.class, SystemSetting.SYSTEM_CONFIG)).thenReturn(Mono.just(system));
        if (sakuraActive) {
            var theme = new Theme();
            theme.setSpec(new Theme.ThemeSpec());
            theme.getSpec().setConfigMapName("sakura-test-config");
            when(client.fetch(Theme.class, "theme-xhalo-sakura")).thenReturn(Mono.just(theme));
            var config = new ConfigMap();
            var general = "{\"theme_skin\":\"#247A90\"}";
            config.setData(wenKai == null ? Map.of("general", general) : Map.of(
                "general", general, "xhalo_blog", "{\"wenkai\":" + wenKai + "}"));
            when(client.fetch(ConfigMap.class, "sakura-test-config")).thenReturn(Mono.just(config));
        }
        var router = new ShowcasePageRouter(templates, client).moviePageRouter();
        var strategies = HandlerStrategies.builder()
            .viewResolver((name, locale) -> Mono.just(new AbstractView() {
                @Override
                protected Mono<Void> renderInternal(Map<String, Object> model, MediaType contentType,
                    ServerWebExchange exchange) {
                    var body = model.get("showcaseThemeColor") + "|" + model.get("showcasePageTitle")
                        + "|" + model.get("showcaseSubtitle") + "|" + model.get("showcaseWenKai");
                    return exchange.getResponse().writeWith(Mono.fromSupplier(
                        () -> exchange.getResponse().bufferFactory()
                            .wrap(body.getBytes(StandardCharsets.UTF_8))));
                }
            }))
            .build();
        return WebTestClient.bindToRouterFunction(router).handlerStrategies(strategies).build();
    }
}
