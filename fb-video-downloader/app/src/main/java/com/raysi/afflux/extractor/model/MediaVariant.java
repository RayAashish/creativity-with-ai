package com.raysi.afflux.extractor.model;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Locale;
import java.util.Objects;

/**
 * Represents a single downloadable media variant (e.g. HD MP4, SD MP4, M4A Audio, Original Image).
 */
public final class MediaVariant {

    private final String label;
    private final String url;
    private final MediaType mediaType;
    private final String mimeType;
    private final long estimatedBytes;
    private final int width;
    private final int height;
    private final int bitrate;
    @Nullable
    private final String companionAudioUrl;

    public MediaVariant(
            @NonNull String label,
            @NonNull String url,
            @NonNull MediaType mediaType,
            @NonNull String mimeType,
            long estimatedBytes,
            int width,
            int height,
            int bitrate
    ) {
        this(label, url, mediaType, mimeType, estimatedBytes, width, height, bitrate, null);
    }

    public MediaVariant(
            @NonNull String label,
            @NonNull String url,
            @NonNull MediaType mediaType,
            @NonNull String mimeType,
            long estimatedBytes,
            int width,
            int height,
            int bitrate,
            @Nullable String companionAudioUrl
    ) {
        this.label = Objects.requireNonNull(label);
        this.url = Objects.requireNonNull(url);
        this.mediaType = Objects.requireNonNull(mediaType);
        this.mimeType = Objects.requireNonNull(mimeType);
        this.estimatedBytes = estimatedBytes;
        this.width = width;
        this.height = height;
        this.bitrate = bitrate;
        this.companionAudioUrl = companionAudioUrl;
    }

    public MediaVariant withEstimatedBytes(long bytes) {
        return new MediaVariant(label, url, mediaType, mimeType, bytes, width, height, bitrate, companionAudioUrl);
    }

    public MediaVariant withCompanionAudioUrl(@Nullable String audioUrl) {
        return new MediaVariant(label, url, mediaType, mimeType, estimatedBytes, width, height, bitrate, audioUrl);
    }

    @Nullable
    public String getCompanionAudioUrl() {
        return companionAudioUrl;
    }

    @NonNull
    public String getLabel() {
        return label;
    }

    @NonNull
    public String getUrl() {
        return url;
    }

    @NonNull
    public MediaType getMediaType() {
        return mediaType;
    }

    @NonNull
    public String getMimeType() {
        return mimeType;
    }

    public long getEstimatedBytes() {
        return estimatedBytes;
    }

    public int getWidth() {
        return width;
    }

    public int getHeight() {
        return height;
    }

    public int getBitrate() {
        return bitrate;
    }

    public int getQualityScore() {
        int typeWeight = switch (mediaType) {
            case VIDEO -> 1_000_000;
            case AUDIO -> 500_000;
            case IMAGE -> 100_000;
            case OTHER -> 50_000;
        };
        int dimWeight = Math.max(width, height) * 100;
        int bitrateWeight = bitrate > 0 ? Math.min(bitrate / 1000, 99_999) : 0;
        String upperLabel = label.toUpperCase(Locale.ROOT);
        int labelWeight = upperLabel.contains("HD") || upperLabel.contains("ORIG") ? 50_000 : 0;
        return typeWeight + dimWeight + bitrateWeight + labelWeight;
    }
}
