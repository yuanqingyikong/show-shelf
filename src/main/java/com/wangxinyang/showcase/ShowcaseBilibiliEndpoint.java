package com.wangxinyang.showcase;

import java.net.URI;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.reactive.ReactorClientHttpConnector;
import org.springframework.stereotype.Component;
import org.springframework.util.DigestUtils;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.RouterFunctions;
import org.springframework.web.reactive.function.server.ServerRequest;
import org.springframework.web.reactive.function.server.ServerResponse;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.util.HtmlUtils;
import reactor.core.publisher.Mono;
import reactor.netty.http.client.HttpClient;
import run.halo.app.core.extension.endpoint.CustomEndpoint;
import run.halo.app.extension.ConfigMap;
import run.halo.app.extension.GroupVersion;
import run.halo.app.extension.ReactiveExtensionClient;
import run.halo.app.infra.SystemSetting;

@Component
@RequiredArgsConstructor
class ShowcaseBilibiliEndpoint implements CustomEndpoint {
    private static final Set<String> PAGE_HOSTS =
        Set.of("www.bilibili.com", "bilibili.com", "m.bilibili.com");
    private static final Set<String> IMAGE_HOSTS =
        Set.of("i0.hdslb.com", "i1.hdslb.com", "i2.hdslb.com", "i3.hdslb.com");
    private static final Pattern BANGUMI_PATH = Pattern.compile(
        "(?:/[a-zA-Z]{2,3}(?:-[a-zA-Z]{2,8})?)?/bangumi/(?:media/md[0-9]+|play/(?:ss|ep)[0-9]+)/?");
    private static final Pattern SHORT_PATH = Pattern.compile("/[a-zA-Z0-9_-]{1,80}/?");
    private static final Pattern POSTER_PATH = Pattern.compile(
        "/bfs/(?:bangumi|archive)/[a-zA-Z0-9_/-]+\\.(jpe?g|png|webp|avif)");
    private static final Pattern META = Pattern.compile(
        "<meta\\b(?:[^>\"']|\"[^\"]*\"|'[^']*')*>", Pattern.CASE_INSENSITIVE);
    private static final Pattern ATTRIBUTE = Pattern.compile(
        "([\\w:-]+)\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)')");
    private static final Duration TIMEOUT = Duration.ofSeconds(12);

    private final ReactiveExtensionClient client;
    private final WebClient web = WebClient.builder()
        .clientConnector(new ReactorClientHttpConnector(HttpClient.create().compress(true)
            .responseTimeout(TIMEOUT)))
        .codecs(config -> config.defaultCodecs().maxInMemorySize(1024 * 1024))
        .defaultHeader("Accept-Language", "zh-CN,zh;q=0.9")
        .defaultHeader("User-Agent", "Halo-Showcase/1.0")
        .build();

    @Override
    public RouterFunction<ServerResponse> endpoint() {
        // This subpath uses the existing Showcase item management permission.
        return RouterFunctions.route().POST("/items/import-bilibili", this::importBilibili).build();
    }

    @Override
    public GroupVersion groupVersion() {
        return GroupVersion.parseAPIVersion("api.showcase.halo.run/v1alpha1");
    }

    private Mono<ServerResponse> importBilibili(ServerRequest request) {
        return request.bodyToMono(ImportRequest.class)
            .switchIfEmpty(Mono.error(badLink()))
            .flatMap(body -> Mono.justOrEmpty(pageUri(body.url()))
                .switchIfEmpty(Mono.error(badLink())))
            .flatMap(url -> fetchPage(url, 0).timeout(TIMEOUT)
                .onErrorMap(error -> !(error instanceof ResponseStatusException),
                    error -> upstreamError()))
            .map(ShowcaseBilibiliEndpoint::parseMetadata)
            .flatMap(metadata -> consoleStorage(SystemSetting.SYSTEM_CONFIG)
                .switchIfEmpty(consoleStorage(SystemSetting.SYSTEM_CONFIG_DEFAULT))
                .map(storage -> new ImportResult(metadata.title(), metadata.description(),
                    metadata.cover(), storage.policyName(), storage.groupName()))
                .defaultIfEmpty(new ImportResult(metadata.title(), metadata.description(),
                    metadata.cover(), null, null)))
            .flatMap(result -> ServerResponse.ok().contentType(MediaType.APPLICATION_JSON)
                .bodyValue(result));
    }

    private Mono<SystemSetting.Attachment.UploadOptions> consoleStorage(String configName) {
        return client.fetch(ConfigMap.class, configName)
            .mapNotNull(ConfigMap::getData)
            .mapNotNull(data -> SystemSetting.get(data, SystemSetting.Attachment.GROUP,
                SystemSetting.Attachment.class))
            .mapNotNull(SystemSetting.Attachment::console)
            .filter(options -> options.policyName() != null && !options.policyName().isBlank());
    }

    private Mono<String> fetchPage(URI url, int hops) {
        return web.get().uri(url).accept(MediaType.TEXT_HTML).exchangeToMono(response -> {
            if (response.statusCode().is3xxRedirection()) {
                var redirect = response.headers().asHttpHeaders().getLocation();
                var next = redirect == null ? null : pageUri(url.resolve(redirect).toString());
                if (next == null || hops >= 4) {
                    return response.releaseBody().then(Mono.error(badLink()));
                }
                return response.releaseBody().then(fetchPage(next, hops + 1));
            }
            if (!response.statusCode().is2xxSuccessful()) {
                return response.releaseBody().then(Mono.error(upstreamError()));
            }
            return response.bodyToMono(String.class).switchIfEmpty(Mono.error(upstreamError()));
        });
    }

    static URI pageUri(String value) {
        if (value == null || value.length() > 2000) return null;
        try {
            var url = URI.create(value.strip());
            if (!isWebUrl(url)) return null;
            var host = url.getHost().toLowerCase(java.util.Locale.ROOT);
            var path = url.getRawPath();
            if (host.equals("b23.tv") && SHORT_PATH.matcher(path).matches()) {
                return URI.create("https://b23.tv" + path);
            }
            if (PAGE_HOSTS.contains(host) && BANGUMI_PATH.matcher(path).matches()) {
                return URI.create("https://www.bilibili.com" + path);
            }
        } catch (IllegalArgumentException ignored) {
            // Invalid input does not trigger any outbound request.
        }
        return null;
    }

    private static boolean isWebUrl(URI url) {
        return url.getHost() != null && url.getRawUserInfo() == null && url.getPort() == -1
            && ("https".equalsIgnoreCase(url.getScheme()) || "http".equalsIgnoreCase(url.getScheme()));
    }

    static Metadata parseMetadata(String html) {
        var values = new HashMap<String, String>();
        var meta = META.matcher(html);
        while (meta.find()) {
            var attributes = new HashMap<String, String>();
            var attribute = ATTRIBUTE.matcher(meta.group());
            while (attribute.find()) {
                attributes.put(attribute.group(1).toLowerCase(java.util.Locale.ROOT),
                    attribute.group(2) != null ? attribute.group(2) : attribute.group(3));
            }
            var key = attributes.getOrDefault("property", attributes.get("name"));
            if (key != null && attributes.containsKey("content")) {
                values.putIfAbsent(key.toLowerCase(java.util.Locale.ROOT),
                    HtmlUtils.htmlUnescape(attributes.get("content")).strip());
            }
        }
        var title = values.getOrDefault("og:title", "");
        if (title.isBlank()) throw upstreamError();
        var description = values.getOrDefault("og:description", "");
        if (description.isBlank()) description = values.getOrDefault("description", "");
        return new Metadata(limit(title, 120), limit(description, 3000),
            poster(values.get("og:image")));
    }

    private static Cover poster(String value) {
        if (value == null) return null;
        try {
            var url = URI.create(value.startsWith("//") ? "https:" + value : value);
            if (!isWebUrl(url) || !IMAGE_HOSTS.contains(url.getHost())) return null;
            var match = POSTER_PATH.matcher(url.getRawPath());
            if (!match.matches()) return null;
            var normalized = "https://" + url.getHost() + url.getRawPath();
            var fingerprint = DigestUtils.md5DigestAsHex(normalized.getBytes(
                java.nio.charset.StandardCharsets.UTF_8));
            return new Cover(normalized, "bilibili-poster-" + fingerprint + "." + match.group(1));
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    private static String limit(String text, int max) {
        if (text.length() <= max) return text;
        return text.substring(0, Character.isHighSurrogate(text.charAt(max - 1)) ? max - 1 : max);
    }

    private static ResponseStatusException badLink() {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, "请粘贴 B 站番剧详情、剧集或番剧分享链接");
    }

    private static ResponseStatusException upstreamError() {
        return new ResponseStatusException(HttpStatus.BAD_GATEWAY, "暂时读不到 B 站番剧资料，可继续手填");
    }

    record ImportRequest(String url) {}
    record Cover(String url, String filename) {}
    record Metadata(String title, String description, Cover cover) {}
    record ImportResult(String title, String description, Cover cover, String policyName, String groupName) {}
}
