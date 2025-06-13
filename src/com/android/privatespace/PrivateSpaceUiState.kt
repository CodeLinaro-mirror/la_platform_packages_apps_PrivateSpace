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

/** Enum for PrivateSpaceActivity state. */
enum class PrivateSpaceUiState {
    STARTED,
    CHECKING_PROGRESS_INDICATOR,
    SHOW_DOCUMENT_PICKER,
    SHOW_MOVE_FILES_DIALOG,
    SHOW_NOT_ENOUGH_SPACE_DIALOG,
    SHOW_ABOVE_FILE_SIZE_LIMITS_DIALOG,
    SHOW_TOO_MANY_FILES_SELECTED_DIALOG,
    SHOW_TRANSFER_IN_PROGRESS_DIALOG,
    FINISHED,
}
