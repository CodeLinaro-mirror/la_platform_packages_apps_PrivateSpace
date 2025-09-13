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

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.android.privatespace.filetransfer.FileTransferStateChecker
import com.android.privatespace.filetransfer.FileTransferStateRepository
import com.android.privatespace.filetransfer.NotificationsHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * A BroadcastReceiver that handles the {@link Intent.ACTION_BOOT_COMPLETED} broadcast after private
 * space unlock.
 */
class BootCompletedBroadcastReceiver : BroadcastReceiver() {
    private val coroutineScope = CoroutineScope(Dispatchers.IO)

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {

            if (PrivateSpaceActivityDisabler.disableActivityIfNotPrivateProfile(context)) {
                return
            }

            val pendingResult = goAsync()
            coroutineScope.launch {
                //  Check and handle the last known file transfer state
                FileTransferStateChecker(FileTransferStateRepository, NotificationsHelper(context))
                    .postBootTransferStateCheck(context)
                pendingResult.finish()
            }
        }
    }
}
