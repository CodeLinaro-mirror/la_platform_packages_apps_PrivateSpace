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

package com.android.privatespace

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.multiuser.Flags
import android.net.Uri
import android.os.Environment
import android.os.statsd.privatespace.TransferErrorCode
import android.os.statsd.privatespace.TransferResult
import android.platform.test.annotations.RequiresFlagsEnabled
import android.platform.test.flag.junit.CheckFlagsRule
import android.platform.test.flag.junit.DeviceFlagsValueProvider
import android.privatespace.TestUtils.Companion.getTestUris
import android.util.StatsEvent
import android.util.StatsEventTestUtils
import android.util.StatsLog
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.dx.mockito.inline.extended.ExtendedMockito
import com.android.dx.mockito.inline.extended.ExtendedMockito.mockitoSession
import com.android.privatespace.filetransfer.FileTransferService
import com.android.privatespace.filetransfer.IFileTransferStateRepository
import com.android.privatespace.filetransfer.TransferState
import com.google.common.truth.Truth.assertThat
import com.google.protobuf.ExtensionRegistryLite
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import org.junit.runner.RunWith
import org.mockito.Mock
import org.mockito.MockitoSession
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever
import org.mockito.quality.Strictness

@OptIn(ExperimentalCoroutinesApi::class)
@RequiresFlagsEnabled(Flags.FLAG_ENABLE_MOVING_CONTENT_INTO_PRIVATE_SPACE)
@RunWith(AndroidJUnit4::class)
class PrivateSpaceViewModelTest {

    @get:Rule val checkFlagsRule: CheckFlagsRule = DeviceFlagsValueProvider.createCheckFlagsRule()
    @get:Rule val mainDispatcherRule = MainDispatcherRule()
    private lateinit var privateSpaceViewModel: PrivateSpaceViewModel
    @Mock private lateinit var mockContext: Context
    @Mock private lateinit var mockContentResolver: ContentResolver
    @Mock private lateinit var mockStorageHelper: StorageHelper
    @Mock private lateinit var mockFileTransferStateRepository: IFileTransferStateRepository
    private val statsEventCaptor = argumentCaptor<StatsEvent>()
    private val registry = ExtensionRegistryLite.newInstance()

    private lateinit var mockitoSession: MockitoSession

    @Before
    fun setUp() {
        mockitoSession =
            mockitoSession()
                .initMocks(this)
                .strictness(Strictness.LENIENT)
                .mockStatic(StatsLog::class.java)
                .startMocking()
        whenever(mockStorageHelper.getAvailableDeviceStorage()).thenReturn(Long.MAX_VALUE)
        whenever(mockStorageHelper.calculateTotalSize(any(), any(), any())).thenReturn(1)
        whenever(mockContext.contentResolver).thenReturn(mockContentResolver)
        registry.add(PrivatespaceExtensionAtoms.privateSpaceMoveContentEvent)
        privateSpaceViewModel =
            PrivateSpaceViewModel(
                storageHelper = mockStorageHelper,
                fileTransferStateRepository = mockFileTransferStateRepository,
            )
    }

    @After
    fun tearDown() {
        mockitoSession.finishMocking()
    }

    @Test
    fun initialUiState() {
        assertThat(privateSpaceViewModel.uiState).isEqualTo(PrivateSpaceUiState.STARTED)
    }

    @Test
    fun validateSelectedFileLimits_moreThanAvailableDeviceStorage() {
        val mockAvailableDeviceStorage = 500_000_000L
        val mockTotalFilesSizeToBeTransferred =
            1_500_000_000L // More than the mockAvailableDeviceStorage value
        whenever(mockStorageHelper.calculateTotalSize(any(), any(), any()))
            .thenReturn(mockTotalFilesSizeToBeTransferred)
        whenever(mockStorageHelper.getAvailableDeviceStorage())
            .thenReturn(mockAvailableDeviceStorage)
        assertThat(privateSpaceViewModel.validateSelectedFileLimits(mockContext, getTestUris()))
            .isFalse()
        assertThat(privateSpaceViewModel.uiState)
            .isEqualTo(PrivateSpaceUiState.SHOW_NOT_ENOUGH_SPACE_DIALOG)
    }

    @Test
    fun validateSelectedFileLimits_moreThanTotalFileSizeLimits() {
        val aboveTotalLimitMockValue = 3_000_000_000L // Limit size is 2GB
        whenever(mockStorageHelper.calculateTotalSize(any(), any(), any()))
            .thenReturn(aboveTotalLimitMockValue)
        assertThat(privateSpaceViewModel.validateSelectedFileLimits(mockContext, getTestUris()))
            .isFalse()
        assertThat(privateSpaceViewModel.uiState)
            .isEqualTo(PrivateSpaceUiState.SHOW_ABOVE_FILE_SIZE_LIMITS_DIALOG)
    }

    @Test
    fun validateSelectedFileLimits_moreThanFilesCountLimit() {
        val selectedUris: List<Uri> = (1..101).map { i -> Uri.parse("content://authority/item/$i") }
        assertThat(privateSpaceViewModel.validateSelectedFileLimits(mockContext, selectedUris))
            .isFalse()
        assertThat(privateSpaceViewModel.uiState)
            .isEqualTo(PrivateSpaceUiState.SHOW_TOO_MANY_FILES_SELECTED_DIALOG)
    }

    @Test
    fun validateSelectedFileLimits_moreThanFilesCountLimit_noCallsToStorageHelper() {
        val selectedUris: List<Uri> = (1..101).map { i -> Uri.parse("content://authority/item/$i") }
        privateSpaceViewModel.validateSelectedFileLimits(mockContext, selectedUris)

        verifyNoInteractions(mockStorageHelper)
    }

    @Test
    fun validateSelectedFileLimits_moreThanAvailableDeviceStorage_logsEvent() {
        val mockAvailableDeviceStorage = 500_000_000L
        val mockTotalFilesSizeToBeTransferred =
            1_500_000_000L // More than the mockAvailableDeviceStorage value
        whenever(mockStorageHelper.calculateTotalSize(any(), any(), any()))
            .thenReturn(mockTotalFilesSizeToBeTransferred)
        whenever(mockStorageHelper.getAvailableDeviceStorage())
            .thenReturn(mockAvailableDeviceStorage)

        assertThat(privateSpaceViewModel.validateSelectedFileLimits(mockContext, getTestUris()))
            .isFalse()

        val event = getPrivateSpaceMoveContentStatsEvent()
        assertThat(event.transferResult).isEqualTo(TransferResult.TRANSFER_RESULT_FAILURE)
        assertThat(event.failedFileErrorCodesList)
            .isEqualTo(List(2) { TransferErrorCode.TRANSFER_ERROR_ABOVE_AVAILABLE_DEVICE_STORAGE })
    }

    @Test
    fun validateSelectedFileLimits_moreThanTotalFileSizeLimits_logsEvent() {
        val aboveTotalLimitMockValue = PrivateSpaceViewModel.MAXIMUM_TRANSFER_BYTES_ALLOWED * 2
        whenever(mockStorageHelper.calculateTotalSize(any(), any(), any()))
            .thenReturn(aboveTotalLimitMockValue)

        assertThat(privateSpaceViewModel.validateSelectedFileLimits(mockContext, getTestUris()))
            .isFalse()

        val event = getPrivateSpaceMoveContentStatsEvent()
        assertThat(event.transferResult).isEqualTo(TransferResult.TRANSFER_RESULT_FAILURE)
        assertThat(event.failedFileErrorCodesList)
            .isEqualTo(List(2) { TransferErrorCode.TRANSFER_ERROR_ABOVE_FILE_SIZE_LIMITS })
    }

    @Test
    fun validateSelectedFileLimits_moreThanFilesCountLimit_logsEvent() {
        val fileCountLimit = PrivateSpaceViewModel.MAXIMUM_NUMBER_OF_FILES_ALLOWED
        val selectedUris: List<Uri> =
            (1..fileCountLimit + 1).map { i -> Uri.parse("content://authority/item/$i") }
        assertThat(privateSpaceViewModel.validateSelectedFileLimits(mockContext, selectedUris))
            .isFalse()

        val event = getPrivateSpaceMoveContentStatsEvent()
        assertThat(event.transferResult).isEqualTo(TransferResult.TRANSFER_RESULT_FAILURE)
        assertThat(event.failedFileErrorCodesList)
            .isEqualTo(
                List(fileCountLimit + 1) {
                    TransferErrorCode.TRANSFER_ERROR_TOO_MANY_FILES_SELECTED
                }
            )
    }

    @Test
    fun validateSelectedFileLimits() {
        val uri = Uri.parse("content://authority/item/1")
        assertThat(privateSpaceViewModel.validateSelectedFileLimits(mockContext, listOf(uri)))
            .isTrue()
        assertThat(privateSpaceViewModel.uiState).isEqualTo(PrivateSpaceUiState.STARTED)
    }

    @Test
    fun validateSelectedFileLimits_multipleUris() {
        val selectedUris: List<Uri> = (1..10).map { i -> Uri.parse("content://authority/item/$i") }
        assertThat(privateSpaceViewModel.validateSelectedFileLimits(mockContext, selectedUris))
            .isTrue()
        assertThat(privateSpaceViewModel.uiState).isEqualTo(PrivateSpaceUiState.STARTED)
    }

    @Test
    fun validateSelectedFileLimits_success_logsNoEvents() {
        val uri = Uri.parse("content://authority/item/1")
        assertThat(privateSpaceViewModel.validateSelectedFileLimits(mockContext, listOf(uri)))
            .isTrue()
        assertThat(privateSpaceViewModel.uiState).isEqualTo(PrivateSpaceUiState.STARTED)
    }

    @Test
    fun canStartNewTransfer_serviceRunning() = runTest {
        whenever(mockFileTransferStateRepository.getTransferState(mockContext))
            .thenReturn(TransferState(keepOriginal = true, transferInProgress = true))

        privateSpaceViewModel.checkIfNewTransferCanStart(mockContext)
        assertThat(privateSpaceViewModel.uiState)
            .isEqualTo(PrivateSpaceUiState.CHECKING_PROGRESS_INDICATOR)

        advanceUntilIdle()

        assertThat(privateSpaceViewModel.uiState)
            .isEqualTo(PrivateSpaceUiState.SHOW_TRANSFER_IN_PROGRESS_DIALOG)
        assertThat(privateSpaceViewModel.isPreviousTransferCopy).isTrue()
    }

    @Test
    fun canStartNewTransfer_serviceRunning_logsEvent() = runTest {
        whenever(mockFileTransferStateRepository.getTransferState(mockContext))
            .thenReturn(TransferState(keepOriginal = true, transferInProgress = true))

        privateSpaceViewModel.checkIfNewTransferCanStart(mockContext)
        advanceUntilIdle()

        val event = getPrivateSpaceMoveContentStatsEvent()
        assertThat(event.transferResult).isEqualTo(TransferResult.TRANSFER_RESULT_FAILURE)
        assertThat(event.failedFileErrorCodesList)
            .containsExactly(TransferErrorCode.TRANSFER_ERROR_ANOTHER_TRANSFER_IN_PROGRESS)
    }

    @Test
    fun canStartNewTransfer() = runTest {
        whenever(mockFileTransferStateRepository.getTransferState(mockContext))
            .thenReturn(TransferState(keepOriginal = true, transferInProgress = false))
        privateSpaceViewModel.checkIfNewTransferCanStart(mockContext)
        assertThat(privateSpaceViewModel.uiState)
            .isEqualTo(PrivateSpaceUiState.CHECKING_PROGRESS_INDICATOR)

        advanceUntilIdle()

        assertThat(privateSpaceViewModel.uiState)
            .isEqualTo(PrivateSpaceUiState.SHOW_DOCUMENT_PICKER)
    }

    @Test
    fun showMoveFilesDialog() {
        val uriList = arrayListOf(Uri.parse("content://authority/item/1"))
        privateSpaceViewModel.showMoveFilesDialog(uriList)

        assertThat(privateSpaceViewModel.fileUris).isEqualTo(uriList)
        assertThat(privateSpaceViewModel.uiState)
            .isEqualTo(PrivateSpaceUiState.SHOW_MOVE_FILES_DIALOG)
    }

    @Test
    fun showMoveFilesDialog_emptyUriList() {
        privateSpaceViewModel.showMoveFilesDialog(arrayListOf())

        assertThat(privateSpaceViewModel.uiState).isEqualTo(PrivateSpaceUiState.FINISHED)
    }

    @Test
    fun finishFlow() {
        privateSpaceViewModel.finishFlow()

        assertThat(privateSpaceViewModel.uiState).isEqualTo(PrivateSpaceUiState.FINISHED)
    }

    @Test
    fun moveFiles_singleUri() {
        val uri = Uri.parse("content://authority/item/1")
        privateSpaceViewModel.fileUris = arrayListOf(uri)
        val intentCaptor = argumentCaptor<Intent>()

        privateSpaceViewModel.moveFiles(mockContext)

        verify(mockContext).startForegroundService(intentCaptor.capture())
        assertServiceIntent(
            intent = intentCaptor.firstValue,
            keepOriginal = false,
            uris = arrayListOf(uri),
        )
        assertThat(privateSpaceViewModel.uiState).isEqualTo(PrivateSpaceUiState.FINISHED)
        verify(mockContentResolver)
            .takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
            )
    }

    @Test
    fun moveFiles_multipleUris() {
        val uris: ArrayList<Uri> =
            (1..10).mapTo(ArrayList()) { i -> Uri.parse("content://authority/item/$i") }
        privateSpaceViewModel.fileUris = uris
        val intentCaptor = argumentCaptor<Intent>()

        privateSpaceViewModel.moveFiles(mockContext)

        verify(mockContext).startForegroundService(intentCaptor.capture())
        assertServiceIntent(intent = intentCaptor.firstValue, keepOriginal = false, uris = uris)
        assertThat(privateSpaceViewModel.uiState).isEqualTo(PrivateSpaceUiState.FINISHED)
        uris.forEach { uri ->
            verify(mockContentResolver)
                .takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
        }
    }

    @Test
    fun copyFiles_singleUri() {
        val uri = Uri.parse("content://authority/item/1")
        privateSpaceViewModel.fileUris = arrayListOf(uri)
        val intentCaptor = argumentCaptor<Intent>()

        privateSpaceViewModel.copyFiles(mockContext)
        verify(mockContext).startForegroundService(intentCaptor.capture())
        assertServiceIntent(
            intent = intentCaptor.firstValue,
            keepOriginal = true,
            uris = arrayListOf(uri),
        )
        assertThat(privateSpaceViewModel.uiState).isEqualTo(PrivateSpaceUiState.FINISHED)
        verify(mockContentResolver)
            .takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
            )
    }

    @Test
    fun copyFiles_multipleUris() {
        val uris: ArrayList<Uri> =
            (1..10).mapTo(ArrayList()) { i -> Uri.parse("content://authority/item/$i") }
        privateSpaceViewModel.fileUris = uris
        val intentCaptor = argumentCaptor<Intent>()

        privateSpaceViewModel.copyFiles(mockContext)

        verify(mockContext).startForegroundService(intentCaptor.capture())
        assertServiceIntent(intent = intentCaptor.firstValue, keepOriginal = true, uris = uris)
        assertThat(privateSpaceViewModel.uiState).isEqualTo(PrivateSpaceUiState.FINISHED)
        uris.forEach { uri ->
            verify(mockContentResolver)
                .takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
        }
    }

    private fun assertServiceIntent(intent: Intent, keepOriginal: Boolean, uris: ArrayList<Uri>) {
        assertThat(intent.component).isNotNull()
        assertThat(intent.component!!.className).isEqualTo(FileTransferService::class.java.name)
        assertThat(
                intent.getParcelableArrayListExtra(
                    FileTransferService.SOURCE_URIS_EXTRA,
                    Uri::class.java,
                )
            )
            .isEqualTo(uris)
        assertThat(intent.getStringExtra(FileTransferService.DESTINATION_PATH_EXTRA))
            .isEqualTo(Environment.DIRECTORY_DOWNLOADS)
        assertThat(intent.getBooleanExtra(FileTransferService.KEEP_ORIGINAL_EXTRA, !keepOriginal))
            .isEqualTo(keepOriginal)
    }

    private fun getPrivateSpaceMoveContentStatsEvent(): PrivateSpaceMoveContentEvent {
        ExtendedMockito.verify { StatsLog.write(statsEventCaptor.capture()) }
        val atom = StatsEventTestUtils.convertToAtom(statsEventCaptor.firstValue, registry)
        assertThat(atom.hasExtension(PrivatespaceExtensionAtoms.privateSpaceMoveContentEvent))
            .isTrue()
        val event = atom.getExtension(PrivatespaceExtensionAtoms.privateSpaceMoveContentEvent)
        return event
    }

    @ExperimentalCoroutinesApi
    class MainDispatcherRule(val testDispatcher: TestDispatcher = StandardTestDispatcher()) :
        TestWatcher() {
        override fun starting(description: Description) {
            Dispatchers.setMain(testDispatcher)
        }

        override fun finished(description: Description) {
            Dispatchers.resetMain()
        }
    }
}
