package org.fossify.messages.testing

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.ContactsContract
import android.provider.ContactsContract.CommonDataKinds.Phone
import android.provider.ContactsContract.CommonDataKinds.StructuredName
import androidx.core.content.FileProvider
import org.robolectric.Robolectric
import java.io.File

/** FileProvider remembers the folders of the first test in a static field, every test has its own folders. */
fun resetFileProviderCache() {
    val cache = FileProvider::class.java.getDeclaredField("sCache").apply { isAccessible = true }.get(null)
    (cache as MutableMap<*, *>).clear()
}

/** Serves files like another app that shares them, the content of each file is part of its uri. */
class FakeSharedFilesProvider : ContentProvider() {
    override fun onCreate() = true
    override fun getType(uri: Uri): String? = uri.getQueryParameter("type")
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun update(uri: Uri, values: ContentValues?, where: String?, args: Array<String>?) = 0
    override fun delete(uri: Uri, where: String?, args: Array<String>?) = 0
    override fun query(
        uri: Uri,
        projection: Array<String>?,
        selection: String?,
        selectionArgs: Array<String>?,
        sortOrder: String?,
    ): Cursor? = null

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        val file = File.createTempFile("shared", null).apply { writeText(uri.getQueryParameter("content")!!) }
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    }

    companion object {
        private const val AUTHORITY = "test.shared.files"

        fun register() {
            Robolectric.buildContentProvider(FakeSharedFilesProvider::class.java).create(AUTHORITY)
        }

        fun buildUri(content: String, type: String = "text/x-vcard"): Uri {
            return Uri.Builder().scheme("content").authority(AUTHORITY).appendPath("file")
                .appendQueryParameter("type", type)
                .appendQueryParameter("content", content)
                .build()
        }
    }
}

/** Contacts of a phone with a single person saved in them. */
class FakeContactsProvider : ContentProvider() {
    override fun onCreate() = true
    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun update(uri: Uri, values: ContentValues?, where: String?, args: Array<String>?) = 0
    override fun delete(uri: Uri, where: String?, args: Array<String>?) = 0
    override fun query(
        uri: Uri,
        projection: Array<String>?,
        selection: String?,
        selectionArgs: Array<String>?,
        sortOrder: String?,
    ): Cursor? {
        val values = when {
            uri.path == Phone.CONTENT_URI.path -> phone
            uri.path == ContactsContract.Data.CONTENT_URI.path && isNameQuery(projection) -> name
            uri == CONTACT_URI -> name
            else -> return null
        }

        val columns = projection ?: values.keys.toTypedArray()
        return MatrixCursor(columns).apply { addRow(columns.map { values[it] }) }
    }

    // nicknames, addresses and other details are read from the same uri, but without the name parts
    private fun isNameQuery(projection: Array<String>?) = projection?.contains(StructuredName.SUFFIX) == true

    companion object {
        val CONTACT_URI: Uri = Uri.withAppendedPath(ContactsContract.Contacts.CONTENT_URI, "7")

        private val ids = mapOf(
            ContactsContract.Data.RAW_CONTACT_ID to 7,
            ContactsContract.Data.CONTACT_ID to 7,
            ContactsContract.Contacts.LOOKUP_KEY to "jan"
        )
        private val name = ids + mapOf(
            ContactsContract.Data.MIMETYPE to StructuredName.CONTENT_ITEM_TYPE,
            StructuredName.GIVEN_NAME to "Jan",
            StructuredName.FAMILY_NAME to "Kowalski"
        )
        private val phone = ids + mapOf(
            Phone.NUMBER to "+48 600 000 007",
            Phone.NORMALIZED_NUMBER to "+48600000007",
            Phone.TYPE to Phone.TYPE_MOBILE
        )

        fun register() {
            Robolectric.buildContentProvider(FakeContactsProvider::class.java).create(ContactsContract.AUTHORITY)
        }
    }
}
