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

import android.net.Uri

/**
 * Interface for managing file transfers within Private Space.
 *
 * This interface defines methods for transferring files and posting notifications about the
 * transfer status.
 */
interface IFileTransferManager {
    /*
     * Copy the given files and remove the original files if keepOriginal is set to false
     */
    suspend fun transferFiles(uris: List<Uri>, keepOriginal: Boolean, destinationPath: String)

    /** Posts a notification at the end of a file transfer operation. */
    fun postEndOfTransferNotification(numberOfFiles: Int, keepOriginal: Boolean)
}
