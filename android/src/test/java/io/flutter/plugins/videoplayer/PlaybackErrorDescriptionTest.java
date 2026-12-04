// Copyright 2013 The Flutter Authors
// Use of this source code is governed by a BSD-style license that can be
// found in the LICENSE file.

package io.flutter.plugins.videoplayer;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.net.Uri;
import androidx.media3.common.PlaybackException;
import androidx.media3.datasource.DataSpec;
import androidx.media3.datasource.HttpDataSource;
import androidx.media3.exoplayer.mediacodec.MediaCodecDecoderException;
import androidx.media3.exoplayer.mediacodec.MediaCodecInfo;
import java.io.IOException;
import java.net.UnknownHostException;
import java.util.Collections;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

@RunWith(RobolectricTestRunner.class)
public class PlaybackErrorDescriptionTest {
  private static final DataSpec DATA_SPEC =
      new DataSpec(Uri.parse("https://cdn.example.test/video/720p.m3u8"));

  @Test
  public void keepsTheOriginalMessageFirst() {
    PlaybackException error =
        new PlaybackException("Source error", null, PlaybackException.ERROR_CODE_IO_UNSPECIFIED);

    String description = PlaybackErrorDescription.of(error);

    assertTrue(description.startsWith("Video player had error " + error));
    assertTrue(description.contains(" | code=ERROR_CODE_IO_UNSPECIFIED"));
  }

  @Test
  public void reportsTheHttpStatusOfABadResponse() {
    HttpDataSource.InvalidResponseCodeException forbidden =
        new HttpDataSource.InvalidResponseCodeException(
            403, "Forbidden", null, Collections.emptyMap(), DATA_SPEC, new byte[0]);
    PlaybackException error =
        new PlaybackException(
            "Source error", forbidden, PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS);

    String description = PlaybackErrorDescription.of(error);

    assertTrue(description.contains(" | code=ERROR_CODE_IO_BAD_HTTP_STATUS"));
    assertTrue(description.contains(" | http=403"));
    assertTrue(description.contains("InvalidResponseCodeException"));
  }

  @Test
  public void reportsANetworkFailureWithoutAnHttpStatus() {
    HttpDataSource.HttpDataSourceException offline =
        new HttpDataSource.HttpDataSourceException(
            new UnknownHostException("cdn.example.test"),
            DATA_SPEC,
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
            HttpDataSource.HttpDataSourceException.TYPE_OPEN);
    PlaybackException error =
        new PlaybackException(
            "Source error", offline, PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED);

    String description = PlaybackErrorDescription.of(error);

    assertTrue(description.contains(" | code=ERROR_CODE_IO_NETWORK_CONNECTION_FAILED"));
    assertFalse(description.contains(" | http="));
    assertTrue(description.contains("UnknownHostException: cdn.example.test"));
  }

  @Test
  public void namesTheDecoderThatFailed() {
    MediaCodecInfo codec =
        MediaCodecInfo.newInstance(
            "c2.mtk.hevc.decoder",
            "video/hevc",
            "video/hevc",
            null,
            true,
            false,
            true,
            false,
            false);
    MediaCodecDecoderException decoderError =
        new MediaCodecDecoderException(new IllegalStateException("codec error"), codec);
    PlaybackException error =
        new PlaybackException(
            "MediaCodecVideoRenderer error",
            decoderError,
            PlaybackException.ERROR_CODE_DECODING_FAILED);

    String description = PlaybackErrorDescription.of(error);

    assertTrue(description.contains(" | code=ERROR_CODE_DECODING_FAILED"));
    assertTrue(description.contains(" | decoder=c2.mtk.hevc.decoder"));
  }

  @Test
  public void listsAtMostFourCauses() {
    Throwable cause = new IOException("root");
    for (int i = 0; i < 6; i++) {
      cause = new IOException("level " + i, cause);
    }
    PlaybackException error =
        new PlaybackException("Source error", cause, PlaybackException.ERROR_CODE_IO_UNSPECIFIED);

    String description = PlaybackErrorDescription.of(error);
    String causes = description.substring(description.indexOf(" | cause="));

    assertEquals(4, causes.split(" <- ").length);
  }
}
