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
import android.os.Environment
import android.os.StatFs
import java.io.File
import java.io.FileNotFoundException

/** An interface declaring storage operations helper methods */
interface StorageHelper {
    fun getAvailableDeviceStorage(): Long

    fun calculateTotalSize(
        context: Context,
        uris: List<Uri>,
        onError: (Uri, Exception) -> Unit,
    ): Long
}

/** Singleton implementation of {@link StorageHelper} */
object StorageHelperImpl : StorageHelper {
    private const val AVAILABLE_DEVICE_STORAGE_BUFFER: Long = 256_000_000L

    override fun getAvailableDeviceStorage(): Long {
        val file = File(Environment.getExternalStorageDirectory().absolutePath)
        val stat = StatFs(file.path)
        val availableBytes = stat.availableBlocksLong * stat.blockSizeLong
        return availableBytes - AVAILABLE_DEVICE_STORAGE_BUFFER
    }

    override fun calculateTotalSize(
        context: Context,
        uris: List<Uri>,
        onError: (Uri, Exception) -> Unit,
    ): Long {
        var totalBytes: Long = 0
        for (fileUri in uris) {
            try {
                context.contentResolver.openFileDescriptor(fileUri, "r")?.use { fileDescriptor ->
                    totalBytes += fileDescriptor.statSize
                }
                    ?: {
                        onError(
                            fileUri,
                            IllegalStateException(
                                "A null ParcelFileDescriptor was returned from ContentResolver"
                            ),
                        )
                    }
            } catch (e: FileNotFoundException) {
                onError(fileUri, e)
            }
        }
        return totalBytes
    }
}
