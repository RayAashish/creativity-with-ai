package com.raysi.afflux.downloader;

import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.media.MediaMuxer;

import androidx.annotation.NonNull;

import java.io.File;
import java.io.FileDescriptor;
import java.io.IOException;
import java.nio.ByteBuffer;

/**
 * Losslessly muxes an MP4 video track and an M4A/AAC audio track directly into a MediaStore
 * FileDescriptor using Android's built-in MediaExtractor + MediaMuxer (API 26+).
 */
public final class MediaMuxerHelper {

    private static final int SAMPLE_BUFFER_BYTES = 1024 * 1024;

    private MediaMuxerHelper() {
    }

    public static void muxVideoAndAudio(
            @NonNull File videoFile,
            @NonNull File audioFile,
            @NonNull FileDescriptor outputFd
    ) throws IOException {
        MediaExtractor videoExtractor = new MediaExtractor();
        MediaExtractor audioExtractor = new MediaExtractor();
        MediaMuxer muxer = null;
        boolean muxerStarted = false;

        try {
            videoExtractor.setDataSource(videoFile.getAbsolutePath());
            audioExtractor.setDataSource(audioFile.getAbsolutePath());

            int videoTrackSrc = selectTrack(videoExtractor, "video/");
            int audioTrackSrc = selectTrack(audioExtractor, "audio/");
            if (videoTrackSrc < 0) {
                throw new IOException("No video track found in stream.");
            }
            if (audioTrackSrc < 0) {
                throw new IOException("No audio track found in companion stream.");
            }

            muxer = new MediaMuxer(outputFd, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);

            videoExtractor.selectTrack(videoTrackSrc);
            MediaFormat videoFormat = videoExtractor.getTrackFormat(videoTrackSrc);
            int videoTrackDst = muxer.addTrack(videoFormat);

            audioExtractor.selectTrack(audioTrackSrc);
            MediaFormat audioFormat = audioExtractor.getTrackFormat(audioTrackSrc);
            int audioTrackDst = muxer.addTrack(audioFormat);

            muxer.start();
            muxerStarted = true;

            ByteBuffer buffer = ByteBuffer.allocate(SAMPLE_BUFFER_BYTES);
            MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();

            copyTrackSamples(videoExtractor, muxer, videoTrackDst, buffer, info);
            copyTrackSamples(audioExtractor, muxer, audioTrackDst, buffer, info);
        } finally {
            if (muxer != null) {
                try {
                    if (muxerStarted) {
                        muxer.stop();
                    }
                } catch (Exception ignored) {
                }
                try {
                    muxer.release();
                } catch (Exception ignored) {
                }
            }
            videoExtractor.release();
            audioExtractor.release();
        }
    }

    private static int selectTrack(MediaExtractor extractor, String prefix) {
        int count = extractor.getTrackCount();
        for (int i = 0; i < count; i++) {
            MediaFormat format = extractor.getTrackFormat(i);
            String mime = format.getString(MediaFormat.KEY_MIME);
            if (mime != null && mime.startsWith(prefix)) {
                return i;
            }
        }
        return -1;
    }

    private static void copyTrackSamples(
            MediaExtractor extractor,
            MediaMuxer muxer,
            int dstTrackIndex,
            ByteBuffer buffer,
            MediaCodec.BufferInfo info
    ) {
        while (true) {
            buffer.clear();
            int sampleSize = extractor.readSampleData(buffer, 0);
            if (sampleSize < 0) {
                break;
            }
            info.offset = 0;
            info.size = sampleSize;
            info.presentationTimeUs = Math.max(0L, extractor.getSampleTime());
            //noinspection WrongConstant
            info.flags = extractor.getSampleFlags();
            muxer.writeSampleData(dstTrackIndex, buffer, info);
            extractor.advance();
        }
    }
}
