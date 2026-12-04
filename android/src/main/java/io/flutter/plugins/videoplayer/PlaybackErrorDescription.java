// Copyright 2013 The Flutter Authors
// Use of this source code is governed by a BSD-style license that can be
// found in the LICENSE file.

package io.flutter.plugins.videoplayer;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.OptIn;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.datasource.HttpDataSource;
import androidx.media3.exoplayer.mediacodec.MediaCodecDecoderException;
import androidx.media3.exoplayer.mediacodec.MediaCodecInfo;
import androidx.media3.exoplayer.mediacodec.MediaCodecRenderer;

/**
 * STAGE patch: the message sent to Dart for a player error. Keeps the upstream text first, then
 * appends ExoPlayer's error code, the HTTP status, the decoder name and the cause chain, all of
 * which upstream drops.
 *
 * <p>Format: {@code Video player had error <exception> | code=<name> [| http=<status>] [|
 * decoder=<name>] | cause=<Type: message> <- <Type: message>...}
 */
final class PlaybackErrorDescription {
  private static final String PREFIX = "Video player had error ";
  private static final int MAX_CAUSES = 4;
  private static final int MAX_CAUSE_MESSAGE_LENGTH = 160;

  private PlaybackErrorDescription() {}

  @NonNull
  static String of(@NonNull PlaybackException error) {
    StringBuilder description = new StringBuilder(PREFIX).append(error);
    description.append(" | code=").append(error.getErrorCodeName());
    Integer httpStatus = httpStatus(error);
    if (httpStatus != null) {
      description.append(" | http=").append(httpStatus);
    }
    String decoder = decoderName(error);
    if (decoder != null) {
      description.append(" | decoder=").append(decoder);
    }
    description.append(" | cause=").append(causes(error));
    return description.toString();
  }

  @OptIn(markerClass = UnstableApi.class)
  @Nullable
  private static Integer httpStatus(@NonNull Throwable error) {
    for (Throwable cause = error; cause != null; cause = cause.getCause()) {
      if (cause instanceof HttpDataSource.InvalidResponseCodeException) {
        return ((HttpDataSource.InvalidResponseCodeException) cause).responseCode;
      }
    }
    return null;
  }

  @OptIn(markerClass = UnstableApi.class)
  @Nullable
  private static String decoderName(@NonNull Throwable error) {
    for (Throwable cause = error; cause != null; cause = cause.getCause()) {
      MediaCodecInfo codecInfo = null;
      if (cause instanceof MediaCodecDecoderException) {
        codecInfo = ((MediaCodecDecoderException) cause).codecInfo;
      } else if (cause instanceof MediaCodecRenderer.DecoderInitializationException) {
        codecInfo = ((MediaCodecRenderer.DecoderInitializationException) cause).codecInfo;
      }
      if (codecInfo != null) {
        return codecInfo.name;
      }
    }
    return null;
  }

  @NonNull
  private static String causes(@NonNull Throwable error) {
    StringBuilder causes = new StringBuilder();
    int count = 0;
    for (Throwable cause = error.getCause();
        cause != null && count < MAX_CAUSES;
        cause = cause.getCause(), count++) {
      if (count > 0) {
        causes.append(" <- ");
      }
      causes.append(cause.getClass().getSimpleName());
      String message = cause.getMessage();
      if (message != null && !message.isEmpty()) {
        causes
            .append(": ")
            .append(
                message.length() > MAX_CAUSE_MESSAGE_LENGTH
                    ? message.substring(0, MAX_CAUSE_MESSAGE_LENGTH)
                    : message);
      }
    }
    return count == 0 ? "none" : causes.toString();
  }
}
