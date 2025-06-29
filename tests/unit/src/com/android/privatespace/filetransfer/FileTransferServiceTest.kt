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

package com.android.privatespace.filetransfer

import android.app.Service
import android.content.Intent
import android.multiuser.Flags
import android.net.Uri
import android.os.Environment
import android.platform.test.annotations.RequiresFlagsEnabled
import android.platform.test.flag.junit.CheckFlagsRule
import android.platform.test.flag.junit.DeviceFlagsValueProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.privatespace.filetransfer.FileTransferService.Companion.DESTINATION_PATH_EXTRA
import com.android.privatespace.filetransfer.FileTransferService.Companion.KEEP_ORIGINAL_EXTRA
import com.android.privatespace.filetransfer.FileTransferService.Companion.SOURCE_URIS_EXTRA
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.ArgumentMatchers.anyBoolean
import org.mockito.ArgumentMatchers.anyList
import org.mockito.ArgumentMatchers.anyString
import org.mockito.Mock
import org.mockito.Mockito.never
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when` as whenever
import org.mockito.MockitoAnnotations

@RunWith(AndroidJUnit4::class)
@RequiresFlagsEnabled(Flags.FLAG_ENABLE_MOVING_CONTENT_INTO_PRIVATE_SPACE)
class FileTransferServiceTest {
    @get:Rule val checkFlagsRule: CheckFlagsRule = DeviceFlagsValueProvider.createCheckFlagsRule()

    private lateinit var fileTransferService: FileTransferService
    @Mock private lateinit var mockFileTransferManager: IFileTransferManager
    @Mock private lateinit var mockIntent: Intent

    private var closeable: AutoCloseable? = null

    @Before
    fun setUp() {
        closeable = MockitoAnnotations.openMocks(this)
        fileTransferService = FileTransferService()
    }

    @After
    fun tearDown() {
        closeable?.close()
    }

    @Test
    fun testOnStartCommand_nullUris() = runTest {
        prepareMockIntent()
        whenever(mockIntent.getParcelableArrayListExtra<Uri>(SOURCE_URIS_EXTRA, Uri::class.java))
            .thenReturn(null)
        val result = fileTransferService.onStartCommand(mockIntent, flags = 0, startId = 1)
        assertEquals(result, Service.START_NOT_STICKY)
        verify(mockFileTransferManager, never()).transferFiles(anyList(), anyBoolean(), anyString())
    }

    // TODO(b/400701740): Add more tests with valid uris

    private fun prepareMockIntent() {
        whenever(mockIntent.getBooleanExtra(KEEP_ORIGINAL_EXTRA, true)).thenReturn(true)
        whenever(mockIntent.getStringExtra(DESTINATION_PATH_EXTRA))
            .thenReturn(Environment.DIRECTORY_DOWNLOADS)
    }
}
