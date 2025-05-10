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

import android.app.ActivityOptions
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.IntentSender
import android.content.IntentSender.SendIntentException
import android.content.pm.LauncherApps
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.annotation.VisibleForTesting
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.android.privatespace.filetransfer.FileTransferService.Companion.keepOriginal
import java.util.function.Supplier

/**
 * The main activity for the Private Space system app.
 *
 * This activity handles the following actions:
 * - `com.android.privatespace.action.OPEN_MARKET_APP`: Opens the market app (e.g. Play Store) to
 *   allow the user to install apps in the Private Space.
 * - `com.android.privatespace.action.ADD_FILES`: Opens a document picker to select files to add to
 *   the Private Space. When the document picker intent returns the dialog is shown to the user to
 *   choose between moving the files to the Private Space, copying them, or canceling the operation.
 */
class PrivateSpaceActivity : ComponentActivity() {

    private lateinit var documentPickerLauncher: ActivityResultLauncher<Intent>

    private val viewModel: PrivateSpaceViewModel by viewModels()

    companion object {
        private const val TAG = "PrivateSpaceActivity"
        @VisibleForTesting
        internal const val ACTION_ADD_FILES = "com.android.privatespace.action.ADD_FILES"
        @VisibleForTesting
        internal const val ACTION_OPEN_MARKET_APP =
            "com.android.privatespace.action.OPEN_MARKET_APP"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        documentPickerLauncher =
            registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
                if (result.resultCode == RESULT_OK) {
                    result.data?.let { handleDocumentSelection(it) }
                } else {
                    Log.w(
                        TAG,
                        "Document picker activity result not OK: resultCode = ${result.resultCode}",
                    )
                    viewModel.finishFlow()
                }
            }

        setContent { PrivateSpaceAppTheme { PrivateSpaceActivityScreen(viewModel = viewModel) } }
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent) {
        Log.d(TAG, "handleIntent action: ${intent.action}")

        when (intent.action) {
            ACTION_ADD_FILES -> {
                if (viewModel.canStartNewTransfer()) {
                    openDocumentPicker()
                }
            }

            ACTION_OPEN_MARKET_APP -> openMarketApp()
            else -> openPrivateSpaceSettings()
        }
    }

    private fun openDocumentPicker() {
        val intent =
            Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                type = "*/*"
                addCategory(Intent.CATEGORY_OPENABLE)
                putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
            }
        documentPickerLauncher.launch(intent)
    }

    private fun openMarketApp() {
        handleLauncherAppsIntentSender {
            getLauncherApps()
                ?.getAppMarketActivityIntent(
                    applicationContext.packageName,
                    applicationContext.user,
                )
        }
    }

    private fun openPrivateSpaceSettings() {
        handleLauncherAppsIntentSender { getLauncherApps()?.privateSpaceSettingsIntent }
        viewModel.finishFlow()
    }

    private fun getLauncherApps(): LauncherApps? {
        return (applicationContext.getSystemService(LauncherApps::class.java)
            ?: run {
                Log.e(TAG, "Failed to get LauncherApps service")
                viewModel.finishFlow()
                null
            })
    }

    private fun launchIntentSenderWithBal(intentSender: IntentSender) {
        val fillInIntent = Intent()
        val options =
            ActivityOptions.makeBasic()
                .setPendingIntentBackgroundActivityStartMode(
                    ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOW_IF_VISIBLE
                )
                .toBundle()
        startIntentSender(intentSender, fillInIntent, 0, 0, 0, options)
    }

    private fun handleLauncherAppsIntentSender(intentSenderSupplier: Supplier<IntentSender?>) {
        val intentSender = intentSenderSupplier.get()
        intentSender?.let {
            try {
                launchIntentSenderWithBal(it)
            } catch (e: Exception) {
                when (e) {
                    is NullPointerException,
                    is ActivityNotFoundException,
                    is SecurityException,
                    is SendIntentException -> {
                        Log.e(TAG, "Private Space could not start the intended activity", e)
                    }
                    else -> throw e
                }
            } finally {
                viewModel.finishFlow()
            }
        } ?: run { Log.e(TAG, "Failed to get IntentSender") }
    }

    private fun handleDocumentSelection(data: Intent) {
        val uris = getValidatedUriList(data)
        if (viewModel.validateSelectedFileLimits(applicationContext, uris)) {
            viewModel.showMoveFilesDialog(uris)
        }
    }

    private fun getValidatedUriList(data: Intent): ArrayList<Uri> {
        // Single Uri is passed in intent's data, multiple uris in clip data
        data.data?.let {
            if (isUriFromSameUser(it)) {
                showCannotTransferFromSameUserToast()
                return arrayListOf()
            }
            persistUriPermissions(it)
            return arrayListOf(it)
        }
        data.clipData?.let { clipData ->
            val uriList = ArrayList<Uri>()
            for (i in 0 until clipData.itemCount) {
                val uri = clipData.getItemAt(i).uri
                if (isUriFromSameUser(uri)) {
                    showCannotTransferFromSameUserToast()
                    return arrayListOf()
                }
                persistUriPermissions(uri)
                uriList.add(uri)
            }
            return uriList
        }
        return arrayListOf()
    }

    private fun persistUriPermissions(uri: Uri) {
        applicationContext.contentResolver.takePersistableUriPermission(
            uri,
            Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
        )
    }

    @Composable
    fun PrivateSpaceActivityScreen(viewModel: PrivateSpaceViewModel) {
        when (viewModel.uiState) {
            PrivateSpaceUiState.STARTED -> {
                // Show nothing, wait for the results of the document picker.
            }
            PrivateSpaceUiState.SHOW_MOVE_FILES_DIALOG -> {
                ThreeButtonAlertDialog(
                    onDismissRequest = viewModel::finishFlow,
                    title = stringResource(R.string.move_files_dialog_title),
                    message = stringResource(R.string.move_files_dialog_summary),
                    primaryButton = {
                        Button(onClick = { viewModel.moveFiles(applicationContext) }) {
                            Text(stringResource(R.string.move_files_dialog_button_label_move))
                        }
                    },
                    secondaryButton = {
                        OutlinedButton(onClick = { viewModel.copyFiles(applicationContext) }) {
                            Text(stringResource(R.string.move_files_dialog_button_label_copy))
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = viewModel::finishFlow) {
                            Text(stringResource(R.string.move_files_dialog_button_label_cancel))
                        }
                    },
                )
            }
            PrivateSpaceUiState.SHOW_NOT_ENOUGH_SPACE_DIALOG -> {
                buildErrorDialog(
                    viewModel,
                    stringResource(R.string.filetransfer_notification_transfer_error_title),
                    stringResource(
                        R.string.filetransfer_notification_insufficient_storage_error_message
                    ),
                )
            }
            PrivateSpaceUiState.SHOW_ABOVE_FILE_SIZE_LIMITS_DIALOG -> {
                buildErrorDialog(
                    viewModel,
                    stringResource(R.string.filetransfer_large_files_size_error_title),
                    stringResource(R.string.filetransfer_large_files_size_error_message),
                )
            }
            PrivateSpaceUiState.SHOW_TOO_MANY_FILES_SELECTED_DIALOG -> {
                buildErrorDialog(
                    viewModel,
                    stringResource(R.string.filetransfer_too_many_files_error_title),
                    stringResource(R.string.filetransfer_too_many_files_error_message),
                )
            }
            PrivateSpaceUiState.SHOW_TRANSFER_IN_PROGRESS_DIALOG -> {
                buildErrorDialog(
                    viewModel,
                    stringResource(
                        if (keepOriginal) R.string.filetransfer_dialog_still_copying_error_title
                        else R.string.filetransfer_dialog_still_moving_error_title
                    ),
                    stringResource(R.string.filetransfer_dialog_still_transferring_error_message),
                )
            }
            PrivateSpaceUiState.FINISHED -> {
                finish()
            }
        }
    }

    @Composable
    private fun buildErrorDialog(viewModel: PrivateSpaceViewModel, title: String, message: String) {
        AlertDialog(
            onDismissRequest = { viewModel.finishFlow() },
            title = {
                Text(text = title, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
            },
            text = {
                Text(
                    text = message,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center,
                )
            },
            confirmButton = {},
            dismissButton = {
                Button(onClick = { viewModel.finishFlow() }) {
                    Text(stringResource(R.string.filetransfer_error_dialog_button))
                }
            },
            properties = DialogProperties(usePlatformDefaultWidth = false),
            modifier = Modifier.padding(horizontal = 24.dp),
        )
    }

    private fun isUriFromSameUser(uri: Uri): Boolean {
        // DocumentsUI uris contain a user id as part of the authority if the file is from a
        // different user than the current user. If the user is null, the file is from the current
        // user.
        return uri.userInfo == null
    }

    private fun showCannotTransferFromSameUserToast() {
        Toast.makeText(
                applicationContext,
                applicationContext.resources.getString(
                    R.string.filetransfer_error_toast_cannot_transfer_from_same_user
                ),
                Toast.LENGTH_SHORT,
            )
            .show()
    }
}
