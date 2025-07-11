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

import android.util.proto.ProtoOutputStream
import com.android.privatespace.PrivateSpaceStatsLog
import com.android.privatespace.logging.FilesLoggingDetails.FailedFileDetails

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
            /* repeated_failed_file_details */ serializeFailedFileDetails(
                filesLoggingDetails.failedFileDetails
            ),
            /* success_file_mime_types */ getSuccessMimeTypeCategories(
                filesLoggingDetails.successFileMimeTypes
            ),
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
            /* repeated_failed_file_details */ null,
            /* success_file_mime_types */ null,
            /* notification_event */ 0,
            /* duration_ms */ 0,
        )
    }

    /**
     * Converts a list of MIME type strings into an array of their corresponding integer categories.
     *
     * @param successFilesMimeTypes A list of MIME type strings for successfully transferred files.
     * @return An [IntArray] of MIME type categories, or null if the input list is empty.
     */
    private fun getSuccessMimeTypeCategories(successFilesMimeTypes: List<String>): IntArray? {
        return if (successFilesMimeTypes.isEmpty()) null
        else
            successFilesMimeTypes
                .stream()
                .mapToInt { mimeType -> MimeTypeConverter.getMimeTypeCategory(mimeType) }
                .toArray()
    }

    /**
     * Serializes a list of [FailedFileDetails] into a byte array using ProtoOutputStream. This is
     * necessary because there is no direct way to reference the nested atom definition.
     *
     * @param failedFileDetails The list of details for files that failed to transfer.
     * @return A [ByteArray] representing the serialized protobuf message, or null if the list is
     *   empty.
     */
    private fun serializeFailedFileDetails(failedFileDetails: List<FailedFileDetails>): ByteArray? {
        if (failedFileDetails.isEmpty()) {
            return null
        }
        val proto = ProtoOutputStream()
        failedFileDetails.forEach { details ->
            // Create the nested FailedFileDetails proto.
            val detailsProto = ProtoOutputStream()
            detailsProto.write(
                ProtoOutputStream.FIELD_COUNT_SINGLE or ProtoOutputStream.FIELD_TYPE_ENUM or 1,
                details.errorCode,
            )
            detailsProto.write(
                ProtoOutputStream.FIELD_COUNT_SINGLE or ProtoOutputStream.FIELD_TYPE_ENUM or 2,
                MimeTypeConverter.getMimeTypeCategory(details.mimeType),
            )
            // Add the nested proto as a repeated message field to the outer proto.
            proto.write(
                ProtoOutputStream.FIELD_COUNT_REPEATED or ProtoOutputStream.FIELD_TYPE_MESSAGE or 1,
                detailsProto.bytes,
            )
        }
        return proto.bytes
    }
}
