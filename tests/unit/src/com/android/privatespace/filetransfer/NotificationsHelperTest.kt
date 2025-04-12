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

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.os.Build
import android.privatespace.TestUtils.Companion.getTestUris
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.android.privatespace.R
import com.google.common.truth.Truth.assertThat
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.ArgumentCaptor
import org.mockito.ArgumentMatchers.any
import org.mockito.ArgumentMatchers.eq
import org.mockito.Mock
import org.mockito.Mockito.any
import org.mockito.Mockito.atMostOnce
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when` as whenever
import org.mockito.MockitoAnnotations

@RunWith(AndroidJUnit4::class)
class NotificationsHelperTest {
    private lateinit var notificationsHelper: NotificationsHelper

    @Mock private lateinit var mockContext: Context
    private var realContext: Context =
        InstrumentationRegistry.getInstrumentation().getTargetContext()

    @Mock private lateinit var notificationManager: NotificationManager

    private var applicationInfo = ApplicationInfo()
    private var closeable: AutoCloseable? = null

    private var numberOfFiles = getTestUris().size

    companion object {
        private const val PACKAGE_NAME = "com.android.privatespace.tests"
        private const val CHANNEL_ID: String = "FileTransferProgress"
        private const val NOTIFICATION_ID: Int = 1
    }

    @Before
    fun setUp() {
        closeable = MockitoAnnotations.openMocks(this)
        whenever(mockContext.getSystemService(eq(Context.NOTIFICATION_SERVICE)))
            .thenReturn(notificationManager)
        whenever(mockContext.getSystemServiceName(eq(NotificationManager::class.java)))
            .thenReturn(Context.NOTIFICATION_SERVICE)
        whenever(mockContext.resources).thenReturn(realContext.resources)
        notificationsHelper = NotificationsHelper(mockContext)
        mockContextProperties()
    }

    @After
    fun tearDown() {
        closeable?.close()
    }

    @Test
    fun testCreateNotificationChannel() {
        val notificationChannelCaptor = ArgumentCaptor.forClass(NotificationChannel::class.java)
        notificationsHelper.createNotificationChannel()
        verify(notificationManager).createNotificationChannel(notificationChannelCaptor.capture())
        val notificationChannel: NotificationChannel = notificationChannelCaptor.value
        assertThat(notificationChannel.id).isEqualTo(CHANNEL_ID)
        assertThat(notificationChannel.importance).isEqualTo(NotificationManager.IMPORTANCE_HIGH)
        assertThat(notificationChannel.name).isNotNull()
        assertThat(notificationChannel.description).isNotNull()
    }

    @Test
    fun testUpdateCopyProgressNotification() {
        val keepOriginal = true
        notificationsHelper.updateProgressNotification(progress = 23, numberOfFiles, keepOriginal)
        val notificationCaptor = ArgumentCaptor.forClass(Notification::class.java)
        verify(notificationManager).notify(eq(NOTIFICATION_ID), notificationCaptor.capture())
        verifyProgressNotification(notificationCaptor.value, keepOriginal, numberOfFiles)
    }

    @Test
    fun testUpdateMoveProgressNotification() {
        val keepOriginal = false
        notificationsHelper.updateProgressNotification(progress = 23, numberOfFiles, keepOriginal)
        val notificationCaptor = ArgumentCaptor.forClass(Notification::class.java)
        verify(notificationManager).notify(eq(NOTIFICATION_ID), notificationCaptor.capture())
        verifyProgressNotification(notificationCaptor.value, keepOriginal, numberOfFiles)
    }

    @Test
    fun testNoProgressNotificationAfterCompletion() {
        val keepOriginal = true
        notificationsHelper.displayCompletionNotification(numberOfFiles, keepOriginal)
        notificationsHelper.updateProgressNotification(progress = 90, numberOfFiles, keepOriginal)
        verify(notificationManager, atMostOnce()).notify(eq(NOTIFICATION_ID), any())
    }

    @Test
    fun testDisplayCopyCompletionNotification() {
        val keepOriginal = true
        notificationsHelper.displayCompletionNotification(numberOfFiles, keepOriginal)
        val notificationCaptor = ArgumentCaptor.forClass(Notification::class.java)
        verify(notificationManager).notify(eq(NOTIFICATION_ID), notificationCaptor.capture())
        verifyCompletionNotification(notificationCaptor.value, keepOriginal, numberOfFiles)
    }

    @Test
    fun testDisplayMoveCompletionNotification() {
        val keepOriginal = false
        notificationsHelper.displayCompletionNotification(numberOfFiles, keepOriginal)
        val notificationCaptor = ArgumentCaptor.forClass(Notification::class.java)
        verify(notificationManager).notify(eq(NOTIFICATION_ID), notificationCaptor.capture())
        verifyCompletionNotification(notificationCaptor.value, keepOriginal, numberOfFiles)
    }

    @Test
    fun testBuildCopyProgressNotification() {
        val keepOriginal = true
        val notification =
            notificationsHelper.buildProgressNotification(
                progress = 10,
                numberOfFiles,
                keepOriginal,
            )
        verifyProgressNotification(notification, keepOriginal, numberOfFiles)
    }

    @Test
    fun testBuildMoveProgressNotification() {
        val keepOriginal = false
        val notification =
            notificationsHelper.buildProgressNotification(
                progress = 10,
                numberOfFiles,
                keepOriginal,
            )
        verifyProgressNotification(notification, keepOriginal, numberOfFiles)
    }

    private fun verifyCompletionNotification(
        notification: Notification,
        keepOriginal: Boolean,
        numberOfFiles: Int,
    ) {
        assertThat(notification.channelId).isEqualTo(CHANNEL_ID)
        compareStringWithResources(
            notification.extras.getString(Notification.EXTRA_TITLE),
            if (keepOriginal) R.string.filetransfer_notification_copy_complete_title
            else R.string.filetransfer_notification_move_complete_title,
            numberOfFiles,
        )
        compareStringWithResources(
            notification.extras.getString(Notification.EXTRA_TEXT),
            if (keepOriginal) R.string.filetransfer_notification_copy_complete_text
            else R.string.filetransfer_notification_move_complete_text,
            numberOfFiles,
        )
        assertThat(notification.actions.size).isEqualTo(1)
        assertThat(notification.actions.get(0).actionIntent).isNotNull()
    }

    private fun verifyProgressNotification(
        notification: Notification,
        keepOriginal: Boolean,
        numberOfFiles: Int,
    ) {
        assertThat(notification.channelId).isEqualTo(CHANNEL_ID)
        compareStringWithResources(
            notification.extras.getString(Notification.EXTRA_TITLE),
            if (keepOriginal) R.string.filetransfer_notification_copy_progress_title
            else R.string.filetransfer_notification_move_progress_title,
            numberOfFiles,
        )
        compareStringWithResources(
            notification.extras.getString(Notification.EXTRA_TEXT),
            if (keepOriginal) R.string.filetransfer_notification_copy_progress_text
            else R.string.filetransfer_notification_move_progress_text,
            numberOfFiles,
        )
        assertThat(notification.actions.size).isEqualTo(1)
        assertThat(notification.actions.get(0).actionIntent).isNotNull()
    }

    private fun mockContextProperties() {
        whenever(mockContext.packageName).thenReturn(PACKAGE_NAME)
        applicationInfo.targetSdkVersion = Build.VERSION_CODES.BAKLAVA
        whenever(mockContext.applicationInfo).thenReturn(applicationInfo)
    }

    private fun compareStringWithResources(
        actual: String?,
        expectedResId: Int,
        numberOfFiles: Int,
    ) {
        assertThat(actual).isEqualTo(realContext.resources.getString(expectedResId, numberOfFiles))
    }
}
