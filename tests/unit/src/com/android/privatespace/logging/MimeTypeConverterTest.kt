/*
 * Copyright (C) 2025 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.privatespace.logging

import android.multiuser.Flags
import android.platform.test.annotations.RequiresFlagsEnabled
import android.platform.test.flag.junit.CheckFlagsRule
import android.platform.test.flag.junit.DeviceFlagsValueProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.privatespace.PrivateSpaceStatsLog
import kotlin.test.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RequiresFlagsEnabled(Flags.FLAG_ENABLE_MOVING_CONTENT_INTO_PRIVATE_SPACE)
@RunWith(AndroidJUnit4::class)
class MimeTypeConverterTest {
    @get:Rule val checkFlagsRule: CheckFlagsRule = DeviceFlagsValueProvider.createCheckFlagsRule()

    // Test constants for cleaner assertions
    private val unknown =
        PrivateSpaceStatsLog
            .PRIVATE_SPACE_MOVE_CONTENT_EVENT__SUCCESS_FILE_MIME_TYPES__MIME_TYPE_CATEGORY_UNKNOWN
    private val image =
        PrivateSpaceStatsLog
            .PRIVATE_SPACE_MOVE_CONTENT_EVENT__SUCCESS_FILE_MIME_TYPES__MIME_TYPE_CATEGORY_IMAGE
    private val video =
        PrivateSpaceStatsLog
            .PRIVATE_SPACE_MOVE_CONTENT_EVENT__SUCCESS_FILE_MIME_TYPES__MIME_TYPE_CATEGORY_VIDEO
    private val audio =
        PrivateSpaceStatsLog
            .PRIVATE_SPACE_MOVE_CONTENT_EVENT__SUCCESS_FILE_MIME_TYPES__MIME_TYPE_CATEGORY_AUDIO
    private val text =
        PrivateSpaceStatsLog
            .PRIVATE_SPACE_MOVE_CONTENT_EVENT__SUCCESS_FILE_MIME_TYPES__MIME_TYPE_CATEGORY_TEXT
    private val pdf =
        PrivateSpaceStatsLog
            .PRIVATE_SPACE_MOVE_CONTENT_EVENT__SUCCESS_FILE_MIME_TYPES__MIME_TYPE_CATEGORY_PDF
    private val octetStream =
        PrivateSpaceStatsLog
            .PRIVATE_SPACE_MOVE_CONTENT_EVENT__SUCCESS_FILE_MIME_TYPES__MIME_TYPE_CATEGORY_GENERIC_OCTET_STREAM
    private val application =
        PrivateSpaceStatsLog
            .PRIVATE_SPACE_MOVE_CONTENT_EVENT__SUCCESS_FILE_MIME_TYPES__MIME_TYPE_CATEGORY_APPLICATION
    private val others =
        PrivateSpaceStatsLog
            .PRIVATE_SPACE_MOVE_CONTENT_EVENT__SUCCESS_FILE_MIME_TYPES__MIME_TYPE_CATEGORY_OTHERS

    @Test
    fun getMimeTypeCategory_withNullInput_returnsUnknown() {
        assertEquals(unknown, MimeTypeConverter.getMimeTypeCategory(null))
    }

    @Test
    fun getMimeTypeCategory_withEmptyInput_returnsUnknown() {
        assertEquals(unknown, MimeTypeConverter.getMimeTypeCategory(""))
    }

    @Test
    fun getMimeTypeCategory_withBlankInput_returnsUnknown() {
        assertEquals(unknown, MimeTypeConverter.getMimeTypeCategory("   "))
    }

    @Test
    fun getMimeTypeCategory_withImageMimeTypes_returnsImage() {
        assertEquals(image, MimeTypeConverter.getMimeTypeCategory("image/jpeg"))
        assertEquals(image, MimeTypeConverter.getMimeTypeCategory("image/png"))
        assertEquals(image, MimeTypeConverter.getMimeTypeCategory("image/gif"))
        assertEquals(image, MimeTypeConverter.getMimeTypeCategory("image/webp"))
        assertEquals(image, MimeTypeConverter.getMimeTypeCategory("image/customimagetype"))
    }

    @Test
    fun getMimeTypeCategory_withUppercaseImageMimeType_returnsImage() {
        assertEquals(image, MimeTypeConverter.getMimeTypeCategory("IMAGE/JPEG"))
    }

    @Test
    fun getMimeTypeCategory_withVideoMimeTypes_returnsVideo() {
        assertEquals(video, MimeTypeConverter.getMimeTypeCategory("video/mp4"))
        assertEquals(video, MimeTypeConverter.getMimeTypeCategory("video/webm"))
        assertEquals(video, MimeTypeConverter.getMimeTypeCategory("video/customvideotype"))
    }

    @Test
    fun getMimeTypeCategory_withUppercaseVideoMimeType_returnsVideo() {
        assertEquals(video, MimeTypeConverter.getMimeTypeCategory("VIDEO/MP4"))
    }

    @Test
    fun getMimeTypeCategory_withAudioMimeTypes_returnsAudio() {
        assertEquals(audio, MimeTypeConverter.getMimeTypeCategory("audio/mpeg"))
        assertEquals(audio, MimeTypeConverter.getMimeTypeCategory("audio/wav"))
        assertEquals(audio, MimeTypeConverter.getMimeTypeCategory("audio/ogg"))
        assertEquals(audio, MimeTypeConverter.getMimeTypeCategory("audio/customaudiotype"))
    }

    @Test
    fun getMimeTypeCategory_withTextMimeTypes_returnsText() {
        assertEquals(text, MimeTypeConverter.getMimeTypeCategory("text/plain"))
        assertEquals(text, MimeTypeConverter.getMimeTypeCategory("text/html"))
        assertEquals(text, MimeTypeConverter.getMimeTypeCategory("text/css"))
        assertEquals(text, MimeTypeConverter.getMimeTypeCategory("text/customtexttype"))
    }

    @Test
    fun getMimeTypeCategory_withPdfMimeType_returnsPdf() {
        assertEquals(pdf, MimeTypeConverter.getMimeTypeCategory("application/pdf"))
    }

    @Test
    fun getMimeTypeCategory_withUppercasePdfMimeType_returnsPdf() {
        assertEquals(pdf, MimeTypeConverter.getMimeTypeCategory("APPLICATION/PDF"))
    }

    @Test
    fun getMimeTypeCategory_withOctetStreamMimeType_returnsGenericOctetStream() {
        assertEquals(octetStream, MimeTypeConverter.getMimeTypeCategory("application/octet-stream"))
    }

    @Test
    fun getMimeTypeCategory_withGenericApplicationMimeTypes_returnsApplication() {
        assertEquals(application, MimeTypeConverter.getMimeTypeCategory("application/zip"))
        assertEquals(application, MimeTypeConverter.getMimeTypeCategory("application/json"))
        assertEquals(application, MimeTypeConverter.getMimeTypeCategory("application/vnd.ms-excel"))
        assertEquals(
            application,
            MimeTypeConverter.getMimeTypeCategory("application/customapplicationtype"),
        )
    }

    @Test
    fun getMimeTypeCategory_withUncategorizedMimeTypes_returnsOthers() {
        assertEquals(others, MimeTypeConverter.getMimeTypeCategory("font/woff2"))
        assertEquals(others, MimeTypeConverter.getMimeTypeCategory("model/gltf-binary"))
        assertEquals(others, MimeTypeConverter.getMimeTypeCategory("example/custom-type"))
    }
}
