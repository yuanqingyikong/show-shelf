package com.wangxinyang.showcase;

import com.wangxinyang.showcase.extension.ShowcaseSettings;
import java.util.Map;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.RouterFunctions;
import org.springframework.web.reactive.function.server.ServerRequest;
import org.springframework.web.reactive.function.server.ServerResponse;
import reactor.core.publisher.Mono;
import run.halo.app.extension.ConfigMap;
import run.halo.app.extension.ReactiveExtensionClient;
import run.halo.app.infra.SystemSetting;
import run.halo.app.theme.TemplateNameResolver;

@Configuration(proxyBeanMethods = false)
public class ShowcasePageRouter {

    private final TemplateNameResolver templateNameResolver;
    private final ReactiveExtensionClient client;

    public ShowcasePageRouter(TemplateNameResolver templateNameResolver, ReactiveExtensionClient client) {
        this.templateNameResolver = templateNameResolver;
        this.client = client;
    }

    @Bean
    @Order(Ordered.HIGHEST_PRECEDENCE + 100)
    RouterFunction<ServerResponse> moviePageRouter() {
        return RouterFunctions.route()
            .GET("/movie", this::renderMovie)
            .GET("/movie/", request -> ServerResponse.permanentRedirect(java.net.URI.create("/movie")).build())
            .GET("/movie/{item}", this::renderMovie)
            .build();
    }

    private Mono<ServerResponse> renderMovie(ServerRequest request) {
        var settings = client.fetch(ShowcaseSettings.class, ShowcaseSettings.RESOURCE_NAME)
            .mapNotNull(ShowcaseSettings::getSpec)
            .map(ShowcaseSettings::normalizePageText)
            .switchIfEmpty(Mono.fromSupplier(ShowcaseSettings::defaults));
        var system = client.fetch(ConfigMap.class, SystemSetting.SYSTEM_CONFIG)
            .mapNotNull(ConfigMap::getData)
            .defaultIfEmpty(Map.of());
        return Mono.zip(templateNameResolver.resolveTemplateNameOrDefault(request.exchange(), "movie"), settings, system)
            .flatMap(view -> {
                var spec = view.getT2();
                var systemConfig = view.getT3();
                var siteName = ShowcaseSettings.normalizeSiteName(
                    ShowcaseTheme.siteSettings(systemConfig).getTitle());
                var fallback = ShowcaseSettings.normalizeThemeColor(spec.getThemeColor());
                return ShowcaseTheme.resolve(client, systemConfig, fallback)
                    .flatMap(appearance -> ServerResponse.ok()
                        .contentType(MediaType.TEXT_HTML)
                        .cacheControl(CacheControl.noCache())
                        .render(view.getT1(), Map.of(
                            "showcaseThemeColor", appearance.color(),
                            "showcaseWenKai", appearance.wenKai(),
                            "showcaseSiteName", siteName,
                            "showcasePageTitle", spec.getPageTitle(),
                            "showcaseSubtitle", spec.getSubtitle(),
                            "showcaseOwnerText", spec.getOwnerText(),
                            "showcaseSignature", spec.getSignatureText())));
            });
    }
}
