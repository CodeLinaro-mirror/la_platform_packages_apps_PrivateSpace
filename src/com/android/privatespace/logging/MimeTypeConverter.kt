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

import com.android.privatespace.PrivateSpaceStatsLog

/**
 * A utility object to convert a file's MIME type string into a predefined category.
 *
 * This is used for logging and analytics to group files by their general type (e.g., Image, Video,
 * Audio) rather than their specific format.
 */
object MimeTypeConverter {
    /**
     * Takes a MIME type string and returns an integer constant representing the general file
     * category.
     *
     * It handles broad categories like image/..., video/..., and audio/..., as well as specific
     * common types like `application/pdf`. The matching is case-insensitive.
     *
     * @param mimeType The MIME type string, which can be null (e.g., from
     *   `ContentResolver.getType()`).
     * @return An integer constant from [PrivateSpaceStatsLog] that represents the MIME type
     *   category. Returns `MIME_TYPE_CATEGORY_UNKNOWN` for null or blank input.
     */
    fun getMimeTypeCategory(mimeType: String?): Int {
        if (mimeType.isNullOrBlank()) {
            return PrivateSpaceStatsLog
                .PRIVATE_SPACE_MOVE_CONTENT_EVENT__SUCCESS_FILE_MIME_TYPES__MIME_TYPE_CATEGORY_UNKNOWN
        }
        return when {
            mimeType.startsWith("image/", ignoreCase = true) ->
                PrivateSpaceStatsLog
                    .PRIVATE_SPACE_MOVE_CONTENT_EVENT__SUCCESS_FILE_MIME_TYPES__MIME_TYPE_CATEGORY_IMAGE

            mimeType.startsWith("video/", ignoreCase = true) ->
                PrivateSpaceStatsLog
                    .PRIVATE_SPACE_MOVE_CONTENT_EVENT__SUCCESS_FILE_MIME_TYPES__MIME_TYPE_CATEGORY_VIDEO

            mimeType.startsWith("audio/", ignoreCase = true) ->
                PrivateSpaceStatsLog
                    .PRIVATE_SPACE_MOVE_CONTENT_EVENT__SUCCESS_FILE_MIME_TYPES__MIME_TYPE_CATEGORY_AUDIO

            mimeType.startsWith("text/", ignoreCase = true) ->
                PrivateSpaceStatsLog
                    .PRIVATE_SPACE_MOVE_CONTENT_EVENT__SUCCESS_FILE_MIME_TYPES__MIME_TYPE_CATEGORY_TEXT

            // Specific, common application types
            mimeType.equals("application/pdf", ignoreCase = true) ->
                PrivateSpaceStatsLog
                    .PRIVATE_SPACE_MOVE_CONTENT_EVENT__SUCCESS_FILE_MIME_TYPES__MIME_TYPE_CATEGORY_PDF

            mimeType.equals("application/octet-stream", ignoreCase = true) ->
                PrivateSpaceStatsLog
                    .PRIVATE_SPACE_MOVE_CONTENT_EVENT__SUCCESS_FILE_MIME_TYPES__MIME_TYPE_CATEGORY_GENERIC_OCTET_STREAM

            // Other common application types
            mimeType.startsWith("application/", ignoreCase = true) ->
                PrivateSpaceStatsLog
                    .PRIVATE_SPACE_MOVE_CONTENT_EVENT__SUCCESS_FILE_MIME_TYPES__MIME_TYPE_CATEGORY_APPLICATION

            else ->
                PrivateSpaceStatsLog
                    .PRIVATE_SPACE_MOVE_CONTENT_EVENT__SUCCESS_FILE_MIME_TYPES__MIME_TYPE_CATEGORY_OTHERS
        }
    }
}
