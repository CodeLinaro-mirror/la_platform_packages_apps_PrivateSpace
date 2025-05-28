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
import android.platform.test.annotations.RequiresFlagsEnabled
import android.privatespace.TestUtils.Companion.getTestUris
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.privatespace.filetransfer.FileTransferService
import com.google.common.truth.Truth.assertThat
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.Mock
import org.mockito.Mockito.`when` as whenever
import org.mockito.MockitoAnnotations
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.verify

@RequiresFlagsEnabled(Flags.FLAG_ENABLE_MOVING_CONTENT_INTO_PRIVATE_SPACE)
@RunWith(AndroidJUnit4::class)
class PrivateSpaceViewModelTest {
    private lateinit var privateSpaceViewModel: PrivateSpaceViewModel
    @Mock private lateinit var mockContext: Context
    @Mock private lateinit var mockContentResolver: ContentResolver
    @Mock private lateinit var storageHelper: StorageHelper

    private var closeable: AutoCloseable? = null

    @Before
    fun setUp() {
        closeable = MockitoAnnotations.openMocks(this)
        whenever(storageHelper.getAvailableDeviceStorage()).thenReturn(Long.MAX_VALUE)
        whenever(storageHelper.calculateTotalSize(any(), any(), any())).thenReturn(1)
        whenever(mockContext.contentResolver).thenReturn(mockContentResolver)
        privateSpaceViewModel = PrivateSpaceViewModel(storageHelper)
        updateFileTransferServiceState(false)
    }

    @After
    fun tearDown() {
        updateFileTransferServiceState(false)
        closeable?.close()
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
        whenever(storageHelper.calculateTotalSize(any(), any(), any()))
            .thenReturn(mockTotalFilesSizeToBeTransferred)
        whenever(storageHelper.getAvailableDeviceStorage()).thenReturn(mockAvailableDeviceStorage)
        assertThat(privateSpaceViewModel.validateSelectedFileLimits(mockContext, getTestUris()))
            .isFalse()
        assertThat(privateSpaceViewModel.uiState)
            .isEqualTo(PrivateSpaceUiState.SHOW_NOT_ENOUGH_SPACE_DIALOG)
    }

    @Test
    fun validateSelectedFileLimits_moreThanTotalFileSizeLimits() {
        val aboveTotalLimitMockValue = 3_000_000_000L // Limit size is 2GB
        whenever(storageHelper.calculateTotalSize(any(), any(), any()))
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
    fun canStartNewTransfer_serviceRunning() {
        updateFileTransferServiceState(true)
        assertThat(privateSpaceViewModel.canStartNewTransfer()).isEqualTo(false)
        assertThat(privateSpaceViewModel.uiState)
            .isEqualTo(PrivateSpaceUiState.SHOW_TRANSFER_IN_PROGRESS_DIALOG)
        updateFileTransferServiceState(false)
    }

    @Test
    fun canStartNewTransfer() {
        updateFileTransferServiceState(false)
        assertThat(privateSpaceViewModel.canStartNewTransfer()).isEqualTo(true)
        assertThat(privateSpaceViewModel.uiState)
            .isNotEqualTo(PrivateSpaceUiState.SHOW_TRANSFER_IN_PROGRESS_DIALOG)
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

    private fun updateFileTransferServiceState(isRunning: Boolean) {
        // TODO(b/408011654): Change this to a mock
        FileTransferService.isServiceRunning = isRunning
    }
}
