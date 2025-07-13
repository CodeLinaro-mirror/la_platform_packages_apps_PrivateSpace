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
import android.os.statsd.privatespace.FileSizeBucket
import android.os.statsd.privatespace.MimeTypeCategory
import android.os.statsd.privatespace.NotificationEventType
import android.os.statsd.privatespace.OperationType
import android.os.statsd.privatespace.TransferErrorCode
import android.os.statsd.privatespace.TransferResult
import android.platform.test.annotations.RequiresFlagsEnabled
import android.util.StatsEvent
import android.util.StatsEventTestUtils
import android.util.StatsLog
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.dx.mockito.inline.extended.ExtendedMockito
import com.android.dx.mockito.inline.extended.ExtendedMockito.mockitoSession
import com.android.privatespace.PrivateSpaceMoveContentEvent.RepeatedFailedFileDetails
import com.android.privatespace.PrivateSpaceStatsLog
import com.android.privatespace.PrivatespaceExtensionAtoms
import com.google.common.truth.Truth.assertThat
import com.google.protobuf.ExtensionRegistryLite
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.Captor
import org.mockito.MockitoSession
import org.mockito.kotlin.argumentCaptor

@RequiresFlagsEnabled(Flags.FLAG_ENABLE_MOVING_CONTENT_INTO_PRIVATE_SPACE)
@RunWith(AndroidJUnit4::class)
class FileTransferResultLoggerTest {

    @Captor val statsEventCaptor = argumentCaptor<StatsEvent>()

    private val registry = ExtensionRegistryLite.newInstance()

    private lateinit var mockitoSession: MockitoSession

    @Before
    fun setUp() {
        mockitoSession = mockitoSession().mockStatic(StatsLog::class.java).startMocking()
        registry.add(PrivatespaceExtensionAtoms.privateSpaceMoveContentEvent)
    }

    @After
    fun tearDown() {
        mockitoSession.finishMocking()
    }

    @Test
    fun logTransferSuccessOrPartialSuccess_success_singleFile() {
        val filesLoggingDetails = FilesLoggingDetails()
        filesLoggingDetails.addSuccessFilesDetails(sizeBytes = 1111, mimeType = "image/jpeg")

        FileTransferResultLogger.logTransferSuccessOrPartialSuccess(
            operationType =
                PrivateSpaceStatsLog
                    .PRIVATE_SPACE_MOVE_CONTENT_EVENT__OPERATION_TYPE__OPERATION_MOVE,
            1,
            filesLoggingDetails,
        )

        ExtendedMockito.verify { StatsLog.write(statsEventCaptor.capture()) }
        val atom = StatsEventTestUtils.convertToAtom(statsEventCaptor.firstValue, registry)
        assertThat(atom.hasExtension(PrivatespaceExtensionAtoms.privateSpaceMoveContentEvent))
            .isTrue()
        val event = atom.getExtension(PrivatespaceExtensionAtoms.privateSpaceMoveContentEvent)

        assertThat(event.operationType).isEqualTo(OperationType.OPERATION_MOVE)
        assertThat(event.transferResult).isEqualTo(TransferResult.TRANSFER_RESULT_SUCCESS)
        assertThat(event.filesSelectedCount).isEqualTo(1)
        assertThat(event.filesSuccessCount).isEqualTo(1)
        assertThat(event.totalSuccessFilesSizeBucket).isEqualTo(FileSizeBucket.FILE_SIZE_1_TO_10_KB)
        assertThat(event.successFileMimeTypesList)
            .containsExactly(MimeTypeCategory.MIME_TYPE_CATEGORY_IMAGE)

        // Assert other fields are not set
        assertThat(event.filesFailureCount).isEqualTo(0)
        assertThat(event.totalFailureFilesSizeBucket).isEqualTo(FileSizeBucket.FILE_SIZE_UNKNOWN)
        assertThat(event.repeatedFailedFileDetails)
            .isEqualTo(RepeatedFailedFileDetails.getDefaultInstance())
        assertThat(event.notificationEvent)
            .isEqualTo(NotificationEventType.NOTIFICATION_EVENT_TYPE_UNKNOWN)
        assertThat(event.durationMs).isEqualTo(0)
    }

    @Test
    fun logTransferSuccessOrPartialSuccess_success_multipleFiles() {
        val filesLoggingDetails = FilesLoggingDetails()
        filesLoggingDetails.addSuccessFilesDetails(sizeBytes = 2000, mimeType = "image/png")
        filesLoggingDetails.addSuccessFilesDetails(sizeBytes = 15000, mimeType = "video/mp4")
        filesLoggingDetails.addSuccessFilesDetails(sizeBytes = 300000, mimeType = "audio/mp3")

        FileTransferResultLogger.logTransferSuccessOrPartialSuccess(
            operationType =
                PrivateSpaceStatsLog
                    .PRIVATE_SPACE_MOVE_CONTENT_EVENT__OPERATION_TYPE__OPERATION_COPY,
            3,
            filesLoggingDetails,
        )

        ExtendedMockito.verify { StatsLog.write(statsEventCaptor.capture()) }
        val atom = StatsEventTestUtils.convertToAtom(statsEventCaptor.firstValue, registry)
        val event = atom.getExtension(PrivatespaceExtensionAtoms.privateSpaceMoveContentEvent)

        assertThat(event.operationType).isEqualTo(OperationType.OPERATION_COPY)
        assertThat(event.transferResult).isEqualTo(TransferResult.TRANSFER_RESULT_SUCCESS)
        assertThat(event.filesSelectedCount).isEqualTo(3)
        assertThat(event.filesSuccessCount).isEqualTo(3)
        assertThat(event.totalSuccessFilesSizeBucket)
            .isEqualTo(
                FileSizeBucket.FILE_SIZE_100_TO_500_KB
            ) // 2000 + 15000 + 300000 = 317000 bytes
        assertThat(event.successFileMimeTypesList)
            .containsExactly(
                MimeTypeCategory.MIME_TYPE_CATEGORY_IMAGE,
                MimeTypeCategory.MIME_TYPE_CATEGORY_VIDEO,
                MimeTypeCategory.MIME_TYPE_CATEGORY_AUDIO,
            )
            .inOrder()

        // Assert other fields are not set
        assertThat(event.filesFailureCount).isEqualTo(0)
        assertThat(event.totalFailureFilesSizeBucket).isEqualTo(FileSizeBucket.FILE_SIZE_UNKNOWN)
        assertThat(event.repeatedFailedFileDetails)
            .isEqualTo(RepeatedFailedFileDetails.getDefaultInstance())
        assertThat(event.notificationEvent)
            .isEqualTo(NotificationEventType.NOTIFICATION_EVENT_TYPE_UNKNOWN)
        assertThat(event.durationMs).isEqualTo(0)
    }

    @Test
    fun logTransferSuccessOrPartialSuccess_partialSuccess() {
        val filesLoggingDetails = FilesLoggingDetails()
        // Success
        filesLoggingDetails.addSuccessFilesDetails(sizeBytes = 5000, mimeType = "image/gif")
        filesLoggingDetails.addSuccessFilesDetails(sizeBytes = 25000, mimeType = "application/pdf")
        // Failure
        filesLoggingDetails.addFailedFilesDetails(
            sizeBytes = 100000,
            mimeType = "video/quicktime",
            errorCode = TransferErrorCode.TRANSFER_ERROR_REMOVE_ORIGINAL_FILE_VALUE,
        )

        FileTransferResultLogger.logTransferSuccessOrPartialSuccess(
            operationType =
                PrivateSpaceStatsLog
                    .PRIVATE_SPACE_MOVE_CONTENT_EVENT__OPERATION_TYPE__OPERATION_MOVE,
            3, // 2 success + 1 failure
            filesLoggingDetails,
        )

        ExtendedMockito.verify { StatsLog.write(statsEventCaptor.capture()) }
        val atom = StatsEventTestUtils.convertToAtom(statsEventCaptor.firstValue, registry)
        val event = atom.getExtension(PrivatespaceExtensionAtoms.privateSpaceMoveContentEvent)

        // Assert primary fields
        assertThat(event.transferResult)
            // TODO(b/400696164): fix typo
            .isEqualTo(TransferResult.TRANSFER_RESULT_PARTIAL_SUCCESS)
        assertThat(event.filesSelectedCount).isEqualTo(3)

        // Assert success fields
        assertThat(event.filesSuccessCount).isEqualTo(2)
        assertThat(event.totalSuccessFilesSizeBucket)
            .isEqualTo(FileSizeBucket.FILE_SIZE_10_TO_100_KB) // 5000 + 25000 = 30000 bytes
        assertThat(event.successFileMimeTypesList)
            .containsExactly(
                MimeTypeCategory.MIME_TYPE_CATEGORY_IMAGE,
                MimeTypeCategory.MIME_TYPE_CATEGORY_PDF,
            )
            .inOrder()

        // Assert failure fields
        assertThat(event.filesFailureCount).isEqualTo(1)
        assertThat(event.totalFailureFilesSizeBucket)
            .isEqualTo(FileSizeBucket.FILE_SIZE_10_TO_100_KB)
        assertThat(event.repeatedFailedFileDetails.failedFileDetailsList).hasSize(1)
        val failedDetail = event.repeatedFailedFileDetails.getFailedFileDetails(0)
        assertThat(failedDetail.errorCode)
            .isEqualTo(TransferErrorCode.TRANSFER_ERROR_REMOVE_ORIGINAL_FILE)
        assertThat(failedDetail.fileMimeType).isEqualTo(MimeTypeCategory.MIME_TYPE_CATEGORY_VIDEO)
    }

    @Test
    fun logTransferFailure() {
        val fileSelectedCount = 5

        FileTransferResultLogger.logTransferFailure(
            operationType =
                PrivateSpaceStatsLog
                    .PRIVATE_SPACE_MOVE_CONTENT_EVENT__OPERATION_TYPE__OPERATION_MOVE,
            fileSelectedCount,
            12345,
        )

        ExtendedMockito.verify { StatsLog.write(statsEventCaptor.capture()) }
        val atom = StatsEventTestUtils.convertToAtom(statsEventCaptor.firstValue, registry)
        assertThat(atom.hasExtension(PrivatespaceExtensionAtoms.privateSpaceMoveContentEvent))
            .isTrue()
        val privateSpaceMoveContentEvent =
            atom.getExtension(PrivatespaceExtensionAtoms.privateSpaceMoveContentEvent)

        assertThat(privateSpaceMoveContentEvent.operationType)
            .isEqualTo(OperationType.OPERATION_MOVE)
        assertThat(privateSpaceMoveContentEvent.transferResult)
            .isEqualTo(TransferResult.TRANSFER_RESULT_FAILURE)
        assertThat(privateSpaceMoveContentEvent.filesSelectedCount).isEqualTo(fileSelectedCount)
        assertThat(privateSpaceMoveContentEvent.filesFailureCount).isEqualTo(fileSelectedCount)
        assertThat(privateSpaceMoveContentEvent.totalFailureFilesSizeBucket)
            .isEqualTo(FileSizeBucket.FILE_SIZE_10_TO_100_KB)

        // Assert other fields are not set
        assertThat(privateSpaceMoveContentEvent.filesSuccessCount).isEqualTo(0)
        assertThat(privateSpaceMoveContentEvent.totalSuccessFilesSizeBucket)
            .isEqualTo(FileSizeBucket.FILE_SIZE_UNKNOWN)
        assertThat(privateSpaceMoveContentEvent.repeatedFailedFileDetails)
            .isEqualTo(RepeatedFailedFileDetails.getDefaultInstance())
        assertThat(privateSpaceMoveContentEvent.successFileMimeTypesList).isEmpty()
        assertThat(privateSpaceMoveContentEvent.notificationEvent)
            .isEqualTo(NotificationEventType.NOTIFICATION_EVENT_TYPE_UNKNOWN)
        assertThat(privateSpaceMoveContentEvent.durationMs).isEqualTo(0)
    }
}
