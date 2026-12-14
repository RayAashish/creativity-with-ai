package com.raysi.afflux.extractor.impl;

import android.net.Uri;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.raysi.afflux.R;
import com.raysi.afflux.extractor.PlatformExtractor;
import com.raysi.afflux.extractor.model.ExtractionResult;
import com.raysi.afflux.extractor.model.MediaType;
import com.raysi.afflux.extractor.model.MediaVariant;
import com.raysi.afflux.extractor.util.MediaMimeUtil;
import com.raysi.afflux.extractor.util.OpenGraphParser;
import com.raysi.afflux.extractor.util.PayloadUnescaper;
import com.raysi.afflux.extractor.util.UrlNormalizer;
import com.raysi.afflux.network.NetworkModule;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import okhttp3.FormBody;
import okhttp3.HttpUrl;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

/**
 * Extracts public Instagram Reels, Video posts, Carousels, and Photos without authentication
 * via Instagram's public logged-out GraphQL endpoint, SSR embed payload, and OpenGraph fallback.
 */
public final class InstagramExtractor implements PlatformExtractor {

    public static final String PLATFORM_ID = "instagram";
    private static final String SHORTCODE_ALPHABET =
            "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_";

    private static final Pattern SHORTCODE_PATTERN = Pattern.compile(
            "/(?:reel|reels|p|tv)/([A-Za-z0-9_-]+)"
    );
    private static final Pattern LSD_PATTERN = Pattern.compile(
            "\"LSD\",\\[\\],\\{\"token\":\"([^\"]+)\"\\}"
    );
    private static final Pattern VIDEO_URL_JSON = Pattern.compile(
            "\"video_url\"\\s*:\\s*\"([^\"]+)\""
    );
    private static final Pattern DISPLAY_URL_JSON = Pattern.compile(
            "\"display_url\"\\s*:\\s*\"([^\"]+)\""
    );
    private static final Pattern AUDIO_URL_JSON = Pattern.compile(
            "\"(?:audio_url|progressive_download_url)\"\\s*:\\s*\"([^\"]+)\""
    );
    private static final Pattern EMBED_IMAGE_PATTERN = Pattern.compile(
            "<img\\b[^>]*class\\s*=\\s*[\"'][^\"']*EmbeddedMediaImage[^\"']*[\"'][^>]*src\\s*=\\s*[\"']([^\"']+)[\"']",
            Pattern.CASE_INSENSITIVE
    );

    @NonNull
    @Override
    public String getPlatformId() {
        return PLATFORM_ID;
    }

    @NonNull
    @Override
    public String getDisplayName() {
        return "Instagram";
    }

    @Override
    public int getBadgeIconRes() {
        return R.drawable.ic_platform_instagram;
    }

    @Override
    public boolean canHandle(@NonNull Uri canonicalUri) {
        String host = canonicalUri.getHost();
        if (host == null) {
            return false;
        }
        return UrlNormalizer.hostMatches(host, "instagram.com")
                || UrlNormalizer.hostMatches(host, "instagr.am");
    }

    @NonNull
    @Override
    public ExtractionResult extract(@NonNull String canonicalUrl, @NonNull OkHttpClient client) throws IOException {
        HttpUrl parsed = HttpUrl.parse(canonicalUrl);
        String shortcode = extractShortcode(canonicalUrl);

        if (parsed != null && shortcode != null && UrlNormalizer.hostMatches(parsed.host(), "instagram.com")) {
            // 1. Primary: Public logged-out GraphQL query (works for Reels, Video posts, Carousels, and Photos)
            ExtractionResult gqlResult = fetchViaLoggedOutGraphQl(shortcode, canonicalUrl, client);
            if (gqlResult instanceof ExtractionResult.Success) {
                return gqlResult;
            }

            // 2. Fallback: SSR embed endpoint with lightweight User-Agent so Meta returns gql_data HTML
            String embedUrl = "https://www.instagram.com/p/" + shortcode + "/embed/captioned/";
            ExtractionResult embedResult = fetchAndParseWithAgent(embedUrl, canonicalUrl, "curl/8.4.0", client);
            if (embedResult instanceof ExtractionResult.Success) {
                return embedResult;
            }
        }

        // 3. Final fallback: Canonical page public HTML / crawler OpenGraph
        return fetchAndParseWithAgent(
                canonicalUrl,
                canonicalUrl,
                "facebookexternalhit/1.1 (+http://www.facebook.com/externalhit_uatext.php)",
                client
        );
    }

    private ExtractionResult fetchViaLoggedOutGraphQl(
            String shortcode,
            String canonicalUrl,
            OkHttpClient client
    ) {
        try {
            String postPageUrl = "https://www.instagram.com/p/" + shortcode + "/";
            String lsdToken = "";
            Map<String, String> cookies = new LinkedHashMap<>();
            try (Response pageResp = client.newCall(NetworkModule.newHtmlRequest(postPageUrl)).execute()) {
                collectCookiesFromChain(pageResp, cookies);
                if (pageResp.isSuccessful() && pageResp.body() != null) {
                    String html = pageResp.body().string();
                    Matcher m = LSD_PATTERN.matcher(html);
                    if (m.find()) {
                        lsdToken = m.group(1);
                    }
                }
            }

            String csrfToken = cookies.get("csrftoken");
            if (lsdToken.isEmpty()) {
                return ExtractionResult.failure(
                        PLATFORM_ID,
                        canonicalUrl,
                        ExtractionResult.FailureReason.NO_MEDIA_FOUND,
                        "Missing sessionless page token."
                );
            }

            String mediaPk = shortcodeToMediaId(shortcode);
            FormBody formBody = new FormBody.Builder()
                    .add("lsd", lsdToken)
                    .add("fb_api_caller_class", "RelayModern")
                    .add("fb_api_req_friendly_name", "PolarisLoggedOutDesktopWWWPostRootContentQuery")
                    .add("server_timestamps", "true")
                    .add("variables", "{\"media_id\":\"" + mediaPk + "\"}")
                    .add("doc_id", "27130156389949648")
                    .build();

            Request.Builder gqlReqBuilder = new Request.Builder()
                    .url("https://www.instagram.com/api/graphql")
                    .header("User-Agent", NetworkModule.DESKTOP_USER_AGENT)
                    .header("X-IG-App-ID", "936619743392459")
                    .header("X-ASBD-ID", "359341")
                    .header("X-IG-WWW-Claim", "0")
                    .header("X-CSRFToken", csrfToken != null ? csrfToken : "")
                    .header("X-FB-LSD", lsdToken)
                    .header("X-FB-Friendly-Name", "PolarisLoggedOutDesktopWWWPostRootContentQuery")
                    .header("X-Requested-With", "XMLHttpRequest")
                    .header("Origin", "https://www.instagram.com")
                    .header("Referer", postPageUrl)
                    .header("Sec-Fetch-Site", "same-origin")
                    .header("Sec-Fetch-Mode", "cors")
                    .header("Accept", "*/*")
                    .post(formBody);

            String cookieHeader = formatCookieHeader(cookies);
            if (!cookieHeader.isEmpty()) {
                gqlReqBuilder.header("Cookie", cookieHeader);
            }

            try (Response gqlResp = client.newCall(gqlReqBuilder.build()).execute()) {
                if (!gqlResp.isSuccessful() || gqlResp.body() == null) {
                    return ExtractionResult.failure(
                            PLATFORM_ID,
                            canonicalUrl,
                            ExtractionResult.FailureReason.NETWORK_ERROR,
                            "Instagram GraphQL returned HTTP " + gqlResp.code()
                    );
                }
                return parsePolarisGraphQlJson(gqlResp.body().string(), canonicalUrl);
            }
        } catch (Exception e) {
            return ExtractionResult.failure(
                    PLATFORM_ID,
                    canonicalUrl,
                    ExtractionResult.FailureReason.NETWORK_ERROR,
                    "Failed to query Instagram public metadata."
            );
        }
    }

    @NonNull
    public ExtractionResult parsePolarisGraphQlJson(@NonNull String jsonText, @NonNull String canonicalUrl) {
        try {
            JSONObject root = new JSONObject(jsonText);
            JSONObject data = root.optJSONObject("data");
            JSONObject polaris = data != null ? data.optJSONObject("xig_polaris_media") : null;
            JSONObject info = polaris != null ? polaris.optJSONObject("if_not_gated_logged_out") : null;
            if (info == null) {
                return ExtractionResult.failure(
                        PLATFORM_ID,
                        canonicalUrl,
                        ExtractionResult.FailureReason.PRIVATE_OR_LOGIN_REQUIRED,
                        "This Instagram post is private or gated behind login."
                );
            }

            String typename = info.optString("__typename", "");
            JSONObject captionObj = info.optJSONObject("caption");
            String caption = captionObj != null ? PayloadUnescaper.unescape(captionObj.optString("text", "")) : "";
            JSONObject userObj = info.optJSONObject("user");
            String username = userObj != null ? userObj.optString("username", "") : "";
            String author = !username.isBlank() ? "@" + username : null;

            String thumbUrl = pickBestImageCandidate(info.optJSONObject("image_versions2"));
            Map<String, MediaVariant> variants = new LinkedHashMap<>();

            // 1. Carousel post (mixed videos & photos)
            JSONArray carousel = info.optJSONArray("carousel_media");
            if (carousel != null && carousel.length() > 0) {
                for (int i = 0; i < carousel.length(); i++) {
                    JSONObject item = carousel.optJSONObject(i);
                    if (item == null) {
                        continue;
                    }
                    String itemNum = "Item " + (i + 1);
                    JSONArray itemVideos = item.optJSONArray("video_versions");
                    if (itemVideos != null && itemVideos.length() > 0) {
                        MediaVariant v = pickBestVideoVersion(itemVideos, itemNum + " Video");
                        if (v != null) {
                            variants.putIfAbsent(v.getUrl(), v);
                        }
                    } else {
                        String imgUrl = pickBestImageCandidate(item.optJSONObject("image_versions2"));
                        if (isHttpUrl(imgUrl)) {
                            String mime = MediaMimeUtil.guessMimeFromUrl(imgUrl, "image/jpeg");
                            variants.putIfAbsent(imgUrl, new MediaVariant(
                                    itemNum + " Image", imgUrl, MediaType.IMAGE, mime, -1L, 0, 0, 0
                            ));
                            if (thumbUrl == null) {
                                thumbUrl = imgUrl;
                            }
                        }
                    }
                }
            }

            // 2. Single Video / Reel
            JSONArray videoVersions = info.optJSONArray("video_versions");
            if (variants.isEmpty() && videoVersions != null && videoVersions.length() > 0) {
                addAllVideoVersions(videoVersions, variants);
            }

            // 3. Single Image post (strictly ONLY when not a Video/Reel!)
            boolean isVideoNode = typename.contains("Video") || (videoVersions != null && videoVersions.length() > 0);
            if (variants.isEmpty() && !isVideoNode && isHttpUrl(thumbUrl)) {
                String mime = MediaMimeUtil.guessMimeFromUrl(thumbUrl, "image/jpeg");
                variants.putIfAbsent(thumbUrl, new MediaVariant(
                        "Original Image", thumbUrl, MediaType.IMAGE, mime, -1L, 0, 0, 0
                ));
            }

            if (variants.isEmpty()) {
                return ExtractionResult.failure(
                        PLATFORM_ID,
                        canonicalUrl,
                        ExtractionResult.FailureReason.NO_MEDIA_FOUND,
                        "No downloadable public media stream was returned for this Instagram link."
                );
            }

            String title = (caption != null && !caption.isBlank())
                    ? caption
                    : (author != null ? "Instagram by " + author : "Instagram Media");
            return ExtractionResult.success(
                    PLATFORM_ID,
                    getDisplayName(),
                    getBadgeIconRes(),
                    canonicalUrl,
                    title,
                    author,
                    thumbUrl,
                    new ArrayList<>(variants.values())
            );
        } catch (Exception e) {
            return ExtractionResult.failure(
                    PLATFORM_ID,
                    canonicalUrl,
                    ExtractionResult.FailureReason.NO_MEDIA_FOUND,
                    "Failed to parse Instagram media metadata."
            );
        }
    }

    private ExtractionResult fetchAndParseWithAgent(
            String fetchUrl,
            String canonicalUrl,
            String userAgent,
            OkHttpClient client
    ) throws IOException {
        Request req = new Request.Builder()
                .url(fetchUrl)
                .header("User-Agent", userAgent)
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                .header("Accept-Language", "en-US,en;q=0.9")
                .get()
                .build();

        try (Response response = client.newCall(req).execute()) {
            if (!response.isSuccessful()) {
                return ExtractionResult.failure(
                        PLATFORM_ID,
                        canonicalUrl,
                        response.code() == 401 || response.code() == 403 || response.code() == 404
                                ? ExtractionResult.FailureReason.PRIVATE_OR_LOGIN_REQUIRED
                                : ExtractionResult.FailureReason.NETWORK_ERROR,
                        "Instagram returned HTTP " + response.code() + " for this public post."
                );
            }
            ResponseBody body = response.body();
            if (body == null) {
                return ExtractionResult.failure(
                        PLATFORM_ID,
                        canonicalUrl,
                        ExtractionResult.FailureReason.NETWORK_ERROR,
                        "Empty response received from Instagram."
                );
            }
            return parseHtmlPayload(body.string(), canonicalUrl);
        }
    }

    @NonNull
    public ExtractionResult parseHtmlPayload(@NonNull String html, @NonNull String canonicalUrl) {
        OpenGraphParser.ParsedPage page = OpenGraphParser.parse(html, canonicalUrl);
        Map<String, MediaVariant> uniqueByUrl = new LinkedHashMap<>();

        // Unescape double-escaped JS string blocks (used inside embed gql_data JSON)
        String normalizedScriptSource = html
                .replace("\\\\/", "/")
                .replace("\\/", "/")
                .replace("\\\"", "\"");

        // 1. Embedded JSON video_url
        Matcher videoMatcher = VIDEO_URL_JSON.matcher(normalizedScriptSource);
        while (videoMatcher.find()) {
            String videoUrl = PayloadUnescaper.unescape(videoMatcher.group(1));
            if (isHttpUrl(videoUrl) && !uniqueByUrl.containsKey(videoUrl)) {
                String label = uniqueByUrl.isEmpty() ? "HD Video" : "Video " + (uniqueByUrl.size() + 1);
                uniqueByUrl.put(
                        videoUrl,
                        new MediaVariant(label, videoUrl, MediaType.VIDEO, "video/mp4", -1L, 1080, 1920, 0)
                );
            }
        }

        // 2. OpenGraph / JSON-LD / HTML video tags
        for (String ogVideo : page.allMeta("og:video:secure_url", "og:video:url", "og:video")) {
            if (isHttpUrl(ogVideo) && !uniqueByUrl.containsKey(ogVideo)) {
                uniqueByUrl.put(
                        ogVideo,
                        new MediaVariant("HD Video", ogVideo, MediaType.VIDEO, "video/mp4", -1L, 0, 0, 0)
                );
            }
        }
        for (String ldVideo : page.jsonLdVideoUrls) {
            if (isHttpUrl(ldVideo) && !uniqueByUrl.containsKey(ldVideo)) {
                uniqueByUrl.put(
                        ldVideo,
                        new MediaVariant("Video", ldVideo, MediaType.VIDEO, "video/mp4", -1L, 0, 0, 0)
                );
            }
        }
        for (String htmlVideo : page.htmlVideoUrls) {
            if (isHttpUrl(htmlVideo) && !uniqueByUrl.containsKey(htmlVideo)) {
                uniqueByUrl.put(
                        htmlVideo,
                        new MediaVariant("Video", htmlVideo, MediaType.VIDEO, "video/mp4", -1L, 0, 0, 0)
                );
            }
        }

        // Audio streams if present
        Matcher audioMatcher = AUDIO_URL_JSON.matcher(normalizedScriptSource);
        while (audioMatcher.find()) {
            String audioUrl = PayloadUnescaper.unescape(audioMatcher.group(1));
            if (isHttpUrl(audioUrl) && !uniqueByUrl.containsKey(audioUrl)) {
                String mime = MediaMimeUtil.guessMimeFromUrl(audioUrl, "audio/mp4");
                uniqueByUrl.put(
                        audioUrl,
                        new MediaVariant("Audio Track", audioUrl, MediaType.AUDIO, mime, -1L, 0, 0, 0)
                );
            }
        }
        for (String ogAudio : page.allMeta("og:audio:secure_url", "og:audio:url", "og:audio")) {
            if (isHttpUrl(ogAudio) && !uniqueByUrl.containsKey(ogAudio)) {
                String mime = MediaMimeUtil.guessMimeFromUrl(ogAudio, "audio/mpeg");
                uniqueByUrl.put(
                        ogAudio,
                        new MediaVariant("Audio", ogAudio, MediaType.AUDIO, mime, -1L, 0, 0, 0)
                );
            }
        }

        String thumbnailUrl = extractThumbnail(normalizedScriptSource, page);

        // CRITICAL GUARDRAIL: Never silently downgrade a Reel/Video post into a thumbnail JPEG!
        boolean htmlIndicatesVideo = normalizedScriptSource.contains("\"is_video\":true")
                || normalizedScriptSource.contains("\"GraphVideo\"")
                || normalizedScriptSource.contains("WatchOnInstagramContainer")
                || canonicalUrl.contains("/reel/")
                || canonicalUrl.contains("/reels/")
                || canonicalUrl.contains("/tv/");

        // 3. Extract public image / carousel variants ONLY when it's not a missing-stream video post
        if (uniqueByUrl.isEmpty() && !htmlIndicatesVideo) {
            Matcher displayMatcher = DISPLAY_URL_JSON.matcher(normalizedScriptSource);
            while (displayMatcher.find()) {
                String img = PayloadUnescaper.unescape(displayMatcher.group(1));
                if (isHttpUrl(img) && !isInstagramLogo(img) && !uniqueByUrl.containsKey(img)) {
                    String mime = MediaMimeUtil.guessMimeFromUrl(img, "image/jpeg");
                    String label = uniqueByUrl.isEmpty() ? "Original Image" : "Image " + (uniqueByUrl.size() + 1);
                    uniqueByUrl.put(
                            img,
                            new MediaVariant(label, img, MediaType.IMAGE, mime, -1L, 0, 0, 0)
                    );
                    if (thumbnailUrl == null) {
                        thumbnailUrl = img;
                    }
                }
            }
            if (uniqueByUrl.isEmpty()) {
                Matcher embedImg = EMBED_IMAGE_PATTERN.matcher(html);
                while (embedImg.find()) {
                    String img = PayloadUnescaper.unescape(embedImg.group(1));
                    if (isHttpUrl(img) && !isInstagramLogo(img) && !uniqueByUrl.containsKey(img)) {
                        String mime = MediaMimeUtil.guessMimeFromUrl(img, "image/jpeg");
                        String label = uniqueByUrl.isEmpty() ? "Original Image" : "Image " + (uniqueByUrl.size() + 1);
                        uniqueByUrl.put(
                                img,
                                new MediaVariant(label, img, MediaType.IMAGE, mime, -1L, 0, 0, 0)
                        );
                        if (thumbnailUrl == null) {
                            thumbnailUrl = img;
                        }
                    }
                }
            }
            if (uniqueByUrl.isEmpty()) {
                String ogImg = page.firstMeta("og:image:secure_url", "og:image");
                if (isHttpUrl(ogImg) && !isInstagramLogo(ogImg)) {
                    uniqueByUrl.put(
                            ogImg,
                            new MediaVariant("Original Image", ogImg, MediaType.IMAGE, MediaMimeUtil.guessMimeFromUrl(ogImg, "image/jpeg"), -1L, 0, 0, 0)
                    );
                    thumbnailUrl = ogImg;
                }
            }
            for (String ldImg : page.jsonLdImageUrls) {
                if (isHttpUrl(ldImg) && !isInstagramLogo(ldImg) && !uniqueByUrl.containsKey(ldImg)) {
                    uniqueByUrl.put(
                            ldImg,
                            new MediaVariant("Image", ldImg, MediaType.IMAGE, MediaMimeUtil.guessMimeFromUrl(ldImg, "image/jpeg"), -1L, 0, 0, 0)
                    );
                    if (thumbnailUrl == null) {
                        thumbnailUrl = ldImg;
                    }
                }
            }
        }

        if (uniqueByUrl.isEmpty()) {
            boolean privateOrLogin = html.contains("/accounts/login")
                    || html.contains("Sorry, this page isn't available")
                    || html.contains("This account is private")
                    || htmlIndicatesVideo;
            return ExtractionResult.failure(
                    PLATFORM_ID,
                    canonicalUrl,
                    privateOrLogin
                            ? ExtractionResult.FailureReason.PRIVATE_OR_LOGIN_REQUIRED
                            : ExtractionResult.FailureReason.NO_MEDIA_FOUND,
                    htmlIndicatesVideo
                            ? "Instagram restricted unauthenticated access to this Reel/Video stream."
                            : (privateOrLogin
                                    ? "This Instagram post is private or requires authentication."
                                    : "No downloadable public media was found on this Instagram post.")
            );
        }

        String title = page.firstMeta("og:title", "og:description");
        if (title == null || title.isBlank() || title.equalsIgnoreCase("Instagram")) {
            title = page.title != null && !page.title.isBlank() ? page.title : "Instagram Media";
        }

        return ExtractionResult.success(
                PLATFORM_ID,
                getDisplayName(),
                getBadgeIconRes(),
                canonicalUrl,
                title,
                null,
                thumbnailUrl,
                new ArrayList<>(uniqueByUrl.values())
        );
    }

    @Nullable
    public static String extractShortcode(@NonNull String url) {
        Matcher matcher = SHORTCODE_PATTERN.matcher(url);
        return matcher.find() ? matcher.group(1) : null;
    }

    @NonNull
    public static String shortcodeToMediaId(@NonNull String shortcode) {
        // Long shortcodes with suffix have 11-char shortcode prefix when > 28 chars, else full shortcode
        BigInteger id = BigInteger.ZERO;
        BigInteger base = BigInteger.valueOf(64);
        for (int i = 0; i < shortcode.length(); i++) {
            int idx = SHORTCODE_ALPHABET.indexOf(shortcode.charAt(i));
            if (idx >= 0) {
                id = id.multiply(base).add(BigInteger.valueOf(idx));
            }
        }
        return id.toString();
    }

    private static void addAllVideoVersions(JSONArray videoVersions, Map<String, MediaVariant> out) {
        for (int i = 0; i < videoVersions.length(); i++) {
            JSONObject v = videoVersions.optJSONObject(i);
            if (v == null) {
                continue;
            }
            String url = PayloadUnescaper.unescape(v.optString("url", ""));
            if (!isHttpUrl(url) || out.containsKey(url)) {
                continue;
            }
            int w = v.optInt("width", 0);
            int h = v.optInt("height", 0);
            String label = out.isEmpty()
                    ? (h > 0 ? "HD " + h + "p" : "HD Video")
                    : (h > 0 ? "SD " + h + "p" : "Video " + (out.size() + 1));
            out.put(url, new MediaVariant(label, url, MediaType.VIDEO, "video/mp4", -1L, w, h, 0));
        }
    }

    @Nullable
    private static MediaVariant pickBestVideoVersion(JSONArray videoVersions, String label) {
        JSONObject first = videoVersions.optJSONObject(0);
        if (first == null) {
            return null;
        }
        String url = PayloadUnescaper.unescape(first.optString("url", ""));
        if (!isHttpUrl(url)) {
            return null;
        }
        return new MediaVariant(
                label,
                url,
                MediaType.VIDEO,
                "video/mp4",
                -1L,
                first.optInt("width", 0),
                first.optInt("height", 0),
                0
        );
    }

    @Nullable
    private static String pickBestImageCandidate(@Nullable JSONObject imageVersions2) {
        if (imageVersions2 == null) {
            return null;
        }
        JSONArray candidates = imageVersions2.optJSONArray("candidates");
        if (candidates == null || candidates.length() == 0) {
            return null;
        }
        JSONObject best = candidates.optJSONObject(0);
        if (best == null) {
            return null;
        }
        String url = PayloadUnescaper.unescape(best.optString("url", ""));
        return isHttpUrl(url) ? url : null;
    }

    @Nullable
    private String extractThumbnail(String normalizedHtml, OpenGraphParser.ParsedPage page) {
        Matcher displayMatcher = DISPLAY_URL_JSON.matcher(normalizedHtml);
        if (displayMatcher.find()) {
            String candidate = PayloadUnescaper.unescape(displayMatcher.group(1));
            if (isHttpUrl(candidate)) {
                return candidate;
            }
        }
        String ogImg = page.firstMeta("og:image:secure_url", "og:image");
        if (isHttpUrl(ogImg) && !isInstagramLogo(ogImg)) {
            return ogImg;
        }
        return page.jsonLdImageUrls.isEmpty() ? null : page.jsonLdImageUrls.get(0);
    }

    private static boolean isInstagramLogo(@Nullable String url) {
        return url != null && (url.contains("instagram-static") || url.contains("rsrc.php"));
    }

    private static boolean isHttpUrl(@Nullable String url) {
        return url != null && (url.startsWith("https://") || url.startsWith("http://"));
    }

    private static void collectCookiesFromChain(@NonNull Response response, @NonNull Map<String, String> out) {
        List<Response> chain = new ArrayList<>();
        Response cursor = response;
        while (cursor != null) {
            chain.add(cursor);
            cursor = cursor.priorResponse();
        }
        for (int i = chain.size() - 1; i >= 0; i--) {
            for (String setCookie : chain.get(i).headers("Set-Cookie")) {
                String pair = setCookie.split(";", 2)[0];
                int eq = pair.indexOf('=');
                if (eq > 0) {
                    String name = pair.substring(0, eq).trim();
                    String value = pair.substring(eq + 1).trim();
                    if (!name.isEmpty()) {
                        out.put(name, value);
                    }
                }
            }
        }
    }

    private static String formatCookieHeader(@NonNull Map<String, String> cookies) {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, String> entry : cookies.entrySet()) {
            if (sb.length() > 0) {
                sb.append("; ");
            }
            sb.append(entry.getKey()).append('=').append(entry.getValue());
        }
        return sb.toString();
    }
}
