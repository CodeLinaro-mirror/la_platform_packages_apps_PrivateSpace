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
package com.android.privatespace.integration

import android.content.ComponentName
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.multiuser.Flags
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.os.UserHandle
import android.platform.test.annotations.RequiresFlagsEnabled
import android.provider.MediaStore
import android.util.Log
import android.widget.TextView
import androidx.test.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiSelector
import com.android.bedstead.harrier.BedsteadJUnit4
import com.android.bedstead.harrier.annotations.NotificationsTest
import com.android.bedstead.multiuser.annotations.RequireRunOnPrivateProfile
import com.android.bedstead.nene.TestApis
import com.android.bedstead.nene.notifications.NotificationListener
import com.android.privatespace.PrivateSpaceActivity
import com.android.privatespace.PrivateSpaceActivity.Companion.ACTION_ADD_FILES
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import java.io.File
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RequiresFlagsEnabled(Flags.FLAG_ENABLE_MOVING_CONTENT_INTO_PRIVATE_SPACE)
@RunWith(BedsteadJUnit4::class)
@RequireRunOnPrivateProfile
class MoveContentEndToEndTest {
    private lateinit var context: Context
    private lateinit var parentContext: Context
    private lateinit var device: UiDevice
    private lateinit var imageTestFile: FileInfo
    private lateinit var primaryUser: UserHandle

    companion object {
        private const val TAG: String = "MoveContentEndToEndTest"
        private const val PRIVATE_SPACE_PACKAGE_NAME: String = "com.android.privatespace"
        private const val PERSONAL_TAB_LABEL: String = "Personal"
        private const val TEST_IMAGE_NAME_PREFIX: String = "test_image_"
        private const val CHANNEL_ID: String = "FileTransferProgress"
        private const val WAIT_TIMEOUT_MILLIS: Long = 5_000L
        private const val DEFAULT_POLL_INTERVAL_MILLIS: Long = 100L
        private val DOWNLOADS_FOLDER =
            File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "")
    }

    @Before
    fun setUp() {
        context = InstrumentationRegistry.getInstrumentation().targetContext
        primaryUser = TestApis.users().initial().userHandle()
        parentContext = context.createPackageContextAsUser("android", 0, primaryUser)
        device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
        createTestImageFile(parentContext)
    }

    @After
    fun tearDown() {
        removeOriginalFile(parentContext, imageTestFile.uri)
    }

    @Test
    @NotificationsTest
    fun testTransferOneFile_copyOperation() {
        startActivityAndSelectFile()

        TestApis.notifications().createListener().use { notifications ->
            waitForVisibilityAndClick(
                context.resources.getString(
                    com.android.privatespace.R.string.move_files_dialog_button_label_copy
                )
            )
            assertNotificationPosted(notifications)
        }

        verifyFileExistInPrivateSpace(
            imageTestFile.name
        ) // Tests run in the context of the private space user
        assertThat(originalFileExist(parentContext, imageTestFile.uri)).isTrue()
    }

    @Test
    @NotificationsTest
    fun testTransferOneFile_moveOperation() {
        startActivityAndSelectFile()

        TestApis.notifications().createListener().use { notifications ->
            waitForVisibilityAndClick(
                context.resources.getString(
                    com.android.privatespace.R.string.move_files_dialog_button_label_move
                )
            )
            assertNotificationPosted(notifications)
        }

        verifyFileExistInPrivateSpace(
            imageTestFile.name
        ) // Tests run in the context of the private space user
        assertThat(originalFileExist(parentContext, imageTestFile.uri)).isFalse()
    }

    private fun startActivityAndSelectFile() {
        context.startActivity(
            Intent(ACTION_ADD_FILES)
                .setComponent(
                    ComponentName(
                        PRIVATE_SPACE_PACKAGE_NAME,
                        PrivateSpaceActivity::class.qualifiedName.toString(),
                    )
                )
                .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )

        waitForVisibilityAndClick(PERSONAL_TAB_LABEL)

        waitForVisibilityAndClick(imageTestFile.name)
    }

    private fun createTestImageFile(context: Context) {
        var originalFileInfo: FileInfo? =
            savePngDrawableToMediaStore(
                context,
                R.drawable.android,
                TEST_IMAGE_NAME_PREFIX + System.currentTimeMillis(),
            )
        assertWithMessage("Unable to create a test file").that(originalFileInfo).isNotNull()
        imageTestFile = originalFileInfo!!
    }

    private fun savePngDrawableToMediaStore(
        context: Context,
        drawableResId: Int,
        displayName: String,
    ): FileInfo? {
        val bitmap = BitmapFactory.decodeResource(context.resources, drawableResId)
        val resolver = context.contentResolver

        val contentValues =
            ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, "$displayName.png")
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES)
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }

        val imageUri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues)

        imageUri?.let { uri ->
            resolver.openOutputStream(uri)?.use { outputStream ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, outputStream)
            }
            contentValues.clear()
            contentValues.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, contentValues, null, null)
        }
        if (imageUri == null) {
            return null
        }

        return FileInfo(uriWithUserId(imageUri, primaryUser.identifier), "$displayName.png")
    }

    private fun waitForVisibilityAndClick(label: String) {
        val uiObject = device.findObject(UiSelector().text(label).className(TextView::class.java))
        uiObject.waitForExists(WAIT_TIMEOUT_MILLIS)
        uiObject.click()
    }

    private fun assertNotificationPosted(notifications: NotificationListener) {
        com.android.bedstead.nene.notifications.NotificationListenerQuerySubject.assertThat(
                notifications
                    .query()
                    .wherePackageName()
                    .isEqualTo(PRIVATE_SPACE_PACKAGE_NAME)
                    .whereNotification()
                    .channelId()
                    .isEqualTo(CHANNEL_ID)
            )
            .wasPosted()
    }

    private fun removeOriginalFile(context: Context, uri: Uri?) {
        if (uri == null) {
            return
        }
        try {
            context.contentResolver.delete(uri, Bundle())
        } catch (e: Exception) {
            Log.e(TAG, "File already removed or unavailable: $uri", e)
        }
    }

    private fun verifyFileExistInPrivateSpace(expectedFileName: String) {
        val destinationFile = File(DOWNLOADS_FOLDER, expectedFileName)
        runBlocking { assertThat(waitForCondition({ destinationFile.exists() })).isTrue() }
    }

    private suspend fun waitForCondition(
        condition: () -> Boolean,
        timeout: Long = WAIT_TIMEOUT_MILLIS,
        pollInterval: Long = DEFAULT_POLL_INTERVAL_MILLIS,
    ): Boolean {
        val endTime = System.currentTimeMillis() + timeout
        while (System.currentTimeMillis() < endTime) {
            if (condition()) return true
            delay(timeMillis = pollInterval)
        }
        return false
    }

    private fun originalFileExist(context: Context, uri: Uri): Boolean {
        return try {
            context.contentResolver.openFileDescriptor(uri, "r")?.use { true } ?: false
        } catch (e: Exception) {
            Log.e(TAG, "Unable to open uri: $uri", e)
            false
        }
    }

    private fun uriWithUserId(uri: Uri, userId: Int): Uri {
        val builder = uri.buildUpon()
        builder.encodedAuthority("" + userId + "@" + uri.getEncodedAuthority())
        return builder.build()
    }

    data class FileInfo(val uri: Uri, val name: String)
}
