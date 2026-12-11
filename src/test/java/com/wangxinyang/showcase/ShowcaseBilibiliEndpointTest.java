package com.wangxinyang.showcase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.reactive.server.WebTestClient;
import run.halo.app.extension.ReactiveExtensionClient;

class ShowcaseBilibiliEndpointTest {
    @Test
    void acceptsPublicBangumiPagesAndCleanShortLinks() {
        assertEquals("https://www.bilibili.com/bangumi/media/md21087073",
            ShowcaseBilibiliEndpoint.pageUri(
                "https://www.bilibili.com/bangumi/media/md21087073?share_source=copy").toString());
        assertEquals("https://www.bilibili.com/zh-Hans/bangumi/play/ep779775",
            ShowcaseBilibiliEndpoint.pageUri(
                "https://www.bilibili.com/zh-Hans/bangumi/play/ep779775").toString());
        assertEquals("https://b23.tv/example", ShowcaseBilibiliEndpoint.pageUri(
            "https://b23.tv/example").toString());
        assertNull(ShowcaseBilibiliEndpoint.pageUri("https://www.bilibili.com/video/BV1example"));
    }

    @Test
    void doesNotFetchAnUnrelatedHost() {
        WebTestClient.bindToRouterFunction(
            new ShowcaseBilibiliEndpoint(mock(ReactiveExtensionClient.class)).endpoint()).build()
            .post().uri("/items/import-bilibili")
            .bodyValue(java.util.Map.of("url", "https://unrelated.example/bangumi/play/ep1"))
            .exchange().expectStatus().isBadRequest();
    }

    @Test
    void readsPublicMetadataInAnyAttributeOrderAndKeepsADeterministicCoverName() {
        var metadata = ShowcaseBilibiliEndpoint.parseMetadata("""
            <meta content="作品 &amp; 片名" property="og:title">
            <meta name='description' content='跨行
            简介 &quot;示例&quot;'>
            <meta property="og:image" content="//i0.hdslb.com/bfs/bangumi/image/abcdef.png?trace=ignored">
            <meta name="rating" content="9.8">
            """);
        assertEquals("作品 & 片名", metadata.title());
        assertEquals("跨行\n简介 \"示例\"", metadata.description());
        assertEquals("https://i0.hdslb.com/bfs/bangumi/image/abcdef.png", metadata.cover().url());
        assertEquals(ShowcaseBilibiliEndpoint.parseMetadata("""
                <meta property="og:title" content="作品">
                <meta property="og:image" content="https://i0.hdslb.com/bfs/bangumi/image/abcdef.png">
                """).cover().filename(), metadata.cover().filename());
    }

    @Test
    void keepsTitleAndDescriptionWhenNoUsablePosterIsPublished() {
        var metadata = ShowcaseBilibiliEndpoint.parseMetadata("""
            <meta property="og:title" content="作品">
            <meta property="og:description" content="简介">
            <meta property="og:image" content="https://images.example.org/archive/poster.png">
            """);
        assertEquals("作品", metadata.title());
        assertEquals("简介", metadata.description());
        assertNull(metadata.cover());
    }
}
