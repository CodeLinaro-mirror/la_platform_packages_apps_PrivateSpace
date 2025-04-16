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

import android.content.Context
import android.net.Uri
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

@RunWith(AndroidJUnit4::class)
class PrivateSpaceViewModelTest {
    private lateinit var privateSpaceViewModel: PrivateSpaceViewModel
    @Mock private lateinit var mockContext: Context
    @Mock private lateinit var storageHelper: StorageHelper

    private var closeable: AutoCloseable? = null

    @Before
    fun setUp() {
        closeable = MockitoAnnotations.openMocks(this)
        privateSpaceViewModel = PrivateSpaceViewModel(storageHelper)
        updateFileTransferServiceState(false)
    }

    @After
    fun tearDown() {
        updateFileTransferServiceState(false)
        closeable?.close()
    }

    @Test
    fun testValidateSelectedFilesSize_moreThanAvailableDeviceStorage() {
        val mockAvailableDeviceStorage = 500_000_000L
        val mockTotalFilesSizeToBeTransferred =
            1_500_000_000L // More than the mockAvailableDeviceStorage value
        whenever(storageHelper.calculateTotalSize(any(), any(), any()))
            .thenReturn(mockTotalFilesSizeToBeTransferred)
        whenever(storageHelper.getAvailableDeviceStorage()).thenReturn(mockAvailableDeviceStorage)
        privateSpaceViewModel.validateSelectedFilesSize(mockContext, getTestUris())
        assertThat(privateSpaceViewModel.uiState)
            .isEqualTo(PrivateSpaceUiState.SHOW_NOT_ENOUGH_SPACE_DIALOG)
    }

    @Test
    fun testValidateSelectedFilesSize_moreThanTotalFilesSizeLimits() {
        val aboveTotalLimitMockValue = 3_000_000_000L // Limit size is 2GB
        whenever(storageHelper.calculateTotalSize(any(), any(), any()))
            .thenReturn(aboveTotalLimitMockValue)
        privateSpaceViewModel.validateSelectedFilesSize(mockContext, getTestUris())
        assertThat(privateSpaceViewModel.uiState)
            .isEqualTo(PrivateSpaceUiState.SHOW_ABOVE_FILE_SIZE_LIMITS_DIALOG)
    }

    @Test
    fun testValidateSelectedFilesSize_moreThanFilesCountLimit() {
        val selectedUris: List<Uri> = (1..101).map { i -> Uri.parse("content://authority/item/$i") }
        privateSpaceViewModel.validateSelectedFilesSize(mockContext, selectedUris)
        assertThat(privateSpaceViewModel.uiState)
            .isEqualTo(PrivateSpaceUiState.SHOW_TOO_MANY_FILES_SELECTED_DIALOG)
    }

    @Test
    fun testCanNotStartNewTransfer() {
        updateFileTransferServiceState(true)
        assertThat(privateSpaceViewModel.canStartNewTransfer()).isEqualTo(false)
        assertThat(privateSpaceViewModel.uiState)
            .isEqualTo(PrivateSpaceUiState.SHOW_TRANSFER_IN_PROGRESS_DIALOG)
        updateFileTransferServiceState(false)
    }

    @Test
    fun testCanStartNewTransfer() {
        updateFileTransferServiceState(false)
        assertThat(privateSpaceViewModel.canStartNewTransfer()).isEqualTo(true)
        assertThat(privateSpaceViewModel.uiState)
            .isNotEqualTo(PrivateSpaceUiState.SHOW_TRANSFER_IN_PROGRESS_DIALOG)
    }

    private fun updateFileTransferServiceState(isRunning: Boolean) {
        // TODO(b/408011654): Change this to a mock
        FileTransferService.isServiceRunning = isRunning
    }
}
