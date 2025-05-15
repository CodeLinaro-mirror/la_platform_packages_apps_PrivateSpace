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

import android.content.Context

/**
 * Checks the file transfer state and triggers a notification if the transfer was still in progress
 *
 * @property fileTransferStateRepository The state repository for the file transfer.
 * @property notificationsHelper The helper for displaying notifications.
 */
class FileTransferStateChecker(
    private val fileTransferStateRepository: IFileTransferStateRepository,
    private val notificationsHelper: NotificationsHelper,
) {
    suspend fun postBootTransferStateCheck(context: Context) {
        val transferState = fileTransferStateRepository.getTransferState(context)
        if (transferState.transferInProgress) {
            notificationsHelper.displayInterruptedTransferNotification(transferState.keepOriginal)
            fileTransferStateRepository.saveState(
                context,
                transferState.keepOriginal,
                transferInProgress = false,
            )
        }
    }
}
