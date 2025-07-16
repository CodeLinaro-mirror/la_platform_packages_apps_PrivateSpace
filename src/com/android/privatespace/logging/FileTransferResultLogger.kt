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
 * A utility object for logging the results of file transfer operations to the Private Space. It
 * handles logging for success, partial success, and failure scenarios to PrivateSpaceStatsLog.
 */
object FileTransferResultLogger {

    /**
     * Logs a file transfer event that was either a complete success or a partial success.
     *
     * A transfer is considered a complete success if all selected files were moved without error.
     * It is a partial success if some files were moved, but others failed.
     *
     * @param operationType The type of operation (move or copy).
     * @param filesSelectedCount The total number of files the user initially selected to move.
     * @param filesLoggingDetails An object containing details about the successful and failed
     *   files, including counts, sizes, and MIME types.
     */
    fun logTransferSuccessOrPartialSuccess(
        operationType: Int,
        filesSelectedCount: Int,
        filesLoggingDetails: FilesLoggingDetails,
    ) {
        val isFullTransferSuccess = filesLoggingDetails.failedFileDetails.isEmpty()
        val transferResult =
            if (isFullTransferSuccess) {
                PrivateSpaceStatsLog
                    .PRIVATE_SPACE_MOVE_CONTENT_EVENT__TRANSFER_RESULT__TRANSFER_RESULT_SUCCESS
            } else {
                PrivateSpaceStatsLog
                    .PRIVATE_SPACE_MOVE_CONTENT_EVENT__TRANSFER_RESULT__TRANSFER_RESULT_PARTIAL_SUCCESS
            }

        val totalFailureFilesSizeBucket =
            if (isFullTransferSuccess) 0
            else FileSizeBucketConverter.getFileSizeBucket(filesLoggingDetails.totalFailedFilesSize)
        PrivateSpaceStatsLog.write(
            PrivateSpaceStatsLog.PRIVATE_SPACE_MOVE_CONTENT_EVENT,
            operationType,
            filesSelectedCount,
            /* transfer_result */ transferResult,
            /* files_success_count */ filesLoggingDetails.successFileMimeTypes.size,
            /* files_failure_count */ filesLoggingDetails.failedFileDetails.size,
            /* total_success_files_size_bucket */ FileSizeBucketConverter.getFileSizeBucket(
                filesLoggingDetails.totalSuccessFilesSize
            ),
            /* total_failure_files_size_bucket */ totalFailureFilesSizeBucket,
            /* failed_file_error_codes */ filesLoggingDetails.failedFileDetails
                .map { it.errorCode }
                .toIntArray(),
            /* failed_file_mime_types */
            filesLoggingDetails.failedFileDetails
                .map { MimeTypeConverter.getMimeTypeCategory(it.mimeType) }
                .toIntArray(),
            /* success_file_mime_types */
            filesLoggingDetails.successFileMimeTypes
                .map { MimeTypeConverter.getMimeTypeCategory(it) }
                .toIntArray(),
            /* notification_event */ 0,
            // TODO(b/400696164): Implement duration calculation.
            /* duration_ms */ 0,
        )
    }

    /**
     * Logs a file transfer event that failed completely, where no files were successfully moved.
     *
     * @param operationType The type of operation (move or copy).
     * @param filesSelectedCount The total number of files the user initially selected to move.
     * @param totalBytes The total size of all files that were intended to be moved.
     */
    fun logTransferFailure(operationType: Int, filesSelectedCount: Int, totalBytes: Long) {
        PrivateSpaceStatsLog.write(
            PrivateSpaceStatsLog.PRIVATE_SPACE_MOVE_CONTENT_EVENT,
            operationType,
            filesSelectedCount,
            /* transfer_result */ PrivateSpaceStatsLog
                .PRIVATE_SPACE_MOVE_CONTENT_EVENT__TRANSFER_RESULT__TRANSFER_RESULT_FAILURE,
            /* files_success_count */ 0,
            /* files_failure_count */ filesSelectedCount,
            /* total_success_files_size_bucket */ 0,
            /* total_failure_files_size_bucket */ FileSizeBucketConverter.getFileSizeBucket(
                totalBytes
            ),
            /* failed_file_error_codes */ null,
            /* failed_file_mime_types */ null,
            /* success_file_mime_types */ null,
            /* notification_event */ 0,
            /* duration_ms */ 0,
        )
    }
}
