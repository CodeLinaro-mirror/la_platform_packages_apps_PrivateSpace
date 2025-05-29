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
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.util.Log
import androidx.annotation.OpenForTesting
import androidx.annotation.VisibleForTesting
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.android.privatespace.filetransfer.FileTransferService
import com.android.privatespace.filetransfer.FileTransferService.Companion.DESTINATION_PATH_EXTRA
import com.android.privatespace.filetransfer.FileTransferService.Companion.KEEP_ORIGINAL_EXTRA
import com.android.privatespace.filetransfer.FileTransferService.Companion.SOURCE_URIS_EXTRA
import com.android.privatespace.filetransfer.FileTransferService.Companion.isServiceRunning
import com.android.privatespace.filetransfer.FileTransferService.Companion.keepOriginal
import java.util.ArrayList

/** A ViewModel for the PrivateSpaceActivity move files feature and its dialog. */
@OpenForTesting
open class PrivateSpaceViewModel(private val storageHelper: StorageHelper = StorageHelperImpl) :
    ViewModel() {
    companion object {
        private const val TAG = "PrivateSpaceViewModel"
        private const val MAXIMUM_TRANSFER_BYTES_ALLOWED: Long = 2_000_000_000L
        private const val MAXIMUM_NUMBER_OF_FILES_ALLOWED: Int = 100
    }

    open var uiState by mutableStateOf(PrivateSpaceUiState.STARTED)
        private set

    @VisibleForTesting internal var fileUris: ArrayList<Uri> = ArrayList()

    fun showMoveFilesDialog(uris: ArrayList<Uri>) {
        fileUris = uris
        if (uris.isNotEmpty()) {
            uiState = PrivateSpaceUiState.SHOW_MOVE_FILES_DIALOG
        } else {
            // Finish if no URIs are selected.
            finishFlow()
        }
    }

    fun canStartNewTransfer(): Boolean {
        if (isServiceRunning) {
            uiState = PrivateSpaceUiState.SHOW_TRANSFER_IN_PROGRESS_DIALOG
            Log.e(TAG, "New transfer invoked while another transfer already in progress")
            return false
        }
        return true
    }

    @OpenForTesting
    open fun isCopyOperationForErrorDialog(): Boolean {
        // TODO (b/417257944): use FileTransferStateRepository
        return keepOriginal
    }

    @OpenForTesting
    open fun moveFiles(context: Context) {
        val serviceIntent = getServiceIntent(context)
        serviceIntent.putExtra(KEEP_ORIGINAL_EXTRA, false)
        persistUriPermissions(context)
        context.startForegroundService(serviceIntent)
        finishFlow()
    }

    @OpenForTesting
    open fun copyFiles(context: Context) {
        val serviceIntent = getServiceIntent(context)
        serviceIntent.putExtra(KEEP_ORIGINAL_EXTRA, true)
        persistUriPermissions(context)
        context.startForegroundService(serviceIntent)
        finishFlow()
    }

    @OpenForTesting
    open fun finishFlow() {
        uiState = PrivateSpaceUiState.FINISHED
    }

    fun validateSelectedFileLimits(context: Context, uris: List<Uri>): Boolean {
        val numberOfFiles = uris.size
        val totalBytes =
            storageHelper.calculateTotalSize(
                context,
                uris,
                { uri, e ->
                    Log.e(
                        TAG,
                        "calculateTotalSize: Unable to get the file size for the uri $uri",
                        e,
                    )
                },
            )

        val availableDeviceStorage = storageHelper.getAvailableDeviceStorage()
        if (totalBytes > MAXIMUM_TRANSFER_BYTES_ALLOWED) {
            uiState = PrivateSpaceUiState.SHOW_ABOVE_FILE_SIZE_LIMITS_DIALOG
            Log.w(
                TAG,
                "Total files size is above the $MAXIMUM_TRANSFER_BYTES_ALLOWED maximum transfer bytes",
            )
            return false
        }
        if (totalBytes > availableDeviceStorage) {
            uiState = PrivateSpaceUiState.SHOW_NOT_ENOUGH_SPACE_DIALOG
            Log.w(
                TAG,
                "Total files size is above the $availableDeviceStorage available device storage",
            )
            return false
        }
        if (numberOfFiles > MAXIMUM_NUMBER_OF_FILES_ALLOWED) {
            uiState = PrivateSpaceUiState.SHOW_TOO_MANY_FILES_SELECTED_DIALOG
            Log.w(
                TAG,
                "$numberOfFiles files selected which is above $MAXIMUM_NUMBER_OF_FILES_ALLOWED allowed number of files to transfer at once.",
            )
            return false
        }
        return true
    }

    private fun getServiceIntent(context: Context): Intent {
        val intent = Intent(context, FileTransferService::class.java)
        intent.putParcelableArrayListExtra(SOURCE_URIS_EXTRA, fileUris)
        intent.putExtra(DESTINATION_PATH_EXTRA, Environment.DIRECTORY_DOWNLOADS)
        return intent
    }

    private fun persistUriPermissions(context: Context) {
        fileUris.forEach { uri ->
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
            )
        }
    }
}
