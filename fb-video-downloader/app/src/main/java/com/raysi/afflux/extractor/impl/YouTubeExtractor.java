package com.raysi.afflux.extractor.impl;

import android.net.Uri;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.raysi.afflux.R;
import com.raysi.afflux.extractor.PlatformExtractor;
import com.raysi.afflux.extractor.model.ExtractionResult;
import com.raysi.afflux.extractor.model.MediaType;
import com.raysi.afflux.extractor.model.MediaVariant;
import com.raysi.afflux.extractor.util.PayloadUnescaper;
import com.raysi.afflux.extractor.util.UrlNormalizer;
import com.raysi.afflux.network.NetworkModule;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import okhttp3.HttpUrl;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.ResponseBody;

/**
 * Extracts public YouTube and YouTube Music videos and audio streams via unauthenticated
 * InnerTube player endpoints (ANDROID + IOS fallback), pairing adaptive H.264 video with M4A audio.
 */
public final class YouTubeExtractor implements PlatformExtractor {

    public static final String PLATFORM_ID = "youtube";

    private static final String ANDROID_UA =
            "com.google.android.youtube/20.10.38 (Linux; U; Android 15; en_US) gzip";
    private static final String IOS_UA =
            "com.google.ios.youtube/20.10.4 (iPhone16,2; U; CPU iOS 18_3_1 like Mac OS X;)";

    private static final Pattern VISITOR_DATA_PATTERN = Pattern.compile("\"VISITOR_DATA\":\"([^\"]+)\"");
    private static final Pattern VIDEO_ID_PATH_PATTERN = Pattern.compile("/(?:shorts|live|embed|v)/([A-Za-z0-9_-]{11})");
    private static final Pattern YOUTU_BE_PATTERN = Pattern.compile("^/([A-Za-z0-9_-]{11})");

    private final String playerEndpoint;
    private final String watchBaseUrl;

    public YouTubeExtractor() {
        this("https://www.youtube.com/youtubei/v1/player?prettyPrint=false", "https://www.youtube.com");
    }

    public YouTubeExtractor(@NonNull String playerEndpoint, @NonNull String watchBaseUrl) {
        this.playerEndpoint = playerEndpoint;
        this.watchBaseUrl = watchBaseUrl.endsWith("/")
                ? watchBaseUrl.substring(0, watchBaseUrl.length() - 1)
                : watchBaseUrl;
    }

    @NonNull
    @Override
    public String getPlatformId() {
        return PLATFORM_ID;
    }

    @NonNull
    @Override
    public String getDisplayName() {
        return "YouTube";
    }

    @Override
    public int getBadgeIconRes() {
        return R.drawable.ic_platform_youtube;
    }

    @Override
    public boolean canHandle(@NonNull Uri canonicalUri) {
        String host = canonicalUri.getHost();
        if (host == null) {
            return false;
        }
        return UrlNormalizer.hostMatches(host, "youtube.com")
                || UrlNormalizer.hostMatches(host, "youtu.be")
                || UrlNormalizer.hostMatches(host, "youtube-nocookie.com");
    }

    @NonNull
    @Override
    public ExtractionResult extract(@NonNull String canonicalUrl, @NonNull OkHttpClient client) throws IOException {
        String videoId = extractVideoId(canonicalUrl);
        if (videoId == null) {
            return ExtractionResult.failure(
                    PLATFORM_ID,
                    canonicalUrl,
                    ExtractionResult.FailureReason.INVALID_URL,
                    "Could not locate a YouTube video ID in this link."
            );
        }

        boolean isMusicOrigin = isYouTubeMusicUrl(canonicalUrl);
        String visitorData = fetchVisitorData(videoId, client);

        // 1. Try ANDROID InnerTube client (provides muxed 360p MP4 + HD adaptive H.264 + M4A audio)
        ExtractionResult androidRes = queryInnerTube(
                videoId,
                canonicalUrl,
                isMusicOrigin,
                visitorData,
                "ANDROID",
                "20.10.38",
                ANDROID_UA,
                true,
                client
        );
        if (androidRes instanceof ExtractionResult.Success) {
            return androidRes;
        }

        // 2. Fallback to IOS InnerTube client
        ExtractionResult iosRes = queryInnerTube(
                videoId,
                canonicalUrl,
                isMusicOrigin,
                visitorData,
                "IOS",
                "20.10.4",
                IOS_UA,
                false,
                client
        );
        if (iosRes instanceof ExtractionResult.Success) {
            return iosRes;
        }

        return androidRes instanceof ExtractionResult.Failure ? androidRes : iosRes;
    }

    @Nullable
    private String fetchVisitorData(String videoId, OkHttpClient client) {
        String url = watchBaseUrl + "/watch?v=" + videoId + "&hl=en";
        try (Response response = client.newCall(NetworkModule.newHtmlRequest(url)).execute()) {
            if (response.isSuccessful() && response.body() != null) {
                String html = response.body().string();
                Matcher m = VISITOR_DATA_PATTERN.matcher(html);
                if (m.find()) {
                    return m.group(1);
                }
            }
        } catch (IOException ignored) {
        }
        return null;
    }

    private ExtractionResult queryInnerTube(
            String videoId,
            String canonicalUrl,
            boolean isMusicOrigin,
            @Nullable String visitorData,
            String clientName,
            String clientVersion,
            String userAgent,
            boolean includeAndroidSdk,
            OkHttpClient client
    ) throws IOException {
        JSONObject clientObj = new JSONObject();
        try {
            clientObj.put("clientName", clientName);
            clientObj.put("clientVersion", clientVersion);
            clientObj.put("hl", "en");
            clientObj.put("gl", "US");
            if (includeAndroidSdk) {
                clientObj.put("androidSdkVersion", 35);
            }
            JSONObject context = new JSONObject();
            context.put("client", clientObj);

            JSONObject payload = new JSONObject();
            payload.put("videoId", videoId);
            payload.put("context", context);

            Request.Builder reqBuilder = new Request.Builder()
                    .url(playerEndpoint)
                    .header("Content-Type", "application/json")
                    .header("User-Agent", userAgent)
                    .header("Accept", "application/json")
                    .post(RequestBody.create(
                            payload.toString(),
                            okhttp3.MediaType.get("application/json; charset=utf-8")
                    ));
            if (visitorData != null && !visitorData.isBlank()) {
                reqBuilder.header("X-Goog-Visitor-Id", visitorData);
            }

            try (Response response = client.newCall(reqBuilder.build()).execute()) {
                if (!response.isSuccessful() || response.body() == null) {
                    return ExtractionResult.failure(
                            PLATFORM_ID,
                            canonicalUrl,
                            ExtractionResult.FailureReason.NETWORK_ERROR,
                            "YouTube returned HTTP " + response.code() + "."
                    );
                }
                return parsePlayerJson(response.body().string(), canonicalUrl, isMusicOrigin);
            }
        } catch (IOException e) {
            throw e;
        } catch (Exception e) {
            return ExtractionResult.failure(
                    PLATFORM_ID,
                    canonicalUrl,
                    ExtractionResult.FailureReason.NO_MEDIA_FOUND,
                    "Failed to query YouTube media metadata."
            );
        }
    }

    @NonNull
    public ExtractionResult parsePlayerJson(
            @NonNull String jsonText,
            @NonNull String canonicalUrl,
            boolean isMusicOrigin
    ) {
        try {
            JSONObject root = new JSONObject(jsonText);
            JSONObject playability = root.optJSONObject("playabilityStatus");
            String status = playability != null ? playability.optString("status", "") : "";
            if (!"OK".equalsIgnoreCase(status) && !root.has("streamingData")) {
                String reason = playability != null ? playability.optString("reason", "") : "";
                return ExtractionResult.failure(
                        PLATFORM_ID,
                        canonicalUrl,
                        ExtractionResult.FailureReason.PRIVATE_OR_LOGIN_REQUIRED,
                        !reason.isBlank() ? reason : "This YouTube media is unavailable without login."
                );
            }

            JSONObject details = root.optJSONObject("videoDetails");
            String title = details != null ? PayloadUnescaper.unescape(details.optString("title", "")) : "";
            String author = details != null ? PayloadUnescaper.unescape(details.optString("author", "")) : null;
            String thumbUrl = extractBestThumbnail(details);

            JSONObject streamingData = root.optJSONObject("streamingData");
            if (streamingData == null) {
                return ExtractionResult.failure(
                        PLATFORM_ID,
                        canonicalUrl,
                        ExtractionResult.FailureReason.NO_MEDIA_FOUND,
                        "No playable streams returned by YouTube."
                );
            }

            List<StreamCandidate> audioStreams = new ArrayList<>();
            List<StreamCandidate> adaptiveVideoStreams = new ArrayList<>();
            List<StreamCandidate> muxedVideoStreams = new ArrayList<>();

            collectFormats(streamingData.optJSONArray("formats"), true, audioStreams, adaptiveVideoStreams, muxedVideoStreams);
            collectFormats(streamingData.optJSONArray("adaptiveFormats"), false, audioStreams, adaptiveVideoStreams, muxedVideoStreams);

            audioStreams.sort(Comparator.comparingInt((StreamCandidate s) -> s.isMp4 ? 1 : 0)
                    .thenComparingInt(s -> s.bitrate)
                    .reversed());
            adaptiveVideoStreams.sort(Comparator.comparingInt((StreamCandidate s) -> s.isAvc ? 1 : 0)
                    .thenComparingInt(s -> s.height)
                    .thenComparingInt(s -> s.bitrate)
                    .reversed());
            muxedVideoStreams.sort(Comparator.comparingInt((StreamCandidate s) -> s.height)
                    .thenComparingInt(s -> s.bitrate)
                    .reversed());

            @Nullable String bestCompanionAudioUrl = null;
            long bestAudioBytes = 0L;
            for (StreamCandidate a : audioStreams) {
                if (a.isMp4) {
                    bestCompanionAudioUrl = a.url;
                    bestAudioBytes = Math.max(0L, a.contentLength);
                    break;
                }
            }

            List<MediaVariant> videoVariants = new ArrayList<>();
            Map<String, MediaVariant> dedupedVideoByQuality = new LinkedHashMap<>();

            // Adaptive H.264 MP4 streams paired with M4A companion audio (muxed seamlessly on-device!)
            for (StreamCandidate v : adaptiveVideoStreams) {
                if (!v.isMp4) {
                    continue;
                }
                // Only pair H.264 / MP4 adaptive video when companion M4A audio exists; skip silent video-only if no audio
                if (bestCompanionAudioUrl == null) {
                    continue;
                }
                String key = v.height + "p";
                if (!dedupedVideoByQuality.containsKey(key)) {
                    String label = (v.height >= 720 ? "HD " : "") + v.height + "p MP4";
                    long est = v.contentLength > 0 ? v.contentLength + bestAudioBytes : -1L;
                    dedupedVideoByQuality.put(key, new MediaVariant(
                            label,
                            v.url,
                            MediaType.VIDEO,
                            "video/mp4",
                            est,
                            v.width,
                            v.height,
                            v.bitrate,
                            bestCompanionAudioUrl
                    ));
                }
            }

            // Include progressive muxed MP4s (e.g., 360p) as direct single-stream option
            for (StreamCandidate m : muxedVideoStreams) {
                if (!m.isMp4) {
                    continue;
                }
                String key = m.height + "p";
                if (!dedupedVideoByQuality.containsKey(key)) {
                    String label = (m.height >= 720 ? "HD " : "") + (m.height > 0 ? m.height + "p" : "Standard") + " MP4";
                    dedupedVideoByQuality.put(key, new MediaVariant(
                            label,
                            m.url,
                            MediaType.VIDEO,
                            "video/mp4",
                            m.contentLength,
                            m.width,
                            m.height,
                            m.bitrate
                    ));
                }
            }
            videoVariants.addAll(dedupedVideoByQuality.values());

            List<MediaVariant> audioVariants = new ArrayList<>();
            for (StreamCandidate a : audioStreams) {
                if (audioVariants.size() >= 2) {
                    break;
                }
                String mime = a.isMp4 ? "audio/mp4" : "audio/webm";
                int kbps = a.bitrate > 0 ? Math.max(32, a.bitrate / 1000) : 128;
                String label = (a.isMp4 ? "M4A Audio" : "Opus Audio") + " (" + kbps + " kbps)";
                audioVariants.add(new MediaVariant(
                        label,
                        a.url,
                        MediaType.AUDIO,
                        mime,
                        a.contentLength,
                        0,
                        0,
                        a.bitrate
                ));
            }

            List<MediaVariant> ordered = new ArrayList<>();
            if (isMusicOrigin) {
                ordered.addAll(audioVariants);
                ordered.addAll(videoVariants);
            } else {
                ordered.addAll(videoVariants);
                ordered.addAll(audioVariants);
            }

            if (ordered.isEmpty()) {
                return ExtractionResult.failure(
                        PLATFORM_ID,
                        canonicalUrl,
                        ExtractionResult.FailureReason.NO_MEDIA_FOUND,
                        "No direct playable streams were available for this YouTube link."
                );
            }

            String displayPlatform = isMusicOrigin ? "YouTube Music" : getDisplayName();
            String finalTitle = (title != null && !title.isBlank()) ? title : displayPlatform + " Media";
            return ExtractionResult.success(
                    PLATFORM_ID,
                    displayPlatform,
                    getBadgeIconRes(),
                    canonicalUrl,
                    finalTitle,
                    (author != null && !author.isBlank()) ? author : null,
                    thumbUrl,
                    ordered
            );
        } catch (Exception e) {
            return ExtractionResult.failure(
                    PLATFORM_ID,
                    canonicalUrl,
                    ExtractionResult.FailureReason.NO_MEDIA_FOUND,
                    "Failed to parse YouTube stream metadata."
            );
        }
    }

    private static void collectFormats(
            @Nullable JSONArray arr,
            boolean isMuxed,
            List<StreamCandidate> audioOut,
            List<StreamCandidate> adaptiveVideoOut,
            List<StreamCandidate> muxedVideoOut
    ) {
        if (arr == null) {
            return;
        }
        for (int i = 0; i < arr.length(); i++) {
            JSONObject obj = arr.optJSONObject(i);
            if (obj == null) {
                continue;
            }
            String url = obj.optString("url", "");
            if (url.isBlank() || !(url.startsWith("https://") || url.startsWith("http://"))) {
                continue;
            }
            String mimeType = obj.optString("mimeType", "").toLowerCase(Locale.ROOT);
            int width = obj.optInt("width", 0);
            int height = obj.optInt("height", 0);
            int bitrate = obj.optInt("bitrate", 0);
            long contentLength = parseLongSafe(obj.optString("contentLength", ""));
            boolean isMp4 = mimeType.startsWith("video/mp4") || mimeType.startsWith("audio/mp4");
            boolean isAvc = mimeType.contains("avc1");

            StreamCandidate sc = new StreamCandidate(url, width, height, bitrate, contentLength, isMp4, isAvc);
            if (mimeType.startsWith("audio/")) {
                audioOut.add(sc);
            } else if (mimeType.startsWith("video/")) {
                if (isMuxed) {
                    muxedVideoOut.add(sc);
                } else {
                    adaptiveVideoOut.add(sc);
                }
            }
        }
    }

    @Nullable
    private static String extractBestThumbnail(@Nullable JSONObject details) {
        if (details == null) {
            return null;
        }
        JSONObject thumb = details.optJSONObject("thumbnail");
        JSONArray thumbs = thumb != null ? thumb.optJSONArray("thumbnails") : null;
        if (thumbs == null || thumbs.length() == 0) {
            return null;
        }
        JSONObject last = thumbs.optJSONObject(thumbs.length() - 1);
        return last != null ? PayloadUnescaper.unescape(last.optString("url", "")) : null;
    }

    @Nullable
    public static String extractVideoId(@NonNull String url) {
        HttpUrl parsed = HttpUrl.parse(url);
        if (parsed == null) {
            return null;
        }
        String host = parsed.host().toLowerCase(Locale.ROOT);
        if (UrlNormalizer.hostMatches(host, "youtu.be")) {
            Matcher m = YOUTU_BE_PATTERN.matcher(parsed.encodedPath());
            if (m.find()) {
                return m.group(1);
            }
        }
        String vParam = parsed.queryParameter("v");
        if (vParam != null && vParam.length() == 11) {
            return vParam;
        }
        Matcher pathMatch = VIDEO_ID_PATH_PATTERN.matcher(parsed.encodedPath());
        if (pathMatch.find()) {
            return pathMatch.group(1);
        }
        return null;
    }

    public static boolean isYouTubeMusicUrl(@NonNull String url) {
        HttpUrl parsed = HttpUrl.parse(url);
        return parsed != null && "music.youtube.com".equalsIgnoreCase(parsed.host());
    }

    private static long parseLongSafe(String value) {
        if (value == null || value.isBlank()) {
            return -1L;
        }
        try {
            return Long.parseLong(value.trim());
        } catch (NumberFormatException e) {
            return -1L;
        }
    }

    private record StreamCandidate(
            String url,
            int width,
            int height,
            int bitrate,
            long contentLength,
            boolean isMp4,
            boolean isAvc
    ) {
    }
}
