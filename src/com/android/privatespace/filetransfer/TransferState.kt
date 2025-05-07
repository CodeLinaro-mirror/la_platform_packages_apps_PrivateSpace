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

/**
 * Data class to hold the state of a file transfer.
 *
 * @property keepOriginal Whether to keep the original file after the transfer.
 * @property transferInProgress a boolean indicating whether the transfer is still in progress or
 *   not.
 */
data class TransferState(val keepOriginal: Boolean, val transferInProgress: Boolean)
